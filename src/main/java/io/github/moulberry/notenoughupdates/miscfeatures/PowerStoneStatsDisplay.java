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

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.List;

/** Met a l'echelle les stats des pierres de puissance selon ta puissance magique. */
public class PowerStoneStatsDisplay {
	private static boolean dirty = true;
	private static Object lastScreen = null;

	/** Appele a chaque tick client : lit la puissance magique dans le menu « Your Bags ». */
	public static void tick() {
		var screen = Minecraft.getInstance().gui.screen();
		if (screen != lastScreen) {
			lastScreen = screen;
			dirty = true;
		}
		if (!NotEnoughUpdates.INSTANCE.config.tooltipTweaks.powerStoneStats || !dirty) return;
		if (!(screen instanceof ContainerScreen cs) || !cs.getTitle().getString().equals("Your Bags")) return;

		for (var slot : cs.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (stack.isEmpty() || !stack.getHoverName().getString().equals("Accessory Bag")) continue;
			dirty = false;
			ItemLore lore = stack.get(DataComponents.LORE);
			if (lore == null) return;
			for (var line : lore.lines()) {
				String s = line.getString();
				if (s.startsWith("Magical Power: ")) {
					NEUConfig.HiddenProfileSpecific cfg = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
					if (cfg == null) return;
					try {
						cfg.magicalPower = Integer.parseInt(s.substring("Magical Power: ".length()).replaceAll("[^0-9]", ""));
					} catch (NumberFormatException ignored) {
					}
				}
			}
		}
	}

	public static void onTooltip(ItemStack stack, List<Component> lines) {
		if (!NotEnoughUpdates.INSTANCE.config.tooltipTweaks.powerStoneStats || lines.isEmpty()) return;
		boolean isPowerStone = false;
		for (Component c : lines) {
			if (c.getString().equals("Power Stone")) {
				isPowerStone = true;
				break;
			}
		}
		if (!isPowerStone) return;

		NEUConfig.HiddenProfileSpecific cfg = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (cfg == null || cfg.magicalPower < 1) return;
		int magicalPower = cfg.magicalPower;
		double scaledMagicalPower = scalePower(magicalPower);
		double scaledCurrentPower = 0.0;
		boolean found = false;

		List<String> legacy = new ArrayList<>();
		for (Component c : lines) legacy.add(LegacyText.toLegacy(c));

		for (int index = 0; index < legacy.size(); index++) {
			String line = legacy.get(index).replace("\u00a7k", "");
			String clean = StringUtils.cleanColour(line);

			if (clean.startsWith("At ")) {
				String raw = StringUtils.substringBetween(clean, "At ", " Magical");
				if (raw == null || raw.equals("mmm")) return;
				try {
					scaledCurrentPower = scalePower(StringUtils.cleanAndParseInt(raw));
				} catch (NumberFormatException e) {
					return;
				}
				lines.set(index, Utils.legacy("\u00a77At \u00a76" + StringUtils.formatNumber((double) magicalPower) + " Magical Power\u00a77:"));
				found = true;
				continue;
			}
			if (!found) continue;
			if (clean.isEmpty()) break;

			for (String operator : new String[]{"+", "-"}) {
				if (!clean.startsWith(operator)) continue;
				String rawStat = StringUtils.substringBetween(clean, operator, " ");
				if (rawStat == null || rawStat.length() < 2 || scaledCurrentPower == 0) continue;
				double currentStat;
				try {
					currentStat = StringUtils.cleanAndParseInt(rawStat.substring(0, rawStat.length() - 1));
				} catch (NumberFormatException e) {
					continue;
				}
				double realStat = (currentStat / scaledCurrentPower) * scaledMagicalPower;
				String format = StringUtils.formatNumber((double) Math.round(realStat)) + rawStat.substring(rawStat.length() - 1);
				lines.set(index, Utils.legacy(line.replace(rawStat, format)));
			}
		}
	}

	private static double scalePower(int magicalPower) {
		return Math.pow(29.97 * (Math.log(0.0019 * magicalPower + 1)), 1.2);
	}
}
