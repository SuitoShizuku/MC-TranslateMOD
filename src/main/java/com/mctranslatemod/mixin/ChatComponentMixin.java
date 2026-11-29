package com.mctranslatemod.mixin;

import com.mctranslatemod.chat.ChatComponentBridge;
import com.mctranslatemod.chat.ChatTranslationManager;
import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ADD: Mixin into ChatComponent to attach translation icons and dynamically replace messages upon translation
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements ChatComponentBridge {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;
	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;
	@Shadow
	private int chatScrollbarPos;
	@Shadow
	private boolean newMessageSinceScroll;

	@Shadow
	protected abstract void refreshTrimmedMessages();

	@Shadow
	public abstract int getLinesPerPage();

	@Unique
	private ChatTranslationManager.@Nullable PreparedMessage mctranslatemod$pendingPrepared;

	@ModifyVariable(
		method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
		at = @At("HEAD"),
		argsOnly = true,
		ordinal = 0
	)
	private Component mctranslatemod$attachChatIcon(Component contents) {
		ChatTranslationManager.PreparedMessage prepared = ChatTranslationManager.prepareMessage(contents);
		this.mctranslatemod$pendingPrepared = prepared;
		return prepared.displayComponent();
	}

	@Inject(
		method = "addMessageToQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V",
		at = @At("TAIL")
	)
	private void mctranslatemod$onAddMessageToQueue(GuiMessage message, CallbackInfo ci) {
		if (this.mctranslatemod$pendingPrepared != null) {
			ChatTranslationManager.commitMessage(this.mctranslatemod$pendingPrepared, message);
			this.mctranslatemod$pendingPrepared = null;
		}
	}

	@Inject(
		method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
		at = @At("TAIL")
	)
	private void mctranslatemod$cleanupPendingPrepared(
		Component contents,
		@Nullable MessageSignature signature,
		GuiMessageSource source,
		@Nullable GuiMessageTag tag,
		CallbackInfo ci
	) {
		this.mctranslatemod$pendingPrepared = null;
	}

	@Inject(method = "clearMessages(Z)V", at = @At("TAIL"))
	private void mctranslatemod$onClearMessages(boolean history, CallbackInfo ci) {
		ChatTranslationManager.clearTrackedMessages();
	}

	@Override
	public boolean mctranslatemod$replaceGuiMessage(GuiMessage target, GuiMessage replacement) {
		for (int i = 0; i < this.allMessages.size(); i++) {
			if (this.allMessages.get(i) == target) {
				this.allMessages.set(i, replacement);
				this.mctranslatemod$refreshTrimmedPreservingScroll();
				return true;
			}
		}
		return false;
	}

	@Override
	public void mctranslatemod$refreshAllChatDecorations() {
		boolean modified = false;
		for (int i = 0; i < this.allMessages.size(); i++) {
			GuiMessage current = this.allMessages.get(i);
			ChatTranslationManager.TrackedMessage tracked = ChatTranslationManager.findByGuiMessage(current);
			if (tracked != null) {
				GuiMessage rebuilt = new GuiMessage(
					current.addedTime(),
					ChatTranslationManager.buildDisplayComponent(tracked),
					current.signature(),
					current.source(),
					current.tag()
				);
				this.allMessages.set(i, rebuilt);
				tracked.currentGuiMessage = rebuilt;
				modified = true;
			}
		}
		if (modified) {
			this.mctranslatemod$refreshTrimmedPreservingScroll();
		}
	}

	@Unique
	private void mctranslatemod$refreshTrimmedPreservingScroll() {
		int savedScroll = this.chatScrollbarPos;
		boolean savedNewMessageSinceScroll = this.newMessageSinceScroll;
		this.refreshTrimmedMessages();
		int maxScroll = Math.max(0, this.trimmedMessages.size() - this.getLinesPerPage());
		this.chatScrollbarPos = Math.max(0, Math.min(savedScroll, maxScroll));
		this.newMessageSinceScroll = savedNewMessageSinceScroll;
	}
}
