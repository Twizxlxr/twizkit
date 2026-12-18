package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.Screenshots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notices F2 so the new screenshot can be previewed and copied once it is written. */
@Mixin(Screenshot.class)
public abstract class ScreenshotMixin {
	@Inject(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", at = @At("HEAD"))
	private static void twizkit$screenshotTaken(Minecraft minecraft, boolean debugPanorama, CallbackInfo ci) {
		Screenshots.expectNew();
	}
}
