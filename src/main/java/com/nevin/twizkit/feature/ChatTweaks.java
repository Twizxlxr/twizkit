package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Chat timestamps, stacking repeated messages, search and copying. */
public final class ChatTweaks {
	private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
	/** The message as the server sent it, for each decorated chat line (used for copying and stacking). */
	private static final Map<Component, Component> ORIGINAL = Collections.synchronizedMap(new WeakHashMap<>());

	private static @Nullable String lastKey;
	private static @Nullable Component lastShown;
	private static int lastCount;
	/** Current search text, lower case; empty when not searching. */
	private static String query = "";

	private ChatTweaks() {
	}

	private static ModConfig.ChatSettings config() {
		return ConfigManager.get().chat;
	}

	public static String time() {
		return LocalTime.now().format(config().timestamps24h ? H24 : H12);
	}

	/** Called for every message added to chat: stacks repeats and adds the time. */
	public static Component decorate(Component contents, ChatAccess chat) {
		ModConfig.ChatSettings config = config();
		String key = contents.getString();
		int count = 1;
		var messages = chat.twizkit$messages();
		if (config.stackRepeats && key.equals(lastKey) && lastShown != null && !messages.isEmpty() && messages.getFirst().content() == lastShown) {
			count = lastCount + 1;
			messages.removeFirst();
			chat.twizkit$refresh();
		}
		Component shown = contents;
		if (count > 1) {
			shown = Component.empty().append(contents).append(Component.literal(" (x" + count + ")").withStyle(ChatFormatting.GRAY));
		}
		if (config.timestamps) {
			shown = Component.empty().append(Component.literal("[" + time() + "] ").withStyle(ChatFormatting.DARK_GRAY)).append(shown);
		}
		if (shown != contents) {
			ORIGINAL.put(shown, contents);
		}
		lastKey = key;
		lastCount = count;
		lastShown = shown;
		return shown;
	}

	/** The message without TwizKit's time and (xN), as the server sent it. */
	public static Component original(GuiMessage message) {
		return ORIGINAL.getOrDefault(message.content(), message.content());
	}

	// ---- search ----

	public static String query() {
		return query;
	}

	public static void setQuery(String text) {
		String lower = text.trim().toLowerCase(Locale.ROOT);
		if (!lower.equals(query)) {
			query = lower;
			if (Minecraft.getInstance().gui.hud.getChat() instanceof ChatAccess chat) {
				chat.twizkit$refresh();
			}
		}
	}

	public static boolean matches(GuiMessage message) {
		return query.isEmpty() || original(message).getString().toLowerCase(Locale.ROOT).contains(query);
	}
}
