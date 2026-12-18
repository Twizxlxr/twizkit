package com.nevin.twizkit.feature;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.Registry;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** A "Food" line on the F3 screen. It can be shown or hidden in F3 + F6 like other F3 lines. */
public final class FoodDebugEntry implements DebugScreenEntry {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(TwizKit.ID, "food");

	/** Called while the game builds its list of F3 lines (from DebugScreenEntriesMixin). */
	public static void register(net.minecraft.core.WritableRegistry<DebugScreenEntry> registry) {
		Registry.register(registry, ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, ID), new FoodDebugEntry());
	}

	@Override
	public void display(DebugScreenDisplayer lines, @Nullable Level level, @Nullable LevelChunk clientChunk, @Nullable LevelChunk chunk) {
		Minecraft mc = Minecraft.getInstance();
		if (level == null || mc.player == null || !ConfigManager.get().food.debugInfo) {
			return;
		}
		FoodData food = mc.player.getFoodData();
		Float exhaustion = FoodInfo.exhaustion(mc);
		String text = String.format(Locale.ROOT, "Food: hunger %d, saturation %.1f, exhaustion %s", food.getFoodLevel(), food.getSaturationLevel(),
				exhaustion == null ? "unknown on servers" : String.format(Locale.ROOT, "%.2f / %.0f", exhaustion, FoodInfo.MAX_EXHAUSTION));
		lines.addToGroup(DebugGroups.MISC, text);
	}
}
