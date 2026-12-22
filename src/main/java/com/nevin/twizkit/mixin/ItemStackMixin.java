package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.ContainerTooltip;
import com.nevin.twizkit.feature.FoodTooltip;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.function.Consumer;

/** Adds a picture to food tooltips (food values) and shulker boxes (what's inside), which have none of their own. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
	private void twizkit$foodTooltip(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
		if (cir.getReturnValue().isEmpty()) {
			FoodTooltip food = FoodTooltip.forStack((ItemStack) (Object) this);
			if (food != null) {
				cir.setReturnValue(Optional.of(food));
				return;
			}
			ContainerTooltip container = ContainerTooltip.forStack((ItemStack) (Object) this);
			if (container != null) {
				cir.setReturnValue(Optional.of(container));
			}
		}
	}

	/** The picture shows everything inside, so leave out the game's list of the first five. */
	@Inject(method = "addToTooltip(Lnet/minecraft/core/component/DataComponentType;Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/item/component/TooltipDisplay;Ljava/util/function/Consumer;Lnet/minecraft/world/item/TooltipFlag;)V",
			at = @At("HEAD"), cancellable = true)
	private void twizkit$noContainerList(DataComponentType<?> type, Item.TooltipContext context, TooltipDisplay display,
	                                     Consumer<Component> lines, TooltipFlag flag, CallbackInfo ci) {
		if (type == DataComponents.CONTAINER && ContainerTooltip.forStack((ItemStack) (Object) this) != null) {
			ci.cancel();
		}
	}
}
