package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nevin.twizkit.feature.Zoom;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Spyglass "Override": the spyglass uses this mod's zoom instead of its fixed 10x zoom. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@ModifyExpressionValue(method = "getFieldOfViewModifier", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;isScoping()Z"))
	private boolean twizkit$spyglassOverride(boolean scoping) {
		return scoping && !Zoom.overridesSpyglass();
	}
}
