package com.nevin.twizkit.mixin;

import java.util.List;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The saved servers shown in the multiplayer list. */
@Mixin(ServerSelectionList.class)
public interface ServerSelectionListAccessor {
	@Accessor("onlineServers")
	List<ServerSelectionList.OnlineServerEntry> twizkit$onlineServers();
}
