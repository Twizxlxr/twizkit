package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Extra keys for any action, vanilla or modded: sprint on both Ctrl and a mouse button, drop on Q and Delete.
 * Each action can have up to {@link #SLOTS} extra keys on top of the one set in Controls.
 */
public final class ExtraKeys {
	public static final int SLOTS = 2;
	private static Map<InputConstants.Key, List<KeyMapping>> byKey = Map.of();
	private static boolean stale = true;

	private ExtraKeys() {
	}

	private static Map<String, List<String>> saved() {
		return ConfigManager.get().extraKeys;
	}

	/** The extra key in a slot of an action, or UNKNOWN when the slot is empty. */
	public static InputConstants.Key get(KeyMapping mapping, int slot) {
		List<String> keys = saved().get(mapping.getName());
		if (keys == null || slot >= keys.size() || keys.get(slot) == null || keys.get(slot).isEmpty()) {
			return InputConstants.UNKNOWN;
		}
		try {
			return InputConstants.getKey(keys.get(slot));
		} catch (IllegalArgumentException e) {
			return InputConstants.UNKNOWN;
		}
	}

	/** Sets (or with UNKNOWN clears) the extra key in a slot of an action, and saves. */
	public static void set(KeyMapping mapping, int slot, InputConstants.Key key) {
		List<String> keys = new ArrayList<>(saved().getOrDefault(mapping.getName(), List.of()));
		while (keys.size() <= slot) {
			keys.add("");
		}
		keys.set(slot, key == InputConstants.UNKNOWN ? "" : key.getName());
		while (!keys.isEmpty() && keys.getLast().isEmpty()) {
			keys.removeLast();
		}
		if (keys.isEmpty()) {
			saved().remove(mapping.getName());
		} else {
			saved().put(mapping.getName(), keys);
		}
		ConfigManager.save();
		stale = true;
	}

	public static int count() {
		int n = 0;
		for (List<String> keys : saved().values()) {
			for (String key : keys) {
				if (!key.isEmpty()) {
					n++;
				}
			}
		}
		return n;
	}

	/** Actions with this key as an extra key, other than ones that already use it as their main key. */
	public static List<KeyMapping> actionsFor(InputConstants.Key key) {
		if (stale) {
			rebuild();
		}
		List<KeyMapping> list = byKey.get(key);
		return list == null ? List.of() : list;
	}

	private static void rebuild() {
		Map<InputConstants.Key, List<KeyMapping>> map = new HashMap<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.options == null) {
			return;
		}
		for (KeyMapping mapping : mc.options.keyMappings) {
			for (int slot = 0; slot < SLOTS; slot++) {
				InputConstants.Key key = get(mapping, slot);
				if (key != InputConstants.UNKNOWN) {
					map.computeIfAbsent(key, k -> new ArrayList<>()).add(mapping);
				}
			}
		}
		byKey = map;
		stale = false;
	}

	/** For screens that check "is this the inventory key?" and the like. */
	public static boolean matches(KeyMapping mapping, InputConstants.Type type, int value) {
		for (int slot = 0; slot < SLOTS; slot++) {
			InputConstants.Key key = get(mapping, slot);
			if (key != InputConstants.UNKNOWN && key.getType() == type && key.getValue() == value) {
				return true;
			}
		}
		return false;
	}
}
