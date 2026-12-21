package com.nevin.twizkit.feature;

import net.minecraft.util.Mth;
import net.minecraft.world.level.material.MapColor;

/**
 * Turns vanilla map colours into a map with depth: land is lit from the north-west so hills, cliffs and tree
 * tops get light and shadow sides, higher ground is a touch lighter, and shallow water shows the ground under
 * it while deep water darkens. Used by the minimap, the world map and the Xaero import alike.
 */
public final class MapShading {
	private static final int WATER = MapColor.WATER.col;

	private MapShading() {
	}

	private static int scale(int rgb, float f) {
		int r = Math.clamp(Math.round((rgb >> 16 & 255) * f), 0, 255);
		int g = Math.clamp(Math.round((rgb >> 8 & 255) * f), 0, 255);
		int b = Math.clamp(Math.round((rgb & 255) * f), 0, 255);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static int mix(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255));
		int g = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
		int bl = Math.round(Mth.lerp(t, a & 255, b & 255));
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}

	/** A land pixel: colour (RGB) at height h, with the heights to the north, west and north-west. */
	public static int land(int rgb, int h, int north, int west, int northWest) {
		float slope = (h - north) + (h - west) + 0.5F * (h - northWest);
		float shade = 0.9F + Math.clamp(slope, -5F, 5F) * 0.07F;
		// higher ground a little lighter, low ground a little darker
		shade += Math.clamp((h - 64) / 400F, -0.05F, 0.06F);
		return scale(rgb, shade);
	}

	/** A water pixel: the ground colour under it (RGB, or -1 if unknown) and the depth in blocks. */
	public static int water(int floorRgb, int depth) {
		int d = Math.max(1, depth);
		float darkness = 1.0F - Math.min(d, 14) * 0.035F;
		int water = scale(WATER, darkness);
		if (floorRgb < 0) {
			return water;
		}
		// shallow water over a light floor (sand) is lighter blue; it stays blue rather than taking the floor's hue
		float luma = (0.299F * (floorRgb >> 16 & 255) + 0.587F * (floorRgb >> 8 & 255) + 0.114F * (floorRgb & 255)) / 255F;
		float clear = Math.clamp(0.6F - d * 0.1F, 0F, 0.6F);
		int shallow = mix(water, 0xFF8CC8FF, luma * 0.7F);
		return mix(water, shallow, clear);
	}
}
