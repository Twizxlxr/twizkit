package com.nevin.twizkit.mixin;

import com.nevin.twizkit.TwizKit;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Loads this mod's own textures and text (icons, sprites, key names) when Fabric API is not
 * installed. Normally Fabric API does this for every mod; on a brand-new snapshot it may not be
 * out yet, so the mod adds itself as an always-on built-in resource pack instead.
 */
@Mixin(BuiltInPackSource.class)
public abstract class BuiltInPackSourceMixin {
	@Inject(method = "loadPacks", at = @At("TAIL"))
	private void twizkit$addOwnResources(Consumer<Pack> result, CallbackInfo ci) {
		if (!((Object) this instanceof ClientPackSource)) {
			return;
		}
		FabricLoader loader = FabricLoader.getInstance();
		if (loader.isModLoaded("fabric-resource-loader-v0") || loader.isModLoaded("fabric-resource-loader-v1")) {
			return; // Fabric API already loads mod resources
		}
		loader.getModContainer(TwizKit.ID).ifPresent(mod -> {
			Path root = mod.getRootPaths().getFirst();
			PackLocationInfo info = new PackLocationInfo(TwizKit.ID, Component.literal("TwizKit"), PackSource.BUILT_IN, Optional.empty());
			Pack pack = Pack.readMetaAndCreate(info, new PathPackResources.PathResourcesSupplier(root), PackType.CLIENT_RESOURCES,
					new PackSelectionConfig(true, Pack.Position.BOTTOM, false));
			if (pack != null) {
				result.accept(pack);
			} else {
				TwizKit.LOGGER.warn("Could not load the mod's own textures and text");
			}
		});
	}
}
