package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.ChatAccess;
import com.nevin.twizkit.feature.ChatTweaks;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Chat tweaks: timestamps, stacking, longer history, search filtering and finding the message under the mouse. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements ChatAccess {
	@Shadow
	@Final
	private Minecraft minecraft;
	@Shadow
	@Final
	private List<GuiMessage> allMessages;
	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;
	@Shadow
	private int chatScrollbarPos;

	@Shadow
	private void refreshTrimmedMessages() {
		throw new AssertionError();
	}

	@Shadow
	private double getScale() {
		throw new AssertionError();
	}

	@Shadow
	private int getLineHeight() {
		throw new AssertionError();
	}

	@Shadow
	private int getWidth() {
		throw new AssertionError();
	}

	@Shadow
	public abstract int getLinesPerPage();

	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true)
	private Component twizkit$decorate(Component contents, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.client.multiplayer.chat.GuiMessageSource source) {
		// server messages may announce a restart; player messages may mention you
		if (source == net.minecraft.client.multiplayer.chat.GuiMessageSource.PLAYER) {
			com.nevin.twizkit.feature.AwayAlerts.onPlayerMessage(contents.getString());
		} else if (source == net.minecraft.client.multiplayer.chat.GuiMessageSource.SYSTEM_SERVER) {
			com.nevin.twizkit.feature.RestartCountdown.onServerMessage(contents.getString());
		}
		return ChatTweaks.decorate(contents, this);
	}

	/** While searching, new messages that don't match are kept but not shown. */
	@WrapOperation(method = "addMessage", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V"))
	private void twizkit$showIfSearched(ChatComponent chat, GuiMessage message, Operation<Void> original) {
		if (ChatTweaks.matches(message)) {
			original.call(chat, message);
		}
	}

	@WrapOperation(method = "refreshTrimmedMessages", at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
	private boolean twizkit$searchFilter(Predicate<GuiMessage> filter, Object message, Operation<Boolean> original) {
		return original.call(filter, message) && ChatTweaks.matches((GuiMessage) message);
	}

	/** Vanilla keeps 100 messages and 100 lines. */
	@ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100))
	private int twizkit$moreMessages(int vanilla) {
		return Math.max(vanilla, ConfigManager.get().chat.historySize);
	}

	@ModifyConstant(method = "addMessageToDisplayQueue", constant = @Constant(intValue = 100))
	private int twizkit$moreLines(int vanilla) {
		return Math.max(vanilla, ConfigManager.get().chat.historySize * 3);
	}

	/** Messages you sent, for the up arrow. */
	@ModifyConstant(method = "addRecentChat", constant = @Constant(intValue = 100))
	private int twizkit$moreSent(int vanilla) {
		return Math.max(vanilla, ConfigManager.get().chat.historySize);
	}

	@Override
	public List<GuiMessage> twizkit$messages() {
		return this.allMessages;
	}

	@Override
	public void twizkit$refresh() {
		this.refreshTrimmedMessages();
	}

	@Override
	public int twizkit$visibleLines() {
		return this.trimmedMessages.size();
	}

	@Override
	public @Nullable GuiMessage twizkit$messageAt(double mouseX, double mouseY) {
		// same layout as ChatComponent's drawing code
		double scale = this.getScale();
		int screenHeight = this.minecraft.getWindow().getGuiScaledHeight();
		int chatBottom = Mth.floor((screenHeight - 40) / scale);
		double x = mouseX / scale - 4;
		double y = mouseY / scale;
		int maxWidth = Mth.ceil(this.getWidth() / scale);
		if (y > chatBottom || x < -4 || x > maxWidth + 8) {
			return null;
		}
		int lineIndex = (int) ((chatBottom - y) / this.getLineHeight());
		int visible = Math.min(this.trimmedMessages.size() - this.chatScrollbarPos, this.getLinesPerPage());
		if (lineIndex < 0 || lineIndex >= visible) {
			return null;
		}
		return this.trimmedMessages.get(lineIndex + this.chatScrollbarPos).parent();
	}
}
