package com.mctranslatemod.chat;

import com.mctranslatemod.config.ConfigManager;
import com.mctranslatemod.config.TranslateConfig;
import com.mctranslatemod.translate.GasTranslateClient;
import com.mctranslatemod.translate.TranslationService;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.data.AtlasIds;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

// ADD: Tracks chat messages, builds clickable translation icon components, and applies async updates
public final class ChatTranslationManager {
	public static final Identifier CHAT_TRANSLATE_ACTION = Identifier.fromNamespaceAndPath("mctranslatemod", "translate_chat");
	public static final Identifier CHAT_TRANSLATE_SPRITE = Identifier.fromNamespaceAndPath("mctranslatemod", "chat_translate");

	private static final int MAX_TRACKED_MESSAGES = 300;
	private static final int HOVER_ORIGINAL_PREVIEW_LIMIT = 140;
	private static final int COLOR_IDLE = 0xFFD0D0D0;
	private static final int COLOR_PENDING = 0xFFFFDD55;
	private static final int COLOR_TRANSLATED = 0xFF55FFFF;
	private static final int COLOR_ERROR = 0xFFFF5555;

	private static final AtomicLong NEXT_ID = new AtomicLong(1L);

	private static final Map<Long, TrackedMessage> TRACKED_MESSAGES = Collections.synchronizedMap(
		new LinkedHashMap<>(128, 0.75f, false) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Long, TrackedMessage> eldest) {
				return this.size() > MAX_TRACKED_MESSAGES;
			}
		}
	);

	private ChatTranslationManager() {
	}

	// ADD: Create an initial decorated Component with clickable translation icon before ChatComponent adds it
	public static PreparedMessage prepareMessage(Component originalContent) {
		String cleanText = GasTranslateClient.sanitizeBookText(originalContent.getString());
		if (cleanText.isBlank()) {
			return new PreparedMessage(-1L, originalContent, cleanText, false);
		}

		long id = NEXT_ID.getAndIncrement();
		TrackedMessage preview = new TrackedMessage(id, originalContent, cleanText);
		Component displayComponent = buildDisplayComponent(preview);
		return new PreparedMessage(id, originalContent, cleanText, displayComponent, true);
	}

	// ADD: Commit a queued GuiMessage and trigger auto-translation when enabled
	public static void commitMessage(PreparedMessage prepared, GuiMessage insertedGuiMessage) {
		if (!prepared.translatable()) {
			return;
		}

		TrackedMessage entry = new TrackedMessage(prepared.id(), prepared.originalContent(), prepared.cleanText());
		entry.currentGuiMessage = insertedGuiMessage;
		TRACKED_MESSAGES.put(entry.id, entry);

		TranslateConfig config = ConfigManager.get();
		if (config.autoTranslateChat && config.apiUrl != null && !config.apiUrl.isBlank()) {
			startTranslation(entry, false);
		}
	}

	// ADD: Force-translate (or re-translate bypassing cache) when the user clicks a chat icon
	public static void forceTranslate(long messageId) {
		TrackedMessage entry = TRACKED_MESSAGES.get(messageId);
		if (entry == null) {
			return;
		}

		TranslateConfig config = ConfigManager.get();
		if (config.apiUrl == null || config.apiUrl.isBlank()) {
			entry.status = TranslationService.Status.MISSING_URL;
			entry.errorMessage = Component.translatable("mctranslatemod.chat.status.missing_url").getString();
			entry.showingTranslation = false;
			refreshEntryInChat(entry);

			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.gui != null && minecraft.gui.hud != null) {
				minecraft.gui.hud.setOverlayMessage(
					Component.translatable("mctranslatemod.chat.status.missing_url").withColor(COLOR_ERROR),
					false
				);
			}
			return;
		}

		startTranslation(entry, true);
	}

	// ADD: Clear tracked entries when chat history is cleared
	public static void clearTrackedMessages() {
		TRACKED_MESSAGES.clear();
	}

	// ADD: Find a tracked entry matching the given GuiMessage instance (identity check)
	public static @Nullable TrackedMessage findByGuiMessage(GuiMessage guiMessage) {
		synchronized (TRACKED_MESSAGES) {
			for (TrackedMessage entry : TRACKED_MESSAGES.values()) {
				if (entry.currentGuiMessage == guiMessage) {
					return entry;
				}
			}
		}
		return null;
	}

	// ADD: Rebuild Component text and icon position for a tracked message (e.g. after config change)
	public static Component buildDisplayComponent(TrackedMessage entry) {
		Component body = entry.showingTranslation && entry.status == TranslationService.Status.SUCCESS
			? Component.literal(entry.translatedText)
			: entry.originalContent;

		TranslateConfig.ChatButtonPosition position = ConfigManager.get().chatButtonPosition;
		if (position == TranslateConfig.ChatButtonPosition.HIDDEN) {
			return body;
		}

		Component icon = buildIconComponent(entry);
		if (position == TranslateConfig.ChatButtonPosition.BEFORE) {
			return Component.empty().append(icon).append(" ").append(body);
		}
		return Component.empty().append(body).append(" ").append(icon);
	}

	// ADD: Refresh all existing chat messages after config screen save
	public static void refreshAllExistingMessages() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.gui == null) {
			return;
		}
		ChatComponent chat = minecraft.gui.hud.getChat();
		if (chat instanceof ChatComponentBridge bridge) {
			bridge.mctranslatemod$refreshAllChatDecorations();
		}
	}

	private static void startTranslation(TrackedMessage entry, boolean forceRefresh) {
		entry.status = TranslationService.Status.PENDING;
		entry.errorMessage = "";
		refreshEntryInChat(entry);

		TranslationService.TranslationEntry result = TranslationService.requestTranslation(
			entry.cleanText,
			forceRefresh,
			completed -> {
				Minecraft minecraft = Minecraft.getInstance();
				if (minecraft != null) {
					minecraft.execute(() -> applyTranslationResult(entry, completed));
				}
			}
		);

		if (result.status() != TranslationService.Status.PENDING) {
			applyTranslationResult(entry, result);
		}
	}

	private static void applyTranslationResult(TrackedMessage entry, TranslationService.TranslationEntry result) {
		entry.status = result.status();
		if (result.status() == TranslationService.Status.SUCCESS) {
			entry.translatedText = result.translatedText();
			entry.errorMessage = "";
			entry.showingTranslation = true;
		} else {
			entry.errorMessage = result.errorMessage();
			entry.showingTranslation = false;
		}
		refreshEntryInChat(entry);
	}

	private static void refreshEntryInChat(TrackedMessage entry) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.gui == null || entry.currentGuiMessage == null) {
			return;
		}

		ChatComponent chat = minecraft.gui.hud.getChat();
		if (!(chat instanceof ChatComponentBridge bridge)) {
			return;
		}

		GuiMessage oldMessage = entry.currentGuiMessage;
		GuiMessage updated = new GuiMessage(
			oldMessage.addedTime(),
			buildDisplayComponent(entry),
			oldMessage.signature(),
			oldMessage.source(),
			oldMessage.tag()
		);

		if (bridge.mctranslatemod$replaceGuiMessage(oldMessage, updated)) {
			entry.currentGuiMessage = updated;
		}
	}

	// ADD: Build clickable 8x8 atlas sprite icon component with state color and hover tooltip
	static Component buildIconComponent(TrackedMessage entry) {
		int color;
		Component hoverText;

		if (entry.status == TranslationService.Status.PENDING) {
			color = COLOR_PENDING;
			hoverText = Component.translatable("mctranslatemod.chat.tooltip.pending").withColor(COLOR_PENDING);
		} else if (entry.status == TranslationService.Status.SUCCESS && entry.showingTranslation) {
			color = COLOR_TRANSLATED;
			String preview = truncatePreview(entry.cleanText, HOVER_ORIGINAL_PREVIEW_LIMIT);
			hoverText = Component.translatable("mctranslatemod.chat.tooltip.translated", preview);
		} else if (entry.status == TranslationService.Status.MISSING_URL) {
			color = COLOR_ERROR;
			hoverText = Component.translatable("mctranslatemod.chat.tooltip.missing_url").withColor(COLOR_ERROR);
		} else if (entry.status == TranslationService.Status.ERROR) {
			color = COLOR_ERROR;
			hoverText = Component.translatable("mctranslatemod.chat.tooltip.error", entry.errorMessage).withColor(COLOR_ERROR);
		} else {
			color = COLOR_IDLE;
			hoverText = Component.translatable("mctranslatemod.chat.tooltip.translate");
		}

		Style style = Style.EMPTY
			.withColor(color)
			.withClickEvent(new ClickEvent.Custom(CHAT_TRANSLATE_ACTION, Optional.of(StringTag.valueOf(Long.toString(entry.id)))))
			.withHoverEvent(new HoverEvent.ShowText(hoverText));

		return Component.object(new AtlasSprite(AtlasIds.GUI, CHAT_TRANSLATE_SPRITE), Component.empty()).withStyle(style);
	}

	private static String truncatePreview(String text, int maxLen) {
		if (text.length() <= maxLen) {
			return text;
		}
		return text.substring(0, maxLen) + "...";
	}

	public record PreparedMessage(long id, Component originalContent, String cleanText, Component displayComponent, boolean translatable) {
		public PreparedMessage(long id, Component originalContent, String cleanText, boolean translatable) {
			this(id, originalContent, cleanText, originalContent, translatable);
		}
	}

	public static final class TrackedMessage {
		public final long id;
		public final Component originalContent;
		public final String cleanText;
		public @Nullable GuiMessage currentGuiMessage;
		public TranslationService.@Nullable Status status;
		public String translatedText = "";
		public String errorMessage = "";
		public boolean showingTranslation = false;

		public TrackedMessage(long id, Component originalContent, String cleanText) {
			this.id = id;
			this.originalContent = originalContent;
			this.cleanText = cleanText;
		}
	}
}
