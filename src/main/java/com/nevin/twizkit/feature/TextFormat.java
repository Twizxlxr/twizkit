package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ModConfig;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;

/**
 * Turns text plus a colour/gradient and styles into the tag format the server reads, for example
 * {@code <bold><gradient:#00FFCC:#3D7BFF>Twizxlxr</gradient></bold>}, and builds a preview of it.
 */
public final class TextFormat {
	public record Preset(String name, List<Integer> colors) {
	}

	public static final List<Preset> PRESETS = List.of(
			new Preset("Aqua", List.of(0x00FFCC, 0x3D7BFF)),
			new Preset("Sunset", List.of(0xFF512F, 0xF9D423)),
			new Preset("Candy", List.of(0xFF6FD8, 0x8C52FF)),
			new Preset("Fire", List.of(0xFF0000, 0xFF8800, 0xFFEE00)),
			new Preset("Mint", List.of(0xA8FF78, 0x2BC0E4)),
			new Preset("Ocean", List.of(0x2E3192, 0x1BFFFF)),
			new Preset("Rose", List.of(0xF4C4F3, 0xFC67FA)),
			new Preset("Rainbow", List.of(0xFF0000, 0xFF8800, 0xFFEE00, 0x33DD33, 0x3399FF, 0x9933FF)));

	/** The 16 classic chat colours. */
	public static final int[] PALETTE = {
			0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
			0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

	public static final List<String> SYMBOLS = List.of(
			"★", "☆", "✦", "✧", "❤", "♥", "♦", "♣", "♠", "✿", "❀", "☘", "☀", "☁", "☂", "☃", "⚡", "☠",
			"⚔", "➤", "→", "←", "↑", "↓", "»", "«", "•", "✔", "✘", "♪", "♫", "∞", "☯", "♛", "⌛", "✎");

	private static final String SMALL_FROM = "abcdefghijklmnopqrstuvwxyz";
	private static final String SMALL_TO = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

	private TextFormat() {
	}

	public static String hex(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}

	/** Parses "#RRGGBB" or "RRGGBB"; -1 if it isn't a colour. */
	public static int parseHex(String text) {
		String s = text.trim();
		if (s.startsWith("#")) {
			s = s.substring(1);
		}
		if (s.length() != 6) {
			return -1;
		}
		try {
			return Integer.parseInt(s, 16);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** Turns letters into small capitals (ᴛᴡɪᴢᴋɪᴛ). */
	public static String smallCaps(String text) {
		StringBuilder out = new StringBuilder();
		for (char c : text.toCharArray()) {
			int i = SMALL_FROM.indexOf(Character.toLowerCase(c));
			out.append(i >= 0 ? SMALL_TO.charAt(i) : c);
		}
		return out.toString();
	}

	private static List<Integer> colors(ModConfig.FormatterSettings f) {
		return f.gradient && f.colors.size() >= 2 ? f.colors : List.of(f.solidColor);
	}

	/** The tags to type into chat. */
	public static String toTags(String text, ModConfig.FormatterSettings f) {
		if (text.isEmpty()) {
			return "";
		}
		StringBuilder open = new StringBuilder();
		StringBuilder close = new StringBuilder();
		String[][] styles = {{"bold", f.bold + ""}, {"italic", f.italic + ""}, {"underlined", f.underlined + ""},
				{"strikethrough", f.strikethrough + ""}, {"obfuscated", f.obfuscated + ""}};
		for (String[] style : styles) {
			if (Boolean.parseBoolean(style[1])) {
				open.append('<').append(style[0]).append('>');
				close.insert(0, "</" + style[0] + ">");
			}
		}
		List<Integer> colors = colors(f);
		if (colors.size() >= 2) {
			open.append("<gradient");
			for (int c : colors) {
				open.append(':').append(hex(c));
			}
			open.append('>');
			close.insert(0, "</gradient>");
		} else {
			open.append("<color:").append(hex(colors.getFirst())).append('>');
			close.insert(0, "</color>");
		}
		return open + text + close;
	}

	/** Colour at position t (0 to 1) along the stops. */
	public static int colorAt(List<Integer> stops, float t) {
		if (stops.size() == 1) {
			return stops.getFirst();
		}
		float scaled = Math.clamp(t, 0F, 1F) * (stops.size() - 1);
		int i = Math.min((int) scaled, stops.size() - 2);
		float local = scaled - i;
		int a = stops.get(i);
		int b = stops.get(i + 1);
		int r = Math.round(Mth.lerp(local, a >> 16 & 255, b >> 16 & 255));
		int g = Math.round(Mth.lerp(local, a >> 8 & 255, b >> 8 & 255));
		int bl = Math.round(Mth.lerp(local, a & 255, b & 255));
		return r << 16 | g << 8 | bl;
	}

	/** How it will look in chat. */
	public static Component preview(String text, ModConfig.FormatterSettings f) {
		Style base = Style.EMPTY.withBold(f.bold).withItalic(f.italic).withUnderlined(f.underlined)
				.withStrikethrough(f.strikethrough).withObfuscated(f.obfuscated);
		List<Integer> colors = colors(f);
		MutableComponent out = Component.empty();
		int[] points = text.codePoints().toArray();
		for (int i = 0; i < points.length; i++) {
			float t = points.length == 1 ? 0 : i / (float) (points.length - 1);
			out.append(Component.literal(new String(Character.toChars(points[i])))
					.withStyle(base.withColor(TextColor.fromRgb(colorAt(colors, t)))));
		}
		return out;
	}

	// ---- colour picker maths ----

	public static int hsvToRgb(float h, float s, float v) {
		float c = v * s;
		float x = c * (1 - Math.abs((h * 6) % 2 - 1));
		float m = v - c;
		float r;
		float g;
		float b;
		int sector = (int) (h * 6) % 6;
		switch (sector) {
			case 0 -> { r = c; g = x; b = 0; }
			case 1 -> { r = x; g = c; b = 0; }
			case 2 -> { r = 0; g = c; b = x; }
			case 3 -> { r = 0; g = x; b = c; }
			case 4 -> { r = x; g = 0; b = c; }
			default -> { r = c; g = 0; b = x; }
		}
		return Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
	}

	/** Hue, saturation and value, each 0 to 1. */
	public static float[] rgbToHsv(int rgb) {
		float r = (rgb >> 16 & 255) / 255F;
		float g = (rgb >> 8 & 255) / 255F;
		float b = (rgb & 255) / 255F;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h;
		if (d == 0) {
			h = 0;
		} else if (max == r) {
			h = ((g - b) / d % 6 + 6) % 6 / 6;
		} else if (max == g) {
			h = ((b - r) / d + 2) / 6;
		} else {
			h = ((r - g) / d + 4) / 6;
		}
		return new float[] {h, max == 0 ? 0 : d / max, max};
	}
}
