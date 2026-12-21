package com.nevin.twizkit.gui;

import com.nevin.twizkit.feature.Waypoints;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Make a new waypoint or change one: name, letter, colour and coordinates. */
public class WaypointEditScreen extends Screen {
	private static final int W = 240;
	private static final int H = 176;
	private static final int ACCENT = 0xFF5FD3BC;

	private final Screen parent;
	private final Waypoints.Waypoint waypoint;
	private final boolean isNew;
	private int color;
	private EditBox name;
	private EditBox symbol;
	private EditBox x;
	private EditBox y;
	private EditBox z;
	private String error = "";

	public WaypointEditScreen(Screen parent, Waypoints.Waypoint waypoint, boolean isNew) {
		super(Component.literal(isNew ? "New Waypoint" : "Edit Waypoint"));
		this.parent = parent;
		this.waypoint = waypoint;
		this.isNew = isNew;
		this.color = waypoint.color;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	private EditBox box(int bx, int by, int bw, String value, int max, String label) {
		EditBox box = new EditBox(font, bx, by, bw, 16, Component.literal(label));
		box.setMaxLength(max);
		box.setValue(value);
		addRenderableWidget(box);
		return box;
	}

	@Override
	protected void init() {
		int lx = left() + 10;
		int ty = top() + 30;
		name = box(lx + 46, ty, W - 66, name != null ? name.getValue() : waypoint.name, 32, "Name");
		symbol = box(lx + 46, ty + 22, 30, symbol != null ? symbol.getValue() : waypoint.symbol, 2, "Letter");
		x = box(lx + 46, ty + 44, 50, x != null ? x.getValue() : Integer.toString(waypoint.x), 9, "X");
		y = box(lx + 46 + 60, ty + 44, 50, y != null ? y.getValue() : Integer.toString(waypoint.y), 9, "Y");
		z = box(lx + 46 + 120, ty + 44, 50, z != null ? z.getValue() : Integer.toString(waypoint.z), 9, "Z");
		setInitialFocus(name);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (this.minecraft.level == null) {
			super.extractBackground(g);
		} else {
			// blur the world, chat and HUD behind the menu, like vanilla menus
			this.extractBlurredBackground(g);
		}
		g.fill(0, 0, width, height, 0x90101216);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int lx = left();
		int ty = top();
		int mx = g.mouseX();
		int my = g.mouseY();
		g.fill(lx, ty, lx + W, ty + H, 0xE0101010);
		g.fill(lx, ty, lx + W, ty + 1, ACCENT);
		g.text(font, Component.literal(getTitle().getString()).withStyle(ChatFormatting.BOLD), lx + 10, ty + 10, 0xFFFFFFFF, false);
		g.text(font, "Name", lx + 10, ty + 34, 0xFFA0A0A0, false);
		g.text(font, "Letter", lx + 10, ty + 56, 0xFFA0A0A0, false);
		g.text(font, "X  Y  Z", lx + 10, ty + 78, 0xFFA0A0A0, false);
		g.text(font, "Colour", lx + 10, ty + 102, 0xFFA0A0A0, false);
		for (int i = 0; i < Waypoints.COLORS.length; i++) {
			int cx = swatchX(i);
			int cy = swatchY(i);
			g.fill(cx, cy, cx + 14, cy + 14, Waypoints.COLORS[i]);
			if (Waypoints.COLORS[i] == color) {
				g.outline(cx - 2, cy - 2, 18, 18, 0xFFFFFFFF);
			}
		}
		g.text(font, "Dimension: " + Waypoints.dimensionName(waypoint.dimension), lx + 10, ty + H - 40, 0xFF707070, false);
		if (!error.isEmpty()) {
			g.text(font, error, lx + 10, ty + H - 52, 0xFFFF5555, false);
		}
		button(g, "Save", lx + W - 110, ty + H - 26, 48, mx, my);
		button(g, "Cancel", lx + W - 58, ty + H - 26, 48, mx, my);
		if (!isNew) {
			button(g, "Delete", lx + 10, ty + H - 26, 48, mx, my);
		}
		super.extractRenderState(g);
	}

	private int swatchX(int i) {
		return left() + 56 + (i % 8) * 20;
	}

	private int swatchY(int i) {
		return top() + 98 + (i / 8) * 20;
	}

	private void button(GuiGraphicsExtractor g, String label, int bx, int by, int bw, int mx, int my) {
		boolean over = mx >= bx && mx < bx + bw && my >= by && my < by + 16;
		g.fill(bx, by, bx + bw, by + 16, over ? 0xC0404040 : 0xA0202020);
		g.centeredText(font, label, bx + bw / 2, by + 4, 0xFFFFFFFF);
	}

	private boolean inside(double mx, double my, int bx, int by, int bw, int bh) {
		return mx >= bx && mx < bx + bw && my >= by && my < by + bh;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.isLeftMouse()) {
			double mx = event.x();
			double my = event.y();
			for (int i = 0; i < Waypoints.COLORS.length; i++) {
				if (inside(mx, my, swatchX(i), swatchY(i), 14, 14)) {
					color = Waypoints.COLORS[i];
					click();
					return true;
				}
			}
			int by = top() + H - 26;
			if (inside(mx, my, left() + W - 110, by, 48, 16)) {
				save();
				return true;
			}
			if (inside(mx, my, left() + W - 58, by, 48, 16)) {
				click();
				onClose();
				return true;
			}
			if (!isNew && inside(mx, my, left() + 10, by, 48, 16)) {
				click();
				Waypoints.remove(waypoint);
				onClose();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void click() {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	private void save() {
		int nx;
		int ny;
		int nz;
		try {
			nx = Integer.parseInt(x.getValue().trim());
			ny = Integer.parseInt(y.getValue().trim());
			nz = Integer.parseInt(z.getValue().trim());
		} catch (NumberFormatException e) {
			error = "Coordinates must be whole numbers";
			return;
		}
		waypoint.name = name.getValue().isBlank() ? "Waypoint" : name.getValue().trim();
		waypoint.symbol = symbol.getValue().trim();
		waypoint.x = nx;
		waypoint.y = ny;
		waypoint.z = nz;
		waypoint.color = color;
		if (isNew) {
			Waypoints.add(waypoint);
		} else {
			Waypoints.save();
		}
		click();
		onClose();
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
