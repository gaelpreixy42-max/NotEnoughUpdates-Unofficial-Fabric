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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.util.hypixelapi

import io.github.moulberry.notenoughupdates.NotEnoughUpdates

object HypixelItemAPI {
    @Volatile
    private var npcSellPrices: Map<String, Double> = mapOf()

    @JvmStatic
    fun getNPCSellPrice(itemId: String): Double? = npcSellPrices[itemId]

    fun loadItemData() {
        NotEnoughUpdates.INSTANCE.manager.apiUtils.newAnonymousHypixelApiRequest("resources/skyblock/items")
            .requestJson()
            .thenAccept { response ->
                val items = response?.getAsJsonArray("items") ?: return@thenAccept
                npcSellPrices = items.map { it.asJsonObject }
                    .filter { it.has("npc_sell_price") }
                    .associate { it.get("id").asString to it.get("npc_sell_price").asDouble }
            }
    }
}
