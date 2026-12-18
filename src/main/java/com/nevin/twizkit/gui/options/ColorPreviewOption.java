package com.nevin.twizkit.gui.options;

import com.nevin.twizkit.config.ModConfig;

import java.util.function.Function;

/** A row that shows a colour swatch built from other settings (for example red, green and blue). */
public class ColorPreviewOption extends Option<Integer> {
	public ColorPreviewOption(String name, String description, Function<ModConfig, Integer> color) {
		super(name, description, color, (c, v) -> {
		});
	}

	@Override
	public boolean isChanged(ModConfig edited, ModConfig live) {
		return false;
	}

	@Override
	public String valueText(ModConfig c) {
		return String.format("#%06X", get(c) & 0xFFFFFF);
	}
}
