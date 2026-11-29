package com.mctranslatemod.translate;

import com.mctranslatemod.config.ConfigManager;
import com.mctranslatemod.config.LanguageRegistry;
import com.mctranslatemod.config.TranslateConfig;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

// ADD: Manages async translation requests and in-memory LRU caching for books
public final class TranslationService {
	private static final int MAX_CACHE_ENTRIES = 1000;
	private static final AtomicInteger THREAD_COUNTER = new AtomicInteger(1);

	private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
		Thread thread = new Thread(runnable, "mc-translate-worker-" + THREAD_COUNTER.getAndIncrement());
		thread.setDaemon(true);
		return thread;
	});

	private static final GasTranslateClient CLIENT = new GasTranslateClient();

	private static final Map<CacheKey, TranslationEntry> CACHE = Collections.synchronizedMap(
		new LinkedHashMap<>(128, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<CacheKey, TranslationEntry> eldest) {
				return this.size() > MAX_CACHE_ENTRIES;
			}
		}
	);

	private TranslationService() {
	}

	// ADD: Query cached translation state or start an async request when not yet cached
	public static TranslationEntry getOrRequest(String rawText) {
		return requestTranslation(rawText, false, null);
	}

	// ADD: Request translation asynchronously with optional cache bypass and completion callback
	public static TranslationEntry requestTranslation(String rawText, boolean forceRefresh, Consumer<TranslationEntry> onComplete) {
		TranslateConfig config = ConfigManager.get();
		String cleanText = GasTranslateClient.sanitizeBookText(rawText);
		if (cleanText.isBlank()) {
			TranslationEntry emptyEntry = TranslationEntry.success("");
			if (onComplete != null) {
				onComplete.accept(emptyEntry);
			}
			return emptyEntry;
		}

		String apiUrl = config.apiUrl == null ? "" : config.apiUrl.trim();
		if (apiUrl.isEmpty()) {
			TranslationEntry missingEntry = TranslationEntry.missingUrl();
			if (onComplete != null) {
				onComplete.accept(missingEntry);
			}
			return missingEntry;
		}

		String sourceParam = LanguageRegistry.resolveSourceParameter(config.sourceLang);
		String targetParam = resolveCurrentTargetLanguage(config.targetLang);
		CacheKey key = new CacheKey(apiUrl, sourceParam, targetParam, cleanText);

		synchronized (CACHE) {
			if (!forceRefresh) {
				TranslationEntry existing = CACHE.get(key);
				if (existing != null) {
					if (existing.status() != Status.PENDING && onComplete != null) {
						onComplete.accept(existing);
					}
					return existing;
				}
			}
			CACHE.put(key, TranslationEntry.pending());
		}

		CompletableFuture.supplyAsync(() -> CLIENT.translate(apiUrl, sourceParam, targetParam, cleanText), EXECUTOR)
			.whenComplete((result, throwable) -> {
				TranslationEntry finalEntry;
				if (throwable != null) {
					finalEntry = TranslationEntry.error(throwable.getMessage() != null ? throwable.getMessage() : "Unknown error");
				} else if (result.isSuccess()) {
					finalEntry = TranslationEntry.success(result.text());
				} else {
					finalEntry = TranslationEntry.error(result.errorMessage());
				}
				CACHE.put(key, finalEntry);
				if (onComplete != null) {
					onComplete.accept(finalEntry);
				}
			});

		return TranslationEntry.pending();
	}

	// ADD: Invalidate a specific page cache entry so the user can retry translation
	public static void invalidate(String rawText) {
		TranslateConfig config = ConfigManager.get();
		String cleanText = GasTranslateClient.sanitizeBookText(rawText);
		if (cleanText.isBlank()) {
			return;
		}
		String apiUrl = config.apiUrl == null ? "" : config.apiUrl.trim();
		String sourceParam = LanguageRegistry.resolveSourceParameter(config.sourceLang);
		String targetParam = resolveCurrentTargetLanguage(config.targetLang);
		CACHE.remove(new CacheKey(apiUrl, sourceParam, targetParam, cleanText));
	}

	// ADD: Clear all cached translations
	public static void clearCache() {
		CACHE.clear();
	}

	// ADD: Run a non-cached test request for the ModMenu settings screen
	public static CompletableFuture<GasTranslateClient.TranslationResult> testTranslation(
		String apiUrl,
		String configuredSource,
		String configuredTarget,
		String sampleText
	) {
		String sourceParam = LanguageRegistry.resolveSourceParameter(configuredSource);
		String targetParam = resolveCurrentTargetLanguage(configuredTarget);
		return CompletableFuture.supplyAsync(() -> CLIENT.translate(apiUrl, sourceParam, targetParam, sampleText), EXECUTOR);
	}

	// ADD: Resolve target language code using Minecraft's active language setting when set to "client"
	public static String resolveCurrentTargetLanguage(String configuredTarget) {
		Minecraft minecraft = Minecraft.getInstance();
		String mcLang = minecraft != null && minecraft.getLanguageManager() != null
			? minecraft.getLanguageManager().getSelected()
			: "en_us";
		return LanguageRegistry.resolveTargetParameter(configuredTarget, mcLang);
	}

	public enum Status {
		MISSING_URL,
		PENDING,
		SUCCESS,
		ERROR
	}

	public record CacheKey(String apiUrl, String sourceParam, String targetParam, String text) {
	}

	public record TranslationEntry(Status status, String translatedText, String errorMessage) {
		public static TranslationEntry missingUrl() {
			return new TranslationEntry(Status.MISSING_URL, "", "");
		}

		public static TranslationEntry pending() {
			return new TranslationEntry(Status.PENDING, "", "");
		}

		public static TranslationEntry success(String text) {
			return new TranslationEntry(Status.SUCCESS, text, "");
		}

		public static TranslationEntry error(String message) {
			return new TranslationEntry(Status.ERROR, "", message);
		}
	}
}
