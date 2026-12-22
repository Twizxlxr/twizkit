package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.FoodTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells the game how to draw the food and shulker box tooltip pictures. */
@Mixin(ClientTooltipComponent.class)
public interface ClientTooltipComponentMixin {
	@Inject(method = "create(Lnet/minecraft/world/inventory/tooltip/TooltipComponent;)Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipComponent;",
			at = @At("HEAD"), cancellable = true)
	private static void twizkit$foodTooltip(TooltipComponent component, CallbackInfoReturnable<ClientTooltipComponent> cir) {
		if (component instanceof FoodTooltip food) {
			cir.setReturnValue(new FoodTooltip.Client(food));
		} else if (component instanceof com.nevin.twizkit.feature.ContainerTooltip container) {
			cir.setReturnValue(new com.nevin.twizkit.feature.ContainerTooltip.Client(container));
		}
	}
}
