package com.nevin.twizkit.feature;

import net.minecraft.util.Mth;
import net.minecraft.world.level.material.MapColor;

/**
 * Turns vanilla map colours into a map with depth: land is lit from the north-west so hills, cliffs and tree
 * tops get light and shadow sides, higher ground is a touch lighter, and shallow water shows the ground under
 * it while deep water darkens. Used by the minimap, the world map and the Xaero import alike.
 */
public final class MapShading {
	/** How bright flat ground is next to the block's texture: a bit lighter, as sunlit blocks look in game. */
	public static final float FLAT = 1.17F;
	/** The usual water tint, for when the biome isn't known. */
	private static final int WATER_TINT = 0x3F76E4;
	/** How much of what you see of water is the water itself rather than the ground under it. */
	private static final float WATER_OPACITY = 0.7F;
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
		float shade = FLAT + (slope > 0 ? Math.min(slope, 5F) * 0.04F : Math.max(slope, -5F) * 0.09F);
		if (rgb == SNOW) {
			// snow stays bright white on flat ground; only slopes get shadows
			return scale(rgb, Math.min(1F, shade - FLAT + 1F));
		}
		// ground below sea level a little darker
		return scale(rgb, shade * Math.clamp(h / 63F, 0.9F, 1F));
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
	 * A water pixel: the water's texture in the biome's water tint (-1 for the usual blue), see-through over the
	 * ground colour under it (RGB, or -1 if unknown), which gets darker with depth in blocks.
	 */
	public static int water(int floorRgb, int depth, int waterTint) {
		int texture = BlockTextureColors.enabled() ? BlockTextureColors.look(net.minecraft.world.level.block.Blocks.WATER.defaultBlockState()).raw() : -1;
		int water = BlockTextureColors.multiply(texture < 0 ? 0xB1B1B1 : texture, waterTint < 0 ? WATER_TINT : waterTint);
		if (floorRgb < 0) {
			return 0xFF000000 | water;
		}
		// each block of water takes a step of light away from the ground
		int floor = scale(floorRgb, FLAT * (24 - Math.clamp(depth, 1, 15)) / 24F);
		return mix(floor, water, WATER_OPACITY);
	}
}
