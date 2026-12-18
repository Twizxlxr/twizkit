package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nevin.twizkit.feature.Zoom;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/** Scroll to zoom further while zoomed, instead of changing the hotbar slot. */
	@Inject(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"), cancellable = true)
	private void twizkit$scrollZoom(long handle, double xoffset, double yoffset, CallbackInfo ci, @Local(ordinal = 0) int wheel) {
		if (Zoom.onScroll(wheel)) {
			ci.cancel();
		}
	}

	/** Slower mouse while zoomed. */
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void twizkit$zoomSensitivity(LocalPlayer player, double xo, double yo, Operation<Void> original) {
		double factor = Zoom.sensitivityFactor();
		original.call(player, xo * factor, yo * factor);
	}

	/** Cinematic camera while zoomed. */
	@ModifyExpressionValue(method = "turnPlayer", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;smoothCamera:Z"))
	private boolean twizkit$cinematic(boolean smooth) {
		return smooth || Zoom.cinematic();
	}
}
