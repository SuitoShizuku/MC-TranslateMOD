package com.mctranslatemod.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// ADD: Unit tests for persistent JSON configuration loading and defaults
class ConfigManagerTest {
	@TempDir
	Path tempDir;

	@Test
	void createsDefaultConfigWhenMissing() {
		Path configPath = tempDir.resolve("mctranslatemod.json");
		ConfigManager.loadFromPath(configPath);

		assertTrue(Files.exists(configPath));
		TranslateConfig config = ConfigManager.get();
		assertEquals("", config.apiUrl);
		assertEquals(LanguageRegistry.AUTO_SOURCE, config.sourceLang);
		assertEquals(LanguageRegistry.FOLLOW_CLIENT_TARGET, config.targetLang);
		assertTrue(config.autoTranslateBooks);
		assertTrue(config.prefetchNextPage);
		assertTrue(config.autoTranslateChat);
		assertEquals(TranslateConfig.ChatButtonPosition.AFTER, config.chatButtonPosition);
	}

	@Test
	void savesAndReloadsModifiedConfig() {
		Path configPath = tempDir.resolve("mctranslatemod.json");
		TranslateConfig updated = new TranslateConfig();
		updated.apiUrl = "  https://script.google.com/macros/s/demo/exec  ";
		updated.sourceLang = "en";
		updated.targetLang = "ja";
		updated.autoTranslateBooks = false;
		updated.prefetchNextPage = false;
		updated.autoTranslateChat = false;
		updated.chatButtonPosition = TranslateConfig.ChatButtonPosition.BEFORE;

		updated.sanitize();
		ConfigManager.loadFromPath(configPath);
		ConfigManager.get().apiUrl = updated.apiUrl;
		ConfigManager.get().sourceLang = updated.sourceLang;
		ConfigManager.get().targetLang = updated.targetLang;
		ConfigManager.get().autoTranslateBooks = updated.autoTranslateBooks;
		ConfigManager.get().prefetchNextPage = updated.prefetchNextPage;
		ConfigManager.get().autoTranslateChat = updated.autoTranslateChat;
		ConfigManager.get().chatButtonPosition = updated.chatButtonPosition;
		ConfigManager.saveToPath(configPath);

		ConfigManager.loadFromPath(configPath);
		TranslateConfig reloaded = ConfigManager.get();
		assertEquals("https://script.google.com/macros/s/demo/exec", reloaded.apiUrl);
		assertEquals("en", reloaded.sourceLang);
		assertEquals("ja", reloaded.targetLang);
		assertEquals(false, reloaded.autoTranslateBooks);
		assertEquals(false, reloaded.prefetchNextPage);
		assertEquals(false, reloaded.autoTranslateChat);
		assertEquals(TranslateConfig.ChatButtonPosition.BEFORE, reloaded.chatButtonPosition);
	}

	@Test
	void recoversFromCorruptedJson() throws Exception {
		Path configPath = tempDir.resolve("mctranslatemod.json");
		Files.writeString(configPath, "{ invalid json");

		ConfigManager.loadFromPath(configPath);
		assertEquals(LanguageRegistry.AUTO_SOURCE, ConfigManager.get().sourceLang);
		assertEquals(LanguageRegistry.FOLLOW_CLIENT_TARGET, ConfigManager.get().targetLang);
	}
}
