package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.mixin.OptionInstanceAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;

/**
 * Fullbright: while on, the Brightness setting is raised past its normal maximum. Shader packs
 * read that setting directly, so this works with shaders too. Your real brightness is remembered
 * and is what gets written to options.txt.
 */
public final class Fullbright {
	/** Your real brightness while fullbright is overriding it, or null when not overriding. */
	private static Double realGamma;
	private static double applied = Double.NaN;

	private Fullbright() {
	}

	public static boolean isOn() {
		return ConfigManager.get().lighting.fullbrightOn;
	}

	public static void toggle(Minecraft mc) {
		var lighting = ConfigManager.get().lighting;
		lighting.fullbrightOn = !lighting.fullbrightOn;
		ConfigManager.save();
		tick(mc);
		mc.gui.hud.setOverlayMessage(Component.literal("Fullbright: ")
				.append(lighting.fullbrightOn
						? Component.literal("On").withStyle(ChatFormatting.GREEN)
						: Component.literal("Off").withStyle(ChatFormatting.RED)), false);
	}

	/** Hide the Darkness and Blindness darkening right now? */
	public static boolean hidesDarkness() {
		return isOn() && ConfigManager.get().lighting.hideDarknessWhileFullbright;
	}

	/** Keeps the brightness setting in step with the toggle. Runs every tick. */
	public static void tick(Minecraft mc) {
		OptionInstance<Double> gamma = mc.options.gamma();
		double current = gamma.get();
		if (isOn()) {
			double target = ConfigManager.get().lighting.fullbrightGamma;
			if (realGamma == null) {
				realGamma = current;
			} else if (current != applied) {
				// You moved the Brightness slider: that is your new real brightness.
				realGamma = current;
				if (mc.gui.screen() != null) {
					return; // let the slider move freely while the settings are open
				}
			}
			if (current != target) {
				set(gamma, target);
			}
			applied = target;
		} else if (realGamma != null) {
			set(gamma, realGamma);
			realGamma = null;
			applied = Double.NaN;
		}
	}

	/** Called around options.txt saving so only your real brightness is written. */
	public static void beforeOptionsSave(Minecraft mc) {
		if (realGamma != null) {
			set(mc.options.gamma(), realGamma);
		}
	}

	public static void afterOptionsSave(Minecraft mc) {
		if (realGamma != null && !Double.isNaN(applied)) {
			set(mc.options.gamma(), applied);
		}
	}

	@SuppressWarnings("unchecked")
	private static void set(OptionInstance<Double> option, double value) {
		if (!com.nevin.twizkit.hooks.Hooks.isOk("OptionInstanceAccessor")) {
			option.set(Math.min(value, 1.0));
			return;
		}
		((OptionInstanceAccessor) (Object) option).twizkit$setRawValue(value);
	}
}
