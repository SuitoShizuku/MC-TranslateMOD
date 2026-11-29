package com.mctranslatemod.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

// ADD: Unit tests for Minecraft-to-Google language code resolution
class LanguageRegistryTest {
	@Test
	void resolvesCommonMinecraftLanguageCodes() {
		assertEquals("ja", LanguageRegistry.resolveMinecraftLanguageCode("ja_jp"));
		assertEquals("en", LanguageRegistry.resolveMinecraftLanguageCode("en_us"));
		assertEquals("en", LanguageRegistry.resolveMinecraftLanguageCode("en_gb"));
		assertEquals("zh-CN", LanguageRegistry.resolveMinecraftLanguageCode("zh_cn"));
		assertEquals("zh-TW", LanguageRegistry.resolveMinecraftLanguageCode("zh_tw"));
		assertEquals("zh-TW", LanguageRegistry.resolveMinecraftLanguageCode("zh_hk"));
		assertEquals("no", LanguageRegistry.resolveMinecraftLanguageCode("nb_no"));
		assertEquals("no", LanguageRegistry.resolveMinecraftLanguageCode("nn_no"));
		assertEquals("de", LanguageRegistry.resolveMinecraftLanguageCode("de_at"));
		assertEquals("ko", LanguageRegistry.resolveMinecraftLanguageCode("ko_kr"));
		assertEquals("en", LanguageRegistry.resolveMinecraftLanguageCode("lol_us"));
		assertEquals("en", LanguageRegistry.resolveMinecraftLanguageCode(""));
		assertEquals("en", LanguageRegistry.resolveMinecraftLanguageCode(null));
	}

	@Test
	void resolvesSourceAndTargetParameters() {
		assertEquals("", LanguageRegistry.resolveSourceParameter("auto"));
		assertEquals("", LanguageRegistry.resolveSourceParameter(""));
		assertEquals("", LanguageRegistry.resolveSourceParameter(null));
		assertEquals("en", LanguageRegistry.resolveSourceParameter("en"));

		assertEquals("ja", LanguageRegistry.resolveTargetParameter("client", "ja_jp"));
		assertEquals("zh-CN", LanguageRegistry.resolveTargetParameter("client", "zh_cn"));
		assertEquals("fr", LanguageRegistry.resolveTargetParameter("fr", "ja_jp"));
	}

	@Test
	void findsPresetLanguages() {
		assertNotNull(LanguageRegistry.findByCode("ja"));
		assertNotNull(LanguageRegistry.findByCode("zh-CN"));
	}
}
