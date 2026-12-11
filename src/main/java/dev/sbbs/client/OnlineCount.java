// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sbbs.SBBS;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

/**
 * How many players are online with the mod, for the options screen.
 *
 * <p>While on Hypixel, every two minutes and when the options screen is opened, sends
 * this mod's own server (see {@code server/worker.js}) a random identifier and the mod's
 * version: no name, no account. The identifier is made once and kept in
 * {@code config/sbbs-id.txt}, so that closing the game, updating the mod and coming back
 * counts one player, not two. Leaving Hypixel or closing the game says so at once. Does
 * nothing with the option off.
 */
public final class OnlineCount {

	private static final long BEAT_MILLIS = 2 * 60 * 1000;
	/** Away this long is gone: changing server loses the connection for a moment. */
	private static final long GONE_MILLIS = 10 * 1000;
	/** How long closing the game may wait for the server to hear of it. */
	private static final long GOODBYE_MILLIS = 2000;
	/** Opening the screen again and again asks no more often than this. */
	private static final long REOPEN_MILLIS = 10 * 1000;
	private static String id;

	private static long sentAt;
	/** Whether the server was told we are here and not since that we left. */
	private static boolean counted;
	private static long awaySince;
	private static volatile int online;
	private static volatile long heardAt;

	private OnlineCount() {
	}

	/** Players online with the mod, or 0 when it is not known. */
	public static int online() {
		return System.currentTimeMillis() - heardAt > 2 * BEAT_MILLIS ? 0 : online;
	}

	/** Whether this game is one of those the server counts. */
	static boolean countsMe() {
		return counted && online() > 0;
	}

	public static void tick() {
		if (counted) watchForLeaving();
		beat(BEAT_MILLIS);
	}

	private static void watchForLeaving() {
		if (!ConfigManager.get().display.onlineCount) {
			leave();
		} else if (onHypixel()) {
			awaySince = 0;
		} else if (awaySince == 0) {
			awaySince = System.currentTimeMillis();
		} else if (System.currentTimeMillis() - awaySince > GONE_MILLIS) {
			leave();
		}
	}

	private static void leave() {
		counted = false;
		awaySince = 0;
		// Coming back is told at once.
		sentAt = 0;
		heardAt = 0;
		String mine = id();
		ModServer.run(() -> sayGoodbye(mine));
	}

	/** The game is closing. */
	public static void stop() {
		if (!counted) return;
		counted = false;
		String mine = id();
		ModServer.runAndWait(() -> sayGoodbye(mine), GOODBYE_MILLIS);
	}

	private static void sayGoodbye(String mine) {
		try {
			ModServer.post("/leave", mine);
		} catch (Exception failed) {
			// The server forgets by itself after a few minutes.
			SBBS.LOGGER.debug("Leaving the online count failed: {}", failed.toString());
		}
	}

	static boolean onHypixel() {
		Minecraft client = Minecraft.getInstance();
		ServerData server = client.getCurrentServer();
		return client.player != null && server != null
			&& server.ip.toLowerCase(Locale.ROOT).contains("hypixel.net");
	}

	/** The options screen has just been opened: ask for a fresh number. */
	public static void refresh() {
		beat(REOPEN_MILLIS);
	}

	/** Says we are here and takes the count, unless that was done less than {@code since} ago. */
	private static void beat(long since) {
		if (!ConfigManager.get().display.onlineCount) return;
		long now = System.currentTimeMillis();
		if (now - sentAt < since) return;

		if (!onHypixel()) return;
		sentAt = now;
		counted = true;

		JsonObject said = new JsonObject();
		said.addProperty("id", id());
		said.addProperty("version", version());
		String body = said.toString();
		ModServer.run(() -> send(body));
	}

	private static void send(String body) {
		try {
			String answer = ModServer.post("/ping", body);
			online = JsonParser.parseString(answer).getAsJsonObject().get("online").getAsInt();
			heardAt = System.currentTimeMillis();
		} catch (Exception failed) {
			// A counter is not worth a message.
			SBBS.LOGGER.debug("Online count failed: {}", failed.toString());
		}
	}

	/** This installation's random identifier, made the first time it is needed. */
	private static String id() {
		if (id != null) return id;
		Path file = FabricLoader.getInstance().getConfigDir().resolve("sbbs-id.txt");
		try {
			if (Files.exists(file)) id = UUID.fromString(Files.readString(file).trim()).toString();
		} catch (IOException | IllegalArgumentException unreadable) {
			SBBS.LOGGER.warn("Making a new counter identifier: {}", unreadable.toString());
		}
		if (id == null) {
			id = UUID.randomUUID().toString();
			try {
				Files.writeString(file, id);
			} catch (IOException unwritable) {
				// Then it only lasts until the game is closed.
				SBBS.LOGGER.warn("Could not keep the counter identifier: {}", unwritable.toString());
			}
		}
		return id;
	}

	static String version() {
		return FabricLoader.getInstance().getModContainer("neuunofficial")
			.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
	}
}
