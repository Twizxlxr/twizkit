package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.feature.SlotLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void twizkit$endTick(CallbackInfo ci) {
		TwizKit.onEndTick((Minecraft) (Object) this);
	}

	/** Slot lock: F (swap hands) does not move a locked hotbar or offhand item. */
	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void twizkit$lockedHandSwap(ClientPacketListener connection, Packet<?> packet, Operation<Void> original) {
		Minecraft mc = (Minecraft) (Object) this;
		if (packet instanceof ServerboundPlayerActionPacket action
				&& action.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
				&& mc.player != null && SlotLock.blocksHandSwap(mc.player)) {
			SlotLock.blockedMessage();
			return;
		}
		original.call(connection, packet);
	}
}
