// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sbbs.SBBS;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * The chat shared by everyone who runs this mod and has joined it, over one WebSocket to
 * the mod's own server (see {@code server/worker.js}).
 *
 * <p>Nothing is sent before the player joins: joining is a switch in the options, flipped
 * from a card that says what it shares. The server learns who is speaking from the same
 * Mojang-certified sign-in the armor sharing uses, and names and tags are its to give, so
 * a line cannot claim to be someone else's, or the owner's.
 *
 * <p>Typed commands never go to the others. They go to the game, as if typed in its own chat,
 * and are only shown here, to the one who typed them.
 *
 * <p>Everything but the socket's own callbacks runs on the game's thread.
 */
public final class ChatClient {

	enum Kind {
		/** Someone's line. */
		SAID,
		/** A word from the mod itself, shown to this player alone. */
		NOTE,
		/** A command this player typed, which went to the game. */
		COMMAND
	}

	/** One line of the chat. */
	record Line(long id, String uuid, String name, String tag, String text, Kind kind) {
	}

	private static final int KEPT = 300;
	private static final long PING_MILLIS = 40_000;
	private static final long RETRY_MAX_MILLIS = 120_000;
	private static final long OTHER_GAME_MILLIS = 60_000;
	private static final long REFUSED_MILLIS = 10 * 60_000;

	private static final List<Line> lines = new ArrayList<>();
	private static WebSocket socket;
	private static boolean connecting;
	private static boolean screenOpen;
	private static long nextTry;
	private static long blockedUntil;
	private static long lastPing;
	private static int failures;
	private static long lastId;
	private static String status = "Not connected";
	private static int online;
	private static int unread;
	private static String myUuid = "";
	/** Writes are chained: the socket takes one at a time. */
	private static CompletableFuture<?> writing = CompletableFuture.completedFuture(null);

	private ChatClient() {
	}

	static boolean joined() {
		return ConfigManager.get().chat.enabled;
	}

	static String status() {
		return status;
	}

	static boolean connected() {
		return socket != null && "Connected".equals(status);
	}

	static int online() {
		return online;
	}

	static int unread() {
		return unread;
	}

	/** The lines to show: everything but what the muted said. */
	static List<Line> visible() {
		List<String> muted = ConfigManager.get().chat.muted;
		if (muted.isEmpty()) return lines;
		List<Line> shown = new ArrayList<>(lines.size());
		for (Line line : lines) {
			if (line.kind() != Kind.SAID || !muted.contains(line.name().toLowerCase(Locale.ROOT))) shown.add(line);
		}
		return shown;
	}

	static String myUuid() {
		return myUuid;
	}

	static boolean isMine(Line line) {
		return line.kind() == Kind.SAID && line.uuid().equals(myUuid);
	}

	/** The chat screen is on, or no longer. While it is, the chat connects wherever the player is. */
	static void screenOpened(boolean open) {
		screenOpen = open;
		if (open) unread = 0;
	}

	/** Joins: from now on the chat connects, and what is said is shared. */
	static void join() {
		ConfigManager.get().chat.enabled = true;
		ConfigManager.save();
		nextTry = 0;
		blockedUntil = 0;
		failures = 0;
	}

	static void leave() {
		ConfigManager.get().chat.enabled = false;
		ConfigManager.save();
		hangUp();
		lines.clear();
		lastId = 0;
		unread = 0;
	}

	static void mute(String name, boolean muted) {
		List<String> list = ConfigManager.get().chat.muted;
		String key = name.toLowerCase(Locale.ROOT);
		if (muted && !list.contains(key)) list.add(key);
		if (!muted) list.remove(key);
		ConfigManager.save();
	}

	public static void tick() {
		long now = System.currentTimeMillis();
		boolean wanted = joined() && (OnlineCount.onHypixel() || screenOpen);
		if (!wanted) {
			if (socket != null) hangUp();
			return;
		}
		if (socket == null) {
			if (!connecting && now >= nextTry && now >= blockedUntil) connect(now);
			return;
		}
		if (now - lastPing > PING_MILLIS) {
			lastPing = now;
			write(socket, "ping");
		}
		if (connected()) PartyBoard.tick();
	}

	static boolean screenIsOpen() {
		return screenOpen;
	}

	/** Sends one message of the party finder over this connection, if there is one. */
	static void send(JsonObject said) {
		WebSocket current = socket;
		if (current != null && connected()) write(current, said.toString());
	}

	/** The game is closing: say goodbye rather than leave the server to notice. */
	public static void stop() {
		if (socket != null) hangUp();
	}

	// --- Connecting -----------------------------------------------------------------------

	private static void connect(long now) {
		connecting = true;
		status = "Connecting...";
		Minecraft client = Minecraft.getInstance();
		String name = client.getUser().getName();
		ModServer.run(() -> {
			try {
				WebSocket opened = open(client, name);
				client.execute(() -> {
					connecting = false;
					// The server's welcome can arrive before this runs, and then it has already
					// taken the socket as its own: that one must be kept, not shut.
					if (!joined() || (socket != null && socket != opened)) {
						opened.abort();
						return;
					}
					socket = opened;
					lastPing = System.currentTimeMillis();
				});
			} catch (Exception failed) {
				client.execute(() -> refused(failed));
			}
		});
	}

	private static WebSocket open(Minecraft client, String name) throws Exception {
		for (int attempt = 0; ; attempt++) {
			String token = ModServer.session(client, attempt > 0);
			try {
				return ModServer.http().newWebSocketBuilder()
					.header("Authorization", "Bearer " + token)
					.header("X-SBBS-Name", name)
					.header("User-Agent", SBBS.MOD_ID)
					.connectTimeout(Duration.ofSeconds(10))
					.buildAsync(ModServer.chatUri(), new Listener())
					.get(15, TimeUnit.SECONDS);
			} catch (ExecutionException failed) {
				// The server forgot the sign-in: sign in again, once.
				if (attempt == 0 && statusOf(failed) == 401) continue;
				throw failed;
			}
		}
	}

	private static int statusOf(Throwable failed) {
		for (Throwable at = failed; at != null; at = at.getCause()) {
			if (at instanceof WebSocketHandshakeException handshake) return handshake.getResponse().statusCode();
		}
		return 0;
	}

	private static void refused(Exception failed) {
		connecting = false;
		long now = System.currentTimeMillis();
		int code = statusOf(failed);
		SBBS.LOGGER.debug("Chat connection failed ({}): {}", code, failed.toString());
		if (code == 403) {
			blockedUntil = now + REFUSED_MILLIS;
			status = "The server refused you";
			return;
		}
		backOff(now);
		status = "Offline (" + reasonOf(failed, code) + "), trying again";
	}

	/** A few plain words for why the connection failed, to show in the chat window. */
	private static String reasonOf(Exception failed, int code) {
		Throwable root = failed;
		while (root.getCause() != null) root = root.getCause();
		if (code == 401) return "sign-in not accepted";
		if (code == 404 || code == 426) return "server too old, not updated";
		if (code > 0) return "server answered " + code;
		if (root instanceof IllegalStateException) return String.valueOf(root.getMessage());
		if (root instanceof java.util.concurrent.TimeoutException) return "no answer from the server";
		return root.getClass().getSimpleName();
	}

	private static void backOff(long now) {
		failures = Math.min(failures + 1, 6);
		nextTry = now + Math.min(RETRY_MAX_MILLIS, 4000L << failures);
		status = "Offline, trying again";
	}

	/** Drops the connection on purpose. */
	private static void hangUp() {
		WebSocket current = socket;
		socket = null;
		connecting = false;
		online = 0;
		status = "Not connected";
		PartyBoard.onDisconnected();
		if (current != null) current.sendClose(WebSocket.NORMAL_CLOSURE, "Bye");
	}

	private static void closed(WebSocket ws, int code) {
		if (ws != socket) return;
		socket = null;
		online = 0;
		PartyBoard.onDisconnected();
		long now = System.currentTimeMillis();
		if (code == 4000) {
			nextTry = now + OTHER_GAME_MILLIS;
			status = "Opened in another game";
		} else if (code == 4003) {
			blockedUntil = now + REFUSED_MILLIS;
			status = "You are banned from the chat";
		} else {
			failures = 0;
			backOff(now);
		}
	}

	private static void write(WebSocket ws, String data) {
		writing = writing.handle((done, failed) -> null).thenCompose(ignored -> ws.sendText(data, true))
			.whenComplete((done, failed) -> {
				if (failed != null) SBBS.LOGGER.warn("Chat: could not send: {}", failed.toString());
			});
	}

	// --- Hearing ----------------------------------------------------------------------------

	private static final class Listener implements WebSocket.Listener {

		private final StringBuilder partial = new StringBuilder();

		@Override
		public void onOpen(WebSocket ws) {
			ws.request(1);
		}

		@Override
		public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
			if (partial.length() + data.length() < 100_000) partial.append(data);
			if (last) {
				String text = partial.toString();
				partial.setLength(0);
				Minecraft.getInstance().execute(() -> handle(ws, text));
			}
			ws.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
			Minecraft.getInstance().execute(() -> closed(ws, code));
			return null;
		}

		@Override
		public void onError(WebSocket ws, Throwable error) {
			SBBS.LOGGER.debug("Chat connection lost: {}", error.toString());
			Minecraft.getInstance().execute(() -> closed(ws, 1006));
		}
	}

	private static void handle(WebSocket ws, String text) {
		if (socket == null && joined()) socket = ws;
		if (ws != socket) {
			ws.abort();
			return;
		}
		JsonObject said;
		try {
			said = JsonParser.parseString(text).getAsJsonObject();
		} catch (RuntimeException notJson) {
			return;
		}
		try {
			switch (said.get("t").getAsString()) {
				case "hello" -> {
					myUuid = said.get("uuid").getAsString();
					status = "Connected";
					failures = 0;
					PartyBoard.onConnected();
					JsonArray history = said.getAsJsonArray("history");
					for (JsonElement element : history) add(read(element.getAsJsonObject()), false);
				}
				case "msg" -> add(read(said), true);
				case "online" -> online = said.get("n").getAsInt();
				case "notice" -> {
					// Only the creator is ever told anything: the answer to a command of theirs.
					String notice = clean(said.get("text").getAsString());
					note(notice);
					Chat.say("§7" + notice);
				}
				case "slow" -> note("One line a second, please.");
				case "parties" -> PartyBoard.onLists(said);
				case "advert" -> PartyBoard.onAdvert(said);
				case "asked" -> PartyBoard.onAsked(said);
				default -> {
				}
			}
		} catch (RuntimeException malformed) {
			SBBS.LOGGER.debug("Chat line not understood: {}", malformed.toString());
		}
	}

	private static Line read(JsonObject said) {
		return new Line(said.get("id").getAsLong(), said.get("uuid").getAsString(),
			clean(said.get("name").getAsString()), clean(said.get("tag").getAsString()),
			clean(said.get("text").getAsString()), Kind.SAID);
	}

	/** Nothing but plain text is shown: no colour codes and no control characters. */
	static String clean(String text) {
		return text.replaceAll("[\\p{Cntrl}§​-‏‪-‮⁦-⁩]", "");
	}

	private static void add(Line line, boolean fresh) {
		// Ids only rise, so a line already seen, such as one of the history sent again after
		// a reconnection, is not shown twice.
		if (line.id() <= lastId) return;
		lastId = line.id();
		lines.add(line);
		while (lines.size() > KEPT) lines.remove(0);
		if (fresh && !screenOpen && !isMine(line)
			&& !ConfigManager.get().chat.muted.contains(line.name().toLowerCase(Locale.ROOT))) {
			unread++;
			notifyOf(line);
		}
	}

	private static long lastBeep;

	/** A pop-up and a beep for a new line, at most one of each every two seconds. */
	private static void notifyOf(Line line) {
		long now = System.currentTimeMillis();
		if (now - lastBeep < 2000) return;
		lastBeep = now;
		Minecraft client = Minecraft.getInstance();
		SbbsConfig.ChatConfig chat = ConfigManager.get().chat;
		if (chat.sound && client.player != null) {
			client.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, 1.4f);
		}
		if (chat.notify) ChatPopup.show(line.name(), line.text());
	}

	static void note(String text) {
		lines.add(new Line(0, "", "", "", text, Kind.NOTE));
		while (lines.size() > KEPT) lines.remove(0);
	}

	// --- Saying -----------------------------------------------------------------------------

	/** What the player typed: a command goes to the game, anything else to the chat. */
	static void submit(String typed) {
		String text = typed.strip();
		if (text.isEmpty()) return;
		if (text.startsWith("/")) {
			command(text);
			return;
		}
		WebSocket current = socket;
		if (current == null || !connected()) {
			note("Not sent: not connected. " + status);
			return;
		}
		JsonObject said = new JsonObject();
		said.addProperty("t", "msg");
		said.addProperty("text", text);
		write(current, said.toString());
	}

	/**
	 * Runs {@code text} as the game's own chat would, and shows it here. The others never
	 * see it: a private message, a party invitation, a trade are nobody else's business.
	 */
	private static void command(String text) {
		Minecraft client = Minecraft.getInstance();
		String command = text.substring(1).strip();
		if (command.isEmpty()) return;
		if (client.player == null || client.player.connection == null) {
			note("Not in a world: the command was not sent.");
			return;
		}
		lines.add(new Line(0, "", "", "", "> /" + clean(command), Kind.COMMAND));
		client.player.connection.sendCommand(command);
	}

	/** The creator's commands: {@code tag}, {@code ban}, {@code unban}. The server decides who may. */
	static void rule(String type, String name, String tag) {
		WebSocket current = socket;
		if (current == null || !connected()) {
			Chat.say("§cThe chat is not connected.");
			return;
		}
		JsonObject said = new JsonObject();
		said.addProperty("t", type);
		said.addProperty("name", name);
		if (tag != null) said.addProperty("tag", tag);
		write(current, said.toString());
	}
}
