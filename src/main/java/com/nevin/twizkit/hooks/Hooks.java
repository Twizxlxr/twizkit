package com.nevin.twizkit.hooks;

import com.nevin.twizkit.TwizKit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** What still works on this Minecraft version, and telling the player about anything that doesn't. */
public final class Hooks {
	/** Player-facing names, by hook class or by "HookClass.handler". */
	private static final Map<String, String> LABELS = Map.ofEntries(
			Map.entry("AbstractClientPlayerMixin", "Spyglass zoom"),
			Map.entry("AbstractContainerScreenMixin", "Slot lock and recipe item list"),
			Map.entry("AbstractContainerScreenMixin.twizkit$addSearch", "Recipe item list"),
			Map.entry("AbstractContainerScreenMixin.twizkit$drawList", "Recipe item list"),
			Map.entry("AbstractContainerScreenMixin.twizkit$clickList", "Recipe item list"),
			Map.entry("AbstractContainerScreenMixin.twizkit$lockedSlot", "Slot lock"),
			Map.entry("AbstractContainerScreenMixin.twizkit$lockKey", "Slot lock key"),
			Map.entry("BossHealthOverlayMixin", "Moving boss bars"),
			Map.entry("BossHealthOverlayAccessor", "Restart countdown from boss bars"),
			Map.entry("GuiGraphicsExtractorAccessor", "Round minimap"),
			Map.entry("SpriteContentsAccessor", "Map colours from block textures"),
			Map.entry("BuiltInPackSourceMixin", "TwizKit textures"),
			Map.entry("CameraMixin", "Zoom and view bobbing"),
			Map.entry("ClientTooltipComponentMixin", "Food and shulker box tooltips"),
			Map.entry("CreativeModeInventoryScreenMixin", "Slot lock in creative"),
			Map.entry("DebugScreenEntriesMixin", "Food stats in F3"),
			Map.entry("ElderGuardianParticleGroupMixin", "Elder Guardian overlay toggle"),
			Map.entry("FirstPersonHandsMixin", "Map in boat"),
			Map.entry("FirstPersonRendererMixin", "Shield, totem and item size in first person"),
			Map.entry("FirstPersonRendererMixin.twizkit$riptideShield", "Riptide shield fix"),
			Map.entry("FogRendererMixin", "Fog settings"),
			Map.entry("FoodDataAccessor", "Exhaustion bar"),
			Map.entry("GameModeSwitcherScreenMixin", "F3+F4 without permission"),
			Map.entry("GameRendererMixin", "Night Vision brightness"),
			Map.entry("HudInvoker", "Armor HUD items"),
			Map.entry("HudMixin", "HUD features (food overlay, crosshair indicator, hotbar warnings, overlays)"),
			Map.entry("HudMixin.twizkit$hideHud", "Hide HUD while zoomed"),
			Map.entry("HudMixin.twizkit$hudPieces", "HUD overlays (info, armor, look-at, waypoints)"),
			Map.entry("HudMixin.twizkit$exhaustion", "Exhaustion bar"),
			Map.entry("HudMixin.twizkit$foodOverlays", "Saturation and food preview"),
			Map.entry("HudMixin.twizkit$beginHearts", "Health preview"),
			Map.entry("HudMixin.twizkit$recordHeart", "Health preview"),
			Map.entry("HudMixin.twizkit$healthPreview", "Health preview"),
			Map.entry("HudMixin.twizkit$hotbarWarnings", "Hotbar durability warnings"),
			Map.entry("HudMixin.twizkit$targetCrosshair", "Crosshair indicator"),
			Map.entry("HudMixin.twizkit$pumpkin", "Pumpkin overlay toggle"),
			Map.entry("HudMixin.twizkit$zoomSpyglassOverlay", "Spyglass overlay while zoomed"),
			Map.entry("ItemStackMixin", "Food and shulker box tooltips"),
			Map.entry("KeyboardHandlerMixin", "F3+F4 without permission"),
			Map.entry("KeyMappingMixin", "Extra keys"),
			Map.entry("LevelRendererMixin", "Block outline"),
			Map.entry("LightmapExtractorMixin", "Fullbright"),
			Map.entry("MinecraftMixin", "Everything (TwizKit's tick hook)"),
			Map.entry("MinecraftMixin.twizkit$endTick", "Everything (TwizKit's tick hook)"),
			Map.entry("MinecraftMixin.twizkit$lockedHandSwap", "Slot lock for swap hands"),
			Map.entry("MobEffectFogEnvironmentMixin", "Blindness and darkness fog"),
			Map.entry("MobEffectInstanceMixin", "Remove darkness effect"),
			Map.entry("MouseHandlerMixin", "Scroll zoom and zoom sensitivity"),
			Map.entry("MultiPlayerGameModeMixin", "Durability guard and slot lock drops"),
			Map.entry("MultiPlayerGameModeMixin.twizkit$lockedDrop", "Slot lock drops"),
			Map.entry("OptionInstanceAccessor", "Fullbright"),
			Map.entry("OptionsMixin", "Keybinds, FOV slider and fullbright saving"),
			Map.entry("OptionsMixin.twizkit$addKeybinds", "TwizKit keybinds"),
			Map.entry("OptionsMixin.twizkit$widenFov", "Extended FOV slider"),
			Map.entry("OptionsScreenMixin", "TwizKit button in Options"),
			Map.entry("ScreenEffectRendererMixin", "Fire height and totem animation size"),
			Map.entry("ScreenshotMixin", "Screenshot preview"),
			Map.entry("SlotWidgetMixin", "Slot lock padlock"),
			Map.entry("SlotWrapperAccessor", "Slot lock in creative"),
			Map.entry("SoundEngineMixin", "Sound volume sliders"),
			Map.entry("LoadingOverlayMixin", "Calm startup screen"),
			Map.entry("LevelLoadingScreenMixin", "Calm joining screen"),
			Map.entry("JoiningScreensMixin", "Calm message screens"),
			Map.entry("ConnectScreenMixin", "Calm connecting screen"),
			Map.entry("ConnectScreenAccessor", "Test run only"),
			Map.entry("MouseHandlerAccessor", "Test run only"),
			Map.entry("JoinMultiplayerScreenMixin", "Live server status"),
			Map.entry("ServerSelectionListAccessor", "Live server status"),
			Map.entry("OnlineServerEntryInvoker", "Live server status"),
			Map.entry("ChatComponentMixin", "Chat tweaks (timestamps, stacking, history, search)"),
			Map.entry("ChatScreenMixin", "Chat buttons (search, copy, text formatter)"),
			Map.entry("ChatScreenAccessor", "Chat search"),
			Map.entry("SubtitleOverlayMixin", "Moving subtitles"));

	private static final Set<String> failedTicks = new LinkedHashSet<>();
	private static final Set<String> reported = new LinkedHashSet<>();
	private static int lastCount = -1;

	private Hooks() {
	}

	/** False if this whole hook class failed to attach (accessors must not be used then). */
	public static boolean isOk(String hookClass) {
		return !HookGuard.broken().containsKey(hookClass);
	}

	public static String label(String key) {
		String label = LABELS.get(key);
		if (label == null && key.contains(".")) {
			label = LABELS.get(key.substring(0, key.indexOf('.')));
		}
		return label != null ? label : key;
	}

	/** Player-facing names of everything that's off, without repeats. */
	public static List<String> brokenFeatures() {
		Set<String> names = new LinkedHashSet<>();
		HookGuard.broken().keySet().stream().sorted().forEach(key -> names.add(label(key)));
		names.addAll(failedTicks);
		return new ArrayList<>(names);
	}

	/** Runs one feature's tick; if it throws, that feature is turned off instead of crashing the game. */
	public static void tick(String feature, Runnable tick) {
		if (failedTicks.contains(feature)) {
			return;
		}
		try {
			tick.run();
		} catch (RuntimeException | LinkageError e) {
			failedTicks.add(feature);
			TwizKit.LOGGER.error("{} stopped working on this Minecraft version and was turned off", feature, e);
		}
	}

	/** Every tick: tells the player in chat when something new has been turned off. */
	public static void reportIfNeeded(Minecraft mc) {
		int count = HookGuard.broken().size() + failedTicks.size();
		if (count == lastCount || mc.player == null) {
			return;
		}
		lastCount = count;
		List<String> fresh = new ArrayList<>();
		for (String name : brokenFeatures()) {
			if (reported.add(name)) {
				fresh.add(name);
			}
		}
		if (fresh.isEmpty()) {
			return;
		}
		HookGuard.broken().forEach((key, reason) -> TwizKit.LOGGER.warn("Hook {} is off: {}", key, reason));
		mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[TwizKit] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal("Not working on this Minecraft version, so switched off: ").withStyle(ChatFormatting.YELLOW))
				.append(Component.literal(String.join(", ", fresh)).withStyle(ChatFormatting.WHITE))
				.append(Component.literal(". Everything else works. Update TwizKit to fix this.").withStyle(ChatFormatting.YELLOW)));
	}
}
