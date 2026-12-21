package com.nevin.twizkit;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.Fullbright;
import com.nevin.twizkit.feature.Zoom;
import com.nevin.twizkit.gui.SettingsScreen;
import com.nevin.twizkit.hooks.Hooks;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TwizKit implements ClientModInitializer {
	public static final String ID = "twizkit";
	public static final Logger LOGGER = LoggerFactory.getLogger("TwizKit");

	@Override
	public void onInitializeClient() {
		ConfigManager.get();
		Keybinds.init();
		LOGGER.info("Loaded");
	}

	/** Runs at the end of every client tick (from MinecraftMixin). */

	public static void onEndTick(Minecraft mc) {
		if (System.getProperty("twizkit.audit") != null) {
			com.nevin.twizkit.dev.AuditRunner.tick(mc);
		}
		if (System.getProperty("twizkit.showcase") != null) {
			com.nevin.twizkit.dev.ShowcaseRunner.tick(mc);
		}
		if (System.getProperty("twizkit.testworld") != null) {
			com.nevin.twizkit.dev.TestWorldBuilder.tick(mc);
		}
		while (Keybinds.FULLBRIGHT.consumeClick()) {
			Fullbright.toggle(mc);
		}
		Hooks.reportIfNeeded(mc);
		Hooks.tick("Zoom", () -> Zoom.tick(mc));
		Hooks.tick("Fullbright", () -> Fullbright.tick(mc));
		Hooks.tick("Info overlay", () -> com.nevin.twizkit.hud.InfoOverlay.tick(mc));
		Hooks.tick("Durability guard", () -> com.nevin.twizkit.feature.DurabilityWatch.tick(mc));
		Hooks.tick("Food preview", () -> com.nevin.twizkit.feature.FoodInfo.tick(mc));
		Hooks.tick("Look-at info", () -> com.nevin.twizkit.feature.LookAtInfo.tick(mc));
		Hooks.tick("Waypoints", () -> com.nevin.twizkit.feature.Waypoints.tick(mc));
		Hooks.tick("Screenshots", () -> com.nevin.twizkit.feature.Screenshots.tick(mc));
		Hooks.tick("Restart countdown", () -> com.nevin.twizkit.feature.RestartCountdown.tick(mc));
		Hooks.tick("Tabbed-out alerts", () -> com.nevin.twizkit.feature.AwayAlerts.tick(mc));
		Hooks.tick("Chest memory", () -> com.nevin.twizkit.feature.ChestMemory.tick(mc));
		Hooks.tick("World map", () -> com.nevin.twizkit.feature.MapStore.tick(mc));
		Hooks.tick("Minimap", () -> com.nevin.twizkit.feature.Minimap.tick(mc));
		Hooks.tick("Portal memory", () -> com.nevin.twizkit.feature.PortalMemory.tick(mc));
		Hooks.tick("Trail", () -> com.nevin.twizkit.feature.Trail.tick(mc));
		while (Keybinds.MINIMAP_ZOOM.consumeClick()) {
			com.nevin.twizkit.feature.Minimap.cycleZoom();
		}
		while (Keybinds.WORLD_MAP.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null) {
				mc.gui.setScreen(new com.nevin.twizkit.gui.WorldMapScreen(null));
			}
		}
		while (Keybinds.FIND_ITEM.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null) {
				mc.gui.setScreen(new com.nevin.twizkit.gui.ChestSearchScreen(null));
			}
		}
		while (Keybinds.WAYPOINT_ADD.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null) {
				mc.gui.setScreen(new com.nevin.twizkit.gui.WaypointEditScreen(null, com.nevin.twizkit.feature.Waypoints.create(mc), true));
			}
		}
		while (Keybinds.WAYPOINT_LIST.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null) {
				mc.gui.setScreen(new com.nevin.twizkit.gui.WaypointListScreen(null));
			}
		}
		while (Keybinds.ARMOR_HUD_TOGGLE.consumeClick()) {
			var armor = com.nevin.twizkit.config.ConfigManager.get().armorHud;
			armor.enabled = !armor.enabled;
			com.nevin.twizkit.config.ConfigManager.save();
			mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal("Armor HUD: " + (armor.enabled ? "On" : "Off")), false);
		}
		while (Keybinds.HUD_EDITOR.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new com.nevin.twizkit.hud.HudEditorScreen(null));
			}
		}
		while (Keybinds.OPEN_SETTINGS.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new SettingsScreen(null));
			}
		}
	}
}
