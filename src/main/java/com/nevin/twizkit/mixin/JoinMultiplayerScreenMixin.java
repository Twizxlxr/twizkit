package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.ServerStatusWatch;
import com.nevin.twizkit.hooks.Hooks;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Live server list: re-checks servers by itself and says when one comes online. */
@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin {
	@Shadow
	protected @Nullable ServerSelectionList serverSelectionList;

	@Inject(method = "tick", at = @At("TAIL"))
	private void twizkit$liveStatus(CallbackInfo ci) {
		if (this.serverSelectionList != null && Hooks.isOk("ServerSelectionListAccessor")) {
			ServerStatusWatch.tick(((JoinMultiplayerScreen) (Object) this).getPinger(), ((ServerSelectionListAccessor) this.serverSelectionList).twizkit$onlineServers());
		}
	}
}
