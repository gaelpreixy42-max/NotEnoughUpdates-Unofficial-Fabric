/*
 * Copyright (C) 2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;

/**
 * Port simplifie du client Ursa : meme protocole que l'original (jeton obtenu via joinServer, puis en-tete
 * x-ursa-token), sans coroutines. Les requetes sont executees dans un thread dedie, une a la fois pendant
 * l'obtention du jeton.
 */
public class UrsaClient {
	private static final String DEFAULT_ROOT = "https://ursa.notenoughupdates.org";
	private static final Gson GSON = new Gson();

	private record Token(Instant validUntil, String token, String obtainedFrom) {
		boolean isValid() {
			return Instant.now().plusSeconds(60).isBefore(validUntil);
		}
	}

	public enum AuthenticationState {
		NOT_ATTEMPTED, FAILED_TO_JOINSERVER, REJECTED, SUCCEEDED, OUTDATED
	}

	public record KnownRequest<T>(String path, Class<T> type) {}

	private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "NEU-Ursa");
		t.setDaemon(true);
		return t;
	});

	private Token token;
	private volatile AuthenticationState authenticationState = AuthenticationState.NOT_ATTEMPTED;

	private String ursaRoot() {
		String s = NotEnoughUpdates.INSTANCE.config.apiData.ursaApi;
		if (s == null) return DEFAULT_ROOT;
		while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
		return s.isBlank() ? DEFAULT_ROOT : s;
	}

	public boolean hasNonStandardUrsa() {
		return !ursaRoot().equals(DEFAULT_ROOT);
	}

	public void clearToken() {
		synchronized (this) {
			token = null;
		}
	}

	public AuthenticationState getAuthenticationState() {
		synchronized (this) {
			if (authenticationState == AuthenticationState.SUCCEEDED && (token == null || !token.isValid())) {
				return AuthenticationState.OUTDATED;
			}
		}
		return authenticationState;
	}

	public <T> CompletableFuture<T> get(String path, Class<T> clazz) {
		CompletableFuture<T> future = new CompletableFuture<>();
		executor.submit(() -> {
			try {
				try {
					future.complete(perform(path, clazz));
				} catch (Throwable ursaFailure) {
					String key = hypixelKey();
					String direct = key == null ? null : toHypixelUrl(path);
					if (direct == null) throw ursaFailure;
					NotEnoughUpdates.LOGGER.info("[NEU] Ursa indisponible ({}), repli sur l API Hypixel : {}", ursaFailure.toString(), direct.replaceAll("(uuid|player|profile)=.*", "$1=..."));
					future.complete(performHypixel(direct, key, clazz));
				}
			} catch (Throwable e) {
				NotEnoughUpdates.LOGGER.warn("[NEU] Requete Ursa echouee ({}) : {}", path, e.toString());
				future.completeExceptionally(e);
			}
		});
		return future;
	}

	public <T> CompletableFuture<T> get(KnownRequest<T> request) {
		return get(request.path(), request.type());
	}

	public CompletableFuture<String> getString(String path) {
		return get(path, String.class);
	}

	private static String hypixelKey() {
		var k = NotEnoughUpdates.INSTANCE.config.apiKey;
		return k == null || k.apiKey == null || k.apiKey.isBlank() ? null : k.apiKey.trim();
	}

	/** Equivalent direct (API officielle Hypixel) d un chemin Ursa, ou null s il n y en a pas. */
	private static String toHypixelUrl(String path) {
		String p = path.startsWith("v1/hypixel/v2/") ? path.substring("v1/hypixel/v2/".length()) : null;
		if (p == null) return null;
		int slash = p.indexOf('/');
		if (slash < 0) return null;
		String kind = p.substring(0, slash), id = p.substring(slash + 1);
		String base = "https://api.hypixel.net/v2/";
		return switch (kind) {
			case "profiles" -> base + "skyblock/profiles?uuid=" + id;
			case "player" -> base + "player?uuid=" + id;
			case "guild" -> base + "guild?player=" + id;
			case "bingo" -> base + "skyblock/bingo?uuid=" + id;
			case "museum" -> base + "skyblock/museum?profile=" + id;
			case "garden" -> base + "skyblock/garden?profile=" + id;
			case "status" -> base + "status?uuid=" + id;
			default -> null;
		};
	}

	@SuppressWarnings("unchecked")
	private <T> T performHypixel(String url, String key, Class<T> clazz) throws Exception {
		HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
		c.setConnectTimeout(15000);
		c.setReadTimeout(30000);
		c.setRequestProperty("User-Agent", "NotEnoughUpdates-Unofficial");
		c.setRequestProperty("API-Key", key);
		int code = c.getResponseCode();
		if (code >= 400) throw new java.io.IOException("API Hypixel HTTP " + code + (code == 403 ? " (cle invalide ou expiree)" : code == 429 ? " (trop de requetes)" : ""));
		try (InputStreamReader reader = new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8)) {
			if (clazz == String.class) {
				StringBuilder sb = new StringBuilder();
				char[] buf = new char[8192];
				int n;
				while ((n = reader.read(buf)) > 0) sb.append(buf, 0, n);
				return (T) sb.toString();
			}
			return GSON.fromJson(reader, clazz);
		}
	}

	@SuppressWarnings("unchecked")
	private <T> T perform(String path, Class<T> clazz) throws Exception {
		String root = ursaRoot();
		HttpURLConnection c = (HttpURLConnection) new URL(root + "/" + path).openConnection();
		c.setConnectTimeout(15000);
		c.setReadTimeout(30000);
		c.setRequestProperty("User-Agent", "NotEnoughUpdates-Unofficial");
		c.setRequestProperty("Accept-Encoding", "gzip");

		Token t;
		synchronized (this) {
			t = token;
			if (t != null && (!t.isValid() || !t.obtainedFrom().equals(root))) {
				token = null;
				t = null;
			}
		}
		if (t != null) {
			c.setRequestProperty("x-ursa-token", t.token());
		} else {
			String serverId = UUID.randomUUID().toString();
			User user = Minecraft.getInstance().getUser();
			c.setRequestProperty("x-ursa-username", user.getName());
			c.setRequestProperty("x-ursa-serverid", serverId);
			try {
				Minecraft.getInstance().services().sessionService()
					.joinServer(user.getProfileId(), user.getAccessToken(), serverId);
			} catch (Exception e) {
				authenticationState = AuthenticationState.FAILED_TO_JOINSERVER;
				throw e;
			}
		}

		int code = c.getResponseCode();
		if (code == 401) {
			authenticationState = AuthenticationState.REJECTED;
			clearToken();
			throw new java.io.IOException("Ursa a refuse la requete (401)");
		}
		if (code >= 400) throw new java.io.IOException("Ursa HTTP " + code);

		String newToken = c.getHeaderField("x-ursa-token");
		if (newToken != null) {
			Instant validUntil = Instant.now().plus(Duration.ofMinutes(55));
			String expires = c.getHeaderField("x-ursa-expires");
			if (expires != null) {
				try {
					validUntil = Instant.ofEpochMilli(Long.parseLong(expires.trim()));
				} catch (NumberFormatException ignored) {
				}
			}
			synchronized (this) {
				token = new Token(validUntil, newToken, root);
			}
			authenticationState = AuthenticationState.SUCCEEDED;
		}

		InputStream in = c.getInputStream();
		if ("gzip".equalsIgnoreCase(c.getContentEncoding())) in = new GZIPInputStream(in);
		try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			if (clazz == String.class) {
				StringBuilder sb = new StringBuilder();
				char[] buf = new char[8192];
				int n;
				while ((n = reader.read(buf)) > 0) sb.append(buf, 0, n);
				return (T) sb.toString();
			}
			return GSON.fromJson(reader, clazz);
		}
	}

	public static KnownRequest<JsonObject> profiles(UUID uuid) {
		return new KnownRequest<>("v1/hypixel/v2/profiles/" + uuid, JsonObject.class);
	}

	public static KnownRequest<JsonObject> player(UUID uuid) {
		return new KnownRequest<>("v1/hypixel/v2/player/" + uuid, JsonObject.class);
	}

	public static KnownRequest<JsonObject> guild(UUID uuid) {
		return new KnownRequest<>("v1/hypixel/v2/guild/" + uuid, JsonObject.class);
	}

	public static KnownRequest<JsonObject> bingo(UUID uuid) {
		return new KnownRequest<>("v1/hypixel/v2/bingo/" + uuid, JsonObject.class);
	}

	public static KnownRequest<JsonObject> museumForProfile(String profileUuid) {
		return new KnownRequest<>("v1/hypixel/v2/museum/" + profileUuid, JsonObject.class);
	}

	public static KnownRequest<JsonObject> gardenForProfile(String profileUuid) {
		return new KnownRequest<>("v1/hypixel/v2/garden/" + profileUuid, JsonObject.class);
	}

	public static KnownRequest<JsonObject> status(UUID uuid) {
		return new KnownRequest<>("v1/hypixel/v2/status/" + uuid, JsonObject.class);
	}
}
