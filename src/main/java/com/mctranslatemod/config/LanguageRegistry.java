package com.mctranslatemod.config;

import java.util.List;
import java.util.Locale;
import java.util.Map;

// ADD: Language codes and Minecraft-to-Google translation mapping registry
public final class LanguageRegistry {
	public static final String AUTO_SOURCE = "auto";
	public static final String FOLLOW_CLIENT_TARGET = "client";

	// ADD: Supported preset languages (ISO 639-1 / BCP-47 codes used by Google Apps Script LanguageApp)
	public static final List<LanguageOption> PRESET_LANGUAGES = List.of(
		new LanguageOption("ja", "日本語", "Japanese"),
		new LanguageOption("en", "英語", "English"),
		new LanguageOption("zh-CN", "中国語 (簡体字)", "Chinese (Simplified)"),
		new LanguageOption("zh-TW", "中国語 (繁体字)", "Chinese (Traditional)"),
		new LanguageOption("ko", "韓国語", "Korean"),
		new LanguageOption("fr", "フランス語", "French"),
		new LanguageOption("de", "ドイツ語", "German"),
		new LanguageOption("es", "スペイン語", "Spanish"),
		new LanguageOption("pt", "ポルトガル語", "Portuguese"),
		new LanguageOption("ru", "ロシア語", "Russian"),
		new LanguageOption("it", "イタリア語", "Italian"),
		new LanguageOption("nl", "オランダ語", "Dutch"),
		new LanguageOption("pl", "ポーランド語", "Polish"),
		new LanguageOption("uk", "ウクライナ語", "Ukrainian"),
		new LanguageOption("vi", "ベトナム語", "Vietnamese"),
		new LanguageOption("th", "タイ語", "Thai"),
		new LanguageOption("id", "インドネシア語", "Indonesian"),
		new LanguageOption("ms", "マレー語", "Malay"),
		new LanguageOption("tl", "フィリピノ語 (タガログ語)", "Filipino"),
		new LanguageOption("tr", "トルコ語", "Turkish"),
		new LanguageOption("ar", "アラビア語", "Arabic"),
		new LanguageOption("hi", "ヒンディー語", "Hindi"),
		new LanguageOption("bn", "ベンガル語", "Bengali"),
		new LanguageOption("sv", "スウェーデン語", "Swedish"),
		new LanguageOption("no", "ノルウェー語", "Norwegian"),
		new LanguageOption("da", "デンマーク語", "Danish"),
		new LanguageOption("fi", "フィンランド語", "Finnish"),
		new LanguageOption("cs", "チェコ語", "Czech"),
		new LanguageOption("sk", "スロバキア語", "Slovak"),
		new LanguageOption("hu", "ハンガリー語", "Hungarian"),
		new LanguageOption("ro", "ルーマニア語", "Romanian"),
		new LanguageOption("bg", "ブルガリア語", "Bulgarian"),
		new LanguageOption("el", "ギリシャ語", "Greek"),
		new LanguageOption("he", "ヘブライ語", "Hebrew"),
		new LanguageOption("fa", "ペルシャ語", "Persian"),
		new LanguageOption("ur", "ウルドゥー語", "Urdu"),
		new LanguageOption("ta", "タミル語", "Tamil"),
		new LanguageOption("te", "テルグ語", "Telugu"),
		new LanguageOption("mr", "マラーティー語", "Marathi"),
		new LanguageOption("sw", "スワヒリ語", "Swahili"),
		new LanguageOption("af", "アフリカーンス語", "Afrikaans"),
		new LanguageOption("ca", "カタロニア語", "Catalan"),
		new LanguageOption("hr", "クロアチア語", "Croatian"),
		new LanguageOption("sr", "セルビア語", "Serbian"),
		new LanguageOption("sl", "スロベニア語", "Slovenian"),
		new LanguageOption("et", "エストニア語", "Estonian"),
		new LanguageOption("lv", "ラトビア語", "Latvian"),
		new LanguageOption("lt", "リトアニア語", "Lithuanian"),
		new LanguageOption("is", "アイスランド語", "Icelandic"),
		new LanguageOption("ga", "アイルランド語", "Irish"),
		new LanguageOption("cy", "ウェールズ語", "Welsh"),
		new LanguageOption("la", "ラテン語", "Latin"),
		new LanguageOption("eo", "エスペラント語", "Esperanto")
	);

	// ADD: Explicit Minecraft language code overrides for Google Translate compatibility
	private static final Map<String, String> MINECRAFT_TO_GOOGLE_OVERRIDES = Map.ofEntries(
		Map.entry("zh_cn", "zh-CN"),
		Map.entry("zh_sg", "zh-CN"),
		Map.entry("zh_hans", "zh-CN"),
		Map.entry("zh_tw", "zh-TW"),
		Map.entry("zh_hk", "zh-TW"),
		Map.entry("zh_hant", "zh-TW"),
		Map.entry("lzh", "zh-TW"),
		Map.entry("nb_no", "no"),
		Map.entry("nn_no", "no"),
		Map.entry("no_no", "no"),
		Map.entry("he_il", "he"),
		Map.entry("iw_il", "he"),
		Map.entry("fil_ph", "tl"),
		Map.entry("tl_ph", "tl"),
		Map.entry("jv_id", "jw"),
		Map.entry("ja_kanji", "ja"),
		Map.entry("en_pt", "en"),
		Map.entry("enws", "en"),
		Map.entry("lol_us", "en"),
		Map.entry("en_ud", "en"),
		Map.entry("bar", "de"),
		Map.entry("ksh", "de"),
		Map.entry("nds_de", "de"),
		Map.entry("sxu", "de"),
		Map.entry("es_ar", "es"),
		Map.entry("es_cl", "es"),
		Map.entry("es_ec", "es"),
		Map.entry("es_es", "es"),
		Map.entry("es_mx", "es"),
		Map.entry("es_uy", "es"),
		Map.entry("es_ve", "es"),
		Map.entry("pt_br", "pt"),
		Map.entry("pt_pt", "pt"),
		Map.entry("fr_ca", "fr"),
		Map.entry("fr_fr", "fr")
	);

	private LanguageRegistry() {
	}

	// ADD: Convert a Minecraft client language code (e.g. "ja_jp") to a Google Translate code (e.g. "ja")
	public static String resolveMinecraftLanguageCode(String minecraftCode) {
		if (minecraftCode == null || minecraftCode.isBlank()) {
			return "en";
		}

		String normalized = minecraftCode.trim().toLowerCase(Locale.ROOT);
		String override = MINECRAFT_TO_GOOGLE_OVERRIDES.get(normalized);
		if (override != null) {
			return override;
		}

		int underscoreIndex = normalized.indexOf('_');
		if (underscoreIndex > 0) {
			return normalized.substring(0, underscoreIndex);
		}

		return normalized;
	}

	// ADD: Resolve effective source parameter sent to GAS ("auto" becomes empty string "" for auto-detection)
	public static String resolveSourceParameter(String configuredSource) {
		if (configuredSource == null || configuredSource.isBlank() || AUTO_SOURCE.equalsIgnoreCase(configuredSource.trim())) {
			return "";
		}
		return configuredSource.trim();
	}

	// ADD: Resolve effective target parameter sent to GAS ("client" follows Minecraft language setting)
	public static String resolveTargetParameter(String configuredTarget, String minecraftLanguageCode) {
		if (configuredTarget == null || configuredTarget.isBlank() || FOLLOW_CLIENT_TARGET.equalsIgnoreCase(configuredTarget.trim())) {
			return resolveMinecraftLanguageCode(minecraftLanguageCode);
		}
		return configuredTarget.trim();
	}

	// ADD: Look up a preset language option by code
	public static LanguageOption findByCode(String code) {
		if (code == null) {
			return null;
		}
		for (LanguageOption option : PRESET_LANGUAGES) {
			if (option.code().equalsIgnoreCase(code.trim())) {
				return option;
			}
		}
		return null;
	}

	// ADD: Immutable language descriptor
	public record LanguageOption(String code, String japaneseName, String englishName) {
		public String formatLabel(boolean preferJapanese) {
			String name = preferJapanese ? this.japaneseName : this.englishName;
			return name + " (" + this.code + ")";
		}
	}
}
