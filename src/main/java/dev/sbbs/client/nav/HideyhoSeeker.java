// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import com.mojang.authlib.properties.Property;
import dev.sbbs.client.Chat;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.Visibility;
import dev.sbbs.data.SafariGraph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Follows Hideyho's game of hide and seek: once he says not to peek, the player is led
 * round the places he is known to hide until one of them has him in it.
 *
 * <p>The idea, the hiding places and the chat lines come from SkyHanni's Hideyho Finder.
 */
public final class HideyhoSeeker {

	private static final String TAG = "hideyho";
	private static final String LABEL = "Hideyho spot";
	private static final int COLOUR = 0xFFFF55FF;
	/** The skin Hideyho wears, as the end of its texture address. */
	private static final String SKIN = "3504f1f2327a5110e643bb8667082512815fa434a29ed37f4ca83bb16d2db533";
	/** He needs a moment to move after saying so. */
	private static final int HIDE_TICKS = 40;
	private static final double SPOTTED_RANGE = 20;

	private static Vec3 foundAt;
	private static int countdown;
	private static boolean seeking;
	private static int ticks;

	private HideyhoSeeker() {
	}

	public static void onChatMessage(String line) {
		if (!ConfigManager.get().navigation.hideyhoFinder) return;

		if (line.startsWith("[MOB] Hideyho: Hehe, you found me!")) {
			Entity near = visibleHideyho(10);
			Minecraft client = Minecraft.getInstance();
			foundAt = near != null ? near.position() : client.player == null ? null : client.player.position();
		} else if (line.startsWith("[MOB] Hideyho: No peeking!")) {
			countdown = HIDE_TICKS;
		} else if (line.startsWith("[MOB] Hideyho: Aah! You found me!") || line.contains("finding Hideyho")) {
			stop();
		}
	}

	/** Leads round every hiding place, skipping the one he has just left. */
	public static void seek() {
		List<SafariGraph.Node> places = new ArrayList<>(SafariGraph.tagged(TAG));
		if (foundAt != null) {
			Vec3 from = foundAt;
			places.stream()
				.min((a, b) -> Double.compare(a.distanceTo(from.x, from.y, from.z),
					b.distanceTo(from.x, from.y, from.z)))
				.ifPresent(places::remove);
		}
		seeking = true;
		Navigator.start(LABEL, COLOUR, places);
	}

	public static void tick() {
		if (countdown > 0 && --countdown == 0) {
			Chat.say("§dHideyho is hiding. §7Follow the line, §fJ §7skips a spot.");
			seek();
		}
		if (!seeking) return;
		if (!LABEL.equals(Navigator.label())) {
			// Every spot walked, or the player went somewhere else.
			seeking = false;
			return;
		}
		if (ticks++ % 5 == 0 && visibleHideyho(SPOTTED_RANGE) != null) {
			Chat.say("§d§lThere he is!");
			stop();
		}
	}

	public static void reset() {
		countdown = 0;
		foundAt = null;
		stop();
	}

	private static void stop() {
		countdown = 0;
		if (seeking && LABEL.equals(Navigator.label())) Navigator.stop();
		seeking = false;
	}

	/** A Hideyho the player can actually see, never one behind a wall. */
	private static Entity visibleHideyho(double range) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) return null;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof RemotePlayer player)) continue;
			if (player.distanceTo(client.player) > range) continue;
			if (wearsHideyhoSkin(player) && Visibility.canSee(player)) return player;
		}
		return null;
	}

	private static boolean wearsHideyhoSkin(RemotePlayer player) {
		for (Property property : player.getGameProfile().properties().get("textures")) {
			try {
				String json = new String(Base64.getDecoder().decode(property.value()), StandardCharsets.UTF_8);
				if (json.contains(SKIN)) return true;
			} catch (IllegalArgumentException notATexture) {
				return false;
			}
		}
		return false;
	}
}
