package com.nevin.twizkit.feature;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Spots server restart warnings in chat ("Restarting in 10 minutes", "Server reboot in 30s") and counts down,
 * so a restart never catches you mid-flight or mid-trade.
 */
public final class RestartCountdown {
	private static final Pattern WORD = Pattern.compile("\\b(restart(?:ing|s)?|reboot(?:ing|s)?|shut ?down|shutting down|going down)\\b");
	private static final Pattern TIME = Pattern.compile("(\\d+)\\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\\b");

	private static long endsAt;
	private static long totalMillis;
	private static boolean warned60;
	private static boolean warned10;

	private RestartCountdown() {
	}

	/** Called for every server (non-player) chat message. */
	public static void onServerMessage(String text) {
		if (!ConfigManager.get().helpers.restartCountdown) {
			return;
		}
		String lower = text.toLowerCase(Locale.ROOT);
		if (!WORD.matcher(lower).find()) {
			return;
		}
		Matcher time = TIME.matcher(lower);
		if (!time.find()) {
			return;
		}
		long amount = Long.parseLong(time.group(1));
		String unit = time.group(2);
		long seconds = unit.startsWith("h") ? amount * 3600 : unit.startsWith("m") ? amount * 60 : amount;
		if (seconds <= 0 || seconds > 6 * 3600) {
			return;
		}
		long now = System.currentTimeMillis();
		boolean fresh = endsAt < now;
		endsAt = now + seconds * 1000;
		if (fresh || seconds * 1000 > totalMillis) {
			totalMillis = seconds * 1000;
		}
		warned60 = seconds <= 60;
		warned10 = seconds <= 10;
		TwizKit.LOGGER.info("Server restart in {}s", seconds);
		AwayAlerts.alert("Server restart", "The server restarts in " + format(seconds) + ".");
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			endsAt = 0;
			return;
		}
		long left = secondsLeft();
		if (left <= 0) {
			return;
		}
		if (left <= 60 && !warned60) {
			warned60 = true;
			ding(mc);
			AwayAlerts.alert("Server restart", "The server restarts in 1 minute.");
		}
		if (left <= 10 && !warned10) {
			warned10 = true;
			ding(mc);
		}
	}

	private static void ding(Minecraft mc) {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.2F, 1.0F));
	}

	public static boolean active() {
		return secondsLeft() > 0;
	}

	public static long secondsLeft() {
		return Math.max(0, (endsAt - System.currentTimeMillis() + 999) / 1000);
	}

	/** How much of the countdown is left, 1 at the start and 0 at the restart. */
	public static float fraction() {
		return totalMillis <= 0 ? 0 : Math.clamp((endsAt - System.currentTimeMillis()) / (float) totalMillis, 0F, 1F);
	}

	public static String format(long seconds) {
		if (seconds >= 3600) {
			return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60);
		}
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}
}
