package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig.OutlineMode;
import com.nevin.twizkit.feature.BlockOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block outline colour, rainbow, thickness, off and auto-hide. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
	private void twizkit$hideOutline(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState levelRenderState, CallbackInfo ci) {
		BlockOutlineRenderState state = levelRenderState.blockOutlineRenderState;
		if (state != null && !state.highContrast() && BlockOutline.hidden(Minecraft.getInstance())) {
			ci.cancel();
		}
	}

	/** The normal (not high-contrast) outline: the second submitHitOutline call in the method. */
	@WrapOperation(method = "submitBlockOutline", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;submitHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/state/level/BlockOutlineRenderState;IFZ)V",
			ordinal = 1))
	private void twizkit$outlineColour(LevelRenderer self, PoseStack poseStack, SubmitNodeCollector collector, RenderType renderType,
	                                 BlockOutlineRenderState state, int color, float width, boolean afterTerrain, Operation<Void> original) {
		OutlineMode mode = ConfigManager.get().outline.mode;
		if (state.highContrast() || mode == OutlineMode.VANILLA) {
			original.call(self, poseStack, collector, renderType, state, color, width, afterTerrain);
			return;
		}
		float newWidth = BlockOutline.width(width);
		if (mode == OutlineMode.RAINBOW) {
			BlockOutline.submitRainbow(poseStack, collector, renderType, state, newWidth);
			return;
		}
		original.call(self, poseStack, collector, renderType, state, BlockOutline.color(Minecraft.getInstance(), state, color), newWidth, afterTerrain);
	}
}
