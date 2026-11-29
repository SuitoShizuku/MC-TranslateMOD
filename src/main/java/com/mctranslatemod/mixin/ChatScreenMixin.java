package com.mctranslatemod.mixin;

import com.mctranslatemod.chat.ChatTranslationManager;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// ADD: Mixin into ChatScreen to handle clicks on custom chat translation icon buttons
@Mixin(ChatScreen.class)
public class ChatScreenMixin {
	@Inject(
		method = "handleComponentClicked(Lnet/minecraft/network/chat/Style;Z)Z",
		at = @At("HEAD"),
		cancellable = true
	)
	private void mctranslatemod$onHandleComponentClicked(Style clicked, boolean allowInsertions, CallbackInfoReturnable<Boolean> cir) {
		if (!allowInsertions && clicked.getClickEvent() instanceof ClickEvent.Custom customEvent
			&& ChatTranslationManager.CHAT_TRANSLATE_ACTION.equals(customEvent.id())) {
			customEvent.payload().ifPresent(tag -> {
				if (tag instanceof StringTag(String value)) {
					try {
						long messageId = Long.parseLong(value);
						ChatTranslationManager.forceTranslate(messageId);
					} catch (NumberFormatException ignored) {
					}
				}
			});
			cir.setReturnValue(true);
		}
	}
}
