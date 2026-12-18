package com.nevin.twizkit.gui;

import com.mojang.blaze3d.Blaze3D;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.feature.Screenshots;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One screenshot, as big as fits. Copy it, crop it (drag a box, then copy or save the crop),
 * open its folder or delete it. Left/right arrows go through the others.
 */
public class ScreenshotViewerScreen extends Screen {
	private static final int ACCENT = 0xFF5FD3BC;
	private static final int BAR = 26;

	private final Screen parent;
	private final List<Path> files;
	private int index;
	private Screenshots.Image image;
	private Path loadedFor;

	private boolean cropping;
	private double dragX0 = -1;
	private double dragY0;
	private double dragX1;
	private double dragY1;
	private String status = "";
	private long statusUntil;
	private long deleteArmedUntil;

	public ScreenshotViewerScreen(Screen parent, List<Path> files, int index) {
		super(Component.literal("Screenshot"));
		this.parent = parent;
		this.files = new ArrayList<>(files);
		this.index = index;
	}

	private Path file() {
		return files.isEmpty() ? null : files.get(Math.clamp(index, 0, files.size() - 1));
	}

	private void load() {
		Path file = file();
		if (file == null || file.equals(loadedFor)) {
			return;
		}
		loadedFor = file;
		cropping = false;
		dragX0 = -1;
		Screenshots.loadImage(file, 0, 0, img -> {
			if (!file.equals(loadedFor)) {
				img.close();
				return;
			}
			if (image != null) {
				image.close();
			}
			image = img;
		});
	}

	/** Where the picture is drawn: {x, y, w, h}. */
	private int[] imageRect() {
		if (image == null) {
			return new int[]{0, 0, 0, 0};
		}
		int maxW = width - 20;
		int maxH = height - BAR - 34;
		double scale = Math.min((double) maxW / image.width, (double) maxH / image.height);
		int w = (int) (image.width * scale);
		int h = (int) (image.height * scale);
		return new int[]{(width - w) / 2, 24 + (maxH - h) / 2, w, h};
	}

	private void say(String text) {
		status = text;
		statusUntil = System.currentTimeMillis() + 3000;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(0, 0, width, height, 0xF0101010);
	}

	private List<String> buttons() {
		if (cropping) {
			return List.of("Copy Crop", "Save Crop", "Cancel");
		}
		return List.of("\u25C0", "\u25B6", "Copy", "Crop", "Open Folder", System.currentTimeMillis() < deleteArmedUntil ? "Really Delete?" : "Delete", "Back");
	}

	private int buttonWidth(String label) {
		return Math.max(20, font.width(label) + 12);
	}

	private int buttonsLeft() {
		int total = 0;
		for (String b : buttons()) {
			total += buttonWidth(b) + 4;
		}
		return (width - total + 4) / 2;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		load();
		int mx = g.mouseX();
		int my = g.mouseY();
		Path file = file();
		g.text(font, file == null ? "No screenshot" : file.getFileName().toString(), 10, 8, 0xFFFFFFFF, false);
		g.text(font, (index + 1) + " / " + files.size(), width - 10 - font.width((index + 1) + " / " + files.size()), 8, 0xFF808080, false);
		int[] r = imageRect();
		if (image != null) {
			image.draw(g, r[0], r[1], r[2], r[3]);
			if (cropping && dragX0 >= 0) {
				int x0 = (int) Math.min(dragX0, dragX1);
				int y0 = (int) Math.min(dragY0, dragY1);
				int x1 = (int) Math.max(dragX0, dragX1);
				int y1 = (int) Math.max(dragY0, dragY1);
				// darken outside the selection
				g.fill(r[0], r[1], r[0] + r[2], y0, 0xA0000000);
				g.fill(r[0], y1, r[0] + r[2], r[1] + r[3], 0xA0000000);
				g.fill(r[0], y0, x0, y1, 0xA0000000);
				g.fill(x1, y0, r[0] + r[2], y1, 0xA0000000);
				g.outline(x0, y0, x1 - x0, y1 - y0, ACCENT);
			}
		} else if (file != null) {
			g.centeredText(font, "Loading...", width / 2, height / 2, 0xFFA0A0A0);
		}
		if (cropping) {
			g.centeredText(font, "Drag over the picture to choose what to keep", width / 2, height - BAR - 8, ACCENT);
		}
		if (System.currentTimeMillis() < statusUntil) {
			g.centeredText(font, status, width / 2, 8, 0xFF7CE38B);
		}
		int x = buttonsLeft();
		int y = height - BAR + 4;
		for (String b : buttons()) {
			int w = buttonWidth(b);
			boolean over = mx >= x && mx < x + w && my >= y && my < y + 16;
			g.fill(x, y, x + w, y + 16, over ? 0xC0404040 : 0xA0202020);
			g.centeredText(font, b, x + w / 2, y + 4, b.startsWith("Really") ? 0xFFFF6666 : 0xFFFFFFFF);
			x += w + 4;
		}
		super.extractRenderState(g);
	}

	// ---------------------------------------------------------------- input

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
		int x = buttonsLeft();
		int y = height - BAR + 4;
		if (my >= y && my < y + 16) {
			for (String b : buttons()) {
				int w = buttonWidth(b);
				if (mx >= x && mx < x + w) {
					click();
					press(b);
					return true;
				}
				x += w + 4;
			}
		}
		int[] r = imageRect();
		if (cropping && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
			dragX0 = dragX1 = mx;
			dragY0 = dragY1 = my;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (cropping && dragX0 >= 0) {
			int[] r = imageRect();
			dragX1 = Math.clamp(event.x(), r[0], r[0] + r[2]);
			dragY1 = Math.clamp(event.y(), r[1], r[1] + r[3]);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	private void press(String button) {
		Path file = file();
		switch (button) {
			case "\u25C0" -> step(-1);
			case "\u25B6" -> step(1);
			case "Copy" -> {
				if (file != null) {
					say("Copying...");
					Screenshots.copyToClipboard(file, ok -> say(ok ? "Copied to clipboard" : "Could not copy"));
				}
			}
			case "Crop" -> {
				cropping = true;
				dragX0 = -1;
			}
			case "Cancel" -> {
				cropping = false;
				dragX0 = -1;
			}
			case "Copy Crop", "Save Crop" -> crop(button.equals("Copy Crop"));
			case "Open Folder" -> Blaze3D.openPath(Screenshots.folder());
			case "Delete" -> deleteArmedUntil = System.currentTimeMillis() + 3000;
			case "Really Delete?" -> delete();
			case "Back" -> onClose();
			default -> {
			}
		}
	}

	private void step(int direction) {
		if (!files.isEmpty()) {
			index = Math.floorMod(index + direction, files.size());
			deleteArmedUntil = 0;
		}
	}

	private void crop(boolean copy) {
		Path file = file();
		int[] r = imageRect();
		if (file == null || image == null || dragX0 < 0 || Math.abs(dragX1 - dragX0) < 3 || Math.abs(dragY1 - dragY0) < 3) {
			say("Drag a box over the picture first");
			return;
		}
		// screen box -> picture pixels
		double sx = image.width / (double) r[2];
		double sy = image.height / (double) r[3];
		int px = (int) ((Math.min(dragX0, dragX1) - r[0]) * sx);
		int py = (int) ((Math.min(dragY0, dragY1) - r[1]) * sy);
		int pw = Math.min(image.width - px, (int) (Math.abs(dragX1 - dragX0) * sx));
		int ph = Math.min(image.height - py, (int) (Math.abs(dragY1 - dragY0) * sy));
		try {
			Path out = Screenshots.saveCrop(file, px, py, pw, ph);
			files.add(0, out);
			index = files.indexOf(file);
			cropping = false;
			dragX0 = -1;
			if (copy) {
				say("Copying crop...");
				Screenshots.copyToClipboard(out, ok -> say(ok ? "Crop copied (also saved as " + out.getFileName() + ")" : "Could not copy"));
			} else {
				say("Saved as " + out.getFileName());
			}
		} catch (Exception e) {
			TwizKit.LOGGER.warn("Could not crop {}", file, e);
			say("Could not save the crop");
		}
	}

	private void delete() {
		Path file = file();
		if (file == null) {
			return;
		}
		try {
			Files.deleteIfExists(file);
			files.remove(file);
			loadedFor = null;
			if (image != null) {
				image.close();
				image = null;
			}
			say("Deleted");
			if (files.isEmpty()) {
				onClose();
			} else {
				index = Math.min(index, files.size() - 1);
			}
		} catch (Exception e) {
			say("Could not delete");
		}
		deleteArmedUntil = 0;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT) {
			step(-1);
			return true;
		}
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT) {
			step(1);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		if (image != null) {
			image.close();
			image = null;
		}
		loadedFor = null;
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent instanceof ScreenshotGalleryScreen ? new ScreenshotGalleryScreen(null) : parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
