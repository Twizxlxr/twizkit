package com.nevin.twizkit.dev;

import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.TextFormat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Test run only: every letter style and font, to check which ones Minecraft can draw. */
public class FontSampleScreen extends Screen {
	private static final String SAMPLE = "TwizKit Hello 123";

	public FontSampleScreen() {
		super(Component.literal("Font samples"));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int y = 6;
		for (TextFormat.Letters letters : TextFormat.Letters.values()) {
			g.text(font, Component.literal(letters.label), 8, y, 0xFF8A909C);
			g.text(font, Component.literal(TextFormat.letters(SAMPLE, letters)), 130, y, 0xFFFFFFFF);
			y += 13;
		}
		y += 4;
		ModConfig.FormatterSettings f = new ModConfig.FormatterSettings();
		f.gradient = false;
		f.solidColor = 0xFFFFFF;
		for (TextFormat.Fonts font : TextFormat.Fonts.values()) {
			f.font = font;
			g.text(this.font, Component.literal(font.label + " font"), 8, y, 0xFF8A909C);
			g.text(this.font, TextFormat.preview(SAMPLE, f), 130, y, 0xFFFFFFFF);
			y += 13;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(0, 0, width, height, 0xFF121419);
	}
}
