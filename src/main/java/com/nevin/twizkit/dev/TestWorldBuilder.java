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
					for (int i = 0; i < 4 && !queue.isEmpty(); i++) {
						mc.player.connection.sendCommand(queue.removeFirst());
					}
					if (queue.isEmpty()) {
						next(4);
					}
				}
				case 4 -> {
					// one look in each direction from the middle, then leave the player there at full health
					String[] views = {"180 10", "270 10", "0 10", "90 10"};
					String[] names = {"north_workstations", "east_chests", "south_mobs_pools_portal", "west_farm_redstone"};
					int t = in();
					if (t >= 40 && t < 40 + views.length * 40 && (t - 40) % 40 == 0) {
						int i = (t - 40) / 40;
						mc.player.connection.sendCommand("tp @s " + plains.getX() + " " + plains.getY() + " " + plains.getZ() + " " + views[i]);
					} else if (t >= 40 && t < 40 + views.length * 40 && (t - 40) % 40 == 30) {
						shot(mc, names[(t - 40) / 40]);
					} else if (t == 40 + views.length * 40) {
						mc.player.connection.sendCommand("tp @s " + plains.getX() + " " + plains.getY() + " " + plains.getZ() + " 180 0");
						mc.player.connection.sendCommand("effect give @s minecraft:instant_health 1 10 true");
						mc.player.connection.sendCommand("effect give @s minecraft:saturation 1 10 true");
					} else if (t == 40 + views.length * 40 + 40) {
						TwizKit.LOGGER.info("TESTWORLD DONE at {} health={} food={}", plains, mc.player.getHealth(), mc.player.getFoodData().getFoodLevel());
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

		cmd("kill @e[type=minecraft:item]");
		cmd("gamemode survival");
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
