package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.nevin.twizkit.hooks.Hooks;
import com.nevin.twizkit.mixin.SpriteContentsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Map colours from the blocks' real textures (the average colour of the top face, like it looks from above),
 * so paths, deepslate, stone bricks and resource packs look right instead of sharing vanilla's few map colours.
 */
public final class BlockTextureColors {
	/** Average colour of the top face (RGB, before any tint) and the tint index it uses (-1 for none). */
	public record Look(int raw, int tintIndex) {
	}

	private static final Look NONE = new Look(-1, -1);
	private static final Map<BlockState, Look> CACHE = new ConcurrentHashMap<>();
	private static volatile @Nullable Object modelSet;

	private BlockTextureColors() {
	}

	public static boolean enabled() {
		return com.nevin.twizkit.config.ConfigManager.get().minimap.textureColors && Hooks.isOk("SpriteContentsAccessor");
	}

	/** Whether block models are loaded (not during the first moments of startup). */
	public static boolean ready() {
		try {
			return Minecraft.getInstance().getModelManager().getBlockStateModelSet() != null;
		} catch (RuntimeException e) {
			return false;
		}
	}

	public static Look look(BlockState state) {
		if (!ready()) {
			return NONE;
		}
		Minecraft mc = Minecraft.getInstance();
		Object models = mc.getModelManager().getBlockStateModelSet();
		if (models != modelSet) {
			// resource packs reloaded: colours may have changed
			CACHE.clear();
			modelSet = models;
		}
		return CACHE.computeIfAbsent(state, BlockTextureColors::compute);
	}

	private static Look compute(BlockState state) {
		try {
			BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
			List<BlockStateModelPart> parts = new ArrayList<>();
			model.collectParts(RandomSource.create(42L), parts);
			// the faces seen from above: up-facing quads first, then any quad facing up, then any quad at all
			List<BakedQuad> quads = new ArrayList<>();
			for (BlockStateModelPart part : parts) {
				quads.addAll(part.getQuads(Direction.UP));
			}
			if (quads.isEmpty()) {
				for (BlockStateModelPart part : parts) {
					for (BakedQuad quad : part.getQuads(null)) {
						if (quad.direction() == Direction.UP) {
							quads.add(quad);
						}
					}
				}
			}
			if (quads.isEmpty()) {
				for (BlockStateModelPart part : parts) {
					quads.addAll(part.getQuads(null));
				}
			}
			long r = 0, g = 0, b = 0, n = 0;
			int tint = -1;
			for (BakedQuad quad : quads) {
				int[] avg = average(quad.materialInfo().sprite());
				if (avg == null) {
					continue;
				}
				r += avg[0];
				g += avg[1];
				b += avg[2];
				n += avg[3];
				if (quad.materialInfo().isTinted() && tint < 0) {
					tint = quad.materialInfo().tintIndex();
				}
			}
			if (n == 0) {
				int[] avg = average(model.particleMaterial().sprite());
				if (avg == null || avg[3] == 0) {
					return NONE;
				}
				r = avg[0];
				g = avg[1];
				b = avg[2];
				n = avg[3];
			}
			return new Look((int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n), tint);
		} catch (RuntimeException e) {
			return NONE;
		}
	}

	/** Sums of r, g, b over the visible pixels of the first frame, and how many there were. */
	private static int @Nullable [] average(@Nullable TextureAtlasSprite sprite) {
		if (sprite == null) {
			return null;
		}
		NativeImage image = ((SpriteContentsAccessor) sprite.contents()).twizkit$originalImage();
		if (image == null) {
			return null;
		}
		int w = Math.min(sprite.contents().width(), image.getWidth());
		int h = Math.min(sprite.contents().height(), image.getHeight());
		int r = 0, g = 0, b = 0, n = 0;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int argb = image.getPixel(x, y);
				if ((argb >>> 24) < 26) {
					continue;
				}
				r += argb >> 16 & 255;
				g += argb >> 8 & 255;
				b += argb & 255;
				n++;
			}
		}
		return n == 0 ? new int[] {0, 0, 0, 0} : new int[] {r, g, b, n};
	}

	/** A grey (tinted) texture times its tint, a little brighter, as tinted blocks look lit in game. */
	public static int multiply(int rgb, int tint) {
		int r = Math.min(255, (rgb >> 16 & 255) * (tint >> 16 & 255) * 5 / (255 * 4));
		int g = Math.min(255, (rgb >> 8 & 255) * (tint >> 8 & 255) * 5 / (255 * 4));
		int b = Math.min(255, (rgb & 255) * (tint & 255) * 5 / (255 * 4));
		return r << 16 | g << 8 | b;
	}

	private static @Nullable BlockTintSource tintSource(BlockState state, int index) {
		try {
			return Minecraft.getInstance().getBlockColors().getTintSource(state, index);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** The block's colour where it stands, with its biome or block tint; -1 when there's no texture colour. */
	public static int inWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		Look look = look(state);
		if (look.raw() < 0) {
			return -1;
		}
		if (look.tintIndex() < 0) {
			return look.raw();
		}
		BlockTintSource source = tintSource(state, look.tintIndex());
		return source == null ? look.raw() : multiply(look.raw(), source.colorInWorld(state, level, pos));
	}

	/** The block's colour with its default tint (no world needed); -1 when there's no texture colour. */
	public static int plain(BlockState state) {
		Look look = look(state);
		if (look.raw() < 0) {
			return -1;
		}
		if (look.tintIndex() < 0) {
			return look.raw();
		}
		BlockTintSource source = tintSource(state, look.tintIndex());
		return source == null ? look.raw() : multiply(look.raw(), source.color(state));
	}

	/** Fallback for when textures aren't available: the vanilla map colour. */
	public static int mapColor(BlockState state) {
		MapColor color = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return color == MapColor.NONE ? -1 : color.col;
	}
}
