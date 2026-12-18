package com.nevin.twizkit.mixin;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.hud.ArmorHudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor HUD at the bottom right: lift the subtitles above it. */
@Mixin(SubtitleOverlay.class)
public abstract class SubtitleOverlayMixin {
	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;translate(FF)Lorg/joml/Matrix3x2f;", shift = At.Shift.AFTER))
	private void twizkit$liftSubtitles(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		var c = ConfigManager.get().armorHud;
		if (!c.pushSubtitles || c.anchor != ModConfig.Anchor.BOTTOM || c.side != ModConfig.Side.RIGHT) {
			return;
		}
		int[] b = ArmorHudElement.effectiveBounds(Minecraft.getInstance(), graphics.guiWidth(), graphics.guiHeight());
		if (b != null) {
			// subtitles normally sit about 25 pixels above the bottom of the screen
			graphics.pose().translate(0.0F, -Math.max(b[3] - 25, 0));
		}
	}
}
