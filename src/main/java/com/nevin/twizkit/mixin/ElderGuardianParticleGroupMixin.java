package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.particle.ElderGuardianParticleGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Elder Guardian overlay toggle: draw none of its ghost particles. */
@Mixin(ElderGuardianParticleGroup.class)
public abstract class ElderGuardianParticleGroupMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;toList()Ljava/util/List;"))
	private List<?> twizkit$hide(List<?> particles) {
		return ConfigManager.get().overlays.elderGuardianOverlay ? particles : List.of();
	}
}
