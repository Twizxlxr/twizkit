package com.nevin.twizkit.hud;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * A square or circle on the HUD showing a turned piece of the map texture. The shape stays put and only the
 * place each corner looks at in the texture turns, so the map itself is never redrawn for a new angle.
 *
 * @param c centre and {@code radius} half the size, in GUI pixels
 * @param u the texture position (0..1) at the centre; {@code perPixel} texture distance per GUI pixel
 * @param sin sine and {@code cos} cosine of the turn; 0 and 1 for north up
 */
record MapShape2D(GuiPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, float c, float radius, boolean round,
		float u, float v, float perPixel, float sin, float cos, int color, ScreenRectangle bounds) implements GuiElementRenderState {
	private static final int SEGMENTS = 128;

	static ScreenRectangle boundsOf(Matrix3x2f pose, float c, float radius) {
		int from = (int) Math.floor(c - radius);
		int size = (int) Math.ceil(c + radius) - from;
		return new ScreenRectangle(from, from, size, size).transformMaxBounds(pose);
	}

	@Override
	public void buildVertices(VertexConsumer out) {
		if (!round) {
			vertex(out, -radius, -radius);
			vertex(out, -radius, radius);
			vertex(out, radius, radius);
			vertex(out, radius, -radius);
			return;
		}
		// a fan from the centre, two slices per quad, in the same winding as the square
		for (int i = 0; i < SEGMENTS; i += 2) {
			vertex(out, 0, 0);
			rim(out, i);
			rim(out, i + 1);
			rim(out, i + 2);
		}
	}

	private void rim(VertexConsumer out, int i) {
		double angle = -Math.PI * 2 * (i % SEGMENTS) / SEGMENTS;
		vertex(out, (float) Math.cos(angle) * radius, (float) Math.sin(angle) * radius);
	}

	private void vertex(VertexConsumer out, float x, float y) {
		VertexConsumer vertex = out.addVertexWith2DPose(pose, c + x, c + y);
		if (perPixel != 0) {
			vertex = vertex.setUv(u + (cos * x + sin * y) * perPixel, v + (-sin * x + cos * y) * perPixel);
		}
		vertex.setColor(color);
	}

	@Override
	public @Nullable ScreenRectangle scissorArea() {
		return null;
	}
}
