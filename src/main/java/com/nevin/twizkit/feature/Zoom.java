package com.nevin.twizkit.feature;

import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.config.ModConfig.KeyBehaviour;
import com.nevin.twizkit.config.ModConfig.Transition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;

/**
 * Zoom. The main zoom key zooms by "Zoom Amount" with an animation, and the scroll wheel zooms
 * further in steps. The second zoom key is a separate, slower toggle zoom that can hide the HUD.
 * The camera code divides the field of view by {@link #divisor()}.
 */
public final class Zoom {
	private static final Easing.Animation MAIN = new Easing.Animation();
	private static final Easing.Animation SECOND = new Easing.Animation();

	private static boolean toggled;
	private static boolean secondOn;
	private static boolean wasActive;
	private static int scrollStep;
	private static double scrollSmoothed;
	private static long lastFrame = System.nanoTime();
	private static double divisor = 1.0;

	private Zoom() {
	}

	private static ModConfig.Zoom cfg() {
		return ConfigManager.get().zoom;
	}

	/** Key presses, once per tick. */
	public static void tick(Minecraft mc) {
		while (Keybinds.ZOOM.consumeClick()) {
			if (cfg().keyBehaviour == KeyBehaviour.TOGGLE) {
				toggled = !toggled;
			}
		}
		while (Keybinds.ZOOM_TOGGLE.consumeClick()) {
			toggled = !toggled;
		}
		while (Keybinds.SECOND_ZOOM.consumeClick()) {
			secondOn = !secondOn;
		}
		if (mc.player == null) {
			toggled = false;
			secondOn = false;
		}
	}

	private static boolean holding(LocalPlayer player) {
		return player.getMainHandItem().is(Items.SPYGLASS) || player.getOffhandItem().is(Items.SPYGLASS);
	}

	private static boolean carrying(LocalPlayer player) {
		return holding(player) || player.getInventory().contains(stack -> stack.is(Items.SPYGLASS));
	}

	/** Whether the main zoom is wanted right now. */
	private static boolean mainWanted(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) {
			return false;
		}
		ModConfig.Zoom c = cfg();
		boolean key = toggled || (c.keyBehaviour == KeyBehaviour.HOLD && Keybinds.ZOOM.isDown());
		boolean allowed = switch (c.spyglassBehaviour) {
			case COMBINE, OVERRIDE -> true;
			case ONLY_WHILE_HOLDING -> holding(player);
			case ONLY_WHILE_CARRYING -> carrying(player);
		};
		boolean spyglassOverride = c.spyglassBehaviour == ModConfig.SpyglassBehaviour.OVERRIDE && player.isScoping();
		return (key && allowed) || spyglassOverride;
	}

	/** Called once per frame, before the field of view is worked out. */
	public static void frame(Minecraft mc) {
		long now = System.nanoTime();
		double seconds = Math.min(0.25, (now - lastFrame) / 1.0e9);
		lastFrame = now;

		ModConfig.Zoom c = cfg();
		boolean active = mainWanted(mc);
		if (active != wasActive) {
			wasActive = active;
			playSound(mc, active);
			if (!active && !c.rememberScrollSteps) {
				scrollStep = 0;
			}
		}

		double mainValue = MAIN.update(active, seconds, c.smooth ? c.zoomInSeconds : 0, c.smooth ? c.zoomOutSeconds : 0, c.zoomInTransition, c.zoomOutTransition);
		double secondValue = SECOND.update(secondOn, seconds, c.secondaryZoomInSeconds, c.secondaryZoomOutSeconds,
				Transition.EASE_IN_OUT_SINE, Transition.EASE_IN_OUT_SINE);

		if (c.scrollSmoothness <= 0) {
			scrollSmoothed = scrollStep;
		} else {
			double rate = 30.0 * (1.0 - c.scrollSmoothness / 100.0) + 2.0;
			scrollSmoothed += (scrollStep - scrollSmoothed) * (1.0 - Math.exp(-seconds * rate));
		}

		double mainTarget = Math.max(1.0, c.initialZoom * Math.pow(c.zoomPerStepPercent / 100.0, scrollSmoothed));
		double main = 1.0 + (mainTarget - 1.0) * mainValue;
		double second = 1.0 + (c.secondaryZoomAmount - 1.0) * secondValue;
		divisor = main * second;
	}

	public static double divisor() {
		return divisor;
	}

	public static boolean isZoomed() {
		return divisor > 1.0001;
	}

	/** Scroll wheel while zoomed. Returns true if the scroll was used for zooming. */
	public static boolean onScroll(int wheel) {
		ModConfig.Zoom c = cfg();
		if (!c.scrollZoom || !wasActive || wheel == 0) {
			return false;
		}
		scrollStep = Math.clamp(scrollStep + Integer.signum(wheel), -c.scrollSteps, c.scrollSteps);
		return true;
	}

	/** Mouse movement is multiplied by this while zoomed so aiming does not feel too fast. */
	public static double sensitivityFactor() {
		if (!isZoomed()) {
			return 1.0;
		}
		return 1.0 / Math.pow(divisor, cfg().relativeSensitivity / 100.0);
	}

	public static boolean cinematic() {
		return isZoomed() && cfg().cinematicCamera;
	}

	public static boolean hidesHud() {
		return cfg().secondaryHideHud && (secondOn || SECOND.value() > 0.0);
	}

	/** Should the spyglass border be drawn for this zoom (not for the vanilla spyglass itself)? */
	public static boolean showsSpyglassOverlay(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || MAIN.value() <= 0.0 || player.isScoping()) {
			return false;
		}
		return overlayAllowed(player);
	}

	private static boolean overlayAllowed(LocalPlayer player) {
		return switch (cfg().spyglassOverlay) {
			case NEVER -> false;
			case HOLDING -> holding(player);
			case CARRYING -> carrying(player);
			case ALWAYS -> true;
		};
	}

	/** Scale for the spyglass border, growing in with the zoom like the real spyglass. */
	public static float spyglassOverlayScale() {
		return (float) (0.5 + 0.625 * MAIN.value());
	}

	/** With "Override", the vanilla spyglass zoom is replaced by this mod's zoom. */
	public static boolean overridesSpyglass() {
		return cfg().spyglassBehaviour == ModConfig.SpyglassBehaviour.OVERRIDE;
	}

	private static void playSound(Minecraft mc, boolean zoomingIn) {
		LocalPlayer player = mc.player;
		if (player == null || player.isScoping()) {
			return;
		}
		boolean play = switch (cfg().spyglassSound) {
			case NEVER -> false;
			case ALWAYS -> true;
			case ONLY_SPYGLASS -> holding(player);
			case WITH_OVERLAY -> overlayAllowed(player);
		};
		if (play) {
			SoundEvent sound = zoomingIn ? SoundEvents.SPYGLASS_USE : SoundEvents.SPYGLASS_STOP_USING;
			mc.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), 1.0F, 1.0F));
		}
	}
}
