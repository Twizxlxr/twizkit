package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	/** Fire height: move the burning overlay before it is submitted. */
	@Inject(method = "submitFire", at = @At("HEAD"))
	private static void twizkit$fireDown(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.pushPose();
		poseStack.translate(0.0F, ConfigManager.get().overlays.fireHeight / 100.0F, 0.0F);
	}

	@Inject(method = "submitFire", at = @At("TAIL"))
	private static void twizkit$fireRestore(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.popPose();
	}

	/** Totem animation size. */
	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void twizkit$totemSize(PoseStack poseStack, float x, float y, float z, Operation<Void> original) {
		float s = ConfigManager.get().overlays.totemSizePercent / 100.0F;
		original.call(poseStack, x * s, y * s, z * s);
	}
}
