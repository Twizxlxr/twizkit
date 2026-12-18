package com.nevin.twizkit.mixin;

import com.nevin.twizkit.feature.SlotLock;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Padlock in the corner of locked slots. */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {
	@Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
	private void twizkit$lockIcon(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		SlotWidget self = (SlotWidget) (Object) this;
		if (self.slot().isActive() && SlotLock.isLocked(self.slot())) {
			SlotLock.drawIcon(graphics, self.getX() + 1, self.getY() + 1);
		}
	}
}
