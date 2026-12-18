package com.nevin.twizkit.mixin;

import com.nevin.twizkit.gui.SettingsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds a small "TwizKit..." button to the top-right corner of the Options screen. */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin extends Screen {
	@Unique
	private Button twizkit$button;

	protected OptionsScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void twizkit$addButton(CallbackInfo ci) {
		Screen self = this;
		this.twizkit$button = this.addRenderableWidget(Button.builder(Component.translatable("twizkit.options_button"),
				b -> this.minecraft.gui.setScreen(new SettingsScreen(self))).bounds(this.width - 86, 6, 80, 20).build());
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void twizkit$moveButton(CallbackInfo ci) {
		if (this.twizkit$button != null) {
			this.twizkit$button.setPosition(this.width - 86, 6);
		}
	}
}
