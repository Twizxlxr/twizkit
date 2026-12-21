package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * A breadcrumb trail: where you've walked this session, per dimension, drawn faintly on the minimap and world
 * map so you can retrace your way out of a cave or back home.
 */
public final class Trail {
	/** Points kept per dimension (about 6 km of walking at one point every 2 blocks). */
	private static final int MAX = 3000;
	private static final double STEP = 2.0;
	private static final Map<String, Deque<double[]>> TRAILS = new HashMap<>();
	private static ClientLevel lastLevel;

	private Trail() {
	}

	public static boolean enabled() {
		return ConfigManager.get().minimap.trail;
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			TRAILS.clear();
			lastLevel = null;
			return;
		}
		if (!enabled()) {
			return;
		}
		String dimension = Waypoints.currentDimension(mc);
		Deque<double[]> points = TRAILS.computeIfAbsent(dimension, k -> new ArrayDeque<>());
		double x = mc.player.getX();
		double z = mc.player.getZ();
		double[] last = points.peekLast();
		boolean jumped = last != null && (Math.abs(last[0] - x) > 64 || Math.abs(last[1] - z) > 64);
		if (mc.level != lastLevel || jumped) {
			// a new world, a teleport or a portal: start a new piece of the trail
			points.addLast(new double[] {Double.NaN, Double.NaN});
			lastLevel = mc.level;
			last = null;
		}
		if (last == null || Double.isNaN(last[0]) || Math.hypot(last[0] - x, last[1] - z) >= STEP) {
			points.addLast(new double[] {x, z});
			while (points.size() > MAX) {
				points.pollFirst();
			}
		}
	}

	/** This dimension's trail, oldest first; a NaN point marks a break. */
	public static Iterable<double[]> here(Minecraft mc) {
		if (!enabled() || mc.level == null) {
			return java.util.List.of();
		}
		Deque<double[]> points = TRAILS.get(Waypoints.currentDimension(mc));
		return points == null ? java.util.List.of() : points;
	}
}
