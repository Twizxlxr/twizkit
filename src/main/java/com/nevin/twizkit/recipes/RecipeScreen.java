package com.nevin.twizkit.recipes;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * How to make an item: its vanilla recipes one at a time, laid out like the station that makes
 * it. Click an ingredient to see how to make that; Back (or Backspace) goes back; Esc returns to
 * the inventory.
 */
public class RecipeScreen extends Screen {
	private static final int W = 230;
	private static final int H = 150;
	private static final int ACCENT = 0xFF5FD3BC;
	private static final int SLOT = 18;

	private final Screen parent;
	private final Deque<ItemStack> history = new ArrayDeque<>();
	private ItemStack target;
	private List<RecipeIndex.Entry> entries;
	private int index;

	/** Slots drawn this frame, for hover tooltips and clicks. */
	private final List<Shown> shown = new ArrayList<>();

	private record Shown(int x, int y, int size, ItemStack stack) {
	}

	public RecipeScreen(Screen parent, ItemStack target) {
		super(Component.literal("Recipe"));
		this.parent = parent;
		show(target);
	}

	private void show(ItemStack stack) {
		RecipeIndex.ensureLoaded(this.minecraft);
		this.target = stack.copyWithCount(1);
		this.entries = RecipeIndex.recipesFor(this.target);
		this.index = 0;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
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
		shown.clear();
		int x = left();
		int y = top();
		int mx = g.mouseX();
		int my = g.mouseY();
		g.fill(x, y, x + W, y + H, 0xE0101010);
		g.fill(x, y, x + W, y + 1, ACCENT);

		g.item(target, x + 6, y + 6);
		g.text(this.font, Component.literal(target.getHoverName().getString()).withStyle(ChatFormatting.BOLD), x + 26, y + 6, 0xFFFFFFFF, false);

		if (entries.isEmpty()) {
			g.text(this.font, "No vanilla recipe", x + 26, y + 17, 0xFFA0A0A0, false);
			g.centeredText(this.font, "This item is found, traded or dropped,", x + W / 2, y + 60, 0xFFA0A0A0);
			g.centeredText(this.font, "not made with a recipe.", x + W / 2, y + 72, 0xFFA0A0A0);
		} else {
			RecipeIndex.Entry entry = entries.get(Math.clamp(index, 0, entries.size() - 1));
			String counter = entries.size() > 1 ? "  \u2022  " + (index + 1) + " of " + entries.size() : "";
			g.text(this.font, entry.type() + counter, x + 26, y + 17, ACCENT, false);
			drawEntry(g, entry, x + 20, y + 40);
		}

		// footer
		int fy = y + H - 18;
		if (entries.size() > 1) {
			button(g, "\u25C0", x + 6, fy, 20, mx, my);
			button(g, "\u25B6", x + 30, fy, 20, mx, my);
		}
		if (!history.isEmpty()) {
			button(g, "Back", x + W - 46, fy, 40, mx, my);
		}
		g.text(this.font, "Click an ingredient for its recipe", x + 56, fy + 5, 0xFF707070, false);

		for (Shown s : shown) {
			if (!s.stack.isEmpty() && mx >= s.x && mx < s.x + s.size && my >= s.y && my < s.y + s.size) {
				g.fill(s.x + 1, s.y + 1, s.x + s.size - 1, s.y + s.size - 1, 0x50FFFFFF);
				g.setTooltipForNextFrame(this.font, s.stack, mx, my);
			}
		}
		super.extractRenderState(g);
	}

	private void button(GuiGraphicsExtractor g, String label, int x, int y, int w, int mx, int my) {
		boolean over = mx >= x && mx < x + w && my >= y && my < y + 14;
		g.fill(x, y, x + w, y + 14, over ? 0xC0404040 : 0xA0202020);
		g.centeredText(this.font, label, x + w / 2, y + 3, 0xFFFFFFFF);
	}

	private ContextMap context() {
		return RecipeIndex.context(this.minecraft);
	}

	private List<ItemStack> resolve(SlotDisplay display) {
		return display == null ? List.of() : display.resolveForStacks(context());
	}

	/** One stack from a list of options, changing every second. */
	private static ItemStack cycle(List<ItemStack> options) {
		if (options.isEmpty()) {
			return ItemStack.EMPTY;
		}
		return options.get((int) ((System.currentTimeMillis() / 1000) % options.size()));
	}

	private void slot(GuiGraphicsExtractor g, int x, int y, List<ItemStack> options) {
		slot(g, x, y, SLOT, cycle(options));
	}

	private void slot(GuiGraphicsExtractor g, int x, int y, int size, ItemStack stack) {
		g.fill(x, y, x + size, y + size, 0xFF3A3A3A);
		g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF1C1C1C);
		int off = (size - 16) / 2;
		if (!stack.isEmpty()) {
			g.item(stack, x + off, y + off);
			g.itemDecorations(this.font, stack, x + off, y + off);
		}
		shown.add(new Shown(x, y, size, stack));
	}

	private void arrow(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y + 7, x + 18, y + 10, 0xFFA0A0A0);
		for (int i = 0; i < 5; i++) {
			g.fill(x + 18 + i, y + 3 + i, x + 19 + i, y + 14 - i, 0xFFA0A0A0);
		}
	}

	private void result(GuiGraphicsExtractor g, int x, int y, List<ItemStack> results) {
		ItemStack shownResult = results.stream().filter(r -> ItemStack.isSameItemSameComponents(r, target)).findFirst().orElse(cycle(results));
		slot(g, x, y, 26, shownResult);
	}

	private void drawEntry(GuiGraphicsExtractor g, RecipeIndex.Entry entry, int bx, int by) {
		if (entry.brewing() != null) {
			RecipeIndex.Brewing b = entry.brewing();
			slot(g, bx + 30, by, b.reagent());
			slot(g, bx + 30, by + 40, b.input());
			arrow(g, bx + 62, by + 40);
			result(g, bx + 94, by + 36, List.of(b.output()));
			g.text(this.font, "reagent", bx + 52, by + 5, 0xFF808080, false);
			g.text(this.font, "potion", bx - 4, by + 45, 0xFF808080, false);
			return;
		}
		RecipeDisplay display = entry.display();
		List<ItemStack> results = entry.results();
		switch (display) {
			case ShapedCraftingRecipeDisplay shaped -> {
				for (int row = 0; row < shaped.height(); row++) {
					for (int col = 0; col < shaped.width(); col++) {
						slot(g, bx + col * SLOT, by + row * SLOT, resolve(shaped.ingredients().get(row * shaped.width() + col)));
					}
				}
				arrow(g, bx + 66, by + 18);
				result(g, bx + 98, by + 14, results);
			}
			case ShapelessCraftingRecipeDisplay shapeless -> {
				List<SlotDisplay> ingredients = shapeless.ingredients();
				for (int i = 0; i < 9; i++) {
					slot(g, bx + (i % 3) * SLOT, by + (i / 3) * SLOT, i < ingredients.size() ? resolve(ingredients.get(i)) : List.of());
				}
				arrow(g, bx + 66, by + 18);
				result(g, bx + 98, by + 14, results);
				g.text(this.font, "shapeless", bx + 60, by + 46, 0xFF808080, false);
			}
			case FurnaceRecipeDisplay furnace -> {
				slot(g, bx + 30, by, resolve(furnace.ingredient()));
				g.text(this.font, "\u2668", bx + 35, by + 22, 0xFFFF8C1A, false);
				slot(g, bx + 30, by + 36, resolve(furnace.fuel()));
				arrow(g, bx + 62, by + 18);
				result(g, bx + 94, by + 14, results);
				String info = String.format(Locale.ROOT, "%.1fs", furnace.duration() / 20.0F)
						+ (furnace.experience() > 0 ? String.format(Locale.ROOT, ",  %.1f xp", furnace.experience()) : "");
				g.text(this.font, info, bx + 62, by + 46, 0xFF808080, false);
			}
			case StonecutterRecipeDisplay cutter -> {
				slot(g, bx + 30, by + 18, resolve(cutter.input()));
				arrow(g, bx + 62, by + 18);
				result(g, bx + 94, by + 14, results);
			}
			case SmithingRecipeDisplay smithing -> {
				slot(g, bx, by + 18, resolve(smithing.template()));
				slot(g, bx + SLOT, by + 18, resolve(smithing.base()));
				slot(g, bx + SLOT * 2, by + 18, resolve(smithing.addition()));
				arrow(g, bx + 66, by + 18);
				result(g, bx + 98, by + 14, results);
			}
			default -> {
				g.text(this.font, "This recipe type cannot be shown.", bx, by + 18, 0xFFA0A0A0, false);
				result(g, bx + 98, by + 14, results);
			}
		}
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
		int x = left();
		int fy = top() + H - 18;
		if (my >= fy && my < fy + 14) {
			if (entries.size() > 1 && mx >= x + 6 && mx < x + 26) {
				index = Math.floorMod(index - 1, entries.size());
				click();
				return true;
			}
			if (entries.size() > 1 && mx >= x + 30 && mx < x + 50) {
				index = Math.floorMod(index + 1, entries.size());
				click();
				return true;
			}
			if (!history.isEmpty() && mx >= x + W - 46 && mx < x + W - 6) {
				back();
				return true;
			}
		}
		for (Shown s : shown) {
			if (!s.stack.isEmpty() && mx >= s.x && mx < s.x + s.size && my >= s.y && my < s.y + s.size
					&& !ItemStack.isSameItemSameComponents(s.stack, target)) {
				history.push(target);
				show(s.stack);
				click();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (entries.size() > 1 && scrollY != 0) {
			index = Math.floorMod(index + (scrollY > 0 ? -1 : 1), entries.size());
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	private void back() {
		if (!history.isEmpty()) {
			show(history.pop());
			click();
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_BACKSPACE) {
			back();
			return true;
		}
		if (event.key() == InputConstants.KEY_LEFT && entries.size() > 1) {
			index = Math.floorMod(index - 1, entries.size());
			return true;
		}
		if (event.key() == InputConstants.KEY_RIGHT && entries.size() > 1) {
			index = Math.floorMod(index + 1, entries.size());
			return true;
		}
		if (this.minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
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
