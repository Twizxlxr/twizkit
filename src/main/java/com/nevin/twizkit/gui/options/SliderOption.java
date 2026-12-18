package com.nevin.twizkit.gui.options;

import com.nevin.twizkit.config.ModConfig;

import java.util.function.BiConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;

/** A number between min and max in fixed steps. Works for int and double settings. */
public class SliderOption extends Option<Double> {
	public final double min;
	public final double max;
	public final double step;
	private final DoubleFunction<String> format;

	public SliderOption(String name, String description, double min, double max, double step, DoubleFunction<String> format,
	                    Function<ModConfig, Double> getter, BiConsumer<ModConfig, Double> setter) {
		super(name, description, getter, setter);
		this.min = min;
		this.max = max;
		this.step = step;
		this.format = format;
	}

	public static SliderOption ofInt(String name, String description, int min, int max, int step, DoubleFunction<String> format,
	                                 Function<ModConfig, Integer> getter, BiConsumer<ModConfig, Integer> setter) {
		return new SliderOption(name, description, min, max, step, format,
				c -> (double) getter.apply(c), (c, v) -> setter.accept(c, (int) Math.round(v)));
	}

	/** 0..1 position of the current value along the track. */
	public double fraction(ModConfig c) {
		return Math.clamp((get(c) - min) / (max - min), 0.0, 1.0);
	}

	public void setFraction(ModConfig c, double fraction) {
		double raw = min + Math.clamp(fraction, 0.0, 1.0) * (max - min);
		set(c, snap(raw));
	}

	public void nudge(ModConfig c, int steps) {
		set(c, snap(get(c) + steps * step));
	}

	private double snap(double value) {
		double snapped = min + Math.round((value - min) / step) * step;
		snapped = Math.clamp(snapped, min, max);
		return Math.round(snapped * 1000.0) / 1000.0;
	}

	@Override
	public String valueText(ModConfig c) {
		return format.apply(get(c));
	}

	public static String plain(double v) {
		return v == Math.rint(v) ? Integer.toString((int) v) : Double.toString(v);
	}

	public static String percent(double v) {
		return (int) Math.round(v) + "%";
	}

	public static String seconds(double v) {
		return v == 0 ? "Instant" : plain(v) + "s";
	}

	public static String times(double v) {
		return plain(v) + "x";
	}

	public static String signed(double v) {
		int i = (int) Math.round(v);
		return i > 0 ? "+" + i : Integer.toString(i);
	}
}
