package com.nevin.twizkit.config;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every setting of the mod. Defaults are the values the old separate mods were set to
 * in the Fabric 26.4 instance, so nothing changes when they are swapped out.
 * Saved as config/twizkit.json by {@link ConfigManager}.
 */
public class ModConfig {
	public Crosshair crosshair = new Crosshair();
	public Fov fov = new Fov();
	public Lighting lighting = new Lighting();
	public Fog fog = new Fog();
	public Overlays overlays = new Overlays();
	public Zoom zoom = new Zoom();
	public ArmorHud armorHud = new ArmorHud();
	public Food food = new Food();
	public Durability durability = new Durability();
	public SlotLock slotLock = new SlotLock();
	public Recipes recipes = new Recipes();
	public Misc misc = new Misc();
	public LookAt lookAt = new LookAt();
	public Outline outline = new Outline();
	public Sounds sounds = new Sounds();
	public WaypointSettings waypoints = new WaypointSettings();
	public ScreenshotSettings screenshots = new ScreenshotSettings();
	public Info info = new Info();
	public LoadingScreens loading = new LoadingScreens();
	public ServerListSettings serverList = new ServerListSettings();
	public ChatSettings chat = new ChatSettings();
	public Helpers helpers = new Helpers();
	public MinimapSettings minimap = new MinimapSettings();
	/** Extra keys per action: the action's name to its extra key names. */
	public java.util.Map<String, java.util.List<String>> extraKeys = new java.util.LinkedHashMap<>();
	public FormatterSettings formatter = new FormatterSettings();
	/** Where each movable HUD piece sits, by id. Missing ids use their default spot. */
	public Map<String, HudPos> hudPositions = new LinkedHashMap<>();
	/** Locked inventory slots per server or world: key -> inventory slot numbers. */
	public Map<String, java.util.List<Integer>> slotLocks = new LinkedHashMap<>();

	public static class Crosshair {
		public boolean enabled = true;
	}

	public static class Fov {
		/** Lets the vanilla FOV slider go from 1 to 170 instead of 30 to 110. */
		public transient boolean extendedRange = true;
	}

	public static class Lighting {
		/** Brightness the fullbright key sets, 1.0 = vanilla 100%, 15.0 = 1500%. */
		public transient double fullbrightGamma = 15.0;
		public transient boolean hideDarknessWhileFullbright = true;
		/** 0 = fog keeps its normal colour, 1 = fully brightened. */
		public transient double fogBrightnessWhileFullbright = 1.0;
		/** Whether the Night Vision effect brightens the screen. */
		public transient boolean nightVisionEffect = false;
		/** Warden Darkness never darkens your screen, with or without shaders. */
		public boolean removeDarkness = true;
		/** Remembered between sessions: whether fullbright was on. */
		public boolean fullbrightOn = false;
	}

	public static class Fog {
		public boolean atmospheric = false;
		public boolean water = false;
		public boolean lava = false;
		public boolean powderSnow = false;
		public boolean blindness = false;
	}

	public static class Overlays {
		public int fireHeight = -30;
		public int shieldHeight = -20;
		public int totemHeight = 0;
		public boolean pumpkinOverlay = false;
		public boolean elderGuardianOverlay = true;
		public int totemSizePercent = 100;
		public transient boolean mapInBoat = true;
		public transient boolean riptideShieldFix = true;
		/** Item id -> first-person scale percent. */
		public Map<String, Integer> itemScale = new LinkedHashMap<>();
	}

	public enum Transition {
		INSTANT("Instant"), LINEAR("Linear"),
		EASE_IN_SINE("Ease In Sine"), EASE_OUT_SINE("Ease Out Sine"), EASE_IN_OUT_SINE("Ease In-Out Sine"),
		EASE_IN_QUAD("Ease In Quad"), EASE_OUT_QUAD("Ease Out Quad"), EASE_IN_OUT_QUAD("Ease In-Out Quad"),
		EASE_IN_CUBIC("Ease In Cubic"), EASE_OUT_CUBIC("Ease Out Cubic"), EASE_IN_OUT_CUBIC("Ease In-Out Cubic"),
		EASE_IN_EXP("Ease In Exponential"), EASE_OUT_EXP("Ease Out Exponential"), EASE_IN_OUT_EXP("Ease In-Out Exponential");

		public final String label;

		Transition(String label) {
			this.label = label;
		}
	}

	public enum KeyBehaviour {
		HOLD("Hold"), TOGGLE("Toggle");

		public final String label;

		KeyBehaviour(String label) {
			this.label = label;
		}
	}

	public enum SpyglassBehaviour {
		COMBINE("Combine"), OVERRIDE("Override"), ONLY_WHILE_HOLDING("Only While Holding"), ONLY_WHILE_CARRYING("Only While Carrying");

		public final String label;

		SpyglassBehaviour(String label) {
			this.label = label;
		}
	}

	public enum Visibility {
		NEVER("Never"), HOLDING("While Holding"), CARRYING("While Carrying"), ALWAYS("Always");

		public final String label;

		Visibility(String label) {
			this.label = label;
		}
	}

	public enum SpyglassSound {
		NEVER("Never"), ALWAYS("Always"), ONLY_SPYGLASS("Only With Spyglass"), WITH_OVERLAY("Match Overlay");

		public final String label;

		SpyglassSound(String label) {
			this.label = label;
		}
	}

	public static class Zoom {
		public double initialZoom = 4.0;
		/** Zoom glides in and out; off is instant. */
		public boolean smooth = true;
		public transient double zoomInSeconds = 1.0;
		public transient double zoomOutSeconds = 0.5;
		public transient Transition zoomInTransition = Transition.EASE_OUT_EXP;
		public transient Transition zoomOutTransition = Transition.EASE_OUT_EXP;
		/** Zoom the hand together with the world. */
		public transient boolean affectHand = true;
		public transient KeyBehaviour keyBehaviour = KeyBehaviour.HOLD;
		public boolean scrollZoom = true;
		public transient int scrollSteps = 10;
		/** Percent: 150 = each step zooms 1.5x further. */
		public transient int zoomPerStepPercent = 150;
		public transient int scrollSmoothness = 70;
		public transient boolean rememberScrollSteps = false;
		public transient int relativeSensitivity = 100;
		public transient boolean relativeViewBobbing = true;
		public transient boolean cinematicCamera = false;
		public transient SpyglassBehaviour spyglassBehaviour = SpyglassBehaviour.COMBINE;
		public transient Visibility spyglassOverlay = Visibility.HOLDING;
		public transient SpyglassSound spyglassSound = SpyglassSound.WITH_OVERLAY;
		public transient double secondaryZoomAmount = 4.0;
		public transient double secondaryZoomInSeconds = 10.0;
		public transient double secondaryZoomOutSeconds = 1.0;
		public transient boolean secondaryHideHud = true;
	}

	public enum Anchor {
		TOP_CENTER("Top Center"), TOP("Top"), CENTER("Middle"), BOTTOM("Bottom"), HOTBAR("Hotbar"), CUSTOM("Custom (Dragged)");

		public final String label;

		Anchor(String label) {
			this.label = label;
		}
	}

	public enum Side {
		LEFT("Left"), RIGHT("Right");

		public final String label;

		Side(String label) {
			this.label = label;
		}
	}

	public enum HudStyle {
		HOTBAR("Hotbar"), ROUNDED_CORNERS("Rounded Corners"), ROUNDED("Rounded"), NONE("None");

		public final String label;

		HudStyle(String label) {
			this.label = label;
		}
	}

	public enum Orientation {
		HORIZONTAL("Horizontal"), VERTICAL("Vertical");

		public final String label;

		Orientation(String label) {
			this.label = label;
		}
	}

	public enum WhenShown {
		ALWAYS("Always"), IF_ANY("If Any Armor"), NOT_EMPTY("Only Worn Pieces"), DAMAGED("Only Damaged Pieces");

		public final String label;

		WhenShown(String label) {
			this.label = label;
		}
	}

	public enum OffhandSlot {
		ALWAYS_IGNORE("Always Ignore"), ADHERE("Adhere"), ALWAYS_LEAVE_SPACE("Always Leave Space");

		public final String label;

		OffhandSlot(String label) {
			this.label = label;
		}
	}

	public enum DurabilityDisplay {
		NONE("None"), BAR("Bar"), NUMBER("Number"), PERCENT("Percent");

		public final String label;

		DurabilityDisplay(String label) {
			this.label = label;
		}
	}

	public static class ArmorHud {
		public boolean enabled = true;
		public Anchor anchor = Anchor.HOTBAR;
		public Side side = Side.LEFT;
		public int offsetX = 0;
		public int offsetY = 0;
		public transient HudStyle style = HudStyle.HOTBAR;
		public transient Orientation orientation = Orientation.HORIZONTAL;
		public transient WhenShown shown = WhenShown.NOT_EMPTY;
		public transient OffhandSlot offhandSlot = OffhandSlot.ADHERE;
		public DurabilityDisplay durabilityDisplay = DurabilityDisplay.BAR;
		public transient boolean offhandDurability = true;
		public transient boolean mainHandDurability = false;
		public transient boolean pushBossBars = true;
		public transient boolean pushEffectIcons = true;
		public transient boolean pushSubtitles = true;
		public transient boolean reversed = false;
		public transient boolean showIcons = true;
		public transient boolean showWarning = true;
		public transient boolean breakSound = true;
		public transient int warnBelowDurability = 20;
		public transient int warnBelowPercent = 10;
		public transient int warningBob = 3;
	}

	public enum SaturationStyle {
		PACK_OR_TRACED("Pack's AppleSkin Icons"), TRACED("Traced Outline");

		public final String label;

		SaturationStyle(String label) {
			this.label = label;
		}
	}

	public enum SaturationColor {
		AUTO("Auto (contrast)", 0), GOLD("Gold", 0xFFFFD640), WHITE("White", 0xFFFFFFFF), LIGHT_BLUE("Light Blue", 0xFF4FC3F7),
		LIME("Lime", 0xFF9CFF57), MAGENTA("Magenta", 0xFFFF5BD8);

		public final String label;
		public final int argb;

		SaturationColor(String label, int argb) {
			this.label = label;
			this.argb = argb;
		}
	}

	public static class Food {
		public transient SaturationColor saturationColor = SaturationColor.AUTO;
		public transient SaturationStyle saturationStyle = SaturationStyle.PACK_OR_TRACED;
		public boolean tooltipValues = true;
		public transient boolean tooltipValuesAlways = true;
		public boolean saturationOverlay = true;
		public boolean heldFoodPreview = true;
		public transient boolean offhandFoodPreview = true;
		public boolean exhaustionUnderlay = true;
		public transient boolean healthPreview = true;
		public transient boolean debugInfo = true;
		public transient boolean matchVanillaAnimations = true;
		public transient int flashOpacityPercent = 65;
	}

	public static class Durability {
		public boolean warningEnabled = true;
		public transient boolean warningSound = true;
		public transient int warnBelowDurability = 20;
		public transient int warnBelowPercent = 10;
		public transient int warningBob = 3;
		public boolean stopEnabled = true;
		public transient int stopAtDurability = 10;
		public transient boolean allowOverride = true;
	}

	public static class SlotLock {
		public boolean enabled = true;
		public transient boolean showIcon = true;
	}

	public static class Recipes {
		public boolean enabled = true;
		public transient boolean searchTooltips = true;
		public transient boolean onlyInventoryAndCrafting = true;
		public int maxColumns = 9;
	}

	public static class Info {
		public boolean enabled = true;
		public transient boolean background = true;
		public transient boolean textShadow = true;
		public transient int scalePercent = 100;
		public transient boolean hideWithDebugScreen = true;
		public boolean coordinates = true;
		public boolean otherDimension = false;
		public boolean direction = true;
		public boolean fps = true;
		public boolean ping = true;
		public boolean biome = false;
		public boolean light = false;
		public boolean speed = false;
		public boolean worldTime = false;
		public boolean clock = false;
		public boolean chunk = false;
	}

	/**
	 * A HUD piece's position: which side of the screen it is attached to on each axis
	 * (-1 left/top, 0 centre, 1 right/bottom) and how far from that edge, in GUI pixels.
	 * Attaching to the nearest edge keeps it in place when the window or GUI scale changes.
	 */
	public static class HudPos {
		public int anchorX;
		public int anchorY;
		public int x;
		public int y;

		public HudPos() {
		}

		public HudPos(int anchorX, int anchorY, int x, int y) {
			this.anchorX = anchorX;
			this.anchorY = anchorY;
			this.x = x;
			this.y = y;
		}
	}

	public static class ScreenshotSettings {
		public boolean autoCopy = true;
		public boolean preview = true;
		public transient int previewSeconds = 5;
	}

	public static class WaypointSettings {
		public boolean enabled = true;
		public transient boolean namesAlways = false;
		public transient boolean showDistance = true;
		public transient int maxDistance = 0;
		public transient int scalePercent = 100;
		public boolean deathWaypoints = true;
		public transient int deathsToKeep = 3;
		public transient boolean deathChatMessage = true;
	}

	public static class Sounds {
		/** Sound group id -> volume percent. Groups not listed play at 100%. */
		public Map<String, Integer> volumes = new LinkedHashMap<>();
	}

	public enum OutlineMode {
		VANILLA("Vanilla"), OFF("Off"), RAINBOW("Rainbow"), COLOR("Select Color"), VERSATILE("Versatile");

		public final String label;

		OutlineMode(String label) {
			this.label = label;
		}
	}

	public static class Outline {
		public OutlineMode mode = OutlineMode.RAINBOW;
		public int red = 255;
		public int green = 64;
		public int blue = 255;
		public transient int brightnessPercent = 100;
		public transient int opacityPercent = 100;
		public transient int rainbowSpeedPercent = 100;
		public transient double thickness = 1.0;
		public transient boolean autoHide = false;
	}

	public static class LookAt {
		public boolean enabled = true;
		public transient boolean harvestInfo = true;
		public transient boolean blockDetails = true;
		public transient boolean health = true;
		public transient boolean healthAsNumbers = false;
		public transient boolean armor = true;
		public transient boolean horseStats = true;
		public transient boolean villagerInfo = true;
		public transient boolean ownerInfo = true;
		public boolean fluids = false;
		public transient boolean hideInScreens = true;
		public transient int scalePercent = 100;
		public transient int backgroundOpacity = 75;
	}

	public static class LoadingScreens {
		/** Calm screen instead of the Mojang logo at startup and when resource packs reload. */
		public boolean startup = true;
		/** Calm screens while connecting to a server or loading a world. */
		public transient boolean joining = true;
		/** Keep the nether and end portal animations when changing dimension. */
		public transient boolean keepPortals = true;
	}

	public static class ServerListSettings {
		public boolean autoRefresh = true;
		public transient int offlineCheckSeconds = 3;
		public transient int onlineCheckSeconds = 5;
		public boolean alert = true;
		public transient boolean alertSound = true;
	}

	public static class ChatSettings {
		public boolean timestamps = true;
		public boolean timestamps24h = true;
		public boolean stackRepeats = true;
		/** Messages kept in chat (vanilla keeps 100). */
		public transient int historySize = 1000;
		/** Keep chat when leaving a server or world. */
		public boolean keepOnLeave = true;
		/** Right-click a message to copy it. */
		public transient boolean copyOnRightClick = true;
		/** Search box in chat (Ctrl+F or the Find button). */
		public transient boolean search = true;
		/** The Aa button in chat that opens the text formatter. */
		public transient boolean formatterButton = true;
	}

	public static class FormatterSettings {
		public boolean gradient = true;
		public java.util.List<Integer> colors = new java.util.ArrayList<>(java.util.List.of(0x00FFCC, 0x3D7BFF));
		public int solidColor = 0x55FFFF;
		public boolean bold = false;
		public boolean italic = false;
		public boolean underlined = false;
		public boolean strikethrough = false;
		public boolean obfuscated = false;
		public com.nevin.twizkit.feature.TextFormat.Letters letters = com.nevin.twizkit.feature.TextFormat.Letters.NORMAL;
		public com.nevin.twizkit.feature.TextFormat.Fonts font = com.nevin.twizkit.feature.TextFormat.Fonts.NORMAL;
	}

	public enum MapShape {
		ROUND("Round"), SQUARE("Square");

		public final String label;

		MapShape(String label) {
			this.label = label;
		}
	}

	public enum MarkerStyle {
		ARROW("Arrow"), CROSS("Cross"), PLUS("Plus"), DOT("Dot");

		public final String label;

		MarkerStyle(String label) {
			this.label = label;
		}
	}

	public static class MinimapSettings {
		public boolean enabled = true;
		public MapShape shape = MapShape.ROUND;
		/** Turn the map so the way you face is up; off keeps north up. */
		public boolean rotate = false;
		/** Remember explored areas for the full-screen world map. */
		public boolean worldMap = true;
		/** Size on screen in GUI pixels: 16 per chunk shown, set in chunks. */
		public int size = 96;
		/** Thickness of the minimap's border, in GUI pixels (0 = none). */
		public int border = 1;
		/** Colours from the blocks' textures; off: vanilla's map colours. */
		public boolean textureColors = true;
		/** Darker map at night. */
		public boolean dayNight = true;
		/** Remember Nether portals you use and show both ends on the maps. */
		public boolean portals = true;
		/** A faint line of where you've walked this session. */
		public boolean trail = true;
		/** Other players' faces on the maps (only players the game already shows you). */
		public boolean players = true;
		/** Size of other players' faces on the minimap, in GUI pixels. */
		public int playerIconSize = 6;
		/** How you're shown on the maps. */
		public MarkerStyle marker = MarkerStyle.ARROW;
		/** Size of your marker on the minimap, in GUI pixels (the world map draws it a little bigger). */
		public int markerSize = 7;
	}

	public static class Helpers {
		/** Taskbar flash and a Windows notification while Minecraft is in the background. */
		public boolean awayAlerts = true;
		public boolean restartCountdown = true;
		public boolean chestMemory = true;
		/** A grid of what's inside in shulker box tooltips. */
		public boolean shulkerPreview = true;
	}

	public static class Misc {
		/** F3+F4 game mode switcher without operator permission. */
		public transient boolean gameModeSwitcherWithoutOp = true;
	}
}
