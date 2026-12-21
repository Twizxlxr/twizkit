package com.nevin.twizkit.gui;

import com.mojang.blaze3d.Blaze3D;
import com.nevin.twizkit.feature.Screenshots;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All screenshots as thumbnails, newest first. Click one to open it. */
public class ScreenshotGalleryScreen extends Screen {
	private static final int CELL_W = 148;
	private static final int CELL_H = 83;
	private static final int GAP = 8;
	private static final int ACCENT = 0xFF5FD3BC;

	private final Screen parent;
	private List<Path> files = List.of();
	private int page;
	private final Map<Path, Screenshots.Image> thumbs = new HashMap<>();
	private final Set<Path> loading = new HashSet<>();

	public ScreenshotGalleryScreen(Screen parent) {
		super(Component.literal("Screenshots"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		files = Screenshots.list();
	}

	private int columns() {
		return Math.max(1, (width - 20 + GAP) / (CELL_W + GAP));
	}

	private int rows() {
		return Math.max(1, (height - 70 + GAP) / (CELL_H + 12 + GAP));
	}

	private int perPage() {
		return columns() * rows();
	}

	private int pages() {
		return Math.max(1, (files.size() + perPage() - 1) / perPage());
	}

	private int gridLeft() {
		return (width - (columns() * (CELL_W + GAP) - GAP)) / 2;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (this.minecraft.level == null) {
			super.extractBackground(g);
		} else {
			this.extractBlurredBackground(g);
		}
		g.fill(0, 0, width, height, 0xE0101216);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int mx = g.mouseX();
		int my = g.mouseY();
		page = Math.clamp(page, 0, pages() - 1);
		g.text(font, Component.literal("Screenshots").withStyle(ChatFormatting.BOLD), 10, 10, 0xFFFFFFFF, false);
		g.text(font, files.size() + " pictures", 90, 10, 0xFF808080, false);
		if (files.isEmpty()) {
			g.centeredText(font, "No screenshots yet. Press F2 in game to take one.", width / 2, height / 2, 0xFFA0A0A0);
		}
		int start = page * perPage();
		for (int i = 0; i < perPage() && start + i < files.size(); i++) {
			Path file = files.get(start + i);
			int x = gridLeft() + (i % columns()) * (CELL_W + GAP);
			int y = 28 + (i / columns()) * (CELL_H + 12 + GAP);
			boolean over = mx >= x && mx < x + CELL_W && my >= y && my < y + CELL_H;
			g.fill(x - 1, y - 1, x + CELL_W + 1, y + CELL_H + 1, over ? ACCENT : 0xFF303030);
			Screenshots.Image thumb = thumbs.get(file);
			if (thumb != null) {
				int h = Math.min(CELL_H, CELL_W * thumb.height / Math.max(1, thumb.width));
				thumb.draw(g, x, y + (CELL_H - h) / 2, CELL_W, h);
			} else {
				g.fill(x, y, x + CELL_W, y + CELL_H, 0xFF1A1A1A);
				g.centeredText(font, "...", x + CELL_W / 2, y + CELL_H / 2 - 4, 0xFF606060);
				if (loading.add(file)) {
					Screenshots.loadImage(file, CELL_W * 2, CELL_H * 2, image -> {
						if (thumbs.containsKey(file) || !loading.contains(file)) {
							image.close();
						} else {
							thumbs.put(file, image);
						}
					});
				}
			}
			String name = file.getFileName().toString().replace(".png", "");
			g.text(font, font.plainSubstrByWidth(name, CELL_W), x, y + CELL_H + 3, 0xFFA0A0A0, false);
		}
		int by = height - 26;
		button(g, "\u25C0", 10, by, 20, mx, my);
		g.text(font, (page + 1) + " / " + pages(), 36, by + 4, 0xFFFFFFFF, false);
		button(g, "\u25B6", 76, by, 20, mx, my);
		button(g, "Open Folder", width / 2 - 40, by, 80, mx, my);
		button(g, "Done", width - 70, by, 60, mx, my);
		super.extractRenderState(g);
	}

	private void button(GuiGraphicsExtractor g, String label, int x, int y, int w, int mx, int my) {
		boolean over = mx >= x && mx < x + w && my >= y && my < y + 16;
		g.fill(x, y, x + w, y + 16, over ? 0xC0404040 : 0xA0202020);
		g.centeredText(font, label, x + w / 2, y + 4, 0xFFFFFFFF);
	}

	private static boolean in(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void click() {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!event.isLeftMouse()) {
			return super.mouseClicked(event, doubleClick);
		}
		double mx = event.x();
		double my = event.y();
		int by = height - 26;
		if (in(mx, my, 10, by, 20, 16)) {
			page = Math.floorMod(page - 1, pages());
			click();
			return true;
		}
		if (in(mx, my, 76, by, 20, 16)) {
			page = Math.floorMod(page + 1, pages());
			click();
			return true;
		}
		if (in(mx, my, width / 2 - 40, by, 80, 16)) {
			click();
			Blaze3D.openPath(Screenshots.folder());
			return true;
		}
		if (in(mx, my, width - 70, by, 60, 16)) {
			click();
			onClose();
			return true;
		}
		int start = page * perPage();
		for (int i = 0; i < perPage() && start + i < files.size(); i++) {
			int x = gridLeft() + (i % columns()) * (CELL_W + GAP);
			int y = 28 + (i / columns()) * (CELL_H + 12 + GAP);
			if (in(mx, my, x, y, CELL_W, CELL_H)) {
				click();
				this.minecraft.gui.setScreen(new ScreenshotViewerScreen(this, files, start + i));
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		page = Math.floorMod(page + (scrollY > 0 ? -1 : 1), pages());
		return true;
	}

	/** Thumbnails are freed whenever the gallery closes (and reloaded when it opens again). */
	@Override
	public void removed() {
		thumbs.values().forEach(Screenshots.Image::close);
		thumbs.clear();
		loading.clear();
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
