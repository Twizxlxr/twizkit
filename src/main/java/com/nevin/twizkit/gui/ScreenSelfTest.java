package com.nevin.twizkit.gui;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

/** Test runs only: clicks through the settings screen and checks the change is applied. */
public final class ScreenSelfTest {
	private static final int LEFT = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
	private ScreenSelfTest() {
	}

	private static void click(SettingsScreen s, double x, double y, int button) {
		boolean used = s.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)), false);
		TwizKit.LOGGER.info("SELFTEST click {},{} button {} -> handled={}", x, y, button, used);
	}

	public static void run() {
		try {
			boolean before = ConfigManager.get().food.saturationOverlay;
			SettingsScreen s = new SettingsScreen(null);
			s.init(480, 270);
			click(s, 10, 46 + 6 * 18 + 5, LEFT);    // sidebar: "Food" (Visuals, Info, Map, Waypoints, Gear, Items, Food)
			click(s, 138 + 20, 30 + 5, LEFT);       // first row: Saturation Overlay
			click(s, 472 - 2 * 64 + 4 + 5, 270 - 20 - 8 + 5, LEFT); // Apply
			boolean after = ConfigManager.get().food.saturationOverlay;
			TwizKit.LOGGER.info("SELFTEST settings click before={} after={} -> {}", before, after, before != after ? "PASS" : "FAIL");
			ConfigManager.get().food.saturationOverlay = before;
			ConfigManager.save();
			fullbright();
			hudDrag();
			phase3b();
			slotLock();
			sounds();
			saturationContrast();
		} catch (Throwable t) {
			TwizKit.LOGGER.error("SELFTEST crashed", t);
		}
	}

	private static void fullbright() throws java.io.IOException {
		var mc = net.minecraft.client.Minecraft.getInstance();
		double real = mc.options.gamma().get();
		com.nevin.twizkit.feature.Fullbright.toggle(mc);
		double on = mc.options.gamma().get();
		mc.options.save();
		String saved = java.nio.file.Files.readAllLines(mc.gameDirectory.toPath().resolve("options.txt")).stream()
				.filter(l -> l.startsWith("gamma:")).findFirst().orElse("?");
		double afterSave = mc.options.gamma().get();
		com.nevin.twizkit.feature.Fullbright.toggle(mc);
		double off = mc.options.gamma().get();
		TwizKit.LOGGER.info("SELFTEST fullbright real={} on={} saved={} afterSave={} off={} -> {}", real, on, saved, afterSave, off,
				on == 15.0 && afterSave == 15.0 && off == real && saved.equals("gamma:" + real) ? "PASS" : "FAIL");
	}

	private static void hudDrag() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		var editor = new com.nevin.twizkit.hud.HudEditorScreen(null);
		editor.init(480, 270);
		var coords = com.nevin.twizkit.hud.InfoOverlay.ELEMENTS.get(0);
		int[] before = com.nevin.twizkit.hud.HudElements.bounds(coords, mc, 480, 270, true);
		var info = new MouseButtonInfo(LEFT, 0);
		editor.mouseClicked(new MouseButtonEvent(before[0] + 3, before[1] + 3, info), false);
		editor.mouseDragged(new MouseButtonEvent(400, 240, info), 0, 0);
		editor.mouseReleased(new MouseButtonEvent(400, 240, info));
		int[] after = com.nevin.twizkit.hud.HudElements.bounds(coords, mc, 480, 270, true);
		var pos = ConfigManager.get().hudPositions.get(coords.id);
		int[] resized = com.nevin.twizkit.hud.HudElements.bounds(coords, mc, 960, 540, true);
		TwizKit.LOGGER.info("SELFTEST hud drag before={},{} after={},{} saved=anchor {} {} offset {} {} at960x540={},{} -> {}",
				before[0], before[1], after[0], after[1], pos == null ? "?" : pos.anchorX, pos == null ? "?" : pos.anchorY,
				pos == null ? "?" : pos.x, pos == null ? "?" : pos.y, resized[0], resized[1],
				pos != null && pos.anchorX == 1 && pos.anchorY == 1 && after[0] > 300 && 960 - resized[0] == 480 - after[0] ? "PASS" : "FAIL");
		ConfigManager.get().hudPositions.clear();
		ConfigManager.save();
	}

	private static void phase3b() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		var items = net.minecraft.world.item.Items.class;
		boolean guards = com.nevin.twizkit.feature.DurabilityWatch.isGuarded(net.minecraft.world.item.Items.DIAMOND_PICKAXE)
				&& com.nevin.twizkit.feature.DurabilityWatch.isGuarded(net.minecraft.world.item.Items.NETHERITE_SPEAR)
				&& !com.nevin.twizkit.feature.DurabilityWatch.isGuarded(net.minecraft.world.item.Items.IRON_PICKAXE)
				&& !com.nevin.twizkit.feature.DurabilityWatch.isGuarded(net.minecraft.world.item.Items.SHEARS)
				&& !com.nevin.twizkit.feature.DurabilityWatch.isGuarded(net.minecraft.world.item.Items.DIAMOND_HELMET);
		TwizKit.LOGGER.info("SELFTEST guarded tools -> {}", guards ? "PASS" : "FAIL");

		var image = java.util.Optional.<net.minecraft.world.inventory.tooltip.TooltipComponent>of(new com.nevin.twizkit.feature.FoodTooltip(5, 6.0F));
		String tooltip;
		try {
			var client = net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent.create(image.orElseThrow());
			tooltip = client.getClass().getSimpleName() + " w=" + client.getWidth(mc.font);
		} catch (RuntimeException e) {
			tooltip = "error " + e;
		}
		TwizKit.LOGGER.info("SELFTEST food tooltip image={} client={} -> {}", image, tooltip, tooltip.startsWith("Client") ? "PASS" : "FAIL");

		int[] armor = com.nevin.twizkit.hud.HudElements.bounds(com.nevin.twizkit.hud.ArmorHudElement.INSTANCE, mc, 480, 270, true);
		TwizKit.LOGGER.info("SELFTEST armor hud preview bounds={} -> {}", armor == null ? "none" : java.util.Arrays.toString(armor),
				armor != null && armor[2] == 82 && armor[1] == 270 - 22 ? "PASS" : "FAIL");
	}

	private static void slotLock() {
		var locks = ConfigManager.get().slotLocks;
		String here = com.nevin.twizkit.feature.SlotLock.context();
		locks.put(here, new java.util.ArrayList<>(java.util.List.of(3, 40)));
		var swap = net.minecraft.world.inventory.ContainerInput.SWAP;
		boolean lockedKey = com.nevin.twizkit.feature.SlotLock.blocks(null, 3, swap, null);
		boolean freeKey = com.nevin.twizkit.feature.SlotLock.blocks(null, 4, swap, null);
		boolean offhand = com.nevin.twizkit.feature.SlotLock.blocks(null, 40, swap, null);
		boolean pickup = com.nevin.twizkit.feature.SlotLock.blocks(null, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, null);
		locks.remove(here);
		TwizKit.LOGGER.info("SELFTEST slot lock context={} swapLocked={} swapFree={} offhand={} pickupNoSlot={} -> {}", here, lockedKey, freeKey, offhand, pickup,
				lockedKey && !freeKey && offhand && !pickup ? "PASS" : "FAIL");
	}

	private static void sounds() {
		var g = (java.util.function.Function<String, String>) path -> com.nevin.twizkit.feature.SoundGroups.groupOf(net.minecraft.resources.Identifier.withDefaultNamespace(path));
		String[][] expect = {{"entity.creeper.primed", "creeper"}, {"entity.piglin.ambient", "piglin"}, {"entity.pig.ambient", "pig"},
				{"entity.ender_dragon.death", "dragon_death"}, {"entity.ender_dragon.growl", "ender_dragon"}, {"entity.wither.spawn", "wither_spawn"},
				{"entity.wither_skeleton.ambient", "skeleton"}, {"block.wooden_door.open", "doors"}, {"block.iron_trapdoor.close", "doors"},
				{"weather.rain.above", "rain"}, {"entity.zombie_horse.ambient", "horse"}, {"entity.zombified_piglin.angry", "piglin"},
				{"entity.generic.explode", "explosions"}, {"ambient.cave", "cave"}};
		StringBuilder wrong = new StringBuilder();
		for (String[] e : expect) {
			if (!e[1].equals(g.apply(e[0]))) {
				wrong.append(e[0]).append("=").append(g.apply(e[0])).append(" ");
			}
		}
		java.util.TreeSet<String> unmatchedMobs = new java.util.TreeSet<>();
		int total = 0;
		int grouped = 0;
		for (var id : net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.keySet()) {
			total++;
			if (com.nevin.twizkit.feature.SoundGroups.groupOf(id) != null) {
				grouped++;
			} else if (id.getPath().startsWith("entity.")) {
				unmatchedMobs.add(id.getPath().split("\\.")[1]);
			}
		}
		ConfigManager.get().sounds.volumes.put("creeper", 0);
		float muted = com.nevin.twizkit.feature.SoundGroups.factor(net.minecraft.resources.Identifier.withDefaultNamespace("entity.creeper.primed"));
		ConfigManager.get().sounds.volumes.remove("creeper");
		TwizKit.LOGGER.info("SELFTEST sounds grouped {}/{} wrong=[{}] creeperMutedFactor={} ungroupedEntitySounds={} -> {}", grouped, total, wrong, muted,
				unmatchedMobs, wrong.isEmpty() && muted == 0.0F ? "PASS" : "FAIL");
	}

	private static void saturationContrast() {
		try (var gold = new com.mojang.blaze3d.platform.NativeImage(9, 9, true); var brown = new com.mojang.blaze3d.platform.NativeImage(9, 9, true)) {
			for (int x = 2; x < 7; x++) {
				for (int y = 2; y < 7; y++) {
					gold.setPixel(x, y, 0xFFE8B923);
					brown.setPixel(x, y, 0xFF8B5A2B);
				}
			}
			int onGold = com.nevin.twizkit.feature.SaturationIcons.autoColorFor(gold);
			int onBrown = com.nevin.twizkit.feature.SaturationIcons.autoColorFor(brown);
			TwizKit.LOGGER.info("SELFTEST saturation contrast goldIcon={} brownIcon={} -> {}", Integer.toHexString(onGold), Integer.toHexString(onBrown),
					onGold == 0xFF4FC3F7 && onBrown == 0xFFFFD640 ? "PASS" : "FAIL");
		}
	}
}
