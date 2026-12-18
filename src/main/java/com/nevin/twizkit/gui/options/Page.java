package com.nevin.twizkit.gui.options;

import java.util.ArrayList;
import java.util.List;

/** A sidebar entry: a named list of option groups. */
public class Page {
	public final String name;
	/** False until the feature behind the page is built; shown as "(soon)". */
	public final boolean active;
	public final List<Group> groups = new ArrayList<>();

	public Page(String name, boolean active) {
		this.name = name;
		this.active = active;
	}

	public Page group(String title, Option<?>... options) {
		groups.add(new Group(title, List.of(options)));
		return this;
	}

	public record Group(String title, List<Option<?>> options) {
	}
}
