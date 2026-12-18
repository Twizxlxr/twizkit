package com.nevin.twizkit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** F3+F4 (and F3+N) without operator permission. The server still decides whether it works. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@ModifyExpressionValue(method = "handleDebugKeys", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/permissions/PermissionCheck;check(Lnet/minecraft/server/permissions/PermissionSet;)Z"))
	private boolean twizkit$allowSwitcher(boolean allowed) {
		return allowed || ConfigManager.get().misc.gameModeSwitcherWithoutOp;
	}
}
