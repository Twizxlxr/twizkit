package com.nevin.twizkit.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Remembers the Nether portals you go through and where each one took you, per server or world, so the
 * maps can show both ends of every link: no more guessing which portal leads where.
 */
public final class PortalMemory {
	public static final String OVERWORLD = "minecraft:overworld";
	public static final String NETHER = "minecraft:the_nether";

	public static final class Portal {
		public String dimension = OVERWORLD;
		public int x;
		public int y;
		public int z;
		/** Where going through it took you. */
		public String toDimension = NETHER;
		public int toX;
		public int toY;
		public int toZ;
		public long used;

		public String label() {
			return "Portal \u2192 " + Waypoints.dimensionName(toDimension) + " " + toX + " " + toY + " " + toZ;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(TwizKit.ID + "-portals.json");
	private static @Nullable Map<String, List<Portal>> data;
	private static @Nullable String lastDimension;
	private static @Nullable BlockPos lastPortal;
	private static long lastPortalAt;
	public static int recorded;

	private PortalMemory() {
	}

	public static boolean enabled() {
		return ConfigManager.get().minimap.portals;
	}

	private static Map<String, List<Portal>> data() {
		if (data == null) {
			data = new LinkedHashMap<>();
			if (Files.isRegularFile(FILE)) {
				try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
					Map<String, List<Portal>> loaded = GSON.fromJson(reader, new TypeToken<Map<String, List<Portal>>>() {
					}.getType());
					if (loaded != null) {
						data.putAll(loaded);
					}
				} catch (Exception e) {
					TwizKit.LOGGER.warn("Could not read {}", FILE, e);
				}
			}
		}
		return data;
	}

	private static void save() {
		try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
			GSON.toJson(data(), writer);
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Could not save {}", FILE, e);
		}
	}

	/** Portals remembered for this server or world. */
	public static List<Portal> here() {
		return data().computeIfAbsent(SlotLock.context(), k -> new ArrayList<>());
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			lastDimension = null;
			lastPortal = null;
			return;
		}
		String dimension = Waypoints.currentDimension(mc);
		BlockPos pos = mc.player.blockPosition();
		boolean inPortal = mc.level.getBlockState(pos).is(Blocks.NETHER_PORTAL) || mc.level.getBlockState(pos.above()).is(Blocks.NETHER_PORTAL);
		if (lastDimension != null && !dimension.equals(lastDimension) && lastPortal != null
				&& System.currentTimeMillis() - lastPortalAt < 10_000 && isPair(lastDimension, dimension) && enabled()) {
			// you just came through a portal: remember both ends
			link(lastDimension, lastPortal, dimension, pos);
			lastPortal = null;
		}
		if (inPortal) {
			lastPortal = pos;
			lastPortalAt = System.currentTimeMillis();
		}
		lastDimension = dimension;
	}

	private static boolean isPair(String a, String b) {
		return (a.equals(OVERWORLD) && b.equals(NETHER)) || (a.equals(NETHER) && b.equals(OVERWORLD));
	}

	/** Records that the portal at from leads to to, and the one at to back to from. */
	public static void link(String fromDim, BlockPos from, String toDim, BlockPos to) {
		put(fromDim, from, toDim, to);
		put(toDim, to, fromDim, from);
		recorded++;
		save();
	}

	private static void put(String dim, BlockPos at, String toDim, BlockPos to) {
		List<Portal> list = here();
		Portal portal = null;
		for (Portal p : list) {
			// the same portal frame (they're at most 23 wide)
			if (p.dimension.equals(dim) && Math.abs(p.x - at.getX()) <= 4 && Math.abs(p.y - at.getY()) <= 4 && Math.abs(p.z - at.getZ()) <= 4) {
				portal = p;
				break;
			}
		}
		if (portal == null) {
			portal = new Portal();
			list.add(portal);
		}
		portal.dimension = dim;
		portal.x = at.getX();
		portal.y = at.getY();
		portal.z = at.getZ();
		portal.toDimension = toDim;
		portal.toX = to.getX();
		portal.toY = to.getY();
		portal.toZ = to.getZ();
		portal.used = System.currentTimeMillis();
	}

	public static void forget(Portal portal) {
		here().remove(portal);
		save();
	}

	/**
	 * The matching spot in the other dimension (Overworld / 8 = Nether), or null outside those two. This is
	 * where a new portal would need to be to link to this one.
	 */
	public static @Nullable String otherSide(String dimension, double x, double z) {
		if (dimension.equals(OVERWORLD)) {
			return "Nether " + (int) Math.floor(x / 8) + " " + (int) Math.floor(z / 8);
		}
		if (dimension.equals(NETHER)) {
			return "Overworld " + (int) Math.floor(x * 8) + " " + (int) Math.floor(z * 8);
		}
		return null;
	}
}
