/*
 * Copyright (C) 2022-2026 NotEnoughUpdates contributors and NotEnoughUpdates-Unofficial-Fabric contributors
 *
 * This file is part of NotEnoughUpdates-Unofficial-Fabric, an unofficial and modified port of NotEnoughUpdates
 * to Minecraft 26.x on Fabric. It is not affiliated with Moulberry or the NotEnoughUpdates team.
 *
 * NotEnoughUpdates-Unofficial-Fabric is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates-Unofficial-Fabric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates-Unofficial-Fabric. If not, see <https://www.gnu.org/licenses/>.
 */

package org.neu.unofficial.repo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.neu.unofficial.NeuUnofficialClient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Telecharge, met en cache et indexe les donnees du NEU-REPO (licence MIT, copyright Moulberry).
 * Seul le dossier items/ est utilise pour l'instant.
 */
public final class NeuRepo {
	private static final String ZIP_URL =
		"https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/archive/refs/heads/master.zip";

	public static final NeuRepo INSTANCE = new NeuRepo();

	private final Path repoDir = FabricLoader.getInstance().getConfigDir().resolve("neu-unofficial").resolve("repo");
	private volatile Map<String, NeuItem> items = Map.of();
	private volatile List<NeuItem> sorted = List.of();
	private volatile String status = "Non charge";

	private NeuRepo() {}

	public String status() { return status; }
	public boolean isLoaded() { return !items.isEmpty(); }
	public Collection<NeuItem> all() { return sorted; }
	public NeuItem get(String internalName) { return items.get(internalName); }

	/** Charge le cache local, en telechargeant le repo s'il est absent (ou si {@code forceDownload}). */
	public CompletableFuture<Void> load(boolean forceDownload) {
		return CompletableFuture.runAsync(() -> {
			try {
				Path itemsDir = repoDir.resolve("items");
				if (forceDownload || !Files.isDirectory(itemsDir)) {
					status = "Telechargement du NEU-REPO...";
					download();
				}
				status = "Lecture des items...";
				parseItems(itemsDir);
				status = items.size() + " items charges";
				NeuUnofficialClient.LOGGER.info("NEU-REPO : {}", status);
			} catch (Exception e) {
				status = "Erreur : " + e.getMessage();
				NeuUnofficialClient.LOGGER.error("Echec du chargement du NEU-REPO", e);
			}
		});
	}

	private void download() throws IOException, InterruptedException {
		HttpClient client = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.ALWAYS)
			.connectTimeout(Duration.ofSeconds(15))
			.build();
		HttpRequest req = HttpRequest.newBuilder(URI.create(ZIP_URL))
			.header("User-Agent", "neu-unofficial-fabric")
			.timeout(Duration.ofMinutes(3))
			.build();
		HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
		if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode());

		Path tmp = repoDir.resolveSibling("repo.tmp");
		deleteRecursively(tmp);
		Files.createDirectories(tmp.resolve("items"));
		try (ZipInputStream zip = new ZipInputStream(resp.body())) {
			ZipEntry e;
			while ((e = zip.getNextEntry()) != null) {
				// Entrees du type  NotEnoughUpdates-REPO-master/items/FOO.json
				String name = e.getName();
				int slash = name.indexOf('/');
				if (e.isDirectory() || slash < 0) continue;
				String rel = name.substring(slash + 1);
				if (!rel.startsWith("items/") || !rel.endsWith(".json") || rel.indexOf('/', 6) >= 0) continue;
				Path out = tmp.resolve(rel).normalize();
				if (!out.startsWith(tmp)) continue; // protection zip-slip
				Files.copy(zip, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		}
		deleteRecursively(repoDir);
		Files.createDirectories(repoDir.getParent());
		Files.move(tmp, repoDir);
	}

	/** Alimente l'index de l'ecran de test a partir des items deja charges par NEUManager (evite un second telechargement). */
	public void setFrom(java.util.Map<String, com.google.gson.JsonObject> source) {
		Map<String, NeuItem> map = new HashMap<>();
		for (com.google.gson.JsonObject json : source.values()) {
			NeuItem item = parseItem(json);
			if (item != null) map.put(item.internalName(), item);
		}
		List<NeuItem> list = new ArrayList<>(map.values());
		list.sort(Comparator.comparing(NeuItem::searchName).thenComparing(NeuItem::internalName));
		this.items = map;
		this.sorted = Collections.unmodifiableList(list);
		this.status = items.size() + " items charges";
	}

	private void parseItems(Path itemsDir) throws IOException {
		Map<String, NeuItem> map = new HashMap<>();
		try (Stream<Path> files = Files.list(itemsDir)) {
			for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".json"))::iterator) {
				try (BufferedReader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
					NeuItem item = parseItem(JsonParser.parseReader(r));
					if (item != null) map.put(item.internalName(), item);
				} catch (Exception e) {
					NeuUnofficialClient.LOGGER.warn("Item ignore ({}): {}", p.getFileName(), e.toString());
				}
			}
		}
		List<NeuItem> list = new ArrayList<>(map.values());
		list.sort(Comparator.comparing(NeuItem::searchName).thenComparing(NeuItem::internalName));
		this.items = map;
		this.sorted = Collections.unmodifiableList(list);
	}

	public static NeuItem parseItem(JsonElement el) {
		if (!el.isJsonObject()) return null;
		JsonObject o = el.getAsJsonObject();
		String internal = str(o, "internalname");
		if (internal == null) return null;
		List<String> lore = new ArrayList<>();
		if (o.has("lore") && o.get("lore").isJsonArray()) {
			o.getAsJsonArray("lore").forEach(l -> lore.add(l.getAsString()));
		}
		Map<String, String> recipe = new LinkedHashMap<>();
		if (o.has("recipe") && o.get("recipe").isJsonObject()) {
			o.getAsJsonObject("recipe").entrySet().forEach(e -> recipe.put(e.getKey(), e.getValue().getAsString()));
		}
		return new NeuItem(
			internal,
			Optional.ofNullable(str(o, "itemid")).orElse("minecraft:barrier"),
			o.has("damage") && o.get("damage").isJsonPrimitive() ? o.get("damage").getAsInt() : 0,
			Optional.ofNullable(str(o, "displayname")).orElse(internal),
			lore, recipe, str(o, "nbttag")
		);
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
	}

	private static void deleteRecursively(Path p) throws IOException {
		if (!Files.exists(p)) return;
		try (Stream<Path> w = Files.walk(p)) {
			for (Path f : (Iterable<Path>) w.sorted(Comparator.reverseOrder())::iterator) Files.delete(f);
		}
	}

	/** Recherche simple : tous les mots doivent apparaitre dans le nom ou l'identifiant interne. */
	public List<NeuItem> search(String query) {
		String q = query.trim().toLowerCase();
		if (q.isEmpty()) return sorted;
		String[] words = q.split("\\s+");
		List<NeuItem> out = new ArrayList<>();
		for (NeuItem it : sorted) {
			String hay = it.searchName() + " " + it.internalName().toLowerCase().replace('_', ' ');
			boolean ok = true;
			for (String w : words) if (!hay.contains(w)) { ok = false; break; }
			if (ok) out.add(it);
		}
		return out;
	}
}
