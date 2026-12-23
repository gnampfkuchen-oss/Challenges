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

	public static void render(GuiGraphicsExtractor extractor) {
		MobDropsStatePayload state = ChallengesClient.mobDropsState;
		if (!state.active() || state.targetMob() == null || state.targetMob().isEmpty()) {
			return;
		}
		if (ChallengesClient.client().level == null || ChallengesClient.client().player == null) {
			return;
		}
		Font font = ChallengesClient.client().font;
		List<String> required = state.requiredDrops();
		Set<String> collected = new HashSet<>(state.collectedDrops());
		collected.retainAll(required);

		String mobName = Component.translatable("entity." + state.targetMob().replace(':', '.')).getString();
		String heading = mobName + "  " + collected.size() + "/" + required.size();

		int nameWidth = font.width(heading);
		for (String itemId : required) {
			nameWidth = Math.max(nameWidth, font.width(displayName(itemId)) + 4);
		}
		int panelWidth = Math.min(220, Math.max(130, nameWidth + 36));
		int rowHeight = 14;
		int maxRows = Math.max(0, (extractor.guiHeight() - 34) / rowHeight);
		int visibleRows = Math.min(required.size(), maxRows);
		int panelHeight = 22 + visibleRows * rowHeight + 6;
		int x = extractor.guiWidth() - panelWidth - 6;
		int y = 6;

		extractor.fill(x, y, x + panelWidth, y + panelHeight, 0x90000000);
		extractor.fill(x, y, x + panelWidth, y + 19, 0xBB202020);
		extractor.text(font, heading, x + 6, y + 5, 0xFFFFFF55);

		for (int i = 0; i < visibleRows; i++) {
			String itemId = required.get(i);
			boolean has = collected.contains(itemId);
			int rowY = y + 22 + i * rowHeight;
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
	}

	private static ItemStack itemStack(String itemId) {
		Identifier id = Identifier.tryParse(itemId);
		if (id == null) {
			return ItemStack.EMPTY;
		}
		Item item = BuiltInRegistries.ITEM.getValue(id);
		return item == null ? ItemStack.EMPTY : new ItemStack(item);
	}

	private static String displayName(String itemId) {
		String shortId = itemId.contains(":") ? itemId.substring(itemId.indexOf(':') + 1) : itemId;
		String key = "item." + itemId.replace(':', '.');
		String translated = Component.translatable(key).getString();
		return translated.equals(key) ? shortId : translated;
	}
}
