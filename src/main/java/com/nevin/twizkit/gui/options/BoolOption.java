package com.nevin.twizkit.gui.options;

import com.nevin.twizkit.config.ModConfig;

import java.util.function.BiConsumer;
import java.util.function.Function;

public class BoolOption extends Option<Boolean> {
	public BoolOption(String name, String description, Function<ModConfig, Boolean> getter, BiConsumer<ModConfig, Boolean> setter) {
		super(name, description, getter, setter);
	}

	public void toggle(ModConfig c) {
		set(c, !get(c));
	}

	@Override
	public String valueText(ModConfig c) {
		return get(c) ? "On" : "Off";
	}
}
