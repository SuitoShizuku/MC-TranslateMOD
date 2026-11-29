package com.mctranslatemod.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mctranslatemod.config.ConfigManager;
import com.mctranslatemod.config.gui.TranslateConfigScreen;
import com.mctranslatemod.translate.GasTranslateClient;
import com.mctranslatemod.translate.TranslationService;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// ADD: Mixin into BookViewScreen (and LecternScreen subclass) to render translated pages and controls
@Mixin(BookViewScreen.class)
public abstract class BookViewScreenMixin extends Screen {
	@Unique
	private static final int MAX_VISIBLE_LINES = 128 / 9;
	@Unique
	private static final Style ERROR_TEXT_STYLE = Style.EMPTY.withoutShadow().withColor(0xFFAA0000);
	@Unique
	private static final int SIDE_PANEL_GAP = 4;
	@Unique
	private static final int SIDE_PANEL_MAX_WIDTH = 92;

	@Shadow
	private BookViewScreen.BookAccess bookAccess;
	@Shadow
	private int currentPage;
	@Shadow
	private List<FormattedCharSequence> cachedPageComponents;
	@Shadow
	private int cachedPage;
	@Shadow
	private Component pageMsg;
	@Shadow
	@Final
	private static Style PAGE_TEXT_STYLE;

	@Shadow
	protected abstract int menuControlsTop();

	@Unique
	private boolean mctranslatemod$stateInitialized = false;
	@Unique
	private boolean mctranslatemod$translationEnabled = false;
	@Unique
	private @Nullable Button mctranslatemod$toggleButton;
	@Unique
	private @Nullable Button mctranslatemod$retryButton;
	@Unique
	private BookViewScreen.@Nullable BookAccess mctranslatemod$lastObservedBook;
	@Unique
	private int mctranslatemod$lastObservedPage = -1;
	@Unique
	private int mctranslatemod$scrollOffset = 0;
	@Unique
	private @Nullable String mctranslatemod$cachedRenderKey;
	@Unique
	private List<FormattedCharSequence> mctranslatemod$cachedTranslatedLines = Collections.emptyList();
	@Unique
	private TranslationService.@Nullable Status mctranslatemod$lastStatus;

	protected BookViewScreenMixin(Component title) {
		super(title);
	}

	@Inject(at = @At("TAIL"), method = "init()V")
	private void mctranslatemod$onInit(CallbackInfo ci) {
		if (!this.mctranslatemod$stateInitialized) {
			this.mctranslatemod$translationEnabled = ConfigManager.get().autoTranslateBooks;
			this.mctranslatemod$stateInitialized = true;
		}

		int bookLeft = (this.width - 192) / 2;
		int bookTop = 2;
		int rightSideX = bookLeft + 192 + SIDE_PANEL_GAP;
		boolean fitsOnRight = rightSideX + 74 <= this.width;

		if (fitsOnRight) {
			int buttonWidth = Math.min(SIDE_PANEL_MAX_WIDTH, this.width - rightSideX - 4);
			int startY = bookTop + 14;
			this.mctranslatemod$toggleButton = this.addRenderableWidget(
				Button.builder(Component.empty(), button -> this.mctranslatemod$toggleTranslation())
					.bounds(rightSideX, startY, buttonWidth, 20)
					.build()
			);
			this.mctranslatemod$retryButton = this.addRenderableWidget(
				Button.builder(Component.translatable("mctranslatemod.book.button.retry"), button -> this.mctranslatemod$retryCurrentPage())
					.bounds(rightSideX, startY + 24, buttonWidth, 20)
					.tooltip(Tooltip.create(Component.translatable("mctranslatemod.book.tooltip.retry")))
					.build()
			);
			this.addRenderableWidget(
				Button.builder(Component.translatable("mctranslatemod.book.button.settings"), button -> this.mctranslatemod$openSettings())
					.bounds(rightSideX, startY + 48, buttonWidth, 20)
					.tooltip(Tooltip.create(Component.translatable("mctranslatemod.book.tooltip.settings")))
					.build()
			);
		} else {
			int bottomY = this.menuControlsTop() + 24;
			int startX = (this.width - 200) / 2;
			this.mctranslatemod$toggleButton = this.addRenderableWidget(
				Button.builder(Component.empty(), button -> this.mctranslatemod$toggleTranslation())
					.bounds(startX, bottomY, 80, 20)
					.build()
			);
			this.mctranslatemod$retryButton = this.addRenderableWidget(
				Button.builder(Component.translatable("mctranslatemod.book.button.retry"), button -> this.mctranslatemod$retryCurrentPage())
					.bounds(startX + 84, bottomY, 56, 20)
					.tooltip(Tooltip.create(Component.translatable("mctranslatemod.book.tooltip.retry")))
					.build()
			);
			this.addRenderableWidget(
				Button.builder(Component.translatable("mctranslatemod.book.button.settings"), button -> this.mctranslatemod$openSettings())
					.bounds(startX + 144, bottomY, 56, 20)
					.tooltip(Tooltip.create(Component.translatable("mctranslatemod.book.tooltip.settings")))
					.build()
			);
		}

		this.mctranslatemod$updateControlLabels();
	}

	@Inject(at = @At("HEAD"), method = "visitText(Lnet/minecraft/client/gui/ActiveTextCollector;Z)V", cancellable = true)
	private void mctranslatemod$onVisitText(ActiveTextCollector collector, boolean clickableOnly, CallbackInfo ci) {
		this.mctranslatemod$syncPageObservation();
		if (!this.mctranslatemod$translationEnabled) {
			this.mctranslatemod$lastStatus = null;
			return;
		}

		ci.cancel();
		if (clickableOnly) {
			return;
		}

		int left = (this.width - 192) / 2;
		int top = 2;
		this.pageMsg = this.mctranslatemod$createPageNumberMessage();
		collector.accept(TextAlignment.RIGHT, left + 148, top + 16, this.pageMsg);

		String rawText = this.bookAccess.getPage(this.currentPage).getString();
		String cleanText = GasTranslateClient.sanitizeBookText(rawText);
		if (cleanText.isBlank()) {
			this.mctranslatemod$cachedTranslatedLines = Collections.emptyList();
			this.mctranslatemod$lastStatus = TranslationService.Status.SUCCESS;
			return;
		}

		TranslationService.TranslationEntry entry = TranslationService.getOrRequest(rawText);
		this.mctranslatemod$lastStatus = entry.status();

		if (ConfigManager.get().prefetchNextPage && this.currentPage + 1 < this.bookAccess.getPageCount()) {
			String nextText = this.bookAccess.getPage(this.currentPage + 1).getString();
			if (!GasTranslateClient.sanitizeBookText(nextText).isBlank()) {
				TranslationService.getOrRequest(nextText);
			}
		}

		switch (entry.status()) {
			case SUCCESS -> {
				String renderKey = "S:" + this.currentPage + ":" + entry.translatedText();
				if (!renderKey.equals(this.mctranslatemod$cachedRenderKey)) {
					FormattedText formatted = ComponentUtils.mergeStyles(Component.literal(entry.translatedText()), PAGE_TEXT_STYLE);
					this.mctranslatemod$cachedTranslatedLines = this.font.split(formatted, 114);
					this.mctranslatemod$cachedRenderKey = renderKey;
				}
				this.mctranslatemod$emitLines(collector, this.mctranslatemod$cachedTranslatedLines, left, top);
			}
			case PENDING -> {
				// ADD: Keep original page readable while async request is in flight
				if (this.cachedPage != this.currentPage) {
					FormattedText originalText = ComponentUtils.mergeStyles(this.bookAccess.getPage(this.currentPage), PAGE_TEXT_STYLE);
					this.cachedPageComponents = this.font.split(originalText, 114);
					this.cachedPage = this.currentPage;
				}
				this.mctranslatemod$cachedTranslatedLines = Collections.emptyList();
				int shownLines = Math.min(MAX_VISIBLE_LINES, this.cachedPageComponents.size());
				for (int i = 0; i < shownLines; i++) {
					collector.accept(left + 36, top + 30 + i * 9, this.cachedPageComponents.get(i));
				}
			}
			case MISSING_URL -> {
				Component missingMsg = Component.translatable("mctranslatemod.book.status.missing_url");
				String renderKey = "M:" + this.currentPage + ":" + missingMsg.getString();
				if (!renderKey.equals(this.mctranslatemod$cachedRenderKey)) {
					FormattedText formatted = ComponentUtils.mergeStyles(missingMsg, ERROR_TEXT_STYLE);
					this.mctranslatemod$cachedTranslatedLines = this.font.split(formatted, 114);
					this.mctranslatemod$cachedRenderKey = renderKey;
				}
				this.mctranslatemod$emitLines(collector, this.mctranslatemod$cachedTranslatedLines, left, top);
			}
			case ERROR -> {
				Component errorMsg = Component.translatable("mctranslatemod.book.status.error", entry.errorMessage());
				String renderKey = "E:" + this.currentPage + ":" + errorMsg.getString();
				if (!renderKey.equals(this.mctranslatemod$cachedRenderKey)) {
					FormattedText formatted = ComponentUtils.mergeStyles(errorMsg, ERROR_TEXT_STYLE);
					this.mctranslatemod$cachedTranslatedLines = this.font.split(formatted, 114);
					this.mctranslatemod$cachedRenderKey = renderKey;
				}
				this.mctranslatemod$emitLines(collector, this.mctranslatemod$cachedTranslatedLines, left, top);
			}
		}
	}

	@Inject(at = @At("TAIL"), method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V")
	private void mctranslatemod$onExtractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!this.mctranslatemod$translationEnabled) {
			return;
		}

		int left = (this.width - 192) / 2;
		int top = 2;

		// ADD: Render subtle status badge on the top-left of the book header
		if (this.mctranslatemod$lastStatus == TranslationService.Status.PENDING) {
			graphics.text(this.font, Component.translatable("mctranslatemod.book.status.translating"), left + 36, top + 16, 0xFF9E5A00, false);
		} else if (this.mctranslatemod$lastStatus == TranslationService.Status.SUCCESS && !this.mctranslatemod$cachedTranslatedLines.isEmpty()) {
			graphics.text(this.font, Component.translatable("mctranslatemod.book.status.translated_badge"), left + 36, top + 16, 0xFF2B6B2B, false);
		}

		// ADD: Draw scroll indicator and scrollbar when translated text exceeds 14 book lines
		int totalLines = this.mctranslatemod$cachedTranslatedLines.size();
		if (totalLines > MAX_VISIBLE_LINES) {
			int barX = left + 152;
			int barTop = top + 30;
			int barHeight = 126;
			graphics.fill(barX, barTop, barX + 3, barTop + barHeight, 0x33000000);

			int thumbHeight = Math.max(12, barHeight * MAX_VISIBLE_LINES / totalLines);
			int maxScroll = totalLines - MAX_VISIBLE_LINES;
			int thumbY = barTop + (barHeight - thumbHeight) * this.mctranslatemod$scrollOffset / Math.max(1, maxScroll);
			graphics.fill(barX, thumbY, barX + 3, thumbY + thumbHeight, 0xAA4A3B2A);

			int firstLine = this.mctranslatemod$scrollOffset + 1;
			int lastLine = Math.min(totalLines, this.mctranslatemod$scrollOffset + MAX_VISIBLE_LINES);
			Component hint = Component.translatable("mctranslatemod.book.status.scroll_hint", firstLine, lastLine, totalLines);
			graphics.text(this.font, hint, left + 36, top + 149, 0xFF666666, false);
		}
	}

	@Inject(at = @At("HEAD"), method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", cancellable = true)
	private void mctranslatemod$onKeyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (this.mctranslatemod$translationEnabled
			&& this.getFocused() == null
			&& this.mctranslatemod$cachedTranslatedLines.size() > MAX_VISIBLE_LINES) {
			int maxScroll = this.mctranslatemod$cachedTranslatedLines.size() - MAX_VISIBLE_LINES;
			if (event.key() == InputConstants.KEY_UP) {
				this.mctranslatemod$scrollOffset = Mth.clamp(this.mctranslatemod$scrollOffset - 1, 0, maxScroll);
				cir.setReturnValue(true);
			} else if (event.key() == InputConstants.KEY_DOWN) {
				this.mctranslatemod$scrollOffset = Mth.clamp(this.mctranslatemod$scrollOffset + 1, 0, maxScroll);
				cir.setReturnValue(true);
			}
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (this.mctranslatemod$translationEnabled && this.mctranslatemod$cachedTranslatedLines.size() > MAX_VISIBLE_LINES) {
			int left = (this.width - 192) / 2;
			int top = 2;
			if (mouseX >= left && mouseX <= left + 192 && mouseY >= top && mouseY <= top + 192) {
				int maxScroll = this.mctranslatemod$cachedTranslatedLines.size() - MAX_VISIBLE_LINES;
				int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
				if (delta != 0) {
					this.mctranslatemod$scrollOffset = Mth.clamp(this.mctranslatemod$scrollOffset + delta, 0, maxScroll);
					return true;
				}
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Unique
	private void mctranslatemod$syncPageObservation() {
		if (this.mctranslatemod$lastObservedPage != this.currentPage || this.mctranslatemod$lastObservedBook != this.bookAccess) {
			this.mctranslatemod$lastObservedPage = this.currentPage;
			this.mctranslatemod$lastObservedBook = this.bookAccess;
			this.mctranslatemod$scrollOffset = 0;
			this.mctranslatemod$cachedRenderKey = null;
			this.mctranslatemod$cachedTranslatedLines = Collections.emptyList();
		}
	}

	@Unique
	private void mctranslatemod$emitLines(ActiveTextCollector collector, List<FormattedCharSequence> lines, int left, int top) {
		int maxScroll = Math.max(0, lines.size() - MAX_VISIBLE_LINES);
		this.mctranslatemod$scrollOffset = Mth.clamp(this.mctranslatemod$scrollOffset, 0, maxScroll);
		int count = Math.min(MAX_VISIBLE_LINES, lines.size() - this.mctranslatemod$scrollOffset);
		for (int i = 0; i < count; i++) {
			collector.accept(left + 36, top + 30 + i * 9, lines.get(this.mctranslatemod$scrollOffset + i));
		}
	}

	@Unique
	private Component mctranslatemod$createPageNumberMessage() {
		int totalPages = Math.max(this.bookAccess.getPageCount(), 1);
		return Component.translatable("book.pageIndicator", this.currentPage + 1, totalPages).withStyle(PAGE_TEXT_STYLE);
	}

	@Unique
	private void mctranslatemod$toggleTranslation() {
		this.mctranslatemod$translationEnabled = !this.mctranslatemod$translationEnabled;
		this.mctranslatemod$scrollOffset = 0;
		this.mctranslatemod$cachedRenderKey = null;
		this.cachedPage = -1;
		this.mctranslatemod$updateControlLabels();
	}

	@Unique
	private void mctranslatemod$retryCurrentPage() {
		String rawText = this.bookAccess.getPage(this.currentPage).getString();
		TranslationService.invalidate(rawText);
		this.mctranslatemod$translationEnabled = true;
		this.mctranslatemod$scrollOffset = 0;
		this.mctranslatemod$cachedRenderKey = null;
		this.mctranslatemod$updateControlLabels();
	}

	@Unique
	private void mctranslatemod$openSettings() {
		this.mctranslatemod$cachedRenderKey = null;
		this.minecraft.gui.setScreen(new TranslateConfigScreen(this));
	}

	@Unique
	private void mctranslatemod$updateControlLabels() {
		if (this.mctranslatemod$toggleButton != null) {
			if (this.mctranslatemod$translationEnabled) {
				this.mctranslatemod$toggleButton.setMessage(Component.translatable("mctranslatemod.book.button.translate_on"));
				this.mctranslatemod$toggleButton.setTooltip(Tooltip.create(Component.translatable("mctranslatemod.book.tooltip.toggle_to_original")));
			} else {
				this.mctranslatemod$toggleButton.setMessage(Component.translatable("mctranslatemod.book.button.translate_off"));
				this.mctranslatemod$toggleButton.setTooltip(Tooltip.create(Component.translatable("mctranslatemod.book.tooltip.toggle_to_translated")));
			}
		}
		if (this.mctranslatemod$retryButton != null) {
			this.mctranslatemod$retryButton.active = true;
		}
	}
}
