package com.nevin.twizkit.mixin;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.Fullbright;
import net.minecraft.client.renderer.fog.environment.BlindnessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.DarknessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blindness fog toggle, and no Darkness/Blindness fog while fullbright hides them. */
@Mixin(MobEffectFogEnvironment.class)
public abstract class MobEffectFogEnvironmentMixin {
	@Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
	private void twizkit$hide(FogType fogType, Entity entity, CallbackInfoReturnable<Boolean> cir) {
		Object self = this;
		if (self instanceof BlindnessFogEnvironment && (!ConfigManager.get().fog.blindness || Fullbright.hidesDarkness())) {
			cir.setReturnValue(false);
		} else if (self instanceof DarknessFogEnvironment && (ConfigManager.get().lighting.removeDarkness || Fullbright.hidesDarkness())) {
			cir.setReturnValue(false);
		}
	}
}
