package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.hooks.Hooks;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.jspecify.annotations.Nullable;

/** What's inside a shulker box, as a grid of its slots in the item's tooltip, edged in the box's colour. */
public record ContainerTooltip(List<ItemStack> items, int color) implements TooltipComponent {
	private static final int COLUMNS = 9;
	private static final int SLOT = 18;

	public static boolean enabled() {
		return ConfigManager.get().helpers.shulkerPreview && Hooks.isOk("ItemStackMixin") && Hooks.isOk("ClientTooltipComponentMixin");
	}

	/** The picture for a filled shulker box, or null for anything else (or when the server hides the contents). */
	public static @Nullable ContainerTooltip forStack(ItemStack stack) {
		if (!enabled() || !(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof ShulkerBoxBlock box)) {
			return null;
		}
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null || contents.nonEmptyItemCopyStream().findAny().isEmpty()) {
			return null;
		}
		var display = stack.get(DataComponents.TOOLTIP_DISPLAY);
		if (display != null && !display.shows(DataComponents.CONTAINER)) {
			return null;
		}
		int color = box.defaultBlockState().getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
		return new ContainerTooltip(contents.itemCopies().toList(), 0xFF000000 | color);
	}

	private int rows() {
		return Math.clamp((items.size() + COLUMNS - 1) / COLUMNS, 3, 6);
	}

	public static final class Client implements ClientTooltipComponent {
		private final ContainerTooltip data;

		public Client(ContainerTooltip data) {
			this.data = data;
		}

		@Override
		public int getHeight(Font font) {
			return data.rows() * SLOT + 6;
		}

		@Override
		public int getWidth(Font font) {
			return COLUMNS * SLOT + 2;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			int rows = data.rows();
			g.fill(x, y, x + COLUMNS * SLOT + 2, y + rows * SLOT + 2, data.color);
			for (int i = 0; i < rows * COLUMNS; i++) {
				int sx = x + 1 + i % COLUMNS * SLOT;
				int sy = y + 1 + i / COLUMNS * SLOT;
				g.fill(sx, sy, sx + SLOT, sy + SLOT, 0xFF1B1D23);
				g.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0xFF33363F);
				if (i < data.items.size() && !data.items.get(i).isEmpty()) {
					g.item(data.items.get(i), sx + 1, sy + 1);
					g.itemDecorations(font, data.items.get(i), sx + 1, sy + 1);
				}
			}
		}
	}
}
