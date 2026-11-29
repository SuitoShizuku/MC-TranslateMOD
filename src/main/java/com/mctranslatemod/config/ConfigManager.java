package com.mctranslatemod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mctranslatemod.McTranslateModClient;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

// ADD: Loads and persists TranslateConfig to config/mctranslatemod.json
public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String CONFIG_FILE_NAME = "mctranslatemod.json";
	private static TranslateConfig current = new TranslateConfig();

	private ConfigManager() {
	}

	// ADD: Return the active configuration instance
	public static TranslateConfig get() {
		return current;
	}

	// ADD: Load configuration from disk or write defaults if missing
	public static void load() {
		loadFromPath(getDefaultConfigPath());
	}

	// ADD: Load configuration from an explicit path (also used by unit tests)
	public static void loadFromPath(Path configPath) {
		if (!Files.exists(configPath)) {
			current = new TranslateConfig();
			saveToPath(configPath);
			return;
		}

		try {
			String raw = Files.readString(configPath, StandardCharsets.UTF_8);
			TranslateConfig loaded = GSON.fromJson(raw, TranslateConfig.class);
			if (loaded == null) {
				loaded = new TranslateConfig();
			}
			loaded.sanitize();
			current = loaded;
		} catch (Exception e) {
			McTranslateModClient.LOGGER.warn("Failed to load config from {}, resetting to defaults", configPath, e);
			current = new TranslateConfig();
			saveToPath(configPath);
		}
	}

	// ADD: Update and persist active configuration
	public static void updateAndSave(TranslateConfig updated) {
		updated.sanitize();
		current = updated.copy();
		save();
	}

	// ADD: Persist current configuration to default path
	public static void save() {
		saveToPath(getDefaultConfigPath());
	}

	// ADD: Persist configuration to an explicit path
	public static void saveToPath(Path configPath) {
		try {
			Files.createDirectories(configPath.getParent());
			current.sanitize();
			Files.writeString(configPath, GSON.toJson(current), StandardCharsets.UTF_8);
		} catch (IOException e) {
			McTranslateModClient.LOGGER.error("Failed to save config to {}", configPath, e);
		}
	}

	private static Path getDefaultConfigPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE_NAME);
	}
}
