package com.nevin.twizkit.mixin;

import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets a quiet re-check update a server's ping bars and tooltip. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public interface OnlineServerEntryInvoker {
	@Invoker("refreshStatus")
	void twizkit$refreshStatus();
}
