package com.nevin.twizkit.feature;

import com.nevin.twizkit.TwizKit;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/**
 * One-time import of Xaero's World Map data (xaero/world-map/...) into TwizKit's world map, for the server or
 * world and dimension you're in. Reads Xaero's region files (format version 8.x) and turns each block into its
 * vanilla map colour. Only fills places TwizKit hasn't mapped itself, so your own newer exploring wins.
 */
public final class XaeroImport {
	private static final Path XAERO = FabricLoader.getInstance().getGameDir().resolve("xaero").resolve("world-map");
	private static final Pattern REGION_FILE = Pattern.compile("(-?\\d+)_(-?\\d+)\\.zip");
	/** Left in the map folder after an import; the first one was before the colours were redone in 1.10.5. */
	private static final String OLD_MARKER = ".xaero-imported";
	private static final String DONE_MARKER = ".xaero-imported-2";

	/** One region's colours, and the biome of each block as a place in the names (-1 for unknown). */
	public record Decoded(int[] colors, List<String> biomes, int[] biomeAt) {
	}
	/** Per block id: [map colour id, colour, texture colour before tint, biome tint kind (1 grass, 2 foliage), from texture 1/0]. */
	private static final Map<String, int[]> COLORS = new HashMap<>();

	private static volatile String status = "";
	private static volatile long statusUntil;
	private static volatile boolean running;

	private XaeroImport() {
	}

	public static String status() {
		return running || System.currentTimeMillis() < statusUntil ? status : "";
	}

	/** Xaero folder for the server or world you're in, if there is one. */
	private static @Nullable Path serverFolder(String context) {
		List<String> names = new ArrayList<>();
		if (context.startsWith("server:")) {
			String address = context.substring(7);
			names.add("Multiplayer_" + address);
			names.add("Multiplayer_" + address.replace(':', '_'));
		} else if (context.startsWith("world:")) {
			names.add(context.substring(6));
		}
		for (String name : names) {
			Path dir = XAERO.resolve(name);
			if (Files.isDirectory(dir)) {
				return dir;
			}
		}
		return null;
	}

	/** Xaero's folder name for a dimension: "null" for the Overworld, DIM1 for the End, namespace$path otherwise. */
	private static String dimensionFolder(String dimension) {
		return switch (dimension) {
			case "minecraft:overworld" -> "null";
			case "minecraft:the_end" -> "DIM1";
			case "minecraft:the_nether" -> "DIM-1";
			default -> dimension.replace(':', '$');
		};
	}

	/** The folder of region files: the default multiworld, or the one with the most map. */
	private static @Nullable Path regionFolder(String context, String dimension) {
		Path server = serverFolder(context);
		if (server == null) {
			return null;
		}
		Path dim = server.resolve(dimensionFolder(dimension));
		if (!Files.isDirectory(dim)) {
			return null;
		}
		Path best = dim.resolve("mw$default");
		if (count(best) > 0) {
			return best;
		}
		// otherwise the folder with the most map, ignoring Xaero's cache
		try (Stream<Path> worlds = Files.list(dim)) {
			return worlds.filter(Files::isDirectory).filter(p -> !p.getFileName().toString().equals("cache"))
					.filter(p -> count(p) > 0).max((a, b) -> Long.compare(count(a), count(b))).orElse(null);
		} catch (IOException e) {
			return null;
		}
	}

	private static long count(Path dir) {
		if (!Files.isDirectory(dir)) {
			return 0;
		}
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(p -> p.getFileName().toString().endsWith(".zip")).count();
		} catch (IOException e) {
			return 0;
		}
	}

	/** Imported before, with the old colours: importing again redoes the parts not visited since. */
	public static boolean recolour() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && Files.exists(MapStore.folderFor(SlotLock.context(), Waypoints.currentDimension(mc)).resolve(OLD_MARKER));
	}

	/** Is there Xaero map data here that hasn't been imported yet? */
	public static boolean available() {
		Minecraft mc = Minecraft.getInstance();
		if (running || mc.level == null || Minimap.roofed(mc.level)) {
			return running;
		}
		String context = SlotLock.context();
		String dimension = Waypoints.currentDimension(mc);
		Path folder = regionFolder(context, dimension);
		return folder != null && !Files.exists(MapStore.folderFor(context, dimension).resolve(DONE_MARKER));
	}

	public static void start() {
		Minecraft mc = Minecraft.getInstance();
		if (running || mc.level == null) {
			return;
		}
		String context = SlotLock.context();
		String dimension = Waypoints.currentDimension(mc);
		Path source = regionFolder(context, dimension);
		if (source == null) {
			return;
		}
		running = true;
		status = "Importing Xaero map...";
		Thread thread = new Thread(() -> run(source, context, dimension), "TwizKit Xaero import");
		thread.setDaemon(true);
		thread.start();
	}

	private static void run(Path source, String context, String dimension) {
		int done = 0;
		int imported = 0;
		try {
			Path folder = MapStore.folderFor(context, dimension);
			boolean recolour = Files.exists(folder.resolve(OLD_MARKER));
			List<Path> files;
			try (Stream<Path> list = Files.list(source)) {
				files = list.filter(p -> REGION_FILE.matcher(p.getFileName().toString()).matches()).toList();
			}
			for (Path zip : files) {
				Matcher m = REGION_FILE.matcher(zip.getFileName().toString());
				m.matches();
				int rx = Integer.parseInt(m.group(1));
				int rz = Integer.parseInt(m.group(2));
				Decoded region = readRegion(zip);
				if (region != null) {
					boolean[] replace = addBiomes(folder, rx, rz, region);
					MapStore.importRegion(context, dimension, rx, rz, region.colors(), recolour ? replace : null);
					imported++;
				}
				done++;
				status = "Importing Xaero map: " + done + " / " + files.size();
			}
			if (imported > 0) {
				Path marker = folder.resolve(DONE_MARKER);
				Files.createDirectories(marker.getParent());
				Files.writeString(marker, "Imported " + imported + " regions from " + source);
				// put what's around you back on top of the imported picture
				Minecraft.getInstance().execute(Minimap::forgetChunks);
			}
			status = "Xaero map imported: " + imported + " regions";
			TwizKit.LOGGER.info("Imported {} Xaero map regions from {}", imported, source);
		} catch (Exception e) {
			status = "Xaero import failed: " + e.getMessage();
			TwizKit.LOGGER.warn("Xaero import failed", e);
		} finally {
			statusUntil = System.currentTimeMillis() + 15_000;
			running = false;
		}
	}

	/** Remembers the biomes where none is known, and returns which blocks those were (not mapped since 1.10.5). */
	private static boolean[] addBiomes(Path folder, int rx, int rz, Decoded region) {
		boolean[] unknown = new boolean[MapStore.REGION * MapStore.REGION];
		for (int z = 0; z < MapStore.REGION; z += 4) {
			for (int x = 0; x < MapStore.REGION; x += 4) {
				int wx = rx * MapStore.REGION + x, wz = rz * MapStore.REGION + z;
				if (BiomeMap.get(folder, wx, wz) != null) {
					continue;
				}
				for (int dz = 0; dz < 4; dz++) {
					java.util.Arrays.fill(unknown, (z + dz) * MapStore.REGION + x, (z + dz) * MapStore.REGION + x + 4, true);
				}
				int biome = region.biomeAt()[z * MapStore.REGION + x];
				if (biome >= 0 && biome < region.biomes().size() && region.biomes().get(biome).contains(":")) {
					BiomeMap.put(folder, wx, wz, region.biomes().get(biome));
				}
			}
		}
		return unknown;
	}

	public static int @Nullable [] readZip(Path zip) {
		Decoded region = readRegion(zip);
		return region == null ? null : region.colors();
	}

	public static @Nullable Decoded readRegion(Path zip) {
		try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(Files.newInputStream(zip)))) {
			ZipEntry entry;
			while ((entry = in.getNextEntry()) != null) {
				if (entry.getName().equals("region.xaero")) {
					return decode(in);
				}
			}
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Skipping Xaero region {}: {}", zip.getFileName(), e.toString());
		}
		return null;
	}

	// ---------------------------------------------------------------- Xaero's region format

	/**
	 * Decodes one region (512x512 blocks) into map colours. Layout: 0xFF and a version int, then groups of
	 * 4x4 chunks (a byte with x and z), each chunk either -1 or 16x16 pixels, each pixel a flags int followed by
	 * the block (from a palette or as NBT), heights, overlays (like water) and the biome.
	 */
	static @Nullable Decoded decode(InputStream raw) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
		int first = in.read();
		if (first != 255) {
			return null; // very old format without a version
		}
		int version = in.readInt();
		int minor = version & 0xFFFF;
		int major = version >> 16 & 0xFFFF;
		if (major == 2 && minor >= 5) {
			in.read();
		}
		if (minor > 8 || major > 8 || major < 4) {
			return null; // a format this importer doesn't know
		}
		List<String> palette = new ArrayList<>();
		List<String> biomes = new ArrayList<>();
		int[] colors = new int[MapStore.REGION * MapStore.REGION];
		short[] heights = new short[MapStore.REGION * MapStore.REGION];
		boolean[] water = new boolean[MapStore.REGION * MapStore.REGION];
		byte[] depth = new byte[MapStore.REGION * MapStore.REGION];
		int[] pixel = new int[8];
		int[] rgbs = new int[MapStore.REGION * MapStore.REGION];
		int[] raws = new int[MapStore.REGION * MapStore.REGION];
		byte[] kinds = new byte[MapStore.REGION * MapStore.REGION];
		int[] biomeAt = new int[MapStore.REGION * MapStore.REGION];
		java.util.Arrays.fill(biomeAt, -1);
		while (true) {
			int c = in.read();
			if (c == -1) {
				break;
			}
			int tx = c >> 4;
			int tz = c & 15;
			for (int i = 0; i < 4; i++) {
				for (int j = 0; j < 4; j++) {
					int firstParams = in.readInt();
					if (firstParams == -1) {
						continue;
					}
					for (int x = 0; x < 16; x++) {
						for (int z = 0; z < 16; z++) {
							int params = x == 0 && z == 0 ? firstParams : in.readInt();
							readPixel(in, params, minor, major, palette, biomes, pixel);
							int bx = tx * 64 + i * 16 + x;
							int bz = tz * 64 + j * 16 + z;
							if (bx < 0 || bx >= MapStore.REGION || bz < 0 || bz >= MapStore.REGION) {
								continue;
							}
							int index = bz * MapStore.REGION + bx;
							colors[index] = pixel[0];
							rgbs[index] = pixel[5];
							raws[index] = pixel[6];
							kinds[index] = (byte) pixel[7];
							heights[index] = (short) pixel[1];
							water[index] = pixel[2] == 1;
							depth[index] = (byte) Math.min(127, Math.max(0, pixel[3]));
							if (pixel[4] >= 0) {
								biomeAt[index] = pixel[4];
							}
						}
					}
					if (minor >= 4) {
						in.read();
					}
					if (minor >= 6) {
						in.readInt();
						if (minor >= 7) {
							in.read();
						}
					}
				}
			}
		}
		// biome tints (grass, foliage, water) for each biome in this region
		int[][] tints = new int[biomes.size()][];
		for (int b = 0; b < tints.length; b++) {
			tints[b] = biomeTints(biomes.get(b));
		}
		// shade: land lit from the north-west, water showing the ground under it
		int[] out = new int[colors.length];
		for (int z = 0; z < MapStore.REGION; z++) {
			for (int x = 0; x < MapStore.REGION; x++) {
				int index = z * MapStore.REGION + x;
				if (colors[index] == 0) {
					continue;
				}
				int b = biomeAt[index];
				int[] tint = b >= 0 && b < tints.length ? tints[b] : null;
				int rgb = rgbs[index];
				int kind = kinds[index] & 15;
				boolean textured = (kinds[index] >> 4) == 1;
				if (tint != null && kind == 1) {
					rgb = textured ? BlockTextureColors.multiply(raws[index], tint[0]) : MapShading.grass(tint[0]);
				} else if (tint != null && kind == 2) {
					rgb = textured ? BlockTextureColors.multiply(raws[index], tint[1]) : MapShading.foliage(tint[1]);
				}
				if (water[index]) {
					out[index] = MapShading.water(rgb, depth[index], tint == null ? -1 : tint[2]);
				} else {
					int h = heights[index];
					int north = z > 0 && colors[index - MapStore.REGION] != 0 ? heights[index - MapStore.REGION] : h;
					int west = x > 0 && colors[index - 1] != 0 ? heights[index - 1] : h;
					int northWest = x > 0 && z > 0 && colors[index - MapStore.REGION - 1] != 0 ? heights[index - MapStore.REGION - 1] : h;
					out[index] = MapShading.land(rgb, h, north, west, northWest);
				}
			}
		}
		return new Decoded(out, biomes, biomeAt);
	}

	/**
	 * Reads one pixel. Out: [0] map colour id (0 = nothing), [1] height, [2] 1 if under water, [3] water depth.
	 */
	private static void readPixel(DataInputStream in, int p, int minor, int major, List<String> palette, List<String> biomes, int[] out)
			throws IOException {
		String block;
		if ((p & 1) != 0) {
			if ((p & 0x200000) != 0) {
				block = name(NbtIo.read(in));
				palette.add(block);
			} else {
				block = palette.get(in.readInt());
			}
		} else {
			block = "minecraft:grass_block";
		}
		int height;
		if ((p & 64) != 0) {
			height = in.read();
		} else {
			int shift = minor >= 4 ? 25 : 24;
			height = (p >> 12 & 255) | ((p >> shift & 15) << 8);
			height = height << 20 >> 20;
		}
		int top = minor >= 4 && (p & 0x1000000) != 0 ? in.read() : height;
		String overlay = null;
		if ((p & 2) != 0) {
			int count = in.read();
			for (int k = 0; k < count; k++) {
				String state = readOverlay(in, minor, major, palette);
				if (overlay == null) {
					overlay = state;
				}
			}
		}
		// biome, for grass, leaf and water colours
		int biome = -1;
		if ((p & 0x100000) != 0) {
			if ((p & 0x400000) != 0) {
				biomes.add((p & 0x800000) != 0 ? Integer.toString(in.readInt()) : in.readUTF());
				biome = biomes.size() - 1;
			} else {
				biome = in.readInt();
			}
		}
		if (minor == 2 && (p & 16) != 0) {
			in.read();
		}
		boolean underWater = overlay != null && overlay.equals("minecraft:water");
		int[] look;
		if (overlay != null && !underWater && look(overlay)[0] != 0) {
			look = look(overlay);
		} else {
			// under water: keep the ground colour, the water is added when shading
			look = look(block);
			if (underWater && look[0] == 0) {
				look = look("minecraft:sand");
			}
		}
		int colorId = look[0];
		out[0] = colorId;
		out[5] = look[1];
		out[6] = look[2];
		out[7] = look[3] | look[4] << 4;
		out[1] = top;
		out[2] = underWater ? 1 : 0;
		out[3] = underWater ? Math.max(0, top - height) : 0;
		out[4] = biome;
	}

	private static String readOverlay(DataInputStream in, int minor, int major, List<String> palette) throws IOException {
		int op = in.readInt();
		String state;
		if ((op & 1) != 0) {
			if ((op & 1024) != 0) {
				state = name(NbtIo.read(in));
				palette.add(state);
			} else {
				state = palette.get(in.readInt());
			}
		} else {
			state = "minecraft:water";
		}
		if (minor < 1 && (op & 2) != 0) {
			in.readInt();
		}
		if ((op & 4) != 0) {
			in.readInt();
		}
		if (minor < 8 && (op & 8) != 0) {
			in.readInt();
		}
		return state;
	}

	private static final Map<String, int[]> TINTS = new HashMap<>();

	/** Grass, foliage and water colours of a biome by id, or null when it can't be looked up (no world open). */
	private static int @Nullable [] biomeTints(String id) {
		synchronized (TINTS) {
			if (TINTS.containsKey(id)) {
				return TINTS.get(id);
			}
			int[] tint = null;
			var level = net.minecraft.client.Minecraft.getInstance().level;
			Identifier key = Identifier.tryParse(id);
			if (level != null && key != null) {
				var biome = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
						.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, key));
				if (biome.isPresent()) {
					var b = biome.get().value();
					tint = new int[]{b.getGrassColor(0, 0), b.getFoliageColor(), b.getWaterColor()};
				}
			}
			if (level != null) {
				TINTS.put(id, tint);
			}
			return tint;
		}
	}

	private static String name(CompoundTag tag) {
		return tag.getStringOr("Name", tag.getStringOr("id", "minecraft:air"));
	}

	private static final int[] UNKNOWN_BLOCK = {0, 0, 0, 0, 0};

	/** How a block looks on the map (see {@link #COLORS}); map colour id 0 for air and unknown blocks. */
	private static int[] look(String block) {
		synchronized (COLORS) {
			// too early for textures: plain map colours, kept apart so they aren't used later
			String cacheKey = BlockTextureColors.ready() ? block : block + "#early";
			return COLORS.computeIfAbsent(cacheKey, k -> {
				String id = block;
				Identifier key = Identifier.tryParse(id);
				if (key == null || !BuiltInRegistries.BLOCK.containsKey(key)) {
					return UNKNOWN_BLOCK;
				}
				var state = BuiltInRegistries.BLOCK.getValue(key).defaultBlockState();
				MapColor map = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
				if (map == MapColor.NONE) {
					return UNKNOWN_BLOCK;
				}
				int kind = map == MapColor.GRASS ? 1 : map == MapColor.PLANT && !id.contains("birch") && !id.contains("spruce") ? 2 : 0;
				if (map != MapColor.SNOW && BlockTextureColors.enabled()) {
					var look = BlockTextureColors.look(state);
					if (look.raw() >= 0) {
						return new int[] {map.id, BlockTextureColors.plain(state), look.raw(), look.tintIndex() >= 0 ? kind : 0, 1};
					}
				}
				return new int[] {map.id, map.col, map.col, kind, 0};
			});
		}
	}
}
