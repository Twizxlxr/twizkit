package com.nevin.twizkit.dev;

import com.nevin.twizkit.TwizKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Test world zones, placed straight on the server (much faster than commands): a shader lab, a library of
 * every block and plant, and a gallery of every mob. Built from Minecraft's own lists, so a rebuild on a new
 * snapshot picks up whatever is new.
 */
final class TestWorldZones {
	private static final int FLAGS = Block.UPDATE_CLIENTS;
	private static final Set<String> SKIP_BLOCKS = Set.of("command_block", "chain_command_block", "repeating_command_block",
			"structure_block", "structure_void", "jigsaw", "barrier", "light", "test_block", "test_instance_block");
	private static final Set<String> SKIP_MOBS = Set.of("ender_dragon", "wither", "giant");

	private TestWorldZones() {
	}

	private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
		level.setBlock(new BlockPos(x, y, z), state, FLAGS);
	}

	private static void box(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(level, x, y, z, state);
				}
			}
		}
	}

	/** Levels an area: dirt, then the floor block at y - 1, and air up to y + 40 so hills are cut away. */
	static void flatten(ServerLevel level, int x0, int z0, int x1, int z1, int y, BlockState floor) {
		box(level, x0, y - 4, z0, x1, y - 2, z1, Blocks.DIRT.defaultBlockState());
		box(level, x0, y - 1, z0, x1, y - 1, z1, floor);
		box(level, x0, y, z0, x1, y + 40, z1, Blocks.AIR.defaultBlockState());
	}

	private static String id(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).getPath();
	}

	private static boolean multiPart(BlockState state) {
		return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || state.hasProperty(BlockStateProperties.BED_PART);
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, T value) {
		return state.hasProperty(property) ? state.setValue(property, value) : state;
	}

	// ------------------------------------------------------------------------------------------- shader lab

	/** East of the centre: dark light room, glass wall, water pool and waterfall, lava lake, fire, end portal. */
	static void shaderLab(ServerLevel level, int cx, int y, int cz) {
		int x0 = cx + 26;
		flatten(level, x0, cz - 32, cx + 82, cz + 32, y, Blocks.GRASS_BLOCK.defaultBlockState());

		// dark room full of every light source
		BlockState wall = Blocks.DEEPSLATE_TILES.defaultBlockState();
		int rx0 = x0 + 2, rx1 = x0 + 31, rz0 = cz - 30, rz1 = cz - 7;
		box(level, rx0, y - 1, rz0, rx1, y + 6, rz1, wall);
		box(level, rx0 + 1, y, rz0 + 1, rx1 - 1, y + 5, rz1 - 1, Blocks.AIR.defaultBlockState());
		int door = (rx0 + rx1) / 2;
		box(level, door, y, rz1, door + 1, y + 1, rz1, Blocks.AIR.defaultBlockState());
		List<BlockState> lights = new ArrayList<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			BlockState state = block.defaultBlockState();
			state = with(state, BlockStateProperties.LIT, true);
			state = with(state, BlockStateProperties.CANDLES, 4);
			state = with(state, BlockStateProperties.RESPAWN_ANCHOR_CHARGES, 4);
			if (state.getLightEmission() <= 0 || block.asItem() == Items.AIR || block instanceof LiquidBlock || multiPart(state)
					|| SKIP_BLOCKS.contains(id(block)) || block == Blocks.FIRE || block == Blocks.SOUL_FIRE) {
				continue;
			}
			lights.add(state);
		}
		int i = 0;
		for (int z = rz0 + 2; z <= rz1 - 3 && i < lights.size(); z += 3) {
			for (int x = rx0 + 2; x <= rx1 - 2 && i < lights.size(); x += 3) {
				set(level, x, y, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
				BlockState light = lights.get(i++);
				BlockPos above = new BlockPos(x, y + 1, z);
				if (light.canSurvive(level, above)) {
					level.setBlock(above, light, FLAGS);
				} else {
					x -= 3; // try the next light in this spot
				}
			}
		}
		TwizKit.LOGGER.info("TESTWORLD light room: {} light blocks", i);

		// glass wall in the sun
		List<Block> glass = new ArrayList<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			String id = id(block);
			if (id.endsWith("stained_glass") || id.endsWith("stained_glass_pane")) {
				glass.add(block);
			}
		}
		glass.addAll(List.of(Blocks.GLASS, Blocks.GLASS_PANE, Blocks.TINTED_GLASS, Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE,
				Blocks.HONEY_BLOCK, Blocks.SLIME_BLOCK));
		for (int g = 0; g < glass.size(); g++) {
			int x = x0 + 2 + g;
			set(level, x, y, cz, glass.get(g).defaultBlockState());
			set(level, x, y + 1, cz, glass.get(g).defaultBlockState());
		}

		// deep water pool with plants, and a waterfall behind it
		int px0 = x0 + 4, px1 = x0 + 16, pz0 = cz + 5, pz1 = cz + 17;
		box(level, px0 - 1, y - 9, pz0 - 1, px1 + 1, y - 1, pz1 + 1, Blocks.STONE_BRICKS.defaultBlockState());
		box(level, px0, y - 8, pz0, px1, y - 8, pz1, Blocks.SAND.defaultBlockState());
		box(level, px0, y - 7, pz0, px1, y - 1, pz1, Blocks.WATER.defaultBlockState());
		Block[] corals = {Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK};
		Block[] fans = {Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN, Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN};
		for (int x = px0; x <= px1; x++) {
			for (int z = pz0; z <= pz1; z++) {
				int pick = Math.floorMod(x * 7 + z * 13, 10);
				if (pick == 0) {
					int top = 3 + Math.floorMod(x + z, 3);
					for (int k = 0; k < top; k++) {
						set(level, x, y - 7 + k, z, Blocks.KELP_PLANT.defaultBlockState());
					}
					set(level, x, y - 7 + top, z, Blocks.KELP.defaultBlockState());
				} else if (pick <= 3) {
					set(level, x, y - 7, z, Blocks.SEAGRASS.defaultBlockState());
				} else if (pick == 4) {
					set(level, x, y - 7, z, corals[Math.floorMod(x + z, 5)].defaultBlockState());
					set(level, x, y - 6, z, with(fans[Math.floorMod(x + z, 5)].defaultBlockState(), BlockStateProperties.WATERLOGGED, true));
				} else if (pick == 5) {
					set(level, x, y - 7, z, with(Blocks.SEA_PICKLE.defaultBlockState(), BlockStateProperties.PICKLES, 4));
				}
			}
		}
		set(level, (px0 + px1) / 2, y - 8, (pz0 + pz1) / 2, Blocks.SEA_LANTERN.defaultBlockState());
		box(level, px0, y, pz1 + 2, px1, y + 9, pz1 + 3, Blocks.STONE.defaultBlockState());
		box(level, px0 + 3, y + 8, pz1 + 1, px1 - 3, y + 8, pz1 + 1, Blocks.STONE.defaultBlockState());
		for (int x = px0 + 3; x <= px1 - 3; x++) {
			level.setBlock(new BlockPos(x, y + 9, pz1 + 1), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		}

		// lava lake with a lavafall
		int lx0 = x0 + 22, lx1 = x0 + 32, lz0 = cz + 6, lz1 = cz + 16;
		box(level, lx0 - 1, y - 4, lz0 - 1, lx1 + 1, y - 1, lz1 + 1, Blocks.BASALT.defaultBlockState());
		box(level, lx0, y - 3, lz0, lx1, y - 1, lz1, Blocks.LAVA.defaultBlockState());
		box(level, lx0, y, lz1 + 2, lx1, y + 7, lz1 + 3, Blocks.BLACKSTONE.defaultBlockState());
		box(level, lx0 + 3, y + 6, lz1 + 1, lx1 - 3, y + 6, lz1 + 1, Blocks.BLACKSTONE.defaultBlockState());
		for (int x = lx0 + 3; x <= lx1 - 3; x++) {
			level.setBlock(new BlockPos(x, y + 7, lz1 + 1), Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
		}

		// fire, soul fire, campfires and glowing blocks
		int fx = x0 + 37;
		for (int k = 0; k < 3; k++) {
			set(level, fx + k, y - 1, cz + 6, Blocks.NETHERRACK.defaultBlockState());
			set(level, fx + k, y, cz + 6, Blocks.FIRE.defaultBlockState());
			set(level, fx + k, y - 1, cz + 9, Blocks.SOUL_SOIL.defaultBlockState());
			set(level, fx + k, y, cz + 9, Blocks.SOUL_FIRE.defaultBlockState());
		}
		set(level, fx, y, cz + 12, Blocks.CAMPFIRE.defaultBlockState());
		set(level, fx + 2, y, cz + 12, Blocks.SOUL_CAMPFIRE.defaultBlockState());
		box(level, fx, y - 1, cz + 15, fx + 2, y - 1, cz + 16, Blocks.MAGMA_BLOCK.defaultBlockState());

		// end portal and an end gateway
		int ex = x0 + 46, ez = cz + 10;
		for (int k = -1; k <= 1; k++) {
			set(level, ex + k, y, ez - 2, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.EYE, true));
			set(level, ex + k, y, ez + 2, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(BlockStateProperties.EYE, true));
			set(level, ex - 2, y, ez + k, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST).setValue(BlockStateProperties.EYE, true));
			set(level, ex + 2, y, ez + k, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST).setValue(BlockStateProperties.EYE, true));
		}
		box(level, ex - 1, y, ez - 1, ex + 1, y, ez + 1, Blocks.END_PORTAL.defaultBlockState());
		set(level, ex, y - 1, ez + 8, Blocks.BEDROCK.defaultBlockState());
		set(level, ex, y, ez + 8, Blocks.END_GATEWAY.defaultBlockState());
	}

	// ------------------------------------------------------------------------------------------- block library

	/** West of the centre: every full block as a 2-high pillar, then every plant and small block. */
	static void library(ServerLevel level, int cx, int y, int cz) {
		int x0 = cx - 190, x1 = cx - 116, z0 = cz - 40;
		List<Block> cubes = new ArrayList<>();
		List<Block> small = new ArrayList<>();
		BlockPos probe = new BlockPos(cx, y + 60, cz);
		for (Block block : BuiltInRegistries.BLOCK) {
			BlockState state = block.defaultBlockState();
			if (block.asItem() == Items.AIR || SKIP_BLOCKS.contains(id(block)) || id(block).startsWith("infested_")
					|| block instanceof LiquidBlock || multiPart(state)) {
				continue;
			}
			if (state.canOcclude() && !state.hasBlockEntity() && state.isCollisionShapeFullBlock(level, probe)) {
				cubes.add(block);
			} else {
				small.add(block);
			}
		}
		int columns = (x1 - x0) / 3 + 1;
		int rows = (cubes.size() + columns - 1) / columns;
		int smallColumns = (x1 - x0) / 2 + 1;
		int smallRows = (small.size() + smallColumns - 1) / smallColumns;
		int z1 = z0 + rows * 3 + 4 + smallRows * 2 + 2;
		flatten(level, x0 - 2, z0 - 2, x1 + 2, z1, y, Blocks.GRASS_BLOCK.defaultBlockState());

		for (int k = 0; k < cubes.size(); k++) {
			int x = x0 + (k % columns) * 3;
			int z = z0 + (k / columns) * 3;
			set(level, x, y, z, cubes.get(k).defaultBlockState());
			set(level, x, y + 1, z, cubes.get(k).defaultBlockState());
		}
		int gz0 = z0 + rows * 3 + 4;
		int placed = 0;
		int slot = 0;
		for (Block block : small) {
			int x = x0 + (slot % smallColumns) * 2;
			int z = gz0 + (slot / smallColumns) * 2;
			BlockPos pos = new BlockPos(x, y, z);
			if (block.defaultBlockState().canSurvive(level, pos)) {
				level.setBlock(pos, block.defaultBlockState(), FLAGS);
				placed++;
				slot++;
			}
		}
		TwizKit.LOGGER.info("TESTWORLD library: {} full blocks, {} small blocks and plants", cubes.size(), placed);
	}

	// ------------------------------------------------------------------------------------------- mob gallery

	/** South of the centre: a roofed hall with one of every mob, still and silent; water mobs in tanks. */
	static void mobGallery(ServerLevel level, int cx, int y, int cz) {
		List<EntityType<?>> land = new ArrayList<>();
		List<EntityType<?>> water = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
			if (!type.canSummon() || type.getCategory() == MobCategory.MISC || SKIP_MOBS.contains(id)) {
				continue;
			}
			MobCategory category = type.getCategory();
			if (category == MobCategory.WATER_CREATURE || category == MobCategory.WATER_AMBIENT
					|| category == MobCategory.UNDERGROUND_WATER_CREATURE || category == MobCategory.AXOLOTLS) {
				water.add(type);
			} else {
				land.add(type);
			}
		}
		int hx0 = cx - 110, hx1 = cx + 110, hz0 = cz + 40, hz1 = cz + 60;
		flatten(level, hx0, hz0, hx1, hz1, y, Blocks.POLISHED_ANDESITE.defaultBlockState());
		// roof with lights, so nothing burns and you can still see
		box(level, hx0, y + 7, hz0, hx1, y + 7, hz1, Blocks.SMOOTH_STONE.defaultBlockState());
		for (int x = hx0 + 2; x <= hx1; x += 5) {
			for (int z = hz0 + 2; z <= hz1; z += 5) {
				set(level, x, y + 7, z, Blocks.GLOWSTONE.defaultBlockState());
			}
		}
		int aisleZ = (hz0 + hz1) / 2;
		int[] cursor = {hx0 + 2, hx0 + 2};
		int placed = 0;
		for (int pass = 0; pass < 2; pass++) {
			List<EntityType<?>> list = pass == 0 ? land : water;
			for (EntityType<?> type : list) {
				int width = Math.max(3, (int) Math.ceil(type.getWidth()) + 2);
				int row = cursor[0] <= cursor[1] ? 0 : 1;
				int x = cursor[row];
				if (x + width > hx1 - 1) {
					row = 1 - row;
					x = cursor[row];
				}
				cursor[row] = x + width + 1;
				int zNear = row == 0 ? aisleZ - 2 : aisleZ + 2;
				int zFar = row == 0 ? hz0 + 1 : hz1 - 1;
				// dividers between cells
				box(level, x - 1, y, Math.min(zNear, zFar), x - 1, y + 5, Math.max(zNear, zFar), Blocks.GLASS.defaultBlockState());
				box(level, x + width, y, Math.min(zNear, zFar), x + width, y + 5, Math.max(zNear, zFar), Blocks.GLASS.defaultBlockState());
				if (pass == 1) {
					// a tank: glass front and water inside
					box(level, x, y, zNear, x + width - 1, y + 4, zNear, Blocks.GLASS.defaultBlockState());
					int zIn0 = row == 0 ? zFar : zNear + 1;
					int zIn1 = row == 0 ? zNear - 1 : zFar;
					box(level, x, y, zIn0, x + width - 1, y + 4, zIn1, Blocks.WATER.defaultBlockState());
				} else {
					box(level, x, y, zNear, x + width - 1, y, zNear, Blocks.OAK_FENCE.defaultBlockState());
				}
				Entity entity = type.create(level, EntitySpawnReason.COMMAND);
				if (entity == null) {
					continue;
				}
				double ez = (zNear + zFar) / 2.0 + 0.5;
				entity.snapTo(x + width / 2.0, y + (pass == 1 ? 1 : 0), ez, row == 0 ? 0 : 180, 0);
				entity.setSilent(true);
				if (entity instanceof Mob mob) {
					mob.setNoAi(true);
					mob.setPersistenceRequired();
				}
				if (level.addFreshEntity(entity)) {
					placed++;
				}
			}
		}
		TwizKit.LOGGER.info("TESTWORLD mob gallery: {} of {} mobs", placed, land.size() + water.size());
	}
}
