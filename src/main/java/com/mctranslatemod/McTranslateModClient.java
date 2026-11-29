package com.mctranslatemod;

import com.mctranslatemod.config.ConfigManager;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// ADD: Client mod entrypoint for MC Translate MOD
public class McTranslateModClient implements ClientModInitializer {
	public static final String MOD_ID = "mctranslatemod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		// ADD: Load persistent configuration on client startup
		ConfigManager.load();
		LOGGER.info("MC Translate MOD initialized");
	}
}
