package com.nevin.twizkit.recipes;

import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The searchable item list shown to the right of inventory screens. Clicking an item opens its
 * recipes. Not shown in the creative inventory, which has its own search.
 */
public final class ItemListOverlay {
	private static final int CELL = 18;
	private static final int HEADER = 14;
	private static final int SEARCH_H = 16;
	private static final int ACCENT = 0xFF5FD3BC;

	private static String query = "";
	private static int page;
	private static List<ItemStack> all = List.of();
	private static List<ItemStack> filtered = List.of();
	private static Object builtFor;
	private static final Map<ItemStack, String> SEARCH_TEXT = new IdentityHashMap<>();

	private ItemListOverlay() {
	}

	public static boolean active(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		var c = ConfigManager.get().recipes;
		if (!c.enabled || mc.level == null || mc.player == null
				|| screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) {
			return false;
		}
		return !c.onlyInventoryAndCrafting
				|| screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
				|| screen instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen;
	}

	/** Screen area for the list: {x, y, columns, rows}, or null when there is no room. */
	public static int[] area(Screen screen, int leftPos, int imageWidth) {
		int x0 = leftPos + imageWidth + 6;
		int x1 = screen.width - 4;
		int columns = Math.min((x1 - x0) / CELL, ConfigManager.get().recipes.maxColumns);
		int rows = (screen.height - 4 - SEARCH_H - 4 - HEADER - 4) / CELL;
		if (columns < 3 || rows < 2) {
			return null;
		}
		int width = columns * CELL;
		return new int[]{x1 - width, 4, columns, rows};
	}

	private static void ensureItems(Minecraft mc) {
		if (builtFor == mc.level) {
			return;
		}
		builtFor = mc.level;
		boolean op = mc.player.canUseGameMasterBlocks() && mc.options.operatorItemsTab().get();
		CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(), op, mc.level.registryAccess());
		all = new ArrayList<>(CreativeModeTabs.searchTab().getDisplayItems());
		SEARCH_TEXT.clear();
		refilter();
	}

	private static String searchText(ItemStack stack) {
		return SEARCH_TEXT.computeIfAbsent(stack, s -> {
			Minecraft mc = Minecraft.getInstance();
			StringBuilder text = new StringBuilder(s.getHoverName().getString());
			if (ConfigManager.get().recipes.searchTooltips) {
				try {
					for (Component line : Screen.getTooltipFromItem(mc, s)) {
						text.append('\n').append(line.getString());
					}
				} catch (RuntimeException ignored) {
					// some tooltips need things that are not there; the name is enough
				}
			}
			return text.toString().toLowerCase(Locale.ROOT);
		});
	}

	private static void refilter() {
		String q = query.trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty()) {
			filtered = all;
		} else {
			String[] words = q.split("\\s+");
			List<ItemStack> result = new ArrayList<>();
			for (ItemStack stack : all) {
				String text = searchText(stack);
				boolean ok = true;
				for (String w : words) {
					if (!text.contains(w)) {
						ok = false;
						break;
					}
				}
				if (ok) {
					result.add(stack);
				}
			}
			filtered = result;
		}
		page = 0;
	}

	/** The search box for a newly opened (or resized) inventory screen. */
	public static EditBox createSearchBox(Screen screen, int leftPos, int imageWidth) {
		int[] a = area(screen, leftPos, imageWidth);
		if (a == null) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		ensureItems(mc);
		EditBox box = new EditBox(mc.font, a[0], screen.height - 4 - SEARCH_H, a[2] * CELL, SEARCH_H, Component.literal("Search items"));
		box.setMaxLength(64);
		box.setHint(Component.literal("Search items...").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
		box.setValue(query);
		box.setResponder(text -> {
			if (!text.equals(query)) {
				query = text;
				refilter();
			}
		});
		return box;
	}

	private static int pages(int perPage) {
		return Math.max(1, (filtered.size() + perPage - 1) / perPage);
	}

	public static void render(GuiGraphicsExtractor g, Screen screen, int leftPos, int imageWidth) {
		int[] a = area(screen, leftPos, imageWidth);
		if (a == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		ensureItems(mc);
		int x = a[0];
		int y = a[1];
		int columns = a[2];
		int rows = a[3];
		int perPage = columns * rows;
		int pages = pages(perPage);
		page = Math.clamp(page, 0, pages - 1);

		int mx = g.mouseX();
		int my = g.mouseY();
		g.fill(x - 2, y - 2, x + columns * CELL + 2, y + HEADER + rows * CELL + 2, 0x90000000);

		String label = (page + 1) + " / " + pages;
		g.centeredText(mc.font, label, x + columns * CELL / 2, y + 3, 0xFFFFFFFF);
		g.text(mc.font, "\u25C0", x + 2, y + 3, overArrow(a, mx, my) == -1 ? ACCENT : 0xFFA0A0A0, false);
		g.text(mc.font, "\u25B6", x + columns * CELL - 8, y + 3, overArrow(a, mx, my) == 1 ? ACCENT : 0xFFA0A0A0, false);

		int start = page * perPage;
		ItemStack hovered = null;
		for (int i = 0; i < perPage && start + i < filtered.size(); i++) {
			ItemStack stack = filtered.get(start + i);
			int cx = x + (i % columns) * CELL;
			int cy = y + HEADER + (i / columns) * CELL;
			boolean over = mx >= cx && mx < cx + CELL && my >= cy && my < cy + CELL;
			if (over) {
				g.fill(cx, cy, cx + CELL, cy + CELL, 0x50FFFFFF);
				hovered = stack;
			}
			g.item(stack, cx + 1, cy + 1);
		}
		if (filtered.isEmpty()) {
			g.centeredText(mc.font, "No items found", x + columns * CELL / 2, y + HEADER + 6, 0xFFA0A0A0);
		}
		if (hovered != null) {
			g.setTooltipForNextFrame(mc.font, hovered, mx, my);
		}
	}

	/** -1 over the left arrow, 1 over the right arrow, 0 otherwise. */
	private static int overArrow(int[] a, double mx, double my) {
		if (my < a[1] || my >= a[1] + HEADER) {
			return 0;
		}
		if (mx >= a[0] && mx < a[0] + 14) {
			return -1;
		}
		int right = a[0] + a[2] * CELL;
		return mx >= right - 14 && mx < right ? 1 : 0;
	}

	private static ItemStack itemAt(int[] a, double mx, double my) {
		int columns = a[2];
		int rows = a[3];
		int gx = (int) Math.floor((mx - a[0]) / CELL);
		int gy = (int) Math.floor((my - a[1] - HEADER) / CELL);
		if (mx < a[0] || my < a[1] + HEADER || gx >= columns || gy >= rows) {
			return null;
		}
		int index = page * columns * rows + gy * columns + gx;
		return index < filtered.size() ? filtered.get(index) : null;
	}

	/** True when the click was on the list (and was handled). */
	public static boolean click(AbstractContainerScreen<?> screen, int leftPos, int imageWidth, double mx, double my, boolean left) {
		int[] a = area(screen, leftPos, imageWidth);
		if (a == null || mx < a[0] - 2 || mx >= a[0] + a[2] * CELL + 2 || my < a[1] - 2 || my >= a[1] + HEADER + a[3] * CELL + 2) {
			return false;
		}
		int arrow = overArrow(a, mx, my);
		if (arrow != 0) {
			turnPage(a, arrow);
			return true;
		}
		ItemStack stack = itemAt(a, mx, my);
		if (stack != null && left && screen.getMenu().getCarried().isEmpty()) {
			Minecraft.getInstance().gui.setScreen(new RecipeScreen(screen, stack));
		}
		return true;
	}

	public static boolean scroll(Screen screen, int leftPos, int imageWidth, double mx, double my, double amount) {
		int[] a = area(screen, leftPos, imageWidth);
		if (a == null || mx < a[0] - 2 || mx >= a[0] + a[2] * CELL + 2 || my < a[1] - 2 || my >= a[1] + HEADER + a[3] * CELL + 2) {
			return false;
		}
		turnPage(a, amount > 0 ? -1 : 1);
		return true;
	}

	private static void turnPage(int[] a, int direction) {
		int pages = pages(a[2] * a[3]);
		page = Math.floorMod(page + direction, pages);
	}
}
