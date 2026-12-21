package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Every movable HUD piece, and drawing them in their saved spots. */
public final class HudElements {
	private HudElements() {
	}

	public static List<HudElement> all() {
		List<HudElement> list = new ArrayList<>(InfoOverlay.ELEMENTS);
		list.add(ArmorHudElement.INSTANCE);
		list.add(LookAtElement.INSTANCE);
		list.add(RestartElement.INSTANCE);
		list.add(MinimapElement.INSTANCE);
		return list;
	}

	/** Screen rectangle {x, y, w, h} of an element (scaled), or null when it shows nothing. */
	public static int[] bounds(HudElement element, Minecraft mc, int screenW, int screenH, boolean preview) {
		if (!element.visible(mc, preview)) {
			return null;
		}
		float scale = element.scale(ConfigManager.get());
		int w = Math.round(element.width(mc, preview) * scale);
		int h = Math.round(element.height(mc, preview) * scale);
		int[] xy = element.customPlace(mc, w, h, screenW, screenH);
		if (xy == null) {
			xy = HudLayout.place(HudLayout.positionOf(element), w, h, screenW, screenH);
		}
		return new int[]{xy[0], xy[1], w, h};
	}

	public static void draw(GuiGraphicsExtractor g, HudElement element, Minecraft mc, int x, int y, boolean preview) {
		float scale = element.scale(ConfigManager.get());
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		element.render(g, mc, preview);
		g.pose().popMatrix();
	}

	/** Normal in-game drawing, from the end of the HUD. */
	public static void renderHud(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() instanceof HudEditorScreen) {
			return;
		}
		ModConfig config = ConfigManager.get();
		boolean debugOpen = mc.getDebugOverlay().showDebugScreen();
		for (HudElement element : all()) {
			if (!element.enabled(config)) {
				continue;
			}
			if (debugOpen && config.info.hideWithDebugScreen && element instanceof InfoElement) {
				continue;
			}
			int[] b = bounds(element, mc, g.guiWidth(), g.guiHeight(), false);
			if (b != null) {
				draw(g, element, mc, b[0], b[1], false);
			}
		}
	}
}
