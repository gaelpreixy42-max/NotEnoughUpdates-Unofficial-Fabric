// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import net.minecraft.client.Minecraft;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Who else is running this mod, so that {@code [SBBS]} can be shown next to their name
 * inside the Safari.
 *
 * <p>Hypixel carries nothing but chat between players, so the mod says so there. On
 * arriving in the Safari, in a party, it sends one short line to the party; every line
 * this mod sends starts with its tag, and a party line from someone that starts with the
 * tag marks them as a user. That covers the mod's other party messages as well, so
 * someone who has said anything through it is known without the greeting.
 *
 * <p>Anyone can type the tag, which costs nothing worse than a decoration on their name.
 */
public final class ModUsers {

	/** A party line that starts with the tag: {@code Party > [MVP+] Name: [SBBS] ...}. */
	private static final Pattern TAGGED = Pattern.compile(
		"^Party > (?:\\[[^]]+] )?(?:[^\\w\\[\\s]+ )?(\\w{3,16}): " + Pattern.quote(Chat.TAG) + ".*");

	private static final long DELAY_MILLIS = 2000;

	private static final Set<String> users = ConcurrentHashMap.newKeySet();

	private static boolean inParty;
	private static long lastWarning;
	private static boolean greeted;
	private static long arrivedAt;
	/** Hypixel refuses the same line twice running, so the greeting alternates. */
	private static boolean second;

	private ModUsers() {
	}

	/** Whether {@code name} is known to run the mod. */
	public static boolean isUser(String name) {
		return users.contains(name);
	}

	/** Names of the others known to run the mod. */
	public static Set<String> users() {
		return users;
	}

	/** Whether a party is thought to be on; see {@link #trackParty}. */
	public static boolean inParty() {
		return inParty;
	}

	/** Whether the party has just been warned of missing players, by this mod. */
	public static boolean warnedRecently() {
		return System.currentTimeMillis() - lastWarning < 10_000;
	}

	/** Whether the tag should be shown on other users, here and now. */
	public static boolean showing() {
		SbbsConfig.PartyConfig party = ConfigManager.get().party;
		return party.tagModUsers && (party.tagOutsideSafari || SafariLocation.inside());
	}

	/** Fed every chat line a player said, before anything filters them out. */
	public static void onChatMessage(String line) {
		java.util.regex.Matcher tagged = TAGGED.matcher(line);
		if (tagged.matches()) {
			users.add(tagged.group(1));
			if (line.contains(Chat.TAG + "Warning!")) lastWarning = System.currentTimeMillis();
		}
		trackParty(line);
	}

	/**
	 * Whether a party is on, from the messages that say so. Only a guess: a party line in
	 * a chat that is not a party's would not be sent, and Hypixel answers a party line
	 * from someone with no party by saying so, which costs nothing.
	 */
	private static void trackParty(String line) {
		if (line.startsWith("Party > ") || line.contains("joined the party")
			|| line.startsWith("You have joined") && line.contains("party")
			|| line.startsWith("You'll be partying with")) {
			inParty = true;
		} else if (line.equals("You left the party.") || line.contains("disbanded")
			&& line.contains("party") || line.startsWith("You are not in a party")
			|| line.startsWith("You have been kicked from the party")) {
			inParty = false;
		}
	}

	/** A new server: the next arrival gets a greeting again. */
	public static void reset() {
		greeted = false;
		arrivedAt = 0;
	}

	public static void tick() {
		if (greeted || !ConfigManager.get().party.tagModUsers) return;
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !SafariLocation.inside()
			|| SafariLocation.source() == SafariLocation.Source.CHAT) return;

		long now = System.currentTimeMillis();
		if (arrivedAt == 0) arrivedAt = now;
		if (now - arrivedAt < DELAY_MILLIS) return;

		greeted = true;
		if (!inParty) return;
		second = !second;
		ChatQueue.enqueue("pc is using SkyBlock Better Safari" + (second ? "" : "!"), true);
	}
}
