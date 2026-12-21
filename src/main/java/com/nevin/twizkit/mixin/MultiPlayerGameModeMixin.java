package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.DurabilityWatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops a nearly broken diamond or netherite tool from mining, attacking or being used.
 * The action is simply not sent to the server, so this works on any server.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	@org.spongepowered.asm.mixin.Unique
	private static boolean mainHandBlocked() {
		return DurabilityWatch.blocks(Minecraft.getInstance().player, InteractionHand.MAIN_HAND);
	}

	/** Slot lock: Q in the world does not drop a locked hotbar item. */
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void twizkit$lockedDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
		if (com.nevin.twizkit.feature.SlotLock.blocksDrop(player)) {
			com.nevin.twizkit.feature.SlotLock.blockedMessage();
			ci.cancel();
		}
	}

	@Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
	private void twizkit$stopMining(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		if (mainHandBlocked()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
	private void twizkit$stopMiningContinue(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		if (mainHandBlocked()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void twizkit$stopAttack(Player player, Entity entity, CallbackInfo ci) {
		if (DurabilityWatch.blocks(player, InteractionHand.MAIN_HAND)) {
			ci.cancel();
		}
	}

	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void twizkit$stopUseOnBlock(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		com.nevin.twizkit.feature.ChestMemory.onUseBlock(hit.getBlockPos());
		if (DurabilityWatch.blocks(player, hand)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
	private void twizkit$stopUse(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (DurabilityWatch.blocks(player, hand)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
