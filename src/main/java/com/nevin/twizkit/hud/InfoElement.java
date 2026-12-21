package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.function.Function;
import java.util.function.Predicate;

/** One line of the info overlay, such as coordinates or FPS, in its own small box. */
public class InfoElement extends HudElement {
	private static final int PAD_X = 3;
	private static final int PAD_Y = 2;

	private final Predicate<ModConfig.Info> enabled;
	private final Function<Minecraft, String> value;
	private final String sample;
	private final int defaultRow;

	public InfoElement(String id, String label, int defaultRow, Predicate<ModConfig.Info> enabled,
	                   Function<Minecraft, String> value, String sample) {
		super(id, label);
		this.defaultRow = defaultRow;
		this.enabled = enabled;
		this.value = value;
		this.sample = sample;
	}

	@Override
	public boolean enabled(ModConfig config) {
		return config.info.enabled && enabled.test(config.info);
	}

	private String text(Minecraft mc, boolean preview) {
		String text = null;
		if (mc.player != null && mc.level != null) {
			try {
				text = value.apply(mc);
			} catch (RuntimeException ignored) {
				// a value that cannot be read this frame is simply skipped
			}
		}
		return text == null && preview ? sample : text;
	}

	@Override
	public boolean visible(Minecraft mc, boolean preview) {
		return text(mc, preview) != null;
	}

	@Override
	public int width(Minecraft mc, boolean preview) {
		String text = text(mc, preview);
		return text == null ? 0 : mc.font.width(text) + PAD_X * 2;
	}

	@Override
	public int height(Minecraft mc, boolean preview) {
		return mc.font.lineHeight + PAD_Y * 2 - 1;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, boolean preview) {
		String text = text(mc, preview);
		if (text == null) {
			return;
		}
		ModConfig.Info info = com.nevin.twizkit.config.ConfigManager.get().info;
		if (info.background) {
			g.fill(0, 0, width(mc, preview), height(mc, preview), 0x90000000);
		}
		g.text(mc.font, text, PAD_X, PAD_Y, 0xFFFFFFFF, info.textShadow);
	}

	/**
	 * Lines left in their default spot stack in the top-left corner without gaps: lines that are
	 * turned off or have nothing to show (like ping in singleplayer) don't keep an empty row.
	 */
	@Override
	public ModConfig.HudPos defaultPos() {
		Minecraft mc = Minecraft.getInstance();
		ModConfig config = com.nevin.twizkit.config.ConfigManager.get();
		// in the HUD editor, or with no world loaded, every line shows its sample text
		boolean preview = mc.gui.screen() instanceof HudEditorScreen || mc.player == null || mc.level == null;
		int row = 0;
		for (InfoElement other : InfoOverlay.ELEMENTS) {
			if (other.defaultRow >= this.defaultRow) {
				break;
			}
			if (other.enabled(config) && !config.hudPositions.containsKey(other.id) && other.visible(mc, preview)) {
				row++;
			}
		}
		return new ModConfig.HudPos(-1, -1, 2, 2 + row * 13);
	}

	@Override
	public float scale(ModConfig config) {
		return config.info.scalePercent / 100.0F;
	}
}
