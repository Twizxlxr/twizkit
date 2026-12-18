package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.SlotLock;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The creative inventory handles clicks itself, so it needs the same lock check. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void twizkit$lockedSlot(@Nullable SlotWidget widget, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		var menu = ((CreativeModeInventoryScreen) (Object) this).getMenu();
		if (SlotLock.blocks(widget == null ? null : widget.slot(), button, input, menu)) {
			ci.cancel();
		}
	}
}
