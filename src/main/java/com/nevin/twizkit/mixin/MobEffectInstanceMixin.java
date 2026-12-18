package com.nevin.twizkit.mixin;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.Fullbright;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Darkness and Blindness strength for your own player. Vanilla rendering and shader packs
 * (through Iris) both read it from here, so setting it to 0 removes the effect everywhere.
 * Only the visuals change: the effect itself is still on you.
 */
@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceMixin {
	@Shadow
	@Final
	private Holder<MobEffect> effect;

	@Inject(method = "getBlendFactor", at = @At("RETURN"), cancellable = true)
	private void twizkit$hideScreenEffect(LivingEntity entity, float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (!(entity instanceof LocalPlayer) || cir.getReturnValueF() == 0.0F) {
			return;
		}
		var config = ConfigManager.get();
		if (this.effect.equals(MobEffects.DARKNESS) && (config.lighting.removeDarkness || Fullbright.hidesDarkness())) {
			cir.setReturnValue(0.0F);
		} else if (this.effect.equals(MobEffects.BLINDNESS) && (!config.fog.blindness || Fullbright.hidesDarkness())) {
			cir.setReturnValue(0.0F);
		}
	}
}
