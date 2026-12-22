package com.nevin.twizkit.dev;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.feature.DurabilityWatch;
import com.nevin.twizkit.gui.ScreenSelfTest;
import com.nevin.twizkit.gui.SettingsScreen;
import com.nevin.twizkit.hud.HudEditorScreen;
import com.nevin.twizkit.recipes.RecipeIndex;
import com.nevin.twizkit.recipes.RecipeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Test runs only ("gradlew runAudit"): applies every hook, runs the screen tests, then makes a
 * throwaway flat world and checks the in-world features for real before quitting.
 */
public final class AuditRunner {
	private static int ticks;
	private static int stage;
	private static int stageStart;
	private static List<ItemStack> recipeItems;
	private static int recipeItem;

	private AuditRunner() {
	}

	private static void next(int newStage) {
		stage = newStage;
		stageStart = ticks;
	}

	private static int inStage() {
		return ticks - stageStart;
	}

	public static void tick(Minecraft mc) {
		ticks++;
		try {
			switch (stage) {
				case 0 -> {
					org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
					var broken = com.nevin.twizkit.hooks.HookGuard.brokenAfterFullLoad();
					if (broken.isEmpty()) {
						TwizKit.LOGGER.info("AUDIT PASSED: all hooks applied");
					} else {
						broken.forEach((key, reason) -> TwizKit.LOGGER.error("AUDIT HOOK BROKEN {} ({}): {}", key, com.nevin.twizkit.hooks.Hooks.label(key), reason));
						TwizKit.LOGGER.error("AUDIT FAILED: {} hooks did not attach", broken.size());
					}
					mc.options.pauseOnLostFocus = false;
					ScreenSelfTest.run();
					xaeroSample(mc);
					restartPhrases();
					mc.gui.setScreen(new HudEditorScreen(null));
					next(1);
				}
				case 1 -> {
					if (inStage() == 20) {
						shot(mc, "startup_screen");
					}
					if (inStage() == 30) {
						mc.gui.setScreen(new SettingsScreen(null));
					} else if (inStage() == 60) {
						createWorld(mc);
						next(2);
					}
				}
				case 2 -> {
					// wait for the world to load
					if (mc.level != null && mc.player != null && mc.gui.screen() == null) {
						if (inStage() > 20) {
							next(3);
						}
					} else {
						stageStart = ticks;
						if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.LevelLoadingScreen && ++loadingTicks == 15) {
							shot(mc, "loading_world");
						}
						if (ticks > 2400) {
							TwizKit.LOGGER.error("SELFTEST world did not load -> FAIL");
							mc.stop();
						}
					}
				}
				case 3 -> {
					recipes(mc);
					spriteCheck(mc);
					mc.player.connection.sendCommand("give @s minecraft:diamond_sword");
					mc.player.connection.sendCommand("give @s minecraft:diamond_pickaxe[damage=1555]");
					mc.player.connection.sendCommand("gamemode survival");
					next(4);
				}
				case 4 -> {
					if (inStage() == 20) {
						slotLockAndDurability(mc);
					} else if (inStage() == 40) {
						mc.gui.setScreen(new InventoryScreen(mc.player));
					} else if (inStage() == 70) {
						shot(mc, "inventory_list");
					} else if (inStage() == 80) {
						recipeItem = 0;
						next(5);
					}
				}
				case 5 -> {
					// show every test recipe screen for a moment so each layout is drawn
					if (inStage() % 15 == 12 && recipeItem > 0) {
						shot(mc, "recipe_" + recipeItem);
					}
					if (inStage() % 15 == 0) {
						if (recipeItem >= recipeItems.size()) {
							mc.gui.setScreen(null);
							scene = 0;
							next(10);
						} else {
							mc.gui.setScreen(new RecipeScreen(null, recipeItems.get(recipeItem++)));
						}
					}
				}
				case 6 -> {
					if (inStage() == 5) {
						TwizKit.LOGGER.info("AUDIT SCREENS DRAWN");
						mc.stop();
					}
				}
				case 10 -> lookAtScenes(mc);
				case 7 -> {
					// the last screens: a message screen, then "Connecting" to an address that never answers
					if (inStage() == 5) {
						mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("Test finished"));
					} else if (inStage() == 20) {
						long kept = ((com.nevin.twizkit.feature.ChatAccess) mc.gui.hud.getChat()).twizkit$messages().stream()
								.filter(m -> m.content().getString().contains("hello world")).count();
						TwizKit.LOGGER.info("SELFTEST chat kept after leaving: {} -> {}", kept, kept == 1 ? "PASS" : "FAIL");
					} else if (inStage() == 30) {
						mc.gui.setScreen(new net.minecraft.client.gui.screens.GenericMessageScreen(net.minecraft.network.chat.Component.literal("Saving world")));
					} else if (inStage() == 50) {
						shot(mc, "saving");
					} else if (inStage() == 60) {
						mc.gui.setScreen(com.nevin.twizkit.mixin.ConnectScreenAccessor.twizkit$create(new net.minecraft.client.gui.screens.TitleScreen(), net.minecraft.network.chat.Component.literal("Test")));
					} else if (inStage() == 100) {
						shot(mc, "connecting");
					} else if (inStage() == 105) {
						TwizKit.LOGGER.info("AUDIT SCREENS DRAWN");
						mc.stop();
					}
				}
				default -> {
				}
			}
		} catch (Throwable t) {
			TwizKit.LOGGER.error("SELFTEST stage {} crashed -> FAIL", stage, t);
			mc.stop();
		}
	}

	/** Saves a screenshot to run/screenshots/audit/ for checking layouts by eye. */
	private static void shot(Minecraft mc, String name) {
		java.io.File folder = new java.io.File(mc.gameDirectory, "screenshots/audit");
		folder.mkdirs();
		net.minecraft.client.Screenshot.grab(folder, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> {
		});
	}

	/** Every mod sprite must be in the GUI atlas (a missing one shows as a purple-black checker). */
	private static void spriteCheck(Minecraft mc) {
		var atlas = mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.GUI);
		StringBuilder report = new StringBuilder();
		boolean ok = true;
		for (String name : List.of("minecraft:hud/crosshair", "hud/target_crosshair", "hud/warning", "hud/lock")) {
			var id = name.contains(":") ? net.minecraft.resources.Identifier.parse(name) : net.minecraft.resources.Identifier.fromNamespaceAndPath(TwizKit.ID, name);
			var sprite = atlas.getSprite(id);
			boolean missing = sprite.contents().name().getPath().contains("missing");
			ok &= !missing;
			report.append(name).append(missing ? "=MISSING " : "=ok ");
		}
		TwizKit.LOGGER.info("SELFTEST sprites {}-> {}", report, ok ? "PASS" : "FAIL");
	}

	private static int scene;
	private static int baseX;
	private static int baseY;
	private static int baseZ;

	/** Look-at panel: build a small scene in front of the player, look at it, screenshot it. */
	private static void lookAtScenes(Minecraft mc) {
		var c = mc.player.connection;
		if (scene == 0 && inStage() == 1) {
			baseX = mc.player.blockPosition().getX();
			baseY = mc.player.blockPosition().getY();
			baseZ = mc.player.blockPosition().getZ();
		}
		int t = inStage() - 1;
		int sceneTick = t % 40;
		scene = t / 40;
		String x = Integer.toString(baseX);
		String y0 = Integer.toString(baseY - 1);
		String y = Integer.toString(baseY);
		String y1 = Integer.toString(baseY + 1);
		String z2 = Integer.toString(baseZ + 2);
		String z3 = Integer.toString(baseZ + 3);
		if (sceneTick == 0) {
			c.sendCommand("kill @e[type=!player]");
			c.sendCommand("fill " + (baseX - 2) + " " + y + " " + (baseZ + 1) + " " + (baseX + 2) + " " + (baseY + 3) + " " + (baseZ + 5) + " air");
			c.sendCommand("fill " + (baseX - 2) + " " + y0 + " " + (baseZ + 1) + " " + (baseX + 2) + " " + y0 + " " + (baseZ + 5) + " stone");
			String pitch = "0";
			switch (scene) {
				case 0 -> c.sendCommand("setblock " + x + " " + y1 + " " + z2 + " minecraft:iron_ore");
				case 1 -> c.sendCommand("setblock " + x + " " + y1 + " " + z2 + " minecraft:beehive[honey_level=3]");
				case 2 -> {
					c.sendCommand("setblock " + x + " " + y0 + " " + z2 + " minecraft:farmland");
					c.sendCommand("setblock " + x + " " + y + " " + z2 + " minecraft:wheat[age=7]");
					pitch = "30";
				}
				case 3 -> c.sendCommand("summon minecraft:villager " + (baseX + 0.5) + " " + y + " " + (baseZ + 2.5) + " {NoAI:1b,VillagerData:{profession:\"minecraft:librarian\",level:3,type:\"minecraft:plains\"}}");
				case 4 -> {
					c.sendCommand("summon minecraft:horse " + (baseX + 0.5) + " " + y + " " + (baseZ + 3.5) + " {NoAI:1b,Tame:1b}");
					pitch = "8";
				}
				case 5 -> {
					ConfigManager.get().lookAt.fluids = true;
					c.sendCommand("setblock " + x + " " + y1 + " " + z2 + " minecraft:water");
				}
				case 6 -> {
					ConfigManager.get().lookAt.fluids = false;
					ConfigManager.get().outline.mode = com.nevin.twizkit.config.ModConfig.OutlineMode.COLOR;
					c.sendCommand("setblock " + x + " " + y1 + " " + z2 + " minecraft:gold_block");
				}
				case 7 -> {
					ConfigManager.get().outline.mode = com.nevin.twizkit.config.ModConfig.OutlineMode.VERSATILE;
					c.sendCommand("setblock " + x + " " + y1 + " " + z2 + " minecraft:obsidian");
				}
				case 8 -> {
					c.sendCommand("give @s minecraft:bread 3");
					ConfigManager.get().outline.mode = com.nevin.twizkit.config.ModConfig.OutlineMode.RAINBOW;
					com.nevin.twizkit.feature.Waypoints.here().clear();
					var home = com.nevin.twizkit.feature.Waypoints.create(mc);
					home.name = "Base"; home.symbol = "B"; home.x = baseX; home.y = baseY; home.z = baseZ + 14;
					com.nevin.twizkit.feature.Waypoints.add(home);
					var mine = com.nevin.twizkit.feature.Waypoints.create(mc);
					mine.name = "Mine"; mine.symbol = "M"; mine.color = 0xFFFDD835; mine.x = baseX + 8; mine.y = baseY; mine.z = baseZ + 30;
					com.nevin.twizkit.feature.Waypoints.add(mine);
					// two more in almost the same direction as Mine, to check that overlapping markers stack
					var farm = com.nevin.twizkit.feature.Waypoints.create(mc);
					farm.name = "Farm"; farm.symbol = "F"; farm.color = 0xFF43A047; farm.x = baseX + 16; farm.y = baseY; farm.z = baseZ + 60;
					com.nevin.twizkit.feature.Waypoints.add(farm);
					var portal = com.nevin.twizkit.feature.Waypoints.create(mc);
					portal.name = "Portal"; portal.symbol = "P"; portal.color = 0xFF8E24AA; portal.x = baseX + 25; portal.y = baseY; portal.z = baseZ + 92;
					com.nevin.twizkit.feature.Waypoints.add(portal);
				}
				case 9 -> c.sendCommand("kill @s");
				case 10 -> {
					long deaths = com.nevin.twizkit.feature.Waypoints.here().stream().filter(w -> w.death).count();
					TwizKit.LOGGER.info("SELFTEST death waypoint count={} -> {}", deaths, deaths == 1 ? "PASS" : "FAIL");
					var death = com.nevin.twizkit.feature.Waypoints.here().stream().filter(w -> w.death).findFirst().orElse(null);
					String label = death == null ? "none" : death.displayName();
					TwizKit.LOGGER.info("SELFTEST death item countdown: \"{}\" -> {}", label, label.contains("items 4:") || label.contains("items 5:") ? "PASS" : "FAIL");
					if (mc.player.isDeadOrDying()) {
						mc.player.respawn();
					}
				}
				case 11 -> mc.gui.setScreen(new com.nevin.twizkit.gui.WaypointListScreen(null));
				case 13 -> mc.gui.setScreen(new com.nevin.twizkit.gui.WaypointEditScreen(null, com.nevin.twizkit.feature.Waypoints.create(mc), true));
				case 14 -> {
					mc.gui.setScreen(null);
					ConfigManager.get().screenshots.autoCopy = false; // do not touch the real clipboard in tests
					net.minecraft.client.Screenshot.grab(mc, false);
				}
				case 15 -> {
					mc.gui.setScreen(new com.nevin.twizkit.gui.ScreenshotGalleryScreen(null));
					try {
						var first = com.nevin.twizkit.feature.Screenshots.list().getFirst();
						var crop = com.nevin.twizkit.feature.Screenshots.saveCrop(first, 100, 50, 200, 120);
						try (var in = java.nio.file.Files.newInputStream(crop); var img = com.mojang.blaze3d.platform.NativeImage.read(in)) {
							TwizKit.LOGGER.info("SELFTEST crop {} is {}x{} -> {}", crop.getFileName(), img.getWidth(), img.getHeight(),
									img.getWidth() == 200 && img.getHeight() == 120 ? "PASS" : "FAIL");
						}
						java.nio.file.Files.delete(crop);
					} catch (Exception e) {
						TwizKit.LOGGER.error("SELFTEST crop crashed -> FAIL", e);
					}
				}
				case 16 -> mc.gui.setScreen(new com.nevin.twizkit.gui.ScreenshotViewerScreen(null, com.nevin.twizkit.feature.Screenshots.list(), 0));
				case 17 -> {
					mc.gui.setScreen(null);
					c.sendCommand("difficulty easy");
					c.sendCommand("effect give @s minecraft:hunger 3 255");
					c.sendCommand("damage @s 7");
					c.sendCommand("give @s minecraft:golden_apple 2");
				}
				case 18 -> {
					for (int i = 0; i < 9; i++) {
						if (mc.player.getInventory().getItem(i).is(Items.GOLDEN_APPLE)) {
							mc.player.getInventory().setSelectedSlot(i);
						}
					}
					var fd = mc.player.getFoodData();
					TwizKit.LOGGER.info("SELFTEST food state hunger={} saturation={} health={} holdingBread={}", fd.getFoodLevel(), fd.getSaturationLevel(),
							mc.player.getHealth(), mc.player.getMainHandItem().is(Items.GOLDEN_APPLE));
				}
				case 19 -> {
					var servers = new net.minecraft.client.multiplayer.ServerList(mc);
					servers.load();
					if (servers.get(TEST_SERVER) == null) {
						servers.add(new net.minecraft.client.multiplayer.ServerData("TwizKit Test Server", TEST_SERVER, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
						servers.save();
					}
					mc.gui.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(null));
				}
				case 20, 21, 24, 25, 28, 29, 30, 33, 34, 35 -> {
				}
				case 22 -> TwizKit.LOGGER.info("SELFTEST server list while offline: {} rechecks={} -> {}", serverState(mc), com.nevin.twizkit.feature.ServerStatusWatch.rechecks,
						com.nevin.twizkit.feature.ServerStatusWatch.rechecks > 0 && com.nevin.twizkit.feature.ServerStatusWatch.lastAnnounced == null && "UNREACHABLE".equals(serverState(mc)) ? "PASS" : "FAIL");
				// the server comes up while the list stays open: only the quiet re-check can notice
				case 23 -> mc.getSingleplayerServer().publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, false, 25599);
				case 26 -> TwizKit.LOGGER.info("SELFTEST server online alert: {} state={} -> {}", com.nevin.twizkit.feature.ServerStatusWatch.lastAnnounced, serverState(mc),
						com.nevin.twizkit.feature.ServerStatusWatch.lastAnnounced != null && "SUCCESSFUL".equals(serverState(mc)) ? "PASS" : "FAIL");
				case 27 -> mc.getSingleplayerServer().unpublishServer();
				case 31 -> TwizKit.LOGGER.info("SELFTEST server went offline: state={} -> {}", serverState(mc), "UNREACHABLE".equals(serverState(mc)) ? "PASS" : "FAIL");
				case 32 -> {
					mc.gui.setScreen(null);
					mc.reloadResourcePacks();
				}
				case 36 -> {
					mc.gui.setScreen(null);
					var chat = mc.gui.hud.getChat();
					for (int i = 0; i < 3; i++) {
						chat.addClientSystemMessage(net.minecraft.network.chat.Component.literal("hello world"));
					}
					chat.addClientSystemMessage(net.minecraft.network.chat.Component.literal("Twizxlxr: diamonds at 100 64 -20"));
					var messages = ((com.nevin.twizkit.feature.ChatAccess) chat).twizkit$messages();
					long hellos = messages.stream().filter(m -> m.content().getString().contains("hello world")).count();
					String stacked = messages.get(1).content().getString();
					TwizKit.LOGGER.info("SELFTEST chat stack and time: hellos={} line=\"{}\" -> {}", hellos, stacked,
							hellos == 1 && stacked.endsWith("hello world (x3)") && stacked.matches("\\[\\d{2}:\\d{2}\\] .*") ? "PASS" : "FAIL");
					mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
				}
				case 37 -> {
					try {
						mc.gui.screen().getClass().getMethod("twizkit$openSearch", String.class).invoke(mc.gui.screen(), "diamonds");
					} catch (ReflectiveOperationException e) {
						TwizKit.LOGGER.error("SELFTEST chat search box -> FAIL", e);
					}
					int lines = ((com.nevin.twizkit.feature.ChatAccess) mc.gui.hud.getChat()).twizkit$visibleLines();
					TwizKit.LOGGER.info("SELFTEST chat search: visible lines={} -> {}", lines, lines == 1 ? "PASS" : "FAIL");
				}
				case 38 -> {
					int h = mc.getWindow().getGuiScaledHeight();
					var message = ((com.nevin.twizkit.feature.ChatAccess) mc.gui.hud.getChat()).twizkit$messageAt(10, h - 44);
					String copied = message == null ? "nothing" : com.nevin.twizkit.feature.ChatTweaks.original(message).getString();
					TwizKit.LOGGER.info("SELFTEST chat copy finds: \"{}\" -> {}", copied, copied.equals("Twizxlxr: diamonds at 100 64 -20") ? "PASS" : "FAIL");
				}
				case 39 -> {
					var f = ConfigManager.get().formatter;
					f.letters = com.nevin.twizkit.feature.TextFormat.Letters.NORMAL;
					f.font = com.nevin.twizkit.feature.TextFormat.Fonts.NORMAL;
					f.gradient = true;
					f.colors = new java.util.ArrayList<>(java.util.List.of(0x00FFCC, 0x3D7BFF));
					f.bold = true;
					var formatter = new com.nevin.twizkit.gui.TextFormatterScreen(mc.gui.screen());
					mc.gui.setScreen(formatter);
					formatter.setText("Twizxlxr");
					TwizKit.LOGGER.info("SELFTEST formatter tags: {} -> {}", formatter.tags(),
							formatter.tags().equals("<bold><gradient:#00FFCC:#3D7BFF>Twizxlxr</gradient></bold>") ? "PASS" : "FAIL");
				}
				case 40 -> {
					if (mc.gui.screen() instanceof com.nevin.twizkit.gui.TextFormatterScreen formatter) {
						String tags = formatter.tags();
						formatter.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0, false));
						String input = mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen chatScreen
								? ((com.nevin.twizkit.mixin.ChatScreenAccessor) chatScreen).twizkit$input().getValue() : "no chat";
						TwizKit.LOGGER.info("SELFTEST formatter insert: \"{}\" -> {}", input, input.equals(tags) ? "PASS" : "FAIL");
					}
					ConfigManager.get().formatter.bold = false;
				}
				case 42 -> {
					SettingsScreen.presetSearch("");
					SettingsScreen.presetPage("Visuals");
					mc.gui.setScreen(new SettingsScreen(null));
				}
				case 43 -> {
					SettingsScreen.presetSearch("");
					SettingsScreen.presetPage("Map");
					mc.gui.setScreen(new SettingsScreen(null));
				}
				case 44 -> {
					mc.gui.setScreen(null);
					String chest = (baseX + 4) + " " + baseY + " " + (baseZ + 2);
					c.sendCommand("setblock " + chest + " minecraft:chest");
					c.sendCommand("item replace block " + chest + " container.0 with minecraft:diamond 18");
					c.sendCommand("item replace block " + chest + " container.1 with minecraft:shulker_box[container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}}]]");
					c.sendCommand("item replace block " + chest + " container.2 with minecraft:iron_ingot 40");
					c.sendCommand("tp @s " + (baseX + 2.5) + " " + baseY + " " + (baseZ + 2.5) + " -90 20");
				}
				case 45 -> {
					// open it the way a player does
					net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(baseX + 4, baseY, baseZ + 2);
					mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
							new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
				}
				case 46 -> {
					String open = mc.gui.screen() == null ? "nothing" : mc.gui.screen().getClass().getSimpleName();
					mc.player.closeContainer();
					var found = com.nevin.twizkit.feature.ChestMemory.search("diamond");
					int total = found.stream().mapToInt(com.nevin.twizkit.feature.ChestMemory.Result::total).sum();
					TwizKit.LOGGER.info("SELFTEST chest memory: opened {} diamonds found={} -> {}", open, total, total == 23 ? "PASS" : "FAIL");
					var search = new com.nevin.twizkit.gui.ChestSearchScreen(null);
					mc.gui.setScreen(search);
					search.setQuery("diamond");
				}
				case 47 -> {
					mc.gui.setScreen(null);
					c.sendCommand("tp @s " + (baseX + 0.5) + " " + baseY + " " + (baseZ - 8.5) + " 0 10");
				}
				case 48 -> {
					var found = com.nevin.twizkit.feature.ChestMemory.search("iron");
					if (!found.isEmpty()) {
						com.nevin.twizkit.feature.ChestMemory.show(found.getFirst().locations().getFirst().container(), found.getFirst().name());
					}
					mc.gui.hud.getChat().addServerSystemMessage(net.minecraft.network.chat.Component.literal("[Server] Restarting in 5 minutes!"));
					long left = com.nevin.twizkit.feature.RestartCountdown.secondsLeft();
					TwizKit.LOGGER.info("SELFTEST restart countdown: {}s -> {}", left, left > 290 && left <= 300 ? "PASS" : "FAIL");
				}
				case 49 -> {
					System.setProperty("twizkit.awayTest", "true");
					c.sendCommand("damage @s 2 minecraft:generic");
					mc.gui.hud.getChat().addPlayerMessage(net.minecraft.network.chat.Component.literal("<Steve> hey " + mc.getUser().getName() + " come here"), null, null);
				}
				case 50 -> {
					int alerts = com.nevin.twizkit.feature.AwayAlerts.testCount;
					System.clearProperty("twizkit.awayTest");
					TwizKit.LOGGER.info("SELFTEST tabbed-out alerts: {} -> {}", alerts, alerts >= 2 ? "PASS" : "FAIL");
				}
				case 51 -> {
					com.nevin.twizkit.feature.MapPerf.reset();
					// extra keys: Delete as a second Drop key
					var drop = mc.options.keyDrop;
					var del = com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_DELETE);
					com.nevin.twizkit.feature.ExtraKeys.set(drop, 0, del);
					while (drop.consumeClick()) {
					}
					net.minecraft.client.KeyMapping.click(del);
					boolean clicked = drop.consumeClick();
					net.minecraft.client.KeyMapping.set(del, true);
					boolean down = drop.isDown();
					net.minecraft.client.KeyMapping.set(del, false);
					boolean matches = drop.matches(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_DELETE, 0, 0, false));
					boolean mainStill = drop.matches(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_Q, 0, 0, false));
					while (drop.consumeClick()) {
					}
					TwizKit.LOGGER.info("SELFTEST extra keys: click={} down={} matches={} main={} -> {}", clicked, down, matches, mainStill,
							clicked && down && matches && mainStill ? "PASS" : "FAIL");
					mc.gui.setScreen(new com.nevin.twizkit.gui.ExtraKeysScreen(null));
				}
				case 52 -> {
					com.nevin.twizkit.feature.ExtraKeys.set(mc.options.keyDrop, 0, com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
					mc.gui.setScreen(null);
					// a patch of thin snow for the minimap
					c.sendCommand("fill " + (baseX - 6) + " " + baseY + " " + (baseZ - 14) + " " + (baseX + 6) + " " + baseY + " " + (baseZ - 4) + " minecraft:snow replace air");
				}
				case 53 -> {
					// give the minimap time to redraw the snowy chunks
					com.nevin.twizkit.feature.Minimap.forgetChunks();
					ConfigManager.get().minimap.marker = com.nevin.twizkit.config.ModConfig.MarkerStyle.PLUS;
					ConfigManager.get().minimap.markerSize = 7;
					// a pretend player 12 blocks north, for the faces on the minimap
					var friend = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Steve"));
					friend.snapTo(mc.player.getX(), mc.player.getY(), mc.player.getZ() - 12, 0, 0);
					friend.setId(987654);
					mc.level.addEntity(friend);
					TwizKit.LOGGER.info("SELFTEST minimap players: {} other player(s) -> {}", mc.level.players().size() - 1, mc.level.players().size() >= 2 ? "PASS" : "FAIL");
					// decode the Xaero sample again with a world open, for biome colours
					xaeroSample(mc);
				}
				case 54 -> {
					int sx = baseX, sz = baseZ - 9;
					int top = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sx, sz) - 1;
					var p = new net.minecraft.core.BlockPos(sx, top, sz);
					int trail = 0;
					for (double[] point : com.nevin.twizkit.feature.Trail.here(mc)) {
						if (!Double.isNaN(point[0])) {
							trail++;
						}
					}
					TwizKit.LOGGER.info("SELFTEST trail: {} points -> {}", trail, trail >= 3 ? "PASS" : "FAIL");
					TwizKit.LOGGER.info("PERF {}", com.nevin.twizkit.feature.MapPerf.summary());
					shulkerAndBiomeTests(mc);
					int colour = com.nevin.twizkit.feature.Minimap.debugColorAt(sx, sz);
					ConfigManager.get().minimap.marker = com.nevin.twizkit.config.ModConfig.MarkerStyle.ARROW;
					ConfigManager.get().minimap.markerSize = 7;
					TwizKit.LOGGER.info("SELFTEST minimap snow: {} on {} shows #{} -> {}", mc.level.getBlockState(p.above()).getBlock().getName().getString(),
							mc.level.getBlockState(p).getBlock().getName().getString(), Integer.toHexString(colour & 0xFFFFFF), (colour & 0xFF) >= 0xF0 ? "PASS" : "FAIL");
				}
				case 41 -> {
					var f = new com.nevin.twizkit.config.ModConfig.FormatterSettings();
					f.gradient = false;
					f.solidColor = 0xFFFFFF;
					f.font = com.nevin.twizkit.feature.TextFormat.Fonts.UNIFORM;
					f.letters = com.nevin.twizkit.feature.TextFormat.Letters.BOLD;
					String tags = com.nevin.twizkit.feature.TextFormat.toTags("Ab1", f);
					TwizKit.LOGGER.info("SELFTEST formatter font and letters: {} -> {}", tags,
							tags.equals("<font:minecraft:uniform><color:#FFFFFF>\uD835\uDC00\uD835\uDC1B\uD835\uDFCF</color></font>") ? "PASS" : "FAIL");
					mc.gui.setScreen(new FontSampleScreen());
				}
				case 12 -> {
					com.nevin.twizkit.gui.SettingsScreen.presetSearch("creeper");
					mc.gui.setScreen(new com.nevin.twizkit.gui.SettingsScreen(null));
				}
				default -> {
					ConfigManager.get().lookAt.fluids = false;
					com.nevin.twizkit.gui.SettingsScreen.presetSearch("");
					ConfigManager.get().outline.mode = com.nevin.twizkit.config.ModConfig.OutlineMode.RAINBOW;
					next(7);
					return;
				}
			}
			if (scene < 9) c.sendCommand("tp @s " + (baseX + 0.5) + " " + y + " " + (baseZ + 0.5) + " 0 " + pitch);
			for (int i = 0; i < 9; i++) {
				if (mc.player.getInventory().getItem(i).is(Items.DIAMOND_SWORD)) {
					mc.player.getInventory().setSelectedSlot(i);
				}
			}
		} else if (sceneTick == 30) {
			if (scene == 18) {
				var fd = mc.player.getFoodData();
				TwizKit.LOGGER.info("SELFTEST food at screenshot hunger={} saturation={} health={} held={}", fd.getFoodLevel(), fd.getSaturationLevel(),
						mc.player.getHealth(), mc.player.getMainHandItem().getHoverName().getString());
			}
			var info = com.nevin.twizkit.feature.LookAtInfo.current(mc);
			TwizKit.LOGGER.info("SELFTEST look-at scene {} -> {} {}", scene, info == null ? "nothing" : info.title().getString(),
					info == null ? "" : info.lines().stream().map(l -> l instanceof com.nevin.twizkit.feature.LookAtInfo.Text tx ? tx.text().getString() : l.getClass().getSimpleName()).toList());
			shot(mc, "look_" + scene);
		}
	}

	/** Decodes the Xaero region files in run/xaero-sample and stitches them into one preview picture. */
	static net.minecraft.world.item.ItemStack filledShulker() {
		var items = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
		var all = new net.minecraft.world.item.Item[] {net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.OAK_LOG, net.minecraft.world.item.Items.BREAD,
				net.minecraft.world.item.Items.ENDER_PEARL, net.minecraft.world.item.Items.DIAMOND_PICKAXE, net.minecraft.world.item.Items.TORCH, net.minecraft.world.item.Items.GOLD_INGOT};
		for (int i = 0; i < 27; i++) {
			var item = all[i % all.length];
			items.add(i % 5 == 3 ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(item, Math.min(1 + i * 2, item.getDefaultMaxStackSize())));
		}
		var box = new net.minecraft.world.item.ItemStack(net.minecraft.world.level.block.Blocks.SHULKER_BOX);
		box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(items));
		return box;
	}

	private static void shulkerAndBiomeTests(Minecraft mc) {
		var box = filledShulker();
		var image = box.getTooltipImage();
		int lines = box.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).size();
		boolean empty = new net.minecraft.world.item.ItemStack(net.minecraft.world.level.block.Blocks.SHULKER_BOX).getTooltipImage().isEmpty();
		ConfigManager.get().helpers.shulkerPreview = false;
		int vanilla = box.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).size();
		ConfigManager.get().helpers.shulkerPreview = true;
		boolean ok = image.isPresent() && image.get() instanceof com.nevin.twizkit.feature.ContainerTooltip t && t.items().size() == 27
				&& t.items().get(3).isEmpty() && t.items().get(4).is(net.minecraft.world.item.Items.DIAMOND_PICKAXE) && empty && vanilla > lines;
		TwizKit.LOGGER.info("SELFTEST shulker preview: lines {} (vanilla {}), empty box plain={} -> {}", lines, vanilla, empty, ok ? "PASS" : "FAIL");

		int x = mc.player.getBlockX(), z = mc.player.getBlockZ();
		String live = com.nevin.twizkit.feature.BiomeMap.nameAt(mc, x, z);
		var dir = com.nevin.twizkit.feature.MapStore.folderFor(com.nevin.twizkit.feature.SlotLock.context(), com.nevin.twizkit.feature.Waypoints.currentDimension(mc));
		String saved = com.nevin.twizkit.feature.BiomeMap.get(dir, x, z);
		String far = com.nevin.twizkit.feature.BiomeMap.nameAt(mc, x + 100000, z);
		TwizKit.LOGGER.info("SELFTEST biome under mouse: live={} saved={} unexplored={} -> {}", live, saved, far, live != null && saved != null && far == null ? "PASS" : "FAIL");

		// flat ground against Xaero's own sums: texture average times tint, times 0.5 + 0.2 + 0.6667 * 0.8 * 0.88388
		StringBuilder report = new StringBuilder();
		int worst = 0;
		for (var block : new net.minecraft.world.level.block.Block[] {net.minecraft.world.level.block.Blocks.STONE, net.minecraft.world.level.block.Blocks.DIRT_PATH,
				net.minecraft.world.level.block.Blocks.DEEPSLATE, net.minecraft.world.level.block.Blocks.STONE_BRICKS, net.minecraft.world.level.block.Blocks.SAND,
				net.minecraft.world.level.block.Blocks.GRASS_BLOCK, net.minecraft.world.level.block.Blocks.OAK_LEAVES, net.minecraft.world.level.block.Blocks.OAK_PLANKS}) {
			int plain = com.nevin.twizkit.feature.BlockTextureColors.plain(block.defaultBlockState());
			int ours = com.nevin.twizkit.feature.MapShading.land(plain, 70, 70, 70, 70);
			int theirs = 0;
			for (int shift = 16; shift >= 0; shift -= 8) {
				int c = Math.min(255, (int) ((plain >> shift & 255) * 1.1714F));
				theirs |= c << shift;
				worst = Math.max(worst, Math.abs(c - (ours >> shift & 255)));
			}
			report.append(String.format(" %s #%06x/#%06x", block.getName().getString(), ours & 0xFFFFFF, theirs));
		}
		TwizKit.LOGGER.info("SELFTEST map colours against Xaero's formula:{} -> {}", report, worst <= 2 ? "PASS" : "FAIL");
	}

	private static void xaeroSample(Minecraft mc) {
		java.nio.file.Path dir = mc.gameDirectory.toPath().resolve("xaero-sample");
		if (!java.nio.file.Files.isDirectory(dir)) {
			return;
		}
		try (var list = java.nio.file.Files.list(dir)) {
			var zips = list.filter(p -> p.getFileName().toString().matches("-?\\d+_-?\\d+\\.zip")).toList();
			int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
			java.util.Map<String, int[]> decoded = new java.util.LinkedHashMap<>();
			long start = System.currentTimeMillis();
			int filled = 0;
			for (var zip : zips) {
				String[] xz = zip.getFileName().toString().replace(".zip", "").split("_");
				int rx = Integer.parseInt(xz[0]), rz = Integer.parseInt(xz[1]);
				int[] colors = com.nevin.twizkit.feature.XaeroImport.readZip(zip);
				if (colors == null) {
					continue;
				}
				for (int c : colors) {
					if (c != 0) {
						filled++;
					}
				}
				decoded.put(rx + "_" + rz, colors);
				minX = Math.min(minX, rx); maxX = Math.max(maxX, rx); minZ = Math.min(minZ, rz); maxZ = Math.max(maxZ, rz);
			}
			TwizKit.LOGGER.info("SELFTEST xaero decode: {} of {} regions, {} blocks mapped, {} ms -> {}", decoded.size(), zips.size(), filled,
					System.currentTimeMillis() - start, decoded.size() == zips.size() && filled > 0 ? "PASS" : "FAIL");
			if (decoded.isEmpty()) {
				return;
			}
			int step = 2;
			int size = 512 / step;
			try (var image = new com.mojang.blaze3d.platform.NativeImage((maxX - minX + 1) * size, (maxZ - minZ + 1) * size, true)) {
				for (var entry : decoded.entrySet()) {
					String[] xz = entry.getKey().split("_");
					int ox = (Integer.parseInt(xz[0]) - minX) * size, oz = (Integer.parseInt(xz[1]) - minZ) * size;
					int[] colors = entry.getValue();
					for (int z = 0; z < size; z++) {
						for (int x = 0; x < size; x++) {
							int c = colors[(z * step) * 512 + x * step];
							image.setPixel(ox + x, oz + z, c == 0 ? 0xFF202020 : c);
						}
					}
				}
				java.nio.file.Path out = mc.gameDirectory.toPath().resolve("screenshots/audit/xaero_preview.png");
				java.nio.file.Files.createDirectories(out.getParent());
				image.writeToFile(out);
			}
		} catch (Exception e) {
			TwizKit.LOGGER.error("SELFTEST xaero decode crashed -> FAIL", e);
		}
	}

	/** Restart messages servers use, and what the countdown should make of them (-1 = not a countdown). */
	private static void restartPhrases() {
		java.util.Map<String, Long> cases = new java.util.LinkedHashMap<>();
		cases.put("[Server] Restarting in 5 minutes!", 300L);
		cases.put("The server will restart in 30 seconds", 30L);
		cases.put("Server restart in 1 minute and 30 seconds", 90L);
		cases.put("Rebooting in 10s", 10L);
		cases.put("Restart: 04:59", 299L);
		cases.put("Server shutting down in 2m", 120L);
		cases.put("Daily restart in 1h", 3600L);
		cases.put("Server reboot in 00:45", 45L);
		cases.put("Restarting in 1:02:00", 3720L);
		cases.put("The server restarted 5 minutes ago", -1L);
		cases.put("Steve: brb gonna restart my game", -1L);
		cases.put("Restart scheduled at 4:00 AM", -1L);
		cases.put("Welcome back! 5 players online", -1L);
		int bad = 0;
		for (var c : cases.entrySet()) {
			long got = com.nevin.twizkit.feature.RestartCountdown.parseSeconds(c.getKey());
			if (got != c.getValue()) {
				bad++;
				TwizKit.LOGGER.warn("restart phrase \"{}\" gave {} not {}", c.getKey(), got, c.getValue());
			}
		}
		TwizKit.LOGGER.info("SELFTEST restart phrases: {} of {} right -> {}", cases.size() - bad, cases.size(), bad == 0 ? "PASS" : "FAIL");
	}

	private static final String TEST_SERVER = "127.0.0.1:25599";

	private static int loadingTicks;

	private static String serverState(Minecraft mc) {
		if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen) {
			var list = ((com.nevin.twizkit.mixin.JoinMultiplayerScreenAccessor) mc.gui.screen()).twizkit$list();
			for (var entry : ((com.nevin.twizkit.mixin.ServerSelectionListAccessor) list).twizkit$onlineServers()) {
				if (TEST_SERVER.equals(entry.getServerData().ip)) {
					return entry.getServerData().state().name();
				}
			}
		}
		return "no list";
	}

	private static void createWorld(Minecraft mc) throws IOException {
		Path saves = mc.gameDirectory.toPath().resolve("saves");
		if (Files.isDirectory(saves)) {
			try (Stream<Path> old = Files.list(saves)) {
				for (Path p : old.filter(p -> p.getFileName().toString().startsWith("twizkit-test")).toList()) {
					try (Stream<Path> walk = Files.walk(p)) {
						walk.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
					}
				}
			}
		}
		LevelSettings settings = new LevelSettings("twizkit-test", GameType.CREATIVE,
				new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel("twizkit-test-" + System.currentTimeMillis(), settings,
				new WorldOptions(1L, false, false), WorldPresets::createTestWorldDimensions, null);
	}

	private static void recipes(Minecraft mc) {
		RecipeIndex.ensureLoaded(mc);
		ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
		recipeItems = List.of(
				new ItemStack(Items.CRAFTING_TABLE),   // shaped
				new ItemStack(Items.FIRE_CHARGE),      // shapeless
				new ItemStack(Items.IRON_INGOT),       // furnace + blast furnace + crafting
				new ItemStack(Items.STONE_BRICK_SLAB), // stonecutter + crafting
				new ItemStack(Items.NETHERITE_SWORD),  // smithing
				swiftness,                             // brewing
				new ItemStack(Items.DIAMOND));         // no plain recipe except from blocks
		StringBuilder report = new StringBuilder();
		boolean ok = true;
		for (ItemStack stack : recipeItems) {
			var entries = RecipeIndex.recipesFor(stack);
			report.append(stack.getHoverName().getString()).append('=').append(entries.size())
					.append(entries.stream().map(RecipeIndex.Entry::type).distinct().toList()).append("  ");
			ok &= !entries.isEmpty();
		}
		boolean brewingExact = RecipeIndex.recipesFor(swiftness).stream()
				.allMatch(e -> e.results().stream().anyMatch(r -> ItemStack.isSameItemSameComponents(r, swiftness)));
		TwizKit.LOGGER.info("SELFTEST recipes {} brewingExact={} -> {}", report, brewingExact, ok && brewingExact ? "PASS" : "FAIL");
	}

	private static void slotLockAndDurability(Minecraft mc) {
		var inv = mc.player.getInventory();
		int swordSlot = -1;
		int pickSlot = -1;
		for (int i = 0; i < 9; i++) {
			if (inv.getItem(i).is(Items.DIAMOND_SWORD)) {
				swordSlot = i;
			}
			if (inv.getItem(i).is(Items.DIAMOND_PICKAXE)) {
				pickSlot = i;
			}
		}
		if (swordSlot < 0 || pickSlot < 0) {
			TwizKit.LOGGER.error("SELFTEST give did not arrive (sword {}, pickaxe {}) -> FAIL", swordSlot, pickSlot);
			return;
		}
		// slot lock: Q on a locked selected slot must not drop the sword
		String here = com.nevin.twizkit.feature.SlotLock.context();
		ConfigManager.get().slotLocks.put(here, new java.util.ArrayList<>(List.of(swordSlot)));
		inv.setSelectedSlot(swordSlot);
		mc.gameMode.dropItem(mc.player, true);
		boolean kept = inv.getItem(swordSlot).is(Items.DIAMOND_SWORD);
		ConfigManager.get().slotLocks.remove(here);
		TwizKit.LOGGER.info("SELFTEST slot lock in world context={} swordKeptAfterQ={} -> {}", here, kept, kept ? "PASS" : "FAIL");

		// durability: 6 left on a diamond pickaxe is below the stop line of 10
		inv.setSelectedSlot(pickSlot);
		boolean stopped = DurabilityWatch.blocks(mc.player, InteractionHand.MAIN_HAND);
		inv.setSelectedSlot(swordSlot);
		boolean swordFree = !DurabilityWatch.blocks(mc.player, InteractionHand.MAIN_HAND);
		TwizKit.LOGGER.info("SELFTEST durability stop pickaxeStopped={} healthySwordAllowed={} survival={} -> {}", stopped, swordFree,
				!mc.player.isCreative(), stopped && swordFree ? "PASS" : "FAIL");
	}
}
