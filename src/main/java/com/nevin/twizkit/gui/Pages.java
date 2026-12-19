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
				new Page("General", true)
						.group(null,
								new ButtonOption("Keybinds", "Opens Minecraft's controls screen. This mod's keys are listed under \"TwizKit\".",
										"Open Controls", () -> mc.gui.setScreen(new KeyBindsScreen(screen, mc.options))))
						.group("Other",
								new BoolOption("F3+F4 Without Permission", "Lets you open and use the F3+F4 game mode switcher without operator permission. The server still decides whether the switch works.",
										c -> c.misc.gameModeSwitcherWithoutOp, (c, v) -> c.misc.gameModeSwitcherWithoutOp = v)),

				new Page("View", true)
						.group("Crosshair",
								new BoolOption("Target Indicator", "Changes the crosshair while you are looking at a living thing, a player or an armor stand that you can hit.",
										c -> c.crosshair.enabled, (c, v) -> c.crosshair.enabled = v))
						.group("Field of View",
								new BoolOption("Extended FOV Slider", "Lets Minecraft's FOV slider go from 1 to 170 instead of 30 to 110. Takes effect after a restart.",
										c -> c.fov.extendedRange, (c, v) -> c.fov.extendedRange = v)),

				new Page("Lighting", true)
						.group("Fullbright",
								new SliderOption("Fullbright Brightness", "The brightness the fullbright key switches to. 100% is the vanilla maximum.",
										1, 15, 0.5, v -> percent(v * 100), c -> c.lighting.fullbrightGamma, (c, v) -> c.lighting.fullbrightGamma = v),
								new BoolOption("Hide Darkness While Fullbright", "While fullbright is on, the Darkness and Blindness effects no longer darken your screen.",
										c -> c.lighting.hideDarknessWhileFullbright, (c, v) -> c.lighting.hideDarknessWhileFullbright = v),
								new SliderOption("Brighten Fog While Fullbright", "How much distant fog is brightened while fullbright is on, so it does not fade to black.",
										0, 1, 0.05, v -> percent(v * 100), c -> c.lighting.fogBrightnessWhileFullbright, (c, v) -> c.lighting.fogBrightnessWhileFullbright = v))
						.group("Effects",
								new BoolOption("Remove Darkness Effect", "The Warden's Darkness effect never darkens your screen, with or without shaders. You still have the effect; you just see normally.",
										c -> c.lighting.removeDarkness, (c, v) -> c.lighting.removeDarkness = v),
								new BoolOption("Night Vision Brightness", "Whether the Night Vision effect brightens your screen. Shader packs may handle Night Vision themselves.",
										c -> c.lighting.nightVisionEffect, (c, v) -> c.lighting.nightVisionEffect = v)),

				new Page("Fog", true)
						.group(null,
								new BoolOption("Atmospheric Fog", "Distance fog in the open world. Shader packs draw their own fog, so this may do nothing while shaders are on.", c -> c.fog.atmospheric, (c, v) -> c.fog.atmospheric = v),
								new BoolOption("Water Fog", "Fog while under water. Shader packs draw their own fog, so this may do nothing while shaders are on.", c -> c.fog.water, (c, v) -> c.fog.water = v),
								new BoolOption("Lava Fog", "Fog while in lava. Shader packs draw their own fog, so this may do nothing while shaders are on.", c -> c.fog.lava, (c, v) -> c.fog.lava = v),
								new BoolOption("Powder Snow Fog", "Fog while inside powder snow. Shader packs draw their own fog, so this may do nothing while shaders are on.", c -> c.fog.powderSnow, (c, v) -> c.fog.powderSnow = v),
								new BoolOption("Blindness Fog", "Fog from the Blindness effect. Shader packs draw their own fog, so this may do nothing while shaders are on.", c -> c.fog.blindness, (c, v) -> c.fog.blindness = v)),

				new Page("Overlays", true)
						.group("First Person",
								SliderOption.ofInt("Fire Height", "Moves the burning overlay. Negative values move it down so you can see more.",
										-100, 0, 1, SliderOption::signed, c -> c.overlays.fireHeight, (c, v) -> c.overlays.fireHeight = v),
								SliderOption.ofInt("Shield Height", "Moves the shield in first person. Negative values move it down.",
										-50, 20, 1, SliderOption::signed, c -> c.overlays.shieldHeight, (c, v) -> c.overlays.shieldHeight = v),
								SliderOption.ofInt("Totem Height", "Moves a Totem of Undying held in either hand in first person. Negative values move it down, out of your view.",
										-50, 20, 1, SliderOption::signed, c -> c.overlays.totemHeight, (c, v) -> c.overlays.totemHeight = v),
								new BoolOption("Riptide Shield Fix", "Keeps an offhand shield in the right place while spinning with a Riptide trident.",
										c -> c.overlays.riptideShieldFix, (c, v) -> c.overlays.riptideShieldFix = v),
								new BoolOption("Map In Boat", "Keeps a held map visible while rowing a boat.",
										c -> c.overlays.mapInBoat, (c, v) -> c.overlays.mapInBoat = v))
						.group("Screen",
								new BoolOption("Pumpkin Overlay", "The view-blocking overlay while wearing a carved pumpkin.",
										c -> c.overlays.pumpkinOverlay, (c, v) -> c.overlays.pumpkinOverlay = v),
								new BoolOption("Elder Guardian Overlay", "The ghost that appears when an Elder Guardian gives you Mining Fatigue.",
										c -> c.overlays.elderGuardianOverlay, (c, v) -> c.overlays.elderGuardianOverlay = v),
								SliderOption.ofInt("Totem Animation Size", "Size of the Totem of Undying animation. 100% is vanilla.",
										10, 100, 5, SliderOption::percent, c -> c.overlays.totemSizePercent, (c, v) -> c.overlays.totemSizePercent = v)),

				new Page("Zoom", true)
						.group("Zoom",
								new EnumOption<>("Zoom Key", "Hold: zoom while the key is held. Toggle: press once to zoom, again to stop.",
										KeyBehaviour.values(), e -> e.label, c -> c.zoom.keyBehaviour, (c, v) -> c.zoom.keyBehaviour = v),
								new SliderOption("Zoom Amount", "How far the zoom key zooms in.",
										1, 10, 0.5, SliderOption::times, c -> c.zoom.initialZoom, (c, v) -> c.zoom.initialZoom = v),
								new SliderOption("Zoom In Time", "How long zooming in takes.",
										0, 5, 0.1, SliderOption::seconds, c -> c.zoom.zoomInSeconds, (c, v) -> c.zoom.zoomInSeconds = v),
								new SliderOption("Zoom Out Time", "How long zooming out takes.",
										0, 5, 0.1, SliderOption::seconds, c -> c.zoom.zoomOutSeconds, (c, v) -> c.zoom.zoomOutSeconds = v),
								new EnumOption<>("Zoom In Animation", "The speed curve used while zooming in.",
										Transition.values(), e -> e.label, c -> c.zoom.zoomInTransition, (c, v) -> c.zoom.zoomInTransition = v),
								new EnumOption<>("Zoom Out Animation", "The speed curve used while zooming out.",
										Transition.values(), e -> e.label, c -> c.zoom.zoomOutTransition, (c, v) -> c.zoom.zoomOutTransition = v),
								new BoolOption("Zoom Hand Too", "On: your hand zooms with the world. Off: your hand keeps its normal size.",
										c -> c.zoom.affectHand, (c, v) -> c.zoom.affectHand = v))
						.group("Scrolling",
								new BoolOption("Scroll To Zoom", "Scroll while zoomed to zoom further in or out.",
										c -> c.zoom.scrollZoom, (c, v) -> c.zoom.scrollZoom = v),
								SliderOption.ofInt("Scroll Steps", "How many scroll steps there are in each direction.",
										1, 20, 1, SliderOption::plain, c -> c.zoom.scrollSteps, (c, v) -> c.zoom.scrollSteps = v),
								SliderOption.ofInt("Zoom Per Step", "How much each scroll step zooms. 150% means each step zooms 1.5x further.",
										110, 300, 10, SliderOption::percent, c -> c.zoom.zoomPerStepPercent, (c, v) -> c.zoom.zoomPerStepPercent = v),
								SliderOption.ofInt("Scroll Smoothness", "How smoothly scroll zoom moves between steps. 0 is instant.",
										0, 100, 5, SliderOption::percent, c -> c.zoom.scrollSmoothness, (c, v) -> c.zoom.scrollSmoothness = v),
								new BoolOption("Remember Scroll Zoom", "Keeps the scrolled zoom level for the next time you zoom.",
										c -> c.zoom.rememberScrollSteps, (c, v) -> c.zoom.rememberScrollSteps = v))
						.group("Feel",
								SliderOption.ofInt("Zoomed Sensitivity", "Mouse sensitivity while zoomed, scaled to the zoom level. 100% feels like normal aiming.",
										0, 150, 5, SliderOption::percent, c -> c.zoom.relativeSensitivity, (c, v) -> c.zoom.relativeSensitivity = v),
								new BoolOption("Calmer View Bobbing", "Reduces view bobbing while zoomed so it does not shake as much.",
										c -> c.zoom.relativeViewBobbing, (c, v) -> c.zoom.relativeViewBobbing = v),
								new BoolOption("Cinematic Camera", "Smooths camera movement while zoomed, like the vanilla cinematic camera.",
										c -> c.zoom.cinematicCamera, (c, v) -> c.zoom.cinematicCamera = v))
						.group("Spyglass",
								new EnumOption<>("Spyglass Zoom", "How the zoom key works together with a spyglass.",
										SpyglassBehaviour.values(), e -> e.label, c -> c.zoom.spyglassBehaviour, (c, v) -> c.zoom.spyglassBehaviour = v),
								new EnumOption<>("Spyglass Overlay", "When the black spyglass border is shown while zooming.",
										Visibility.values(), e -> e.label, c -> c.zoom.spyglassOverlay, (c, v) -> c.zoom.spyglassOverlay = v),
								new EnumOption<>("Spyglass Sound", "When the spyglass zoom sound plays while zooming.",
										SpyglassSound.values(), e -> e.label, c -> c.zoom.spyglassSound, (c, v) -> c.zoom.spyglassSound = v))
						.group("Second Zoom Key",
								new SliderOption("Second Zoom Amount", "How far the second zoom key zooms. It always toggles.",
										1, 10, 0.5, SliderOption::times, c -> c.zoom.secondaryZoomAmount, (c, v) -> c.zoom.secondaryZoomAmount = v),
								new SliderOption("Second Zoom In Time", "How long the second zoom takes to zoom in.",
										0, 20, 0.5, SliderOption::seconds, c -> c.zoom.secondaryZoomInSeconds, (c, v) -> c.zoom.secondaryZoomInSeconds = v),
								new SliderOption("Second Zoom Out Time", "How long the second zoom takes to zoom out.",
										0, 20, 0.5, SliderOption::seconds, c -> c.zoom.secondaryZoomOutSeconds, (c, v) -> c.zoom.secondaryZoomOutSeconds = v),
								new BoolOption("Hide HUD", "Hides the HUD while the second zoom is active, like pressing F1.",
										c -> c.zoom.secondaryHideHud, (c, v) -> c.zoom.secondaryHideHud = v)),

				new Page("Info Overlay", true)
						.group(null,
								new ButtonOption("HUD Layout", "Drag the info lines (and later the armor HUD) to where you want them on screen. You can also bind a key for this in Controls.",
										"Edit Layout", () -> mc.gui.setScreen(new com.nevin.twizkit.hud.HudEditorScreen(screen))),
								new BoolOption("Info Overlay", "Shows the info lines you pick below on your screen.",
										c -> c.info.enabled, (c, v) -> c.info.enabled = v))
						.group("Show",
								info("Coordinates", "Your X, Y and Z position.", i -> i.coordinates, (i, v) -> i.coordinates = v),
								info("Nether / Overworld Coordinates", "Where you would be in the other dimension: Nether coordinates in the Overworld and the other way round. Handy for portal linking.", i -> i.otherDimension, (i, v) -> i.otherDimension = v),
								info("Direction", "The way you are facing, with the axis it points along.", i -> i.direction, (i, v) -> i.direction = v),
								info("FPS", "Frames per second.", i -> i.fps, (i, v) -> i.fps = v),
								info("Ping", "Your connection delay to the server. Hidden in singleplayer.", i -> i.ping, (i, v) -> i.ping = v),
								info("Biome", "The biome you are standing in.", i -> i.biome, (i, v) -> i.biome = v),
								info("Light Level", "Block light where you stand, and sky light. Mobs spawn at block light 0.", i -> i.light, (i, v) -> i.light = v),
								info("Speed", "How fast you are moving across the ground, in blocks per second.", i -> i.speed, (i, v) -> i.speed = v),
								info("In-Game Time", "The day number and in-game clock time.", i -> i.worldTime, (i, v) -> i.worldTime = v),
								info("Real Time", "The time on your computer.", i -> i.clock, (i, v) -> i.clock = v),
								info("Chunk", "The chunk you are in.", i -> i.chunk, (i, v) -> i.chunk = v))
						.group("Look",
								new BoolOption("Background", "A dark box behind each line so it is readable on bright backgrounds.",
										c -> c.info.background, (c, v) -> c.info.background = v),
								new BoolOption("Text Shadow", "A shadow under the text.",
										c -> c.info.textShadow, (c, v) -> c.info.textShadow = v),
								SliderOption.ofInt("Size", "How big the info lines are.",
										50, 200, 10, SliderOption::percent, c -> c.info.scalePercent, (c, v) -> c.info.scalePercent = v),
								new BoolOption("Hide While F3 Is Open", "Hides the info lines while the F3 debug screen is showing, so they do not overlap.",
										c -> c.info.hideWithDebugScreen, (c, v) -> c.info.hideWithDebugScreen = v)),

				new Page("Armor HUD", true)
						.group(null,
								new BoolOption("Armor HUD", "Shows your armor pieces next to the hotbar.",
										c -> c.armorHud.enabled, (c, v) -> c.armorHud.enabled = v),
								new EnumOption<>("Show Slots", "Which armor slots are drawn.",
										WhenShown.values(), e -> e.label, c -> c.armorHud.shown, (c, v) -> c.armorHud.shown = v))
						.group("Position",
								new EnumOption<>("Anchor", "Which part of the screen the armor HUD is attached to. Dragging it in the HUD Layout editor switches this to Custom; right-clicking it there puts it back next to the hotbar.",
										Anchor.values(), e -> e.label, c -> c.armorHud.anchor, (c, v) -> c.armorHud.anchor = v),
								new EnumOption<>("Side", "Which side of the anchor it sits on.",
										Side.values(), e -> e.label, c -> c.armorHud.side, (c, v) -> c.armorHud.side = v),
								SliderOption.ofInt("X Offset", "Moves it left or right.",
										-200, 200, 1, SliderOption::signed, c -> c.armorHud.offsetX, (c, v) -> c.armorHud.offsetX = v),
								SliderOption.ofInt("Y Offset", "Moves it up or down.",
										-200, 200, 1, SliderOption::signed, c -> c.armorHud.offsetY, (c, v) -> c.armorHud.offsetY = v),
								new EnumOption<>("Offhand Slot", "How the armor HUD makes room for the offhand slot.",
										OffhandSlot.values(), e -> e.label, c -> c.armorHud.offhandSlot, (c, v) -> c.armorHud.offhandSlot = v))
						.group("Look",
								new EnumOption<>("Style", "The frame drawn behind the armor slots.",
										HudStyle.values(), e -> e.label, c -> c.armorHud.style, (c, v) -> c.armorHud.style = v),
								new EnumOption<>("Orientation", "A row or a column.",
										Orientation.values(), e -> e.label, c -> c.armorHud.orientation, (c, v) -> c.armorHud.orientation = v),
								new BoolOption("Reversed", "Draws the pieces in the opposite order.",
										c -> c.armorHud.reversed, (c, v) -> c.armorHud.reversed = v),
								new BoolOption("Empty Slot Icons", "Shows the outline icon in empty armor slots.",
										c -> c.armorHud.showIcons, (c, v) -> c.armorHud.showIcons = v))
						.group("Durability",
								new EnumOption<>("Durability Display", "How armor durability is shown.",
										DurabilityDisplay.values(), e -> e.label, c -> c.armorHud.durabilityDisplay, (c, v) -> c.armorHud.durabilityDisplay = v),
								new BoolOption("Offhand Durability", "Also shows durability for the item in your offhand.",
										c -> c.armorHud.offhandDurability, (c, v) -> c.armorHud.offhandDurability = v),
								new BoolOption("Main Hand Durability", "Also shows durability for the item in your main hand.",
										c -> c.armorHud.mainHandDurability, (c, v) -> c.armorHud.mainHandDurability = v))
						.group("Make Room",
								new BoolOption("Move Boss Bars", "Moves boss bars down so they do not overlap the armor HUD.",
										c -> c.armorHud.pushBossBars, (c, v) -> c.armorHud.pushBossBars = v),
								new BoolOption("Move Effect Icons", "Moves effect icons so they do not overlap the armor HUD.",
										c -> c.armorHud.pushEffectIcons, (c, v) -> c.armorHud.pushEffectIcons = v),
								new BoolOption("Move Subtitles", "Moves subtitles up so they do not overlap the armor HUD.",
										c -> c.armorHud.pushSubtitles, (c, v) -> c.armorHud.pushSubtitles = v))
						.group("Low Durability Warning",
								new BoolOption("Warning Icon", "A bobbing red icon over armor that is about to break.",
										c -> c.armorHud.showWarning, (c, v) -> c.armorHud.showWarning = v),
								new BoolOption("Warning Sound", "Plays a sound once when armor gets low.",
										c -> c.armorHud.breakSound, (c, v) -> c.armorHud.breakSound = v),
								SliderOption.ofInt("Warn Below Durability", "Warns when this much durability or less is left.",
										1, 100, 1, SliderOption::plain, c -> c.armorHud.warnBelowDurability, (c, v) -> c.armorHud.warnBelowDurability = v),
								SliderOption.ofInt("Warn Below Percent", "Also warns when this percentage or less is left.",
										1, 50, 1, SliderOption::percent, c -> c.armorHud.warnBelowPercent, (c, v) -> c.armorHud.warnBelowPercent = v),
								SliderOption.ofInt("Icon Bobbing", "How much the warning icon moves. 0 keeps it still.",
										0, 10, 1, SliderOption::plain, c -> c.armorHud.warningBob, (c, v) -> c.armorHud.warningBob = v)),

				new Page("Food", true)
						.group("Tooltips",
								new BoolOption("Food Values In Tooltip", "Shows hunger and saturation in a food's tooltip while holding Shift.",
										c -> c.food.tooltipValues, (c, v) -> c.food.tooltipValues = v),
								new BoolOption("Always Show In Tooltip", "Shows them without holding Shift.",
										c -> c.food.tooltipValuesAlways, (c, v) -> c.food.tooltipValuesAlways = v))
						.group("HUD",
								new BoolOption("Saturation Overlay", "Shows your saturation on the hunger bar.",
										c -> c.food.saturationOverlay, (c, v) -> c.food.saturationOverlay = v),
								new EnumOption<>("Saturation Icons", "Pack's AppleSkin Icons: use the saturation icons and exhaustion bar from your resource pack if it has AppleSkin textures (like Twizzy Pack), otherwise an outline traced from your hunger icons. Traced Outline: always trace.",
										ModConfig.SaturationStyle.values(), e -> e.label, c -> c.food.saturationStyle, (c, v) -> c.food.saturationStyle = v),
								new EnumOption<>("Saturation Colour", "Colour of the traced saturation outline (not used when your pack has its own AppleSkin icons). Auto uses gold, or light blue when the icons are already gold (like golden carrots).",
										ModConfig.SaturationColor.values(), e -> e.label, c -> c.food.saturationColor, (c, v) -> c.food.saturationColor = v),
								new BoolOption("Held Food Preview", "Shows how much hunger the food you are holding would restore.",
										c -> c.food.heldFoodPreview, (c, v) -> c.food.heldFoodPreview = v),
								new BoolOption("Offhand Food Preview", "Also previews food held in your offhand.",
										c -> c.food.offhandFoodPreview, (c, v) -> c.food.offhandFoodPreview = v),
								new BoolOption("Health Preview", "Shows how much health the held food would restore over time. Like AppleSkin, only while your hunger is below 18, not in Peaceful, and not with Poison, Wither or Regeneration.",
										c -> c.food.healthPreview, (c, v) -> c.food.healthPreview = v),
								new BoolOption("Exhaustion Bar", "Shows food exhaustion as a faint bar behind the hunger bar. Singleplayer only: servers do not send exhaustion to players.",
										c -> c.food.exhaustionUnderlay, (c, v) -> c.food.exhaustionUnderlay = v),
								SliderOption.ofInt("Preview Flash Strength", "How visible the flashing preview icons get.",
										0, 100, 5, SliderOption::percent, c -> c.food.flashOpacityPercent, (c, v) -> c.food.flashOpacityPercent = v),
								new BoolOption("Food Stats In F3", "Shows hunger, saturation and exhaustion on the F3 screen. If it does not appear, turn it on in F3 + F6 like other F3 lines.",
										c -> c.food.debugInfo, (c, v) -> c.food.debugInfo = v)),

				new Page("Durability", true)
						.group("Warning",
								new BoolOption("Hotbar Warning", "A bobbing red icon over any hotbar or offhand item that is about to break.",
										c -> c.durability.warningEnabled, (c, v) -> c.durability.warningEnabled = v),
								new BoolOption("Warning Sound", "Plays a sound once when an item gets low.",
										c -> c.durability.warningSound, (c, v) -> c.durability.warningSound = v),
								SliderOption.ofInt("Warn Below Durability", "Warns when this much durability or less is left.",
										1, 100, 1, SliderOption::plain, c -> c.durability.warnBelowDurability, (c, v) -> c.durability.warnBelowDurability = v),
								SliderOption.ofInt("Warn Below Percent", "Also warns when this percentage or less is left.",
										1, 50, 1, SliderOption::percent, c -> c.durability.warnBelowPercent, (c, v) -> c.durability.warnBelowPercent = v),
								SliderOption.ofInt("Icon Bobbing", "How much the warning icon moves. 0 keeps it still.",
										0, 10, 1, SliderOption::plain, c -> c.durability.warningBob, (c, v) -> c.durability.warningBob = v))
						.group("Stop Before Breaking",
								new BoolOption("Stop Using", "Stops diamond and netherite swords, pickaxes, axes, shovels and hoes from mining, attacking or being used when nearly broken.",
										c -> c.durability.stopEnabled, (c, v) -> c.durability.stopEnabled = v),
								SliderOption.ofInt("Stop At Durability", "The durability left at which they are stopped.",
										1, 50, 1, SliderOption::plain, c -> c.durability.stopAtDurability, (c, v) -> c.durability.stopAtDurability = v),
								new BoolOption("Hold Key To Override", "Hold the override key (Left Alt by default) to use the item anyway.",
										c -> c.durability.allowOverride, (c, v) -> c.durability.allowOverride = v)),

				new Page("Slot Lock", true)
						.group(null,
								new BoolOption("Slot Lock", "Hover over one of your inventory slots and press the lock key (N by default) to lock it. A locked slot's item cannot be dropped, thrown, picked up, shift-clicked, swapped or dragged until you unlock it. Locks are saved separately for each server and world. Items still drop if you die.",
										c -> c.slotLock.enabled, (c, v) -> c.slotLock.enabled = v),
										new ButtonOption("Unlock All Here", "Removes every slot lock for the server or world you are in now.",
												"Unlock All", com.nevin.twizkit.feature.SlotLock::clearHere),
								new BoolOption("Lock Icon", "Shows a small lock on locked slots.",
										c -> c.slotLock.showIcon, (c, v) -> c.slotLock.showIcon = v)),

				new Page("Block Outline", true)
						.group(null,
								new EnumOption<>("Outline", "Vanilla: untouched, so a shader pack's own outline setting still applies. Off: no outline. Rainbow: flowing colours like Euphoria Patches. Select Color: your own colour. Versatile: light on dark blocks, dark on light blocks. All except Vanilla work with and without shaders.",
										ModConfig.OutlineMode.values(), e -> e.label, c -> c.outline.mode, (c, v) -> c.outline.mode = v),
								new BoolOption("Auto Hide", "Hides the outline while your main hand is empty.",
										c -> c.outline.autoHide, (c, v) -> c.outline.autoHide = v),
								new SliderOption("Thickness", "How thick the outline is, compared with vanilla.",
										1, 5, 0.25, SliderOption::times, c -> c.outline.thickness, (c, v) -> c.outline.thickness = v),
								SliderOption.ofInt("Brightness", "How bright the outline colour is.",
										10, 100, 5, SliderOption::percent, c -> c.outline.brightnessPercent, (c, v) -> c.outline.brightnessPercent = v),
								SliderOption.ofInt("Opacity", "How see-through the outline is. 100% is solid.",
										10, 100, 5, SliderOption::percent, c -> c.outline.opacityPercent, (c, v) -> c.outline.opacityPercent = v))
						.group("Rainbow",
								SliderOption.ofInt("Rainbow Speed", "How fast the rainbow colours move.",
										0, 300, 10, SliderOption::percent, c -> c.outline.rainbowSpeedPercent, (c, v) -> c.outline.rainbowSpeedPercent = v))
						.group("Select Color",
								SliderOption.ofInt("Red", "Red part of the outline colour.",
										0, 255, 1, SliderOption::plain, c -> c.outline.red, (c, v) -> c.outline.red = v),
								SliderOption.ofInt("Green", "Green part of the outline colour.",
										0, 255, 1, SliderOption::plain, c -> c.outline.green, (c, v) -> c.outline.green = v),
								SliderOption.ofInt("Blue", "Blue part of the outline colour.",
										0, 255, 1, SliderOption::plain, c -> c.outline.blue, (c, v) -> c.outline.blue = v),
								new ColorPreviewOption("Preview", "The colour you have picked (before brightness and opacity).",
										c -> (c.outline.red << 16) | (c.outline.green << 8) | c.outline.blue)),

				new Page("Chat", true)
						.group(null,
								new BoolOption("Timestamps", "Shows the time before each chat message.",
										c -> c.chat.timestamps, (c, v) -> c.chat.timestamps = v),
								new BoolOption("24-Hour Time", "Off: 12-hour time with AM/PM.",
										c -> c.chat.timestamps24h, (c, v) -> c.chat.timestamps24h = v),
								new BoolOption("Stack Repeated Messages", "The same message again shows as (x2), (x3)... instead of filling chat.",
										c -> c.chat.stackRepeats, (c, v) -> c.chat.stackRepeats = v),
								SliderOption.ofInt("Chat History", "How many messages chat keeps. Vanilla keeps 100.",
										100, 5000, 100, SliderOption::plain, c -> c.chat.historySize, (c, v) -> c.chat.historySize = v),
								new BoolOption("Keep Chat When Leaving", "Chat stays when you leave a server or world, with a divider line, instead of being wiped.",
										c -> c.chat.keepOnLeave, (c, v) -> c.chat.keepOnLeave = v))
						.group("Chat Box",
								new BoolOption("Search", "A Find button in chat (or Ctrl+F) to search messages.",
										c -> c.chat.search, (c, v) -> c.chat.search = v),
								new BoolOption("Right-Click To Copy", "Right-click a message in chat to copy its text.",
										c -> c.chat.copyOnRightClick, (c, v) -> c.chat.copyOnRightClick = v),
								new BoolOption("Text Formatter Button", "The Aa button in chat that opens the text formatter.",
										c -> c.chat.formatterButton, (c, v) -> c.chat.formatterButton = v),
								new ButtonOption("Text Formatter", "Colours, gradients, styles and symbols for chat and /nick, in the server's tag format.",
										"Open", () -> mc.gui.setScreen(new TextFormatterScreen(screen)))),

				new Page("Loading & Servers", true)
						.group("Loading Screens",
								new BoolOption("Calm Startup Screen", "A dark screen with a thin progress bar instead of the Mojang logo, when the game starts and when resource packs reload.",
										c -> c.loading.startup, (c, v) -> c.loading.startup = v),
								new BoolOption("Calm Joining Screens", "The same calm look while connecting to a server, loading a world and saving.",
										c -> c.loading.joining, (c, v) -> c.loading.joining = v),
								new BoolOption("Keep Portal Screens", "Keep the nether and end portal animations when changing dimension.",
										c -> c.loading.keepPortals, (c, v) -> c.loading.keepPortals = v))
						.group("Server List",
								new BoolOption("Live Server Status", "The multiplayer list checks servers again by itself, so you don't have to press Refresh after a restart.",
										c -> c.serverList.autoRefresh, (c, v) -> c.serverList.autoRefresh = v),
								SliderOption.ofInt("Check Offline Servers Every", "How often a server that's down is checked again.",
										2, 60, 1, v -> SliderOption.plain(v) + "s", c -> c.serverList.offlineCheckSeconds, (c, v) -> c.serverList.offlineCheckSeconds = v),
								SliderOption.ofInt("Check Online Servers Every", "How often player counts and pings of online servers are updated. Checks happen quietly, so the list doesn't flicker.",
										2, 120, 1, v -> SliderOption.plain(v) + "s", c -> c.serverList.onlineCheckSeconds, (c, v) -> c.serverList.onlineCheckSeconds = v),
								new BoolOption("Online Alert", "A pop-up when a server that was down comes back online.",
										c -> c.serverList.alert, (c, v) -> c.serverList.alert = v),
								new BoolOption("Alert Sound", "A ding with the online alert, so you hear it while tabbed out.",
										c -> c.serverList.alertSound, (c, v) -> c.serverList.alertSound = v)),

				new Page("Screenshots", true)
						.group(null,
								new ButtonOption("Screenshot Gallery", "Browse, copy, crop and delete your screenshots. Key: F7 (rebindable).",
										"Open Gallery", () -> mc.gui.setScreen(new ScreenshotGalleryScreen(screen))),
								new BoolOption("Copy To Clipboard", "After pressing F2, also put the picture on the clipboard so you can paste it straight into Discord. Windows only.",
										c -> c.screenshots.autoCopy, (c, v) -> c.screenshots.autoCopy = v),
								new BoolOption("Preview Card", "Shows a small preview of a new screenshot in the corner.",
										c -> c.screenshots.preview, (c, v) -> c.screenshots.preview = v),
								SliderOption.ofInt("Preview Time", "How long the preview card stays.",
										2, 15, 1, v -> SliderOption.plain(v) + "s", c -> c.screenshots.previewSeconds, (c, v) -> c.screenshots.previewSeconds = v)),

				new Page("Waypoints", true)
						.group(null,
								new ButtonOption("Waypoint List", "All waypoints for this server or world. Keys: New Waypoint (B) and Waypoint List (U), rebindable in Controls.",
										"Open List", () -> mc.gui.setScreen(new WaypointListScreen(screen))),
								new BoolOption("Show Waypoints", "Draw waypoints over the world, visible through walls.",
										c -> c.waypoints.enabled, (c, v) -> c.waypoints.enabled = v),
								new BoolOption("Always Show Names", "Off: a waypoint's name shows only when you look at it.",
										c -> c.waypoints.namesAlways, (c, v) -> c.waypoints.namesAlways = v),
								new BoolOption("Show Distance", "The distance under each waypoint.",
										c -> c.waypoints.showDistance, (c, v) -> c.waypoints.showDistance = v),
								SliderOption.ofInt("Max Distance", "Hide waypoints further away than this. 0 shows them at any distance.",
										0, 10000, 100, v -> v == 0 ? "Any" : SliderOption.plain(v) + "m", c -> c.waypoints.maxDistance, (c, v) -> c.waypoints.maxDistance = v),
								SliderOption.ofInt("Size", "How big the waypoint markers are.",
										50, 200, 10, SliderOption::percent, c -> c.waypoints.scalePercent, (c, v) -> c.waypoints.scalePercent = v))
						.group("Death Location",
								new BoolOption("Death Waypoint", "Makes a red \"Death\" waypoint where you die. Older ones become \"Old Death\".",
										c -> c.waypoints.deathWaypoints, (c, v) -> c.waypoints.deathWaypoints = v),
								SliderOption.ofInt("Deaths To Keep", "How many death waypoints are kept before the oldest is removed.",
										1, 10, 1, SliderOption::plain, c -> c.waypoints.deathsToKeep, (c, v) -> c.waypoints.deathsToKeep = v),
								new BoolOption("Death Chat Message", "Puts your death coordinates in chat when you die.",
										c -> c.waypoints.deathChatMessage, (c, v) -> c.waypoints.deathChatMessage = v)),

				new Page("Look-at Info", true)
						.group(null,
								new BoolOption("Look-at Info", "A small panel showing the block or creature you are looking at. Drag it in HUD Layout. Hold Left Shift (rebindable) for more detail.",
										c -> c.lookAt.enabled, (c, v) -> c.lookAt.enabled = v),
								new ButtonOption("HUD Layout", "Move the look-at panel and other HUD pieces.",
										"Edit Layout", () -> mc.gui.setScreen(new com.nevin.twizkit.hud.HudEditorScreen(screen))))
						.group("Blocks",
								new BoolOption("Tool And Harvest", "Which tool mines the block, and whether the item in your hand can harvest it (green tick or red cross).",
										c -> c.lookAt.harvestInfo, (c, v) -> c.lookAt.harvestInfo = v),
								new BoolOption("Block Details", "Crop growth, redstone power, repeater delay, comparator mode, honey and fill levels, cake slices, anchor charges, note pitch and more.",
										c -> c.lookAt.blockDetails, (c, v) -> c.lookAt.blockDetails = v),
								new BoolOption("Fluids", "Also show water and lava you are looking at. Toggle in-game with Numpad 2 (rebindable).",
										c -> c.lookAt.fluids, (c, v) -> c.lookAt.fluids = v))
						.group("Creatures",
								new BoolOption("Health", "Health of mobs and players.",
										c -> c.lookAt.health, (c, v) -> c.lookAt.health = v),
								new BoolOption("Health As Numbers", "Show health as numbers instead of hearts. Big mobs always use numbers.",
										c -> c.lookAt.healthAsNumbers, (c, v) -> c.lookAt.healthAsNumbers = v),
								new BoolOption("Armor", "Armor points of mobs and players.",
										c -> c.lookAt.armor, (c, v) -> c.lookAt.armor = v),
								new BoolOption("Horse Stats", "Speed and jump height of horses, donkeys, mules and camels.",
										c -> c.lookAt.horseStats, (c, v) -> c.lookAt.horseStats = v),
								new BoolOption("Villager Job", "A villager's profession and level.",
										c -> c.lookAt.villagerInfo, (c, v) -> c.lookAt.villagerInfo = v),
								new BoolOption("Pet Owner", "Who a tamed animal belongs to.",
										c -> c.lookAt.ownerInfo, (c, v) -> c.lookAt.ownerInfo = v))
						.group("Look",
								SliderOption.ofInt("Size", "How big the panel is.",
										50, 200, 10, SliderOption::percent, c -> c.lookAt.scalePercent, (c, v) -> c.lookAt.scalePercent = v),
								SliderOption.ofInt("Background", "How dark the panel background is.",
										0, 100, 5, SliderOption::percent, c -> c.lookAt.backgroundOpacity, (c, v) -> c.lookAt.backgroundOpacity = v),
								new BoolOption("Hide In Menus", "Hide the panel while a menu or inventory is open.",
										c -> c.lookAt.hideInScreens, (c, v) -> c.lookAt.hideInScreens = v)),

				new Page("Recipes", true)
						.group(null,
								new BoolOption("Item List", "Shows a searchable list of every item next to your inventory. Click an item to see how to make it.",
										c -> c.recipes.enabled, (c, v) -> c.recipes.enabled = v),
								new BoolOption("Search Tooltips", "Also searches tooltip text, such as enchantment names.",
										c -> c.recipes.searchTooltips, (c, v) -> c.recipes.searchTooltips = v),
								new BoolOption("Only Inventory And Crafting Table", "Show the item list only in your own inventory and at a crafting table. Off: in every container and workstation.",
										c -> c.recipes.onlyInventoryAndCrafting, (c, v) -> c.recipes.onlyInventoryAndCrafting = v),
								SliderOption.ofInt("Width", "The most columns the item list may use. It sits against the right edge of the screen.",
										3, 20, 1, v -> SliderOption.plain(v) + " columns", c -> c.recipes.maxColumns, (c, v) -> c.recipes.maxColumns = v))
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

	private static BoolOption info(String name, String description, java.util.function.Predicate<ModConfig.Info> get,
	                               java.util.function.BiConsumer<ModConfig.Info, Boolean> set) {
		return new BoolOption(name, description, c -> get.test(c.info), (c, v) -> set.accept(c.info, v));
	}

	/** Every option on every page, for change tracking. */
	public static List<Option<?>> allOptions(List<Page> pages) {
		return pages.stream().flatMap(p -> p.groups.stream()).flatMap(g -> g.options().stream()).toList();
	}

}
