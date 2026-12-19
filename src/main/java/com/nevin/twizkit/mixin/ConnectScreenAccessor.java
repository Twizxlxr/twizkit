package com.nevin.twizkit.mixin;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Test run only: makes a "Connecting" screen without connecting anywhere, to check how it looks. */
@Mixin(ConnectScreen.class)
public interface ConnectScreenAccessor {
	@Invoker("<init>")
	static ConnectScreen twizkit$create(Screen parent, Component connectFailedTitle) {
		throw new AssertionError();
	}
}
