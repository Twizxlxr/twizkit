package com.nevin.twizkit.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Draws an item the way the hotbar does (item, count and durability bar). */
@Mixin(Hud.class)
public interface HudInvoker {
	@Invoker("extractSlot")
	void twizkit$extractSlot(GuiGraphicsExtractor graphics, int x, int y, Player player, ItemStack itemStack, int seed);
}
