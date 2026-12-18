package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig.HudPos;

/** Turns a saved position into screen coordinates and back. */
public final class HudLayout {
	private HudLayout() {
	}

	public static HudPos positionOf(HudElement element) {
		HudPos saved = ConfigManager.get().hudPositions.get(element.id);
		return saved != null ? saved : element.defaultPos();
	}

	/** Top-left corner on screen for an element of the given (scaled) size. */
	public static int[] place(HudPos pos, int w, int h, int screenW, int screenH) {
		int x = switch (Integer.signum(pos.anchorX)) {
			case -1 -> pos.x;
			case 0 -> screenW / 2 - w / 2 + pos.x;
			default -> screenW - w - pos.x;
		};
		int y = switch (Integer.signum(pos.anchorY)) {
			case -1 -> pos.y;
			case 0 -> screenH / 2 - h / 2 + pos.y;
			default -> screenH - h - pos.y;
		};
		x = Math.clamp(x, 0, Math.max(0, screenW - w));
		y = Math.clamp(y, 0, Math.max(0, screenH - h));
		return new int[]{x, y};
	}

	/** The position to save for an element dropped at x,y: attached to the nearest side. */
	public static HudPos fromScreen(int x, int y, int w, int h, int screenW, int screenH) {
		int cx = x + w / 2;
		int cy = y + h / 2;
		int ax = cx < screenW / 3 ? -1 : cx > screenW * 2 / 3 ? 1 : 0;
		int ay = cy < screenH / 3 ? -1 : cy > screenH * 2 / 3 ? 1 : 0;
		int dx = ax < 0 ? x : ax == 0 ? x - (screenW / 2 - w / 2) : screenW - w - x;
		int dy = ay < 0 ? y : ay == 0 ? y - (screenH / 2 - h / 2) : screenH - h - y;
		return new HudPos(ax, ay, dx, dy);
	}
}
