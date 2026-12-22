package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.nevin.twizkit.TwizKit;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * Everywhere you've explored, saved as one PNG per 512x512-block region (unexplored is transparent), in
 * config/twizkit-map/&lt;server or world&gt;/&lt;dimension&gt;/r.X.Z.png. Filled from the minimap's chunk colours as you
 * play, and from a Xaero import. Regions load in the background and save every 30 seconds and when you leave.
 */
public final class MapStore {
	public static final int REGION = 512;
	private static final int MAX_LOADED = 48;
	/** Regions kept only as small zoomed-out copies (64 KB each). */
	private static final int MAX_LOD = 1000;
	/** Region uploads allowed per frame, so opening the map or exploring doesn't stall a frame. */
	private static final int UPLOADS_PER_FRAME = 3;
	private static int uploadsLeft = UPLOADS_PER_FRAME;
	public static final int LOD = 128;
	private static final long SAVE_EVERY_MS = 30_000;
	private static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve(TwizKit.ID + "-map");
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "TwizKit map files");
		t.setDaemon(true);
		return t;
	});

	public static final class Region {
		public final int rx;
		public final int rz;
		/** ARGB per block, row by row (z then x); 0 = not explored. */
		public volatile int @Nullable [] pixels;
		volatile boolean loading;
		boolean dirty;
		boolean textureDirty = true;
		/** The part of the region changed since the last upload (block coordinates inside it). */
		int dirtyX0 = 0, dirtyZ0 = 0, dirtyX1 = REGION, dirtyZ1 = REGION;
		long lodMadeAt;
		boolean uploadedOnce;

		/** The whole region needs uploading again. */
		void wholeDirty() {
			dirtyX0 = dirtyZ0 = 0;
			dirtyX1 = dirtyZ1 = REGION;
			textureDirty = true;
		}
		long lastUsed;
		@Nullable TextureResources texture;
		 Identifier textureId;
		/** A quarter-size copy (128x128) for zoomed-out views; kept when the full pixels are let go. */
		volatile int @Nullable [] lod;
		boolean lodDirty = true;
		@Nullable TextureResources lodTexture;
		@Nullable Identifier lodTextureId;

		Region(int rx, int rz) {
			this.rx = rx;
			this.rz = rz;
		}
	}

	private static final Map<Long, Region> regions = new ConcurrentHashMap<>();
	private static @Nullable String folder;
	private static long lastSave = System.currentTimeMillis();
	private static @Nullable ByteBuffer upload;
	private static int textureCounter;

	private MapStore() {
	}

	private static long key(int rx, int rz) {
		return ((long) rx << 32) | (rz & 0xFFFFFFFFL);
	}

	static String safe(String text) {
		return text.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	public static Path folderFor(String context, String dimension) {
		return ROOT.resolve(safe(context)).resolve(safe(dimension));
	}

	private static Path file(Path dir, int rx, int rz) {
		return dir.resolve("r." + rx + "." + rz + ".png");
	}

	/** Switches to the current server/world and dimension, saving and dropping the old one. */
	public static void use(@Nullable String context, @Nullable String dimension) {
		String next = context == null || dimension == null ? null : context + "|" + dimension;
		if (next == null ? folder == null : next.equals(folder)) {
			return;
		}
		flush();
		Minecraft mc = Minecraft.getInstance();
		for (Region region : regions.values()) {
			release(mc, region);
		}
		regions.clear();
		folder = next;
	}

	static @Nullable Path currentDir() {
		if (folder == null) {
			return null;
		}
		String[] parts = folder.split("\\|", 2);
		return folderFor(parts[0], parts[1]);
	}

	/** The region, loading it in the background if needed (pixels stay null until loaded). */
	public static Region region(int rx, int rz) {
		Region region = regions.computeIfAbsent(key(rx, rz), k -> new Region(rx, rz));
		region.lastUsed = System.currentTimeMillis();
		if (region.pixels == null && !region.loading) {
			region.loading = true;
			Path dir = currentDir();
			IO.execute(() -> {
				int[] pixels = dir == null ? new int[REGION * REGION] : read(file(dir, rx, rz));
				// keep anything drawn while it was loading
				int[] early = region.pixels;
				if (early != null) {
					for (int i = 0; i < pixels.length; i++) {
						if (early[i] != 0) {
							pixels[i] = early[i];
						}
					}
				}
				region.pixels = pixels;
				region.wholeDirty();
				region.lodDirty = true;
				region.loading = false;
			});
		}
		return region;
	}

	static int[] read(Path path) {
		int[] pixels = new int[REGION * REGION];
		if (!Files.isRegularFile(path)) {
			return pixels;
		}
		try (InputStream in = Files.newInputStream(path); NativeImage image = NativeImage.read(in)) {
			for (int z = 0; z < REGION && z < image.getHeight(); z++) {
				for (int x = 0; x < REGION && x < image.getWidth(); x++) {
					pixels[z * REGION + x] = image.getPixel(x, z);
				}
			}
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Could not read map region {}", path, e);
		}
		return pixels;
	}

	static void write(Path path, int[] pixels) {
		try (NativeImage image = new NativeImage(REGION, REGION, true)) {
			for (int z = 0; z < REGION; z++) {
				for (int x = 0; x < REGION; x++) {
					image.setPixel(x, z, pixels[z * REGION + x]);
				}
			}
			Files.createDirectories(path.getParent());
			image.writeToFile(path);
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Could not save map region {}", path, e);
		}
	}

	/** New colours for one chunk, from the minimap. */
	public static void putChunk(int cx, int cz, int[] argb) {
		if (folder == null) {
			return;
		}
		int rx = Math.floorDiv(cx * 16, REGION);
		int rz = Math.floorDiv(cz * 16, REGION);
		Region region = region(rx, rz);
		int[] pixels = region.pixels;
		if (pixels == null) {
			// still loading: draw into a temporary array that gets merged in
			synchronized (region) {
				if (region.pixels == null) {
					region.pixels = pixels = new int[REGION * REGION];
				} else {
					pixels = region.pixels;
				}
			}
		}
		int ox = Math.floorMod(cx * 16, REGION);
		int oz = Math.floorMod(cz * 16, REGION);
		boolean changed = false;
		for (int z = 0; z < 16 && !changed; z++) {
			changed = !java.util.Arrays.equals(argb, z * 16, z * 16 + 16, pixels, (oz + z) * REGION + ox, (oz + z) * REGION + ox + 16);
		}
		if (!changed) {
			return;
		}
		for (int z = 0; z < 16; z++) {
			System.arraycopy(argb, z * 16, pixels, (oz + z) * REGION + ox, 16);
		}
		region.dirty = true;
		if (!region.textureDirty) {
			region.dirtyX0 = ox;
			region.dirtyZ0 = oz;
			region.dirtyX1 = ox + 16;
			region.dirtyZ1 = oz + 16;
		} else {
			region.dirtyX0 = Math.min(region.dirtyX0, ox);
			region.dirtyZ0 = Math.min(region.dirtyZ0, oz);
			region.dirtyX1 = Math.max(region.dirtyX1, ox + 16);
			region.dirtyZ1 = Math.max(region.dirtyZ1, oz + 16);
		}
		region.textureDirty = true;
		region.lodDirty = true;
	}

	/** Every tick: save now and then, and drop regions nobody has looked at for a while. */
	public static void tick(Minecraft mc) {
		String context = mc.level == null ? null : SlotLock.context();
		String dimension = mc.level == null ? null : Waypoints.currentDimension(mc);
		use(context, dimension);
		long now = System.currentTimeMillis();
		if (now - lastSave > SAVE_EVERY_MS) {
			lastSave = now;
			saveAll();
		}
		List<Region> full = new ArrayList<>();
		for (Region region : regions.values()) {
			if (region.pixels != null && !region.loading) {
				full.add(region);
			}
		}
		if (full.size() > MAX_LOADED) {
			// let go of the full pixels of regions not looked at lately, keeping their small copy
			full.sort(Comparator.comparingLong(r -> r.lastUsed));
			for (int i = 0; i < full.size() - MAX_LOADED; i++) {
				Region region = full.get(i);
				if (region.dirty) {
					saveRegion(region);
				}
				if (region.lod == null || region.lodDirty) {
					region.lod = shrink(region.pixels);
					region.lodDirty = false;
				}
				releaseFull(mc, region);
				region.pixels = null;
			}
		}
		if (regions.size() > MAX_LOD) {
			List<Region> old = new ArrayList<>(regions.values());
			old.sort(Comparator.comparingLong(r -> r.lastUsed));
			for (int i = 0; i < old.size() - MAX_LOD; i++) {
				Region region = old.get(i);
				if (region.loading || region.dirty) {
					continue;
				}
				release(mc, region);
				regions.remove(key(region.rx, region.rz));
			}
		}
	}

	private static void saveRegion(Region region) {
		Path dir = currentDir();
		int[] pixels = region.pixels;
		if (dir == null || pixels == null || region.loading) {
			return;
		}
		region.dirty = false;
		int[] copy = pixels.clone();
		IO.execute(() -> write(file(dir, region.rx, region.rz), copy));
	}

	/** Saves everything and waits until it's on disk: for leaving a world or closing the game. */
	public static void flush() {
		saveAll();
		try {
			IO.submit(() -> {
			}).get(15, java.util.concurrent.TimeUnit.SECONDS);
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Map save did not finish in time", e);
		}
	}

	public static void saveAll() {
		for (Region region : regions.values()) {
			if (region.dirty) {
				saveRegion(region);
			}
		}
		IO.execute(BiomeMap::save);
	}

	// ---------------------------------------------------------------- textures for the world map screen

	/** The region's texture, made or refreshed from its pixels; null while it's still loading. */
	/** Call once per frame before drawing regions. */
	public static void beginFrame() {
		uploadsLeft = UPLOADS_PER_FRAME;
	}

	public static @Nullable Identifier texture(Minecraft mc, Region region) {
		int[] pixels = region.pixels;
		if (pixels == null) {
			return null;
		}
		if (region.texture == null) {
			try (NativeImage blank = new NativeImage(REGION, REGION, true)) {
				region.texture = TextureResources.from2dImage(() -> "TwizKit map region", blank);
			}
			region.textureId = Identifier.fromNamespaceAndPath(TwizKit.ID, "map/" + (textureCounter++));
			mc.getTextureManager().registerProvider(region.textureId, new ExternalTextureProvider(region.texture));
			region.textureDirty = true;
			region.dirtyX0 = region.dirtyZ0 = 0;
			region.dirtyX1 = region.dirtyZ1 = REGION;
			region.uploadedOnce = false;
		}
		if (region.textureDirty) {
			if (uploadsLeft <= 0) {
				// enough uploads this frame: show it next frame (or the old picture meanwhile)
				return region.uploadedOnce ? region.textureId : null;
			}
			uploadsLeft--;
			region.textureDirty = false;
			MapPerf.regionUploads++;
			if (upload == null) {
				upload = MemoryUtil.memAlloc(REGION * REGION * 4);
			}
			// only the changed part of the region
			int x0 = Math.clamp(region.dirtyX0, 0, REGION), z0 = Math.clamp(region.dirtyZ0, 0, REGION);
			int x1 = Math.clamp(region.dirtyX1, x0, REGION), z1 = Math.clamp(region.dirtyZ1, z0, REGION);
			if (x1 > x0 && z1 > z0) {
				ByteBuffer buf = upload;
				buf.clear();
				for (int z = z0; z < z1; z++) {
					int row = z * REGION;
					for (int x = x0; x < x1; x++) {
						int argb = pixels[row + x];
						buf.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
					}
				}
				buf.flip();
				RenderSystem.getDevice().createCommandEncoder().writeToTexture(region.texture.texture(), buf, 0, 0, x0, z0, x1 - x0, z1 - z0);
			}
			region.uploadedOnce = true;
		}
		return region.uploadedOnce ? region.textureId : null;
	}

	private static void releaseFull(Minecraft mc, Region region) {
		if (region.texture != null) {
			mc.getTextureManager().release(region.textureId);
			region.texture.close();
			region.texture = null;
		}
		region.wholeDirty();
		region.uploadedOnce = false;
	}

	private static void release(Minecraft mc, Region region) {
		if (region.lodTexture != null) {
			mc.getTextureManager().release(region.lodTextureId);
			region.lodTexture.close();
			region.lodTexture = null;
		}
		if (region.texture != null) {
			mc.getTextureManager().release(region.textureId);
			region.texture.close();
			region.texture = null;
		}
	}

	/**
	 * Adds imported map colours for a region, only where nothing is mapped yet (or, to recolour, wherever the pixel
	 * is marked in {@code replace}). Merges into the loaded region if
	 * it's open for this server/world and dimension, otherwise into the file. Called from the import thread.
	 */
	public static synchronized void importRegion(String context, String dimension, int rx, int rz, int[] imported, boolean @Nullable [] replace) {
		String target = context + "|" + dimension;
		Region live = target.equals(folder) ? regions.get(key(rx, rz)) : null;
		if (live != null && live.pixels != null && !live.loading) {
			int[] pixels = live.pixels;
			for (int i = 0; i < pixels.length; i++) {
				if (pixels[i] == 0 || (replace != null && replace[i] && imported[i] != 0)) {
					pixels[i] = imported[i];
				}
			}
			live.dirty = true;
			live.wholeDirty();
			live.lodDirty = true;
			return;
		}
		Path path = file(folderFor(context, dimension), rx, rz);
		int[] pixels = read(path);
		for (int i = 0; i < pixels.length; i++) {
			if (pixels[i] == 0 || (replace != null && replace[i] && imported[i] != 0)) {
				pixels[i] = imported[i];
			}
		}
		write(path, pixels);
	}

	/** For zoomed-out views: the region, loading the full pixels only if there's no small copy yet. */
	public static Region regionForLod(int rx, int rz) {
		Region region = regions.get(key(rx, rz));
		if (region != null && region.lod != null) {
			region.lastUsed = System.currentTimeMillis();
			return region;
		}
		return region(rx, rz);
	}

	/** The small copy's texture, made from the full pixels when they change. */
	public static @Nullable Identifier lodTexture(Minecraft mc, Region region) {
		int[] pixels = region.pixels;
		long nowMs = System.currentTimeMillis();
		if ((region.lod == null || (region.lodDirty && nowMs - region.lodMadeAt > 2000)) && pixels != null && !region.loading) {
			region.lodMadeAt = nowMs;
			region.lod = shrink(pixels);
			region.lodDirty = false;
			if (region.lodTexture != null) {
				writeTexture(region.lodTexture, region.lod, LOD);
			}
		}
		int[] lod = region.lod;
		if (lod == null) {
			return null;
		}
		if (region.lodTexture == null) {
			try (NativeImage blank = new NativeImage(LOD, LOD, true)) {
				region.lodTexture = TextureResources.from2dImage(() -> "TwizKit map region (small)", blank);
			}
			region.lodTextureId = Identifier.fromNamespaceAndPath(TwizKit.ID, "map/small" + (textureCounter++));
			mc.getTextureManager().registerProvider(region.lodTextureId, new ExternalTextureProvider(region.lodTexture));
			writeTexture(region.lodTexture, lod, LOD);
		}
		return region.lodTextureId;
	}

	/** Averages 4x4 blocks into one pixel (ignoring unexplored ones). */
	private static int[] shrink(int[] pixels) {
		int[] out = new int[LOD * LOD];
		int step = REGION / LOD;
		for (int z = 0; z < LOD; z++) {
			for (int x = 0; x < LOD; x++) {
				int r = 0, g = 0, b = 0, n = 0;
				for (int dz = 0; dz < step; dz++) {
					for (int dx = 0; dx < step; dx++) {
						int c = pixels[(z * step + dz) * REGION + x * step + dx];
						if (c != 0) {
							r += c >> 16 & 255;
							g += c >> 8 & 255;
							b += c & 255;
							n++;
						}
					}
				}
				out[z * LOD + x] = n == 0 ? 0 : 0xFF000000 | (r / n) << 16 | (g / n) << 8 | (b / n);
			}
		}
		return out;
	}

	private static void writeTexture(TextureResources texture, int[] argbPixels, int size) {
		ByteBuffer buf = MemoryUtil.memAlloc(size * size * 4);
		try {
			for (int argb : argbPixels) {
				buf.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
			}
			buf.flip();
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.texture(), buf, 0, 0, 0, 0, size, size);
		} finally {
			MemoryUtil.memFree(buf);
		}
	}

	/** Region files saved for a server/world and dimension (for the import screen). */
	public static boolean hasSaved(String context, String dimension) {
		Path dir = folderFor(context, dimension);
		try (var files = Files.list(dir)) {
			return files.findAny().isPresent();
		} catch (Exception e) {
			return false;
		}
	}
}
