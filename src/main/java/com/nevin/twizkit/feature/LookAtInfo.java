package com.nevin.twizkit.feature;

import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerDataHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What you are looking at, as a title, an icon and a few info lines. Only uses what the client
 * already knows, so it works on any server (chest or furnace contents are not sent to players).
 */
public final class LookAtInfo {
	public sealed interface Line permits Text, Hearts, Armor {
	}

	public record Text(Component text) implements Line {
	}

	public record Hearts(float health, float max) implements Line {
	}

	public record Armor(int points) implements Line {
	}

	public record Info(ItemStack icon, Component title, List<Line> lines) {
	}

	private static final String[] NOTES = {"F#", "G", "G#", "A", "A#", "B", "C", "C#", "D", "D#", "E", "F"};
	private static final String[] VILLAGER_LEVELS = {"", "Novice", "Apprentice", "Journeyman", "Expert", "Master"};

	private LookAtInfo() {
	}

	private static ModConfig.LookAt cfg() {
		return ConfigManager.get().lookAt;
	}

	private static Text gray(String text) {
		return new Text(Component.literal(text).withStyle(ChatFormatting.GRAY));
	}

	/** Example shown in the HUD layout editor when you are not looking at anything. */
	public static Info sample() {
		List<Line> lines = new ArrayList<>();
		lines.add(new Text(Component.literal("\u2714 Axe").withStyle(ChatFormatting.GREEN)));
		lines.add(gray("Growth: Mature"));
		return new Info(ItemStack.EMPTY, Component.literal("Look-at Info"), lines);
	}

	public static Info current(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			return null;
		}
		if (cfg().hideInScreens && mc.gui.screen() != null) {
			return null;
		}
		HitResult hit = mc.hitResult;
		if (cfg().fluids) {
			HitResult fluidHit = mc.player.pick(mc.player.blockInteractionRange(), 1.0F, true);
			if (fluidHit instanceof BlockHitResult bhr && fluidHit.getType() == HitResult.Type.BLOCK) {
				FluidState fluid = mc.level.getFluidState(bhr.getBlockPos());
				boolean closer = hit == null || hit.getType() == HitResult.Type.MISS
						|| fluidHit.getLocation().distanceToSqr(mc.player.getEyePosition()) < hit.getLocation().distanceToSqr(mc.player.getEyePosition()) - 1.0E-4;
				if (!fluid.isEmpty() && closer) {
					return fluidInfo(fluid);
				}
			}
		}
		if (hit instanceof EntityHitResult entityHit) {
			return entityInfo(mc, entityHit.getEntity());
		}
		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			BlockState state = mc.level.getBlockState(blockHit.getBlockPos());
			if (!state.isAir()) {
				return blockInfo(mc, state, blockHit.getBlockPos());
			}
		}
		return null;
	}

	private static Info fluidInfo(FluidState fluid) {
		var bucketItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(fluid.getType().getBucket());
		ItemStack bucket = bucketItem == null ? ItemStack.EMPTY : new ItemStack(bucketItem);
		Component name = fluid.createLegacyBlock().getBlock().getName();
		List<Line> lines = new ArrayList<>();
		lines.add(gray(fluid.isSource() ? "Source" : "Flowing"));
		return new Info(bucket.is(Items.AIR) ? ItemStack.EMPTY : bucket, name, lines);
	}

	// ---------------------------------------------------------------- blocks

	private static Info blockInfo(Minecraft mc, BlockState state, BlockPos pos) {
		ItemStack icon = ItemStack.EMPTY;
		try {
			icon = state.getCloneItemStack(mc.level, pos, false);
		} catch (RuntimeException ignored) {
			// some blocks need data the client does not have; the name is enough
		}
		// The block's own name: "Wheat Crops", not the "Wheat Seeds" you would pick up.
		Component title = state.getBlock().getName();
		List<Line> lines = new ArrayList<>();
		if (cfg().harvestInfo) {
			Line harvest = harvestLine(mc, state, pos);
			if (harvest != null) {
				lines.add(harvest);
			}
		}
		if (cfg().blockDetails) {
			addBlockDetails(state, lines, Keybinds.LOOK_DETAILS.isDown());
		}
		return new Info(icon, title, lines);
	}

	private static Line harvestLine(Minecraft mc, BlockState state, BlockPos pos) {
		if (state.getDestroySpeed(mc.level, pos) < 0) {
			return new Text(Component.literal("Unbreakable").withStyle(ChatFormatting.DARK_RED));
		}
		String tool = state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "Pickaxe"
				: state.is(BlockTags.MINEABLE_WITH_AXE) ? "Axe"
				: state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "Shovel"
				: state.is(BlockTags.MINEABLE_WITH_HOE) ? "Hoe"
				: state.is(BlockTags.SWORD_EFFICIENT) ? "Sword" : null;
		String tier = state.is(BlockTags.NEEDS_DIAMOND_TOOL) ? "Diamond"
				: state.is(BlockTags.NEEDS_IRON_TOOL) ? "Iron"
				: state.is(BlockTags.NEEDS_STONE_TOOL) ? "Stone" : null;
		boolean needsTool = state.requiresCorrectToolForDrops();
		boolean canHarvest = !needsTool || mc.player.getMainHandItem().isCorrectToolForDrops(state);
		if (tool == null && !needsTool) {
			return null;
		}
		String what = tool == null ? "Needs the right tool" : (tier != null ? tier + " " + tool + " or better" : tool);
		return canHarvest
				? new Text(Component.literal("\u2714 " + what).withStyle(ChatFormatting.GREEN))
				: new Text(Component.literal("\u2716 " + (needsTool ? "Needs " : "") + what).withStyle(ChatFormatting.RED));
	}

	private static void addBlockDetails(BlockState state, List<Line> lines, boolean showAll) {
		Set<String> shown = new HashSet<>();
		for (Property<?> property : state.getProperties()) {
			String name = property.getName();
			Comparable<?> value = state.getValue(property);
			String line = switch (name) {
				case "age" -> {
					if (property instanceof IntegerProperty ip) {
						int max = ip.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(1);
						int age = (Integer) value;
						yield age >= max ? "Growth: Mature" : "Growth: " + (100 * age / Math.max(1, max)) + "%";
					}
					yield null;
				}
				case "power" -> "Redstone power: " + value;
				case "delay" -> "Delay: " + value + (Integer.valueOf(1).equals(value) ? " tick" : " ticks");
				case "mode" -> "Mode: " + capitalize(value.toString());
				case "honey_level" -> "Honey: " + value + " / 5";
				case "bites" -> "Slices left: " + (7 - (Integer) value);
				case "charges" -> "Charges: " + value + " / 4";
				case "note" -> "Note: " + NOTES[(Integer) value % 12] + " (" + value + ")";
				case "level" -> {
					if (property instanceof IntegerProperty ip && !state.getFluidState().isSource()) {
						int max = ip.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(1);
						yield "Level: " + value + " / " + max;
					}
					yield null;
				}
				case "powered" -> Boolean.TRUE.equals(value) ? "Powered" : "Not powered";
				case "lit" -> Boolean.TRUE.equals(value) ? "Lit" : "Not lit";
				default -> null;
			};
			if (line != null) {
				lines.add(gray(line));
				shown.add(name);
			}
		}
		if (showAll) {
			for (Property<?> property : state.getProperties()) {
				if (!shown.contains(property.getName())) {
					lines.add(new Text(Component.literal(property.getName() + ": " + state.getValue(property)).withStyle(ChatFormatting.DARK_GRAY)));
				}
			}
		}
	}

	// ---------------------------------------------------------------- entities

	private static Info entityInfo(Minecraft mc, Entity entity) {
		ItemStack icon = ItemStack.EMPTY;
		if (entity instanceof ItemEntity itemEntity) {
			icon = itemEntity.getItem();
		} else if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
			icon = frame.getItem();
		} else {
			icon = SpawnEggItem.byId(entity.getType()).map(holder -> new ItemStack(holder)).orElse(ItemStack.EMPTY);
		}
		List<Line> lines = new ArrayList<>();
		ModConfig.LookAt c = cfg();
		boolean details = Keybinds.LOOK_DETAILS.isDown();

		if (entity instanceof LivingEntity living) {
			if (c.health) {
				float max = living.getMaxHealth();
				if (c.healthAsNumbers || max > 40) {
					lines.add(new Text(Component.literal(String.format(Locale.ROOT, "\u2764 %.1f / %.0f", living.getHealth(), max)).withStyle(ChatFormatting.RED)));
				} else {
					lines.add(new Hearts(living.getHealth(), max));
				}
			}
			if (c.armor && living.getArmorValue() > 0) {
				lines.add(new Armor(living.getArmorValue()));
			}
			if (living.isBaby()) {
				lines.add(gray("Baby"));
			}
		}
		if (entity instanceof AbstractHorse horse && c.horseStats) {
			double speed = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
			double jump = horse.getAttributeValue(Attributes.JUMP_STRENGTH);
			double height = -0.1817584952 * jump * jump * jump + 3.689713992 * jump * jump + 2.128599134 * jump - 0.343930367;
			lines.add(gray(String.format(Locale.ROOT, "Speed: %.1f blocks/s", speed)));
			if (jump > 0) {
				lines.add(gray(String.format(Locale.ROOT, "Jump: %.1f blocks", height)));
			}
		}
		if (entity instanceof VillagerDataHolder villager && c.villagerInfo) {
			VillagerData data = villager.getVillagerData();
			String job = data.profession().value().name().getString();
			int level = Math.clamp(data.level(), 1, 5);
			lines.add(gray(job + (job.isEmpty() || job.equalsIgnoreCase("none") ? "" : " - " + VILLAGER_LEVELS[level])));
		}
		if (entity instanceof OwnableEntity ownable && c.ownerInfo) {
			EntityReference<LivingEntity> ref = ownable.getOwnerReference();
			if (ref != null) {
				lines.add(gray("Owner: " + ownerName(mc, ownable, ref)));
			}
		}
		if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
			lines.add(gray("Holds: " + frame.getItem().getHoverName().getString()));
		}
		if (entity instanceof ItemEntity itemEntity && itemEntity.getItem().getCount() > 1) {
			lines.add(gray("x" + itemEntity.getItem().getCount()));
		}
		if (details && entity instanceof LivingEntity living) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				ItemStack stack = living.getItemBySlot(slot);
				if (!stack.isEmpty()) {
					lines.add(new Text(Component.literal("\u2022 " + stack.getHoverName().getString()).withStyle(ChatFormatting.DARK_GRAY)));
				}
			}
		}
		return new Info(icon, entity.getDisplayName(), lines);
	}

	private static String ownerName(Minecraft mc, OwnableEntity ownable, EntityReference<LivingEntity> ref) {
		LivingEntity owner = ownable.getOwner();
		if (owner != null) {
			return owner.getName().getString();
		}
		if (mc.getConnection() != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(ref.getUUID());
			if (info != null) {
				return info.getProfile().name();
			}
		}
		return "someone offline";
	}

	private static String capitalize(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase(Locale.ROOT);
	}

	// ---------------------------------------------------------------- keys

	public static void tick(Minecraft mc) {
		while (Keybinds.LOOK_TOGGLE.consumeClick()) {
			cfg().enabled = !cfg().enabled;
			ConfigManager.save();
			message(mc, "Look-at info", cfg().enabled);
		}
		while (Keybinds.LOOK_FLUIDS.consumeClick()) {
			cfg().fluids = !cfg().fluids;
			ConfigManager.save();
			message(mc, "Look-at info for fluids", cfg().fluids);
		}
	}

	private static void message(Minecraft mc, String what, boolean on) {
		MutableComponent text = Component.literal(what + ": ")
				.append(on ? Component.literal("On").withStyle(ChatFormatting.GREEN) : Component.literal("Off").withStyle(ChatFormatting.RED));
		mc.gui.hud.setOverlayMessage(text, false);
	}
}
