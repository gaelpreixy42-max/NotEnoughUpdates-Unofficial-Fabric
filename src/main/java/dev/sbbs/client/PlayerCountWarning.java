// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A warning on arriving in the Safari with fewer than four players in the tab list: the
 * full-screen call and a line in chat. Checked once per server, as soon as the tab list
 * has said the same count for a few ticks, which is long enough to be past the burst of
 * entries that fills it at the start.
 */
public final class PlayerCountWarning {

	private static final Logger LOGGER = LoggerFactory.getLogger("sbbs");

	private static final int FULL = 4;
	/** Ticks a count must hold for before it is believed. */
	private static final int STABLE_TICKS = 5;
	/** A tab list still unreadable after this long is given up on rather than guessed at. */
	private static final long GIVE_UP_MILLIS = 10_000;
	private static final int RED = 0xFF5555;

	/** SkyBlock's heading over the player column. */
	private static final Pattern HEADING = Pattern.compile("^(?:Players|Party) \\((\\d+)\\)$");
	/** Without a heading, a player row is a SkyBlock level and then the name. */
	private static final Pattern ROW = Pattern.compile("^\\[\\d+] (\\w{3,16})\\b.*");

	private static long arrivedAt;
	private static boolean checked;
	private static int lastCount;
	private static int stableTicks;
	private static boolean second;

	private PlayerCountWarning() {
	}

	/** A new server: the next arrival is checked again. */
	public static void reset() {
		arrivedAt = 0;
		checked = false;
		lastCount = 0;
		stableTicks = 0;
	}

	public static void tick() {
		if (checked || Minecraft.getInstance().player == null) return;
		// The entry banner alone shows up while still at the entrance, so it does not count.
		if (!SafariLocation.inside() || SafariLocation.source() == SafariLocation.Source.CHAT) return;

		long now = System.currentTimeMillis();
		if (arrivedAt == 0) arrivedAt = now;

		List<String> entries = SafariLocation.tabListEntries();
		int players = count(entries);
		if (players == 0) {
			lastCount = 0;
			stableTicks = 0;
			if (now - arrivedAt >= GIVE_UP_MILLIS) checked = true;
			return;
		}
		if (players != lastCount) {
			lastCount = players;
			stableTicks = 0;
			return;
		}
		if (++stableTicks < STABLE_TICKS) return;

		checked = true;
		// Left in the log so a wrong count can be traced to what the tab actually said.
		LOGGER.info("Safari player count: {} from tab list {}", players, entries);

		if (players >= FULL || !ConfigManager.get().alerts.playerCountWarning) return;
		FullScreenAlert.show("WARNING!", "Only " + players + "/" + FULL + " players",
			"in the tab list", RED);
		String text = "Warning! " + players + "/" + FULL + " players!";
		if (ModUsers.inParty()) {
			// Said to the party, where the missing player is looked for. Another copy of
			// the mod in it may have said it already, and Hypixel refuses the same line
			// twice running, so the end of it alternates.
			if (!ModUsers.warnedRecently()) {
				second = !second;
				ChatQueue.enqueue("pc " + text + (second ? "" : " "), true);
			}
		} else {
			Chat.say(text);
		}
	}

	/** Players the tab list shows, or {@code 0} if it cannot be read. */
	static int count(List<String> entries) {
		for (String entry : entries) {
			Matcher heading = HEADING.matcher(entry);
			if (heading.matches()) return Integer.parseInt(heading.group(1));
		}
		Set<String> names = new HashSet<>();
		for (String entry : entries) {
			Matcher row = ROW.matcher(entry);
			if (row.matches()) names.add(row.group(1));
		}
		return names.size();
	}
}
