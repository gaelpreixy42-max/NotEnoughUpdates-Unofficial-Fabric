// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import net.minecraft.client.Minecraft;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Who is in this player's party, as far as the game's own messages say: someone joined,
 * someone left, the party was disbanded, or the list they printed with {@code /p list}.
 * Only a count for the party finder to work out the seats left; nothing is ever sent from it.
 *
 * <p>It starts knowing nothing, so a party that was already on when the game started is
 * only known after a {@code /p list}.
 */
public final class PartyRoster {

	/** A party in the Safari is at most this many players. */
	static final int MAX = 4;

	private static final String RANK = "(?:\\[[^\\]]+\\] )?";
	private static final Pattern JOINED = Pattern.compile("^" + RANK + "(\\w{3,16}) joined the party\\.$");
	private static final Pattern LEFT = Pattern.compile("^" + RANK + "(\\w{3,16}) has left the party\\.$");
	private static final Pattern REMOVED = Pattern.compile("^" + RANK + "(\\w{3,16}) has been removed from the party\\.$");
	private static final Pattern WITH = Pattern.compile("^You'll be partying with: (.+)$");
	private static final Pattern YOU_JOINED = Pattern.compile("^You have joined " + RANK + "(\\w{3,16})'s party!$");
	private static final Pattern LIST_HEADER = Pattern.compile("^Party Members \\(\\d+\\)$");
	private static final Pattern LIST_LINE = Pattern.compile("^Party (?:Leader|Moderators|Members): (.+)$");
	private static final Pattern TRANSFERRED = Pattern.compile("^The party was transferred to " + RANK + "(\\w{3,16}) by .*$");
	private static final Pattern NAME = Pattern.compile(RANK + "(\\w{3,16})");

	private static final Set<String> others = new LinkedHashSet<>();

	private PartyRoster() {
	}

	/** Players in the party, this one included. */
	static int size() {
		return 1 + others.size();
	}

	static int free() {
		return Math.max(0, MAX - size());
	}

	/** Someone says the party has {@code n} players: believe it if more are known than here. */
	static void hint(int n) {
		for (int i = 1; size() < n && i < 10; i++) others.add("?" + i);
	}

	static boolean has(String name) {
		return others.stream().anyMatch(name::equalsIgnoreCase);
	}

	private static String self() {
		Minecraft client = Minecraft.getInstance();
		return client.player == null ? "" : client.player.getScoreboardName();
	}

	private static void add(String name) {
		if (name.equalsIgnoreCase(self()) || has(name)) return;
		// A placeholder from someone's "2/4" stands for the player who has now been named.
		others.stream().filter((o) -> o.startsWith("?")).findFirst().ifPresent(others::remove);
		others.add(name);
	}

	/** Reads names out of {@code [VIP] Name ● [MVP+] Other ●}. */
	private static void addAll(String text) {
		for (String piece : text.split("[,●]")) {
			Matcher name = NAME.matcher(piece.strip());
			if (name.matches()) add(name.group(1));
		}
	}

	public static void onLine(String line) {
		Matcher m;
		if ((m = JOINED.matcher(line)).matches()) {
			add(m.group(1));
		} else if ((m = LEFT.matcher(line)).matches() || (m = REMOVED.matcher(line)).matches()) {
			String gone = m.group(1);
			others.removeIf(gone::equalsIgnoreCase);
			if (gone.equalsIgnoreCase(self())) others.clear();
		} else if (line.equals("You left the party.") || line.startsWith("You have been kicked from the party")
			|| line.contains("disbanded") && !line.contains("invites expired")) {
			// The party is over for this player. If they were its leader, so is the listing.
			others.clear();
			PartyBoard.onPartyEnded();
		} else if (line.startsWith("You are not in a party")) {
			others.clear();
		} else if ((m = TRANSFERRED.matcher(line)).matches()) {
			// Leadership went to somebody else: the party is theirs to list.
			if (!m.group(1).equalsIgnoreCase(self())) PartyBoard.onPartyEnded();
		} else if ((m = YOU_JOINED.matcher(line)).matches()) {
			others.clear();
			add(m.group(1));
		} else if ((m = WITH.matcher(line)).matches()) {
			addAll(m.group(1));
		} else if (LIST_HEADER.matcher(line).matches()) {
			others.clear();
		} else if ((m = LIST_LINE.matcher(line)).matches()) {
			addAll(m.group(1));
		}
	}
}
