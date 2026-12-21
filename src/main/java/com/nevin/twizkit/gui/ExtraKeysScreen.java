package com.nevin.twizkit.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.feature.ExtraKeys;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Give any action (vanilla, TwizKit or another mod's) up to two more keys or mouse buttons. */
public class ExtraKeysScreen extends Screen {
	private static final int W = 380;
	private static final int ROW = 20;
	private static final int ACCENT = 0xFF5FD3BC;
	private static final int KEY_W = 74;

	private final Screen parent;
	private double scroll;
	/** The action and slot waiting for a key press, if any. */
	private @Nullable KeyMapping listening;
	private int listeningSlot;

	/** A category heading (mapping null) or an action row. */
	private record Row(@Nullable KeyMapping mapping, Component label) {
	}

	private final List<Row> rows = new ArrayList<>();

	public ExtraKeysScreen(Screen parent) {
		super(Component.literal("Extra Keys"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		rows.clear();
		KeyMapping[] all = Arrays.copyOf(this.minecraft.options.keyMappings, this.minecraft.options.keyMappings.length);
		Arrays.sort(all);
		KeyMapping.Category category = null;
		for (KeyMapping mapping : all) {
			if (mapping.getCategory() != category) {
				category = mapping.getCategory();
				rows.add(new Row(null, category.label()));
			}
			rows.add(new Row(mapping, Component.translatable(mapping.getName())));
		}
	}

	private int left() {
		return (width - W) / 2;
	}

	private int listTop() {
		return 46;
	}

	private int listBottom() {
		return height - 34;
	}

	private int slotX(int slot) {
		return left() + W - 8 - (ExtraKeys.SLOTS - slot) * (KEY_W + 4);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (this.minecraft.level == null) {
			super.extractBackground(g);
		} else {
			this.extractBlurredBackground(g);
		}
		g.fill(0, 0, width, height, 0x90101216);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		int mx = g.mouseX();
		int my = g.mouseY();
		int lx = left();
		g.fill(lx, 8, lx + W, height - 8, 0xE0101010);
		g.fill(lx, 8, lx + W, 9, ACCENT);
		g.text(font, Component.literal("Extra Keys").withStyle(ChatFormatting.BOLD), lx + 8, 16, 0xFFFFFFFF, false);
		g.text(font, "More keys for the same action. The main key stays in Controls.", lx + 8, 30, 0xFF8A909C, false);
		int mainX = slotX(0) - 70;
		g.text(font, "Main", mainX, 16, 0xFF707070, false);
		for (int slot = 0; slot < ExtraKeys.SLOTS; slot++) {
			g.centeredText(font, "Extra " + (slot + 1), slotX(slot) + KEY_W / 2, 16, 0xFF707070);
		}

		g.enableScissor(lx, listTop(), lx + W, listBottom());
		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			int y = listTop() + i * ROW - (int) scroll;
			if (y + ROW < listTop() || y > listBottom()) {
				continue;
			}
			if (row.mapping() == null) {
				g.text(font, row.label().copy().withStyle(ChatFormatting.BOLD), lx + 8, y + 7, ACCENT, false);
				continue;
			}
			KeyMapping mapping = row.mapping();
			g.fill(lx + 4, y, lx + W - 4, y + ROW - 2, 0x80000000);
			g.text(font, fit(row.label().getString(), mainX - lx - 16), lx + 10, y + 5, 0xFFFFFFFF, false);
			g.text(font, fit(mapping.getTranslatedKeyMessage().getString(), 66), mainX, y + 5, 0xFF909090, false);
			for (int slot = 0; slot < ExtraKeys.SLOTS; slot++) {
				int bx = slotX(slot);
				boolean waiting = listening == mapping && listeningSlot == slot;
				boolean over = mx >= bx && mx < bx + KEY_W && my >= y + 1 && my < y + ROW - 3 && my >= listTop() && my < listBottom();
				g.fill(bx, y + 1, bx + KEY_W, y + ROW - 3, waiting ? 0xC0305048 : over ? 0xC0404040 : 0x90303030);
				InputConstants.Key key = ExtraKeys.get(mapping, slot);
				String label = waiting ? "> press a key <" : key == InputConstants.UNKNOWN ? "-" : key.getDisplayName().getString();
				int color = waiting ? 0xFFFFFF80 : key == InputConstants.UNKNOWN ? 0xFF606060 : 0xFFFFFFFF;
				g.centeredText(font, fit(label, KEY_W - 6), bx + KEY_W / 2, y + 5, color);
			}
		}
		g.disableScissor();

		int by = height - 28;
		String hint = listening != null ? "Press a key or mouse button. Esc clears the slot." : "Click a slot, then press a key. Right-click a slot to clear it.";
		g.text(font, hint, lx + 8, by + 4, 0xFF8A909C, false);
		boolean over = mx >= lx + W - 78 && mx < lx + W - 8 && my >= by && my < by + 16;
		g.fill(lx + W - 78, by, lx + W - 8, by + 16, over ? 0xC0404040 : 0xA0202020);
		g.centeredText(font, "Done", lx + W - 43, by + 4, 0xFFFFFFFF);
		super.extractRenderState(g);
	}

	/** Cuts text to a width, with an ellipsis. */
	private String fit(String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		return font.plainSubstrByWidth(text, maxWidth - font.width("...")) + "...";
	}

	private void click() {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	private void assign(InputConstants.Key key) {
		if (listening != null) {
			ExtraKeys.set(listening, listeningSlot, key);
			listening = null;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (listening != null) {
			assign(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		int lx = left();
		int by = height - 28;
		if (event.isLeftMouse() && my >= by && my < by + 16 && mx >= lx + W - 78 && mx < lx + W - 8) {
			click();
			onClose();
			return true;
		}
		if (my < listTop() || my >= listBottom()) {
			return super.mouseClicked(event, doubleClick);
		}
		int index = (int) Math.floor((my - listTop() + scroll) / ROW);
		if (index < 0 || index >= rows.size() || rows.get(index).mapping() == null) {
			return super.mouseClicked(event, doubleClick);
		}
		for (int slot = 0; slot < ExtraKeys.SLOTS; slot++) {
			int bx = slotX(slot);
			if (mx >= bx && mx < bx + KEY_W) {
				click();
				if (event.isRightMouse()) {
					ExtraKeys.set(rows.get(index).mapping(), slot, InputConstants.UNKNOWN);
				} else if (event.isLeftMouse()) {
					listening = rows.get(index).mapping();
					listeningSlot = slot;
				}
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listening != null) {
			assign(event.key() == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		int max = Math.max(0, rows.size() * ROW - (listBottom() - listTop()));
		scroll = Math.clamp(scroll - scrollY * ROW * 2, 0, max);
		return true;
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
