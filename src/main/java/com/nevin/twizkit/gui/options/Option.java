package com.nevin.twizkit.gui.options;

import com.nevin.twizkit.config.ModConfig;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * One row in the settings screen. Reads and writes a value on the screen's editable copy
 * of the config; {@link #isChanged} compares it with the live, applied config.
 */
public abstract class Option<T> {
	public final String name;
	public final String description;
	protected final Function<ModConfig, T> getter;
	protected final BiConsumer<ModConfig, T> setter;

	protected Option(String name, String description, Function<ModConfig, T> getter, BiConsumer<ModConfig, T> setter) {
		this.name = name;
		this.description = description;
		this.getter = getter;
		this.setter = setter;
	}

	public T get(ModConfig c) {
		return getter.apply(c);
	}

	public void set(ModConfig c, T value) {
		setter.accept(c, value);
	}

	public boolean isChanged(ModConfig edited, ModConfig live) {
		return !Objects.equals(get(edited), get(live));
	}

	/** Text shown on the right of the row. */
	public abstract String valueText(ModConfig c);
}
