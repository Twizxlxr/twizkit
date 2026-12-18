package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.hud.ArmorHudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Armor HUD at the top centre: start the boss bars below it. */
@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "CONSTANT", args = "intValue=12", ordinal = 0))
	private int twizkit$pushBossBars(int yOffset) {
		var c = ConfigManager.get().armorHud;
		if (!c.pushBossBars || c.anchor != ModConfig.Anchor.TOP_CENTER) {
			return yOffset;
		}
		Minecraft mc = Minecraft.getInstance();
		int[] b = ArmorHudElement.effectiveBounds(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
		return b == null ? yOffset : yOffset + b[1] + b[3];
	}
}
