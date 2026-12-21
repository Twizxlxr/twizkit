package com.nevin.twizkit.hud;

import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.feature.RestartCountdown;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** "Server restart in 4:32" with a shrinking bar, top centre by default. */
public class RestartElement extends HudElement {
	public static final RestartElement INSTANCE = new RestartElement();
	private static final int W = 150;
	private static final int H = 18;

	private RestartElement() {
		super("restart", "Restart Countdown");
	}

	@Override
	public boolean enabled(ModConfig config) {
		return config.helpers.restartCountdown;
	}

	@Override
	public boolean visible(Minecraft mc, boolean preview) {
		return preview || RestartCountdown.active();
	}

	@Override
	public int width(Minecraft mc, boolean preview) {
		return W;
	}

	@Override
	public int height(Minecraft mc, boolean preview) {
		return H;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, boolean preview) {
		long left = preview && !RestartCountdown.active() ? 272 : RestartCountdown.secondsLeft();
		float fraction = preview && !RestartCountdown.active() ? 0.6F : RestartCountdown.fraction();
		boolean urgent = left <= 30;
		// blink gently in the last 10 seconds
		boolean blink = left <= 10 && (System.currentTimeMillis() / 400) % 2 == 0;
		g.fill(0, 0, W, H, blink ? 0xD0601818 : 0xC0101216);
		String text = "Server restart in " + RestartCountdown.format(left);
		g.centeredText(mc.font, net.minecraft.network.chat.Component.literal(text), W / 2, 3, urgent ? 0xFFFF7070 : 0xFFE0E3EA);
		int barW = Math.round((W - 8) * fraction);
		g.fill(4, H - 4, W - 4, H - 2, 0xFF2C3039);
		g.fill(4, H - 4, 4 + barW, H - 2, urgent ? 0xFFFF5555 : 0xFFF2B872);
	}

	@Override
	public ModConfig.HudPos defaultPos() {
		// top centre, under where boss bars sit
		return new ModConfig.HudPos(0, -1, 0, 40);
	}
}
