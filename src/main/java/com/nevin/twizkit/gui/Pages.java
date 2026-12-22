package com.nevin.twizkit.gui;

import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.config.ModConfig.*;
import com.nevin.twizkit.gui.options.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;

import java.util.List;

import static com.nevin.twizkit.gui.options.SliderOption.*;

/** Everything shown in the settings screen, page by page. */
public final class Pages {
	private Pages() {
	}

	public static List<Page> build(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		List<Page> pages = new java.util.ArrayList<>(List.of(
				new Page("Visuals", true)
						.group("Lighting",
								new BoolOption("Remove Darkness Effect", "The Warden's Darkness effect never darkens your screen, with or without shaders. Fullbright is on its own key (Right Ctrl).",
										c -> c.lighting.removeDarkness, (c, v) -> c.lighting.removeDarkness = v))
						.group("Fog",
								new BoolOption("Terrain Fog", "Distance fog in the open world. Shader packs draw their own fog, so this may do nothing while shaders are on.",
										c -> c.fog.atmospheric, (c, v) -> c.fog.atmospheric = v),
								new BoolOption("Liquid Fog", "Fog under water, in lava and in powder snow.",
										c -> c.fog.water, (c, v) -> {
											c.fog.water = v;
											c.fog.lava = v;
											c.fog.powderSnow = v;
										}),
								new BoolOption("Blindness Fog", "Fog from the Blindness effect.",
										c -> c.fog.blindness, (c, v) -> c.fog.blindness = v))
						.group("First Person",
								SliderOption.ofInt("Fire Height", "Moves the burning overlay down so you can see more.",
										-100, 0, 1, SliderOption::signed, c -> c.overlays.fireHeight, (c, v) -> c.overlays.fireHeight = v),
								SliderOption.ofInt("Shield Height", "Moves the shield in first person. Negative values move it down.",
										-50, 20, 1, SliderOption::signed, c -> c.overlays.shieldHeight, (c, v) -> c.overlays.shieldHeight = v),
								SliderOption.ofInt("Totem Height", "Moves a held Totem of Undying. Negative values move it down, out of your view.",
										-50, 20, 1, SliderOption::signed, c -> c.overlays.totemHeight, (c, v) -> c.overlays.totemHeight = v),
								SliderOption.ofInt("Totem Pop Size", "Size of the Totem of Undying animation. 100% is vanilla.",
										10, 100, 5, SliderOption::percent, c -> c.overlays.totemSizePercent, (c, v) -> c.overlays.totemSizePercent = v))
						.group("Screen",
								new BoolOption("Pumpkin Overlay", "The view-blocking overlay while wearing a carved pumpkin.",
										c -> c.overlays.pumpkinOverlay, (c, v) -> c.overlays.pumpkinOverlay = v),
								new BoolOption("Elder Guardian Overlay", "The ghost that appears when an Elder Guardian gives you Mining Fatigue.",
										c -> c.overlays.elderGuardianOverlay, (c, v) -> c.overlays.elderGuardianOverlay = v),
								new BoolOption("Target Indicator", "Changes the crosshair while you're aiming at something you can hit.",
										c -> c.crosshair.enabled, (c, v) -> c.crosshair.enabled = v))
						.group("Block Outline",
								new EnumOption<>("Outline", "Vanilla: untouched, so a shader pack's own outline still applies. Off: no outline. Rainbow: flowing colours. Select Color: the colour below. Versatile: light on dark blocks, dark on light blocks. All except Vanilla work with shaders.",
										ModConfig.OutlineMode.values(), e -> e.label, c -> c.outline.mode, (c, v) -> c.outline.mode = v),
								new EnumOption<>("Outline Colour", "The colour used by the Select Color outline.",
										OutlineColour.values(), e -> e.label, OutlineColour::of, (c, v) -> v.apply(c))),

				new Page("Info", true)
						.group(null,
								new ButtonOption("HUD Layout", "Drag the info lines, minimap, armor HUD, look-at panel and restart countdown where you want them.",
										"Edit Layout", () -> mc.gui.setScreen(new com.nevin.twizkit.hud.HudEditorScreen(screen))))
						.group("Info Overlay",
								new BoolOption("Info Overlay", "Shows the info lines you pick below.",
										c -> c.info.enabled, (c, v) -> c.info.enabled = v),
								info("Coordinates", "Your X, Y and Z position.", i -> i.coordinates, (i, v) -> i.coordinates = v),
								info("Nether / Overworld Coordinates", "Where you'd be in the other dimension. Handy for portal linking.", i -> i.otherDimension, (i, v) -> i.otherDimension = v),
								info("Direction", "The way you're facing.", i -> i.direction, (i, v) -> i.direction = v),
								info("FPS", "Frames per second.", i -> i.fps, (i, v) -> i.fps = v),
								info("Ping", "Your connection delay to the server.", i -> i.ping, (i, v) -> i.ping = v),
								info("Biome", "The biome you're standing in.", i -> i.biome, (i, v) -> i.biome = v),
								info("Light Level", "Block light and sky light where you stand. Mobs spawn at block light 0.", i -> i.light, (i, v) -> i.light = v),
								info("Speed", "How fast you're moving, in blocks per second.", i -> i.speed, (i, v) -> i.speed = v),
								info("In-Game Time", "The day number and in-game clock.", i -> i.worldTime, (i, v) -> i.worldTime = v),
								info("Real Time", "The time on your computer.", i -> i.clock, (i, v) -> i.clock = v),
								info("Chunk", "The chunk you're in.", i -> i.chunk, (i, v) -> i.chunk = v))
						.group("Look-at Info",
								new BoolOption("Look-at Info", "A panel showing the block or creature you're looking at. Hold Left Shift for more detail.",
										c -> c.lookAt.enabled, (c, v) -> c.lookAt.enabled = v)),

				new Page("Map", true)
						.group("Minimap",
								new BoolOption("Minimap", "A small surface map in the corner: no caves and no mobs. Shows your waypoints. Press Z to zoom; move it in HUD Layout.",
										c -> c.minimap.enabled, (c, v) -> c.minimap.enabled = v),
								new EnumOption<>("Shape", "Round or square.",
										ModConfig.MapShape.values(), e -> e.label, c -> c.minimap.shape, (c, v) -> c.minimap.shape = v),
								SliderOption.ofInt("Size", "How many chunks the minimap shows from side to side. More chunks make it bigger on screen. Zooming out (Z) shows twice as many.",
										com.nevin.twizkit.feature.Minimap.MIN_CHUNKS, com.nevin.twizkit.feature.Minimap.MAX_CHUNKS, 1, v -> (int) v + " chunks",
										c -> com.nevin.twizkit.feature.Minimap.sizeChunks(), (c, v) -> c.minimap.size = v * 16),
								SliderOption.ofInt("Border", "How thick the dark edge around the minimap is. 0: no border.",
										0, 4, 1, v -> (int) v + " px", c -> c.minimap.border, (c, v) -> c.minimap.border = v),
								new BoolOption("Turn With You", "The map turns so the way you face is always up. Off: north is always up.",
										c -> c.minimap.rotate, (c, v) -> c.minimap.rotate = v))
						.group("You & Other Players",
								new EnumOption<>("Your Marker", "How you're shown on the maps. The arrow points the way you face; the others stay still.",
										ModConfig.MarkerStyle.values(), e -> e.label, c -> c.minimap.marker, (c, v) -> c.minimap.marker = v),
								SliderOption.ofInt("Marker Size", "How big your marker is on the minimap. The world map draws it a little bigger.",
										4, 16, 1, v -> (int) v + " px", c -> c.minimap.markerSize, (c, v) -> c.minimap.markerSize = v),
								new BoolOption("Players", "Other players' faces on the minimap and world map. Only players the server already shows you (ones you could see in game); no mobs or items.",
										c -> c.minimap.players, (c, v) -> c.minimap.players = v),
								SliderOption.ofInt("Player Icon Size", "How big other players' faces are on the minimap.",
										4, 16, 1, v -> (int) v + " px", c -> c.minimap.playerIconSize, (c, v) -> c.minimap.playerIconSize = v))
						.group("On The Maps",
								new BoolOption("Trail", "A faint dotted line of where you've walked this session, to find your way back out of a cave or home.",
										c -> c.minimap.trail, (c, v) -> c.minimap.trail = v),
								new BoolOption("Portal Memory", "Remembers each Nether portal you go through and where it took you, and shows both ends on the maps. The world map also shows the matching Nether or Overworld spot under your cursor, for building linked portals.",
										c -> c.minimap.portals, (c, v) -> c.minimap.portals = v),
								new BoolOption("Texture Colours", "Each block takes the colour of its real texture (and your resource pack), so paths, deepslate and stone bricks look like themselves. Off: vanilla map colours. Applies to newly mapped areas.",
										c -> c.minimap.textureColors, (c, v) -> c.minimap.textureColors = v),
								new BoolOption("Day and Night", "The maps get darker at night and in storms, like the world.",
										c -> c.minimap.dayNight, (c, v) -> c.minimap.dayNight = v))
						.group("World Map",
								new BoolOption("World Map", "Remembers everywhere you explore, for the full-screen map (M). It can also import your Xaero World Map.",
										c -> c.minimap.worldMap, (c, v) -> c.minimap.worldMap = v),
								new ButtonOption("Open World Map", "Drag to move, scroll to zoom, right-click to add a waypoint. Key: M.",
										"Open", () -> mc.gui.setScreen(new WorldMapScreen(screen)))),

				new Page("Waypoints", true)
						.group(null,
								new ButtonOption("Waypoint List", "All waypoints for this server or world. Keys: B to add, U for the list.",
										"Open List", () -> mc.gui.setScreen(new WaypointListScreen(screen))),
								new BoolOption("Show Waypoints", "Draw waypoints over the world, visible through walls.",
										c -> c.waypoints.enabled, (c, v) -> c.waypoints.enabled = v),
								new BoolOption("Death Waypoint", "Marks where you die, puts the coordinates in chat, and counts down until your dropped items despawn.",
										c -> c.waypoints.deathWaypoints, (c, v) -> c.waypoints.deathWaypoints = v)),

				new Page("Gear", true)
						.group("Armor HUD",
								new BoolOption("Armor HUD", "Your armor next to the hotbar, with a warning when a piece is about to break.",
										c -> c.armorHud.enabled, (c, v) -> c.armorHud.enabled = v),
								new EnumOption<>("Durability", "How armor durability is shown.",
										DurabilityDisplay.values(), e -> e.label, c -> c.armorHud.durabilityDisplay, (c, v) -> c.armorHud.durabilityDisplay = v))
						.group("Tools",
								new BoolOption("Durability Warning", "A red icon and a sound when a hotbar item is about to break.",
										c -> c.durability.warningEnabled, (c, v) -> c.durability.warningEnabled = v),
								new BoolOption("Stop Before Breaking", "Diamond and netherite tools and weapons stop working when nearly broken. Hold Left Alt to use them anyway.",
										c -> c.durability.stopEnabled, (c, v) -> c.durability.stopEnabled = v))
						.group("Slot Lock",
								new BoolOption("Slot Lock", "Press N over a slot to lock it: its item can't be dropped, moved or thrown until you unlock it. Saved per server.",
										c -> c.slotLock.enabled, (c, v) -> c.slotLock.enabled = v),
								new ButtonOption("Unlock All Here", "Removes every slot lock on this server or world.",
										"Unlock All", com.nevin.twizkit.feature.SlotLock::clearHere)),

				new Page("Items", true)
						.group("Item List & Recipes",
								new BoolOption("Item List", "A searchable list of every item next to your inventory and crafting table. Click an item to see how to make it.",
										c -> c.recipes.enabled, (c, v) -> c.recipes.enabled = v),
								SliderOption.ofInt("Width", "The most columns the item list may use. It sits against the right edge of the screen.",
										3, 20, 1, v -> SliderOption.plain(v) + " columns", c -> c.recipes.maxColumns, (c, v) -> c.recipes.maxColumns = v))
						.group("Tooltips",
								new BoolOption("Shulker Box Preview", "Point at a shulker box in any inventory to see everything inside it, slot by slot.",
										c -> c.helpers.shulkerPreview, (c, v) -> c.helpers.shulkerPreview = v))
						.group("Find Item",
								new BoolOption("Chest Memory", "Remembers what's in the chests, barrels, shulker boxes and ender chest you open, so you can search for items. Press H to search.",
										c -> c.helpers.chestMemory, (c, v) -> c.helpers.chestMemory = v),
								new ButtonOption("Find Item", "Search the containers you've opened on this server or world. Key: H.",
										"Search", () -> mc.gui.setScreen(new ChestSearchScreen(screen))),
								new ButtonOption("Forget Chests Here", "Clears the remembered containers for this server or world.",
										"Forget All", com.nevin.twizkit.feature.ChestMemory::forgetHere)),

				new Page("Food", true)
						.group(null,
								new BoolOption("Saturation Overlay", "Shows your saturation on the hunger bar, in your resource pack's style.",
										c -> c.food.saturationOverlay, (c, v) -> c.food.saturationOverlay = v),
								new BoolOption("Food & Health Preview", "Shows the hunger and health the food you're holding would give you.",
										c -> c.food.heldFoodPreview, (c, v) -> c.food.heldFoodPreview = v),
								new BoolOption("Food Values In Tooltips", "Hunger and saturation in food tooltips.",
										c -> c.food.tooltipValues, (c, v) -> c.food.tooltipValues = v),
								new BoolOption("Exhaustion Bar", "A faint bar behind the hunger bar showing how close you are to losing hunger. Singleplayer only.",
										c -> c.food.exhaustionUnderlay, (c, v) -> c.food.exhaustionUnderlay = v)),

				new Page("Zoom", true)
						.group(null,
								new SliderOption("Zoom Amount", "How far the zoom key (C) zooms in.",
										1, 10, 0.5, SliderOption::times, c -> c.zoom.initialZoom, (c, v) -> c.zoom.initialZoom = v),
								new BoolOption("Smooth Zoom", "Zoom glides in and out. Off: instant.",
										c -> c.zoom.smooth, (c, v) -> c.zoom.smooth = v),
								new BoolOption("Scroll To Zoom", "Scroll while zoomed to zoom further in or out.",
										c -> c.zoom.scrollZoom, (c, v) -> c.zoom.scrollZoom = v)),

				new Page("Chat", true)
						.group(null,
								new EnumOption<>("Timestamps", "The time before each chat message.",
										Timestamps.values(), e -> e.label, Timestamps::of, (c, v) -> v.apply(c)),
								new BoolOption("Stack Repeated Messages", "The same message again shows as (x2), (x3)... instead of filling chat.",
										c -> c.chat.stackRepeats, (c, v) -> c.chat.stackRepeats = v),
								new BoolOption("Keep Chat When Leaving", "Chat stays when you leave a server or world, instead of being wiped.",
										c -> c.chat.keepOnLeave, (c, v) -> c.chat.keepOnLeave = v),
								new ButtonOption("Text Formatter", "Colours, gradients, fonts and symbols for chat and /nick. Also the Aa button in chat.",
										"Open", () -> mc.gui.setScreen(new TextFormatterScreen(screen)))),

				new Page("Servers", true)
						.group("Server List",
								new BoolOption("Live Server Status", "The multiplayer list re-checks servers by itself, so you don't have to press Refresh after a restart.",
										c -> c.serverList.autoRefresh, (c, v) -> c.serverList.autoRefresh = v),
								new BoolOption("Online Alert", "A pop-up and a ding when a server that was down comes back online.",
										c -> c.serverList.alert, (c, v) -> c.serverList.alert = v))
						.group("While Playing",
								new BoolOption("Restart Countdown", "Spots restart warnings in chat, boss bars and titles and shows a countdown on screen, with a ding at 1 minute and 10 seconds. Move it in HUD Layout.",
										c -> c.helpers.restartCountdown, (c, v) -> c.helpers.restartCountdown = v),
								new BoolOption("Tabbed-Out Alerts", "While Minecraft is in the background: your taskbar flashes and Windows shows a notification if you take damage, get low on health, are mentioned in chat, or the server is about to restart.",
										c -> c.helpers.awayAlerts, (c, v) -> c.helpers.awayAlerts = v)),

				new Page("Screenshots", true)
						.group(null,
								new ButtonOption("Screenshot Gallery", "Browse, copy, crop and delete your screenshots. Key: F7.",
										"Open Gallery", () -> mc.gui.setScreen(new ScreenshotGalleryScreen(screen))),
								new BoolOption("Copy To Clipboard", "After F2, the picture is also put on the clipboard, ready to paste into Discord.",
										c -> c.screenshots.autoCopy, (c, v) -> c.screenshots.autoCopy = v),
								new BoolOption("Preview Card", "A small preview of a new screenshot in the corner.",
										c -> c.screenshots.preview, (c, v) -> c.screenshots.preview = v)),

				new Page("Other", true)
						.group("Keys",
								new ButtonOption("Keybinds", "TwizKit's keys are under \"TwizKit\" in Controls.",
										"Open Controls", () -> mc.gui.setScreen(new KeyBindsScreen(screen, mc.options))),
								new ButtonOption("Extra Keys", "Give any action one or two more keys or mouse buttons, like sprint on both Ctrl and a side mouse button.",
										"Set Up", () -> mc.gui.setScreen(new ExtraKeysScreen(screen))))
						.group("Loading Screens",
								new BoolOption("Animated Loading Screens", "TwizKit's loading screens instead of the Mojang logo, for startup, resource packs, joining and saving.",
										c -> c.loading.startup, (c, v) -> c.loading.startup = v))
		));
		pages.add(soundPage(true));
		pages.add(soundPage(false));
		return pages;
	}

	/** Sound manager page: one volume slider per group of sounds. */
	private static Page soundPage(boolean mobs) {
		Page page = new Page(mobs ? "Mob Sounds" : "World Sounds", true);
		List<Option<?>> sliders = new java.util.ArrayList<>();
		for (com.nevin.twizkit.feature.SoundGroups.Group group : com.nevin.twizkit.feature.SoundGroups.ALL) {
			if (group.mob() != mobs) {
				continue;
			}
			String id = group.id();
			sliders.add(SliderOption.ofInt(group.label(), "Volume of " + group.label().toLowerCase(java.util.Locale.ROOT)
							+ " sounds. 0% mutes them completely. Works on top of Minecraft's own sound sliders.",
					0, 100, 5, SliderOption::percent, c -> c.sounds.volumes.getOrDefault(id, 100), (c, v) -> {
						if (v == 100) {
							c.sounds.volumes.remove(id);
						} else {
							c.sounds.volumes.put(id, v);
						}
					}));
		}
		page.group(null, new ButtonOption("Reset", "Sets every slider on this page back to 100%.", "Reset All", () -> {
			for (com.nevin.twizkit.feature.SoundGroups.Group group : com.nevin.twizkit.feature.SoundGroups.ALL) {
				if (group.mob() == mobs) {
					com.nevin.twizkit.config.ConfigManager.get().sounds.volumes.remove(group.id());
				}
			}
			com.nevin.twizkit.config.ConfigManager.save();
		}));
		page.group(mobs ? "Mobs" : "World & Blocks", sliders.toArray(new Option<?>[0]));
		return page;
	}

	/** Colours for the Select Color outline. */
	enum OutlineColour {
		RED("Red", 0xFF4040), ORANGE("Orange", 0xFF9020), YELLOW("Yellow", 0xFFE040), LIME("Lime", 0x80FF40), GREEN("Green", 0x30C050),
		CYAN("Cyan", 0x40E0E0), LIGHT_BLUE("Light Blue", 0x60B0FF), BLUE("Blue", 0x4060FF), PURPLE("Purple", 0xA050FF),
		MAGENTA("Magenta", 0xFF40FF), PINK("Pink", 0xFF90C0), WHITE("White", 0xFFFFFF), BLACK("Black", 0x101010);

		final String label;
		final int rgb;

		OutlineColour(String label, int rgb) {
			this.label = label;
			this.rgb = rgb;
		}

		/** The listed colour nearest the one saved. */
		static OutlineColour of(ModConfig c) {
			OutlineColour best = MAGENTA;
			int bestDistance = Integer.MAX_VALUE;
			for (OutlineColour colour : values()) {
				int dr = (colour.rgb >> 16 & 255) - c.outline.red;
				int dg = (colour.rgb >> 8 & 255) - c.outline.green;
				int db = (colour.rgb & 255) - c.outline.blue;
				int distance = dr * dr + dg * dg + db * db;
				if (distance < bestDistance) {
					bestDistance = distance;
					best = colour;
				}
			}
			return best;
		}

		void apply(ModConfig c) {
			c.outline.red = rgb >> 16 & 255;
			c.outline.green = rgb >> 8 & 255;
			c.outline.blue = rgb & 255;
		}
	}

	/** Chat timestamps: off, or on in 12- or 24-hour time. */
	enum Timestamps {
		OFF("Off"), H12("12-hour"), H24("24-hour");

		final String label;

		Timestamps(String label) {
			this.label = label;
		}

		static Timestamps of(ModConfig c) {
			return !c.chat.timestamps ? OFF : c.chat.timestamps24h ? H24 : H12;
		}

		void apply(ModConfig c) {
			c.chat.timestamps = this != OFF;
			if (this != OFF) {
				c.chat.timestamps24h = this == H24;
			}
		}
	}

	private static BoolOption info(String name, String description, java.util.function.Predicate<ModConfig.Info> get,
	                               java.util.function.BiConsumer<ModConfig.Info, Boolean> set) {
		return new BoolOption(name, description, c -> get.test(c.info), (c, v) -> set.accept(c.info, v));
	}

	/** Every option on every page, for change tracking. */
	public static List<Option<?>> allOptions(List<Page> pages) {
		return pages.stream().flatMap(p -> p.groups.stream()).flatMap(g -> g.options().stream()).toList();
	}

}
