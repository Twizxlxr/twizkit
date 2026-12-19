package com.nevin.twizkit.feature;

import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Keeps the multiplayer server list up to date without pressing Refresh: offline servers are checked
 * again every few seconds, online ones less often, and a server coming back online is announced.
 */
public final class ServerStatusWatch {
	/** Last finished result for each server address, and when it arrived. */
	private static final Map<String, ServerData.State> settled = new HashMap<>();
	private static final Map<String, Long> settledAt = new HashMap<>();

	/** Name of the last server announced (for the test run). */
	public static String lastAnnounced;
	/** How many automatic re-checks were started (for the test run). */
	public static int rechecks;

	private ServerStatusWatch() {
	}

	private static boolean isSettled(ServerData.State state) {
		return state != ServerData.State.INITIAL && state != ServerData.State.PINGING;
	}

	public static void tick(List<ServerSelectionList.OnlineServerEntry> entries) {
		ModConfig.ServerListSettings config = ConfigManager.get().serverList;
		long now = System.currentTimeMillis();
		for (ServerSelectionList.OnlineServerEntry entry : entries) {
			ServerData server = entry.getServerData();
			ServerData.State state = server.state();
			if (!isSettled(state)) {
				continue;
			}
			ServerData.State before = settled.get(server.ip);
			if (before != state || !settledAt.containsKey(server.ip)) {
				settled.put(server.ip, state);
				settledAt.put(server.ip, now);
				if (before == ServerData.State.UNREACHABLE && state != ServerData.State.UNREACHABLE) {
					announce(server, config);
				}
			}
			if (config.autoRefresh) {
				int seconds = state == ServerData.State.UNREACHABLE ? config.offlineSeconds : config.onlineSeconds;
				if (now - settledAt.get(server.ip) >= seconds * 1000L) {
					// Vanilla pings it again on the next tick; the result is compared above.
					settledAt.remove(server.ip);
					rechecks++;
					server.setState(ServerData.State.INITIAL);
				}
			}
		}
	}

	private static void announce(ServerData server, ModConfig.ServerListSettings config) {
		lastAnnounced = server.name;
		com.nevin.twizkit.TwizKit.LOGGER.info("Server online: {}", server.name);
		if (!config.alert) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
				Component.literal("Server online").withStyle(ChatFormatting.GREEN), Component.literal(server.name));
		if (config.alertSound) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.5F, 1.0F));
		}
	}
}
