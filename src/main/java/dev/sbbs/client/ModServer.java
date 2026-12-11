// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sbbs.SBBS;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ProfileKeyPair;
import net.minecraft.world.entity.player.ProfilePublicKey;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Talking to this mod's own small server, see {@code server/worker.js}.
 *
 * <p>Most of what is asked of it is anonymous. Where it has to know who is asking, the
 * line signed in with is signed with the key Mojang gives every game for chat, certified
 * by Mojang for that player. Neither that key nor the account's token leaves the computer.
 *
 * <p>Everything here blocks, so it is only to be called from inside {@link #run}.
 */
final class ModServer {

	private static final String URL = "https://sbbs-online.gaelpreixy.workers.dev";

	private static final HttpClient HTTP = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(10))
		.build();
	/** One thread, so there is never more than one sign-in going on. */
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "SBBS server");
		thread.setDaemon(true);
		return thread;
	});

	private static String token;

	private ModServer() {
	}

	static void run(Runnable task) {
		WORKER.execute(task);
	}

	/** For when the game is closing: gives the task a moment to get through. */
	static void runAndWait(Runnable task, long millis) {
		try {
			WORKER.submit(task).get(millis, TimeUnit.MILLISECONDS);
		} catch (InterruptedException stopped) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException | TimeoutException failed) {
			SBBS.LOGGER.debug("Not sent before closing: {}", failed.toString());
		}
	}

	/** Mojang writes identifiers without their dashes, and so does the server. */
	static String plain(UUID player) {
		return player.toString().replace("-", "");
	}

	static UUID uuid(String plain) {
		return UUID.fromString(plain.replaceFirst(
			"(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
	}

	/** Asked without saying who is asking. */
	static String post(String path, String body) throws Exception {
		return answer(path, send(path, body, null));
	}

	/** Asked as this player, signing in first if need be. */
	static String signedPost(Minecraft client, String path, String body) throws Exception {
		if (token == null) signIn(client);
		HttpResponse<String> response = send(path, body, token);
		if (response.statusCode() == 401) {
			// The server has forgotten the sign-in: sign in again, once.
			signIn(client);
			response = send(path, body, token);
		}
		return answer(path, response);
	}

	/** The sign-in token, signing in first when there is none or {@code renew} says it was refused. */
	static String session(Minecraft client, boolean renew) throws Exception {
		if (token == null || renew) signIn(client);
		return token;
	}

	static HttpClient http() {
		return HTTP;
	}

	/** Where the chat's connection is made. */
	static URI chatUri() {
		return URI.create(URL.replaceFirst("^https", "wss") + "/chat");
	}

	/** Shows the server, with the player's certificate from Mojang, who this is. */
	private static void signIn(Minecraft client) throws Exception {
		token = null;
		ProfileKeyPair pair = client.getProfileKeyPairManager().prepareKeyPair().get(20, TimeUnit.SECONDS)
			.orElseThrow(() -> new IllegalStateException("this account has no player certificate"));
		ProfilePublicKey.Data certificate = pair.publicKey().data();
		String player = plain(client.getUser().getProfileId());
		long time = System.currentTimeMillis();

		Signature signature = Signature.getInstance("SHA256withRSA");
		signature.initSign(pair.privateKey());
		signature.update(("SBBS sign-in\n" + player + "\n" + time).getBytes(StandardCharsets.UTF_8));

		Base64.Encoder base64 = Base64.getEncoder();
		JsonObject proof = new JsonObject();
		proof.addProperty("player", player);
		proof.addProperty("expiresAt", certificate.expiresAt().toEpochMilli());
		proof.addProperty("key", base64.encodeToString(certificate.key().getEncoded()));
		proof.addProperty("keySignature", base64.encodeToString(certificate.keySignature()));
		proof.addProperty("time", time);
		proof.addProperty("proof", base64.encodeToString(signature.sign()));
		String answer = post("/auth", proof.toString());
		token = JsonParser.parseString(answer).getAsJsonObject().get("token").getAsString();
	}

	private static HttpResponse<String> send(String path, String body, String bearer) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(URL + path))
			.timeout(Duration.ofSeconds(15))
			.header("User-Agent", SBBS.MOD_ID)
			.header("Content-Type", "text/plain; charset=utf-8")
			.POST(HttpRequest.BodyPublishers.ofString(body));
		if (bearer != null) request.header("Authorization", "Bearer " + bearer);
		return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private static String answer(String path, HttpResponse<String> response) {
		if (response.statusCode() != 200) {
			throw new IllegalStateException(path + " answered " + response.statusCode() + ": " + response.body());
		}
		return response.body();
	}
}
