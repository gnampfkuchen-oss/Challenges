package jurek.bach.network;

import jurek.bach.challenge.ChallengeRegistry;
import jurek.bach.challenge.chests.AllAndOnlyChestsChallenge;
import jurek.bach.challenge.mobs.AllAndOnlyMobDropsChallenge;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/** Registers custom payloads and keeps client state in sync with the server. */
public final class ChallengeNetworking {
	private ChallengeNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(ChallengeTogglePayload.TYPE, ChallengeTogglePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChallengeMenuPayload.TYPE, ChallengeMenuPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChallengeTogglePayload.TYPE, ChallengeTogglePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MobDropsStatePayload.TYPE, MobDropsStatePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChestLootStatePayload.TYPE, ChestLootStatePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ChallengeTogglePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
				return;
			}
			ChallengeRegistry.get(payload.challengeId()).ifPresent(challenge -> {
				if (challenge.isEnabled() == payload.enabled()) {
					return;
				}
				challenge.setEnabled(payload.enabled());
				sendState(context.server());
			});
		});
	}

	/** Send full challenge state to one player (on join). */
	public static void sendState(ServerPlayer player) {
		ServerPlayNetworking.send(player, ChallengeMenuPayload.snapshot(false));
		ServerPlayNetworking.send(player, mobDropsState());
		ServerPlayNetworking.send(player, chestLootState());
	}

	/** Broadcast challenge state to every player on the server. */
	public static void sendState(MinecraftServer server) {
		if (server == null || server.getPlayerList() == null) {
			return;
		}
		ChallengeMenuPayload menu = ChallengeMenuPayload.snapshot(false);
		MobDropsStatePayload mobDrops = mobDropsState();
		ChestLootStatePayload chestLoot = chestLootState();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, menu);
			ServerPlayNetworking.send(player, mobDrops);
			ServerPlayNetworking.send(player, chestLoot);
		}
	}

	private static MobDropsStatePayload mobDropsState() {
		AllAndOnlyMobDropsChallenge challenge = AllAndOnlyMobDropsChallenge.INSTANCE;
		return new MobDropsStatePayload(
				challenge.isEnabled(),
				challenge.targetMob(),
				challenge.requiredDrops(),
				challenge.collectedDrops(),
				challenge.completedCount(),
				challenge.mobDrops().size());
	}

	private static ChestLootStatePayload chestLootState() {
		AllAndOnlyChestsChallenge challenge = AllAndOnlyChestsChallenge.INSTANCE;
		return new ChestLootStatePayload(
				challenge.isEnabled(),
				challenge.targetTable(),
				challenge.requiredItems(),
				challenge.collectedItems(),
				challenge.totalCollected(),
				challenge.totalItems(),
				challenge.completedCount(),
				challenge.chestLoot().size());
	}
}
