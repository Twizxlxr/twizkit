package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.Fullbright;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	private static final float FAR = 1.0e6F;

	/** Fog toggles: let vanilla set the fog up, then push it out of sight if that fog is turned off. */
	@WrapOperation(method = "setupFog", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/fog/environment/FogEnvironment;setupFog(Lnet/minecraft/client/renderer/fog/FogData;Lnet/minecraft/client/Camera;Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/DeltaTracker;)V"))
	private void twizkit$fogToggles(FogEnvironment environment, FogData fog, Camera camera, ClientLevel level, float renderDistance,
	                              DeltaTracker deltaTracker, Operation<Void> original) {
		original.call(environment, fog, camera, level, renderDistance, deltaTracker);
		ModConfig.Fog c = ConfigManager.get().fog;
		boolean atmospheric = environment instanceof AtmosphericFogEnvironment;
		boolean off = atmospheric ? !c.atmospheric
				: environment instanceof WaterFogEnvironment ? !c.water
				: environment instanceof LavaFogEnvironment ? !c.lava
				: environment instanceof PowderedSnowFogEnvironment && !c.powderSnow;
		if (off) {
			fog.environmentalStart = FAR;
			fog.environmentalEnd = FAR * 2;
			if (!atmospheric) {
				fog.skyEnd = Math.max(fog.skyEnd, renderDistance);
				fog.cloudEnd = Math.max(fog.cloudEnd, renderDistance);
			}
		}
	}

	/** While fullbright is on, lighten the fog colour so the distance does not fade to black. */
	@Inject(method = "computeFogColor", at = @At("TAIL"))
	private void twizkit$brightFog(Camera camera, float partialTicks, ClientLevel level, int renderDistance, float darkenWorldAmount,
	                            Vector4f dest, CallbackInfo ci) {
		float amount = (float) ConfigManager.get().lighting.fogBrightnessWhileFullbright;
		if (!Fullbright.isOn() || amount <= 0.0F) {
			return;
		}
		float max = Math.max(dest.x(), Math.max(dest.y(), dest.z()));
		float r, g, b;
		if (max > 0.01F) {
			r = dest.x() / max;
			g = dest.y() / max;
			b = dest.z() / max;
		} else {
			r = g = b = 0.6F;
		}
		dest.set(dest.x() + (r - dest.x()) * amount, dest.y() + (g - dest.y()) * amount, dest.z() + (b - dest.z()) * amount, dest.w());
	}
}
