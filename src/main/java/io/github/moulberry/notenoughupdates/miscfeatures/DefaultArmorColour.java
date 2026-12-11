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

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Colore l'armure en cuir sans teinte comme dans le depot NEU (couleur par defaut de l'objet SkyBlock). */
public class DefaultArmorColour {
	private static final Map<String, Integer> CACHE = new HashMap<>();
	private static final Pattern COLOR = Pattern.compile("color:\\s*(-?\\d+)");
	private static Object lastLevel;

	/** @return la couleur RGB du depot, ou {@code fallback}. */
	public static int getDefaultArmorColour(ItemStack stack, int fallback) {
		if (!NotEnoughUpdates.INSTANCE.config.misc.defaultArmorColour) return fallback;
		if (stack.has(DataComponents.DYED_COLOR)) return fallback;
		var mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			CACHE.clear();
		}
		try {
			JsonObject json = NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery().withItemStack(stack).resolveToItemListJson();
			if (json == null) return fallback;
			String internal = json.get("internalname").getAsString();
			Integer cached = CACHE.get(internal);
			if (cached != null) return cached == Integer.MIN_VALUE ? fallback : cached;
			int colour = Integer.MIN_VALUE;
			if (json.has("nbttag")) {
				Matcher m = COLOR.matcher(json.get("nbttag").getAsString());
				if (m.find()) {
					int c = Integer.parseInt(m.group(1));
					if (c != 0) colour = c & 0xFFFFFF;
				}
			}
			CACHE.put(internal, colour);
			return colour == Integer.MIN_VALUE ? fallback : colour;
		} catch (Exception e) {
			return fallback;
		}
	}
}
