package com.nevin.twizkit.dev;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.TextFormat;
import com.nevin.twizkit.feature.Waypoints;
import com.nevin.twizkit.gui.SettingsScreen;
import com.nevin.twizkit.gui.TextFormatterScreen;
import com.nevin.twizkit.gui.WaypointListScreen;
import com.nevin.twizkit.recipes.RecipeScreen;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * "gradlew runShowcase": makes a normal world and takes clean screenshots of each feature for the
 * Modrinth gallery, into run/screenshots/showcase/. Not part of normal play.
 */
public final class ShowcaseRunner {
	private static int ticks;
	private static int stage;
	private static int stageStart;
	private static int loadingTicks;
	private static volatile net.minecraft.core.BlockPos plains;
	private static int view;

	private ShowcaseRunner() {
	}

	private static void next(int s) {
		stage = s;
		stageStart = ticks;
	}

	private static int in() {
		return ticks - stageStart;
	}

	private static void shot(Minecraft mc, String name) {
		File folder = new File(mc.gameDirectory, "screenshots/showcase");
		folder.mkdirs();
		net.minecraft.client.Screenshot.grab(folder, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> {
		});
		TwizKit.LOGGER.info("SHOWCASE shot {}", name);
	}

	private static void cmd(Minecraft mc, String command) {
		ClientPacketListener c = mc.player.connection;
		c.sendCommand(command);
	}

	private static void clearChat(Minecraft mc) {
		mc.gui.hud.getChat().clearMessages(false);
	}

	public static void tick(Minecraft mc) {
		ticks++;
		try {
			switch (stage) {
				case 0 -> {
					if (in() == 40) {
						mc.options.pauseOnLostFocus = false;
						createWorld(mc);
						next(1);
					}
				}
				case 1 -> {
					if (mc.gui.screen() instanceof LevelLoadingScreen && ++loadingTicks == 25) {
						shot(mc, "08_loading_world");
					}
					if (mc.level != null && mc.player != null && mc.gui.screen() == null) {
						if (in() > 60) {
							next(2);
						}
					} else {
						stageStart = ticks;
					}
				}
				case 2 -> setUp(mc);
				case 3 -> tour(mc);
				default -> {
				}
			}
		} catch (Throwable t) {
			TwizKit.LOGGER.error("SHOWCASE crashed", t);
			mc.stop();
		}
	}

	private static void setUp(Minecraft mc) {
		int t = in();
		if (t == 1) {
			for (String rule : List.of("send_command_feedback", "sendCommandFeedback")) {
				cmd(mc, "gamerule " + rule + " false");
			}
			cmd(mc, "gamemode creative");
			cmd(mc, "time set 2000");
			cmd(mc, "weather clear 100000");
			cmd(mc, "difficulty easy");
			cmd(mc, "item replace entity @s armor.head with minecraft:diamond_helmet");
			cmd(mc, "item replace entity @s armor.chest with minecraft:diamond_chestplate[damage=380]");
			cmd(mc, "item replace entity @s armor.legs with minecraft:diamond_leggings");
			cmd(mc, "item replace entity @s armor.feet with minecraft:diamond_boots[damage=200]");
			cmd(mc, "item replace entity @s weapon.offhand with minecraft:shield");
			cmd(mc, "item replace entity @s hotbar.0 with minecraft:diamond_sword");
			cmd(mc, "item replace entity @s hotbar.1 with minecraft:diamond_pickaxe[damage=900]");
			cmd(mc, "item replace entity @s hotbar.2 with minecraft:golden_apple 6");
			cmd(mc, "item replace entity @s hotbar.3 with minecraft:cooked_beef 24");
			cmd(mc, "item replace entity @s hotbar.4 with minecraft:torch 48");
			cmd(mc, "item replace entity @s hotbar.5 with minecraft:oak_log 32");
			cmd(mc, "item replace entity @s hotbar.6 with minecraft:ender_pearl 8");
		} else if (t == 20) {
			// find open plains so the shots aren't taken from the top of a forest
			var server = mc.getSingleplayerServer();
			net.minecraft.core.BlockPos origin = mc.player.blockPosition();
			server.execute(() -> {
				var found = server.overworld().findClosestBiome3d(b -> b.is(net.minecraft.world.level.biome.Biomes.PLAINS), origin, 6400, 32, 64);
				plains = found == null ? origin : found.getFirst();
			});
		} else if (t == 60) {
			if (plains != null) {
				cmd(mc, "tp @s " + plains.getX() + " 200 " + plains.getZ());
			}
		} else if (t == 90) {
			cmd(mc, "execute at @s positioned over motion_blocking_no_leaves run tp @s ~ ~ ~ 30 2");
			ConfigManager.get().info.biome = true;
		} else if (t == 100) {
			// face the direction with the longest open view
			var eye = mc.player.getEyePosition();
			int bestYaw = 0;
			double best = -1;
			for (int yaw = 0; yaw < 360; yaw += 30) {
				var look = net.minecraft.world.phys.Vec3.directionFromRotation(2, yaw);
				var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(96)),
						net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
				double distance = hit.getLocation().distanceTo(eye);
				if (distance > best) {
					best = distance;
					bestYaw = yaw;
				}
			}
			cmd(mc, "tp @s ~ ~ ~ " + bestYaw + " 2");
			view = bestYaw;
		} else if (t == 110) {
			cmd(mc, "gamemode survival");
			Waypoints.here().clear();
			cmd(mc, "effect give @s minecraft:hunger 4 200 true");
			cmd(mc, "damage @s 6 minecraft:generic");
			// a librarian a few blocks ahead for the look-at info, and some waypoints around
			int x = mc.player.getBlockX();
			int y = mc.player.getBlockY();
			int z = mc.player.getBlockZ();
			String[] names = {"Base", "Village", "Nether Portal", "Diamonds"};
			String[] symbols = {"H", "V", "P", "D"};
			int[] colors = {Waypoints.COLORS[6], Waypoints.COLORS[3], Waypoints.COLORS[8], Waypoints.COLORS[5]};
			int[] offsets = {-22, -6, 10, 24};
			int[] distances = {150, 170, 210, 120};
			for (int i = 0; i < 4; i++) {
				var dir = net.minecraft.world.phys.Vec3.directionFromRotation(0, view + offsets[i]);
				addWaypoint(mc, names[i], symbols[i], colors[i], x + (int) (dir.x * distances[i]), y + 3, z + (int) (dir.z * distances[i]));
			}
			ConfigManager.get().outline.mode = com.nevin.twizkit.config.ModConfig.OutlineMode.RAINBOW;
		} else if (t == 150) {
			cmd(mc, "kill @e[type=minecraft:item]");
		} else if (t == 160) {
			for (int i = 0; i < 9; i++) {
				if (mc.player.getInventory().getItem(i).is(Items.GOLDEN_APPLE)) {
					mc.player.getInventory().setSelectedSlot(i);
				}
			}
			clearChat(mc);
			next(3);
		}
	}

	private static void addWaypoint(Minecraft mc, String name, String symbol, int color, int x, int y, int z) {
		Waypoints.Waypoint w = Waypoints.create(mc);
		w.name = name;
		w.symbol = symbol;
		w.color = color;
		w.x = x;
		w.y = y;
		w.z = z;
		Waypoints.add(w);
	}

	private static void tour(Minecraft mc) {
		int t = in();
		// keep the mouse in the bottom-right corner so no tooltips show
		var mouse = (com.nevin.twizkit.mixin.MouseHandlerAccessor) mc.mouseHandler;
		mouse.twizkit$setX(mc.getWindow().getScreenWidth() - 2);
		mouse.twizkit$setY(mc.getWindow().getScreenHeight() - 2);
		switch (t) {
			case 40 -> shot(mc, "01_hud");
			case 60 -> {
				SettingsScreen.presetPage("Food");
				mc.gui.setScreen(new SettingsScreen(null));
			}
			case 90 -> shot(mc, "02_settings");
			case 100 -> {
				mc.gui.setScreen(null);
				SettingsScreen.presetSearch("sound");
				mc.gui.setScreen(new SettingsScreen(null));
			}
			case 130 -> shot(mc, "03_settings_search");
			case 140 -> {
				SettingsScreen.presetSearch("");
				mc.gui.setScreen(null);
				var chat = mc.gui.hud.getChat();
				chat.addClientSystemMessage(Component.literal("<Steve> anyone up for the end fight?"));
				chat.addClientSystemMessage(Component.literal("<Alex> give me 5 mins"));
				for (int i = 0; i < 3; i++) {
					chat.addClientSystemMessage(Component.literal("[Server] Restarting in 10 minutes!").withColor(0xFFFF5555));
				}
				chat.addClientSystemMessage(Component.literal("<Steve> found diamonds at -20 12 60"));
				var f = ConfigManager.get().formatter;
				f.gradient = true;
				f.colors = new ArrayList<>(List.of(0xFF512F, 0xF9D423));
				f.bold = true;
				f.letters = TextFormat.Letters.NORMAL;
				f.font = TextFormat.Fonts.NORMAL;
				ChatScreen chatScreen = new ChatScreen("", false);
				mc.gui.setScreen(chatScreen);
				TextFormatterScreen formatter = new TextFormatterScreen(chatScreen);
				mc.gui.setScreen(formatter);
				formatter.setText("TwizKit");
			}
			case 170 -> shot(mc, "04_text_formatter");
			case 180 -> {
				ChatScreen chatScreen = new ChatScreen("", false);
				mc.gui.setScreen(chatScreen);
			}
			case 185 -> {
				try {
					mc.gui.screen().getClass().getMethod("twizkit$openSearch", String.class).invoke(mc.gui.screen(), "steve");
				} catch (ReflectiveOperationException e) {
					TwizKit.LOGGER.error("SHOWCASE search", e);
				}
			}
			case 210 -> shot(mc, "05_chat_search");
			case 220 -> mc.gui.setScreen(new RecipeScreen(null, new ItemStack(Items.BEACON)));
			case 250 -> shot(mc, "06_recipes");
			case 260 -> mc.gui.setScreen(new InventoryScreen(mc.player));
			case 290 -> shot(mc, "07_inventory_items");
			case 300 -> mc.gui.setScreen(new WaypointListScreen(null));
			case 330 -> shot(mc, "09_waypoints");
			case 340 -> {
				mc.gui.setScreen(null);
				// look down at the ground for the rainbow block outline
				cmd(mc, "tp @s ~ ~ ~ ~ 50");
			}
			case 380 -> shot(mc, "10_outline");
			case 390 -> {
				cmd(mc, "tp @s ~ ~ ~ ~ 0");
				mc.gui.setScreen(new com.nevin.twizkit.gui.WorldMapScreen(null));
			}
			case 420 -> shot(mc, "11_world_map");
			case 430 -> {
				TwizKit.LOGGER.info("SHOWCASE DONE");
				mc.stop();
			}
			default -> {
			}
		}
	}

	private static void createWorld(Minecraft mc) throws java.io.IOException {
		Path saves = mc.gameDirectory.toPath().resolve("saves");
		if (Files.isDirectory(saves)) {
			try (Stream<Path> old = Files.list(saves)) {
				for (Path p : old.filter(p -> p.getFileName().toString().startsWith("twizkit-showcase")).toList()) {
					try (Stream<Path> walk = Files.walk(p)) {
						walk.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
					}
				}
			}
		}
		LevelSettings settings = new LevelSettings("twizkit-showcase", GameType.SURVIVAL,
				new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel("twizkit-showcase-" + System.currentTimeMillis(), settings,
				new WorldOptions(Long.getLong("twizkit.showcaseSeed", 2026L), true, false), WorldPresets::createNormalWorldDimensions, null);
	}
}
