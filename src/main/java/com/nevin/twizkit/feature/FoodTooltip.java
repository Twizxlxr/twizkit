package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Food values in an item's tooltip: hunger icons, then gold saturation icons. */
public record FoodTooltip(int nutrition, float saturation) implements TooltipComponent {
	private static final int MAX_ICONS = 10;

	/** The tooltip part for a food item, or null when it should not show. */
	public static FoodTooltip forStack(ItemStack stack) {
		var c = ConfigManager.get().food;
		if (!c.tooltipValues) {
			return null;
		}
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food == null || (food.nutrition() <= 0 && food.saturation() <= 0)) {
			return null;
		}
		boolean shift = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
		if (!c.tooltipValuesAlways && !shift) {
			return null;
		}
		return new FoodTooltip(food.nutrition(), food.saturation());
	}

	public static final class Client implements ClientTooltipComponent {
		private final FoodTooltip data;

		public Client(FoodTooltip data) {
			this.data = data;
		}

		private int icons(float points) {
			return Math.min(MAX_ICONS, (int) Math.ceil(points / 2.0F));
		}

		private String extra(float points) {
			return Math.ceil(points / 2.0F) > MAX_ICONS ? " x" + (int) Math.ceil(points / 2.0F) : "";
		}

		@Override
		public int getHeight(Font font) {
			return 11;
		}

		@Override
		public int getWidth(Font font) {
			int w = icons(data.nutrition) * 9 + font.width(extra(data.nutrition));
			if (data.saturation > 0) {
				w += 4 + icons(data.saturation) * 9 + font.width(extra(data.saturation));
			}
			return w;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			int cx = x;
			cx = drawRow(g, font, cx, y, data.nutrition, FoodInfo.FOOD_FULL, FoodInfo.FOOD_HALF, true);
			if (data.saturation > 0) {
				drawSaturation(g, font, cx + 4, y, data.saturation);
			}
		}

		/** Saturation icons, traced from the resource pack's own hunger icons. */
		private void drawSaturation(GuiGraphicsExtractor g, Font font, int x, int y, float points) {
			int n = icons(points);
			for (int i = 0; i < n; i++) {
				float inIcon = points / 2.0F - i;
				float part = inIcon >= 1 || n >= MAX_ICONS ? 1.0F : inIcon > 0.5F ? 0.75F : inIcon > 0.25F ? 0.5F : 0.25F;
				SaturationIcons.draw(g, x + i * 9, y, part, 0xFFFFFFFF);
			}
			String extra = extra(points);
			if (!extra.isEmpty()) {
				g.text(font, extra, x + n * 9, y + 1, 0xFFAAAAAA, true);
			}
		}

		private int drawRow(GuiGraphicsExtractor g, Font font, int x, int y, float points, net.minecraft.resources.Identifier full,
		                    net.minecraft.resources.Identifier half, boolean background) {
			int n = icons(points);
			for (int i = 0; i < n; i++) {
				float left = points - i * 2;
				if (background) {
					g.blitSprite(GuiPipeline.TEXTURED, net.minecraft.resources.Identifier.withDefaultNamespace("hud/food_empty"), x + i * 9, y, 9, 9);
				}
				g.blitSprite(GuiPipeline.TEXTURED, left >= 2 || n > MAX_ICONS ? full : half, x + i * 9, y, 9, 9);
			}
			String extra = extra(points);
			if (!extra.isEmpty()) {
				g.text(font, extra, x + n * 9, y + 1, 0xFFAAAAAA, true);
			}
			return x + n * 9 + font.width(extra);
		}
	}
}
