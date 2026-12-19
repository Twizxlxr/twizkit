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
		public boolean extendedRange = true;
	}

	public static class Lighting {
		/** Brightness the fullbright key sets, 1.0 = vanilla 100%, 15.0 = 1500%. */
		public double fullbrightGamma = 15.0;
		public boolean hideDarknessWhileFullbright = true;
		/** 0 = fog keeps its normal colour, 1 = fully brightened. */
		public double fogBrightnessWhileFullbright = 0.5;
		/** Whether the Night Vision effect brightens the screen. */
		public boolean nightVisionEffect = false;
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
		public boolean mapInBoat = true;
		public boolean riptideShieldFix = true;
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
		public double zoomInSeconds = 1.0;
		public double zoomOutSeconds = 0.5;
		public Transition zoomInTransition = Transition.EASE_OUT_EXP;
		public Transition zoomOutTransition = Transition.EASE_OUT_EXP;
		/** Zoom the hand together with the world. */
		public boolean affectHand = true;
		public KeyBehaviour keyBehaviour = KeyBehaviour.HOLD;
		public boolean scrollZoom = true;
		public int scrollSteps = 10;
		/** Percent: 150 = each step zooms 1.5x further. */
		public int zoomPerStepPercent = 150;
		public int scrollSmoothness = 70;
		public boolean rememberScrollSteps = false;
		public int relativeSensitivity = 100;
		public boolean relativeViewBobbing = true;
		public boolean cinematicCamera = false;
		public SpyglassBehaviour spyglassBehaviour = SpyglassBehaviour.COMBINE;
		public Visibility spyglassOverlay = Visibility.HOLDING;
		public SpyglassSound spyglassSound = SpyglassSound.WITH_OVERLAY;
		public double secondaryZoomAmount = 4.0;
		public double secondaryZoomInSeconds = 10.0;
		public double secondaryZoomOutSeconds = 1.0;
		public boolean secondaryHideHud = true;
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
		public HudStyle style = HudStyle.HOTBAR;
		public Orientation orientation = Orientation.HORIZONTAL;
		public WhenShown shown = WhenShown.NOT_EMPTY;
		public OffhandSlot offhandSlot = OffhandSlot.ADHERE;
		public DurabilityDisplay durabilityDisplay = DurabilityDisplay.BAR;
		public boolean offhandDurability = true;
		public boolean mainHandDurability = false;
		public boolean pushBossBars = true;
		public boolean pushEffectIcons = true;
		public boolean pushSubtitles = true;
		public boolean reversed = false;
		public boolean showIcons = true;
		public boolean showWarning = true;
		public boolean breakSound = true;
		public int warnBelowDurability = 20;
		public int warnBelowPercent = 10;
		public int warningBob = 3;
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
		public SaturationColor saturationColor = SaturationColor.AUTO;
		public SaturationStyle saturationStyle = SaturationStyle.PACK_OR_TRACED;
		public boolean tooltipValues = true;
		public boolean tooltipValuesAlways = true;
		public boolean saturationOverlay = true;
		public boolean heldFoodPreview = true;
		public boolean offhandFoodPreview = true;
		public boolean exhaustionUnderlay = true;
		public boolean healthPreview = true;
		public boolean debugInfo = true;
		public boolean matchVanillaAnimations = true;
		public int flashOpacityPercent = 65;
	}

	public static class Durability {
		public boolean warningEnabled = true;
		public boolean warningSound = true;
		public int warnBelowDurability = 20;
		public int warnBelowPercent = 10;
		public int warningBob = 3;
		public boolean stopEnabled = true;
		public int stopAtDurability = 10;
		public boolean allowOverride = true;
	}

	public static class SlotLock {
		public boolean enabled = true;
		public boolean showIcon = true;
	}

	public static class Recipes {
		public boolean enabled = true;
		public boolean searchTooltips = true;
		public boolean onlyInventoryAndCrafting = true;
		public int maxColumns = 9;
	}

	public static class Info {
		public boolean enabled = true;
		public boolean background = true;
		public boolean textShadow = true;
		public int scalePercent = 100;
		public boolean hideWithDebugScreen = true;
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
		public int previewSeconds = 5;
	}

	public static class WaypointSettings {
		public boolean enabled = true;
		public boolean namesAlways = false;
		public boolean showDistance = true;
		public int maxDistance = 0;
		public int scalePercent = 100;
		public boolean deathWaypoints = true;
		public int deathsToKeep = 3;
		public boolean deathChatMessage = true;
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
		public int brightnessPercent = 100;
		public int opacityPercent = 100;
		public int rainbowSpeedPercent = 100;
		public double thickness = 1.5;
		public boolean autoHide = false;
	}

	public static class LookAt {
		public boolean enabled = true;
		public boolean harvestInfo = true;
		public boolean blockDetails = true;
		public boolean health = true;
		public boolean healthAsNumbers = false;
		public boolean armor = true;
		public boolean horseStats = true;
		public boolean villagerInfo = true;
		public boolean ownerInfo = true;
		public boolean fluids = false;
		public boolean hideInScreens = true;
		public int scalePercent = 100;
		public int backgroundOpacity = 75;
	}

	public static class LoadingScreens {
		/** Calm screen instead of the Mojang logo at startup and when resource packs reload. */
		public boolean startup = true;
		/** Calm screens while connecting to a server or loading a world. */
		public boolean joining = true;
		/** Keep the nether and end portal animations when changing dimension. */
		public boolean keepPortals = true;
	}

	public static class ServerListSettings {
		public boolean autoRefresh = true;
		public int offlineCheckSeconds = 3;
		public int onlineCheckSeconds = 5;
		public boolean alert = true;
		public boolean alertSound = true;
	}

	public static class ChatSettings {
		public boolean timestamps = true;
		public boolean timestamps24h = true;
		public boolean stackRepeats = true;
		/** Messages kept in chat (vanilla keeps 100). */
		public int historySize = 1000;
		/** Keep chat when leaving a server or world. */
		public boolean keepOnLeave = true;
		/** Right-click a message to copy it. */
		public boolean copyOnRightClick = true;
		/** Search box in chat (Ctrl+F or the Find button). */
		public boolean search = true;
		/** The Aa button in chat that opens the text formatter. */
		public boolean formatterButton = true;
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

	public static class Misc {
		/** F3+F4 game mode switcher without operator permission. */
		public boolean gameModeSwitcherWithoutOp = true;
	}
}
