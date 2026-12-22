package com.nevin.twizkit.feature;

import com.nevin.twizkit.TwizKit;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The biome of everywhere you've explored, one per 4x4 blocks, saved next to the map's pictures as
 * b.X.Z.gz per 512x512-block region, so the world map can name the biome under your mouse.
 */
public final class BiomeMap {
	private static final int CELLS = MapStore.REGION / 4;
	private static final int MAX_LOADED = 64;

	private static final class Region {
		final List<String> names = new ArrayList<>();
		/** Per 4x4 blocks: 0 unknown, otherwise the place in names plus one. */
		final short[] cells = new short[CELLS * CELLS];
		boolean dirty;
	}

	private static final LinkedHashMap<Path, Region> regions = new LinkedHashMap<>(16, 0.75F, true);

	private BiomeMap() {
	}

	private static Region region(Path dir, int x, int z) {
		Path path = dir.resolve("b." + Math.floorDiv(x, MapStore.REGION) + "." + Math.floorDiv(z, MapStore.REGION) + ".gz");
		Region region = regions.get(path);
		if (region == null) {
			region = read(path);
			regions.put(path, region);
			if (regions.size() > MAX_LOADED) {
				var oldest = regions.entrySet().iterator();
				var entry = oldest.next();
				if (entry.getValue().dirty) {
					write(entry.getKey(), encode(entry.getValue()));
				}
				oldest.remove();
			}
		}
		return region;
	}

	private static int cell(int x, int z) {
		return Math.floorMod(z, MapStore.REGION) / 4 * CELLS + Math.floorMod(x, MapStore.REGION) / 4;
	}

	/** Remembers the biome at a block. */
	public static synchronized void put(Path dir, int x, int z, String biome) {
		Region region = region(dir, x, z);
		int name = region.names.indexOf(biome);
		if (name < 0) {
			region.names.add(biome);
			name = region.names.size() - 1;
		}
		int cell = cell(x, z);
		if (region.cells[cell] != name + 1) {
			region.cells[cell] = (short) (name + 1);
			region.dirty = true;
		}
	}

	/** The remembered biome id at a block, or null. */
	public static synchronized @Nullable String get(Path dir, int x, int z) {
		Region region = region(dir, x, z);
		int name = region.cells[cell(x, z)] - 1;
		return name < 0 || name >= region.names.size() ? null : region.names.get(name);
	}

	/** Writes whatever changed; run on the map's file thread. */
	static void save() {
		Map<Path, byte[]> out = new LinkedHashMap<>();
		synchronized (BiomeMap.class) {
			regions.forEach((path, region) -> {
				if (region.dirty) {
					region.dirty = false;
					out.put(path, encode(region));
				}
			});
		}
		out.forEach(BiomeMap::write);
	}

	private static byte[] encode(Region region) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
			out.writeByte(1);
			out.writeShort(region.names.size());
			for (String name : region.names) {
				out.writeUTF(name);
			}
			for (short cell : region.cells) {
				out.writeShort(cell);
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return bytes.toByteArray();
	}

	private static void write(Path path, byte[] bytes) {
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			Files.write(temp, bytes);
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			TwizKit.LOGGER.warn("Could not save map biomes {}", path, e);
		}
	}

	private static Region read(Path path) {
		Region region = new Region();
		if (!Files.isRegularFile(path)) {
			return region;
		}
		try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))) {
			in.readByte();
			int names = in.readShort();
			for (int i = 0; i < names; i++) {
				region.names.add(in.readUTF());
			}
			for (int i = 0; i < region.cells.length; i++) {
				region.cells[i] = in.readShort();
			}
			return region;
		} catch (IOException e) {
			TwizKit.LOGGER.warn("Could not read map biomes {}", path, e);
			return new Region();
		}
	}

	/** Remembers a freshly mapped chunk's biomes, at the height the map shows. */
	static void putChunk(ClientLevel level, int cx, int cz) {
		Path dir = MapStore.currentDir();
		if (dir == null) {
			return;
		}
		for (int z = cz * 16 + 2; z < cz * 16 + 16; z += 4) {
			for (int x = cx * 16 + 2; x < cx * 16 + 16; x += 4) {
				String id = live(level, x, z);
				if (id != null) {
					put(dir, x, z, id);
				}
			}
		}
	}

	private static @Nullable String live(ClientLevel level, int x, int z) {
		int y = Minimap.surface(level, x, z);
		if (y == Integer.MIN_VALUE) {
			return null;
		}
		return level.getBiome(x, Math.max(y, level.getMinY()), z).unwrapKey().map(key -> key.identifier().toString()).orElse(null);
	}

	/** The biome's name at a block of the current map, from the world if it's loaded or from what's remembered. */
	public static @Nullable String nameAt(Minecraft mc, int x, int z) {
		if (mc.level == null) {
			return null;
		}
		String id = live(mc.level, x, z);
		Path dir = MapStore.currentDir();
		if (id == null && dir != null) {
			id = get(dir, x, z);
		}
		return id == null ? null : name(id);
	}

	/** The biome someone stands in. */
	public static @Nullable String nameAt(net.minecraft.world.entity.Entity entity) {
		var pos = entity.blockPosition();
		return entity.level().getBiome(pos.getX(), pos.getY(), pos.getZ()).unwrapKey().map(key -> name(key.identifier().toString())).orElse(null);
	}

	private static String name(String id) {
		Identifier key = Identifier.tryParse(id);
		if (key == null) {
			return id;
		}
		// a server's own biome may have no translation: make its id readable
		StringBuilder plain = new StringBuilder();
		for (String word : key.getPath().substring(key.getPath().lastIndexOf('/') + 1).split("_")) {
			if (!word.isEmpty()) {
				plain.append(plain.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
			}
		}
		return Component.translatableWithFallback(key.toLanguageKey("biome"), plain.toString()).getString();
	}
}
