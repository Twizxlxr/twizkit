package com.nevin.twizkit.mixin;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.CalmLoading;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loading a world or joining a server: the calm screen and a thin bar instead of the chunk map. */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin {
	private static final Component JOINING = Component.literal("Joining server");
	private static final Component LOADING = Component.literal("Loading world");

	@Shadow
	private LevelLoadTracker loadTracker;
	@Shadow
	private float smoothedProgress;
	@Shadow
	private LevelLoadingScreen.Reason reason;

	private boolean twizkit$calm() {
		return CalmLoading.joining() && !(ConfigManager.get().loading.keepPortals && this.reason != LevelLoadingScreen.Reason.OTHER);
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void twizkit$calmBackground(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (this.twizkit$calm()) {
			ci.cancel();
			CalmLoading.background(graphics, 1.0F, CalmLoading.Theme.WORLD);
		}
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void twizkit$calmContent(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (this.twizkit$calm()) {
			ci.cancel();
			Component text = Minecraft.getInstance().getSingleplayerServer() != null ? LOADING : JOINING;
			CalmLoading.status(graphics, CalmLoading.Theme.WORLD, text, this.loadTracker.hasProgress() ? this.smoothedProgress : -1, 1.0F);
		}
	}
}
