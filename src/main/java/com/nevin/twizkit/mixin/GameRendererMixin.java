package com.nevin.twizkit.mixin;

import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	/** Night Vision brightness toggle. */
	@Inject(method = "nightVisionScale", at = @At("RETURN"), cancellable = true)
	private static void twizkit$nightVision(LivingEntity camera, float a, CallbackInfoReturnable<Float> cir) {
		if (!ConfigManager.get().lighting.nightVisionEffect) {
			cir.setReturnValue(0.0F);
		}
	}
}
