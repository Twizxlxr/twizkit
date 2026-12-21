package com.nevin.twizkit.mixin;

import com.mojang.serialization.Codec;
import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Mixin(Options.class)
public abstract class OptionsMixin {
	@Mutable
	@Final
	@Shadow
	public KeyMapping[] keyMappings;

	@Mutable
	@Final
	@Shadow
	private OptionInstance<Integer> fov;

	@Shadow
	@Final
	private java.io.File optionsFile;

	/** Adds the mod's keybinds to the controls list before options.txt is read. */
	@Inject(method = "load", at = @At("HEAD"))
	private void twizkit$addKeybinds(CallbackInfo ci) {
		twizkit$migrateOldKeys();
		List<KeyMapping> keys = new ArrayList<>(Arrays.asList(this.keyMappings));
		boolean changed = false;
		for (KeyMapping key : Keybinds.all()) {
			if (!keys.contains(key)) {
				keys.add(key);
				changed = true;
			}
		}
		if (changed) {
			this.keyMappings = keys.toArray(new KeyMapping[0]);
		}
	}

	/** Fullbright: write your real brightness to options.txt, not the fullbright value. */
	@Inject(method = "save", at = @At("HEAD"))
	private void twizkit$realBrightnessBeforeSave(CallbackInfo ci) {
		if (net.minecraft.client.Minecraft.getInstance() != null) {
			com.nevin.twizkit.feature.Fullbright.beforeOptionsSave(net.minecraft.client.Minecraft.getInstance());
		}
	}

	@Inject(method = "save", at = @At("RETURN"))
	private void twizkit$fullbrightAfterSave(CallbackInfo ci) {
		if (net.minecraft.client.Minecraft.getInstance() != null) {
			com.nevin.twizkit.feature.Fullbright.afterOptionsSave(net.minecraft.client.Minecraft.getInstance());
		}
	}

	/** Keybinds saved while the mod was still called "My Mod" are renamed so they keep working. */
	@org.spongepowered.asm.mixin.Unique
	private void twizkit$migrateOldKeys() {
		try {
			java.nio.file.Path path = this.optionsFile.toPath();
			if (!java.nio.file.Files.isRegularFile(path)) {
				return;
			}
			String text = java.nio.file.Files.readString(path, java.nio.charset.StandardCharsets.UTF_8);
			// 1.8.0 had minimap zoom on M; M is the world map now and zoom moved to Z
			if (text.contains("key_key.twizkit.minimap_zoom:key.keyboard.m\n") && !text.contains("key_key.twizkit.world_map")) {
				text = text.replace("key_key.twizkit.minimap_zoom:key.keyboard.m\n", "key_key.twizkit.minimap_zoom:key.keyboard.z\n");
				java.nio.file.Files.writeString(path, text, java.nio.charset.StandardCharsets.UTF_8);
			}
			if (text.contains("key_key.mymod.")) {
				java.nio.file.Files.writeString(path, text.replace("key_key.mymod.", "key_key.twizkit."), java.nio.charset.StandardCharsets.UTF_8);
				com.nevin.twizkit.TwizKit.LOGGER.info("Moved My Mod keybinds over to TwizKit");
			}
		} catch (java.io.IOException e) {
			com.nevin.twizkit.TwizKit.LOGGER.warn("Could not move old keybinds", e);
		}
	}

	/** Extended FOV slider: the vanilla option, but from 1 to 170 instead of 30 to 110. */
	@Inject(method = "<init>", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;fov:Lnet/minecraft/client/OptionInstance;",
			opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
	private void twizkit$widenFov(CallbackInfo ci) {
		if (!ConfigManager.get().fov.extendedRange) {
			return;
		}
		this.fov = new OptionInstance<>(
				"options.fov",
				OptionInstance.noTooltip(),
				(caption, value) -> switch (value) {
					case 70 -> Options.genericValueLabel(caption, Component.translatable("options.fov.min"));
					case 110 -> Options.genericValueLabel(caption, Component.translatable("options.fov.max"));
					default -> Options.genericValueLabel(caption, value);
				},
				new OptionInstance.IntRange(1, 170),
				Codec.DOUBLE.xmap(value -> (int) (value * 40.0 + 70.0), value -> (value.intValue() - 70.0) / 40.0),
				70,
				OptionInstance.NO_ACTION);
	}
}
