package com.nevin.twizkit.feature;

import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import com.nevin.twizkit.config.ModConfig;
import com.nevin.twizkit.hooks.Hooks;
import com.nevin.twizkit.mixin.OnlineServerEntryInvoker;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.sounds.SoundEvents;

/**
 * Keeps the multiplayer server list up to date without pressing Refresh. Servers are pinged again
 * quietly in the background: the list keeps showing the last result (no "Pinging..." flicker) and
 * updates the moment the answer comes in. A server coming back online is announced.
 */
public final class ServerStatusWatch {
	private static final Component CANT_CONNECT = Component.translatable("multiplayer.status.cannot_connect").withColor(0xFFFF0000);
	/** A ping that hasn't answered after this long counts as the server being down. */
	private static final long TIMEOUT_MS = 8000;
	private static final ExecutorService PINGS = Executors.newFixedThreadPool(2, runnable -> {
		Thread thread = new Thread(runnable, "TwizKit server status");
		thread.setDaemon(true);
		return thread;
	});

	/** Last result seen for each server address. */
	private static final Map<String, ServerData.State> settled = new HashMap<>();
	/** When the last quiet ping for each address started. */
	private static final Map<String, Long> lastPing = new HashMap<>();
	/** Quiet pings still waiting for an answer, by address. */
	private static final Map<String, Long> inFlight = new ConcurrentHashMap<>();

	/** Name of the last server announced (for the test run). */
	public static String lastAnnounced;
	/** How many quiet re-checks were started (for the test run). */
	public static int rechecks;

	private ServerStatusWatch() {
	}

	private static boolean isSettled(ServerData.State state) {
		return state != ServerData.State.INITIAL && state != ServerData.State.PINGING;
	}

	public static void tick(ServerStatusPinger pinger, List<ServerSelectionList.OnlineServerEntry> entries) {
		ModConfig.ServerListSettings config = ConfigManager.get().serverList;
		long now = System.currentTimeMillis();
		for (ServerSelectionList.OnlineServerEntry entry : entries) {
			ServerData server = entry.getServerData();
			ServerData.State state = server.state();
			if (!isSettled(state)) {
				continue; // vanilla's own first ping is still running
			}
			Long started = inFlight.get(server.ip);
			if (started != null && now - started > TIMEOUT_MS) {
				// no answer: the server is down (or restarting and not answering yet)
				inFlight.remove(server.ip);
				if (state != ServerData.State.UNREACHABLE) {
					server.setState(ServerData.State.UNREACHABLE);
					server.motd = CANT_CONNECT;
					server.status = Component.empty();
					refresh(entry);
					state = ServerData.State.UNREACHABLE;
				}
			}
			ServerData.State before = settled.put(server.ip, state);
			if (before == ServerData.State.UNREACHABLE && state != ServerData.State.UNREACHABLE) {
				announce(server, config);
			}
			if (config.autoRefresh && !inFlight.containsKey(server.ip)) {
				int seconds = state == ServerData.State.UNREACHABLE ? config.offlineCheckSeconds : config.onlineCheckSeconds;
				Long last = lastPing.get(server.ip);
				if (last == null) {
					lastPing.put(server.ip, now); // vanilla just pinged it
				} else if (now - last >= seconds * 1000L) {
					lastPing.put(server.ip, now);
					quietPing(pinger, entry, server, now);
				}
			}
		}
	}

	private static void refresh(ServerSelectionList.OnlineServerEntry entry) {
		if (Hooks.isOk("OnlineServerEntryInvoker")) {
			((OnlineServerEntryInvoker) entry).twizkit$refreshStatus();
		}
	}

	private static void quietPing(ServerStatusPinger pinger, ServerSelectionList.OnlineServerEntry entry, ServerData server, long now) {
		Minecraft mc = Minecraft.getInstance();
		inFlight.put(server.ip, now);
		rechecks++;
		Component oldMotd = server.motd;
		var oldPlayers = server.playerList;
		PINGS.submit(() -> {
			try {
				pinger.pingServer(server, () -> {
				}, () -> {
					server.setState(server.protocol == SharedConstants.getCurrentVersion().protocolVersion()
							? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE);
					inFlight.remove(server.ip);
					mc.execute(() -> refresh(entry));
				}, EventLoopGroupHolder.remote(mc.options.useNativeTransport()));
				// The pinger writes "Pinging..." straight away; keep showing the last result until the answer arrives.
				if (server.motd != null && server.motd.getContents() instanceof TranslatableContents t && t.getKey().equals("multiplayer.status.pinging")) {
					server.motd = oldMotd;
				}
				if (server.playerList != null && server.playerList.isEmpty() && oldPlayers != null) {
					server.playerList = oldPlayers;
				}
			} catch (Exception e) {
				inFlight.remove(server.ip);
				mc.execute(() -> {
					if (server.state() != ServerData.State.UNREACHABLE) {
						server.setState(ServerData.State.UNREACHABLE);
						server.motd = CANT_CONNECT;
						server.status = Component.empty();
						refresh(entry);
					}
				});
			}
		});
	}

	private static void announce(ServerData server, ModConfig.ServerListSettings config) {
		lastAnnounced = server.name;
		TwizKit.LOGGER.info("Server online: {}", server.name);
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
