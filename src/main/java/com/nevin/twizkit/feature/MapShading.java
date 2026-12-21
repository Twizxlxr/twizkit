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
	private static final int SNOW = MapColor.SNOW.col;

	private MapShading() {
	}

	private static int scale(int rgb, float f) {
		int r = Math.clamp(Math.round((rgb >> 16 & 255) * f), 0, 255);
		int g = Math.clamp(Math.round((rgb >> 8 & 255) * f), 0, 255);
		int b = Math.clamp(Math.round((rgb & 255) * f), 0, 255);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static int saturate(int rgb, float amount) {
		float r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		float luma = 0.299F * r + 0.587F * g + 0.114F * b;
		int nr = Math.clamp(Math.round(luma + (r - luma) * amount), 0, 255);
		int ng = Math.clamp(Math.round(luma + (g - luma) * amount), 0, 255);
		int nb = Math.clamp(Math.round(luma + (b - luma) * amount), 0, 255);
		return 0xFF000000 | nr << 16 | ng << 8 | nb;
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
		if (rgb == SNOW) {
			// snow stays bright white on flat ground; only slopes get shadows
			return scale(rgb, Math.min(1F, shade + 0.1F));
		}
		// higher ground a little lighter, low ground a little darker
		shade += Math.clamp((h - 64) / 400F, -0.05F, 0.06F);
		return scale(rgb, shade);
	}

	/** Map colour for grass in a biome, from the biome's grass tint. */
	public static int grass(int tint) {
		return saturate(scale(tint, 0.9F), 1.25F) & 0xFFFFFF;
	}

	/** Map colour for leaves in a biome, from the biome's foliage tint (leaves look darker than the tint). */
	public static int foliage(int tint) {
		return saturate(scale(tint, 0.72F), 1.3F) & 0xFFFFFF;
	}

	/** A water pixel in plain map blue. */
	public static int water(int floorRgb, int depth) {
		return water(floorRgb, depth, -1);
	}

	/**
	 * A water pixel: the ground colour under it (RGB, or -1 if unknown), the depth in blocks, and the biome's
	 * water tint (-1 for plain map blue), so swamps look murky and warm oceans bright.
	 */
	public static int water(int floorRgb, int depth, int waterTint) {
		int d = Math.max(1, depth);
		float darkness = 1.0F - Math.min(d, 14) * 0.035F;
		int base = waterTint < 0 ? WATER : mix(WATER, waterTint, 0.75F) & 0xFFFFFF;
		int water = scale(base, darkness);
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
