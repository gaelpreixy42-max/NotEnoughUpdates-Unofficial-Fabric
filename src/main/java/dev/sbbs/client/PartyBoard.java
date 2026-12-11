// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.sbbs.compat.Mc;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the mod's players share through the server about Safari parties, over the chat's own
 * connection: the parties their leaders list, and the adverts any of them has seen.
 *
 * <p>It works only for players who joined the chat, and for the party finder's own switch.
 * Nothing here invites anyone: asking a leader only tells them, and they invite you themselves.
 */
public final class PartyBoard {

	/** A party its leader lists. {@code age} is how long since the leader last said it stands. */
	record Party(String uuid, String name, String goal, String note, int seats, long age) {
	}

	/** A Safari advert somebody's game saw in a lobby chat. */
	record Advert(String name, String goal, int seats, long age) {
	}

	static final String[] GOALS = {"any", "full", "macaw", "learn"};
	static final String[] GOAL_LABELS = {"Anything", "Full clear", "Unique", "Learning"};

	/** The leader has to say it again before the server forgets a party. */
	private static final long REFRESH_MILLIS = 3 * 60_000;
	private static final long POLL_MILLIS = 30_000;

	private static List<Party> parties = List.of();
	private static List<Advert> adverts = List.of();
	private static long receivedAt;
	private static boolean subscribed;
	private static long lastRefresh;
	private static long lastPoll;

	/** The party this player lists, or {@code null}. */
	private static String goal;
	private static String note = "";
	private static boolean listed;
	/** What the server was last told: whether it lists the party, and with how many seats. */
	private static boolean onServer;
	private static int sentSeats;
	/** The leader this player asked to join, and until when their invitation is accepted for them. */
	private static String awaiting = "";
	private static long awaitingUntil;
	private static final long AWAIT_MILLIS = 90_000;

	private PartyBoard() {
	}

	static boolean wanted() {
		return ChatClient.joined() && ConfigManager.get().party.partyFinder;
	}

	static List<Party> parties() {
		return parties;
	}

	static List<Advert> adverts() {
		return adverts;
	}

	/** Milliseconds since the lists came, so that their ages can be moved on. */
	static long sinceReceived() {
		return System.currentTimeMillis() - receivedAt;
	}

	static boolean listed() {
		return listed;
	}

	static String goal() {
		return goal == null ? "any" : goal;
	}

	static String note() {
		return note;
	}

	/** Seats left, from the party as the game's messages show it. */
	static int seats() {
		return Math.max(1, PartyRoster.free());
	}

	static String goalLabel(String id) {
		for (int i = 0; i < GOALS.length; i++) {
			if (GOALS[i].equals(id)) return GOAL_LABELS[i];
		}
		return GOAL_LABELS[0];
	}

	// --- Connection --------------------------------------------------------------------------

	/** Called every tick while the chat is connected. */
	static void tick() {
		long now = System.currentTimeMillis();
		boolean want = wanted();
		if (want != subscribed) {
			subscribed = want;
			JsonObject said = new JsonObject();
			said.addProperty("t", "pf");
			said.addProperty("on", want);
			ChatClient.send(said);
			lastPoll = now;
		}
		if (!want) {
			if (listed) unlist();
			return;
		}
		if (listed) {
			int free = PartyRoster.free();
			if (free <= 0) {
				// A full party is not offered.
				if (onServer) sendUnlisting();
			} else if (!onServer || free != sentSeats || now - lastRefresh > REFRESH_MILLIS) {
				sendListing();
			}
		}
		if (now - lastPoll > POLL_MILLIS && ChatClient.screenIsOpen()) {
			lastPoll = now;
			refresh();
		}
	}

	static void onConnected() {
		subscribed = false;
		received = false;
	}

	static void onDisconnected() {
		subscribed = false;
		onServer = false;
		// The server forgot the party with the connection: list it again on the next one.
		lastRefresh = 0;
	}

	static void refresh() {
		JsonObject said = new JsonObject();
		said.addProperty("t", "pget");
		ChatClient.send(said);
	}

	// --- My party ------------------------------------------------------------------------------

	static void list(String goalId, String text) {
		goal = goalId;
		note = text == null ? "" : text.strip();
		listed = true;
		if (PartyRoster.free() > 0) sendListing();
	}

	private static void sendListing() {
		if (PartyRoster.free() <= 0) return;
		onServer = true;
		sentSeats = PartyRoster.free();
		lastRefresh = System.currentTimeMillis();
		JsonObject said = new JsonObject();
		said.addProperty("t", "plist");
		said.addProperty("goal", goal());
		said.addProperty("note", note);
		said.addProperty("seats", Math.max(1, PartyRoster.free()));
		ChatClient.send(said);
	}

	/**
	 * The party this player led has ended, or they no longer lead it: the listing goes, and it
	 * is not made again until they list a party themselves.
	 */
	public static void onPartyEnded() {
		if (!listed) return;
		unlist();
		Chat.say("§7Your party is over, so it was removed from the party finder. List it again when you have a new one.");
	}

	static void unlist() {
		listed = false;
		sendUnlisting();
	}

	private static void sendUnlisting() {
		onServer = false;
		JsonObject said = new JsonObject();
		said.addProperty("t", "punlist");
		ChatClient.send(said);
	}

	/** Tells a leader you would like to join. They invite you; nothing is done for them. */
	static void ask(Party party) {
		awaiting = party.name();
		awaitingUntil = System.currentTimeMillis() + AWAIT_MILLIS;
		JsonObject said = new JsonObject();
		said.addProperty("t", "ask");
		said.addProperty("uuid", party.uuid());
		ChatClient.send(said);
	}

	/** Takes an advert off the list, for everybody: this player has invited its author. */
	static void claim(String name) {
		JsonObject said = new JsonObject();
		said.addProperty("t", "claim");
		said.addProperty("name", name);
		ChatClient.send(said);
		adverts = adverts.stream().filter((a) -> !a.name().equalsIgnoreCase(name)).toList();
	}

	/** Tells the others about an advert this game saw in its lobby, a name and a number only. */
	static void report(String name, int free, String goal) {
		if (!wanted() || !ChatClient.connected()) return;
		JsonObject said = new JsonObject();
		said.addProperty("t", "advert");
		said.addProperty("name", name);
		said.addProperty("seats", free);
		said.addProperty("goal", goal);
		ChatClient.send(said);
	}

	// --- Hearing ---------------------------------------------------------------------------------

	private static boolean received;

	/** Whether the server has ever answered with the lists on this connection. */
	static boolean received() {
		return received;
	}

	static void onLists(JsonObject said) {
		received = true;
		List<Party> newParties = new ArrayList<>();
		for (JsonElement element : said.getAsJsonArray("parties")) {
			JsonObject o = element.getAsJsonObject();
			newParties.add(new Party(o.get("uuid").getAsString(), ChatClient.clean(o.get("name").getAsString()),
				ChatClient.clean(o.get("goal").getAsString()), ChatClient.clean(o.get("note").getAsString()),
				o.get("seats").getAsInt(), o.get("age").getAsLong()));
		}
		List<Advert> newAdverts = new ArrayList<>();
		JsonArray list = said.getAsJsonArray("adverts");
		for (JsonElement element : list) {
			JsonObject o = element.getAsJsonObject();
			String name = ChatClient.clean(o.get("name").getAsString());
			if (name.matches("\\w{3,16}")) newAdverts.add(new Advert(name, o.has("goal") ? ChatClient.clean(o.get("goal").getAsString()) : "any",
				o.get("seats").getAsInt(), o.get("age").getAsLong()));
		}
		parties = newParties;
		adverts = newAdverts;
		receivedAt = System.currentTimeMillis();
	}

	/** An advert another player's game saw, to be shown like one this game saw. */
	static void onAdvert(JsonObject said) {
		if (!ConfigManager.get().party.partyFinder) return;
		String name = ChatClient.clean(said.get("name").getAsString());
		int free = said.get("seats").getAsInt();
		if (!name.matches("\\w{3,16}") || free < 1 || free > 3) return;
		PartyFinder.announce(name, free);
	}

	private static final java.util.regex.Pattern INVITED = java.util.regex.Pattern.compile(
		"^(?:\\[[^\\]]+\\] )?(\\w{3,16}) has invited you to join .*party!$");

	/**
	 * The invitation of the leader this player asked to join: accepted for them, once, within
	 * a minute and a half of their click. Any other invitation is left alone.
	 */
	public static void onChatLine(String line) {
		if (awaiting.isEmpty()) return;
		if (System.currentTimeMillis() > awaitingUntil) {
			awaiting = "";
			return;
		}
		java.util.regex.Matcher m = INVITED.matcher(line);
		if (m.matches() && m.group(1).equalsIgnoreCase(awaiting)) {
			String leader = m.group(1);
			awaiting = "";
			PartyFinder.accept(leader);
		}
	}

	/** Somebody asked to join the party this player lists. */
	static void onAsked(JsonObject said) {
		if (!listed) return;
		String name = ChatClient.clean(said.get("name").getAsString());
		if (!name.matches("\\w{3,16}")) return;
		String lower = name.toLowerCase(Locale.ROOT);
		if (ConfigManager.get().chat.muted.contains(lower)) return;
		if (PartyRoster.has(name)) return;
		if (ConfigManager.get().party.autoInvite && PartyRoster.free() > 0 && PartyFinder.invite(name)) {
			Mc.chat(Chat.prefix()
				.append(Component.literal("Party finder: ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("invited ").withStyle(ChatFormatting.YELLOW))
				.append(Component.literal(name).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
				.append(Component.literal(", who asked to join your party.").withStyle(ChatFormatting.YELLOW)));
			return;
		}
		Mc.chat(Chat.prefix()
			.append(Component.literal("Party finder: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(name).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal(" would like to join your party ").withStyle(ChatFormatting.YELLOW))
			.append(Component.literal("[Invite]").withStyle(style -> style
				.withColor(ChatFormatting.GREEN).withBold(true).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand("/sbbs pf join " + name))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Sends /p " + name))))));
	}
}
