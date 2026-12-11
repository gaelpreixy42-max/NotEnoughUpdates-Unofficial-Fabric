/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.moulberry.notenoughupdates.miscgui.pricegraph;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Historique des prix enregistre localement dans config/notenoughupdates/prices/prices_JJ-MM-AAAA.gz. */
public class LocalGraphDataProvider implements GraphDataProvider {
	public static final LocalGraphDataProvider INSTANCE = new LocalGraphDataProvider();

	private final Gson gson = new GsonBuilder().create();
	private final AtomicBoolean fileLocked = new AtomicBoolean(false);

	private static class BzData {
		double b;
		double s;

		BzData(double b, double s) {
			this.b = b;
			this.s = s;
		}
	}

	private static class ItemData {
		Map<Long, Long> ah;
		Map<Long, BzData> bz;

		boolean isBz() {
			return bz != null && !bz.isEmpty();
		}
	}

	private File priceDir() {
		return new File(NotEnoughUpdates.INSTANCE.getNeuDir(), "prices");
	}

	private void waitUnlock() throws InterruptedException {
		while (fileLocked.get()) Thread.sleep(100);
	}

	@Override
	public CompletableFuture<Map<Instant, PriceObject>> loadData(String itemId) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				File dir = priceDir();
				if (!dir.exists() || !dir.isDirectory()) return null;
				waitUnlock();
				Map<Instant, PriceObject> response = new HashMap<>();
				File[] files = dir.listFiles(f -> f.getName().endsWith(".gz"));
				if (files == null) return response;
				List<CompletableFuture<Map<Instant, PriceObject>>> futures = new ArrayList<>();
				for (File file : files) {
					futures.add(CompletableFuture.supplyAsync(() -> {
						Map<String, ItemData> loaded = load(file);
						ItemData data = loaded == null ? null : loaded.get(itemId);
						if (data == null) return null;
						Map<Instant, PriceObject> out = new HashMap<>();
						if (data.isBz()) {
							data.bz.forEach((k, v) -> out.put(Instant.ofEpochSecond(k), new PriceObject(v.b, v.s)));
						} else if (data.ah != null) {
							data.ah.forEach((k, v) -> out.put(Instant.ofEpochSecond(k), new PriceObject(v.doubleValue(), null)));
						}
						return out;
					}));
				}
				for (var future : futures) {
					var result = future.get();
					if (result != null) response.putAll(result);
				}
				return response;
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
		});
	}

	private Map<String, ItemData> load(File file) {
		Type type = new TypeToken<LinkedHashMap<String, ItemData>>() {}.getType();
		if (file.exists()) {
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(
				new GZIPInputStream(new FileInputStream(file)), StandardCharsets.UTF_8))) {
				return gson.fromJson(reader, type);
			} catch (Exception e) {
				System.out.println("Deleting " + file.getName() + " because it is probably corrupted.");
				file.delete();
			}
		}
		return null;
	}

	public void savePrices(JsonObject items, boolean bazaar) {
		try {
			File dir = priceDir();
			if (!dir.exists() && !dir.mkdirs()) return;
			var cfg = NotEnoughUpdates.INSTANCE.config.ahGraph;
			long retention = System.currentTimeMillis() - cfg.dataRetention * 86400000L;
			File[] files = dir.listFiles();
			if (files != null) {
				for (File f : files) if (f.getName().endsWith(".gz") && f.lastModified() < retention) f.delete();
			}
			if (!cfg.graphEnabled || cfg.dataSource != 1) return;
			waitUnlock();
			fileLocked.set(true);
			try {
				Date date = new Date();
				long epochSecond = date.toInstant().getEpochSecond();
				File file = new File(dir, "prices_" + new SimpleDateFormat("dd-MM-yyyy").format(date) + ".gz");
				Map<String, ItemData> prices = load(file);
				if (prices == null) prices = new LinkedHashMap<>();
				for (var item : items.entrySet()) addOrUpdate(item, prices, epochSecond, bazaar);
				file.createNewFile();
				try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
					new GZIPOutputStream(new FileOutputStream(file)), StandardCharsets.UTF_8))) {
					writer.write(gson.toJson(prices));
				}
			} finally {
				fileLocked.set(false);
			}
		} catch (Exception e) {
			e.printStackTrace();
			fileLocked.set(false);
		}
	}

	private void addOrUpdate(Map.Entry<String, JsonElement> item, Map<String, ItemData> prices, long timestamp, boolean bazaar) {
		String name = item.getKey();
		ItemData existing = prices.get(name);
		if (existing != null) {
			if (existing.isBz() && !bazaar) return;
			if (!existing.isBz() && bazaar) {
				prices.remove(name);
				existing = null;
			}
		}
		if (bazaar) {
			if (!item.getValue().isJsonObject()) return;
			JsonObject o = item.getValue().getAsJsonObject();
			if (!o.has("curr_buy") || !o.has("curr_sell")) return;
			BzData bz = new BzData(o.get("curr_buy").getAsDouble(), o.get("curr_sell").getAsDouble());
			if (existing != null && existing.bz != null) {
				existing.bz.put(timestamp, bz);
			} else {
				ItemData d = new ItemData();
				d.bz = new LinkedHashMap<>();
				d.bz.put(timestamp, bz);
				prices.put(name, d);
			}
		} else {
			long value = item.getValue().getAsBigDecimal().longValue();
			if (existing != null && existing.ah != null) {
				existing.ah.put(timestamp, value);
			} else {
				ItemData d = new ItemData();
				d.ah = new LinkedHashMap<>();
				d.ah.put(timestamp, value);
				prices.put(name, d);
			}
		}
	}
}
