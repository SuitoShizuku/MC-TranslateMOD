package com.mctranslatemod.config.gui;

import com.mctranslatemod.config.LanguageRegistry;
import com.mctranslatemod.translate.TranslationService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

// ADD: Searchable language picker sub-screen for source and target languages
public class LanguageSelectSubScreen extends Screen {
	private static final Pattern CUSTOM_CODE_PATTERN = Pattern.compile("^[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})?$");
	private static final int HEADER_HEIGHT = 44;
	private static final int FOOTER_HEIGHT = 36;

	private final Screen parent;
	private final Mode mode;
	private final String initialCode;
	private final Consumer<String> onSelect;
	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);

	private @Nullable EditBox searchBox;
	private @Nullable LanguageList languageList;
	private String currentFilter = "";

	public LanguageSelectSubScreen(Screen parent, Mode mode, String currentCode, Consumer<String> onSelect) {
		super(Component.translatable(
			mode == Mode.SOURCE
				? "mctranslatemod.lang_select.source_title"
				: "mctranslatemod.lang_select.target_title"
		));
		this.parent = parent;
		this.mode = mode;
		this.initialCode = currentCode;
		this.onSelect = onSelect;
	}

	@Override
	protected void init() {
		LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(this.title, this.font));

		this.searchBox = header.addChild(new EditBox(this.font, 0, 0, 220, 16, Component.empty()));
		this.searchBox.setMaxLength(64);
		this.searchBox.setHint(Component.translatable("mctranslatemod.lang_select.search_hint").withStyle(EditBox.SEARCH_HINT_STYLE));
		this.searchBox.setValue(this.currentFilter);
		this.searchBox.setResponder(query -> {
			this.currentFilter = query;
			if (this.languageList != null) {
				this.languageList.rebuildEntries(query);
			}
		});

		this.languageList = this.layout.addToContents(new LanguageList(this.minecraft));
		this.languageList.rebuildEntries(this.currentFilter);

		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("mctranslatemod.lang_select.select"), button -> this.confirmSelection()).width(110).build());
		footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(110).build());

		this.layout.visitWidgets(this::addRenderableWidget);
		this.repositionElements();
	}

	@Override
	protected void setInitialFocus() {
		if (this.searchBox != null) {
			this.setInitialFocus(this.searchBox);
		} else {
			super.setInitialFocus();
		}
	}

	@Override
	protected void repositionElements() {
		this.layout.arrangeElements();
		if (this.languageList != null) {
			this.languageList.updateSize(this.width, this.layout);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	private void confirmSelection() {
		if (this.languageList != null && this.languageList.getSelected() != null) {
			this.onSelect.accept(this.languageList.getSelected().code);
		}
		this.minecraft.gui.setScreen(this.parent);
	}

	private boolean isJapaneseClient() {
		return this.minecraft.getLanguageManager() != null
			&& this.minecraft.getLanguageManager().getSelected().toLowerCase(Locale.ROOT).startsWith("ja");
	}

	public enum Mode {
		SOURCE,
		TARGET
	}

	// ADD: Scrollable ObjectSelectionList for languages
	private class LanguageList extends ObjectSelectionList<LanguageList.Entry> {
		public LanguageList(Minecraft minecraft) {
			super(minecraft, LanguageSelectSubScreen.this.width, LanguageSelectSubScreen.this.height - HEADER_HEIGHT - FOOTER_HEIGHT, HEADER_HEIGHT, 20);
		}

		public void rebuildEntries(String filter) {
			String normalizedFilter = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
			boolean preferJapanese = LanguageSelectSubScreen.this.isJapaneseClient();
			List<Entry> entries = new ArrayList<>();
			boolean exactMatchFound = false;

			if (LanguageSelectSubScreen.this.mode == Mode.SOURCE) {
				String autoCode = LanguageRegistry.AUTO_SOURCE;
				Component autoLabel = Component.translatable("mctranslatemod.lang_select.auto_description");
				if (matchesFilter(normalizedFilter, autoCode, autoLabel.getString(), "auto detect 自動検出")) {
					entries.add(new Entry(autoCode, autoLabel));
				}
				if (autoCode.equalsIgnoreCase(normalizedFilter)) {
					exactMatchFound = true;
				}
			} else {
				String clientCode = LanguageRegistry.FOLLOW_CLIENT_TARGET;
				String resolvedClientLang = TranslationService.resolveCurrentTargetLanguage(clientCode);
				Component clientLabel = Component.translatable("mctranslatemod.lang_select.client_description", resolvedClientLang);
				if (matchesFilter(normalizedFilter, clientCode, clientLabel.getString(), "follow game language 言語設定に従う")) {
					entries.add(new Entry(clientCode, clientLabel));
				}
				if (clientCode.equalsIgnoreCase(normalizedFilter)) {
					exactMatchFound = true;
				}
			}

			for (LanguageRegistry.LanguageOption option : LanguageRegistry.PRESET_LANGUAGES) {
				if (option.code().equalsIgnoreCase(normalizedFilter)) {
					exactMatchFound = true;
				}
				if (matchesFilter(normalizedFilter, option.code(), option.japaneseName(), option.englishName())) {
					entries.add(new Entry(option.code(), Component.literal(option.formatLabel(preferJapanese))));
				}
			}

			// ADD: Allow entering any custom ISO/BCP-47 language code directly via the search bar
			String trimmedRaw = filter == null ? "" : filter.trim();
			if (!exactMatchFound && CUSTOM_CODE_PATTERN.matcher(trimmedRaw).matches()) {
				entries.add(new Entry(trimmedRaw, Component.translatable("mctranslatemod.lang_select.custom_code", trimmedRaw)));
			}

			this.replaceEntries(entries);
			this.refreshScrollAmount();

			for (Entry entry : entries) {
				if (entry.code.equalsIgnoreCase(LanguageSelectSubScreen.this.initialCode)) {
					this.setSelected(entry);
					this.centerScrollOn(entry);
					break;
				}
			}
		}

		private boolean matchesFilter(String normalizedFilter, String code, String primaryName, String secondaryName) {
			if (normalizedFilter.isEmpty()) {
				return true;
			}
			return code.toLowerCase(Locale.ROOT).contains(normalizedFilter)
				|| primaryName.toLowerCase(Locale.ROOT).contains(normalizedFilter)
				|| secondaryName.toLowerCase(Locale.ROOT).contains(normalizedFilter);
		}

		@Override
		public int getRowWidth() {
			return Math.min(300, LanguageSelectSubScreen.this.width - 32);
		}

		public class Entry extends ObjectSelectionList.Entry<Entry> {
			private final String code;
			private final Component label;

			public Entry(String code, Component label) {
				this.code = code;
				this.label = label;
			}

			@Override
			public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
				graphics.centeredText(
					LanguageSelectSubScreen.this.font,
					this.label,
					LanguageList.this.width / 2,
					this.getContentYMiddle() - 4,
					0xFFFFFFFF
				);
			}

			@Override
			public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
				LanguageList.this.setSelected(this);
				if (doubleClick) {
					LanguageSelectSubScreen.this.confirmSelection();
				}
				return super.mouseClicked(event, doubleClick);
			}

			@Override
			public boolean keyPressed(KeyEvent event) {
				if (event.isSelection()) {
					LanguageList.this.setSelected(this);
					LanguageSelectSubScreen.this.confirmSelection();
					return true;
				}
				return super.keyPressed(event);
			}

			@Override
			public Component getNarration() {
				return Component.translatable("narrator.select", this.label);
			}
		}
	}
}
