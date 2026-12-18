package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.FoodTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Adds the food values picture to food tooltips (foods have no tooltip picture of their own). */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
	private void twizkit$foodTooltip(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
		if (cir.getReturnValue().isEmpty()) {
			FoodTooltip food = FoodTooltip.forStack((ItemStack) (Object) this);
			if (food != null) {
				cir.setReturnValue(Optional.of(food));
			}
		}
	}
}
