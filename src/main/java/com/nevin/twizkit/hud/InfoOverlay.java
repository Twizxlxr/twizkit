package com.nevin.twizkit.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** The info overlay lines. Each is its own movable box. */
public final class InfoOverlay {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	private static double lastX = Double.NaN;
	private static double lastZ;
	private static double speed;

	public static final List<InfoElement> ELEMENTS = List.of(
			new InfoElement("info.coordinates", "Coordinates", 0, i -> i.coordinates, InfoOverlay::coordinates, "XYZ: 128 64 -2048"),
			new InfoElement("info.other_dimension", "Nether / Overworld Coordinates", 1, i -> i.otherDimension, InfoOverlay::otherDimension, "Nether: 16 64 -256"),
			new InfoElement("info.direction", "Direction", 2, i -> i.direction, InfoOverlay::direction, "Facing: North (-Z)"),
			new InfoElement("info.fps", "FPS", 3, i -> i.fps, mc -> mc.getFps() + " FPS", "120 FPS"),
			new InfoElement("info.ping", "Ping", 4, i -> i.ping, InfoOverlay::ping, "Ping: 42 ms"),
			new InfoElement("info.biome", "Biome", 5, i -> i.biome, InfoOverlay::biome, "Biome: Plains"),
			new InfoElement("info.light", "Light Level", 6, i -> i.light, InfoOverlay::light, "Light: 7 (sky 15)"),
			new InfoElement("info.speed", "Speed", 7, i -> i.speed, mc -> String.format(Locale.ROOT, "Speed: %.1f m/s", speed), "Speed: 4.3 m/s"),
			new InfoElement("info.world_time", "In-Game Time", 8, i -> i.worldTime, InfoOverlay::worldTime, "Day 12, 14:30"),
			new InfoElement("info.clock", "Real Time", 9, i -> i.clock, mc -> LocalTime.now().format(CLOCK), "20:45"),
			new InfoElement("info.chunk", "Chunk", 10, i -> i.chunk, InfoOverlay::chunk, "Chunk: 8 -128")
	);

	private InfoOverlay() {
	}

	/** Once per tick: horizontal speed from how far you moved since the last tick. */
	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) {
			lastX = Double.NaN;
			speed = 0;
			return;
		}
		if (!Double.isNaN(lastX)) {
			double dx = player.getX() - lastX;
			double dz = player.getZ() - lastZ;
			speed = Math.sqrt(dx * dx + dz * dz) * 20.0;
		}
		lastX = player.getX();
		lastZ = player.getZ();
	}

	private static String coordinates(Minecraft mc) {
		LocalPlayer p = mc.player;
		return String.format(Locale.ROOT, "XYZ: %d %d %d", floor(p.getX()), floor(p.getY()), floor(p.getZ()));
	}

	private static String otherDimension(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (mc.level.dimension() == Level.OVERWORLD) {
			return String.format(Locale.ROOT, "Nether: %d %d %d", floor(p.getX() / 8), floor(p.getY()), floor(p.getZ() / 8));
		}
		if (mc.level.dimension() == Level.NETHER) {
			return String.format(Locale.ROOT, "Overworld: %d %d %d", floor(p.getX() * 8), floor(p.getY()), floor(p.getZ() * 8));
		}
		return null;
	}

	private static String direction(Minecraft mc) {
		Direction facing = mc.player.getDirection();
		String axis = switch (facing) {
			case NORTH -> "-Z";
			case SOUTH -> "+Z";
			case EAST -> "+X";
			case WEST -> "-X";
			default -> "";
		};
		String name = facing.getName();
		return "Facing: " + Character.toUpperCase(name.charAt(0)) + name.substring(1) + " (" + axis + ")";
	}

	private static String ping(Minecraft mc) {
		if (mc.isLocalServer() || mc.getConnection() == null) {
			return null;
		}
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? null : "Ping: " + info.getLatency() + " ms";
	}

	private static String biome(Minecraft mc) {
		return mc.level.getBiome(mc.player.blockPosition()).unwrapKey()
				.map(key -> "Biome: " + Component.translatable(key.identifier().toLanguageKey("biome")).getString())
				.orElse(null);
	}

	private static String light(Minecraft mc) {
		BlockPos pos = mc.player.blockPosition();
		return "Light: " + mc.level.getBrightness(LightLayer.BLOCK, pos) + " (sky " + mc.level.getBrightness(LightLayer.SKY, pos) + ")";
	}

	private static String worldTime(Minecraft mc) {
		long time = mc.level.getOverworldClockTime();
		long day = time / 24000L + 1;
		long ofDay = Math.floorMod(time, 24000L);
		long hours = (ofDay / 1000 + 6) % 24;
		long minutes = (ofDay % 1000) * 60 / 1000;
		return String.format(Locale.ROOT, "Day %d, %02d:%02d", day, hours, minutes);
	}

	private static String chunk(Minecraft mc) {
		var pos = mc.player.chunkPosition();
		return "Chunk: " + pos.x() + " " + pos.z();
	}

	private static int floor(double v) {
		return (int) Math.floor(v);
	}
}
