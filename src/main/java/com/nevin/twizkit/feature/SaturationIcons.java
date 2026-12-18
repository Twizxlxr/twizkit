package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.nevin.twizkit.TwizKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.util.Optional;

/**
 * The gold saturation outlines, traced at run time from whatever hunger icons your resource
 * pack uses (drumsticks, golden carrots, cake...), so they always match the pack. Rebuilt
 * after every resource reload.
 */
public final class SaturationIcons {
	private static final int GOLD = 0xFFFFD640;
	private static final int CONTRAST = 0xFF4FC3F7;
	private static final Traced FULL = new Traced("food_full");
	private static final Traced HALF = new Traced("food_half");

	/** AppleSkin's icon sheet. Resource packs made for AppleSkin include their own version of it. */
	public static final Identifier APPLESKIN_ICONS = Identifier.fromNamespaceAndPath("appleskin", "textures/icons.png");
	private static Object checkedFor;
	private static boolean packIcons;

	private SaturationIcons() {
	}

	/** Does a resource pack provide AppleSkin's icons? Checked again after every resource reload. */
	public static boolean packHasAppleSkinIcons() {
		if (com.nevin.twizkit.config.ConfigManager.get().food.saturationStyle != com.nevin.twizkit.config.ModConfig.SaturationStyle.PACK_OR_TRACED) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		Object sprite;
		try {
			sprite = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI).getSprite(Identifier.withDefaultNamespace("hud/food_full"));
		} catch (RuntimeException e) {
			return false;
		}
		if (sprite != checkedFor) {
			checkedFor = sprite;
			packIcons = mc.getResourceManager().getResource(APPLESKIN_ICONS).isPresent();
		}
		return packIcons;
	}

	/** The pack's AppleSkin exhaustion bar (third row of the sheet), drawn from the right like AppleSkin. */
	public static boolean drawPackExhaustion(GuiGraphicsExtractor g, int right, int top, int width) {
		if (!packHasAppleSkinIcons()) {
			return false;
		}
		g.blit(GuiPipeline.TEXTURED, APPLESKIN_ICONS, right - width, top, 81 - width, 18, width, 9, 256, 256, 0xBFFFFFFF);
		return true;
	}

	/** Part of the outline (0.25, 0.5, 0.75 or 1), filled from the left like vanilla's half hunger icon. */
	public static void draw(GuiGraphicsExtractor g, int x, int y, float part, int color) {
		if (packHasAppleSkinIcons()) {
			// the resource pack's own AppleSkin icons: quarter, half, three quarters, full in the top row
			int u = part >= 1 ? 27 : part >= 0.75F ? 18 : part >= 0.5F ? 9 : 0;
			g.blit(GuiPipeline.TEXTURED, APPLESKIN_ICONS, x, y, u, 0, 9, 9, 256, 256, color);
			return;
		}
		FULL.drawPart(g, x, y, part, color);
	}

	public static void drawFull(GuiGraphicsExtractor g, int x, int y, int color) {
		FULL.draw(g, x, y, color);
	}

	public static void drawHalf(GuiGraphicsExtractor g, int x, int y, int color) {
		HALF.draw(g, x, y, color);
	}

	/** Test runs only: the colour Auto would pick for an icon. */
	public static int autoColorFor(NativeImage image) {
		return Traced.autoColor(image, image.getWidth(), image.getHeight());
	}

	private static final class Traced {
		private final String name;
		private final Identifier textureId;
		private Object builtFor;
		private Object builtColor;
		private TextureResources texture;
		private int width;
		private int height;

		Traced(String name) {
			this.name = name;
			this.textureId = Identifier.fromNamespaceAndPath(TwizKit.ID, "generated/saturation_" + name);
		}

		void drawPart(GuiGraphicsExtractor g, int x, int y, float part, int color) {
			ensure();
			if (texture == null) {
				return;
			}
			int drawW = Math.max(1, Math.round(9 * part));
			int srcW = Math.max(1, Math.round(width * part));
			g.blit(GuiPipeline.TEXTURED, textureId, x, y, 0, 0, drawW, 9, srcW, height, width, height, color);
		}

		void draw(GuiGraphicsExtractor g, int x, int y, int color) {
			ensure();
			if (texture == null) {
				return;
			}
			g.blit(GuiPipeline.TEXTURED, textureId, x, y, 0, 0, 9, 9, width, height, width, height, color);
		}

		private void ensure() {
			Minecraft mc = Minecraft.getInstance();
			TextureAtlasSprite sprite;
			try {
				sprite = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI).getSprite(Identifier.withDefaultNamespace("hud/" + name));
			} catch (RuntimeException e) {
				return; // atlas not ready yet
			}
			var choice = com.nevin.twizkit.config.ConfigManager.get().food.saturationColor;
			if (sprite == builtFor && choice == builtColor) {
				return; // nothing reloaded or changed since last time
			}
			builtFor = sprite;
			builtColor = choice;
			Identifier file = Identifier.withDefaultNamespace("textures/gui/sprites/hud/" + name + ".png");
			Optional<net.minecraft.server.packs.resources.Resource> resource = mc.getResourceManager().getResource(file);
			if (resource.isEmpty()) {
				return;
			}
			try (InputStream in = resource.get().open(); NativeImage source = NativeImage.read(in)) {
				// animated icons are stacked frames: trace only the first (square) frame
				int w = source.getWidth();
				int h = Math.min(source.getHeight(), w);
				int color = choice == com.nevin.twizkit.config.ModConfig.SaturationColor.AUTO ? autoColor(source, w, h) : choice.argb;
				NativeImage outline = new NativeImage(w, h, true);
				for (int px = 0; px < w; px++) {
					for (int py = 0; py < h; py++) {
						if (opaque(source, px, py, w, h) && (!opaque(source, px - 1, py, w, h) || !opaque(source, px + 1, py, w, h)
								|| !opaque(source, px, py - 1, w, h) || !opaque(source, px, py + 1, w, h))) {
							outline.setPixel(px, py, color);
						}
					}
				}
				upload(mc, outline, w, h);
			} catch (Exception e) {
				TwizKit.LOGGER.warn("Could not trace the hunger icon {} for the saturation overlay", name, e);
			}
		}

		/** Gold, unless the icon itself is gold or yellow (golden carrots...): then light blue so it stands out. */
		static int autoColor(NativeImage image, int w, int h) {
			long r = 0, gr = 0, b = 0, n = 0;
			for (int x = 0; x < w; x++) {
				for (int y = 0; y < h; y++) {
					int p = image.getPixel(x, y);
					if (((p >>> 24) & 255) > 32) {
						r += (p >> 16) & 255;
						gr += (p >> 8) & 255;
						b += p & 255;
						n++;
					}
				}
			}
			if (n == 0) {
				return GOLD;
			}
			float[] hsb = java.awt.Color.RGBtoHSB((int) (r / n), (int) (gr / n), (int) (b / n), null);
			float hue = hsb[0] * 360;
			boolean goldish = hue >= 35 && hue <= 70 && hsb[1] > 0.35F && hsb[2] > 0.45F;
			return goldish ? CONTRAST : GOLD;
		}

		private static boolean opaque(NativeImage image, int x, int y, int w, int h) {
			return x >= 0 && y >= 0 && x < w && y < h && ((image.getPixel(x, y) >>> 24) & 255) > 32;
		}

		private void upload(Minecraft mc, NativeImage image, int w, int h) {
			try (image) {
				if (texture != null) {
					mc.getTextureManager().release(textureId);
					texture.close();
				}
				texture = TextureResources.from2dImage(() -> "Saturation " + name, image);
				mc.getTextureManager().registerProvider(textureId, new ExternalTextureProvider(texture));
				width = w;
				height = h;
			}
		}
	}
}
