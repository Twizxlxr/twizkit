package com.nevin.twizkit.dev;

import com.nevin.twizkit.TwizKit;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * "gradlew runTestWorld": makes "TwizKit Test World", a normal world with a cleared plains area holding
 * everything needed to try TwizKit's features, then saves and quits. The folder ends up in run/saves.
 */
public final class TestWorldBuilder {
	public static final String NAME = "TwizKit Test World";
	/** Width of the world border: wide enough for every zone. */
	static final int BORDER = 320;
	private static int ticks;
	private static int stage;
	private static int stageStart;
	private static volatile BlockPos plains;
	private static final List<String> queue = new ArrayList<>();

	private TestWorldBuilder() {
	}

	private static void next(int s) {
		stage = s;
		stageStart = ticks;
	}

	private static int in() {
		return ticks - stageStart;
	}

	private static int checkPhase;
	private static BlockPos checkHome = BlockPos.ZERO;

	private static void shot(Minecraft mc, String name) {
		File folder = new File(mc.gameDirectory, "screenshots/testworld");
		folder.mkdirs();
		net.minecraft.client.Screenshot.grab(folder, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, message -> {
		});
	}

	public static void tick(Minecraft mc) {
		ticks++;
		try {
			switch (stage) {
				case 0 -> {
					if (in() == 40) {
						mc.options.pauseOnLostFocus = false;
						if ("check".equals(System.getProperty("twizkit.testworld"))) {
							// open the finished (pruned) world and look around instead of building
							mc.createWorldOpenFlows().openWorld(NAME, () -> {
							});
							next(20);
							return;
						}
						File old = new File(mc.gameDirectory, "saves/" + NAME);
						if (old.exists()) {
							deleteAll(old);
						}
						LevelSettings settings = new LevelSettings(NAME, GameType.SURVIVAL,
								new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), true, WorldDataConfiguration.DEFAULT);
						mc.createWorldOpenFlows().createFreshLevel(NAME, settings, new WorldOptions(2026L, true, false),
								WorldPresets::createNormalWorldDimensions, null);
						next(1);
					}
				}
				case 1 -> {
					if (mc.level != null && mc.player != null && mc.gui.screen() == null) {
						if (in() > 60) {
							next(2);
						}
					} else {
						stageStart = ticks;
					}
				}
				case 2 -> findPlace(mc);
				case 3 -> {
					// a few commands per tick so the server keeps up
					for (int i = 0; i < 8 && !queue.isEmpty(); i++) {
						mc.player.connection.sendCommand(queue.removeFirst());
					}
					if (queue.isEmpty()) {
						next(10);
					}
				}
				case 20 -> {
					if (mc.player != null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen) {
						mc.player.respawn();
						mc.gui.setScreen(null);
					}
					if (mc.level == null || mc.player == null || (mc.gui.screen() != null && !(mc.gui.screen() instanceof com.nevin.twizkit.gui.WorldMapScreen))) {
						stageStart = ticks;
						break;
					}
					int t = in();
					BlockPos spawn = mc.player.blockPosition();
					if (checkPhase == 1) {
						// in the Nether (the loading screen restarted the clock)
						if (t == 120) {
							var portals = com.nevin.twizkit.feature.PortalMemory.here();
							TwizKit.LOGGER.info("SELFTEST portal memory: {} link(s), {} portal ends here -> {}", com.nevin.twizkit.feature.PortalMemory.recorded,
									portals.size(), com.nevin.twizkit.feature.PortalMemory.recorded >= 1 && portals.size() >= 2 ? "PASS" : "FAIL");
							mc.player.connection.sendCommand("gamemode spectator");
							shot(mc, "check_nether");
							mc.gui.setScreen(new com.nevin.twizkit.gui.WorldMapScreen(null));
						} else if (t == 140) {
							shot(mc, "check_nether_map");
							mc.gui.setScreen(null);
							checkPhase = 2;
							stageStart = ticks;
							mc.player.connection.sendCommand("execute in minecraft:overworld run tp @s " + checkHome.getX() + " " + checkHome.getY() + " " + checkHome.getZ());
						}
						break;
					}
					if (checkPhase == 3) {
						// waiting to go through the portal
						if (mc.level.dimension() == net.minecraft.world.level.Level.NETHER) {
							checkPhase = 1;
							stageStart = ticks;
						} else if (t == 300) {
							TwizKit.LOGGER.info("SELFTEST portal travel: never reached the Nether -> FAIL");
							checkPhase = 1;
							stageStart = ticks;
							mc.player.connection.sendCommand("execute in minecraft:the_nether run tp @s 0 64 0 0 30");
						}
						break;
					}
					if (checkPhase == 2) {
						if (t == 40) {
							mc.gui.setScreen(new com.nevin.twizkit.gui.WorldMapScreen(null));
						} else if (t == 60) {
							shot(mc, "check_portal_map");
							mc.gui.setScreen(null);
						}
						if (t == 70) {
							mc.player.connection.sendCommand("gamemode survival");
							TwizKit.LOGGER.info("TESTWORLD CHECK DONE");
							mc.stop();
						}
						break;
					}
					// always start at the test world's spawn in the Overworld (a stopped run may have left you elsewhere)
					if (t == 5 && (mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD || spawn.distManhattan(new BlockPos(-105, 92, -73)) > 3)) {
						mc.player.connection.sendCommand("execute in minecraft:overworld run tp @s -104.5 92 -72.5 0 0");
						mc.player.connection.sendCommand("gamemode survival");
						stageStart = ticks;
						break;
					}
					if (t == 40) {
						shot(mc, "check_spawn");
						var border = mc.level.getWorldBorder();
						TwizKit.LOGGER.info("TESTWORLD CHECK spawn={} border center={},{} size={} chunksLoaded={}", spawn, border.getCenterX(), border.getCenterZ(), border.getSize(), mc.level.getChunkSource().getLoadedChunksCount());
						mc.player.getAbilities().flying = true;
						mc.player.onUpdateAbilities();
						mc.player.connection.sendCommand("gamemode spectator");
						mc.player.connection.sendCommand("tp @s ~-153 ~18 ~-50 0 40");
					} else if (t == 120) {
						shot(mc, "check_library");
						com.nevin.twizkit.config.ConfigManager.get().minimap.rotate = true;
						com.nevin.twizkit.config.ConfigManager.get().minimap.shape = com.nevin.twizkit.config.ModConfig.MapShape.SQUARE;
						mc.player.connection.sendCommand("tp @s ~250 ~ ~ 90 30");
					} else if (t == 180 || t == 184 || t == 188) {
						mc.player.setYRot(t == 180 ? 180 : t == 184 ? 217 : 225);
						com.nevin.twizkit.config.ConfigManager.get().minimap.shape = t == 188
								? com.nevin.twizkit.config.ModConfig.MapShape.ROUND : com.nevin.twizkit.config.ModConfig.MapShape.SQUARE;
						com.nevin.twizkit.config.ConfigManager.get().minimap.size = 160;
					} else if (t == 182 || t == 186 || t == 190) {
						shot(mc, "check_turn_" + Math.round(mc.player.getYRot()));
					} else if (t == 191) {
						// the biggest map, zoomed out
						com.nevin.twizkit.config.ConfigManager.get().minimap.size = 192;
						com.nevin.twizkit.feature.Minimap.cycleZoom();
					} else if (t == 194) {
						shot(mc, "check_size_12");
						com.nevin.twizkit.feature.Minimap.cycleZoom();
						com.nevin.twizkit.feature.Minimap.cycleZoom();
						var box = AuditRunner.filledShulker();
						mc.gui.setScreen(new com.nevin.twizkit.gui.WorldMapScreen(null) {
							@Override
							public boolean isPauseScreen() {
								return false;
							}

							@Override
							public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
								super.extractRenderState(g);
								g.setTooltipForNextFrame(font, box, 60, 60);
							}
						});
					} else if (t == 196) {
						shot(mc, "check_shulker");
						mc.gui.setScreen(null);
						com.nevin.twizkit.config.ConfigManager.get().minimap.shape = com.nevin.twizkit.config.ModConfig.MapShape.SQUARE;
						com.nevin.twizkit.config.ConfigManager.get().minimap.size = 96;
						mc.player.setYRot(90);
					} else if (t == 200) {
						shot(mc, "check_edge");
						mc.player.connection.sendCommand("tp @s ~-97 ~-18 ~50 180 0");
						mc.player.connection.sendCommand("gamemode survival");
					} else if (t == 215) {
						com.nevin.twizkit.feature.MapPerf.reset();
						mc.gui.setScreen(new com.nevin.twizkit.gui.WorldMapScreen(null));
						TwizKit.LOGGER.info("TESTWORLD xaero import available={}", com.nevin.twizkit.feature.XaeroImport.available());
						if (com.nevin.twizkit.feature.XaeroImport.available()) {
							com.nevin.twizkit.feature.XaeroImport.start();
						}
					} else if (t == 235) {
						TwizKit.LOGGER.info("PERF world map open: {}", com.nevin.twizkit.feature.MapPerf.summary());
						shot(mc, "check_world_map");
						if (mc.gui.screen() instanceof com.nevin.twizkit.gui.WorldMapScreen map) {
							for (int k = 0; k < 3; k++) {
								map.mouseScrolled(map.width / 2.0, map.height / 2.0, 0, -1);
							}
						}
					} else if (t == 239) {
						shot(mc, "check_world_map_far");
						mc.gui.setScreen(null);
					} else if (t == 240) {
						com.nevin.twizkit.config.ConfigManager.get().minimap.rotate = false;
						com.nevin.twizkit.config.ConfigManager.get().minimap.shape = com.nevin.twizkit.config.ModConfig.MapShape.ROUND;
						mc.player.connection.sendCommand("time set midnight");
					} else if (t == 280) {
						shot(mc, "check_night");
						TwizKit.LOGGER.info("TESTWORLD night map tint {}", Integer.toHexString(com.nevin.twizkit.feature.Minimap.dayNightTint(mc)));
						mc.player.connection.sendCommand("time set day");
						checkHome = spawn;
						// a portal next to spawn, and step into it
						int px = spawn.getX() + 5, py = spawn.getY(), pz = spawn.getZ();
						mc.player.connection.sendCommand("fill " + px + " " + py + " " + (pz - 2) + " " + (px + 3) + " " + (py + 6) + " " + (pz + 2) + " minecraft:air");
						mc.player.connection.sendCommand("fill " + px + " " + (py - 1) + " " + pz + " " + (px + 3) + " " + (py + 3) + " " + pz + " minecraft:obsidian");
						mc.player.connection.sendCommand("fill " + (px + 1) + " " + py + " " + pz + " " + (px + 2) + " " + (py + 2) + " " + pz + " minecraft:nether_portal[axis=x]");
						mc.player.connection.sendCommand("gamemode creative");
						mc.player.connection.sendCommand("tp @s " + (px + 1.5) + " " + py + " " + (pz + 0.5) + " 0 30");
						checkPhase = 3;
						stageStart = ticks;
					}
				}
				case 10 -> {
					// the big zones are placed straight on the server, one at a time
					var server = mc.getSingleplayerServer();
					int x = plains.getX(), y = plains.getY(), z = plains.getZ();
					if (in() == 1) {
						server.execute(() -> TestWorldZones.shaderLab(server.overworld(), x, y, z));
					} else if (in() == 100) {
						server.execute(() -> TestWorldZones.library(server.overworld(), x, y, z));
					} else if (in() == 260) {
						server.execute(() -> TestWorldZones.mobGallery(server.overworld(), x, y, z));
					} else if (in() == 420) {
						mc.player.connection.sendCommand("kill @e[type=minecraft:item]");
						next(4);
					}
				}
				case 4 -> {
					// a look at every area (offsets from the middle, then yaw and pitch), flying so the camera stays put
					int[][] spots = {{0, 0, 0, 180, 10}, {0, 0, 0, 270, 10}, {0, 0, 0, 0, 10}, {0, 0, 0, 90, 10},
							{54, 18, 36, 180, 30}, {43, 1, -9, 180, 10}, {44, 1, -4, 0, 5}, {36, -4, 10, 180, 0}, {53, 6, 2, 0, 35},
							{-153, 18, -50, 0, 40}, {-153, 12, 2, 0, 35}, {-100, 1, 50, 270, 5}, {40, 1, 50, 90, 5}, {17, 1, 3, 180, 10}};
					String[] names = {"north_workstations", "east_chests", "south_mobs_pools_portal", "west_farm_redstone",
							"shader_lab", "light_room", "glass_wall", "underwater", "lava_lake",
							"block_library", "plant_garden", "mob_gallery", "mob_gallery_east", "armor_and_tools"};
					String[] views = names;
					int t = in();
					if (t >= 40 && t < 40 + views.length * 40 && (t - 40) % 40 == 0) {
						int i = (t - 40) / 40;
						int[] s = spots[i];
						mc.player.getAbilities().flying = true;
						mc.player.onUpdateAbilities();
						mc.player.connection.sendCommand("tp @s " + (plains.getX() + s[0]) + " " + (plains.getY() + s[1]) + " " + (plains.getZ() + s[2]) + " " + s[3] + " " + s[4]);
					} else if (t >= 40 && t < 40 + views.length * 40 && (t - 40) % 40 == 30) {
						shot(mc, names[(t - 40) / 40]);
					} else if (t == 40 + views.length * 40) {
						mc.player.connection.sendCommand("gamemode survival");
						mc.player.connection.sendCommand("tp @s " + plains.getX() + " " + plains.getY() + " " + plains.getZ() + " 180 0");
						mc.player.connection.sendCommand("effect give @s minecraft:instant_health 1 10 true");
						mc.player.connection.sendCommand("effect give @s minecraft:saturation 1 10 true");
					} else if (t == 40 + views.length * 40 + 40) {
						TwizKit.LOGGER.info("TESTWORLD DONE at {} health={} food={}", plains, mc.player.getHealth(), mc.player.getFoodData().getFoodLevel());
						TwizKit.LOGGER.info("TESTWORLD BORDER {} {} {}", plains.getX() - 40, plains.getZ() + 10, BORDER);
						mc.stop();
					}
				}
				default -> {
				}
			}
		} catch (Throwable t) {
			TwizKit.LOGGER.error("TESTWORLD crashed", t);
			mc.stop();
		}
	}

	private static void findPlace(Minecraft mc) {
		int t = in();
		if (t == 1) {
			mc.player.connection.sendCommand("gamemode creative");
			var server = mc.getSingleplayerServer();
			BlockPos origin = mc.player.blockPosition();
			server.execute(() -> {
				var found = server.overworld().findClosestBiome3d(b -> b.is(net.minecraft.world.level.biome.Biomes.PLAINS), origin, 6400, 32, 64);
				BlockPos spot = found == null ? origin : found.getFirst();
				var level = server.overworld();
				level.getChunk(spot);
				int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX(), spot.getZ());
				plains = new BlockPos(spot.getX(), y, spot.getZ());
			});
		} else if (t == 20 && plains == null) {
			stageStart = ticks - 19; // keep waiting
		} else if (t == 20) {
			mc.player.connection.sendCommand("tp @s " + plains.getX() + " " + (plains.getY() + 2) + " " + plains.getZ());
		} else if (t == 80) {
			build(mc);
			next(3);
		}
	}

	private static void cmd(String command) {
		queue.add(command);
	}

	private static String at(int x, int y, int z) {
		return x + " " + y + " " + z;
	}

	private static void chest(int x, int y, int z, String facing, String... items) {
		cmd("setblock " + at(x, y, z) + " minecraft:chest[facing=" + facing + "]");
		for (int i = 0; i < items.length; i++) {
			cmd("item replace block " + at(x, y, z) + " container." + i + " with " + items[i]);
		}
	}

	private static String book(String enchantment, int level) {
		return "minecraft:enchanted_book[stored_enchantments={\"minecraft:" + enchantment + "\":" + level + "}]";
	}

	private static void build(Minecraft mc) {
		int x = plains.getX();
		int y = plains.getY();
		int z = plains.getZ();

		// rules: always day, no weather, no random mobs, keep your items
		for (String rule : List.of("advance_time false", "doDaylightCycle false", "advance_weather false", "doWeatherCycle false",
				"spawn_mobs false", "doMobSpawning false", "keep_inventory true", "keepInventory true",
				"send_command_feedback false", "sendCommandFeedback false")) {
			cmd("gamerule " + rule);
		}
		cmd("time set 6000");
		cmd("weather clear");
		cmd("difficulty easy");

		// a flat, cleared 41x41 area
		cmd("fill " + at(x - 20, y, z - 20) + " " + at(x + 20, y + 18, z + 20) + " minecraft:air");
		cmd("fill " + at(x - 20, y - 4, z - 20) + " " + at(x + 20, y - 2, z + 20) + " minecraft:dirt");
		cmd("fill " + at(x - 20, y - 1, z - 20) + " " + at(x + 20, y - 1, z + 20) + " minecraft:grass_block");
		cmd("setworldspawn " + at(x, y, z));
		// a border around just the built areas (library to the west, mob hall to the south, shader lab to the east)
		cmd("worldborder center " + (x - 40) + " " + (z + 10));
		cmd("worldborder set " + BORDER);

		// north: workstations in a row
		String[] stations = {"crafting_table", "furnace[facing=south]", "blast_furnace[facing=south]", "smoker[facing=south]",
				"anvil[facing=east]", "enchanting_table", "brewing_stand", "smithing_table", "grindstone[face=floor,facing=south]",
				"stonecutter[facing=south]", "loom[facing=south]", "cartography_table"};
		for (int i = 0; i < stations.length; i++) {
			cmd("setblock " + at(x - 11 + i * 2, y, z - 8) + " minecraft:" + stations[i]);
		}
		// bookshelves for the enchanting table (at x - 1)
		cmd("fill " + at(x - 3, y, z - 10) + " " + at(x + 1, y + 1, z - 10) + " minecraft:bookshelf");
		cmd("fill " + at(x - 3, y, z - 9) + " " + at(x - 3, y + 1, z - 9) + " minecraft:bookshelf");
		cmd("fill " + at(x + 1, y, z - 9) + " " + at(x + 1, y + 1, z - 9) + " minecraft:bookshelf");

		// east: four chests
		chest(x + 8, y, z - 3, "west",
				"minecraft:diamond_pickaxe[damage=1550]", "minecraft:diamond_sword[damage=1550]", "minecraft:netherite_axe[damage=2020]",
				"minecraft:diamond_shovel", "minecraft:iron_pickaxe[damage=240]", "minecraft:shears", "minecraft:bow",
				"minecraft:crossbow", "minecraft:trident", "minecraft:mace", "minecraft:spyglass", "minecraft:fishing_rod",
				"minecraft:flint_and_steel", "minecraft:elytra[damage=420]", "minecraft:firework_rocket 64", "minecraft:arrow 64");
		chest(x + 8, y, z - 1, "west",
				"minecraft:diamond_helmet[damage=355]", "minecraft:diamond_chestplate", "minecraft:diamond_leggings[damage=480]",
				"minecraft:diamond_boots", "minecraft:netherite_helmet", "minecraft:netherite_chestplate", "minecraft:netherite_leggings",
				"minecraft:netherite_boots", "minecraft:shield", "minecraft:totem_of_undying", "minecraft:totem_of_undying", "minecraft:ender_pearl 16",
				"minecraft:wind_charge 16", "minecraft:carved_pumpkin", "minecraft:turtle_helmet");
		chest(x + 8, y, z + 1, "west",
				"minecraft:golden_carrot 32", "minecraft:cooked_beef 32", "minecraft:bread 32", "minecraft:golden_apple 8",
				"minecraft:enchanted_golden_apple 2", "minecraft:rotten_flesh 16", "minecraft:cake", "minecraft:pumpkin_pie 8",
				"minecraft:honey_bottle 8", "minecraft:sweet_berries 32", "minecraft:cooked_salmon 16", "minecraft:melon_slice 32",
				"minecraft:dried_kelp 32", "minecraft:milk_bucket", "minecraft:chorus_fruit 16");
		chest(x + 8, y, z + 3, "west",
				book("mending", 1), book("unbreaking", 3), book("efficiency", 5), book("sharpness", 5), book("protection", 4),
				book("fortune", 3), book("silk_touch", 1), "minecraft:experience_bottle 64", "minecraft:lapis_lazuli 64",
				"minecraft:blaze_powder 32", "minecraft:nether_wart 32", "minecraft:glass_bottle 16", "minecraft:name_tag 8",
				"minecraft:lead 4", "minecraft:compass", "minecraft:clock", "minecraft:map 4", "minecraft:oak_sign 16");

		// west: a little wheat farm at every growth stage, a beehive and redstone bits
		cmd("setblock " + at(x - 9, y - 1, z) + " minecraft:water");
		int age = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					continue;
				}
				cmd("setblock " + at(x - 9 + dx, y - 1, z + dz) + " minecraft:farmland[moisture=7]");
				cmd("setblock " + at(x - 9 + dx, y, z + dz) + " minecraft:wheat[age=" + age++ + "]");
			}
		}
		cmd("setblock " + at(x - 12, y, z) + " minecraft:beehive[facing=east,honey_level=5]");
		cmd("setblock " + at(x - 12, y, z + 4) + " minecraft:note_block[note=12]");
		cmd("setblock " + at(x - 10, y, z + 4) + " minecraft:repeater[delay=3,facing=west]");
		cmd("setblock " + at(x - 8, y, z + 4) + " minecraft:comparator[mode=subtract,facing=west]");
		cmd("setblock " + at(x - 6, y, z + 4) + " minecraft:redstone_lamp[lit=true]");
		cmd("setblock " + at(x - 6, y + 1, z + 4) + " minecraft:lever[face=floor,powered=true]");
		cmd("setblock " + at(x - 4, y, z + 4) + " minecraft:cake[bites=2]");

		// south: mobs that stay put
		String still = "NoAI:1b,PersistenceRequired:1b,Invulnerable:0b";
		cmd("summon minecraft:villager " + at(x - 6, y, z + 8) + " {" + still + ",VillagerData:{profession:\"minecraft:librarian\",level:3,type:\"minecraft:plains\"}}");
		cmd("summon minecraft:villager " + at(x - 4, y, z + 8) + " {" + still + ",VillagerData:{profession:\"minecraft:armorer\",level:5,type:\"minecraft:plains\"}}");
		cmd("summon minecraft:horse " + at(x - 1, y, z + 8) + " {" + still + ",Tame:1b}");
		cmd("summon minecraft:cow " + at(x + 2, y, z + 8) + " {" + still + "}");
		cmd("summon minecraft:creeper " + at(x + 4, y, z + 8) + " {" + still + "}");
		cmd("summon minecraft:husk " + at(x + 6, y, z + 8) + " {" + still + "}");
		int[] owner = UUIDUtil.uuidToIntArray(mc.player.getUUID());
		cmd("summon minecraft:wolf " + at(x - 8, y, z + 8) + " {" + still + ",Owner:[I;" + owner[0] + "," + owner[1] + ","
				+ owner[2] + "," + owner[3] + "],CollarColor:11}");
		cmd("fill " + at(x - 10, y, z + 10) + " " + at(x + 8, y, z + 10) + " minecraft:oak_fence");

		// south-east: water and lava pools, powder snow
		cmd("fill " + at(x + 10, y - 3, z + 10) + " " + at(x + 12, y - 1, z + 12) + " minecraft:water");
		cmd("fill " + at(x + 14, y - 4, z + 9) + " " + at(x + 18, y - 1, z + 13) + " minecraft:stone");
		cmd("fill " + at(x + 15, y - 3, z + 10) + " " + at(x + 17, y - 1, z + 12) + " minecraft:lava");
		cmd("fill " + at(x + 14, y, z + 9) + " " + at(x + 18, y, z + 13) + " minecraft:iron_bars hollow");
		cmd("fill " + at(x + 10, y - 1, z + 15) + " " + at(x + 11, y - 1, z + 16) + " minecraft:powder_snow");

		// south-west: a lit nether portal
		cmd("fill " + at(x - 16, y, z + 12) + " " + at(x - 13, y + 4, z + 12) + " minecraft:obsidian");
		cmd("fill " + at(x - 15, y + 1, z + 12) + " " + at(x - 14, y + 3, z + 12) + " minecraft:nether_portal[axis=x]");

		itemDisplays(x, y, z);
	}

	/** Armor stands in every armor set and a wall of item frames with each tool tier, east of the chests. */
	private static void itemDisplays(int x, int y, int z) {
		String[] sets = {"leather", "chainmail", "iron", "golden", "diamond", "netherite"};
		for (int i = 0; i < sets.length; i++) {
			String s = sets[i];
			cmd("summon minecraft:armor_stand " + at(x + 11 + i * 2, y, z - 3) + " {ShowArms:1b,NoBasePlate:1b,Rotation:[90f,0f],equipment:{head:{id:\"minecraft:" + s + "_helmet\"},chest:{id:\"minecraft:" + s + "_chestplate\"},legs:{id:\"minecraft:" + s + "_leggings\"},feet:{id:\"minecraft:" + s + "_boots\"}}}");
		}
		cmd("summon minecraft:armor_stand " + at(x + 23, y, z - 3) + " {ShowArms:1b,NoBasePlate:1b,Rotation:[90f,0f],equipment:{head:{id:\"minecraft:turtle_helmet\"},chest:{id:\"minecraft:elytra\"},mainhand:{id:\"minecraft:trident\"},offhand:{id:\"minecraft:shield\"}}}");
		String[] tiers = {"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"};
		String[] tools = {"sword", "pickaxe", "axe", "shovel", "hoe"};
		cmd("fill " + at(x + 11, y, z - 13) + " " + at(x + 11 + tiers.length - 1, y + tools.length - 1, z - 13) + " minecraft:stone_bricks");
		for (int t = 0; t < tiers.length; t++) {
			for (int k = 0; k < tools.length; k++) {
				cmd("summon minecraft:item_frame " + at(x + 11 + t, y + tools.length - 1 - k, z - 12) + " {Facing:3b,Fixed:1b,Item:{id:\"minecraft:" + tiers[t] + "_" + tools[k] + "\",count:1}}");
			}
		}
	}

	private static void deleteAll(File file) {
		File[] children = file.listFiles();
		if (children != null) {
			for (File child : children) {
				deleteAll(child);
			}
		}
		file.delete();
	}
}
