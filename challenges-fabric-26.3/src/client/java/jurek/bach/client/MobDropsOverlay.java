package jurek.bach.client;

import jurek.bach.network.MobDropsStatePayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Top-right overlay listing the current target mob's drops (coloured when collected, grey when missing). */
public final class MobDropsOverlay {
	private MobDropsOverlay() {
	}

	/** Renders the overlay and returns the y coordinate directly below it (0 when hidden). */
	public static int render(GuiGraphicsExtractor extractor) {
		MobDropsStatePayload state = ChallengesClient.mobDropsState;
		if (!state.active() || state.targetMob() == null || state.targetMob().isEmpty()) {
			return 0;
		}
		if (ChallengesClient.client().level == null || ChallengesClient.client().player == null) {
			return 0;
		}
		List<String> required = state.requiredDrops();
		Set<String> collected = new HashSet<>(state.collectedDrops());
		collected.retainAll(required);

		String mobName = Component.translatable("entity." + state.targetMob().replace(':', '.')).getString();
		return renderPanel(extractor, mobName + "  " + collected.size() + "/" + required.size(),
				null, -1, required, collected, 6, 220);
	}

	/** Shared panel layout used by all progress overlays. */
	static int renderPanel(GuiGraphicsExtractor extractor, String heading, String subtitle,
			float progress, List<String> required, Set<String> collected, int y, int maxWidth) {
		Font font = ChallengesClient.client().font;
		int nameWidth = font.width(heading);
		if (subtitle != null) {
			nameWidth = Math.max(nameWidth, font.width(subtitle));
		}
		for (String itemId : required) {
			nameWidth = Math.max(nameWidth, font.width(displayName(itemId)) + 4);
		}
		int panelWidth = Math.min(maxWidth, Math.max(130, nameWidth + 36));
		heading = truncate(font, heading, panelWidth - 12);
		if (subtitle != null) {
			subtitle = truncate(font, subtitle, panelWidth - 12);
		}
		int headerHeight = subtitle == null ? 19 : 34;
		int rowHeight = 14;
		int rowsTop = y + headerHeight + 3;
		int maxRows = Math.max(0, (extractor.guiHeight() - rowsTop - 6) / rowHeight);
		int visibleRows = Math.min(required.size(), maxRows);
		int panelHeight = headerHeight + 3 + visibleRows * rowHeight + 6;
		int x = extractor.guiWidth() - panelWidth - 6;

		extractor.fill(x, y, x + panelWidth, y + panelHeight, 0x90000000);
		extractor.fill(x, y, x + panelWidth, y + headerHeight, 0xBB202020);
		extractor.text(font, heading, x + 6, y + 5, 0xFFFFFF55);
		if (subtitle != null) {
			extractor.text(font, subtitle, x + 6, y + 17, 0xFFCCCCCC);
			if (progress >= 0) {
				int barX = x + 6;
				int barWidth = panelWidth - 12;
				extractor.fill(barX, y + 29, barX + barWidth, y + 32, 0xFF333333);
				extractor.fill(barX, y + 29,
						barX + (int) (barWidth * Math.min(1.0f, Math.max(0.0f, progress))),
						y + 32, 0xFF55DD55);
			}
		}

		for (int i = 0; i < visibleRows; i++) {
			String itemId = required.get(i);
			boolean has = collected.contains(itemId);
			int rowY = rowsTop + i * rowHeight;
			extractor.fill(x + 4, rowY, x + panelWidth - 4, rowY + 13,
					has ? 0x55338833 : 0x55222222);

			ItemStack stack = itemStack(itemId);
			if (!stack.isEmpty()) {
				extractor.item(stack, x + 6, rowY - 2);
				if (!has) {
					extractor.fill(x + 6, rowY - 2, x + 22, rowY + 14, 0xAA555555);
				}
			}
			extractor.text(font, displayName(itemId), x + 25, rowY + 2,
					has ? 0xFF55FF55 : 0xFF999999);
		}
		return y + panelHeight + 4;
	}

	private static String truncate(Font font, String text, int maxWidth) {
		while (font.width(text) > maxWidth && text.length() > 1) {
			text = text.substring(0, text.length() - 1);
		}
		return text;
	}

	static ItemStack itemStack(String itemId) {
		Identifier id = Identifier.tryParse(itemId);
		if (id == null) {
			return ItemStack.EMPTY;
		}
		Item item = BuiltInRegistries.ITEM.getValue(id);
		return item == null ? ItemStack.EMPTY : new ItemStack(item);
	}

	static String displayName(String itemId) {
		String shortId = itemId.contains(":") ? itemId.substring(itemId.indexOf(':') + 1) : itemId;
		String key = "item." + itemId.replace(':', '.');
		String translated = Component.translatable(key).getString();
		return translated.equals(key) ? shortId : translated;
	}
}
