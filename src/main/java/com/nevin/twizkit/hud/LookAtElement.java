package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.LookAtInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** The look-at panel: what you are looking at, with a few info lines. Draggable. */
public final class LookAtElement extends HudElement {
	public static final LookAtElement INSTANCE = new LookAtElement();

	private static final int PAD = 4;
	private static final int ICON = 16;
	private static final int LINE = 10;
	private static final int ACCENT = 0xFF5FD3BC;
	private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
	private static final Identifier HEART_FULL = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier HEART_HALF = Identifier.withDefaultNamespace("hud/heart/half");
	private static final Identifier ARMOR_FULL = Identifier.withDefaultNamespace("hud/armor_full");
	private static final Identifier ARMOR_HALF = Identifier.withDefaultNamespace("hud/armor_half");
	private static final Identifier ARMOR_EMPTY = Identifier.withDefaultNamespace("hud/armor_empty");

	private LookAtElement() {
		super("look_at", "Look-at Info");
	}

	private static LookAtInfo.Info info(Minecraft mc, boolean preview) {
		LookAtInfo.Info info = LookAtInfo.current(mc);
		return info == null && preview ? LookAtInfo.sample() : info;
	}

	@Override
	public boolean enabled(ModConfig config) {
		return config.lookAt.enabled;
	}

	@Override
	public boolean visible(Minecraft mc, boolean preview) {
		return info(mc, preview) != null;
	}

	private static int heartRows(float max) {
		return (int) Math.ceil(Math.ceil(max / 2.0) / 10.0);
	}

	private static int lineWidth(Font font, LookAtInfo.Line line) {
		return switch (line) {
			case LookAtInfo.Text t -> font.width(t.text());
			case LookAtInfo.Hearts h -> (int) Math.min(10, Math.ceil(h.max() / 2.0)) * 8 + 1;
			case LookAtInfo.Armor a -> 10 * 8 + 1;
		};
	}

	private static int lineHeight(LookAtInfo.Line line) {
		return line instanceof LookAtInfo.Hearts h ? heartRows(h.max()) * LINE : LINE;
	}

	@Override
	public int width(Minecraft mc, boolean preview) {
		LookAtInfo.Info info = info(mc, preview);
		if (info == null) {
			return 0;
		}
		int text = mc.font.width(info.title());
		for (LookAtInfo.Line line : info.lines()) {
			text = Math.max(text, lineWidth(mc.font, line));
		}
		int icon = info.icon().isEmpty() ? 0 : ICON + PAD;
		return PAD + icon + text + PAD;
	}

	@Override
	public int height(Minecraft mc, boolean preview) {
		LookAtInfo.Info info = info(mc, preview);
		if (info == null) {
			return 0;
		}
		int h = LINE;
		for (LookAtInfo.Line line : info.lines()) {
			h += lineHeight(line);
		}
		int content = Math.max(h, info.icon().isEmpty() ? 0 : ICON);
		return PAD + content + PAD - 1;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, boolean preview) {
		LookAtInfo.Info info = info(mc, preview);
		if (info == null) {
			return;
		}
		ModConfig.LookAt c = com.nevin.twizkit.config.ConfigManager.get().lookAt;
		int w = width(mc, preview);
		int h = height(mc, preview);
		int alpha = Math.clamp(c.backgroundOpacity * 255 / 100, 0, 255);
		g.fill(0, 0, w, h, (alpha << 24) | 0x101010);
		g.fill(0, 0, w, 1, ACCENT);

		int x = PAD;
		if (!info.icon().isEmpty()) {
			g.item(info.icon(), PAD, PAD);
			x += ICON + PAD;
		}
		int y = PAD;
		g.text(mc.font, info.title(), x, y, 0xFFFFFFFF, true);
		y += LINE;
		for (LookAtInfo.Line line : info.lines()) {
			switch (line) {
				case LookAtInfo.Text t -> g.text(mc.font, t.text(), x, y, 0xFFFFFFFF, true);
				case LookAtInfo.Hearts hearts -> drawHearts(g, x, y, hearts);
				case LookAtInfo.Armor armor -> drawArmor(g, x, y, armor.points());
			}
			y += lineHeight(line);
		}
	}

	private static void drawHearts(GuiGraphicsExtractor g, int x, int y, LookAtInfo.Hearts hearts) {
		int containers = (int) Math.ceil(hearts.max() / 2.0);
		int health = (int) Math.ceil(hearts.health());
		for (int i = 0; i < containers; i++) {
			int hx = x + (i % 10) * 8;
			int hy = y + (i / 10) * LINE;
			g.blitSprite(GuiPipeline.TEXTURED, HEART_CONTAINER, hx, hy, 9, 9);
			if (i * 2 + 1 < health) {
				g.blitSprite(GuiPipeline.TEXTURED, HEART_FULL, hx, hy, 9, 9);
			} else if (i * 2 + 1 == health) {
				g.blitSprite(GuiPipeline.TEXTURED, HEART_HALF, hx, hy, 9, 9);
			}
		}
	}

	private static void drawArmor(GuiGraphicsExtractor g, int x, int y, int points) {
		for (int i = 0; i < 10; i++) {
			Identifier sprite = i * 2 + 1 < points ? ARMOR_FULL : i * 2 + 1 == points ? ARMOR_HALF : ARMOR_EMPTY;
			g.blitSprite(GuiPipeline.TEXTURED, sprite, x + i * 8, y, 9, 9);
		}
	}

	@Override
	public ModConfig.HudPos defaultPos() {
		return new ModConfig.HudPos(0, -1, 0, 4);
	}

	@Override
	public float scale(ModConfig config) {
		return config.lookAt.scalePercent / 100.0F;
	}
}
