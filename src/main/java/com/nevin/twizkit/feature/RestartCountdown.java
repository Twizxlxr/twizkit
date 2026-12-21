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
	private static final Pattern CLOCK = Pattern.compile("\\b(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\b");

	private static long endsAt;
	private static long totalMillis;
	private static boolean warned60;
	private static boolean warned10;

	private RestartCountdown() {
	}

	/**
	 * Seconds until the restart a message announces, or -1 if it isn't one. Understands "in 5 minutes",
	 * "1 minute and 30 seconds", "10s", "04:59" and "1:02:00", after a word like restart, reboot or shutdown.
	 */
	public static long parseSeconds(String text) {
		String lower = text.toLowerCase(Locale.ROOT);
		Matcher word = WORD.matcher(lower);
		if (!word.find()) {
			return -1;
		}
		String rest = lower.substring(word.start());
		long seconds = 0;
		Matcher clock = CLOCK.matcher(rest);
		boolean isClock = clock.find();
		// "at 4:00 AM" is a time of day, not a countdown
		if (isClock && (rest.substring(clock.end()).matches("^\\s*(am|pm)\\b.*") || rest.substring(0, clock.start()).matches(".*\\bat\\s*$"))) {
			return -1;
		}
		if (isClock) {
			long a = Long.parseLong(clock.group(1));
			long b = Long.parseLong(clock.group(2));
			seconds = clock.group(3) != null ? a * 3600 + b * 60 + Long.parseLong(clock.group(3)) : a * 60 + b;
		} else {
			Matcher time = TIME.matcher(rest);
			while (time.find()) {
				long amount = Long.parseLong(time.group(1));
				String unit = time.group(2);
				seconds += unit.startsWith("h") ? amount * 3600 : unit.startsWith("m") ? amount * 60 : amount;
			}
		}
		return seconds <= 0 || seconds > 6 * 3600 ? -1 : seconds;
	}

	/** Called for server chat messages, boss bars, titles and the action bar. */
	public static void onServerMessage(String text) {
		if (!ConfigManager.get().helpers.restartCountdown) {
			return;
		}
		long seconds = parseSeconds(text);
		if (seconds < 0) {
			return;
		}
		if (Math.abs(secondsLeft() - seconds) <= 1) {
			return; // the same countdown again (boss bars repeat it every tick)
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
		// boss bars are read once a second
		if (mc.level.getGameTime() % 20 == 0 && com.nevin.twizkit.hooks.Hooks.isOk("BossHealthOverlayAccessor")) {
			for (var bar : ((com.nevin.twizkit.mixin.BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).twizkit$events().values()) {
				onServerMessage(bar.getName().getString());
			}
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
