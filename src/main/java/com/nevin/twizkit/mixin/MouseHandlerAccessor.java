package com.nevin.twizkit.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Showcase run only: parks the mouse in a corner so tooltips don't cover the screenshots. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	void twizkit$setX(double x);

	@Accessor("ypos")
	void twizkit$setY(double y);
}
