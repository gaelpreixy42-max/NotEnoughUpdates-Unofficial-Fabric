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

package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.ItemResolutionQuery;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ajoute le prix en pieces des objets demandes par les PNJ du jardin (et la valeur du cuivre) dans les infobulles. */
public class GardenNpcPrices {
	private static final Pattern ITEM = Pattern.compile("^ ([A-Za-z \\-']+?)(?: x(\\d+))?$");
	private static final Pattern COPPER = Pattern.compile(".*\\+(\\d+) Copper.*");

	private record SkyMartItem(String currency, double price, String display) {}

	private static Map<String, SkyMartItem> skymart = null;
	private static long skymartLoaded = 0;
	private static final Map<String, Double> costCache = new HashMap<>();
	private static long cacheTime = 0;

	private static Map<String, SkyMartItem> skymart() {
		long now = System.currentTimeMillis();
		if (skymart != null && now - skymartLoaded < 60_000) return skymart;
		skymartLoaded = now;
		JsonObject obj = Constants.getConstant("skymart");
		if (obj == null) return skymart;
		Map<String, SkyMartItem> map = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
			try {
				JsonObject o = e.getValue().getAsJsonObject();
				map.put(e.getKey(), new SkyMartItem(
					o.has("currency") ? o.get("currency").getAsString() : "",
					o.has("price") ? o.get("price").getAsDouble() : 0,
					o.has("display") ? o.get("display").getAsString() : e.getKey()));
			} catch (Exception ignored) {
			}
		}
		skymart = map;
		return skymart;
	}

	private static double cost(String name, int amount) {
		long now = System.currentTimeMillis();
		if (now - cacheTime > 30_000) {
			costCache.clear();
			cacheTime = now;
		}
		return costCache.computeIfAbsent(name + "|" + amount, k -> {
			String internal = ItemResolutionQuery.findInternalNameByDisplayName(name, false);
			if (internal == null) return 0d;
			double price = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarOrBin(internal, false);
			return price != -1 ? price * amount : 0d;
		});
	}

	private static Object[] copper(int amount) {
		var cfg = NotEnoughUpdates.INSTANCE.config.tooltipTweaks;
		var sm = skymart();
		if (sm == null) return new Object[]{"NEU REPO error", 0d};
		String bestName = null;
		double best = Double.NEGATIVE_INFINITY;
		for (Map.Entry<String, SkyMartItem> e : sm.entrySet()) {
			SkyMartItem item = e.getValue();
			if (!"copper".equals(item.currency()) || item.price() <= 0) continue;
			boolean bazaar = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(e.getKey()) != null;
			if (!bazaar && (cfg.ignoreAllAHItems || item.price() <= cfg.AHPriceIgnoreThreshold)) continue;
			double p = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarOrBin(e.getKey(), false) / item.price() * amount;
			if (p > best) {
				best = p;
				bestName = item.display();
			}
		}
		if (bestName == null) return new Object[]{"NEU REPO error", 0d};
		return new Object[]{bestName, best};
	}

	public static void onTooltip(ItemStack stack, List<Component> lines) {
		var cfg = NotEnoughUpdates.INSTANCE.config.tooltipTweaks;
		if (!cfg.gardenNpcPrice || lines.size() <= 2 || stack.isEmpty()) return;
		String p = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (!(p.endsWith("_terracotta") || p.equals("terracotta"))) return;

		for (int i = 2; i < lines.size(); i++) {
			String plain = lines.get(i).getString();
			Matcher m = ITEM.matcher(plain);
			if (m.matches()) {
				int amount = m.group(2) != null ? Integer.parseInt(m.group(2)) : 1;
				double c = cost(m.group(1).trim(), amount);
				lines.set(i, lines.get(i).copy().append(Utils.legacy(
					" \u00a77(\u00a76" + (c == 0 ? "?" : Utils.shortNumberFormat(c, 0)) + "\u00a77 coins)")));
			} else if (cfg.copperCoins) {
				Matcher cm = COPPER.matcher(plain);
				if (cm.matches()) {
					Object[] best = copper(Integer.parseInt(cm.group(1)));
					lines.set(i, lines.get(i).copy().append(Utils.legacy(
						" \u00a77(\u00a76" + Utils.shortNumberFormat((Double) best[1], 0) + "\u00a77 selling " + best[0] + "\u00a77)")));
				}
			}
		}
	}
}
