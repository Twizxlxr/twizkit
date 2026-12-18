package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.FoodDebugEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the food line to F3 while the game is still building the list (it is locked afterwards). */
@Mixin(DebugScreenEntries.class)
public abstract class DebugScreenEntriesMixin {
	@Inject(method = "bootstrap", at = @At("TAIL"))
	private static void twizkit$addFoodLine(WritableRegistry<DebugScreenEntry> registry, CallbackInfo ci) {
		FoodDebugEntry.register(registry);
	}
}
