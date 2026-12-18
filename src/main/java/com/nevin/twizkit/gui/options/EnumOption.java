package com.nevin.twizkit.gui.options;

import com.nevin.twizkit.config.ModConfig;

import java.util.function.BiConsumer;
import java.util.function.Function;

public class EnumOption<E extends Enum<E>> extends Option<E> {
	private final E[] values;
	private final Function<E, String> label;

	public EnumOption(String name, String description, E[] values, Function<E, String> label,
	                  Function<ModConfig, E> getter, BiConsumer<ModConfig, E> setter) {
		super(name, description, getter, setter);
		this.values = values;
		this.label = label;
	}

	public void cycle(ModConfig c, int direction) {
		int i = get(c).ordinal() + direction;
		set(c, values[Math.floorMod(i, values.length)]);
	}

	@Override
	public String valueText(ModConfig c) {
		return label.apply(get(c));
	}
}
