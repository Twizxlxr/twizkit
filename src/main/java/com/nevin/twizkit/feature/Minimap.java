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
 * They go into one fixed, north-up texture with a pixel per block; the HUD slides and turns that picture, so
 * blocks keep their shape at every angle.
 */
public final class Minimap {
	/** The minimap's size setting, in chunks shown from side to side at the normal zoom (a block is one GUI pixel). */
	public static final int MIN_CHUNKS = 4, MAX_CHUNKS = 12;
	/** Chunks along each side of the texture: the biggest map zoomed out and turned (272 blocks each way), plus room to walk. */
	private static final int TEXTURE_CHUNKS = 36;
	public static final int TEXTURE_SIZE = TEXTURE_CHUNKS * 16;
	/** How far you can walk from the texture's middle before it's moved along with you, in blocks. */
	private static final int SLACK = 10;
	/** Blocks per GUI pixel at each zoom level. */
	private static final float[] ZOOMS = {0.5F, 1F, 2F};
	private static final int UNKNOWN = 0xFF1A1C21;
	private static final int REFRESH_MS = 5000;
	private static final int CHUNKS_PER_TICK = 6;
	public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TwizKit.ID, "minimap");

	private record ChunkColors(int[] argb, long made) {
	}

	private static final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<ChunkColors> chunks = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
	/** Chunks whose colours changed since they were last put in the texture. */
	private static final it.unimi.dsi.fastutil.longs.LongOpenHashSet changed = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
	/** The whole texture needs filling again. */
	private static boolean allChanged = true;
	/** Which chunk each part of the texture holds. The texture wraps around, so walking only replaces the far edge. */
	private static final long[] held = new long[TEXTURE_CHUNKS * TEXTURE_CHUNKS];
	/** The texture's north-west chunk. */
	private static int originX, originZ;
	/** Saved regions that were still loading when the texture was filled. */
	private static final java.util.List<MapStore.Region> waitingFor = new java.util.ArrayList<>();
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
		return sizePixels() / 2F * ZOOMS[zoom];
	}

	/** The size setting in chunks. */
	public static int sizeChunks() {
		return Math.clamp(Math.round(ConfigManager.get().minimap.size / 16F), MIN_CHUNKS, MAX_CHUNKS);
	}

	/** The minimap's size on screen, in GUI pixels. */
	public static int sizePixels() {
		return sizeChunks() * 16;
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
	static int surface(ClientLevel level, int x, int z) {
		if (!loaded(level, x >> 4, z >> 4)) {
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

	/** Whether the server has really sent this chunk (level.hasChunk always says yes on the client). */
	private static boolean loaded(ClientLevel level, int cx, int cz) {
		return level.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false) != null;
	}

	// ---------------------------------------------------------------- colours per chunk

	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != cachedFor) {
			forgetChunks();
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
					if (cached == null && loaded(level, cx, cz)) {
						budget = Math.max(budget, 32);
					}
					if ((cached == null || now - cached.made() > REFRESH_MS) && loaded(level, cx, cz)) {
						if (done > 0 && System.nanoTime() > deadline) {
							budget = done;
							break;
						}
						int[] colors = colors(level, cx, cz);
						if (colors != null) {
							boolean same = cached != null && java.util.Arrays.equals(cached.argb(), colors);
							chunks.put(key, new ChunkColors(same ? cached.argb() : colors, now));
							if (!same) {
								changed.add(key);
								if (record) {
									MapStore.putChunk(cx, cz, colors);
									BiomeMap.putChunk(level, cx, cz);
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
		changed.clear();
		allChanged = true;
	}

	public static int debugColorAt(int x, int z) {
		ChunkColors chunk = chunks.get(ChunkPos.pack(x >> 4, z >> 4));
		return chunk == null ? UNKNOWN : chunk.argb()[(z & 15) * 16 + (x & 15)];
	}

	// ---------------------------------------------------------------- the picture

	/** Where a world position is in the texture, 0 to 1 (it wraps around past the edges). */
	public static float inTexture(double at) {
		double blocks = at % TEXTURE_SIZE;
		return (float) ((blocks < 0 ? blocks + TEXTURE_SIZE : blocks) / TEXTURE_SIZE);
	}

	/**
	 * Keeps the texture around you up to date: a new edge when you've walked far enough, otherwise only the
	 * chunks whose colours changed. Turning, zooming and small steps don't touch it.
	 */
	public static void updateTexture(Minecraft mc, double px, double pz) {
		long started = System.nanoTime();
		MapPerf.minimapFrames++;
		if (texture == null) {
			NativeImage blank = new NativeImage(TEXTURE_SIZE, TEXTURE_SIZE, true);
			texture = TextureResources.from2dImage(() -> "TwizKit minimap", blank,
					RenderSystem.getSamplerCache().getRepeat(com.mojang.renderpearl.api.textures.FilterMode.NEAREST));
			mc.getTextureManager().registerProvider(TEXTURE, new ExternalTextureProvider(texture));
			blank.close();
			pixels = MemoryUtil.memAlloc(TEXTURE_SIZE * TEXTURE_SIZE * 4);
			allChanged = true;
		}
		double half = TEXTURE_SIZE / 2.0;
		if (Math.abs(px - originX * 16.0 - half) > SLACK || Math.abs(pz - originZ * 16.0 - half) > SLACK) {
			originX = (int) Math.round(px / 16) - TEXTURE_CHUNKS / 2;
			originZ = (int) Math.round(pz / 16) - TEXTURE_CHUNKS / 2;
			for (int cz = originZ; cz < originZ + TEXTURE_CHUNKS; cz++) {
				for (int cx = originX; cx < originX + TEXTURE_CHUNKS; cx++) {
					if (held[slot(cx, cz)] != ChunkPos.pack(cx, cz)) {
						changed.add(ChunkPos.pack(cx, cz));
					}
				}
			}
		}
		// saved areas that have finished loading since
		if (waitingFor.removeIf(region -> !region.loading)) {
			allChanged = true;
		}
		if (allChanged || changed.size() > 200) {
			allChanged = false;
			waitingFor.clear();
			for (int cz = originZ; cz < originZ + TEXTURE_CHUNKS; cz++) {
				for (int cx = originX; cx < originX + TEXTURE_CHUNKS; cx++) {
					int slot = slot(cx, cz);
					putPixels(cx, cz, (slot / TEXTURE_CHUNKS * 16 * TEXTURE_SIZE + slot % TEXTURE_CHUNKS * 16) * 4, TEXTURE_SIZE * 4);
					held[slot] = ChunkPos.pack(cx, cz);
				}
			}
			upload(0, 0, TEXTURE_SIZE);
			MapPerf.minimapRebuilds++;
		} else {
			for (long key : changed) {
				int cx = ChunkPos.getX(key);
				int cz = ChunkPos.getZ(key);
				if (cx >= originX && cz >= originZ && cx < originX + TEXTURE_CHUNKS && cz < originZ + TEXTURE_CHUNKS) {
					int slot = slot(cx, cz);
					putPixels(cx, cz, 0, 16 * 4);
					upload(slot % TEXTURE_CHUNKS * 16, slot / TEXTURE_CHUNKS * 16, 16);
					held[slot] = key;
				}
			}
		}
		changed.clear();
		MapPerf.minimapFrameNanos += System.nanoTime() - started;
	}

	/** Where a chunk goes in the texture. */
	private static int slot(int cx, int cz) {
		return Math.floorMod(cz, TEXTURE_CHUNKS) * TEXTURE_CHUNKS + Math.floorMod(cx, TEXTURE_CHUNKS);
	}

	private static void upload(int x, int y, int size) {
		pixels.position(0).limit(size * size * 4);
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.texture(), pixels, 0, 0, x, y, size, size);
		pixels.clear();
	}

	/** One chunk's colours into the buffer: freshly mapped, else as saved for the world map, else blank. */
	private static void putPixels(int cx, int cz, int offset, int stride) {
		ChunkColors chunk = chunks.get(ChunkPos.pack(cx, cz));
		int[] from = chunk == null ? null : chunk.argb();
		int start = 0, row = 16;
		if (from == null && ConfigManager.get().minimap.worldMap) {
			MapStore.Region region = MapStore.region(cx >> 5, cz >> 5);
			if (region.loading) {
				if (!waitingFor.contains(region)) {
					waitingFor.add(region);
				}
			} else {
				from = region.pixels;
				row = MapStore.REGION;
				start = (cz & 31) * 16 * row + (cx & 31) * 16;
			}
		}
		for (int z = 0; z < 16; z++) {
			int at = offset + z * stride;
			for (int x = 0; x < 16; x++, at += 4) {
				int argb = from == null ? UNKNOWN : from[start + z * row + x];
				if (argb == 0) {
					argb = UNKNOWN;
				}
				pixels.put(at, (byte) (argb >> 16)).put(at + 1, (byte) (argb >> 8)).put(at + 2, (byte) argb).put(at + 3, (byte) (argb >>> 24));
			}
		}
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
