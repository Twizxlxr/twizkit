package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsMixin {
	/** Map in boat: rowing normally lowers your hands; keep them up while holding a map. */
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isHandsBusy()Z"))
	private boolean twizkit$mapInBoat(boolean busy, @Local(argsOnly = true) LocalPlayer player) {
		if (busy && ConfigManager.get().overlays.mapInBoat
				&& (player.getMainHandItem().has(DataComponents.MAP_ID) || player.getOffhandItem().has(DataComponents.MAP_ID))) {
			return false;
		}
		return busy;
	}
}
