package com.nevin.twizkit.feature;

import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.config.ConfigManager;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Dark loading screens that are easy on the eyes, each with its own colour and a small animation:
 * a spinning ring at startup, a pulse while connecting, little blocks building up while a world loads.
 */
public final class CalmLoading {
	/** Each kind of loading screen has its own colours and particle drift. */
	public enum Theme {
		/** Game starting: blue to violet, embers rising, spinning ring. */
		STARTUP(0x8FB3E8, 0xB49CF0, 1),
		/** Resource packs reloading: teal, embers rising, spinning ring. */
		RELOAD(0x6FD3C8, 0x8FB3E8, 1),
		/** Connecting to a server: green, signal pulse. */
		CONNECT(0x7FD8A8, 0x6FD3C8, 1),
		/** Loading the world: warm amber, blocks building up, dust settling. */
		WORLD(0xF2B872, 0xF28C6B, -1),
		/** "Saving world" and other messages: lavender, slow drift. */
		MESSAGE(0xC3A6F2, 0x8FB3E8, 0);

		final int accent;
		final int accent2;
		final int drift;

		Theme(int accent, int accent2, int drift) {
			this.accent = accent;
			this.accent2 = accent2;
			this.drift = drift;
		}
	}

	private static final int TOP = 0x1C1F26;
	private static final int BOTTOM = 0x101216;
	private static final int TRACK = 0x2C3039;
	private static final int TEXT = 0xC9CDD6;
	private static final int TIP = 0x7C8290;
	public static final int BAR_WIDTH = 160;
	private static final int PARTICLES = 40;

	private static final List<Supplier<String>> TIPS = List.of(
			() -> "Press " + key(Keybinds.OPEN_SETTINGS) + " to open TwizKit settings",
			() -> "Press " + key(Keybinds.SLOT_LOCK) + " over a slot to lock an item",
			() -> "Hold " + key(Keybinds.ZOOM) + " to zoom, and scroll to zoom further",
			() -> "Press " + key(Keybinds.WAYPOINT_ADD) + " to add a waypoint, " + key(Keybinds.WAYPOINT_LIST) + " for the list",
			() -> "Press " + key(Keybinds.SCREENSHOTS) + " to open your screenshot gallery",
			() -> key(Keybinds.FULLBRIGHT) + " turns fullbright on and off",
			() -> "Hold " + key(Keybinds.LOOK_DETAILS) + " for more details on what you're looking at",
			() -> "Click any item in your inventory's item list to see its recipe",
			() -> "Your death spot is saved as a waypoint",
			() -> "Press " + key(Keybinds.FIND_ITEM) + " to find an item in the chests you've opened",
			() -> "Press " + key(Keybinds.WORLD_MAP) + " for the world map; it can import your Xaero map too",
			() -> "Press " + key(Keybinds.MINIMAP_ZOOM) + " to zoom the minimap",
			() -> "Right-click the world map to put a waypoint there",
			() -> "Restart warnings from the server get a countdown on screen",
			() -> "The server list refreshes by itself and dings when a server comes online");

	private CalmLoading() {
	}

	public static boolean startup() {
		return ConfigManager.get().loading.startup;
	}

	public static boolean joining() {
		return ConfigManager.get().loading.startup; // one setting for every loading screen
	}

	private static String key(KeyMapping mapping) {
		return mapping.getTranslatedKeyMessage().getString();
	}

	private static int argb(int rgb, float alpha) {
		return (Math.clamp(Math.round(alpha * 255), 0, 255) << 24) | rgb;
	}

	/** Blend two colours, t from 0 (a) to 1 (b). */
	private static int mix(int a, int b, float t) {
		int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255));
		int gr = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
		int bl = Math.round(Mth.lerp(t, a & 255, b & 255));
		return r << 16 | gr << 8 | bl;
	}

	private static float seconds() {
		return (System.currentTimeMillis() % 3_600_000L) / 1000F;
	}

	/** Small fixed pseudo-random number in [0, 1) for particle i. */
	private static float rand(int i, int salt) {
		int h = i * 0x9E3779B1 + salt * 0x85EBCA6B;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	// ---------------------------------------------------------------- background

	public static void background(GuiGraphicsExtractor g, float alpha, Theme theme) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		float t = seconds();
		g.fillGradient(0, 0, w, h, argb(mix(TOP, theme.accent, 0.05F), alpha), argb(BOTTOM, alpha));
		// a soft band of light behind the content that slowly breathes
		float glow = (0.07F + 0.03F * Mth.sin(t * 1.3F)) * alpha;
		int glowColour = mix(theme.accent, theme.accent2, 0.5F + 0.5F * Mth.sin(t * 0.4F));
		int mid = h / 2;
		g.fillGradient(0, mid - h / 3, w, mid, argb(glowColour, 0), argb(glowColour, glow));
		g.fillGradient(0, mid, w, mid + h / 3, argb(glowColour, glow), argb(glowColour, 0));
		particles(g, alpha, theme, t);
	}

	private static void particles(GuiGraphicsExtractor g, float alpha, Theme theme, float t) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		for (int i = 0; i < PARTICLES; i++) {
			float speed = 6 + rand(i, 1) * 14;
			float travel = (t * speed + rand(i, 2) * (h + 40)) % (h + 40);
			float sway = Mth.sin(t * (0.3F + rand(i, 3)) + i) * (theme.drift == 0 ? 30 : 8);
			float x = rand(i, 4) * w + sway + (theme.drift == 0 ? t * speed % w : 0);
			x = ((x % w) + w) % w;
			float y = theme.drift == 0 ? rand(i, 9) * h + Mth.sin(t * 0.5F + i) * 6 : theme.drift > 0 ? h + 20 - travel : travel - 20;
			// fade near the top and bottom edges, and twinkle a little
			float edge = Math.min(1, Math.min(y, h - y) / (h * 0.25F));
			float twinkle = 0.6F + 0.4F * Mth.sin(t * (1 + rand(i, 5) * 2) + i * 1.7F);
			float a = Math.max(0, edge) * twinkle * (0.18F + rand(i, 6) * 0.35F) * alpha;
			if (a <= 0.01F) {
				continue;
			}
			int size = rand(i, 7) > 0.75F ? 2 : 1;
			int colour = mix(theme.accent, theme.accent2, rand(i, 8));
			g.fill((int) x, (int) y, (int) x + size, (int) y + size, argb(colour, a));
		}
	}

	// ---------------------------------------------------------------- bar

	/** A thin bar with a light sweeping over the filled part; progress below 0 shows a sliding bar. */
	public static void bar(GuiGraphicsExtractor g, int centerX, int y, float progress, float alpha, Theme theme) {
		int left = centerX - BAR_WIDTH / 2;
		int right = left + BAR_WIDTH;
		float t = seconds();
		g.fill(left, y, right, y + 2, argb(TRACK, alpha));
		int from;
		int to;
		if (progress >= 0) {
			from = left;
			to = left + Math.round(BAR_WIDTH * Math.clamp(progress, 0F, 1F));
		} else {
			float cycle = (System.currentTimeMillis() % 1800L) / 1800F;
			float eased = (1 - Mth.cos(cycle * Mth.PI)) / 2;
			int segment = BAR_WIDTH / 3;
			int start = left - segment + Math.round((BAR_WIDTH + segment) * eased);
			from = Math.max(left, start);
			to = Math.min(right, start + segment);
		}
		if (to <= from) {
			return;
		}
		// colour runs from accent to accent2 along the bar, in a few steps
		int steps = 8;
		for (int s = 0; s < steps; s++) {
			int x0 = from + (to - from) * s / steps;
			int x1 = from + (to - from) * (s + 1) / steps;
			if (x1 > x0) {
				g.fill(x0, y, x1, y + 2, argb(mix(theme.accent, theme.accent2, (x0 - left) / (float) BAR_WIDTH), alpha));
			}
		}
		// shimmer
		int shine = from + Math.round(((t * 0.6F) % 1.4F - 0.2F) * (to - from));
		int s0 = Math.max(from, shine - 6);
		int s1 = Math.min(to, shine + 6);
		if (s1 > s0) {
			g.fill(s0, y, s1, y + 2, argb(0xFFFFFF, 0.45F * alpha));
		}
		// a faint glow under the bar
		g.fill(from, y + 2, to, y + 3, argb(theme.accent, 0.18F * alpha));
	}

	// ---------------------------------------------------------------- centre pieces

	/** A ring of dots with a bright head going round (no text needed, so it works before fonts load). */
	public static void spinner(GuiGraphicsExtractor g, int cx, int cy, float alpha, Theme theme) {
		float t = seconds();
		int dots = 12;
		float head = (t * 1.6F) % 1F * dots;
		for (int i = 0; i < dots; i++) {
			float angle = i / (float) dots * Mth.TWO_PI - Mth.HALF_PI;
			int x = cx + Math.round(Mth.cos(angle) * 11);
			int y = cy + Math.round(Mth.sin(angle) * 11);
			float behind = (head - i + dots) % dots;
			float a = Math.max(0.12F, 1 - behind / 7F);
			g.fill(x - 1, y - 1, x + 1, y + 1, argb(mix(theme.accent, theme.accent2, i / (float) dots), a * alpha));
		}
	}

	/** Rings spreading out from a point, like a signal. */
	public static void pulse(GuiGraphicsExtractor g, int cx, int cy, float alpha, Theme theme) {
		float t = seconds();
		for (int ring = 0; ring < 3; ring++) {
			float phase = (t * 0.6F + ring / 3F) % 1F;
			float radius = 4 + phase * 22;
			float a = (1 - phase) * 0.8F * alpha;
			int dots = 10 + Math.round(radius * 1.6F);
			for (int i = 0; i < dots; i++) {
				float angle = i / (float) dots * Mth.TWO_PI;
				int x = cx + Math.round(Mth.cos(angle) * radius);
				int y = cy + Math.round(Mth.sin(angle) * radius);
				g.fill(x, y, x + 1, y + 1, argb(theme.accent, a));
			}
		}
		g.fill(cx - 2, cy - 2, cx + 2, cy + 2, argb(theme.accent, alpha));
		g.fill(cx - 1, cy - 1, cx + 1, cy + 1, argb(0xFFFFFF, 0.8F * alpha));
	}

	/** A row of little grass blocks that appear as the world loads, bobbing in a wave. */
	public static void blocks(GuiGraphicsExtractor g, int cx, int cy, float progress, float alpha) {
		float t = seconds();
		int count = 10;
		int size = 7;
		int gap = 4;
		int left = cx - (count * (size + gap) - gap) / 2;
		for (int i = 0; i < count; i++) {
			int x = left + i * (size + gap);
			boolean placed;
			float pop = 1;
			if (progress >= 0) {
				float need = (i + 1) / (float) count;
				placed = progress >= need - 1F / count;
				pop = Math.clamp((progress - (need - 1F / count)) * count, 0F, 1F);
			} else {
				// no progress known: blocks light up one after another
				float wave = (t * 4 - i) % (count + 4);
				placed = wave >= 0 && wave < 4;
			}
			int y = cy + Math.round(Mth.sin(t * 3 + i * 0.6F) * 1.5F);
			if (placed && pop > 0) {
				int top = y + Math.round((1 - pop) * 4);
				float a = alpha * (0.4F + 0.6F * pop);
				g.fill(x, top, x + size, top + size, argb(0x79553A, a));          // dirt
				g.fill(x, top, x + size, top + 2, argb(0x6DBE45, a));            // grass
				g.fill(x, top + 2, x + 1, top + 3, argb(0x6DBE45, a));
				g.fill(x + 4, top + 2, x + 5, top + 3, argb(0x6DBE45, a));
				g.fill(x + 2, top + 4, x + 3, top + 5, argb(0x5E412C, a));
			} else {
				g.fill(x, y, x + size, y + 1, argb(TRACK, alpha));
				g.fill(x, y + size - 1, x + size, y + size, argb(TRACK, alpha));
				g.fill(x, y, x + 1, y + size, argb(TRACK, alpha));
				g.fill(x + size - 1, y, x + size, y + size, argb(TRACK, alpha));
			}
		}
	}

	/** A tip near the bottom of the screen, changing every few seconds. */
	public static void tip(GuiGraphicsExtractor g, float alpha) {
		Minecraft mc = Minecraft.getInstance();
		long slot = System.currentTimeMillis() / 6000L;
		float inSlot = (System.currentTimeMillis() % 6000L) / 6000F;
		float fade = Math.min(1, Math.min(inSlot, 1 - inSlot) * 8);
		String text = TIPS.get((int) (slot % TIPS.size())).get();
		g.centeredText(mc.font, Component.literal(text), g.guiWidth() / 2, g.guiHeight() - 24, argb(TIP, fade * alpha));
	}

	// ---------------------------------------------------------------- whole screens

	/**
	 * Centre of a loading screen: animation, text and bar. A null text skips the text and tip
	 * (fonts aren't ready during the first load).
	 */
	public static void status(GuiGraphicsExtractor g, Theme theme, Component text, float progress, float alpha) {
		Minecraft mc = Minecraft.getInstance();
		int cx = g.guiWidth() / 2;
		int cy = g.guiHeight() / 2;
		switch (theme) {
			case WORLD -> blocks(g, cx, cy - 34, progress, alpha);
			case CONNECT -> pulse(g, cx, cy - 34, alpha, theme);
			default -> spinner(g, cx, cy - 34, alpha, theme);
		}
		if (text != null) {
			Component line = progress >= 0 ? text.copy().append(Component.literal("  " + Math.round(progress * 100) + "%").withColor(theme.accent)) : text;
			g.centeredText(mc.font, line, cx, cy - 12, argb(TEXT, alpha));
		}
		bar(g, cx, cy + 2, progress, alpha, theme);
		if (text != null && theme != Theme.RELOAD) {
			tip(g, alpha);
		}
	}
}
