package jurek.bach.client;

import jurek.bach.network.ChestLootStatePayload;
import jurek.bach.network.ChallengeMenuPayload;
import jurek.bach.network.ChallengeTogglePayload;
import jurek.bach.network.MobDropsStatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** Client entrypoint: keeps the latest challenge state and opens the menu on request. */
public class ChallengesClient implements ClientModInitializer {
	public static volatile ChallengeMenuPayload menuState = new ChallengeMenuPayload(false, List.of());
	public static volatile MobDropsStatePayload mobDropsState = new MobDropsStatePayload(
			false, "", List.of(), List.of(), 0, 0);
	public static volatile ChestLootStatePayload chestLootState = new ChestLootStatePayload(
			false, "", List.of(), List.of(), 0, 0, 0, 0);

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ChallengeMenuPayload.TYPE, (payload, context) -> {
			context.client().execute(() -> {
				menuState = new ChallengeMenuPayload(false, payload.challenges());
				if (payload.open()) {
					context.client().gui.setScreen(new ChallengeMenuScreen(menuState));
				} else if (context.client().gui.screen() instanceof ChallengeMenuScreen screen) {
					screen.refresh();
				}
			});
		});

		ClientPlayNetworking.registerGlobalReceiver(ChallengeTogglePayload.TYPE, (payload, context) -> {
			context.client().execute(() -> {
				menuState = updatedMenuState(menuState, payload.challengeId(), payload.enabled());
				if (context.client().gui.screen() instanceof ChallengeMenuScreen screen) {
					screen.refresh();
				}
			});
		});

		ClientPlayNetworking.registerGlobalReceiver(MobDropsStatePayload.TYPE, (payload, context) -> {
			context.client().execute(() -> mobDropsState = payload);
		});

		ClientPlayNetworking.registerGlobalReceiver(ChestLootStatePayload.TYPE, (payload, context) -> {
			context.client().execute(() -> chestLootState = payload);
		});
	}

	public static void requestToggle(String challengeId, boolean enabled) {
		ClientPlayNetworking.send(new ChallengeTogglePayload(challengeId, enabled));
	}

	private static ChallengeMenuPayload updatedMenuState(ChallengeMenuPayload current, String id, boolean enabled) {
		List<ChallengeMenuPayload.Entry> entries = new ArrayList<>();
		for (ChallengeMenuPayload.Entry entry : current.challenges()) {
			entries.add(entry.id().equals(id)
					? new ChallengeMenuPayload.Entry(entry.id(), enabled, entry.name(), entry.description(), entry.category())
					: entry);
		}
		return new ChallengeMenuPayload(false, entries);
	}

	public static Minecraft client() {
		return Minecraft.getInstance();
	}
}
