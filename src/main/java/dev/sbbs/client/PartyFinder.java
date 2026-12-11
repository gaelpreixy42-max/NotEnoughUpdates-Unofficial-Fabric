// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Picks Safari party adverts out of the lobby's chat and offers to signal their author.
 *
 * <p>Only the lobby you are in can be heard: Hypixel does not send a client the chat of
 * any other. "Joining" is the usual way of putting your hand up: invite them, which they
 * see. The click sends that one command and nothing else; leaving is left to you.
 *
 * <p>Nothing is sent without a click.
 */
public final class PartyFinder {

	/** A line a player said in open chat: optional level, emblem, rank, then the name. */
	private static final Pattern SAID = Pattern.compile(
		"^(?:\\[\\d+] )?(?:[^\\w\\[\\]\\s]+ )?(?:\\[(?!NPC]|MOB])[A-Z+]+] )?(\\w{3,16})(?: [^\\w\\s:]+)?: (.+)$");
	private static final Pattern SAFARI = Pattern.compile("\\b(?:safari|saf)\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern SEATS = Pattern.compile("(?<![\\d/])([1-3]) ?/ ?4(?![\\d/])");
	/** An advert may name who to invite, who is not always the one posting it. */
	private static final Pattern NAMED = Pattern.compile("/(?:p|party|boop) (\\w{3,16})", Pattern.CASE_INSENSITIVE);
	private static final Set<String> NOT_NAMES = Set.of("join", "invite", "for", "pls", "plz");

	/** How long before the same advert is worth showing again. */
	private static final long REPEAT_MILLIS = 60_000;
	private static final long CLICK_GAP_MILLIS = 5000;

	private record Seen(int count, long at) {
	}

	private static final Map<String, Seen> seen = new HashMap<>();
	private static long lastJoin;

	private PartyFinder() {
	}

	/** Adverts are only of use, and only shown, at the Safari entrance in Torrhus Canyon. */
	private static boolean atEntrance() {
		return SafariLocation.where() == SafariLocation.Where.ENTRANCE;
	}

	public static void onChatMessage(String line) {
		if (!ConfigManager.get().party.partyFinder || !atEntrance()) return;

		Matcher said = SAID.matcher(line);
		if (!said.matches()) return;
		String message = said.group(2);
		Matcher seats = SEATS.matcher(message);

		Minecraft me = Minecraft.getInstance();
		if (me.player != null && said.group(1).equalsIgnoreCase(me.player.getScoreboardName())) {
			listOwn(message);
			return;
		}
		if (!SAFARI.matcher(message).find() || !seats.find()) return;

		String name = said.group(1);
		Matcher named = NAMED.matcher(message);
		if (named.find() && named.group(1).length() > 2
			&& !NOT_NAMES.contains(named.group(1).toLowerCase(Locale.ROOT))) {
			name = named.group(1);
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		String self = client.player.getScoreboardName();
		if (name.equalsIgnoreCase(self) || said.group(1).equalsIgnoreCase(self)) return;

		int count = Integer.parseInt(seats.group(1));
		// The others who use the mod are told too: just the name and the number.
		PartyBoard.report(name, 4 - count, goalOf(message));
		announce(name, 4 - count);
	}

	private static final Pattern GOAL_FULL = Pattern.compile("\b(?:fc|full ?clear|full)\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern GOAL_UNIQUE = Pattern.compile("\b(?:unique|uniq|macaw)\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern GOAL_LEARN = Pattern.compile("\b(?:learn|learning|new|beginner|newbie)\b", Pattern.CASE_INSENSITIVE);
	private static long lastOwnListing;

	private static String goalOrNull(String message) {
		return GOAL_FULL.matcher(message).find() ? "full"
			: GOAL_UNIQUE.matcher(message).find() ? "macaw"
			: GOAL_LEARN.matcher(message).find() ? "learn" : null;
	}

	static String goalOf(String message) {
		String goal = goalOrNull(message);
		return goal == null ? "any" : goal;
	}

	/**
	 * What this player says in the open chat at the entrance is an advert of their own: if it
	 * names the Safari, or gives seats and a goal, their party is listed in the party finder,
	 * with the goal they named and the seats they gave. Nothing is sent but the listing, and
	 * only once they joined the chat.
	 */
	private static void listOwn(String message) {
		SbbsConfig.PartyConfig options = ConfigManager.get().party;
		if (!options.autoList || !ChatClient.joined()) return;
		Matcher seats = SEATS.matcher(message);
		boolean hasSeats = seats.find();
		String goal = goalOrNull(message);
		if (!SAFARI.matcher(message).find() && !(hasSeats && goal != null)) return;

		long now = System.currentTimeMillis();
		if (now - lastOwnListing < 3000) return;
		lastOwnListing = now;
		if (hasSeats) PartyRoster.hint(Integer.parseInt(seats.group(1)));
		if (goal == null) goal = PartyBoard.listed() ? PartyBoard.goal() : "any";
		PartyBoard.list(goal, PartyBoard.listed() && PartyBoard.note().length() > 0 ? PartyBoard.note() : "");
		Chat.say("§7Your party is listed in the party finder (" + PartyBoard.goalLabel(goal) + ", "
			+ PartyBoard.seats() + " seat" + (PartyBoard.seats() == 1 ? "" : "s") + " left). §f/sbbs pf§7 to change it.");
	}

	/**
	 * Shows an advert as three lines, so that it stands out of the lobby's chatter: the
	 * seats as dots, and a button. {@code free} is how many seats are left.
	 */
	static void announce(String name, int free) {
		if (!atEntrance()) return;
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || name.equalsIgnoreCase(client.player.getScoreboardName())) return;
		long now = System.currentTimeMillis();
		Seen before = seen.get(name);
		if (before != null && before.count() == free && now - before.at() < REPEAT_MILLIS) return;
		seen.put(name, new Seen(free, now));

		MutableComponent dots = Component.empty();
		for (int i = 0; i < 4 - free; i++) dots.append(Component.literal("●").withStyle(ChatFormatting.YELLOW));
		for (int i = 0; i < free; i++) dots.append(Component.literal("○").withStyle(ChatFormatting.GREEN));

		MutableComponent rule = Component.literal("▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬").withStyle(ChatFormatting.DARK_GRAY);
		Mc.chat(rule);
		Mc.chat(Component.literal(" ★ ").withStyle(ChatFormatting.GOLD)
			.append(Component.literal("SAFARI PARTY  ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append(Component.literal(name).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal("  ").withStyle(ChatFormatting.GRAY))
			.append(dots)
			.append(Component.literal(" " + (4 - free) + "/4  ").withStyle(ChatFormatting.GRAY))
			.append(button("[JOIN]", "/sbbs pf join " + name, "Sends /p " + name)));
		Mc.chat(rule);
	}

	private static long lastInvite;

	/**
	 * Invites a player who asked to join a listed party, if the last invitation was long
	 * enough ago for Hypixel not to drop it. Returns whether it was sent.
	 */
	static boolean invite(String name) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !name.matches("\\w{3,16}")) return false;
		long now = System.currentTimeMillis();
		if (now - lastInvite < 1500) return false;
		lastInvite = now;
		client.player.connection.sendCommand("p " + name);
		return true;
	}

	/** Accepts the invitation of {@code leader}, whom this player asked to join. */
	static void accept(String leader) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !leader.matches("\\w{3,16}")) return;
		client.player.connection.sendCommand("p accept " + leader);
	}

	/** Invites {@code name} so they see you want in. Only ever called from a click or a command. */
	public static boolean join(String name) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !name.matches("\\w{3,16}")) return false;
		long now = System.currentTimeMillis();
		if (now - lastJoin < CLICK_GAP_MILLIS) {
			Chat.say("Wait a few seconds before asking again.");
			return false;
		}
		lastJoin = now;
		client.player.connection.sendCommand("p " + name);
		return true;
	}

	private static MutableComponent button(String label, String command, String hover) {
		return Component.literal(label).withStyle(style -> style
			.withColor(ChatFormatting.GREEN)
			.withBold(true)
			.withUnderlined(true)
			.withClickEvent(new ClickEvent.RunCommand(command))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}
}
