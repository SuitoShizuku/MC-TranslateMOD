package com.mctranslatemod.config;

import com.mctranslatemod.config.gui.TranslateConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

// ADD: ModMenu entrypoint exposing the mod's configuration screen
public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return TranslateConfigScreen::new;
	}
}
