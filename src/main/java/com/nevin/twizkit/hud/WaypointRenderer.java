package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.Waypoints;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draws waypoints over the world like Xaero's: a coloured square with its letter, the distance
 * under it and the name when you look at it. Visible through walls.
 */
public final class WaypointRenderer {
	private static final int SIZE = 9;

	private WaypointRenderer() {
	}

	private record OnScreen(Waypoints.Waypoint waypoint, float x, float y, double distance) {
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		ModConfig.WaypointSettings c = ConfigManager.get().waypoints;
		if (!c.enabled || mc.player == null || mc.level == null || mc.gui.hud.isHidden()) {
			return;
		}
		Camera camera = mc.gameRenderer.mainCamera();
		if (!camera.isInitialized()) {
			return;
		}
		Vec3 eye = camera.position();
		Vector3fc forward = camera.forwardVector();
		Vector3fc up = camera.upVector();
		Vector3fc left = camera.leftVector();
		double focal = (g.guiHeight() / 2.0) / Math.tan(Math.toRadians(camera.getFov()) / 2.0);
		String dimension = Waypoints.currentDimension(mc);

		List<OnScreen> shown = new ArrayList<>();
		List<Waypoints.Waypoint> all = new ArrayList<>(Waypoints.here());
		// a chest picked in Find Item gets a temporary gold marker
		Waypoints.Waypoint chest = null;
		var highlight = com.nevin.twizkit.feature.ChestMemory.highlight;
		if (highlight != null && highlight.dimension().equals(dimension)) {
			chest = new Waypoints.Waypoint();
			chest.name = highlight.label();
			chest.symbol = "!";
			chest.color = 0xFFFFB020;
			chest.x = highlight.pos().getX();
			chest.y = highlight.pos().getY() - 1;
			chest.z = highlight.pos().getZ();
			chest.dimension = dimension;
			all.add(chest);
		}
		for (Waypoints.Waypoint w : all) {
			if (!w.visible || !w.dimension.equals(dimension)) {
				continue;
			}
			double dx = w.x + 0.5 - eye.x;
			double dy = w.y + 1.2 - eye.y;
			double dz = w.z + 0.5 - eye.z;
			double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (c.maxDistance > 0 && distance > c.maxDistance) {
				continue;
			}
			double depth = dx * forward.x() + dy * forward.y() + dz * forward.z();
			if (depth < 0.1) {
				continue; // behind you
			}
			double side = dx * left.x() + dy * left.y() + dz * left.z();
			double height = dx * up.x() + dy * up.y() + dz * up.z();
			float sx = (float) (g.guiWidth() / 2.0 - side / depth * focal);
			float sy = (float) (g.guiHeight() / 2.0 - height / depth * focal);
			if (sx < -50 || sx > g.guiWidth() + 50 || sy < -50 || sy > g.guiHeight() + 50) {
				continue;
			}
			shown.add(new OnScreen(w, sx, sy, distance));
		}
		float scale = c.scalePercent / 100.0F;
		// nearest first: each marker keeps its spot unless it would cover one already placed, then it moves up
		shown.sort(Comparator.comparingDouble(OnScreen::distance));
		float boxW = 30 * scale;
		float boxH = 26 * scale;
		List<OnScreen> placed = new ArrayList<>();
		for (OnScreen s : shown) {
			float y = s.y();
			for (int tries = 0; tries < 8; tries++) {
				final float testY = y;
				boolean overlaps = placed.stream().anyMatch(p -> Math.abs(p.x() - s.x()) < boxW && Math.abs(p.y() - testY) < boxH);
				if (!overlaps) {
					break;
				}
				y -= boxH;
			}
			placed.add(new OnScreen(s.waypoint(), s.x(), y, s.distance()));
		}
		// the name shows for the one marker nearest the crosshair
		OnScreen named = null;
		double bestAim = 30;
		for (OnScreen s : placed) {
			double aim = Math.hypot(s.x() - g.guiWidth() / 2.0, s.y() - g.guiHeight() / 2.0);
			if (aim < bestAim) {
				bestAim = aim;
				named = s;
			}
		}
		// far ones first so nearer markers are drawn on top
		for (int i = placed.size() - 1; i >= 0; i--) {
			OnScreen s = placed.get(i);
			draw(g, mc.font, s, scale, c, s == named || s.waypoint() == chest);
		}
	}

	private static void draw(GuiGraphicsExtractor g, Font font, OnScreen s, float scale, ModConfig.WaypointSettings c, boolean aimedAt) {
		Waypoints.Waypoint w = s.waypoint();
		g.pose().pushMatrix();
		g.pose().translate(s.x(), s.y());
		g.pose().scale(scale, scale);
		int half = SIZE / 2 + 1;
		g.fill(-half - 1, -half - 1, half + 1, half + 1, 0xC0000000);
		g.fill(-half, -half, half, half, w.color);
		String symbol = w.symbolOrInitial();
		int textColor = brightness(w.color) > 0.6 ? 0xFF000000 : 0xFFFFFFFF;
		g.text(font, symbol, -font.width(symbol) / 2, -4, textColor, false);

		int below = half + 3;
		if (c.showDistance) {
			String distance = s.distance() >= 1000 ? String.format("%.1fkm", s.distance() / 1000.0) : (int) s.distance() + "m";
			g.text(font, distance, -font.width(distance) / 2, below, 0xFFE0E0E0, true);
		}
		// a death spot with items still on the ground always shows its countdown
		if (c.namesAlways || aimedAt || (w.death && w.itemTicks > 0)) {
			String name = w.displayName();
			int nw = font.width(name);
			g.fill(-nw / 2 - 2, -half - 13, nw / 2 + 2, -half - 2, 0x90000000);
			g.text(font, name, -nw / 2, -half - 11, 0xFFFFFFFF, false);
		}
		g.pose().popMatrix();
	}

	private static float brightness(int argb) {
		return (0.299F * ((argb >> 16) & 255) + 0.587F * ((argb >> 8) & 255) + 0.114F * (argb & 255)) / 255.0F;
	}
}
