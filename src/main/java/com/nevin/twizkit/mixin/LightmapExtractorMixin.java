package com.nevin.twizkit.mixin;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.Fullbright;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fullbright: raise the lightmap brightness after vanilla has filled it in. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapExtractorMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void twizkit$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (state.needsUpdate && ConfigManager.get().lighting.removeDarkness) {
			state.darknessEffectScale = 0.0F;
		}
		if (!state.needsUpdate || !Fullbright.isOn() || mc.level == null || mc.player == null) {
			return;
		}
		float target = (float) ConfigManager.get().lighting.fullbrightGamma;
		if (Fullbright.hidesDarkness()) {
			state.brightness = target;
			state.darknessEffectScale = 0.0F;
		} else {
			// Keep the Darkness effect's dimming: vanilla subtracted it from the slider value.
			float dimming = Math.max(0.0F, mc.options.gamma().get().floatValue() - state.brightness);
			state.brightness = Math.max(0.0F, target - dimming);
		}
	}
}
