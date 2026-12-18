package com.nevin.twizkit.feature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.config.ModConfig.OutlineMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;

/**
 * Block selection outline colours, modelled on Euphoria Patches' options.
 *
 * Works with shader packs too: Complementary/Euphoria only treat the outline as "the selection
 * outline" (and recolour it) when it is vanilla's exact black at 40% opacity. Any other colour
 * is drawn as it is.
 */
public final class BlockOutline {
	private BlockOutline() {
	}

	private static ModConfig.Outline cfg() {
		return ConfigManager.get().outline;
	}

	/** Should the outline be skipped entirely right now? */
	public static boolean hidden(Minecraft mc) {
		ModConfig.Outline c = cfg();
		return c.mode == OutlineMode.OFF || (c.autoHide && mc.player != null && mc.player.getMainHandItem().isEmpty());
	}

	public static float width(float vanillaWidth) {
		return cfg().mode == OutlineMode.VANILLA ? vanillaWidth : (float) (vanillaWidth * cfg().thickness);
	}

	private static float brightness() {
		return cfg().brightnessPercent / 100.0F;
	}

	private static int alpha() {
		return Math.clamp(cfg().opacityPercent * 255 / 100, 0, 255);
	}

	/** The outline colour for modes that use one colour for the whole outline. */
	public static int color(Minecraft mc, BlockOutlineRenderState state, int vanillaColor) {
		ModConfig.Outline c = cfg();
		return switch (c.mode) {
			case COLOR -> ARGB.color(alpha(), (int) (c.red * brightness()), (int) (c.green * brightness()), (int) (c.blue * brightness()));
			case VERSATILE -> versatile(mc, state.pos());
			default -> vanillaColor;
		};
	}

	/** Light outline on dark blocks, dark outline on light blocks. */
	private static int versatile(Minecraft mc, BlockPos pos) {
		if (mc.level == null) {
			return ARGB.color(alpha(), 255, 255, 255);
		}
		int rgb = mc.level.getBlockState(pos).getMapColor(mc.level, pos).col;
		float luminance = (0.299F * ((rgb >> 16) & 255) + 0.587F * ((rgb >> 8) & 255) + 0.114F * (rgb & 255)) / 255.0F;
		int v = luminance < 0.45F ? (int) (235 * brightness()) : (int) (25 * brightness());
		return ARGB.color(alpha(), v, v, v);
	}

	/** Euphoria's rainbow: hue from the point's world position plus time. */
	public static int rainbowAt(double worldX, double worldY, double worldZ) {
		double seconds = System.nanoTime() / 1.0e9;
		double pos = (worldX + worldY + worldZ) * 0.2;
		double hue = fract(seconds * 0.25 * cfg().rainbowSpeedPercent / 100.0 + pos) * 6.0;
		float b = brightness();
		float r = (float) Math.clamp(Math.abs(mod(hue + 0.0, 6.0) - 3.0) - 1.0, 0.0, 1.0) * b;
		float g = (float) Math.clamp(Math.abs(mod(hue + 4.0, 6.0) - 3.0) - 1.0, 0.0, 1.0) * b;
		float bl = (float) Math.clamp(Math.abs(mod(hue + 2.0, 6.0) - 3.0) - 1.0, 0.0, 1.0) * b;
		return ARGB.color(alpha(), (int) (r * 255), (int) (g * 255), (int) (bl * 255));
	}

	/** Rainbow mode: draws the outline edges with a colour per point instead of one colour. */
	public static void submitRainbow(PoseStack poseStack, SubmitNodeCollector collector, RenderType renderType,
	                                 BlockOutlineRenderState state, float width) {
		BlockPos pos = state.pos();
		Vector3f normal = new Vector3f();
		collector.submitCustomGeometry(poseStack, renderType, (pose, builder) ->
				state.shape().forAllEdges((x1, y1, z1, x2, y2, z2) -> {
					normal.set((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
					vertex(builder, pose, x1, y1, z1, normal, width, pos);
					vertex(builder, pose, x2, y2, z2, normal, width, pos);
				}));
	}

	private static void vertex(VertexConsumer builder, PoseStack.Pose pose, double x, double y, double z, Vector3f normal, float width, BlockPos pos) {
		builder.addVertex(pose, (float) x, (float) y, (float) z)
				.setColor(rainbowAt(pos.getX() + x, pos.getY() + y, pos.getZ() + z))
				.setNormal(pose, normal)
				.setLineWidth(width);
	}

	private static double fract(double v) {
		return v - Math.floor(v);
	}

	private static double mod(double a, double b) {
		return a - b * Math.floor(a / b);
	}
}
