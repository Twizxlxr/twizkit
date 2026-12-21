package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * A surface-only minimap in vanilla map colours: no caves, no mobs. Each loaded chunk's colours are worked
 * out from the top block (shaded by height like a held map) and kept, refreshing a few chunks per tick.
 * Every frame the visible part is drawn into one small texture, turned and cut to a circle as set.
 */
public final class Minimap {
	/** Texture size in pixels. */
	public static final int SIZE = 128;
	/** Blocks per texture pixel at each zoom level. */
	private static final float[] ZOOMS = {0.5F, 1F, 2F};
	private static final int UNKNOWN = 0xFF1A1C21;
	private static final int REFRESH_MS = 5000;
	private static final int CHUNKS_PER_TICK = 6;
	public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TwizKit.ID, "minimap");

	private record ChunkColors(int[] argb, long made) {
	}

	private static final Map<Long, ChunkColors> chunks = new HashMap<>();
	private static @Nullable ClientLevel cachedFor;
	private static @Nullable TextureResources texture;
	private static @Nullable ByteBuffer pixels;
	private static int zoom = 1;

	private Minimap() {
	}

	public static boolean enabled() {
		return ConfigManager.get().minimap.enabled;
	}

	/** Blocks shown from the centre to the edge. */
	public static float radiusBlocks() {
		return SIZE / 2F * ZOOMS[zoom];
	}

	public static float blocksPerPixel() {
		return ZOOMS[zoom];
	}

	public static void cycleZoom() {
		zoom = (zoom + 1) % ZOOMS.length;
	}

	/** Dimensions with a roof (the Nether) have no surface to show. */
	public static boolean hasSurface(ClientLevel level) {
		return !level.dimensionType().hasCeiling();
	}

	// ---------------------------------------------------------------- colours per chunk

	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != cachedFor) {
			chunks.clear();
			cachedFor = level;
		}
		boolean record = ConfigManager.get().minimap.worldMap;
		if (!(enabled() || record) || level == null || mc.player == null || !hasSurface(level)) {
			return;
		}
		// refresh the chunks nearest you first: missing ones, then ones older than a few seconds
		ChunkPos centre = mc.player.chunkPosition();
		int reach = (int) Math.ceil(radiusBlocks() * 1.5 / 16) + 1;
		if (record) {
			// the world map remembers everything loaded around you
			reach = Math.max(reach, Math.min(mc.options.getEffectiveRenderDistance(), 16));
		}
		long now = System.currentTimeMillis();
		int done = 0;
		int budget = CHUNKS_PER_TICK;
		for (int ring = 0; ring <= reach && done < budget; ring++) {
			for (int dx = -ring; dx <= ring && done < budget; dx++) {
				for (int dz = -ring; dz <= ring && done < budget; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
						continue;
					}
					int cx = centre.x() + dx;
					int cz = centre.z() + dz;
					long key = ChunkPos.pack(cx, cz);
					ChunkColors cached = chunks.get(key);
					// fill in missing chunks quickly after joining; refresh old ones gently
					if (cached == null && level.hasChunk(cx, cz)) {
						budget = Math.max(budget, 32);
					}
					if ((cached == null || now - cached.made() > REFRESH_MS) && level.hasChunk(cx, cz)) {
						int[] colors = colors(level, cx, cz);
						if (colors != null) {
							chunks.put(key, new ChunkColors(colors, now));
							if (record) {
								MapStore.putChunk(cx, cz, colors);
							}
						}
						done++;
					}
				}
			}
		}
		// forget chunks far away
		if (chunks.size() > 2000) {
			int keep = reach + 8;
			chunks.keySet().removeIf(key -> Math.abs(ChunkPos.getX(key) - centre.x()) > keep || Math.abs(ChunkPos.getZ(key) - centre.z()) > keep);
		}
	}

	/** Null while the chunk has no height data yet (just after it arrives), so it's tried again next tick. */
	private static int[] colors(ClientLevel level, int cx, int cz) {
		int[] out = new int[256];
		int known = 0;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int x = cx * 16 + lx;
				int z = cz * 16 + lz;
				int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
				MapColor color = MapColor.NONE;
				int y = top;
				BlockState state = null;
				// skip blocks with no map colour (glass, air gaps) a few blocks down
				for (int k = 0; k < 6 && y > level.getMinY(); k++, y--) {
					pos.set(x, y, z);
					state = level.getBlockState(pos);
					color = state.getMapColor(level, pos);
					if (color != MapColor.NONE) {
						break;
					}
				}
				if (color == MapColor.NONE) {
					out[lz * 16 + lx] = UNKNOWN;
					continue;
				}
				// a thin snow layer doesn't count in the height map, so look one block up for it
				if (y == top) {
					pos.set(x, top + 1, z);
					BlockState above = level.getBlockState(pos);
					if (!above.isAir() && above.getMapColor(level, pos) == MapColor.SNOW) {
						state = above;
						color = MapColor.SNOW;
					}
					pos.set(x, y, z);
				}
				FluidState fluid = state.getFluidState();
				if (!fluid.isEmpty() && color == MapColor.WATER) {
					pos.set(x, y, z);
					int waterTint = level.getBlockTint(pos, BiomeColors.WATER_COLOR_RESOLVER);
					// find the ground under the water, to see it through shallow water
					int depth = 1;
					int floor = -1;
					for (int d = y - 1; d > y - 16 && d > level.getMinY(); d--) {
						pos.set(x, d, z);
						BlockState below = level.getBlockState(pos);
						if (below.getFluidState().isEmpty()) {
							MapColor floorColor = below.getMapColor(level, pos);
							floor = floorColor == MapColor.NONE ? -1 : biomeColor(level, pos, floorColor);
							break;
						}
						depth++;
					}
					out[lz * 16 + lx] = MapShading.water(floor, depth, waterTint);
				} else {
					int north = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z - 1) - 1;
					int west = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x - 1, z) - 1;
					int northWest = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x - 1, z - 1) - 1;
					pos.set(x, y, z);
					out[lz * 16 + lx] = MapShading.land(biomeColor(level, pos, color), y, north, west, northWest);
				}
				known++;
			}
		}
		return known == 0 ? null : out;
	}

	/** Grass, leaves and water take their biome's colour; everything else its vanilla map colour. */
	private static int biomeColor(ClientLevel level, BlockPos pos, MapColor color) {
		if (color == MapColor.GRASS) {
			return MapShading.grass(level.getBlockTint(pos, BiomeColors.GRASS_COLOR_RESOLVER));
		}
		if (color == MapColor.PLANT) {
			return MapShading.foliage(level.getBlockTint(pos, BiomeColors.FOLIAGE_COLOR_RESOLVER));
		}
		return color.col;
	}

	public static int debugColorAt(int x, int z) {
		return colorAt(x, z);
	}

	private static int colorAt(int x, int z) {
		ChunkColors chunk = chunks.get(ChunkPos.pack(x >> 4, z >> 4));
		return chunk == null ? UNKNOWN : chunk.argb()[(z & 15) * 16 + (x & 15)];
	}

	// ---------------------------------------------------------------- the picture

	/**
	 * Draws the visible area into the texture: centred on you, turned so you face up when rotating, and cut to
	 * a circle for the round shape (with a thin ring).
	 */
	public static void updateTexture(Minecraft mc, double px, double pz, float yaw, boolean rotate, boolean round) {
		if (texture == null) {
			NativeImage blank = new NativeImage(SIZE, SIZE, true);
			texture = TextureResources.from2dImage(() -> "TwizKit minimap", blank);
			mc.getTextureManager().registerProvider(TEXTURE, new ExternalTextureProvider(texture));
			blank.close();
			pixels = MemoryUtil.memAlloc(SIZE * SIZE * 4);
		}
		float bpp = blocksPerPixel();
		float sin = rotate ? Mth.sin((float) Math.toRadians(yaw)) : 0;
		float cos = rotate ? Mth.cos((float) Math.toRadians(yaw)) : 1;
		float half = SIZE / 2F;
		ByteBuffer buf = pixels;
		buf.clear();
		for (int j = 0; j < SIZE; j++) {
			for (int i = 0; i < SIZE; i++) {
				float ox = (i + 0.5F - half);
				float oy = (j + 0.5F - half);
				int argb;
				float dist = (float) Math.sqrt(ox * ox + oy * oy);
				if (round && dist > half) {
					argb = 0;
				} else if (round && dist > half - 2) {
					argb = 0xFF0E0F12;
				} else {
					// screen offset to world offset: up on the map is the way you face when rotating, north otherwise.
					// facing yaw: forward = (-sin, cos), right = (-cos, -sin); screen right is +ox, screen down is +oy
					float wx = rotate ? -cos * ox + sin * oy : ox;
					float wz = rotate ? -sin * ox - cos * oy : oy;
					argb = colorAt(Mth.floor(px + wx * bpp), Mth.floor(pz + wz * bpp));
				}
				buf.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
			}
		}
		buf.flip();
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.texture(), buf, 0, 0, 0, 0, SIZE, SIZE);
	}

	/** Where a world position lands on the map, as an offset in texture pixels from the centre. */
	public static float[] toMap(double px, double pz, double x, double z, float yaw, boolean rotate) {
		float dx = (float) (x - px) / blocksPerPixel();
		float dz = (float) (z - pz) / blocksPerPixel();
		if (!rotate) {
			return new float[] {dx, dz};
		}
		float sin = Mth.sin((float) Math.toRadians(yaw));
		float cos = Mth.cos((float) Math.toRadians(yaw));
		// the inverse of the turn used when drawing the picture
		return new float[] {-cos * dx - sin * dz, sin * dx - cos * dz};
	}
}
