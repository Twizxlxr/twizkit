package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import java.nio.ByteBuffer;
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

	private static final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<ChunkColors> chunks = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
	/** Goes up whenever a chunk's colours really change, so the picture is only redrawn when needed. */
	private static int chunkVersion;
	/** What the picture was last drawn for: position (in quarter pixels), turn, zoom, shape and chunk version. */
	private static long drawnX = Long.MIN_VALUE, drawnZ, drawnYaw;
	private static int drawnZoom, drawnVersion;
	private static boolean drawnRound, drawnRotate;
	private static float drawnRing = -1;
	/** Per texture pixel for the round shape: 0 outside, 1 the ring, 2 inside. */
	private static byte[] roundMask;
	/** The chunk looked up last, as drawing goes along a row. */
	private static long lastKey = Long.MIN_VALUE;
	private static @Nullable ChunkColors lastChunk;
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

	/** Every dimension has a map now: roofed ones (the Nether) show the floor at your height. */
	public static boolean hasSurface(ClientLevel level) {
		return true;
	}

	/** Dimensions with a roof, mapped at your height rather than from the sky. */
	public static boolean roofed(ClientLevel level) {
		return level.dimensionType().hasCeiling();
	}

	/** In roofed dimensions: the height the floor is looked for from (just above your feet). */
	private static int scanFromY;
	private static final BlockPos.MutableBlockPos SCAN = new BlockPos.MutableBlockPos();

	private static boolean open(ClientLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || (!state.isSolid() && state.getFluidState().isEmpty());
	}

	/**
	 * The top block of a column: from the height map under open sky, or in roofed dimensions the floor below
	 * your level (out of any rock you're in, then down through air). MIN_VALUE when the chunk isn't loaded.
	 */
	private static int surface(ClientLevel level, int x, int z) {
		if (!level.hasChunk(x >> 4, z >> 4)) {
			return Integer.MIN_VALUE;
		}
		if (!roofed(level)) {
			return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
		}
		int min = level.getMinY();
		int y = Math.min(scanFromY, level.getMaxY() - 1);
		int limit = y - 48;
		while (y > min && y > limit && !open(level, SCAN.set(x, y, z))) {
			y--;
		}
		limit = y - 96;
		while (y > min && y > limit && open(level, SCAN.set(x, y, z))) {
			y--;
		}
		return y;
	}

	// ---------------------------------------------------------------- colours per chunk

	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != cachedFor) {
			chunks.clear();
			chunkChanged();
			cachedFor = level;
		}
		boolean record = ConfigManager.get().minimap.worldMap;
		if (!(enabled() || record) || level == null || mc.player == null || !hasSurface(level)) {
			return;
		}
		// refresh the chunks nearest you first: missing ones, then ones older than a few seconds
		ChunkPos centre = mc.player.chunkPosition();
		scanFromY = mc.player.getBlockY() + 2;
		int reach = (int) Math.ceil(radiusBlocks() * 1.5 / 16) + 1;
		if (record) {
			// the world map remembers everything loaded around you
			reach = Math.max(reach, Math.min(mc.options.getEffectiveRenderDistance(), 16));
		}
		long tickStarted = System.nanoTime();
		long now = System.currentTimeMillis();
		int done = 0;
		int budget = CHUNKS_PER_TICK;
		// never more than about 1.5 ms of mapping in one tick, however many chunks are waiting
		long deadline = tickStarted + 1_500_000L;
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
						if (done > 0 && System.nanoTime() > deadline) {
							budget = done;
							break;
						}
						int[] colors = colors(level, cx, cz);
						if (colors != null) {
							boolean same = cached != null && java.util.Arrays.equals(cached.argb(), colors);
							chunks.put(key, new ChunkColors(same ? cached.argb() : colors, now));
							if (!same) {
								chunkChanged();
								if (record) {
									MapStore.putChunk(cx, cz, colors);
								}
							}
						}
						done++;
					}
				}
			}
		}
		long spent = System.nanoTime() - tickStarted;
		MapPerf.tickCount++;
		MapPerf.tickNanos += spent;
		MapPerf.worstTickNanos = Math.max(MapPerf.worstTickNanos, spent);
		// forget chunks far away
		if (chunks.size() > 2000) {
			int keep = reach + 8;
			chunks.keySet().removeIf(key -> Math.abs(ChunkPos.getX(key) - centre.x()) > keep || Math.abs(ChunkPos.getZ(key) - centre.z()) > keep);
			chunkChanged();
		}
	}

	/** Null while the chunk has no height data yet (just after it arrives), so it's tried again next tick. */
	private static int[] colors(ClientLevel level, int cx, int cz) {
		int[] out = new int[256];
		// heights of this chunk plus one row to the north and west, for the shading
		int[] heights = new int[17 * 17];
		for (int hz = -1; hz < 16; hz++) {
			for (int hx = -1; hx < 16; hx++) {
				heights[(hz + 1) * 17 + hx + 1] = surface(level, cx * 16 + hx, cz * 16 + hz);
			}
		}
		int known = 0;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int x = cx * 16 + lx;
				int z = cz * 16 + lz;
				int top = heights[(lz + 1) * 17 + lx + 1];
				if (top == Integer.MIN_VALUE) {
					out[lz * 16 + lx] = UNKNOWN;
					continue;
				}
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
							floor = floorColor == MapColor.NONE ? -1 : blockColor(level, pos, below, floorColor);
							break;
						}
						depth++;
					}
					out[lz * 16 + lx] = MapShading.water(floor, depth, waterTint);
				} else {
					int north = orSelf(heights[lz * 17 + lx + 1], top);
					int west = orSelf(heights[(lz + 1) * 17 + lx], top);
					int northWest = orSelf(heights[lz * 17 + lx], top);
					pos.set(x, y, z);
					out[lz * 16 + lx] = MapShading.land(blockColor(level, pos, state, color), y, north, west, northWest);
				}
				known++;
			}
		}
		return known == 0 ? null : out;
	}

	private static int orSelf(int neighbour, int self) {
		return neighbour == Integer.MIN_VALUE ? self : neighbour;
	}

	/** The block's colour from its texture (with biome tint), or its map colour when textures are off. */
	private static int blockColor(ClientLevel level, BlockPos pos, BlockState state, MapColor color) {
		if (color == MapColor.SNOW) {
			return color.col;
		}
		if (BlockTextureColors.enabled()) {
			int c = BlockTextureColors.inWorld(state, level, pos);
			if (c >= 0) {
				return c;
			}
		}
		return biomeColor(level, pos, color);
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

	/** Tests: redraw every chunk from scratch. */
	public static void forgetChunks() {
		chunks.clear();
		chunkChanged();
	}

	private static void chunkChanged() {
		chunkVersion++;
		lastKey = Long.MIN_VALUE;
		lastChunk = null;
	}

	public static int debugColorAt(int x, int z) {
		return colorAt(x, z);
	}

	private static int colorAt(int x, int z) {
		long key = ChunkPos.pack(x >> 4, z >> 4);
		ChunkColors chunk;
		if (key == lastKey) {
			chunk = lastChunk;
		} else {
			chunk = chunks.get(key);
			lastKey = key;
			lastChunk = chunk;
		}
		return chunk == null ? UNKNOWN : chunk.argb()[(z & 15) * 16 + (x & 15)];
	}

	// ---------------------------------------------------------------- the picture

	/**
	 * Draws the visible area into the texture: centred on you, turned so you face up when rotating, and cut to
	 * a circle for the round shape (with a thin ring).
	 */
	public static void updateTexture(Minecraft mc, double px, double pz, float yaw, boolean rotate, boolean round, float ring) {
		long started = System.nanoTime();
		MapPerf.minimapFrames++;
		float bpp0 = blocksPerPixel();
		long qx = (long) Math.floor(px / (bpp0 * 0.25));
		long qz = (long) Math.floor(pz / (bpp0 * 0.25));
		long qyaw = rotate ? Math.round(yaw * 2) : 0;
		if (texture != null && qx == drawnX && qz == drawnZ && qyaw == drawnYaw && zoom == drawnZoom && round == drawnRound
				&& rotate == drawnRotate && chunkVersion == drawnVersion && ring == drawnRing) {
			// nothing moved and no colours changed: the picture from last time is still right
			MapPerf.minimapFrameNanos += System.nanoTime() - started;
			return;
		}
		drawnX = qx;
		drawnZ = qz;
		drawnYaw = qyaw;
		drawnZoom = zoom;
		drawnRound = round;
		drawnRotate = rotate;
		drawnVersion = chunkVersion;
		if (ring != drawnRing) {
			roundMask = null;
		}
		drawnRing = ring;
		MapPerf.minimapRebuilds++;
		if (roundMask == null) {
			roundMask = new byte[SIZE * SIZE];
			float h = SIZE / 2F;
			for (int j = 0; j < SIZE; j++) {
				for (int i = 0; i < SIZE; i++) {
					float ox = i + 0.5F - h, oy = j + 0.5F - h;
					float d = (float) Math.sqrt(ox * ox + oy * oy);
					roundMask[j * SIZE + i] = (byte) (d > h ? 0 : d > h - ring ? 1 : 2);
				}
			}
		}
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
				byte mask = roundMask[j * SIZE + i];
				if (round && mask == 0) {
					argb = 0;
				} else if (round && mask == 1) {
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
		MapPerf.minimapFrameNanos += System.nanoTime() - started;
	}

	/**
	 * Colour to draw the map with: white by day, a dim blue at night, in between at dusk and dawn (and in
	 * storms), so the map matches the world. White where there's no sky or when turned off.
	 */
	public static int dayNightTint(Minecraft mc) {
		if (mc.level == null || !com.nevin.twizkit.config.ConfigManager.get().minimap.dayNight || !mc.level.dimensionType().hasSkyLight()) {
			return 0xFFFFFFFF;
		}
		float night = Math.clamp(mc.level.getSkyDarken() / 11F, 0F, 1F);
		int r = Math.round(255 * (1 - 0.62F * night));
		int g = Math.round(255 * (1 - 0.56F * night));
		int b = Math.round(255 * (1 - 0.38F * night));
		return 0xFF000000 | r << 16 | g << 8 | b;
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
