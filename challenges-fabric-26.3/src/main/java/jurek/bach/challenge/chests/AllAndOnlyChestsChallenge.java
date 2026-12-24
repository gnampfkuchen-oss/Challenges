package jurek.bach.challenge.chests;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jurek.bach.Challenges;
import jurek.bach.challenge.ChestLootContext;
import jurek.bach.challenge.Challenge;
import jurek.bach.challenge.OpenedChests;
import jurek.bach.network.ChallengeNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Third challenge: "All & Only Chests" (inspired by BastiGHG).
 *
 * <p>Only loot from generated structure chests produces items. Every vanilla chest loot table is
 * its own target; the active target determines which chests may yield loot, while the boss bar and
 * HUD show the <em>overall</em> progress across all loot tables. Once every item of a table has
 * been collected, that table is completed and a new target is chosen automatically.</p>
 *
 * <p>Anti-softlock rules mirror {@code AllAndOnlyMobDropsChallenge}:</p>
 * <ul>
 *   <li>Collected items are remembered for the entire run, so consuming or spending an item never
 *       revokes progress.</li>
 *   <li>Automatic targets are restricted to chest loot tables reachable in Overworld structures
 *       without Nether/End portals or crafted maps/eyes.</li>
 *   <li>All other tables remain selectable manually via {@code /challenges chest select}, and
 *       {@code /challenges chest skip} always allows escaping a manual dead end.</li>
 *   <li>Each generated chest yields loot at most once, tracked in the world save so breaking and
 *       replacing a chest cannot be used to farm items.</li>
 *   <li>On/off state and all progress live in the world save, so every world has its own run.</li>
 * </ul>
 */
public final class AllAndOnlyChestsChallenge implements Challenge {
	public static final AllAndOnlyChestsChallenge INSTANCE = new AllAndOnlyChestsChallenge();

	/** Chest loot tables reachable from a fresh world without Nether/End access or crafted maps/eyes. */
	private static final Set<String> SAFE_AUTO_TABLES = Set.of(
			"minecraft:chests/village/village_plains_house", "minecraft:chests/village/village_fisher",
			"minecraft:chests/village/village_cartographer", "minecraft:chests/village/village_tannery",
			"minecraft:chests/village/village_weaponsmith", "minecraft:chests/village/village_desert_house",
			"minecraft:chests/village/village_temple", "minecraft:chests/village/village_toolsmith",
			"minecraft:chests/village/village_butcher", "minecraft:chests/village/village_mason",
			"minecraft:chests/village/village_savanna_house", "minecraft:chests/village/village_armorer",
			"minecraft:chests/village/village_shepherd", "minecraft:chests/village/village_snowy_house",
			"minecraft:chests/village/village_fletcher", "minecraft:chests/village/village_taiga_house",
			"minecraft:chests/pillager_outpost", "minecraft:chests/desert_pyramid",
			"minecraft:chests/jungle_temple", "minecraft:chests/jungle_temple_dispenser",
			"minecraft:chests/buried_treasure", "minecraft:chests/igloo_chest",
			"minecraft:chests/abandoned_mineshaft", "minecraft:chests/simple_dungeon",
			"minecraft:chests/shipwreck_map", "minecraft:chests/shipwreck_supply",
			"minecraft:chests/shipwreck_treasure", "minecraft:chests/underwater_ruin_small",
			"minecraft:chests/underwater_ruin_big", "minecraft:chests/ruined_portal",
			"minecraft:chests/abandoned_camp_common_chest", "minecraft:chests/abandoned_camp_secret_chest",
			"minecraft:chests/ancient_city", "minecraft:chests/ancient_city_ice_box",
			"minecraft:chests/trial_chambers/corridor", "minecraft:chests/trial_chambers/entrance",
			"minecraft:chests/trial_chambers/intersection", "minecraft:chests/trial_chambers/intersection_barrel",
			"minecraft:chests/trial_chambers/supply");

	private static final String FIRST_TARGET = "minecraft:chests/village/village_plains_house";

	private final Map<String, List<String>> chestLoot;
	private final List<String> allItems;
	private final Set<String> allItemSet;
	private MinecraftServer server;
	private ServerBossEvent bossBar;
	private ChestChallengeData state = new ChestChallengeData();
	private int tickCounter;

	private AllAndOnlyChestsChallenge() {
		chestLoot = loadChestLoot();
		Set<String> union = new TreeSet<>();
		for (List<String> items : chestLoot.values()) {
			union.addAll(items);
		}
		allItems = List.copyOf(union);
		allItemSet = Set.copyOf(union);
	}

	@Override
	public String id() {
		return "all_and_only_chests";
	}

	@Override
	public Component displayName() {
		return Component.literal("All & Only Chests");
	}

	@Override
	public Component description() {
		return Component.literal("Nur generierte Struktur-Kisten liefern Items. Sammle alle Items jeder Kisten-Loot-Tabelle und fülle den Gesamtfortschritt.");
	}

	@Override
	public String category() {
		return "Kisten";
	}

	/** Per-world on/off state, stored in the world save instead of global config/challenges.json. */
	@Override
	public boolean isEnabled() {
		return state.enabled;
	}

	@Override
	public void setEnabled(boolean enabled) {
		state.enabled = enabled;
		state.setDirty();
		if (enabled) {
			onEnable();
		} else {
			onDisable();
		}
		ChallengeNetworking.sendState(server);
	}

	public Map<String, List<String>> chestLoot() {
		return Collections.unmodifiableMap(chestLoot);
	}

	public List<String> allItems() {
		return allItems;
	}

	public boolean isKnownTable(String tableId) {
		return chestLoot.containsKey(tableId);
	}

	/**
	 * Whether the currently unpacked chest may roll its loot: its loot table must be the active
	 * target or already completed, the chest must belong to a generated structure, and the chest
	 * position must not have been looted before.
	 */
	public boolean isChestLootAllowed(LootContext context) {
		if (!isEnabled()) {
			return true;
		}
		if (state.targetTable == null) {
			return false;
		}
		String tableId = ChestLootContext.currentTableId();
		if (tableId == null || (!tableId.equals(state.targetTable) && !state.completed.contains(tableId))) {
			return false;
		}
		Level level = context.getLevel();
		Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
		if (!(level instanceof ServerLevel serverLevel) || origin == null) {
			return false;
		}
		BlockPos pos = BlockPos.containing(origin);
		StructureStart start = serverLevel.structureManager().getStructureWithPieceAt(pos, holder -> true);
		if (start == null || !start.isValid()) {
			return false;
		}
		return OpenedChests.markLooted(serverLevel, pos);
	}

	public String targetTable() {
		return state.targetTable;
	}

	public List<String> requiredItems() {
		return state.targetTable == null ? List.of()
				: chestLoot.getOrDefault(state.targetTable, List.of());
	}

	public List<String> collectedItems() {
		return List.copyOf(state.collected);
	}

	/** Number of unique chest-loot items collected across all loot tables. */
	public int totalCollected() {
		Set<String> collected = new HashSet<>(state.collected);
		collected.retainAll(allItemSet);
		return collected.size();
	}

	public int totalItems() {
		return allItems.size();
	}

	public int completedCount() {
		return state.completed.size();
	}

	@Override
	public void onEnable() {
		replaceBossBar();
		if (server != null) {
			ensureTarget();
			addPlayersToBossBar();
			updateBossBar();
			collectProgress();
			broadcastState();
		}
	}

	@Override
	public void onDisable() {
		if (bossBar != null) {
			bossBar.removeAllPlayers();
		}
		broadcastState();
	}

	public void init(MinecraftServer server) {
		this.server = server;
		this.state = ChestChallengeData.get(server);
		if (state.collected == null) {
			state.collected = new ArrayList<>();
		} else {
			state.collected = new ArrayList<>(new LinkedHashSet<>(state.collected));
			state.collected.retainAll(allItemSet);
		}
		if (state.completed == null) {
			state.completed = new ArrayList<>();
		} else {
			state.completed = new ArrayList<>(new LinkedHashSet<>(state.completed));
			state.completed.removeIf(id -> !chestLoot.containsKey(id));
		}
		if (state.targetTable != null && !chestLoot.containsKey(state.targetTable)) {
			state.targetTable = null;
		}
		replaceBossBar();
		ensureTarget();
		updateBossBar();
		if (isEnabled()) {
			addPlayersToBossBar();
			collectProgress();
		}
	}

	/** Called once the server has finished setting up its player list. */
	public void onServerStarted(MinecraftServer server) {
		this.server = server;
		ensureTarget();
		updateBossBar();
		if (isEnabled()) {
			addPlayersToBossBar();
			collectProgress();
			broadcastState();
		}
	}

	public void stop() {
		if (bossBar != null) {
			bossBar.removeAllPlayers();
			bossBar = null;
		}
		server = null;
	}

	public void onPlayerJoin(ServerPlayer player) {
		if (isEnabled() && bossBar != null) {
			bossBar.addPlayer(player);
		}
		if (isEnabled()) {
			collectProgress();
		}
		ChallengeNetworking.sendState(player);
	}

	/** Called every server tick; remembers chest-loot items seen in online players' inventories. */
	public void tick(MinecraftServer server) {
		if (this.server != server) {
			this.server = server;
		}
		if (!isEnabled()) {
			return;
		}
		if (++tickCounter % 10 != 0) {
			return;
		}
		collectProgress();
	}

	/**
	 * Adds any chest-loot item found in online inventories to the lifetime-collected set and marks
	 * every loot table whose items are now all collected as completed.
	 */
	private void collectProgress() {
		if (!isEnabled() || server == null || server.getPlayerList() == null) {
			return;
		}
		Set<String> found = new HashSet<>(state.collected);
		found.retainAll(allItemSet);
		int before = found.size();
		scanInventories(found);

		boolean changed = found.size() != before;
		if (changed) {
			state.collected = new ArrayList<>(found);
		}

		for (Map.Entry<String, List<String>> entry : chestLoot.entrySet()) {
			if (!state.completed.contains(entry.getKey()) && found.containsAll(entry.getValue())) {
				state.completed.add(entry.getKey());
				changed = true;
				if (server.getPlayerList() != null) {
					server.getPlayerList().broadcastSystemMessage(
							Component.literal("[Challenges] Kisten-Loot-Tabelle "
									+ tableName(entry.getKey()).getString() + " abgeschlossen!"),
							false);
				}
			}
		}

		boolean targetChanged = ensureTarget();
		if (changed || targetChanged) {
			save();
			updateBossBar();
			broadcastState();
		}
	}

	private void scanInventories(Set<String> found) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Inventory inventory = player.getInventory();
			for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
				ItemStack stack = inventory.getItem(slot);
				if (stack.isEmpty()) {
					continue;
				}
				String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
				if (allItemSet.contains(itemId)) {
					found.add(itemId);
				}
			}
		}
	}

	/** Select a specific loot table as the target; global progress is kept. */
	public boolean selectTable(String tableId) {
		if (!chestLoot.containsKey(tableId)) {
			return false;
		}
		state.targetTable = tableId;
		save();
		updateBossBar();
		collectProgress();
		broadcastState();
		return true;
	}

	/** Skip the current target and pick another reachable loot table. */
	public void skipTable() {
		chooseNextTable();
		save();
		updateBossBar();
		broadcastState();
	}

	/** Reset all collected items and completed loot tables. */
	public void resetProgress() {
		state.collected = new ArrayList<>();
		state.completed = new ArrayList<>();
		chooseRandomTarget();
		save();
		updateBossBar();
		collectProgress();
		broadcastState();
	}

	public Component statusComponent() {
		if (state.targetTable == null) {
			return Component.literal("Keine Ziel-Loot-Tabelle ausgewählt.");
		}
		List<String> required = requiredItems();
		Set<String> collected = new HashSet<>(state.collected);
		StringBuilder missing = new StringBuilder();
		for (String item : required) {
			if (!collected.contains(item)) {
				if (!missing.isEmpty()) {
					missing.append(", ");
				}
				missing.append(itemIdToName(item));
			}
		}
		int targetCollected = required.size() - countMissing(required, collected);
		return Component.literal("Ziel-Tabelle: " + tableName(state.targetTable).getString()
				+ " (" + targetCollected + "/" + required.size() + ")"
				+ " | Gesamt: " + totalCollected() + "/" + totalItems() + " Items"
				+ " | Abgeschlossen: " + state.completed.size() + "/" + chestLoot.size()
				+ (missing.isEmpty() ? " | Alle Items gesammelt!" : " | Fehlend: " + missing));
	}

	private static int countMissing(List<String> required, Set<String> collected) {
		int count = 0;
		for (String item : required) {
			if (!collected.contains(item)) {
				count++;
			}
		}
		return count;
	}

	public static Component tableName(String tableId) {
		String path = tableId.startsWith("minecraft:chests/")
				? tableId.substring("minecraft:chests/".length())
				: (tableId.contains(":") ? tableId.substring(tableId.indexOf(':') + 1) : tableId);
		StringBuilder name = new StringBuilder();
		String previous = "";
		for (String segment : path.split("[_/]")) {
			if (segment.isEmpty() || segment.equalsIgnoreCase(previous)) {
				continue;
			}
			if (!name.isEmpty()) {
				name.append(' ');
			}
			name.append(segment.substring(0, 1).toUpperCase(Locale.ROOT))
					.append(segment.substring(1).toLowerCase(Locale.ROOT));
			previous = segment;
		}
		return Component.literal(name.toString());
	}

	private static String itemIdToName(String itemId) {
		return itemId.contains(":") ? itemId.substring(itemId.indexOf(':') + 1) : itemId;
	}

	/** Returns true if a new target had to be chosen. */
	private boolean ensureTarget() {
		if (state.targetTable != null && chestLoot.containsKey(state.targetTable)
				&& !state.completed.contains(state.targetTable)) {
			return false;
		}
		if (state.targetTable == null) {
			chooseRandomTarget();
		} else {
			chooseNextTable();
		}
		save();
		return true;
	}

	private List<String> autoCandidates() {
		List<String> candidates = new ArrayList<>();
		for (String table : SAFE_AUTO_TABLES) {
			if (chestLoot.containsKey(table)) {
				candidates.add(table);
			}
		}
		return candidates;
	}

	private void chooseNextTable() {
		if (chestLoot.isEmpty()) {
			state.targetTable = null;
			return;
		}
		List<String> candidates = candidates(true, true);
		if (candidates.isEmpty()) {
			candidates = candidates(false, true);
		}
		if (candidates.isEmpty()) {
			candidates = candidates(false, false);
		}
		if (candidates.isEmpty()) {
			candidates.addAll(chestLoot.keySet());
		}
		state.targetTable = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
	}

	private void chooseRandomTarget() {
		if (chestLoot.isEmpty()) {
			state.targetTable = null;
			return;
		}
		if (state.completed.isEmpty() && chestLoot.containsKey(FIRST_TARGET)) {
			state.targetTable = FIRST_TARGET;
			return;
		}
		List<String> candidates = candidates(true, false);
		if (candidates.isEmpty()) {
			candidates = candidates(false, false);
		}
		if (candidates.isEmpty()) {
			candidates.addAll(chestLoot.keySet());
		}
		state.targetTable = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
	}

	/** Uncompleted targets first, restricted to safe Overworld tables unless none are left. */
	private List<String> candidates(boolean onlySafe, boolean onlyUncompleted) {
		List<String> candidates = new ArrayList<>();
		for (String table : onlySafe ? autoCandidates() : chestLoot.keySet()) {
			if ((!onlyUncompleted || !state.completed.contains(table))
					&& !table.equals(state.targetTable)) {
				candidates.add(table);
			}
		}
		return candidates;
	}

	private void replaceBossBar() {
		if (bossBar != null) {
			bossBar.removeAllPlayers();
		}
		bossBar = new ServerBossEvent(UUID.nameUUIDFromBytes(Challenges.id("chest_loot_boss_bar").toString().getBytes(StandardCharsets.UTF_8)),
				Component.literal("All & Only Chests"), BossEvent.BossBarColor.YELLOW,
				BossEvent.BossBarOverlay.PROGRESS);
		bossBar.setDarkenScreen(false);
		bossBar.setCreateWorldFog(false);
		bossBar.setPlayBossMusic(false);
	}

	private void addPlayersToBossBar() {
		if (server != null && server.getPlayerList() != null && bossBar != null) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				bossBar.addPlayer(player);
			}
		}
	}

	/** The boss bar shows overall progress across every chest loot table, not just the current one. */
	private void updateBossBar() {
		if (bossBar == null) {
			return;
		}
		if (!isEnabled() || state.targetTable == null) {
			bossBar.setVisible(false);
			return;
		}
		int total = totalItems();
		int collected = totalCollected();
		bossBar.setName(Component.literal("All & Only Chests: " + collected + "/" + total
				+ " Items  |  Ziel: " + tableName(state.targetTable).getString()));
		bossBar.setProgress(total == 0 ? 1.0f : (float) collected / total);
		bossBar.setVisible(true);
	}

	private void broadcastState() {
		if (server != null) {
			ChallengeNetworking.sendState(server);
		}
	}

	private void save() {
		state.setDirty();
	}

	private static Map<String, List<String>> loadChestLoot() {
		Map<String, List<String>> result = new LinkedHashMap<>();
		try (InputStream stream = Challenges.class.getResourceAsStream("/data/challenges/chest_loot.json")) {
			if (stream == null) {
				Challenges.LOGGER.error("Missing resource data/challenges/chest_loot.json");
				return result;
			}
			JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
				List<String> items = new ArrayList<>();
				for (JsonElement element : entry.getValue().getAsJsonArray()) {
					items.add(element.getAsString());
				}
				if (!items.isEmpty()) {
					result.put(entry.getKey(), items);
				}
			}
		} catch (Exception e) {
			Challenges.LOGGER.error("Could not load chest_loot.json: {}", e.toString());
		}
		return result;
	}
}
