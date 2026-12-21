package com.nevin.twizkit.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.TextFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Text formatter: type some text, pick a colour or a gradient, styles and symbols, and put the result
 * into chat in the server's tag format.
 */
public class TextFormatterScreen extends Screen {
	private static final int PANEL_W = 316;
	private static final int PANEL_H = 282;
	private static final int BG = 0xF0121419;
	private static final int BOX = 0xFF1E2128;
	private static final int BOX_HOVER = 0xFF2A2E37;
	private static final int ON = 0xFF3D5A80;
	private static final int TEXT = 0xFFE0E3EA;
	private static final int DIM = 0xFF8A909C;
	private static final int CHAT_LIMIT = 256;

	private final @Nullable Screen parent;
	private EditBox textBox;
	private EditBox hexBox;
	private int left;
	private int top;
	/** Which colour stop the picker edits. */
	private int selected;
	private float hue;
	private float sat;
	private float val;
	/** 1 while dragging in the colour square, 2 on the hue bar. */
	private int dragging;
	/** Shrinks the panel to fit small screens; layout works in unscaled panel units. */
	private float scale = 1;
	private int realMouseX;
	private int realMouseY;
	private String copiedNote = "";
	private long copiedAt;

	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Hit> hits = new ArrayList<>();

	public TextFormatterScreen(@Nullable Screen parent) {
		super(Component.literal("Text Formatter"));
		this.parent = parent;
	}

	private ModConfig.FormatterSettings f() {
		return ConfigManager.get().formatter;
	}

	private List<Integer> stops() {
		ModConfig.FormatterSettings f = f();
		if (f.colors.size() < 2) {
			f.colors = new ArrayList<>(List.of(0x00FFCC, 0x3D7BFF));
		}
		return f.colors;
	}

	private int selectedColor() {
		return f().gradient ? stops().get(Math.min(selected, stops().size() - 1)) : f().solidColor;
	}

	private void setSelectedColor(int rgb, boolean fromHexBox) {
		if (f().gradient) {
			stops().set(Math.min(selected, stops().size() - 1), rgb);
		} else {
			f().solidColor = rgb;
		}
		if (!fromHexBox && hexBox != null) {
			hexBox.setValue(TextFormat.hex(rgb));
		}
	}

	/** Point the picker at the selected colour. */
	private void loadPicker() {
		float[] hsv = TextFormat.rgbToHsv(selectedColor());
		hue = hsv[0];
		sat = hsv[1];
		val = hsv[2];
		if (hexBox != null) {
			hexBox.setValue(TextFormat.hex(selectedColor()));
		}
	}

	@Override
	protected void init() {
		scale = Math.min(1F, Math.min((height - 8) / (float) PANEL_H, (width - 8) / (float) PANEL_W));
		int virtualW = Math.round(width / scale);
		int virtualH = Math.round(height / scale);
		left = (virtualW - PANEL_W) / 2;
		top = Math.max(4, (virtualH - PANEL_H) / 2);
		String oldText = textBox != null ? textBox.getValue() : "";
		textBox = new EditBox(font, left + 10, top + 22, PANEL_W - 20, 16, Component.literal("Text"));
		textBox.setMaxLength(120);
		textBox.setValue(oldText);
		textBox.setHint(Component.literal("Type your text here").withColor(DIM));
		addRenderableWidget(textBox);
		hexBox = new EditBox(font, left + 124, top + 148, 60, 14, Component.literal("Hex colour"));
		hexBox.setMaxLength(7);
		hexBox.setResponder(text -> {
			int rgb = TextFormat.parseHex(text);
			if (rgb >= 0 && rgb != selectedColor()) {
				setSelectedColor(rgb, true);
				float[] hsv = TextFormat.rgbToHsv(rgb);
				hue = hsv[0];
				sat = hsv[1];
				val = hsv[2];
			}
		});
		addRenderableWidget(hexBox);
		loadPicker();
		setInitialFocus(textBox);
	}

	/** Text to put into chat. */
	public String tags() {
		return TextFormat.toTags(textBox.getValue(), f());
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		hits.clear();
		realMouseX = g.mouseX();
		realMouseY = g.mouseY();
		int mx = Math.round(g.mouseX() / scale);
		int my = Math.round(g.mouseY() / scale);
		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		ModConfig.FormatterSettings f = f();
		g.fill(left, top, left + PANEL_W, top + PANEL_H, BG);
		g.fill(left, top, left + PANEL_W, top + 1, 0xFF3D5A80);
		g.centeredText(font, title, left + PANEL_W / 2, top + 7, TEXT);

		// preview
		int py = top + 44;
		g.fill(left + 10, py, left + PANEL_W - 10, py + 18, 0xFF0B0C0F);
		String text = textBox.getValue();
		Component preview = text.isEmpty() ? Component.literal("Preview").withColor(0xFF4A4F5A) : TextFormat.preview(text, f);
		g.centeredText(font, preview, left + PANEL_W / 2, py + 5, -1);

		// styles and mode
		int sy = top + 68;
		int sx = left + 10;
		sx = toggle(g, mx, my, sx, sy, "B", "Bold", f.bold, () -> f.bold = !f.bold);
		sx = toggle(g, mx, my, sx, sy, "I", "Italic", f.italic, () -> f.italic = !f.italic);
		sx = toggle(g, mx, my, sx, sy, "U", "Underline", f.underlined, () -> f.underlined = !f.underlined);
		sx = toggle(g, mx, my, sx, sy, "S", "Strikethrough", f.strikethrough, () -> f.strikethrough = !f.strikethrough);
		sx = toggle(g, mx, my, sx, sy, "?", "Magic (scrambled)", f.obfuscated, () -> f.obfuscated = !f.obfuscated);
		sx += 8;
		sx = button(g, mx, my, sx, sy, "Solid", !f.gradient, () -> {
			f.gradient = false;
			loadPicker();
		});
		sx = button(g, mx, my, sx, sy, "Gradient", f.gradient, () -> {
			f.gradient = true;
			selected = Math.min(selected, stops().size() - 1);
			loadPicker();
		});

		// font (needs the server to allow the font tag) and fancy letters (work everywhere)
		int fy = top + 88;
		g.text(font, Component.literal("Font"), left + 10, fy + 3, DIM);
		int fx = left + 40;
		for (TextFormat.Fonts option : TextFormat.Fonts.values()) {
			int before = fx;
			fx = button(g, mx, my, fx, fy, option.label, f.font == option, () -> f.font = option);
			if (option != TextFormat.Fonts.NORMAL && mx >= before && mx < fx - 3 && my >= fy && my < fy + 14) {
				g.setTooltipForNextFrame(Component.literal("Minecraft's " + option.label + " font. Others only see it if the server allows the font tag." + (option == TextFormat.Fonts.GALACTIC ? " It has no numbers." : "")), realMouseX, realMouseY);
			}
		}
		TextFormat.Letters letters = f.letters == null ? TextFormat.Letters.NORMAL : f.letters;
		int lx = left + PANEL_W - 10 - 74;
		button(g, mx, my, lx, sy, "<", false, () -> f.letters = TextFormat.Letters.values()[(letters.ordinal() + TextFormat.Letters.values().length - 1) % TextFormat.Letters.values().length]);
		g.fill(lx + 15, sy, lx + 59, sy + 14, letters == TextFormat.Letters.NORMAL ? BOX : ON);
		g.centeredText(font, Component.literal(letters.sample), lx + 37, sy + 3, TEXT);
		button(g, mx, my, lx + 62, sy, ">", false, () -> f.letters = TextFormat.Letters.values()[(letters.ordinal() + 1) % TextFormat.Letters.values().length]);
		if (mx >= lx && mx < lx + 74 && my >= sy && my < sy + 14) {
			g.setTooltipForNextFrame(Component.literal("Letters: " + letters.label + ". Fancy letters show for everyone. Click the arrows to change."), realMouseX, realMouseY);
		}

		// colour stops
		int cy = top + 108;
		g.text(font, Component.literal(f.gradient ? "Colours" : "Colour"), left + 10, cy + 3, DIM);
		int cx = left + 54;
		if (f.gradient) {
			List<Integer> stops = stops();
			for (int i = 0; i < stops.size(); i++) {
				int index = i;
				swatch(g, cx, cy, 14, stops.get(i), i == selected, () -> {
					selected = index;
					loadPicker();
				});
				cx += 17;
			}
			if (stops.size() < 8) {
				cx = button(g, mx, my, cx + 2, cy, "+", false, () -> {
					stops().add(Math.min(selected + 1, stops().size()), selectedColor());
					selected = Math.min(selected + 1, stops().size() - 1);
					loadPicker();
				});
			}
			if (stops.size() > 2) {
				button(g, mx, my, cx, cy, "-", false, () -> {
					stops().remove(selected);
					selected = Math.max(0, selected - 1);
					loadPicker();
				});
			}
			// a strip showing the whole gradient
			int gx = left + PANEL_W - 10 - 80;
			for (int i = 0; i < 80; i++) {
				g.fill(gx + i, cy + 3, gx + i + 1, cy + 11, 0xFF000000 | TextFormat.colorAt(stops, i / 79F));
			}
		} else {
			swatch(g, cx, cy, 14, f.solidColor, true, () -> {
			});
		}

		// colour picker: saturation/brightness square and hue bar
		int qx = left + 10;
		int qy = top + 128;
		int qw = 104;
		int qh = 52;
		for (int x = 0; x < qw; x += 2) {
			for (int y = 0; y < qh; y += 2) {
				int rgb = TextFormat.hsvToRgb(hue, x / (float) (qw - 1), 1 - y / (float) (qh - 1));
				g.fill(qx + x, qy + y, qx + x + 2, qy + y + 2, 0xFF000000 | rgb);
			}
		}
		int kx = qx + Math.round(sat * (qw - 1));
		int ky = qy + Math.round((1 - val) * (qh - 1));
		g.fill(kx - 2, ky - 2, kx + 3, ky - 1, 0xFFFFFFFF);
		g.fill(kx - 2, ky + 2, kx + 3, ky + 3, 0xFFFFFFFF);
		g.fill(kx - 2, ky - 1, kx - 1, ky + 2, 0xFFFFFFFF);
		g.fill(kx + 2, ky - 1, kx + 3, ky + 2, 0xFFFFFFFF);
		int hy = qy + qh + 4;
		for (int x = 0; x < qw; x++) {
			g.fill(qx + x, hy, qx + x + 1, hy + 7, 0xFF000000 | TextFormat.hsvToRgb(x / (float) qw, 1, 1));
		}
		int hx = qx + Math.round(hue * (qw - 1));
		g.fill(hx - 1, hy - 1, hx + 2, hy + 8, 0xFFFFFFFF);

		// hex, palette and presets to the right of the picker
		g.text(font, Component.literal("Hex"), left + 124, top + 137, DIM);
		swatch(g, left + 190, top + 148, 14, selectedColor(), false, () -> {
		});
		int px = left + 124;
		int pyy = top + 168;
		for (int i = 0; i < TextFormat.PALETTE.length; i++) {
			int rgb = TextFormat.PALETTE[i];
			swatch(g, px + (i % 8) * 12, pyy + (i / 8) * 12, 10, rgb, false, () -> {
				setSelectedColor(rgb, false);
				loadPicker();
			});
		}
		g.text(font, Component.literal("Presets"), left + 226, top + 128, DIM);
		for (int i = 0; i < TextFormat.PRESETS.size(); i++) {
			TextFormat.Preset preset = TextFormat.PRESETS.get(i);
			int bx = left + 226 + (i % 2) * 42;
			int by = top + 140 + (i / 2) * 12;
			for (int x = 0; x < 38; x++) {
				g.fill(bx + x, by, bx + x + 1, by + 9, 0xFF000000 | TextFormat.colorAt(preset.colors(), x / 37F));
			}
			hits.add(new Hit(bx, by, 38, 9, () -> {
				f().gradient = true;
				f().colors = new ArrayList<>(preset.colors());
				selected = 0;
				loadPicker();
			}));
			if (mx >= bx && mx < bx + 38 && my >= by && my < by + 9) {
				g.setTooltipForNextFrame(Component.literal(preset.name()), realMouseX, realMouseY);
			}
		}

		// symbols
		int symY = top + 200;
		g.text(font, Component.literal("Symbols"), left + 10, symY, DIM);
		int perRow = 18;
		for (int i = 0; i < TextFormat.SYMBOLS.size(); i++) {
			String symbol = TextFormat.SYMBOLS.get(i);
			int bx = left + 10 + (i % perRow) * 16 + 4;
			int by = symY + 11 + (i / perRow) * 16;
			boolean hover = mx >= bx && mx < bx + 15 && my >= by && my < by + 15;
			g.fill(bx, by, bx + 15, by + 15, hover ? BOX_HOVER : BOX);
			g.centeredText(font, Component.literal(symbol), bx + 8, by + 4, TEXT);
			hits.add(new Hit(bx, by, 15, 15, () -> {
				textBox.insertText(symbol);
				setFocused(textBox);
			}));
		}

		// result and buttons
		String tags = tags();
		int ry = top + PANEL_H - 36;
		boolean tooLong = tags.length() > CHAT_LIMIT;
		String shown = tags.isEmpty() ? "" : font.plainSubstrByWidth(tags, PANEL_W - 70);
		g.text(font, Component.literal(shown + (shown.length() < tags.length() ? "..." : "")), left + 10, ry, DIM);
		String count = tags.length() + "/" + CHAT_LIMIT;
		g.text(font, Component.literal(count), left + PANEL_W - 10 - font.width(count), ry, tooLong ? 0xFFFF5555 : DIM);
		int by = top + PANEL_H - 22;
		int bx = left + 10;
		boolean toChat = parent instanceof ChatScreen;
		bx = bigButton(g, mx, my, bx, by, toChat ? "Insert into chat" : "Open in chat", !tags.isEmpty() && !tooLong, this::insert);
		bx = bigButton(g, mx, my, bx + 4, by, "Copy", !tags.isEmpty(), () -> {
			minecraft.keyboardHandler.setClipboard(tags());
			copiedNote = "Copied";
			copiedAt = System.currentTimeMillis();
		});
		bigButton(g, mx, my, left + PANEL_W - 10 - 50, by, "Close", true, this::onClose);
		if (!copiedNote.isEmpty() && System.currentTimeMillis() - copiedAt < 1500) {
			g.text(font, Component.literal(copiedNote), bx + 8, by + 5, 0xFF7FD8A8);
		}
		super.extractRenderState(g);
		g.pose().popMatrix();
	}

	private int toggle(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, String tip, boolean on, Runnable action) {
		int w = 16;
		boolean hover = mx >= x && mx < x + w && my >= y && my < y + 14;
		g.fill(x, y, x + w, y + 14, on ? ON : hover ? BOX_HOVER : BOX);
		g.centeredText(font, Component.literal(label), x + w / 2, y + 3, on ? 0xFFFFFFFF : TEXT);
		hits.add(new Hit(x, y, w, 14, action));
		if (hover) {
			g.setTooltipForNextFrame(Component.literal(tip), realMouseX, realMouseY);
		}
		return x + w + 3;
	}

	private int button(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, boolean on, Runnable action) {
		int w = font.width(label) + 8;
		boolean hover = mx >= x && mx < x + w && my >= y && my < y + 14;
		g.fill(x, y, x + w, y + 14, on ? ON : hover ? BOX_HOVER : BOX);
		g.text(font, Component.literal(label), x + 4, y + 3, on ? 0xFFFFFFFF : TEXT);
		hits.add(new Hit(x, y, w, 14, action));
		return x + w + 3;
	}

	private int bigButton(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, boolean active, Runnable action) {
		int w = Math.max(50, font.width(label) + 12);
		boolean hover = active && mx >= x && mx < x + w && my >= y && my < y + 16;
		g.fill(x, y, x + w, y + 16, !active ? 0xFF16181D : hover ? 0xFF4A6C99 : ON);
		g.centeredText(font, Component.literal(label), x + w / 2, y + 4, active ? 0xFFFFFFFF : 0xFF5A5F6A);
		if (active) {
			hits.add(new Hit(x, y, w, 16, action));
		}
		return x + w;
	}

	private void swatch(GuiGraphicsExtractor g, int x, int y, int size, int rgb, boolean picked, Runnable action) {
		g.fill(x - 1, y - 1, x + size + 1, y + size + 1, picked ? 0xFFFFFFFF : 0xFF3A3F4A);
		g.fill(x, y, x + size, y + size, 0xFF000000 | rgb);
		hits.add(new Hit(x - 1, y - 1, size + 2, size + 2, action));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (minecraft.level == null) {
			super.extractBackground(g);
		} else {
			extractBlurredBackground(g);
		}
		g.fill(0, 0, width, height, 0x90101216);
	}

	// ---------------------------------------------------------------- input

	private void insert() {
		String tags = tags();
		ConfigManager.save();
		if (parent instanceof ChatScreen chat) {
			minecraft.gui.setScreen(chat);
			chat.insertText(tags, false);
		} else {
			minecraft.gui.setScreen(new ChatScreen(tags, false));
		}
	}

	private boolean pickAt(double mx, double my) {
		int qx = left + 10;
		int qy = top + 128;
		if (dragging == 1) {
			sat = (float) Math.clamp((mx - qx) / 103.0, 0, 1);
			val = 1 - (float) Math.clamp((my - qy) / 51.0, 0, 1);
		} else if (dragging == 2) {
			hue = (float) Math.clamp((mx - qx) / 104.0, 0, 0.999);
		} else {
			return false;
		}
		setSelectedColor(TextFormat.hsvToRgb(hue, sat, val), false);
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		event = new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
		if (event.isLeftMouse()) {
			double mx = event.x();
			double my = event.y();
			int qx = left + 10;
			int qy = top + 128;
			if (mx >= qx && mx < qx + 104 && my >= qy && my < qy + 52) {
				dragging = 1;
				return pickAt(mx, my);
			}
			if (mx >= qx && mx < qx + 104 && my >= qy + 56 && my < qy + 63) {
				dragging = 2;
				return pickAt(mx, my);
			}
			for (Hit hit : List.copyOf(hits)) {
				if (hit.contains(mx, my)) {
					click();
					hit.action().run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		event = new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
		return pickAt(event.x(), event.y()) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		event = new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
		dragging = 0;
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) && !tags().isEmpty()) {
			insert();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** For the test run. */
	public void setText(String text) {
		textBox.setValue(text);
	}
}
