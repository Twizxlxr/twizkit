package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonRendererMixin {
	/** Shield height and per-item size, applied just before the held item is drawn. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void twizkit$adjustItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
	                              InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack,
	                              SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
		ModConfig.Overlays c = ConfigManager.get().overlays;
		if (itemStack.getItem() instanceof ShieldItem && c.shieldHeight != 0) {
			poseStack.translate(0.0F, c.shieldHeight / 100.0F, 0.0F);
		}
		if (c.totemHeight != 0 && itemStack.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
			poseStack.translate(0.0F, c.totemHeight / 100.0F, 0.0F);
		}
		if (!c.itemScale.isEmpty()) {
			Integer percent = c.itemScale.get(BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString());
			if (percent != null && percent != 100) {
				float s = percent / 100.0F;
				poseStack.scale(s, s, s);
			}
		}
	}

	/** Riptide shield fix: a shield in the other hand keeps its normal place while spinning. */
	@ModifyExpressionValue(method = "submitArmWithItem", at = @At(value = "FIELD",
			target = "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;isAutoSpinAttack:Z"))
	private boolean twizkit$riptideShield(boolean spinning, @Local(argsOnly = true) ItemStack itemStack) {
		return spinning && !(ConfigManager.get().overlays.riptideShieldFix && itemStack.getItem() instanceof ShieldItem);
	}
}
