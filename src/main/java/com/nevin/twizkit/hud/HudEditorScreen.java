package com.nevin.twizkit.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Drag HUD pieces to where you want them. Pieces snap to the screen edges, the centre and each
 * other (hold Shift to place freely). Right-click a piece to put it back in its default spot.
 */
public class HudEditorScreen extends Screen {
	private static final int ACCENT = 0xFF5FD3BC;
	private static final int SNAP = 4;
	private static final int MARGIN = 2;
	private static final int BUTTON_W = 70;
	private static final int BUTTON_H = 20;

	private final Screen parent;
	private HudElement dragging;
	private int dragOffsetX;
	private int dragOffsetY;
	private int dragX;
	private int dragY;
	private int snapLineX = -1;
	private int snapLineY = -1;

	public HudEditorScreen(Screen parent) {
		super(Component.literal("HUD Layout"));
		this.parent = parent;
	}

	private boolean preview() {
		return this.minecraft.player == null;
	}

	private List<HudElement> shown() {
		ModConfig config = ConfigManager.get();
		return HudElements.all().stream().filter(e -> e.enabled(config)).toList();
	}

	private int[] boundsOf(HudElement e) {
		int[] b = HudElements.bounds(e, this.minecraft, width, height, true);
		if (b != null && e == dragging) {
			b[0] = dragX;
			b[1] = dragY;
		}
		return b;
	}

	private HudElement elementAt(double mx, double my) {
		List<HudElement> list = shown();
		for (int i = list.size() - 1; i >= 0; i--) {
			int[] b = boundsOf(list.get(i));
			if (b != null && mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
				return list.get(i);
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (this.minecraft.level == null) {
			super.extractBackground(g);
		}
		g.fill(0, 0, width, height, 0x40000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int mx = g.mouseX();
		int my = g.mouseY();
		if (snapLineX >= 0) {
			g.fill(snapLineX, 0, snapLineX + 1, height, 0x80FFFFFF);
		}
		if (snapLineY >= 0) {
			g.fill(0, snapLineY, width, snapLineY + 1, 0x80FFFFFF);
		}

		HudElement hovered = dragging != null ? dragging : elementAt(mx, my);
		for (HudElement e : shown()) {
			int[] b = boundsOf(e);
			if (b == null) {
				continue;
			}
			HudElements.draw(g, e, this.minecraft, b[0], b[1], true);
			g.outline(b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, e == hovered ? ACCENT : 0x80FFFFFF);
		}
		if (hovered != null && dragging == null) {
			g.setTooltipForNextFrame(this.font, Component.literal(hovered.label), mx, my);
		}

		int cy = height / 2;
		g.centeredText(this.font, "Drag to move  \u2022  Right-click to reset  \u2022  Hold Shift to stop snapping",
				width / 2, cy - 22, 0xFFFFFFFF);
		drawButton(g, "Reset All", buttonX(0), cy, mx, my);
		drawButton(g, "Done", buttonX(1), cy, mx, my);
		super.extractRenderState(g);
	}

	private int buttonX(int index) {
		return width / 2 - BUTTON_W - 2 + index * (BUTTON_W + 4);
	}

	private void drawButton(GuiGraphicsExtractor g, String label, int x, int y, int mx, int my) {
		boolean over = mx >= x && mx < x + BUTTON_W && my >= y && my < y + BUTTON_H;
		g.fill(x, y, x + BUTTON_W, y + BUTTON_H, over ? 0xC0303030 : 0xA0000000);
		g.centeredText(this.font, label, x + BUTTON_W / 2, y + 6, 0xFFFFFFFF);
	}

	private int buttonAt(double mx, double my) {
		int y = height / 2;
		for (int i = 0; i < 2; i++) {
			int x = buttonX(i);
			if (mx >= x && mx < x + BUTTON_W && my >= y && my < y + BUTTON_H) {
				return i;
			}
		}
		return -1;
	}

	// ---------------------------------------------------------------- input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		HudElement element = elementAt(mx, my);
		if (event.isLeftMouse()) {
			if (element != null) {
				int[] b = boundsOf(element);
				dragging = element;
				dragX = b[0];
				dragY = b[1];
				dragOffsetX = (int) mx - b[0];
				dragOffsetY = (int) my - b[1];
				return true;
			}
			int button = buttonAt(mx, my);
			if (button == 0) {
				ConfigManager.get().hudPositions.clear();
				HudElements.all().forEach(HudElement::onReset);
				ConfigManager.save();
				return true;
			}
			if (button == 1) {
				onClose();
				return true;
			}
		} else if (event.isRightMouse() && element != null) {
			ConfigManager.get().hudPositions.remove(element.id);
			element.onReset();
			ConfigManager.save();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) {
			return super.mouseDragged(event, dx, dy);
		}
		int[] b = HudElements.bounds(dragging, this.minecraft, width, height, true);
		if (b == null) {
			return true;
		}
		int w = b[2];
		int h = b[3];
		int x = Math.clamp((int) event.x() - dragOffsetX, 0, Math.max(0, width - w));
		int y = Math.clamp((int) event.y() - dragOffsetY, 0, Math.max(0, height - h));
		snapLineX = -1;
		snapLineY = -1;
		if (!shiftDown()) {
			x = snapX(x, w);
			y = snapY(y, h);
		}
		dragX = x;
		dragY = y;
		return true;
	}

	private int snapX(int x, int w) {
		int best = x;
		int bestDist = SNAP + 1;
		int[][] candidates = {{MARGIN, MARGIN}, {width - w - MARGIN, width - MARGIN}, {width / 2 - w / 2, width / 2}};
		for (int[] c : candidates) {
			int d = Math.abs(x - c[0]);
			if (d < bestDist) {
				bestDist = d;
				best = c[0];
				snapLineX = c[1];
			}
		}
		for (HudElement other : shown()) {
			int[] o = other == dragging ? null : HudElements.bounds(other, this.minecraft, width, height, true);
			if (o == null) {
				continue;
			}
			int[] targets = {o[0], o[0] + o[2] - w, o[0] + o[2] + 1, o[0] - w - 1};
			for (int t : targets) {
				int d = Math.abs(x - t);
				if (d < bestDist) {
					bestDist = d;
					best = t;
					snapLineX = -1;
				}
			}
		}
		return Math.clamp(best, 0, Math.max(0, width - w));
	}

	private int snapY(int y, int h) {
		int best = y;
		int bestDist = SNAP + 1;
		int[][] candidates = {{MARGIN, MARGIN}, {height - h - MARGIN, height - MARGIN}, {height / 2 - h / 2, height / 2}};
		for (int[] c : candidates) {
			int d = Math.abs(y - c[0]);
			if (d < bestDist) {
				bestDist = d;
				best = c[0];
				snapLineY = c[1];
			}
		}
		for (HudElement other : shown()) {
			int[] o = other == dragging ? null : HudElements.bounds(other, this.minecraft, width, height, true);
			if (o == null) {
				continue;
			}
			int[] targets = {o[1], o[1] + o[3] - h, o[1] + o[3] + 1, o[1] - h - 1};
			for (int t : targets) {
				int d = Math.abs(y - t);
				if (d < bestDist) {
					bestDist = d;
					best = t;
					snapLineY = -1;
				}
			}
		}
		return Math.clamp(best, 0, Math.max(0, height - h));
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			int[] b = HudElements.bounds(dragging, this.minecraft, width, height, true);
			if (b != null) {
				ConfigManager.get().hudPositions.put(dragging.id, HudLayout.fromScreen(dragX, dragY, b[2], b[3], width, height));
				dragging.onDragged();
				ConfigManager.save();
			}
			dragging = null;
			snapLineX = -1;
			snapLineY = -1;
			return true;
		}
		return super.mouseReleased(event);
	}

	private static boolean shiftDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
