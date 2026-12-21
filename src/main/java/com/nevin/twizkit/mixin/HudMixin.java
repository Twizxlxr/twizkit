package com.nevin.twizkit.mixin;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudMixin {
	@Unique
	private static final Identifier TARGET_CROSSHAIR = Identifier.fromNamespaceAndPath(TwizKit.ID, "hud/target_crosshair");

	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	protected abstract void extractSpyglassOverlay(GuiGraphicsExtractor graphics, float scale);

	/** Second zoom with "Hide HUD": skip the whole HUD, like F1. */
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void twizkit$hideHud(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (Zoom.hidesHud()) {
			ci.cancel();
		}
	}

	/** Movable HUD pieces (info overlay), drawn last. F1 hides them with the rest of the HUD. */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void twizkit$hudPieces(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!((Hud) (Object) this).isHidden()) {
			com.nevin.twizkit.hooks.Hooks.tick("Waypoint markers", () -> com.nevin.twizkit.hud.WaypointRenderer.render(graphics));
			com.nevin.twizkit.hooks.Hooks.tick("HUD overlays", () -> com.nevin.twizkit.hud.HudElements.renderHud(graphics));
			com.nevin.twizkit.hooks.Hooks.tick("Screenshot preview", () -> com.nevin.twizkit.feature.Screenshots.renderCard(graphics, this.minecraft));
		}
	}

	/** Food: exhaustion bar behind the hunger icons. */
	@Inject(method = "extractFood", at = @At("HEAD"))
	private void twizkit$exhaustion(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight, CallbackInfo ci) {
		com.nevin.twizkit.feature.FoodInfo.beginFood(xRight);
		com.nevin.twizkit.feature.FoodInfo.drawExhaustion(graphics, this.minecraft, yLineBase, xRight);
	}

	/** Food: saturation and held-food preview on top of the hunger icons. */
	@Inject(method = "extractFood", at = @At("TAIL"))
	private void twizkit$foodOverlays(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight, CallbackInfo ci) {
		com.nevin.twizkit.feature.FoodInfo.drawFoodOverlays(graphics, player, yLineBase);
	}

	/** Food: remember where vanilla drew each hunger icon (including its shake) so overlays sit exactly on it. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "extractFood", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V", ordinal = 0))
	private void twizkit$recordFoodIcon(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y, int w, int h,
	                                   com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		com.nevin.twizkit.feature.FoodInfo.recordFoodIcon(x, y);
		original.call(graphics, pipeline, sprite, x, y, w, h);
	}

	@Inject(method = "extractHearts", at = @At("HEAD"))
	private void twizkit$beginHearts(CallbackInfo ci) {
		com.nevin.twizkit.feature.FoodInfo.beginHearts();
	}

	/** Food: remember where vanilla drew each heart container (including shake and regeneration bounce). */
	@Inject(method = "extractHeart", at = @At("HEAD"))
	private void twizkit$recordHeart(GuiGraphicsExtractor graphics, @org.spongepowered.asm.mixin.injection.Coerce Object type, int x, int y,
	                                boolean hardcore, boolean blinks, boolean half, CallbackInfo ci) {
		if ("CONTAINER".equals(((Enum<?>) type).name())) {
			com.nevin.twizkit.feature.FoodInfo.recordHeartContainer(x, y);
		}
	}

	/** Food: flashing hearts for the health the held food would give back. */
	@Inject(method = "extractHearts", at = @At("TAIL"))
	private void twizkit$healthPreview(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int xLeft, int yLineBase,
	                                  int healthRowHeight, int heartOffsetIndex, float maxHealth, int currentHealth, int oldHealth,
	                                  int absorption, boolean blink, CallbackInfo ci) {
		com.nevin.twizkit.feature.FoodInfo.drawHealthPreview(graphics, player);
	}

	/** Durability: red warning icons over nearly broken items on the hotbar and offhand. */
	@Inject(method = "extractItemHotbar", at = @At("TAIL"))
	private void twizkit$hotbarWarnings(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		com.nevin.twizkit.feature.DurabilityWatch.renderHotbarWarnings(graphics, this.minecraft);
		com.nevin.twizkit.feature.SlotLock.renderHotbar(graphics, this.minecraft);
	}

	/** Armor HUD at the top right: move the effect icons down below it. */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractEffects", at = @At(value = "CONSTANT", args = "intValue=1", ordinal = 0))
	private int twizkit$pushEffects(int y) {
		var c = ConfigManager.get().armorHud;
		if (!c.pushEffectIcons || c.anchor != com.nevin.twizkit.config.ModConfig.Anchor.TOP || c.side != com.nevin.twizkit.config.ModConfig.Side.RIGHT) {
			return y;
		}
		int[] b = com.nevin.twizkit.hud.ArmorHudElement.effectiveBounds(this.minecraft, this.minecraft.getWindow().getGuiScaledWidth(), this.minecraft.getWindow().getGuiScaledHeight());
		return b == null ? y : y + b[1] + b[3];
	}

	/** Crosshair indicator: drawn right after the normal crosshair, only when that was drawn. */
	@Inject(method = "extractCrosshair", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
			ordinal = 0, shift = At.Shift.AFTER))
	private void twizkit$targetCrosshair(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (ConfigManager.get().crosshair.enabled && this.minecraft.crosshairPickEntity instanceof LivingEntity) {
			graphics.blitSprite(GuiPipeline.CROSSHAIR, TARGET_CROSSHAIR, (graphics.guiWidth() - 15) / 2, (graphics.guiHeight() - 15) / 2, 15, 15);
		}
	}

	/** Pumpkin overlay toggle. */
	@Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
	private void twizkit$pumpkin(GuiGraphicsExtractor graphics, Identifier texture, float alpha, CallbackInfo ci) {
		if (!ConfigManager.get().overlays.pumpkinOverlay && texture.getPath().contains("pumpkinblur")) {
			ci.cancel();
		}
	}

	/** Spyglass border while zooming with the zoom key (the real spyglass draws its own). */
	@Inject(method = "extractCameraOverlays", at = @At("TAIL"))
	private void twizkit$zoomSpyglassOverlay(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (this.minecraft.options.getCameraType().isFirstPerson() && Zoom.showsSpyglassOverlay(this.minecraft)) {
			this.extractSpyglassOverlay(graphics, Zoom.spyglassOverlayScale());
		}
	}

	/** Keep chat when leaving a server or world, with a divider line. */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onDisconnected", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;clearMessages(Z)V"))
	private void twizkit$keepChat(net.minecraft.client.gui.components.ChatComponent chat, boolean history, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (com.nevin.twizkit.config.ConfigManager.get().chat.keepOnLeave) {
			chat.addClientSystemMessage(net.minecraft.network.chat.Component.literal("\u2500\u2500\u2500\u2500\u2500  Left  \u2500\u2500\u2500\u2500\u2500").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
		} else {
			original.call(chat, history);
		}
	}

	/** Restart countdown: servers often announce restarts in titles or the action bar. */
	@Inject(method = "setTitle", at = @At("HEAD"))
	private void twizkit$restartTitle(net.minecraft.network.chat.Component title, CallbackInfo ci) {
		com.nevin.twizkit.feature.RestartCountdown.onServerMessage(title.getString());
	}

	@Inject(method = "setSubtitle", at = @At("HEAD"))
	private void twizkit$restartSubtitle(net.minecraft.network.chat.Component subtitle, CallbackInfo ci) {
		com.nevin.twizkit.feature.RestartCountdown.onServerMessage(subtitle.getString());
	}

	@Inject(method = "setOverlayMessage", at = @At("HEAD"))
	private void twizkit$restartActionBar(net.minecraft.network.chat.Component message, boolean animate, CallbackInfo ci) {
		com.nevin.twizkit.feature.RestartCountdown.onServerMessage(message.getString());
	}
}
