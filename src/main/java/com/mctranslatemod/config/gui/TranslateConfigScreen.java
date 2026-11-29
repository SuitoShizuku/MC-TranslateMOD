package com.mctranslatemod.config.gui;

import com.mctranslatemod.chat.ChatTranslationManager;
import com.mctranslatemod.config.ConfigManager;
import com.mctranslatemod.config.LanguageRegistry;
import com.mctranslatemod.config.TranslateConfig;
import com.mctranslatemod.translate.TranslationService;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

// ADD: ModMenu configuration screen for API URL, source language, and target language
public class TranslateConfigScreen extends Screen {
	private static final int MAX_PANEL_WIDTH = 310;
	private static final int ROW_HEIGHT = 20;

	private final Screen parent;
	private TranslateConfig workingConfig;

	private @Nullable EditBox urlInput;
	private @Nullable Button sourceButton;
	private @Nullable Button targetButton;
	private @Nullable Button testButton;
	private Component testStatusMessage = Component.empty();
	private int testStatusColor = 0xFFAAAAAA;

	private int panelLeft;
	private int panelWidth;
	private int urlLabelY;
	private int testStatusX;
	private int testStatusY;
	private int testStatusMaxWidth;

	public TranslateConfigScreen(Screen parent) {
		super(Component.translatable("mctranslatemod.config.title"));
		this.parent = parent;
		this.workingConfig = ConfigManager.get().copy();
	}

	@Override
	protected void init() {
		this.panelWidth = Math.min(MAX_PANEL_WIDTH, this.width - 24);
		this.panelLeft = (this.width - this.panelWidth) / 2;

		// EDIT: Adapt vertical spacing on smaller window heights so all book + chat controls fit cleanly
		int availableHeight = this.height - 56;
		int spacing = availableHeight >= 190 ? 5 : 2;
		int totalBodyHeight = 131 + spacing * 5;
		int startY = Math.max(24, (this.height - totalBodyHeight) / 2 - 6);

		this.urlLabelY = startY;
		int urlBoxY = this.urlLabelY + 11;
		this.urlInput = new EditBox(this.font, this.panelLeft, urlBoxY, this.panelWidth, ROW_HEIGHT, Component.translatable("mctranslatemod.config.api_url"));
		this.urlInput.setMaxLength(1024);
		this.urlInput.setHint(Component.translatable("mctranslatemod.config.api_url.hint").withStyle(EditBox.SEARCH_HINT_STYLE));
		this.urlInput.setValue(this.workingConfig.apiUrl != null ? this.workingConfig.apiUrl : "");
		this.urlInput.setResponder(value -> this.workingConfig.apiUrl = value);
		this.addRenderableWidget(this.urlInput);

		int sourceY = urlBoxY + ROW_HEIGHT + spacing;
		this.sourceButton = this.addRenderableWidget(
			Button.builder(this.buildSourceButtonLabel(), button -> this.openLanguagePicker(LanguageSelectSubScreen.Mode.SOURCE))
				.bounds(this.panelLeft, sourceY, this.panelWidth, ROW_HEIGHT)
				.build()
		);

		int targetY = sourceY + ROW_HEIGHT + spacing;
		this.targetButton = this.addRenderableWidget(
			Button.builder(this.buildTargetButtonLabel(), button -> this.openLanguagePicker(LanguageSelectSubScreen.Mode.TARGET))
				.bounds(this.panelLeft, targetY, this.panelWidth, ROW_HEIGHT)
				.build()
		);

		int bookToggleY = targetY + ROW_HEIGHT + spacing;
		int halfWidth = (this.panelWidth - 6) / 2;
		this.addRenderableWidget(
			CycleButton.onOffBuilder(this.workingConfig.autoTranslateBooks)
				.create(
					this.panelLeft,
					bookToggleY,
					halfWidth,
					ROW_HEIGHT,
					Component.translatable("mctranslatemod.config.auto_translate_books"),
					(button, value) -> this.workingConfig.autoTranslateBooks = value
				)
		);

		this.addRenderableWidget(
			CycleButton.onOffBuilder(this.workingConfig.prefetchNextPage)
				.create(
					this.panelLeft + halfWidth + 6,
					bookToggleY,
					this.panelWidth - halfWidth - 6,
					ROW_HEIGHT,
					Component.translatable("mctranslatemod.config.prefetch_next_page"),
					(button, value) -> this.workingConfig.prefetchNextPage = value
				)
		);

		// ADD: Chat auto-translation toggle and clickable chat icon placement selector
		int chatToggleY = bookToggleY + ROW_HEIGHT + spacing;
		this.addRenderableWidget(
			CycleButton.onOffBuilder(this.workingConfig.autoTranslateChat)
				.create(
					this.panelLeft,
					chatToggleY,
					halfWidth,
					ROW_HEIGHT,
					Component.translatable("mctranslatemod.config.auto_translate_chat"),
					(button, value) -> this.workingConfig.autoTranslateChat = value
				)
		);

		this.addRenderableWidget(
			CycleButton.<TranslateConfig.ChatButtonPosition>builder(
				TranslateConfigScreen::formatChatPositionLabel,
				this.workingConfig.chatButtonPosition
			)
				.withValues(TranslateConfig.ChatButtonPosition.values())
				.create(
					this.panelLeft + halfWidth + 6,
					chatToggleY,
					this.panelWidth - halfWidth - 6,
					ROW_HEIGHT,
					Component.translatable("mctranslatemod.config.chat_button_pos"),
					(button, value) -> this.workingConfig.chatButtonPosition = value
				)
		);

		int testY = chatToggleY + ROW_HEIGHT + spacing;
		int testBtnWidth = Math.min(96, this.panelWidth / 3);
		this.testButton = this.addRenderableWidget(
			Button.builder(Component.translatable("mctranslatemod.config.test"), button -> this.runConnectionTest())
				.bounds(this.panelLeft, testY, testBtnWidth, ROW_HEIGHT)
				.build()
		);
		this.testStatusX = this.panelLeft + testBtnWidth + 8;
		this.testStatusY = testY + 6;
		this.testStatusMaxWidth = this.panelWidth - testBtnWidth - 8;

		int footerY = Math.max(testY + ROW_HEIGHT + 8, this.height - 28);
		int footerButtonWidth = (this.panelWidth - 12) / 3;
		this.addRenderableWidget(
			Button.builder(Component.translatable("mctranslatemod.config.reset"), button -> this.resetToDefaults())
				.bounds(this.panelLeft, footerY, footerButtonWidth, ROW_HEIGHT)
				.build()
		);
		this.addRenderableWidget(
			Button.builder(Component.translatable("mctranslatemod.config.cancel"), button -> this.onClose())
				.bounds(this.panelLeft + footerButtonWidth + 6, footerY, footerButtonWidth, ROW_HEIGHT)
				.build()
		);
		this.addRenderableWidget(
			Button.builder(Component.translatable("mctranslatemod.config.save"), button -> this.saveAndClose())
				.bounds(this.panelLeft + (footerButtonWidth + 6) * 2, footerY, this.panelWidth - (footerButtonWidth + 6) * 2, ROW_HEIGHT)
				.build()
		);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
		graphics.text(this.font, Component.translatable("mctranslatemod.config.api_url"), this.panelLeft, this.urlLabelY, 0xFFCCCCCC);

		if (!this.testStatusMessage.getString().isEmpty() && this.testStatusMaxWidth > 20) {
			String clipped = this.font.plainSubstrByWidth(this.testStatusMessage.getString(), this.testStatusMaxWidth);
			graphics.text(this.font, clipped, this.testStatusX, this.testStatusY, this.testStatusColor);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	private void openLanguagePicker(LanguageSelectSubScreen.Mode mode) {
		String currentCode = mode == LanguageSelectSubScreen.Mode.SOURCE ? this.workingConfig.sourceLang : this.workingConfig.targetLang;
		this.minecraft.gui.setScreen(new LanguageSelectSubScreen(this, mode, currentCode, selectedCode -> {
			if (mode == LanguageSelectSubScreen.Mode.SOURCE) {
				this.workingConfig.sourceLang = selectedCode;
			} else {
				this.workingConfig.targetLang = selectedCode;
			}
		}));
	}

	private void runConnectionTest() {
		String apiUrl = this.urlInput != null ? this.urlInput.getValue().trim() : this.workingConfig.apiUrl;
		if (apiUrl.isEmpty()) {
			this.testStatusMessage = Component.translatable("mctranslatemod.config.test.empty_url");
			this.testStatusColor = 0xFFFF5555;
			return;
		}

		this.testStatusMessage = Component.translatable("mctranslatemod.config.test.testing");
		this.testStatusColor = 0xFFFFFF55;
		if (this.testButton != null) {
			this.testButton.active = false;
		}

		TranslationService.testTranslation(apiUrl, this.workingConfig.sourceLang, this.workingConfig.targetLang, "Hello")
			.whenComplete((result, throwable) -> this.minecraft.execute(() -> {
				if (this.testButton != null) {
					this.testButton.active = true;
				}
				if (throwable != null) {
					this.testStatusMessage = Component.translatable("mctranslatemod.config.test.failed", String.valueOf(throwable.getMessage()));
					this.testStatusColor = 0xFFFF5555;
				} else if (result.isSuccess()) {
					this.testStatusMessage = Component.translatable("mctranslatemod.config.test.success", result.text());
					this.testStatusColor = 0xFF55FF55;
				} else {
					this.testStatusMessage = Component.translatable("mctranslatemod.config.test.failed", result.errorMessage());
					this.testStatusColor = 0xFFFF5555;
				}
			}));
	}

	private void resetToDefaults() {
		this.workingConfig = new TranslateConfig();
		this.testStatusMessage = Component.empty();
		this.rebuildWidgets();
	}

	private void saveAndClose() {
		if (this.urlInput != null) {
			this.workingConfig.apiUrl = this.urlInput.getValue().trim();
		}
		ConfigManager.updateAndSave(this.workingConfig);
		TranslationService.clearCache();
		// ADD: Refresh existing chat lines to reflect updated icon placement immediately
		ChatTranslationManager.refreshAllExistingMessages();
		this.minecraft.gui.setScreen(this.parent);
	}

	private static Component formatChatPositionLabel(TranslateConfig.ChatButtonPosition pos) {
		return switch (pos) {
			case BEFORE -> Component.translatable("mctranslatemod.config.chat_button_pos.before");
			case AFTER -> Component.translatable("mctranslatemod.config.chat_button_pos.after");
			case HIDDEN -> Component.translatable("mctranslatemod.config.chat_button_pos.hidden");
		};
	}

	private Component buildSourceButtonLabel() {
		String code = this.workingConfig.sourceLang;
		Component valueLabel;
		if (LanguageRegistry.AUTO_SOURCE.equalsIgnoreCase(code)) {
			valueLabel = Component.translatable("mctranslatemod.config.source_auto");
		} else {
			valueLabel = Component.literal(formatCodeLabel(code));
		}
		return Component.translatable("mctranslatemod.config.source_lang").append(": ").append(valueLabel);
	}

	private Component buildTargetButtonLabel() {
		String code = this.workingConfig.targetLang;
		Component valueLabel;
		if (LanguageRegistry.FOLLOW_CLIENT_TARGET.equalsIgnoreCase(code)) {
			String resolved = TranslationService.resolveCurrentTargetLanguage(code);
			valueLabel = Component.translatable("mctranslatemod.config.target_client", resolved);
		} else {
			valueLabel = Component.literal(formatCodeLabel(code));
		}
		return Component.translatable("mctranslatemod.config.target_lang").append(": ").append(valueLabel);
	}

	private String formatCodeLabel(String code) {
		LanguageRegistry.LanguageOption option = LanguageRegistry.findByCode(code);
		if (option == null) {
			return code;
		}
		boolean preferJapanese = this.minecraft != null
			&& this.minecraft.getLanguageManager() != null
			&& this.minecraft.getLanguageManager().getSelected().toLowerCase(Locale.ROOT).startsWith("ja");
		return option.formatLabel(preferJapanese);
	}
}
