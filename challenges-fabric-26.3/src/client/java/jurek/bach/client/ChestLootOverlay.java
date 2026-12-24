package jurek.bach.client;

import jurek.bach.challenge.chests.AllAndOnlyChestsChallenge;
import jurek.bach.network.ChestLootStatePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Top-right overlay showing overall chest-loot progress and the current target loot table. */
public final class ChestLootOverlay {
	private ChestLootOverlay() {
	}

	/** Renders below the mob-drops overlay when both challenges are active. */
	public static void render(GuiGraphicsExtractor extractor, int yOffset) {
		ChestLootStatePayload state = ChallengesClient.chestLootState;
		if (!state.active() || state.targetTable() == null || state.targetTable().isEmpty()) {
			return;
		}
		if (ChallengesClient.client().level == null || ChallengesClient.client().player == null) {
			return;
		}
		List<String> required = state.requiredItems();
		Set<String> collected = new HashSet<>(state.collectedItems());
		collected.retainAll(required);

		float progress = state.totalItems() == 0 ? 1.0f
				: (float) state.totalCollected() / state.totalItems();
		String heading = "Gesamt " + state.totalCollected() + "/" + state.totalItems()
				+ " Items  (" + state.completedCount() + "/" + state.totalTables() + " Tabellen)";
		String subtitle = "Ziel: " + AllAndOnlyChestsChallenge.tableName(state.targetTable()).getString()
				+ "  " + collected.size() + "/" + required.size();
		MobDropsOverlay.renderPanel(extractor, heading, subtitle, progress,
				required, collected, yOffset == 0 ? 6 : yOffset, 260);
	}
}
