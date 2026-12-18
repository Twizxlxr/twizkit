package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sound manager: every Minecraft sound is sorted into a group (a mob, a block, weather...) and
 * each group has its own volume. Matching is by sound name, for example "entity.creeper.primed".
 * A pattern ending in "." or a full name must match the start; a pattern starting with "*" may
 * appear anywhere in the name.
 */
public final class SoundGroups {
	public record Group(String id, String label, boolean mob, List<String> patterns) {
		boolean matches(String path) {
			for (String p : patterns) {
				if (p.startsWith("*") ? path.contains(p.substring(1)) : path.startsWith(p)) {
					return true;
				}
			}
			return false;
		}
	}

	private static Group mob(String id, String label, String... patterns) {
		return new Group(id, label, true, List.of(patterns));
	}

	private static Group world(String id, String label, String... patterns) {
		return new Group(id, label, false, List.of(patterns));
	}

	/** In matching order: the first group that matches a sound wins. */
	public static final List<Group> ALL = List.of(
			// special single sounds first, so they win over their mob's group
			mob("dragon_death", "Ender Dragon Death Sound", "entity.ender_dragon.death"),
			mob("wither_spawn", "Wither Spawn Sound", "entity.wither.spawn"),

			mob("allay", "Allays", "entity.allay."),
			mob("armadillo", "Armadillos", "entity.armadillo."),
			mob("axolotl", "Axolotls", "entity.axolotl."),
			mob("bat", "Bats", "entity.bat."),
			mob("bee", "Bees", "entity.bee."),
			mob("blaze", "Blazes", "entity.blaze."),
			mob("breeze", "Breezes", "entity.breeze."),
			mob("camel", "Camels", "entity.camel.", "entity.camel_husk."),
			mob("cat", "Cats & Ocelots", "entity.cat.", "entity.cat_", "entity.baby_cat.", "entity.ocelot."),
			mob("chicken", "Chickens", "entity.chicken.", "entity.chicken_", "entity.baby_chicken."),
			mob("copper_golem", "Copper Golems", "entity.copper_golem"),
			mob("cow", "Cows & Mooshrooms", "entity.cow.", "entity.cow_", "entity.mooshroom."),
			mob("creaking", "Creakings", "entity.creaking.", "block.creaking_heart."),
			mob("creeper", "Creepers", "entity.creeper."),
			mob("dolphin", "Dolphins", "entity.dolphin."),
			mob("ender_dragon", "Ender Dragon", "entity.ender_dragon."),
			mob("enderman", "Endermen", "entity.enderman."),
			mob("fish", "Fish", "entity.cod.", "entity.salmon.", "entity.tropical_fish.", "entity.puffer_fish.", "entity.fish."),
			mob("fox", "Foxes", "entity.fox."),
			mob("frog", "Frogs", "entity.frog."),
			mob("ghast", "Ghasts", "entity.ghast."),
			mob("happy_ghast", "Happy Ghasts", "entity.happy_ghast.", "entity.ghastling.", "block.dried_ghast."),
			mob("goat", "Goats", "entity.goat."),
			mob("guardian", "Guardians", "entity.guardian.", "entity.elder_guardian."),
			mob("hoglin", "Hoglins & Zoglins", "entity.hoglin.", "entity.zoglin."),
			mob("horse", "Horses, Donkeys & Mules", "entity.horse.", "entity.baby_horse.", "entity.donkey.", "entity.mule.",
					"entity.skeleton_horse.", "entity.zombie_horse."),
			mob("illager", "Illagers", "entity.pillager.", "entity.vindicator.", "entity.evoker.", "entity.evoker_fangs.", "entity.illusioner."),
			mob("iron_golem", "Iron Golems", "entity.iron_golem."),
			mob("llama", "Llamas", "entity.llama."),
			mob("nautilus", "Nautiluses", "entity.nautilus.", "entity.baby_nautilus.", "entity.zombie_nautilus."),
			mob("panda", "Pandas", "entity.panda."),
			mob("parrot", "Parrots", "entity.parrot."),
			mob("phantom", "Phantoms", "entity.phantom."),
			mob("pig", "Pigs", "entity.pig.", "entity.pig_", "entity.baby_pig."),
			mob("piglin", "Piglins", "entity.piglin.", "entity.piglin_brute.", "entity.zombified_piglin."),
			mob("player", "Players", "entity.player."),
			mob("polar_bear", "Polar Bears", "entity.polar_bear."),
			mob("rabbit", "Rabbits", "entity.rabbit."),
			mob("ravager", "Ravagers", "entity.ravager."),
			mob("sheep", "Sheep", "entity.sheep."),
			mob("shulker", "Shulkers", "entity.shulker.", "entity.shulker_bullet."),
			mob("silverfish", "Silverfish & Endermites", "entity.silverfish.", "entity.endermite."),
			mob("skeleton", "Skeletons", "entity.skeleton.", "entity.stray.", "entity.wither_skeleton.", "entity.bogged.", "entity.parched."),
			mob("slime", "Slimes & Magma Cubes", "entity.slime.", "entity.magma_cube."),
			mob("sniffer", "Sniffers", "entity.sniffer.", "block.sniffer_egg."),
			mob("snow_golem", "Snow Golems", "entity.snow_golem."),
			mob("spider", "Spiders", "entity.spider."),
			mob("squid", "Squids", "entity.squid.", "entity.glow_squid."),
			mob("strider", "Striders", "entity.strider."),
			mob("sulfur_cube", "Sulfur Cubes", "entity.sulfur_cube.", "entity.small_sulfur_cube."),
			mob("tadpole", "Tadpoles", "entity.tadpole."),
			mob("turtle", "Turtles", "entity.turtle."),
			mob("vex", "Vexes", "entity.vex."),
			mob("villager", "Villagers & Traders", "entity.villager.", "entity.wandering_trader."),
			mob("warden", "Wardens", "entity.warden."),
			mob("witch", "Witches", "entity.witch."),
			mob("wither", "Wither", "entity.wither."),
			mob("wolf", "Wolves", "entity.wolf.", "entity.wolf_", "entity.baby_wolf."),
			mob("zombie", "Zombies", "entity.zombie.", "entity.husk.", "entity.drowned.", "entity.zombie_villager."),

			world("rain", "Rain", "weather.rain"),
			world("thunder", "Thunder", "entity.lightning_bolt."),
			world("chests", "Chests & Barrels", "block.chest.", "block.ender_chest.", "block.barrel.", "block.copper_chest", "block.shulker_box."),
			world("explosions", "Explosions", "entity.generic.explode", "entity.tnt.", "entity.dragon_fireball.explode", "entity.wind_charge."),
			world("dispensers", "Dispensers, Droppers & Crafters", "block.dispenser.", "block.crafter."),
			world("minecarts", "Minecarts", "entity.minecart."),
			world("fire", "Fire & Campfires", "block.fire.", "block.campfire."),
			world("lava", "Lava", "block.lava."),
			world("portals", "Portals", "block.portal.", "block.end_portal.", "block.end_portal_frame.", "block.end_gateway."),
			world("water", "Water", "block.water.", "block.bubble_column.", "ambient.underwater."),
			world("consumables", "Eating & Drinking", "entity.generic.eat", "entity.generic.drink", "item.honey_bottle.drink"),
			world("sculk_sensor", "Sculk Sensors", "block.sculk_sensor."),
			world("sculk_shrieker", "Sculk Shriekers", "block.sculk_shrieker."),
			world("pistons", "Pistons", "block.piston."),
			world("doors", "Doors, Trapdoors & Gates", "*door.", "*fence_gate."),
			world("note_blocks", "Note Blocks", "block.note_block."),
			world("anvils", "Anvils", "block.anvil."),
			world("bells", "Bells", "block.bell."),
			world("beacons", "Beacons & Conduits", "block.beacon.", "block.conduit."),
			world("raids", "Raid Horns", "event.raid."),
			world("cave", "Cave Sounds", "ambient.cave"),
			world("nether_ambience", "Nether Ambience", "ambient.basalt_deltas", "ambient.crimson_forest", "ambient.nether_wastes",
					"ambient.soul_sand_valley", "ambient.warped_forest")
	);

	private static final Map<Identifier, String> CACHE = new HashMap<>();
	private static final String NONE = "";

	private SoundGroups() {
	}

	/** Which group a sound belongs to, or null if it is not managed. */
	public static String groupOf(Identifier sound) {
		String id = CACHE.computeIfAbsent(sound, s -> {
			if (!"minecraft".equals(s.getNamespace())) {
				return NONE;
			}
			for (Group g : ALL) {
				if (g.matches(s.getPath())) {
					return g.id();
				}
			}
			return NONE;
		});
		return id.isEmpty() ? null : id;
	}

	/** Volume multiplier for a sound: 1 when its group is untouched. */
	public static float factor(Identifier sound) {
		String group = groupOf(sound);
		if (group == null) {
			return 1.0F;
		}
		Integer percent = ConfigManager.get().sounds.volumes.get(group);
		return percent == null ? 1.0F : Math.clamp(percent / 100.0F, 0.0F, 1.0F);
	}
}
