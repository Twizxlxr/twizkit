package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.CalmLoading;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Connecting to the server..." and other progress screens use Screen's background: make it calm. */
@Mixin(Screen.class)
public abstract class ConnectScreenMixin {
	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void twizkit$calmBackground(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		Object self = this;
		if ((self instanceof ConnectScreen || self instanceof ProgressScreen) && CalmLoading.joining()) {
			ci.cancel();
			CalmLoading.background(graphics, 1.0F);
			if (self instanceof ConnectScreen) {
				// a gentle "working on it" bar under the status text
				CalmLoading.bar(graphics, graphics.guiWidth() / 2, graphics.guiHeight() / 2 - 34, -1, 1.0F);
			}
		}
	}
}
