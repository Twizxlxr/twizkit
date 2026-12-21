package com.nevin.twizkit;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * The mod's keybinds. Without Fabric API they are added to the vanilla controls list
 * by OptionsMixin, before options.txt is read, so rebinding them is saved as usual.
 */
public final class Keybinds {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(TwizKit.ID, "main"));
	private static final List<KeyMapping> ALL = new ArrayList<>();

	public static final KeyMapping OPEN_SETTINGS = add("key.twizkit.settings", InputConstants.KEY_J);
	public static final KeyMapping FULLBRIGHT = add("key.twizkit.fullbright", InputConstants.KEY_RCONTROL);
	public static final KeyMapping ZOOM = add("key.twizkit.zoom", InputConstants.KEY_C);
	public static final KeyMapping ZOOM_TOGGLE = add("key.twizkit.zoom_toggle", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping SECOND_ZOOM = add("key.twizkit.second_zoom", InputConstants.KEY_F6);
	public static final KeyMapping HUD_EDITOR = add("key.twizkit.hud_editor", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping ARMOR_HUD_TOGGLE = add("key.twizkit.armor_hud_toggle", InputConstants.UNKNOWN.getValue());
	public static final KeyMapping DURABILITY_OVERRIDE = add("key.twizkit.durability_override", InputConstants.KEY_LALT);
	public static final KeyMapping SLOT_LOCK = add("key.twizkit.slot_lock", InputConstants.KEY_N);
	public static final KeyMapping SCREENSHOTS = add("key.twizkit.screenshots", InputConstants.KEY_F7);
	public static final KeyMapping FIND_ITEM = add("key.twizkit.find_item", InputConstants.KEY_H);
	public static final KeyMapping MINIMAP_ZOOM = add("key.twizkit.minimap_zoom", InputConstants.KEY_Z);
	public static final KeyMapping WORLD_MAP = add("key.twizkit.world_map", InputConstants.KEY_M);
	public static final KeyMapping WAYPOINT_ADD = add("key.twizkit.waypoint_add", InputConstants.KEY_B);
	public static final KeyMapping WAYPOINT_LIST = add("key.twizkit.waypoint_list", InputConstants.KEY_U);
	public static final KeyMapping LOOK_DETAILS = add("key.twizkit.look_details", InputConstants.KEY_LSHIFT);
	public static final KeyMapping LOOK_FLUIDS = add("key.twizkit.look_fluids", InputConstants.KEY_NUMPAD2);
	public static final KeyMapping LOOK_TOGGLE = add("key.twizkit.look_toggle", InputConstants.UNKNOWN.getValue());

	private Keybinds() {
	}

	private static KeyMapping add(String name, int glfwKey) {
		KeyMapping key = new KeyMapping(name, glfwKey, CATEGORY);
		ALL.add(key);
		return key;
	}

	/** Forces the class to load so the keys exist before options are read. */
	public static void init() {
	}

	public static List<KeyMapping> all() {
		return ALL;
	}
}
