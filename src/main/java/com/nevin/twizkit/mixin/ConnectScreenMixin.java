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
			if (self instanceof ConnectScreen) {
				// vanilla writes the status text at the middle minus 50: pulse above it, bar and tip below
				int cx = graphics.guiWidth() / 2;
				int cy = graphics.guiHeight() / 2;
				CalmLoading.background(graphics, 1.0F, CalmLoading.Theme.CONNECT);
				CalmLoading.pulse(graphics, cx, cy - 76, 1.0F, CalmLoading.Theme.CONNECT);
				CalmLoading.bar(graphics, cx, cy - 34, -1, 1.0F, CalmLoading.Theme.CONNECT);
				CalmLoading.tip(graphics, 1.0F);
			} else {
				CalmLoading.background(graphics, 1.0F, CalmLoading.Theme.MESSAGE);
			}
		}
	}

	/** "Saving world" and other message screens: draw the message the calm way instead of in a black box. */
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void twizkit$calmMessage(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		Object self = this;
		if (self instanceof net.minecraft.client.gui.screens.GenericMessageScreen && CalmLoading.joining()) {
			ci.cancel();
			CalmLoading.status(graphics, CalmLoading.Theme.MESSAGE, ((Screen) self).getTitle(), -1, 1.0F);
		}
	}
}
