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

package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.gson.JsonElement;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Chez Odger : combien de Magma Fish rapportent les poissons trophees de l'inventaire. */
public class TrophyRewards {
	private static final Identifier IMAGE = Identifier.parse("notenoughupdates:trophy_profit.png");
	private static final String[] TIERS = {"_BRONZE", "_SILVER", "_GOLD", "_DIAMOND"};

	private static ContainerScreen menu() {
		if (!(Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs)) return null;
		return Utils.cleanColour(cs.getTitle().getString()).equalsIgnoreCase("Trophy Fishing") ? cs : null;
	}

	private static List<String> text(ContainerScreen cs) {
		Map<String, Integer> rates = new LinkedHashMap<>();
		if (Constants.TROPHYFISH != null) {
			for (Map.Entry<String, JsonElement> fish : Constants.TROPHYFISH.entrySet()) {
				var prices = fish.getValue().getAsJsonArray();
				for (int i = 0; i < prices.size() && i < TIERS.length; i++) {
					rates.put(fish.getKey() + TIERS[i], prices.get(i).getAsInt());
				}
			}
		}
		if (rates.isEmpty()) return List.of("\u00a7cNo data in Repo found!");

		Map<String, int[]> fishes = new LinkedHashMap<>();
		int total = 0;
		for (var slot : cs.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) continue;
			Integer rate = rates.get(NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(stack));
			if (rate == null) continue;
			int[] sum = fishes.computeIfAbsent(LegacyText.toLegacy(stack.getHoverName()), k -> new int[2]);
			sum[0] += stack.getCount();
			sum[1] += rate * stack.getCount();
			total += rate * stack.getCount();
		}

		List<String> out = new ArrayList<>();
		out.add("Trophy Fish Exchange");
		out.add("Magma Fish: \u00a7e" + total);
		fishes.entrySet().stream()
			.sorted((a, b) -> Integer.compare(b.getValue()[1], a.getValue()[1]))
			.forEach(fish -> {
				// « Nom RARETE » : la rarete ne sert plus qu'a donner sa couleur au compte
				String name = fish.getKey();
				int space = name.lastIndexOf(' ');
				String colour = "\u00a77";
				if (space > 0) {
					String rarity = name.substring(space + 1).replace("\u00a7l", "");
					if (rarity.length() >= 2 && rarity.charAt(0) == '\u00a7') colour = rarity.substring(0, 2);
					name = name.substring(0, space);
				}
				if (name.length() > 20) name = name.substring(0, 18) + "..";
				out.add(colour + fish.getValue()[0] + "x \u00a7r" + name + "\u00a7f: \u00a7e" + fish.getValue()[1]);
			});
		return out;
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (!neu.config.fishing.trophyRewardOverlay || !neu.hasSkyblockScoreboard()) return;
		ContainerScreen cs = menu();
		if (cs == null || screen != cs) return;
		List<String> lines = new ArrayList<>(text(cs));
		if (lines.size() > 11) {
			int removed = lines.size() - 9;
			lines.subList(9, lines.size()).clear();
			lines.add("\u00a78And " + removed + " more..");
		}

		int left = screen.leftPos + screen.imageWidth + 4;
		int top = screen.topPos;
		g.nextStratum();
		Utils.beginFrame(g);
		Utils.bindTexture(IMAGE);
		Utils.drawTexturedRect(left, top, 158, 128, 0, 1, 0, 1, 9728);
		var font = Minecraft.getInstance().font;
		for (int i = 0; i < lines.size(); i++) {
			int y = i < 2 ? 6 + i * 10 : 31 + (i - 2) * 10;
			g.text(font, i < 2 ? "\u00a78" + lines.get(i) : lines.get(i), left + 10, top + y, 0xffffffff, false);
		}
	}

	public static void onTooltip(ItemStack stack, List<Component> lines) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (!neu.config.fishing.trophyRewardTooltips || !neu.hasSkyblockScoreboard()) return;
		ContainerScreen cs = menu();
		if (cs == null || !Utils.cleanColour(stack.getHoverName().getString()).equals("Fillet Trophy Fish")) return;
		var lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
		if (lore.stream().anyMatch(line -> Utils.cleanColour(line.getString()).equals("Sacks"))) return;
		List<String> text = text(cs);
		int at = Math.min(2, lines.size());
		lines.add(at, Utils.legacy(""));
		lines.add(at, Utils.legacy(text.get(text.size() > 1 ? 1 : 0)));
	}
}
