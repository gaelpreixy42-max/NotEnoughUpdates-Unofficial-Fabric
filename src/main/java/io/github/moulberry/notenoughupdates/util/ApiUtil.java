/*
 * Copyright (C) 2022 NotEnoughUpdates contributors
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

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;

/**
 * Port simplifie d'ApiUtil : memes methodes (newMoulberryRequest, newAnonymousHypixelApiRequest, gunzip, requestJson),
 * sans le keystore NEU d'origine (certificats systeme) ni le cache disque.
 */
public class ApiUtil {
	private static final Gson gson = new Gson();
	private static final ExecutorService executorService = Executors.newFixedThreadPool(3, r -> {
		Thread t = new Thread(r, "NEU-Api");
		t.setDaemon(true);
		return t;
	});

	private static String getUserAgent() {
		String custom = NotEnoughUpdates.INSTANCE.config.hidden.customUserAgent;
		if (custom != null) return custom;
		return "NotEnoughUpdates/" + NotEnoughUpdates.VERSION;
	}

	public static class Request {
		private final List<String[]> queryArguments = new ArrayList<>();
		private String baseUrl = null;
		private boolean shouldGunzip = false;
		private String method = "GET";
		private String postContentType = null;
		private String postBody = null;

		public Request method(String method) {
			this.method = method;
			return this;
		}

		public Request postData(String contentType, String body) {
			this.postContentType = contentType;
			this.postBody = body;
			return this;
		}

		public Request url(String baseUrl) {
			this.baseUrl = baseUrl;
			return this;
		}

		public Request queryArgument(String key, String value) {
			queryArguments.add(new String[]{key, value});
			return this;
		}

		public Request gunzip() {
			shouldGunzip = true;
			return this;
		}

		public String getBaseUrl() {
			return baseUrl;
		}

		private String buildUrl() {
			if (queryArguments.isEmpty()) return baseUrl;
			StringBuilder sb = new StringBuilder(baseUrl).append(baseUrl.contains("?") ? '&' : '?');
			for (int i = 0; i < queryArguments.size(); i++) {
				if (i > 0) sb.append('&');
				sb.append(URLEncoder.encode(queryArguments.get(i)[0], StandardCharsets.UTF_8))
					.append('=')
					.append(URLEncoder.encode(queryArguments.get(i)[1], StandardCharsets.UTF_8));
			}
			return sb.toString();
		}

		public CompletableFuture<String> requestString() {
			return CompletableFuture.supplyAsync(() -> {
				HttpURLConnection conn = null;
				try {
					conn = (HttpURLConnection) URI.create(buildUrl()).toURL().openConnection();
					conn.setRequestMethod(method);
					if (postBody != null) {
						conn.setDoOutput(true);
						conn.setRequestProperty("Content-Type", postContentType);
						try (var os = conn.getOutputStream()) {
							os.write(postBody.getBytes(StandardCharsets.UTF_8));
						}
					}
					conn.setConnectTimeout(10000);
					conn.setReadTimeout(10000);
					conn.setRequestProperty("User-Agent", getUserAgent());
					if (!shouldGunzip) conn.setRequestProperty("Accept-Encoding", "gzip");
					int code = conn.getResponseCode();
					InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
					if (in == null) return null;
					ByteArrayOutputStream raw = new ByteArrayOutputStream();
					try (InputStream is = in) {
						is.transferTo(raw);
					}
					byte[] bytes = raw.toByteArray();
					// Detection par octets magiques : le serveur peut deja avoir decompresse la reponse.
					if (bytes.length > 2 && (bytes[0] & 0xFF) == 0x1f && (bytes[1] & 0xFF) == 0x8b) {
						try (InputStream gz = new GZIPInputStream(new java.io.ByteArrayInputStream(bytes))) {
							bytes = gz.readAllBytes();
						}
					}
					ByteArrayOutputStream out = new ByteArrayOutputStream();
					out.write(bytes);
					if (code >= 400) throw new RuntimeException("HTTP " + code + " for " + baseUrl);
					return out.toString(StandardCharsets.UTF_8);
				} catch (Exception e) {
					throw new RuntimeException(e);
				} finally {
					if (conn != null) conn.disconnect();
				}
			}, executorService).handle((obj, t) -> {
				if (t != null) NotEnoughUpdates.LOGGER.warn("Requete API echouee: {} ({})", baseUrl, t.getMessage());
				return obj;
			});
		}

		public CompletableFuture<JsonObject> requestJson() {
			return requestJson(JsonObject.class);
		}

		public <T> CompletableFuture<T> requestJson(Class<? extends T> clazz) {
			return requestString().thenApplyAsync(str -> str == null ? null : gson.fromJson(str, clazz));
		}
	}

	public Request request() {
		return new Request();
	}

	public Request newAnonymousHypixelApiRequest(String apiPath) {
		return new Request().url("https://api.hypixel.net/v2/" + apiPath);
	}

	public Request newMoulberryRequest(String path) {
		return new Request().url(String.format("https://%s/", NotEnoughUpdates.INSTANCE.config.apiData.moulberryCodesApi) + path);
	}
}
