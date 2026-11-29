package com.mctranslatemod.translate;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

// ADD: HTTP client for Google Apps Script translation API (Qiita reference format)
public class GasTranslateClient {
	private static final int MAX_ENCODED_TEXT_LENGTH = 3000;
	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
	private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
	private static final Pattern FORMATTING_CODE_PATTERN = Pattern.compile("(?i)\\u00A7[0-9A-FK-OR]");

	private final HttpClient httpClient;

	public GasTranslateClient() {
		this(HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NORMAL)
			.connectTimeout(CONNECT_TIMEOUT)
			.build());
	}

	// ADD: Package-private constructor for testability with mock HttpClient
	GasTranslateClient(HttpClient httpClient) {
		this.httpClient = httpClient;
	}

	// ADD: Translate text synchronously via GAS GET endpoint, splitting long pages safely
	public TranslationResult translate(String apiUrl, String sourceParam, String targetParam, String rawText) {
		String cleanText = sanitizeBookText(rawText);
		if (cleanText.isBlank()) {
			return TranslationResult.success("");
		}

		String normalizedUrl = apiUrl == null ? "" : apiUrl.trim();
		if (normalizedUrl.isEmpty()) {
			return TranslationResult.error("翻訳API URLが設定されていません");
		}
		if (!isValidHttpUrl(normalizedUrl)) {
			return TranslationResult.error("翻訳API URLは http:// または https:// で始めてください");
		}

		String effectiveSource = sourceParam == null ? "" : sourceParam.trim();
		String effectiveTarget = targetParam == null ? "en" : targetParam.trim();
		if (effectiveTarget.isEmpty()) {
			effectiveTarget = "en";
		}

		// ADD: Avoid calling LanguageApp.translate when source and target are explicitly identical
		if (!effectiveSource.isEmpty() && effectiveSource.equalsIgnoreCase(effectiveTarget)) {
			return TranslationResult.success(cleanText);
		}

		List<String> chunks = splitIntoChunks(cleanText, MAX_ENCODED_TEXT_LENGTH);
		StringBuilder combined = new StringBuilder();
		for (int i = 0; i < chunks.size(); i++) {
			TranslationResult chunkResult = sendSingleRequest(normalizedUrl, effectiveSource, effectiveTarget, chunks.get(i));
			if (!chunkResult.isSuccess()) {
				return chunkResult;
			}
			if (i > 0) {
				combined.append('\n');
			}
			combined.append(chunkResult.text());
		}

		return TranslationResult.success(combined.toString());
	}

	private TranslationResult sendSingleRequest(String baseUrl, String source, String target, String text) {
		URI requestUri;
		try {
			requestUri = buildRequestUri(baseUrl, source, target, text);
		} catch (IllegalArgumentException e) {
			return TranslationResult.error("URL形式が不正です: " + e.getMessage());
		}

		HttpRequest request = HttpRequest.newBuilder(requestUri)
			.GET()
			.timeout(REQUEST_TIMEOUT)
			.header("Accept", "application/json, text/plain, */*")
			.header("User-Agent", "MC-TranslateMOD/1.0")
			.build();

		try {
			HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			return parseGasResponse(response.statusCode(), response.body());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return TranslationResult.error("翻訳リクエストが中断されました");
		} catch (IOException e) {
			String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
			return TranslationResult.error("通信エラー: " + msg);
		}
	}

	// ADD: Build GET request URI with ?text=...&source=...&target=... parameters
	public static URI buildRequestUri(String baseUrl, String source, String target, String text) {
		String trimmed = baseUrl.trim();
		String separator;
		if (!trimmed.contains("?")) {
			separator = "?";
		} else if (trimmed.endsWith("?") || trimmed.endsWith("&")) {
			separator = "";
		} else {
			separator = "&";
		}

		String query = "text=" + encodeParam(text)
			+ "&source=" + encodeParam(source)
			+ "&target=" + encodeParam(target);
		return URI.create(trimmed + separator + query);
	}

	// ADD: Parse JSON response formatted as {"code":200,"text":"..."}
	public static TranslationResult parseGasResponse(int statusCode, String body) {
		String safeBody = body == null ? "" : body.trim();
		if (safeBody.startsWith("<")) {
			return TranslationResult.error("GASがHTMLを返しました (HTTP " + statusCode + ")。デプロイのアクセス権限が「全員」か確認してください");
		}

		if (statusCode < 200 || statusCode >= 300) {
			return TranslationResult.error("HTTPエラー (" + statusCode + ")");
		}

		if (safeBody.isEmpty()) {
			return TranslationResult.error("APIレスポンスが空です");
		}

		try {
			JsonElement element = JsonParser.parseString(safeBody);
			if (!element.isJsonObject()) {
				return TranslationResult.error("JSONオブジェクト以外のレスポンスを受信しました");
			}
			JsonObject json = element.getAsJsonObject();
			int apiCode = json.has("code") && json.get("code").isJsonPrimitive() ? json.get("code").getAsInt() : 200;
			String textField = extractStringField(json, "text");
			if (textField == null) {
				textField = extractStringField(json, "translatedText");
			}

			if (apiCode != 200) {
				String reason = textField != null && !textField.isBlank() ? textField : "API code " + apiCode;
				return TranslationResult.error("翻訳APIエラー (" + apiCode + "): " + reason);
			}

			if (textField == null) {
				return TranslationResult.error("レスポンスJSONに text フィールドがありません");
			}

			return TranslationResult.success(textField);
		} catch (Exception e) {
			return TranslationResult.error("レスポンスJSONの解析に失敗しました");
		}
	}

	private static String extractStringField(JsonObject json, String key) {
		if (!json.has(key) || json.get(key).isJsonNull()) {
			return null;
		}
		return json.get(key).getAsString();
	}

	// ADD: Remove Minecraft formatting codes (§a, §l, etc.) while keeping newlines
	public static String sanitizeBookText(String rawText) {
		if (rawText == null || rawText.isEmpty()) {
			return "";
		}
		return FORMATTING_CODE_PATTERN.matcher(rawText).replaceAll("");
	}

	// ADD: Validate HTTP/HTTPS URL syntax
	public static boolean isValidHttpUrl(String url) {
		if (url == null || url.isBlank()) {
			return false;
		}
		try {
			URI uri = URI.create(url.trim());
			String scheme = uri.getScheme();
			return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
				&& uri.getHost() != null
				&& !uri.getHost().isBlank();
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	// ADD: Split text into chunks whose URL-encoded length stays within safe GET URL limits
	static List<String> splitIntoChunks(String text, int maxEncodedLength) {
		if (encodeParam(text).length() <= maxEncodedLength) {
			return List.of(text);
		}

		List<String> chunks = new ArrayList<>();
		String[] lines = text.split("\n", -1);
		StringBuilder current = new StringBuilder();

		for (String line : lines) {
			String candidate = current.isEmpty() ? line : current + "\n" + line;
			if (encodeParam(candidate).length() <= maxEncodedLength) {
				if (!current.isEmpty()) {
					current.append('\n');
				}
				current.append(line);
			} else {
				if (!current.isEmpty()) {
					chunks.add(current.toString());
					current.setLength(0);
				}
				if (encodeParam(line).length() <= maxEncodedLength) {
					current.append(line);
				} else {
					splitLongLine(line, maxEncodedLength, chunks, current);
				}
			}
		}

		if (!current.isEmpty()) {
			chunks.add(current.toString());
		}

		return chunks.isEmpty() ? List.of(text) : chunks;
	}

	private static void splitLongLine(String line, int maxEncodedLength, List<String> chunks, StringBuilder current) {
		int start = 0;
		while (start < line.length()) {
			int end = start + 1;
			while (end < line.length() && encodeParam(line.substring(start, end + 1)).length() <= maxEncodedLength) {
				end++;
			}
			String piece = line.substring(start, end);
			if (end < line.length()) {
				chunks.add(piece);
			} else {
				current.append(piece);
			}
			start = end;
		}
	}

	private static String encodeParam(String value) {
		if (value == null || value.isEmpty()) {
			return "";
		}
		return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
	}

	// ADD: Synchronous translation call result
	public record TranslationResult(boolean isSuccess, String text, String errorMessage) {
		public static TranslationResult success(String text) {
			return new TranslationResult(true, text, "");
		}

		public static TranslationResult error(String errorMessage) {
			return new TranslationResult(false, "", errorMessage);
		}
	}
}
