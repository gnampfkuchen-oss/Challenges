package jurek.bach.challenges;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ClientModInitializer;

import jurek.bach.challenges.network.ChallengesModVariables;
import jurek.bach.challenges.init.ChallengesModOverlays;

@Environment(EnvType.CLIENT)
public class ChallengesModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Start of user code block mod constructor
		// End of user code block mod constructor
		ChallengesModOverlays.clientLoad();
		ClientPlayNetworking.registerGlobalReceiver(ChallengesModVariables.SavedDataSyncMessage.TYPE, ChallengesModVariables.SavedDataSyncMessage::handleData);
		// Start of user code block mod init
		// End of user code block mod init
	}
	// Start of user code block mod methods
	// End of user code block mod methods
}