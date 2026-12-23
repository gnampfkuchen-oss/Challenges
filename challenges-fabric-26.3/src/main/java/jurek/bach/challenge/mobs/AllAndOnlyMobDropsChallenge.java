package jurek.bach.challenge.mobs;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jurek.bach.Challenges;
import jurek.bach.challenge.Challenge;
import jurek.bach.challenge.ChallengeConfig;
import jurek.bach.network.ChallengeNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * First challenge: "All & Only Mob Drops" (inspired by BastiGHG).
 *
 * <p>Only mobs and blocks placed by players drop items. Always exactly one mob is the target;
 * all of its possible drops must be collected before the next target is chosen automatically.</p>
 *
 * <p>Anti-softlock rules:</p>
 * <ul>
 *   <li>Collected drops are remembered for the lifetime of the current target, so consuming or
 *       spending an item (food, pearls, crafting) never revokes progress.</li>
 *   <li>Automatic targets are restricted to Overworld mobs that are reachable without Nether/End
 *       access or crafted summons, ordered by resource dependencies (iron before fire-based smelt
 *       drops).</li>
 *   <li>All other mobs remain selectable manually via {@code /challenges mob select}, and
 *       {@code /challenges mob skip} always allows escaping a manual dead end.</li>
 * </ul>
 */
public final class AllAndOnlyMobDropsChallenge implements Challenge {
	public static final AllAndOnlyMobDropsChallenge INSTANCE = new AllAndOnlyMobDropsChallenge();
	private static final String CONFIG_SECTION = "all_and_only_mob_drops";

	/**
	 * Mobs auto-selected during a normal run. Everything else in {@code mob_drops.json} can still
	 * be chosen manually once the player has unlocked the required dimension/structures.
	 */
	private static final Set<String> SAFE_AUTO_MOBS = Set.of(
			"minecraft:iron_golem",
			"minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager",
			"minecraft:skeleton", "minecraft:stray", "minecraft:bogged", "minecraft:parched",
			"minecraft:spider", "minecraft:cave_spider", "minecraft:creeper", "minecraft:slime",
			"minecraft:enderman", "minecraft:phantom", "minecraft:witch",
			"minecraft:cat", "minecraft:parrot",
			"minecraft:horse", "minecraft:donkey", "minecraft:mule",
			"minecraft:llama", "minecraft:trader_llama",
			"minecraft:squid", "minecraft:glow_squid",
			"minecraft:pufferfish", "minecraft:tropical_fish",
			"minecraft:cod", "minecraft:salmon", "minecraft:dolphin", "minecraft:polar_bear",
			"minecraft:cow", "minecraft:mooshroom", "minecraft:pig", "minecraft:chicken",
			"minecraft:sheep", "minecraft:rabbit", "minecraft:panda", "minecraft:camel_husk");

	/** Mobs whose drops provide iron ingots, needed to make a lava bucket for fire kills. */
	private static final Set<String> IRON_SOURCES = Set.of(
			"minecraft:iron_golem", "minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager");

	/** Drops that require the mob to die on fire (or a smelts_loot weapon). */
	private static final Set<String> SMELTED_DROPS = Set.of(
			"minecraft:baked_potato", "minecraft:cooked_beef", "minecraft:cooked_chicken",
			"minecraft:cooked_cod", "minecraft:cooked_mutton", "minecraft:cooked_porkchop",
			"minecraft:cooked_rabbit", "minecraft:cooked_salmon");

	private static final String FIRST_TARGET = "minecraft:iron_golem";

	private final Map<String, List<String>> mobDrops;
	private MinecraftServer server;
	private ServerBossEvent bossBar;
	private State state = new State();
	private int tickCounter;

	private AllAndOnlyMobDropsChallenge() {
		mobDrops = loadMobDrops();
	}

	@Override
	public String id() {
		return "all_and_only_mob_drops";
	}

	@Override
	public Component displayName() {
		return Component.literal("All & Only Mob Drops");
	}

	@Override
	public Component description() {
		return Component.literal("Nur Mobs und selbst platzierte Blöcke droppen Items. Sammle alle Drops des aktuellen Ziel-Mobs, um den nächsten freizuschalten.");
	}

	@Override
	public String category() {
		return "Mobs";
	}

	public Map<String, List<String>> mobDrops() {
		return Collections.unmodifiableMap(mobDrops);
	}

	public boolean isKnownMob(String mobId) {
		return mobDrops.containsKey(mobId);
	}

	/**
	 * Whether a mob may currently drop items: only the active target mob ("working on it")
	 * and mobs whose drops have already been completed ("already finished").
	 */
	public boolean isMobLootAllowed(String mobId) {
		if (!isEnabled()) {
			return true;
		}
		if (mobId == null) {
			return false;
		}
		return mobId.equals(state.targetMob) || state.completed.contains(mobId);
	}

	public boolean isMobCompleted(String mobId) {
		return state.completed.contains(mobId);
	}

	public String targetMob() {
		return state.targetMob;
	}

	public List<String> requiredDrops() {
		return state.targetMob == null ? List.of() : mobDrops.getOrDefault(state.targetMob, List.of());
	}

	public List<String> collectedDrops() {
		return List.copyOf(state.collected);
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
		State loaded = ChallengeConfig.read(CONFIG_SECTION, State.class, null);
		this.state = loaded != null ? loaded : new State();
		if (state.collected == null) {
			state.collected = new ArrayList<>();
		} else {
			// Deduplicate and drop entries that no longer belong to a valid target.
			state.collected = new ArrayList<>(new LinkedHashSet<>(state.collected));
		}
		if (state.completed == null) {
			state.completed = new ArrayList<>();
		} else {
			state.completed = new ArrayList<>(new LinkedHashSet<>(state.completed));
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
		// Items held by a player who was offline are counted immediately on join.
		if (isEnabled()) {
			collectProgress();
		}
		ChallengeNetworking.sendState(player);
	}

	/** Called every server tick; remembers required drops seen in online players' inventories. */
	public void tick(MinecraftServer server) {
		if (this.server != server) {
			this.server = server;
		}
		if (!isEnabled() || state.targetMob == null) {
			return;
		}
		if (++tickCounter % 10 != 0) {
			return;
		}
		collectProgress();
	}

	/**
	 * Adds every required item found in online inventories to the lifetime-collected set.
	 * Progress never decreases: consuming, crafting, placing or despawning an item cannot
	 * softlock the current target.
	 */
	private void collectProgress() {
		if (!isEnabled() || state.targetMob == null || server == null || server.getPlayerList() == null) {
			return;
		}
		List<String> required = requiredDrops();
		if (required.isEmpty()) {
			return;
		}
		Set<String> found = new HashSet<>(state.collected);
		found.retainAll(required);
		int before = found.size();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Inventory inventory = player.getInventory();
			for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
				ItemStack stack = inventory.getItem(slot);
				if (stack.isEmpty()) {
					continue;
				}
				String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
				if (required.contains(itemId)) {
					found.add(itemId);
				}
			}
		}

		if (found.size() != before) {
			state.collected = new ArrayList<>(found);
			save();
			updateBossBar();
			broadcastState();
		}

		// Chain-completion: the next target's drops may already be in a player's inventory.
		int limit = mobDrops.size() + 1;
		boolean chainChanged = false;
		while (found.containsAll(required) && limit-- > 0) {
			completeCurrentMob();
			if (state.targetMob == null) {
				break;
			}
			required = requiredDrops();
			if (required.isEmpty()) {
				break;
			}
			found = new HashSet<>(state.collected);
			found.retainAll(required);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Inventory inventory = player.getInventory();
				for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
					ItemStack stack = inventory.getItem(slot);
					if (!stack.isEmpty()) {
						String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
						if (required.contains(itemId)) {
							found.add(itemId);
						}
					}
				}
			}
			if (!found.isEmpty()) {
				state.collected = new ArrayList<>(found);
				save();
				chainChanged = true;
			}
		}
		if (chainChanged) {
			updateBossBar();
			broadcastState();
		}
	}

	private void completeCurrentMob() {
		String finished = state.targetMob;
		if (finished == null) {
			return;
		}
		if (!state.completed.contains(finished)) {
			state.completed.add(finished);
		}
		if (server != null && server.getPlayerList() != null) {
			int total = requiredDrops().size();
			server.getPlayerList().broadcastSystemMessage(
					Component.literal("[Challenges] Ziel-Mob " + mobName(finished).getString()
							+ " abgeschlossen (" + total + "/" + total + " Drops)!"),
					false);
		}
		chooseNextMob();
		updateBossBar();
		broadcastState();
	}

	/** Select a specific mob as the target; resets drop progress. */
	public boolean selectMob(String mobId) {
		if (!mobDrops.containsKey(mobId)) {
			return false;
		}
		state.targetMob = mobId;
		state.collected = new ArrayList<>();
		save();
		updateBossBar();
		collectProgress();
		broadcastState();
		return true;
	}

	/** Skip the current target and pick another reachable mob. */
	public void skipMob() {
		chooseNextMob();
		updateBossBar();
		collectProgress();
		broadcastState();
	}

	/** Reset drop progress and the list of completed mobs. */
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
		if (state.targetMob == null) {
			return Component.literal("Kein Ziel-Mob ausgewählt.");
		}
		List<String> required = requiredDrops();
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
		return Component.literal("Ziel-Mob: " + mobName(state.targetMob).getString()
				+ " | Fortschritt: " + collected.size() + "/" + required.size()
				+ " | Abgeschlossen: " + state.completed.size() + "/" + mobDrops.size()
				+ (missing.isEmpty() ? " | Alle Drops gesammelt!" : " | Fehlend: " + missing));
	}

	private String itemIdToName(String itemId) {
		return itemId.contains(":") ? itemId.substring(itemId.indexOf(':') + 1) : itemId;
	}

	private Component mobName(String mobId) {
		return Component.translatable("entity." + mobId.replace(':', '.'));
	}

	private void ensureTarget() {
		if (state.targetMob != null && mobDrops.containsKey(state.targetMob)) {
			return;
		}
		chooseRandomTarget();
		save();
	}

	/**
	 * Mobs that can be completed from a fresh world without Nether/End portals, raids or crafted
	 * summons. Fire-based cooked drops are withheld until an iron source has been completed,
	 * because making a lava bucket (the only reliable early fire source) requires iron ingots.
	 */
	private List<String> autoCandidates() {
		List<String> candidates = new ArrayList<>();
		boolean hasIron = false;
		for (String completed : state.completed) {
			if (IRON_SOURCES.contains(completed)) {
				hasIron = true;
				break;
			}
		}
		for (String mob : SAFE_AUTO_MOBS) {
			List<String> drops = mobDrops.get(mob);
			if (drops == null || drops.isEmpty()) {
				continue;
			}
			if (!hasIron) {
				boolean needsFire = false;
				for (String drop : drops) {
					if (SMELTED_DROPS.contains(drop)) {
						needsFire = true;
						break;
					}
				}
				if (needsFire) {
					continue;
				}
			}
			candidates.add(mob);
		}
		return candidates;
	}

	private void chooseNextMob() {
		state.collected = new ArrayList<>();
		if (mobDrops.isEmpty()) {
			state.targetMob = null;
			save();
			return;
		}
		List<String> candidates = new ArrayList<>();
		for (String mob : autoCandidates()) {
			if (!state.completed.contains(mob) && !mob.equals(state.targetMob)) {
				candidates.add(mob);
			}
		}
		if (candidates.isEmpty()) {
			// All reachable mobs are done: allow repeats rather than stalling on an unreachable one.
			state.completed.clear();
			for (String mob : autoCandidates()) {
				if (!mob.equals(state.targetMob)) {
					candidates.add(mob);
				}
			}
		}
		if (candidates.isEmpty()) {
			candidates.addAll(autoCandidates());
		}
		if (candidates.isEmpty()) {
			candidates.addAll(mobDrops.keySet());
			candidates.remove(state.targetMob);
		}
		if (candidates.isEmpty()) {
			candidates.addAll(mobDrops.keySet());
		}
		state.targetMob = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
		save();
	}

	private void chooseRandomTarget() {
		state.collected = new ArrayList<>();
		if (mobDrops.isEmpty()) {
			state.targetMob = null;
			return;
		}
		if (state.completed.isEmpty() && mobDrops.containsKey(FIRST_TARGET)) {
			state.targetMob = FIRST_TARGET;
			return;
		}
		List<String> candidates = new ArrayList<>();
		for (String mob : autoCandidates()) {
			if (!state.completed.contains(mob)) {
				candidates.add(mob);
			}
		}
		if (candidates.isEmpty()) {
			candidates.addAll(autoCandidates());
		}
		if (candidates.isEmpty()) {
			candidates.addAll(mobDrops.keySet());
		}
		state.targetMob = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
	}

	private void replaceBossBar() {
		if (bossBar != null) {
			bossBar.removeAllPlayers();
		}
		bossBar = new ServerBossEvent(UUID.nameUUIDFromBytes(Challenges.id("mob_drops_boss_bar").toString().getBytes(StandardCharsets.UTF_8)),
				Component.literal("All & Only Mob Drops"), BossEvent.BossBarColor.GREEN,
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

	private void updateBossBar() {
		if (bossBar == null) {
			return;
		}
		if (!isEnabled() || state.targetMob == null) {
			bossBar.setVisible(false);
			return;
		}
		List<String> required = requiredDrops();
		Set<String> collected = new HashSet<>(state.collected);
		collected.retainAll(required);
		bossBar.setName(Component.literal("Ziel-Mob: " + mobName(state.targetMob).getString()
				+ "  (" + collected.size() + "/" + required.size() + " Drops)"));
		bossBar.setProgress(required.isEmpty() ? 1.0f : (float) collected.size() / required.size());
		bossBar.setVisible(true);
	}

	private void broadcastState() {
		if (server != null) {
			ChallengeNetworking.sendState(server);
		}
	}

	private void save() {
		ChallengeConfig.write(CONFIG_SECTION, state);
	}

	private static Map<String, List<String>> loadMobDrops() {
		Map<String, List<String>> result = new LinkedHashMap<>();
		try (InputStream stream = Challenges.class.getResourceAsStream("/data/challenges/mob_drops.json")) {
			if (stream == null) {
				Challenges.LOGGER.error("Missing resource data/challenges/mob_drops.json");
				return result;
			}
			JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
				List<String> drops = new ArrayList<>();
				for (JsonElement element : entry.getValue().getAsJsonArray()) {
					drops.add(element.getAsString());
				}
				if (!drops.isEmpty()) {
					result.put(entry.getKey(), drops);
				}
			}
		} catch (Exception e) {
			Challenges.LOGGER.error("Could not load mob_drops.json: {}", e.toString());
		}
		return result;
	}

	/** Persisted state of the current challenge run. */
	public static final class State {
		public String targetMob;
		public List<String> collected = new ArrayList<>();
		public List<String> completed = new ArrayList<>();
	}
}
