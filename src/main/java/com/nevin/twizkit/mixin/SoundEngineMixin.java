package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nevin.twizkit.feature.SoundGroups;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sound manager volumes. Applied when a sound starts (a group at 0% is not played at all) and
 * on every tick for looping sounds such as rain, so slider changes apply straight away.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	@WrapOperation(method = "play", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
	private float twizkit$startVolume(SoundEngine self, float volume, SoundSource source, Operation<Float> original,
	                                @Local(argsOnly = true) SoundInstance instance) {
		return original.call(self, volume, source) * SoundGroups.factor(instance.getIdentifier());
	}

	@ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
	private float twizkit$tickVolume(float volume, @Local(argsOnly = true) SoundInstance instance) {
		return volume * SoundGroups.factor(instance.getIdentifier());
	}
}
