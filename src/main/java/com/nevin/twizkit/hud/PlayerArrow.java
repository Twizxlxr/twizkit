package com.nevin.twizkit.hud;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig.MarkerStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * You on the maps: a smooth marker (white with a soft dark edge) in the style picked in settings. The arrow
 * turns with you; the cross, plus and dot stay still.
 */
public final class PlayerArrow {
	private static final int RES = 64;
	/** The arrow pointing up, in -1..1: tip, back left, notch, back right. */
	private static final float[][] ARROW = {{0, -0.92F}, {-0.56F, 0.76F}, {0, 0.38F}, {0.56F, 0.76F}};
	private static final Map<MarkerStyle, Identifier> TEXTURES = new EnumMap<>(MarkerStyle.class);

	private PlayerArrow() {
	}

	private interface Shape {
		boolean inside(float x, float y, float grow);
	}

	private static boolean insidePolygon(float[][] poly, float x, float y) {
		boolean in = false;
		for (int i = 0, j = poly.length - 1; i < poly.length; j = i++) {
			float xi = poly[i][0], yi = poly[i][1], xj = poly[j][0], yj = poly[j][1];
			if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
				in = !in;
			}
		}
		return in;
	}

	private static float[][] grown(float[][] shape, float amount) {
		// push each point out from the shape's middle
		float cx = 0, cy = 0.2F;
		float[][] out = new float[shape.length][];
		for (int i = 0; i < shape.length; i++) {
			float dx = shape[i][0] - cx, dy = shape[i][1] - cy;
			float len = (float) Math.sqrt(dx * dx + dy * dy);
			out[i] = new float[] {shape[i][0] + dx / len * amount, shape[i][1] + dy / len * amount};
		}
		return out;
	}

	private static boolean plus(float x, float y, float grow) {
		float arm = 0.2F + grow;
		float reach = 0.78F + grow;
		return (Math.abs(x) < arm && Math.abs(y) < reach) || (Math.abs(y) < arm && Math.abs(x) < reach);
	}

	private static Shape shape(MarkerStyle style) {
		return switch (style) {
			case ARROW -> {
				float[][] edge = grown(ARROW, 0.2F);
				yield (x, y, grow) -> insidePolygon(grow > 0 ? edge : ARROW, x, y);
			}
			case PLUS -> PlayerArrow::plus;
			case CROSS -> (x, y, grow) -> {
				// the plus turned 45 degrees
				float c = 0.70710677F;
				return plus(x * c - y * c, x * c + y * c, grow);
			};
			case DOT -> (x, y, grow) -> x * x + y * y < (0.55F + grow) * (0.55F + grow);
		};
	}

	private static Identifier make(Minecraft mc, MarkerStyle style) {
		Shape shape = shape(style);
		NativeImage image = new NativeImage(RES, RES, true);
		int samples = 4;
		for (int py = 0; py < RES; py++) {
			for (int px = 0; px < RES; px++) {
				int inner = 0, outer = 0;
				for (int sy = 0; sy < samples; sy++) {
					for (int sx = 0; sx < samples; sx++) {
						float x = ((px + (sx + 0.5F) / samples) / RES) * 2 - 1;
						float y = ((py + (sy + 0.5F) / samples) / RES) * 2 - 1;
						if (shape.inside(x, y, 0)) {
							inner++;
						}
						if (shape.inside(x, y, 0.16F)) {
							outer++;
						}
					}
				}
				float a = inner / (float) (samples * samples);
				float o = outer / (float) (samples * samples) * 0.8F;
				// white over a soft dark edge
				float alpha = a + o * (1 - a);
				int grey = alpha <= 0 ? 0 : Math.round(255 * a / alpha);
				image.setPixel(px, py, Math.round(alpha * 255) << 24 | grey << 16 | grey << 8 | grey);
			}
		}
		TextureResources texture = TextureResources.from2dImage(() -> "TwizKit player marker", image,
				RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		image.close();
		Identifier id = Identifier.fromNamespaceAndPath(TwizKit.ID, "map/player_" + style.name().toLowerCase(Locale.ROOT));
		mc.getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
		return id;
	}

	/** Your marker size on the minimap, from settings. */
	public static float minimapSize() {
		return Math.clamp(ConfigManager.get().minimap.markerSize, 4, 16);
	}

	/** Draws your marker centred on (x, y), facing degrees (0 = up) when it's the arrow, size GUI pixels across. */
	public static void draw(GuiGraphicsExtractor g, float x, float y, float degrees, float size) {
		Minecraft mc = Minecraft.getInstance();
		MarkerStyle style = ConfigManager.get().minimap.marker;
		if (style == null) {
			style = MarkerStyle.ARROW;
		}
		if (style == MarkerStyle.PLUS) {
			// a crisp pixel plus like Xaero's: one-pixel white arms with a one-pixel dark edge
			int cx = Math.round(x), cy = Math.round(y);
			int arm = Math.max(2, Math.round(size / 2F));
			g.fill(cx - arm - 1, cy - 1, cx + arm + 2, cy + 2, 0xE0101216);
			g.fill(cx - 1, cy - arm - 1, cx + 2, cy + arm + 2, 0xE0101216);
			g.fill(cx - arm, cy, cx + arm + 1, cy + 1, 0xFFFFFFFF);
			g.fill(cx, cy - arm, cx + 1, cy + arm + 1, 0xFFFFFFFF);
			return;
		}
		Identifier texture = TEXTURES.computeIfAbsent(style, s -> make(mc, s));
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		if (style == MarkerStyle.ARROW) {
			g.pose().rotate((float) Math.toRadians(degrees));
		}
		g.pose().scale(size / 32F, size / 32F);
		g.blit(GuiPipeline.TEXTURED, texture, -16, -16, 0, 0, 32, 32, RES, RES, RES, RES, 0xFFFFFFFF);
		g.pose().popMatrix();
	}
}
