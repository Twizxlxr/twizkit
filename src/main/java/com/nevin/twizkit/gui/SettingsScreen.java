package com.nevin.twizkit.gui;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.gui.options.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;

/**
 * The mod's settings screen, laid out like Sodium's video settings: pages in a sidebar,
 * flat option rows, a description panel for the hovered option, and Undo / Apply / Done.
 * Changes are made on a copy and only take effect on Apply or Done.
 */
public class SettingsScreen extends Screen {
	// Colours (ARGB)
	private static final int SIDEBAR_BG = 0xD0101010;
	private static final int ROW_BG = 0x90000000;
	private static final int ROW_BG_HOVER = 0xE0000000;
	private static final int ACCENT = 0xFF5FD3BC;
	private static final int TEXT = 0xFFFFFFFF;
	private static final int TEXT_DIM = 0xFFA0A0A0;
	private static final int TEXT_FAINT = 0xFF606060;
	private static final int TEXT_CHANGED = 0xFFFFE066;
	private static final int TRACK = 0xFF4A4A4A;

	private static final int PAD = 8;
	private static final int SIDEBAR_W = 130;
	private static final int PAGE_ENTRY_H = 18;
	private static final int PAGES_TOP = 46;
	private static final int ROW_H = 18;
	private static final int GROUP_GAP = 8;
	private static final int GROUP_TITLE_H = 12;
	private static final int CONTROL_W = 90;
	private static final int BUTTON_W = 60;
	private static final int BUTTON_H = 20;

	private static int lastPage = 0;

	private final Screen parent;
	private final List<Page> pages;
	private final List<Option<?>> allOptions;
	private ModConfig edited;
	private int pageIndex;
	private double scroll;
	private SliderOption dragging;
	/** Set when a button opened another screen that may change settings directly (like the HUD editor). */
	private boolean refreshOnReturn;
	private net.minecraft.client.gui.components.EditBox searchBox;
	private static String query = "";
	private double sidebarScroll;
	private Page searchPage;

	// Layout, recomputed in init()
	private int listX, listW, listTop, listBottom, descX, descW;

	public SettingsScreen(Screen parent) {
		super(Component.literal("TwizKit"));
		this.parent = parent;
		this.pages = Pages.build(this);
		this.allOptions = Pages.allOptions(pages);
		this.edited = ConfigManager.copy(ConfigManager.get());
		this.pageIndex = Math.min(lastPage, pages.size() - 1);
		if (pendingPage != null) {
			for (int i = 0; i < pages.size(); i++) {
				if (pages.get(i).name.equals(pendingPage)) {
					this.pageIndex = i;
					lastPage = i;
				}
			}
			pendingPage = null;
		}
	}

	@Override
	protected void init() {
		if (refreshOnReturn) {
			refreshOnReturn = false;
			edited = ConfigManager.copy(ConfigManager.get());
		}
		listX = SIDEBAR_W + PAD;
		listTop = 30;
		listBottom = height - BUTTON_H - PAD * 2;
		int available = width - listX - PAD;
		listW = Math.min(300, available);
		int spare = available - listW - PAD;
		if (spare >= 140) {
			descX = listX + listW + PAD;
			descW = Math.min(220, spare);
		} else {
			descW = 0;
		}
		searchBox = new net.minecraft.client.gui.components.EditBox(font, PAD, 24, SIDEBAR_W - PAD * 2, 16, Component.literal("Search settings"));
		searchBox.setMaxLength(40);
		searchBox.setHint(Component.literal("Search...").withStyle(ChatFormatting.DARK_GRAY));
		searchBox.setValue(query);
		searchBox.setResponder(text -> {
			if (!text.equals(query)) {
				query = text;
				rebuildSearch();
			}
		});
		addRenderableWidget(searchBox);
		rebuildSearch();
		clampScroll();
	}

	// ---------------------------------------------------------------- layout

	private record Row(Option<?> option, int y) {
	}

	private record Title(String text, int y) {
	}

	/** Test runs only: start the next settings screen with a search typed in. */
	/** Open on the page with this name next time (for screenshots). */
	public static void presetPage(String name) {
		pendingPage = name;
	}

	private static String pendingPage;

	public static void presetSearch(String text) {
		query = text;
	}

	private void clampSidebarScroll() {
		int max = Math.max(0, pages.size() * PAGE_ENTRY_H - (height - PAGES_TOP));
		sidebarScroll = Math.clamp(sidebarScroll, 0, max);
	}

	private boolean searching() {
		return !query.isBlank();
	}

	private Page page() {
		return searching() && searchPage != null ? searchPage : pages.get(pageIndex);
	}

	/** Every option on every page whose name or description contains all the typed words. */
	private void rebuildSearch() {
		scroll = 0;
		if (!searching()) {
			searchPage = null;
			return;
		}
		String[] words = query.toLowerCase(java.util.Locale.ROOT).trim().split("\\s+");
		searchPage = new Page("Search: " + query.trim(), true);
		for (Page p : pages) {
			List<Option<?>> hits = new ArrayList<>();
			for (Page.Group group : p.groups) {
				for (Option<?> option : group.options()) {
					String text = (p.name + " " + (group.title() == null ? "" : group.title()) + " " + option.name + " " + option.description)
							.toLowerCase(java.util.Locale.ROOT);
					boolean all = true;
					for (String w : words) {
						if (!text.contains(w)) {
							all = false;
							break;
						}
					}
					if (all) {
						hits.add(option);
					}
				}
			}
			if (!hits.isEmpty()) {
				searchPage.group(p.name, hits.toArray(new Option<?>[0]));
			}
		}
	}

	/** Row positions relative to the top of the list, before scrolling. */
	private List<Object> layout() {
		List<Object> items = new ArrayList<>();
		int y = 0;
		boolean first = true;
		for (Page.Group group : page().groups) {
			if (!first) {
				y += GROUP_GAP;
			}
			first = false;
			if (group.title() != null) {
				items.add(new Title(group.title(), y));
				y += GROUP_TITLE_H;
			}
			for (Option<?> option : group.options()) {
				items.add(new Row(option, y));
				y += ROW_H;
			}
		}
		return items;
	}

	private int contentHeight() {
		int h = 0;
		boolean first = true;
		for (Page.Group group : page().groups) {
			if (!first) {
				h += GROUP_GAP;
			}
			first = false;
			if (group.title() != null) {
				h += GROUP_TITLE_H;
			}
			h += group.options().size() * ROW_H;
		}
		return h;
	}

	private void clampScroll() {
		int max = Math.max(0, contentHeight() - (listBottom - listTop));
		scroll = Math.clamp(scroll, 0, max);
	}

	private int rowScreenY(Row row) {
		return listTop + row.y() - (int) scroll;
	}

	private Row rowAt(double mx, double my) {
		if (mx < listX || mx >= listX + listW || my < listTop || my >= listBottom) {
			return null;
		}
		for (Object item : layout()) {
			if (item instanceof Row row) {
				int y = rowScreenY(row);
				if (my >= y && my < y + ROW_H) {
					return row;
				}
			}
		}
		return null;
	}

	private int controlX() {
		return listX + listW - CONTROL_W - 6;
	}

	private boolean hasChanges() {
		for (Option<?> option : allOptions) {
			if (option.isChanged(edited, ConfigManager.get())) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- drawing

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
		int mx = g.mouseX();
		int my = g.mouseY();
		drawSidebar(g, mx, my);
		drawList(g, mx, my);
		drawButtons(g, mx, my);
		super.extractRenderState(g);
	}

	private void drawSidebar(GuiGraphicsExtractor g, int mx, int my) {
		g.fill(0, 0, SIDEBAR_W, height, SIDEBAR_BG);
		g.text(font, Component.literal("TwizKit").withStyle(ChatFormatting.BOLD), PAD, 11, TEXT, false);
		clampSidebarScroll();
		g.enableScissor(0, PAGES_TOP - 2, SIDEBAR_W, height);
		for (int i = 0; i < pages.size(); i++) {
			Page p = pages.get(i);
			int y = PAGES_TOP + i * PAGE_ENTRY_H - (int) sidebarScroll;
			boolean hovered = mx >= 0 && mx < SIDEBAR_W && my >= y && my < y + PAGE_ENTRY_H;
			if (i == pageIndex && !searching()) {
				g.fill(0, y, SIDEBAR_W, y + PAGE_ENTRY_H, 0x40FFFFFF);
				g.fill(0, y, 2, y + PAGE_ENTRY_H, ACCENT);
			} else if (hovered) {
				g.fill(0, y, SIDEBAR_W, y + PAGE_ENTRY_H, 0x20FFFFFF);
			}
			int color = i == pageIndex && !searching() ? TEXT : (p.active ? 0xFFD0D0D0 : TEXT_DIM);
			g.text(font, p.name, PAD + 2, y + 5, color, false);
			if (!p.active) {
				g.text(font, "soon", SIDEBAR_W - PAD - font.width("soon"), y + 5, TEXT_FAINT, false);
			}
		}
		g.disableScissor();
		int total = pages.size() * PAGE_ENTRY_H;
		int visible = height - PAGES_TOP;
		if (total > visible) {
			int barH = Math.max(16, visible * visible / total);
			int barY = PAGES_TOP + (int) ((visible - barH) * (sidebarScroll / (total - visible)));
			g.fill(SIDEBAR_W - 2, barY, SIDEBAR_W, barY + barH, 0x80FFFFFF);
		}
	}

	private void drawList(GuiGraphicsExtractor g, int mx, int my) {
		Page p = page();
		g.text(font, Component.literal(p.name).withStyle(ChatFormatting.BOLD), listX, 11, TEXT, false);
		if (searching() && p.groups.isEmpty()) {
			g.text(font, "No settings match \"" + query.trim() + "\"", listX, listTop + 4, TEXT_DIM, false);
		}
		if (!p.active) {
			String note = "Not built yet: these settings save, but do nothing until this feature is added.";
			g.text(font, note, listX + font.width(p.name) + 14, 11, TEXT_FAINT, false);
		}

		Row hovered = dragging == null ? rowAt(mx, my) : null;
		g.enableScissor(listX, listTop, listX + listW, listBottom);
		for (Object item : layout()) {
			if (item instanceof Title title) {
				int y = listTop + title.y() - (int) scroll;
				g.text(font, title.text(), listX + 2, y + 2, ACCENT, false);
			} else if (item instanceof Row row) {
				int y = rowScreenY(row);
				if (y + ROW_H < listTop || y > listBottom) {
					continue;
				}
				boolean isHovered = row == hovered || (dragging != null && row.option() == dragging);
				drawRow(g, row.option(), y, isHovered, mx);
			}
		}
		g.disableScissor();

		int content = contentHeight();
		int visible = listBottom - listTop;
		if (content > visible) {
			int barH = Math.max(20, visible * visible / content);
			int barY = listTop + (int) ((visible - barH) * (scroll / (content - visible)));
			g.fill(listX + listW + 2, listTop, listX + listW + 4, listBottom, 0x40000000);
			g.fill(listX + listW + 2, barY, listX + listW + 4, barY + barH, 0xA0FFFFFF);
		}

		Option<?> described = dragging != null ? dragging : (hovered != null ? hovered.option() : null);
		if (described != null) {
			drawDescription(g, described, mx, my);
		}
	}

	private void drawRow(GuiGraphicsExtractor g, Option<?> option, int y, boolean hovered, int mx) {
		g.fill(listX, y, listX + listW, y + ROW_H - 1, hovered ? ROW_BG_HOVER : ROW_BG);
		boolean changed = option.isChanged(edited, ConfigManager.get());
		g.text(font, changed ? option.name + " *" : option.name, listX + 6, y + 5, changed ? TEXT_CHANGED : TEXT, false);

		int cx = controlX();
		int right = listX + listW - 6;
		if (option instanceof BoolOption bool) {
			boolean on = bool.get(edited);
			int bx = right - 10;
			int by = y + 4;
			g.outline(bx, by, 10, 10, on ? ACCENT : TEXT_DIM);
			if (on) {
				g.fill(bx + 2, by + 2, bx + 8, by + 8, ACCENT);
			}
		} else if (option instanceof SliderOption slider) {
			String value = slider.valueText(edited);
			int trackX = cx + 34;
			int trackW = right - trackX;
			int trackY = y + 8;
			g.text(font, value, trackX - 6 - font.width(value), y + 5, hovered ? TEXT : 0xFFD0D0D0, false);
			g.fill(trackX, trackY, trackX + trackW, trackY + 2, TRACK);
			int knob = trackX + (int) Math.round(slider.fraction(edited) * (trackW - 3));
			g.fill(trackX, trackY, knob, trackY + 2, ACCENT);
			g.fill(knob, y + 4, knob + 3, y + 13, hovered ? TEXT : 0xFFD0D0D0);
		} else if (option instanceof EnumOption<?> e) {
			String value = e.valueText(edited);
			int color = hovered ? TEXT : 0xFFD0D0D0;
			g.text(font, value, right - font.width(value), y + 5, color, false);
			if (hovered) {
				g.text(font, "\u2039", right - font.width(value) - 8, y + 5, ACCENT, false);
			}
		} else if (option instanceof ColorPreviewOption preview) {
			int rgb = preview.get(edited) & 0xFFFFFF;
			String hex = preview.valueText(edited);
			g.fill(right - 30, y + 3, right, y + ROW_H - 4, 0xFF000000 | rgb);
			g.outline(right - 30, y + 3, 30, ROW_H - 7, TEXT_DIM);
			g.text(font, hex, right - 36 - font.width(hex), y + 5, TEXT_DIM, false);
		} else if (option instanceof ButtonOption button) {
			int bw = font.width(button.buttonText) + 12;
			int bx = right - bw;
			boolean over = hovered && mx >= bx;
			g.fill(bx, y + 2, right, y + ROW_H - 3, over ? 0x60FFFFFF : 0x30FFFFFF);
			g.text(font, button.buttonText, bx + 6, y + 5, TEXT, false);
		}
	}

	private void drawDescription(GuiGraphicsExtractor g, Option<?> option, int mx, int my) {
		int w = descW > 0 ? descW : 180;
		List<FormattedCharSequence> lines = font.split(FormattedText.of(option.description), w - 12);
		int h = 8 + 10 + 4 + lines.size() * 10 + 6;
		int x;
		int y;
		if (descW > 0) {
			x = descX;
			y = listTop;
		} else {
			x = Math.min(mx + 12, width - w - 4);
			y = Math.min(my + 12, height - h - 4);
		}
		g.fill(x, y, x + w, y + h, 0xE0000000);
		g.fill(x, y, x + w, y + 1, ACCENT);
		g.text(font, Component.literal(option.name).withStyle(ChatFormatting.BOLD), x + 6, y + 8, TEXT, false);
		int ly = y + 22;
		for (FormattedCharSequence line : lines) {
			g.text(font, line, x + 6, ly, TEXT_DIM, false);
			ly += 10;
		}
	}

	private enum Action {UNDO, APPLY, DONE}

	private int buttonX(Action action) {
		int right = width - PAD;
		return right - (Action.values().length - action.ordinal()) * (BUTTON_W + 4) + 4;
	}

	private int buttonY() {
		return height - BUTTON_H - PAD;
	}

	private Action buttonAt(double mx, double my) {
		int y = buttonY();
		if (my < y || my >= y + BUTTON_H) {
			return null;
		}
		for (Action action : Action.values()) {
			int x = buttonX(action);
			if (mx >= x && mx < x + BUTTON_W) {
				return action;
			}
		}
		return null;
	}

	private void drawButtons(GuiGraphicsExtractor g, int mx, int my) {
		boolean changes = hasChanges();
		Action over = buttonAt(mx, my);
		for (Action action : Action.values()) {
			boolean enabled = action == Action.DONE || changes;
			int x = buttonX(action);
			int y = buttonY();
			int bg = !enabled ? 0x60000000 : (over == action ? 0xC0303030 : 0x90000000);
			g.fill(x, y, x + BUTTON_W, y + BUTTON_H, bg);
			if (enabled && action == Action.APPLY) {
				g.fill(x, y + BUTTON_H - 1, x + BUTTON_W, y + BUTTON_H, ACCENT);
			}
			String label = switch (action) {
				case UNDO -> "Undo";
				case APPLY -> "Apply";
				case DONE -> "Done";
			};
			g.centeredText(font, label, x + BUTTON_W / 2, y + 6, enabled ? TEXT : TEXT_FAINT);
		}
	}

	// ---------------------------------------------------------------- input

	private void click() {
		this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (searchBox != null && searchBox.isMouseOver(mx, my)) {
			return super.mouseClicked(event, doubleClick);
		}
		if (searchBox != null && searchBox.isFocused()) {
			searchBox.setFocused(false);
			setFocused(null);
		}
		boolean left = event.isLeftMouse();
		boolean right = event.isRightMouse();

		if (mx < SIDEBAR_W && left) {
			int i = (int) Math.floor((my - PAGES_TOP + sidebarScroll) / PAGE_ENTRY_H);
			if (my >= PAGES_TOP && i >= 0 && i < pages.size() && (i != pageIndex || searching())) {
				searchBox.setValue("");
				pageIndex = i;
				lastPage = i;
				scroll = 0;
				click();
				return true;
			}
			return false;
		}

		Action action = buttonAt(mx, my);
		if (action != null && left) {
			boolean changes = hasChanges();
			switch (action) {
				case UNDO -> {
					if (!changes) {
						return true;
					}
					edited = ConfigManager.copy(ConfigManager.get());
				}
				case APPLY -> {
					if (!changes) {
						return true;
					}
					ConfigManager.apply(edited);
				}
				case DONE -> {
					click();
					onClose();
					return true;
				}
			}
			click();
			return true;
		}

		Row row = rowAt(mx, my);
		if (row == null) {
			return super.mouseClicked(event, doubleClick);
		}
		Option<?> option = row.option();
		if (option instanceof BoolOption bool && (left || right)) {
			bool.toggle(edited);
			click();
		} else if (option instanceof EnumOption<?> e && (left || right)) {
			e.cycle(edited, left ? 1 : -1);
			click();
		} else if (option instanceof SliderOption slider && left) {
			int trackX = controlX() + 34;
			if (mx >= trackX - 4) {
				dragging = slider;
				updateSlider(slider, mx);
			}
		} else if (option instanceof ButtonOption b && left) {
			click();
			if (hasChanges()) {
				ConfigManager.apply(edited);
			}
			refreshOnReturn = true;
			b.action.run();
			if (this.minecraft.gui.screen() == this) {
				// the button changed settings directly without opening another screen
				refreshOnReturn = false;
				edited = ConfigManager.copy(ConfigManager.get());
			}
		}
		return true;
	}

	private void updateSlider(SliderOption slider, double mx) {
		int trackX = controlX() + 34;
		int trackW = listX + listW - 6 - trackX;
		slider.setFraction(edited, (mx - trackX) / (double) (trackW - 3));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging != null) {
			updateSlider(dragging, event.x());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (mx < SIDEBAR_W && my >= PAGES_TOP) {
			sidebarScroll -= scrollY * PAGE_ENTRY_H * 2;
			clampSidebarScroll();
			return true;
		}
		Row row = rowAt(mx, my);
		// Shift + scroll over a slider nudges it one step; plain scrolling moves the list.
		if (row != null && row.option() instanceof SliderOption slider && hasShiftDown()) {
			slider.nudge(edited, scrollY > 0 ? 1 : -1);
			return true;
		}
		if (mx >= listX && mx < listX + listW + 6) {
			scroll -= scrollY * ROW_H * 2;
			clampScroll();
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	private boolean hasShiftDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (searchBox != null && searchBox.isFocused() && event.key() != InputConstants.KEY_ESCAPE) {
			return super.keyPressed(event);
		}
		if (event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN) {
			int dir = event.key() == InputConstants.KEY_UP ? -1 : 1;
			int next = Math.floorMod(pageIndex + dir, pages.size());
			pageIndex = next;
			lastPage = next;
			scroll = 0;
			return true;
		}
		return super.keyPressed(event);
	}

	/** Esc and Done keep the changes; Undo is the way to throw them away. */
	@Override
	public void onClose() {
		if (hasChanges()) {
			ConfigManager.apply(edited);
		}
		this.minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}
}
