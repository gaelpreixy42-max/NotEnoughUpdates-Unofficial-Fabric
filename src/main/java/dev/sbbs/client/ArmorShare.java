// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.sbbs.SBBS;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Lets party members who both turned it on see each other's cosmetic armor, through the
 * mod's own server: Hypixel carries nothing but chat between players.
 *
 * <p>Only in the Safari, in a party, and only when someone there is known to run the mod.
 * What is sent is what the armor looks like (see {@link ArmorCosmetic}) under the
 * player's identifier, signed in as that player (see {@link ModServer}).
 */
public final class ArmorShare {

	private static final long CHECK_MILLIS = 1000;
	/** Asked again this often while someone there has shown nothing yet. */
	private static final long MISSING_MILLIS = 30_000;
	private static final long FETCH_MILLIS = 5 * 60 * 1000;
	/** The server forgets after fifteen minutes. */
	private static final long REPOST_MILLIS = 5 * 60 * 1000;
	private static final long BACKOFF_MILLIS = 2 * 60 * 1000;
	private static final int MOST_PLAYERS = 8;

	/** What others share, by player. Touched on the game's thread only. */
	private static final Map<UUID, ArmorCosmetic.Track[]> others = new HashMap<>();

	private static long checkedAt;
	private static long fetchedAt;
	private static volatile boolean busy;
	private static volatile long notBefore;
	/** What the server was last given, or null if it holds nothing of ours. */
	private static volatile String posted;
	private static volatile long postedAt;

	private ArmorShare() {
	}

	/** What {@code player} shares, or null. */
	static ArmorCosmetic.Track[] of(UUID player) {
		return others.get(player);
	}

	/** A new world: everyone is asked about afresh. */
	static void reset() {
		others.clear();
		fetchedAt = 0;
	}

	public static void tick() {
		long now = System.currentTimeMillis();
		if (busy || now - checkedAt < CHECK_MILLIS || now < notBefore) return;
		checkedAt = now;
		Minecraft client = Minecraft.getInstance();

		if (!ConfigManager.get().cosmetic.shareArmor) {
			others.clear();
			// Turned off: take back what was given.
			if (posted != null) {
				run(client, () -> {
					ModServer.signedPost(client, "/armor", "");
					posted = null;
				});
			}
			return;
		}

		ServerData server = client.getCurrentServer();
		if (client.player == null || client.level == null || server == null
			|| !server.ip.toLowerCase(Locale.ROOT).contains("hypixel.net")
			|| !SafariLocation.inside() || !ModUsers.inParty()) return;

		List<UUID> party = new ArrayList<>();
		boolean missing = false;
		for (Player player : client.level.players()) {
			if (player == client.player || !ModUsers.isUser(player.getScoreboardName())) continue;
			if (party.size() == MOST_PLAYERS) break;
			party.add(player.getUUID());
			missing |= !others.containsKey(player.getUUID());
		}
		// Nobody to share with: nothing is sent at all.
		if (party.isEmpty()) return;

		DynamicOps<JsonElement> ops = client.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		String mine = ArmorCosmetic.export(ops);
		boolean give = mine != null && (!mine.equals(posted) || now - postedAt > REPOST_MILLIS);
		boolean ask = now - fetchedAt > (missing ? MISSING_MILLIS : FETCH_MILLIS);
		if (!give && !ask) return;
		if (ask) fetchedAt = now;

		run(client, () -> {
			if (give) {
				ModServer.signedPost(client, "/armor", mine);
				posted = mine;
				postedAt = System.currentTimeMillis();
			}
			if (ask) {
				JsonObject request = new JsonObject();
				JsonArray wanted = new JsonArray();
				party.forEach(player -> wanted.add(ModServer.plain(player)));
				request.add("players", wanted);
				String answer = ModServer.signedPost(client, "/armor/get", request.toString());
				client.execute(() -> take(client, answer));
			}
		});
	}

	private static void take(Minecraft client, String answer) {
		if (client.level == null || !ConfigManager.get().cosmetic.shareArmor) return;
		DynamicOps<JsonElement> ops = client.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		try {
			for (JsonElement element : JsonParser.parseString(answer).getAsJsonObject().getAsJsonArray("players")) {
				JsonObject player = element.getAsJsonObject();
				others.put(ModServer.uuid(player.get("uuid").getAsString()),
					ArmorCosmetic.read(player.getAsJsonObject("armor"), ops));
			}
		} catch (RuntimeException broken) {
			SBBS.LOGGER.debug("Unreadable shared armor: {}", broken.toString());
		}
	}

	private interface Job {
		void run() throws Exception;
	}

	private static void run(Minecraft client, Job job) {
		busy = true;
		ModServer.run(() -> {
			try {
				job.run();
			} catch (Exception failed) {
				// A cosmetic is not worth a message; try again later.
				SBBS.LOGGER.warn("Armor sharing failed: {}", failed.getMessage());
				notBefore = System.currentTimeMillis() + BACKOFF_MILLIS;
				fetchedAt = 0;
			} finally {
				busy = false;
			}
		});
	}
}
