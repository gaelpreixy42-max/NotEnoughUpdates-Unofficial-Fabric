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
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class ServerGraphDataProvider implements GraphDataProvider {
	public static final ServerGraphDataProvider INSTANCE = new ServerGraphDataProvider();
	private final Gson gson = new GsonBuilder().create();

	@Override
	public CompletableFuture<Map<Instant, PriceObject>> loadData(String itemId) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				var json = NotEnoughUpdates.INSTANCE.manager.apiUtils.request()
					.url("https://" + NotEnoughUpdates.INSTANCE.config.ahGraph.serverUrl)
					.queryArgument("item", itemId).requestJson().get();
				if (json == null || !json.isJsonObject()) return null;
				Map<Instant, PriceObject> response = new HashMap<>();
				for (var element : json.getAsJsonObject().entrySet()) {
					response.put(Instant.parse(element.getKey()), gson.fromJson(element.getValue(), PriceObject.class));
				}
				return response;
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
		});
	}
}
