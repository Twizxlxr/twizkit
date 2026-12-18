package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void twizkit$worldFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		Zoom.frame(Minecraft.getInstance());
		float fov = (float) (cir.getReturnValueF() / Zoom.divisor());
		if (ConfigManager.get().fov.extendedRange) {
			fov = Math.min(fov, 170.0F);
		}
		cir.setReturnValue(fov);
	}

	@Inject(method = "calculateHudFov", at = @At("RETURN"), cancellable = true)
	private void twizkit$handFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (ConfigManager.get().zoom.affectHand && Zoom.isZoomed()) {
			cir.setReturnValue((float) (cir.getReturnValueF() / Zoom.divisor()));
		}
	}

	/** Calmer view bobbing while zoomed. */
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/entity/ClientAvatarState;getInterpolatedBob(F)F"))
	private float twizkit$bob(float bob) {
		if (ConfigManager.get().zoom.relativeViewBobbing && Zoom.isZoomed()) {
			return (float) (bob / Zoom.divisor());
		}
		return bob;
	}
}
