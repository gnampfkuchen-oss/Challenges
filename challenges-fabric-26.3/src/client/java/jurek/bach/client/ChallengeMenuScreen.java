package jurek.bach.client;

import jurek.bach.network.ChallengeMenuPayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** In-game menu with category tabs, live search and individual challenge toggles. */
public class ChallengeMenuScreen extends Screen {
	private static final int PANEL_WIDTH = 440;
	private static final int ROW_HEIGHT = 44;

	private ChallengeMenuPayload state;
	private EditBox searchBox;
	private String category = "Alle";
	private String searchText = "";
	private int scroll;

	public ChallengeMenuScreen(ChallengeMenuPayload state) {
		super(Component.literal("Challenges"));
		this.state = state;
	}

	public void refresh() {
		this.state = ChallengesClient.menuState;
		rebuildWidgets();
	}

	@Override
	protected void init() {
		super.init();
		int left = (width - PANEL_WIDTH) / 2;
		int top = Math.max(20, (height - 320) / 2);

		Set<String> categories = new LinkedHashSet<>();
		categories.add("Alle");
		for (ChallengeMenuPayload.Entry entry : state.challenges()) {
			categories.add(entry.category());
		}
		if (!categories.contains(category)) {
			category = "Alle";
		}

		// Added first so keyboard focus returns here after rebuildWidgets() while typing.
		EditBox search = new EditBox(font, left, top + 60, PANEL_WIDTH - 52, 22, Component.literal("Suche"));
		search.setValue(searchText);
		search.setHint(Component.literal("Challenges durchsuchen..."));
		search.setResponder(text -> {
			if (searchText.equals(text)) {
				return;
			}
			searchText = text;
			scroll = 0;
			rebuildWidgets();
		});
		searchBox = addRenderableWidget(search);

		int tabX = left;
		for (String cat : categories) {
			int tabWidth = Math.max(54, font.width(cat) + 20);
			addRenderableWidget(Button.builder(Component.literal(cat), btn -> {
				category = cat;
				scroll = 0;
				rebuildWidgets();
			}).pos(tabX, top + 30).size(tabWidth, 22).build());
			tabX += tabWidth + 4;
		}

		List<ChallengeMenuPayload.Entry> visible = filtered();
		int listTop = top + 92;
		int listHeight = Math.max(ROW_HEIGHT, Math.min(240, height - listTop - 50));
		int maxRows = Math.max(1, listHeight / ROW_HEIGHT);
		int maxScroll = Math.max(0, visible.size() - maxRows);
		scroll = Math.min(scroll, maxScroll);

		for (int i = 0; i < maxRows && scroll + i < visible.size(); i++) {
			ChallengeMenuPayload.Entry entry = visible.get(scroll + i);
			int rowY = listTop + i * ROW_HEIGHT;
			boolean enabled = entry.enabled();
			Component label = Component.literal(enabled ? "[AN]  " : "[AUS] ")
					.withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED)
					.append(Component.literal(entry.name()).withStyle(ChatFormatting.WHITE));
			addRenderableWidget(Button.builder(label, btn -> {
				ChallengesClient.requestToggle(entry.id(), !enabled);
			}).pos(left, rowY).size(PANEL_WIDTH, 20).build());

			int descriptionY = rowY + 21;
			addRenderableOnly((Renderable) (extractor, x, y, delta) -> {
				String desc = entry.description();
				while (font.width(desc) > PANEL_WIDTH - 12 && desc.length() > 1) {
					desc = desc.substring(0, desc.length() - 1);
				}
				extractor.text(font, desc, left + 6, descriptionY, 0xAAAAAA);
			});
		}

		if (maxScroll > 0) {
			addRenderableWidget(Button.builder(Component.literal("▲"), btn -> scroll = Math.max(0, scroll - 1))
					.pos(left + PANEL_WIDTH - 22, top + 60).size(22, 22).build());
			addRenderableWidget(Button.builder(Component.literal("▼"), btn -> scroll = Math.min(maxScroll, scroll + 1))
					.pos(left + PANEL_WIDTH - 48, top + 60).size(22, 22).build());
		}

		addRenderableWidget(Button.builder(Component.literal("Fertig"), btn -> onClose())
				.pos(left + PANEL_WIDTH / 2 - 50, listTop + listHeight + 6)
				.size(100, 22).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float tickDelta) {
		int left = (width - PANEL_WIDTH) / 2;
		int top = Math.max(20, (height - 320) / 2);
		int listTop = top + 92;
		int listHeight = Math.max(ROW_HEIGHT, Math.min(240, height - listTop - 50));
		extractor.fill(left - 10, top - 10, left + PANEL_WIDTH + 10,
				listTop + listHeight + 34, 0xDD202025);
		extractor.text(font, "Challenges", left, top + 8, 0xFFFFFF55);
		super.extractRenderState(extractor, mouseX, mouseY, tickDelta);
	}

	private List<ChallengeMenuPayload.Entry> filtered() {
		String query = searchText.trim().toLowerCase(Locale.ROOT);
		List<ChallengeMenuPayload.Entry> result = new ArrayList<>();
		for (ChallengeMenuPayload.Entry entry : state.challenges()) {
			if (!"Alle".equals(category) && !category.equals(entry.category())) {
				continue;
			}
			if (!query.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(query)
					&& !entry.id().toLowerCase(Locale.ROOT).contains(query)
					&& !entry.description().toLowerCase(Locale.ROOT).contains(query)) {
				continue;
			}
			result.add(entry);
		}
		return result;
	}

	@Override
	protected void setInitialFocus() {
		if (searchBox != null) {
			setInitialFocus(searchBox);
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}
}
