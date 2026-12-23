package jurek.bach;

import jurek.bach.challenge.ChallengeConfig;
import jurek.bach.challenge.ChallengeRegistry;
import jurek.bach.challenge.ChallengesCommand;
import jurek.bach.challenge.PlacedBlocks;
import jurek.bach.challenge.mobs.AllAndOnlyMobDropsChallenge;
import jurek.bach.network.ChallengeNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Challenges implements ModInitializer {
	public static final String MOD_ID = "challenges";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ChallengeRegistry.register(AllAndOnlyMobDropsChallenge.INSTANCE);
		ChallengeConfig.load();
		ChallengeNetworking.register();
		CommandRegistrationCallback.EVENT.register(ChallengesCommand::register);

		ServerTickEvents.END_SERVER_TICK.register(AllAndOnlyMobDropsChallenge.INSTANCE::tick);
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			PlacedBlocks.clear();
			AllAndOnlyMobDropsChallenge.INSTANCE.init(server);
		});
		ServerLifecycleEvents.SERVER_STARTED.register(AllAndOnlyMobDropsChallenge.INSTANCE::onServerStarted);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> AllAndOnlyMobDropsChallenge.INSTANCE.stop());
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			AllAndOnlyMobDropsChallenge.INSTANCE.onPlayerJoin(handler.player);
			ChallengeNetworking.sendState(handler.player);
		});

		LOGGER.info("Initialized {} challenge(s)", ChallengeRegistry.all().size());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
