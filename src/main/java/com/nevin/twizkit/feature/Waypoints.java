package com.nevin.twizkit.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Waypoints, saved per server or singleplayer world in config/twizkit-waypoints.json, each in a
 * dimension. Also makes a "Death" waypoint where you die.
 */
public final class Waypoints {
	public static final int[] COLORS = {
			0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF7CB342, 0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF3949AB,
			0xFF8E24AA, 0xFFD81B60, 0xFFFFFFFF, 0xFFBDBDBD, 0xFF757575, 0xFF212121, 0xFF6D4C41, 0xFF5FD3BC};
	private static final int DEATH_COLOR = 0xFFC62828;
	private static final int OLD_DEATH_COLOR = 0xFF7B1F1F;

	public static class Waypoint {
		public String name = "Waypoint";
		public String symbol = "W";
		public int color = 0xFF1E88E5;
		public int x;
		public int y;
		public int z;
		public String dimension = "minecraft:overworld";
		public boolean visible = true;
		public boolean death;
		public long created = System.currentTimeMillis();
		/** Death spots: game ticks until the dropped items despawn (they only age while you're near), -1 when not tracked. */
		public int itemTicks = -1;

		/** The name, with the item despawn countdown on death spots. */
		public String displayName() {
			if (!death || itemTicks < 0) {
				return name;
			}
			if (itemTicks == 0) {
				return name + " \u00b7 items gone";
			}
			int seconds = (itemTicks + 19) / 20;
			return name + " \u00b7 items " + seconds / 60 + ":" + String.format("%02d", seconds % 60);
		}

		public String symbolOrInitial() {
			String s = symbol == null || symbol.isBlank() ? (name == null || name.isBlank() ? "?" : name.substring(0, 1)) : symbol;
			return s.length() > 2 ? s.substring(0, 2) : s;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(TwizKit.ID + "-waypoints.json");
	private static Map<String, List<Waypoint>> data;
	private static boolean wasDead;
	/** Filled slots and XP level a moment before dying (the inventory is emptied as you die). */
	private static int lastStacks;
	private static int saveIn;

	private Waypoints() {
	}

	private static Map<String, List<Waypoint>> data() {
		if (data == null) {
			com.nevin.twizkit.config.ConfigManager.migrateOldFile(FILE, "mymod-waypoints.json");
			data = new LinkedHashMap<>();
			if (Files.isRegularFile(FILE)) {
				try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
					Map<String, List<Waypoint>> loaded = GSON.fromJson(reader, new TypeToken<LinkedHashMap<String, List<Waypoint>>>() {
					}.getType());
					if (loaded != null) {
						data.putAll(loaded);
					}
				} catch (Exception e) {
					TwizKit.LOGGER.error("Could not read {}", FILE, e);
				}
			}
		}
		return data;
	}

	public static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Path tmp = FILE.resolveSibling(TwizKit.ID + "-waypoints.json.tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(data(), writer);
			}
			Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			TwizKit.LOGGER.error("Could not save {}", FILE, e);
		}
	}

	/** All waypoints for the server or world you are in, every dimension. */
	public static List<Waypoint> here() {
		return data().computeIfAbsent(SlotLock.context(), k -> new ArrayList<>());
	}

	public static String currentDimension(Minecraft mc) {
		return mc.level == null ? "" : mc.level.dimension().identifier().toString();
	}

	public static String dimensionName(String id) {
		return switch (id) {
			case "minecraft:overworld" -> "Overworld";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "End";
			default -> id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
		};
	}

	public static Waypoint create(Minecraft mc) {
		Waypoint w = new Waypoint();
		BlockPos pos = mc.player.blockPosition();
		w.x = pos.getX();
		w.y = pos.getY();
		w.z = pos.getZ();
		w.dimension = currentDimension(mc);
		w.name = "Waypoint " + (here().size() + 1);
		w.symbol = "W";
		w.color = COLORS[here().size() % 10];
		return w;
	}

	public static void add(Waypoint w) {
		here().add(w);
		save();
	}

	public static void remove(Waypoint w) {
		here().remove(w);
		save();
	}

	// ---------------------------------------------------------------- deaths

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) {
			wasDead = false;
			return;
		}
		boolean dead = player.isDeadOrDying();
		if (dead && !wasDead) {
			onDeath(mc, player);
		}
		if (!dead && wasDead && !player.getInventory().isEmpty()) {
			// respawned with your things: keep inventory is on, nothing to pick up
			for (Waypoint w : here()) {
				if (w.death && w.itemTicks > 0 && System.currentTimeMillis() - w.created < 60_000) {
					w.itemTicks = -1;
				}
			}
		}
		wasDead = dead;
		if (!dead) {
			int stacks = 0;
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				if (!player.getInventory().getItem(i).isEmpty()) {
					stacks++;
				}
			}
			lastStacks = stacks;
		}
		// dropped items only age while their chunk is simulated, so count down only while you're near
		if (mc.level != null) {
			String dimension = currentDimension(mc);
			int sim = Math.max(2, mc.level.getServerSimulationDistance());
			boolean changed = false;
			for (Waypoint w : here()) {
				if (w.death && w.itemTicks > 0 && w.dimension.equals(dimension)
						&& Math.abs((w.x >> 4) - player.chunkPosition().x()) <= sim && Math.abs((w.z >> 4) - player.chunkPosition().z()) <= sim) {
					w.itemTicks--;
					changed = true;
				}
			}
			if (changed && --saveIn <= 0) {
				saveIn = 200;
				save();
			}
		}
	}

	private static void onDeath(Minecraft mc, LocalPlayer player) {
		ModConfig.WaypointSettings c = ConfigManager.get().waypoints;
		BlockPos pos = player.blockPosition();
		String dimension = currentDimension(mc);
		if (c.deathWaypoints) {
			List<Waypoint> list = here();
			List<Waypoint> deaths = list.stream().filter(w -> w.death).sorted((a, b) -> Long.compare(b.created, a.created)).toList();
			for (int i = 0; i < deaths.size(); i++) {
				Waypoint old = deaths.get(i);
				if (i + 1 >= c.deathsToKeep) {
					list.remove(old);
				} else {
					old.name = "Old Death";
					old.color = OLD_DEATH_COLOR;
				}
			}
			Waypoint w = new Waypoint();
			w.name = "Death";
			w.symbol = "\u2620";
			w.color = DEATH_COLOR;
			w.x = pos.getX();
			w.y = pos.getY();
			w.z = pos.getZ();
			w.dimension = dimension;
			w.death = true;
			// items on the ground despawn after 5 minutes of being near them
			w.itemTicks = lastStacks > 0 ? 6000 : -1;
			list.add(w);
			save();
		}
		if (c.deathChatMessage) {
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("You died at ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()).withStyle(ChatFormatting.RED))
					.append(Component.literal(" (" + dimensionName(dimension) + ")").withStyle(ChatFormatting.GRAY))
					.append(Component.literal(lastStacks > 0
							? ". Your " + lastStacks + (lastStacks == 1 ? " stack" : " stacks") + " of items despawn after 5 minutes near them (unless keep inventory is on)."
							: ".").withStyle(ChatFormatting.GRAY)));
		}
	}
}
