package com.mctranslatemod.config;

// EDIT: Add chat translation and button position settings to persistent configuration
public class TranslateConfig {
	public String apiUrl = "";
	public String sourceLang = LanguageRegistry.AUTO_SOURCE;
	public String targetLang = LanguageRegistry.FOLLOW_CLIENT_TARGET;
	public boolean autoTranslateBooks = true;
	public boolean prefetchNextPage = true;
	public boolean autoTranslateChat = true;
	public ChatButtonPosition chatButtonPosition = ChatButtonPosition.AFTER;

	// ADD: Create a copy of the current configuration
	public TranslateConfig copy() {
		TranslateConfig copy = new TranslateConfig();
		copy.apiUrl = this.apiUrl;
		copy.sourceLang = this.sourceLang;
		copy.targetLang = this.targetLang;
		copy.autoTranslateBooks = this.autoTranslateBooks;
		copy.prefetchNextPage = this.prefetchNextPage;
		copy.autoTranslateChat = this.autoTranslateChat;
		copy.chatButtonPosition = this.chatButtonPosition;
		return copy;
	}

	// ADD: Ensure all fields hold valid non-null values after deserialization
	public void sanitize() {
		this.apiUrl = this.apiUrl == null ? "" : this.apiUrl.trim();
		if (this.sourceLang == null || this.sourceLang.isBlank()) {
			this.sourceLang = LanguageRegistry.AUTO_SOURCE;
		} else {
			this.sourceLang = this.sourceLang.trim();
		}
		if (this.targetLang == null || this.targetLang.isBlank()) {
			this.targetLang = LanguageRegistry.FOLLOW_CLIENT_TARGET;
		} else {
			this.targetLang = this.targetLang.trim();
		}
		if (this.chatButtonPosition == null) {
			this.chatButtonPosition = ChatButtonPosition.AFTER;
		}
	}

	// ADD: Placement options for the clickable chat translation icon button
	public enum ChatButtonPosition {
		BEFORE,
		AFTER,
		HIDDEN
	}
}
