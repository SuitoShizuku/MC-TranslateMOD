package com.mctranslatemod.chat;

import com.mctranslatemod.config.ConfigManager;
import com.mctranslatemod.config.TranslateConfig;
import com.mctranslatemod.translate.TranslationService;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// ADD: Unit tests for chat translation icon decoration, click payloads, and placement modes
class ChatTranslationManagerTest {
	@Test
	void skipsBlankChatMessages() {
		ChatTranslationManager.PreparedMessage blank = ChatTranslationManager.prepareMessage(Component.literal("   "));
		assertFalse(blank.translatable());
		assertEquals(-1L, blank.id());
	}

	@Test
	void buildsClickableIconWithCustomPayloadAndCleanPlainString() {
		ConfigManager.get().chatButtonPosition = TranslateConfig.ChatButtonPosition.AFTER;
		Component original = Component.literal("<Steve> Hello");
		ChatTranslationManager.PreparedMessage prepared = ChatTranslationManager.prepareMessage(original);

		assertTrue(prepared.translatable());
		assertEquals("<Steve> Hello ", prepared.displayComponent().getString());
		assertEquals(3, prepared.displayComponent().getSiblings().size());

		Component iconPart = prepared.displayComponent().getSiblings().get(2);
		ObjectContents objectContents = assertInstanceOf(ObjectContents.class, iconPart.getContents());
		AtlasSprite sprite = assertInstanceOf(AtlasSprite.class, objectContents.contents());
		assertEquals(ChatTranslationManager.CHAT_TRANSLATE_SPRITE, sprite.sprite());

		ClickEvent.Custom customClick = assertInstanceOf(ClickEvent.Custom.class, iconPart.getStyle().getClickEvent());
		assertEquals(ChatTranslationManager.CHAT_TRANSLATE_ACTION, customClick.id());
		StringTag payload = assertInstanceOf(StringTag.class, customClick.payload().orElseThrow());
		assertEquals(Long.toString(prepared.id()), payload.value());

		assertInstanceOf(HoverEvent.ShowText.class, iconPart.getStyle().getHoverEvent());
	}

	@Test
	void supportsBeforeAfterAndHiddenIconPositionsAndTranslatedState() {
		ChatTranslationManager.TrackedMessage entry = new ChatTranslationManager.TrackedMessage(42L, Component.literal("Hello"), "Hello");
		entry.status = TranslationService.Status.SUCCESS;
		entry.translatedText = "こんにちは";
		entry.showingTranslation = true;

		ConfigManager.get().chatButtonPosition = TranslateConfig.ChatButtonPosition.BEFORE;
		Component before = ChatTranslationManager.buildDisplayComponent(entry);
		assertEquals(" こんにちは", before.getString());
		assertInstanceOf(ObjectContents.class, before.getSiblings().get(0).getContents());

		ConfigManager.get().chatButtonPosition = TranslateConfig.ChatButtonPosition.AFTER;
		Component after = ChatTranslationManager.buildDisplayComponent(entry);
		assertEquals("こんにちは ", after.getString());
		assertInstanceOf(ObjectContents.class, after.getSiblings().get(2).getContents());

		ConfigManager.get().chatButtonPosition = TranslateConfig.ChatButtonPosition.HIDDEN;
		Component hidden = ChatTranslationManager.buildDisplayComponent(entry);
		assertEquals("こんにちは", hidden.getString());
		assertNotNull(hidden);

		ConfigManager.get().chatButtonPosition = TranslateConfig.ChatButtonPosition.AFTER;
	}
}
