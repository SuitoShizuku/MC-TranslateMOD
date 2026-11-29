package com.mctranslatemod.chat;

import net.minecraft.client.multiplayer.chat.GuiMessage;

// ADD: Bridge interface implemented by ChatComponentMixin to update existing chat messages safely
public interface ChatComponentBridge {
	boolean mctranslatemod$replaceGuiMessage(GuiMessage target, GuiMessage replacement);

	void mctranslatemod$refreshAllChatDecorations();
}
