package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Simple, dark loading screens that are easy on the eyes. */
public final class CalmLoading {
	private static final int TOP = 0x1C1F26;
	private static final int BOTTOM = 0x121419;
	private static final int TRACK = 0x2C3039;
	private static final int FILL = 0x8FB3E8;
	public static final int TEXT = 0xB8BDC7;
	public static final int BAR_WIDTH = 160;

	private CalmLoading() {
	}

	public static boolean startup() {
		return ConfigManager.get().loading.startup;
	}

	public static boolean joining() {
		return ConfigManager.get().loading.joining;
	}

	private static int withAlpha(int rgb, float alpha) {
		return (Math.clamp(Math.round(alpha * 255), 0, 255) << 24) | rgb;
	}

	public static void background(GuiGraphicsExtractor g, float alpha) {
		g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), withAlpha(TOP, alpha), withAlpha(BOTTOM, alpha));
	}

	/** A thin bar; progress below 0 shows a sliding "working on it" bar instead. */
	public static void bar(GuiGraphicsExtractor g, int centerX, int y, float progress, float alpha) {
		int left = centerX - BAR_WIDTH / 2;
		int right = left + BAR_WIDTH;
		g.fill(left, y, right, y + 2, withAlpha(TRACK, alpha));
		if (progress >= 0) {
			int end = left + Math.round(BAR_WIDTH * Math.clamp(progress, 0F, 1F));
			if (end > left) {
				g.fill(left, y, end, y + 2, withAlpha(FILL, alpha));
			}
		} else {
			float t = (System.currentTimeMillis() % 1800L) / 1800F;
			float eased = (1 - Mth.cos(t * Mth.PI)) / 2;
			int segment = BAR_WIDTH / 3;
			int start = left - segment + Math.round((BAR_WIDTH + segment) * eased);
			int from = Math.max(left, start);
			int to = Math.min(right, start + segment);
			if (to > from) {
				g.fill(from, y, to, y + 2, withAlpha(FILL, alpha));
			}
		}
	}

	/** Text above a bar, with the bar under it. */
	public static void status(GuiGraphicsExtractor g, Component text, float progress, float alpha) {
		Minecraft mc = Minecraft.getInstance();
		int centerX = g.guiWidth() / 2;
		int y = g.guiHeight() / 2;
		if (text != null) {
			g.centeredText(mc.font, text, centerX, y - 14, withAlpha(TEXT, alpha));
		}
		bar(g, centerX, y, progress, alpha);
	}
}
