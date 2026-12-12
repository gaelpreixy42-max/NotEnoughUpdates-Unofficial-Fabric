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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscgui.hex;

import io.github.moulberry.notenoughupdates.compat.NBTTagCompound;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.List;

/** Vue « 1.8 » d'un objet du menu : null remplace la pile vide, comme dans le code d'origine. */
final class HexStack {
	final ItemStack real;

	HexStack(ItemStack real) {
		this.real = real;
	}

	static HexStack of(ItemStack stack) {
		return stack == null || stack.isEmpty() ? null : new HexStack(stack);
	}

	/** Compare avec un nom d'objet 1.8 (les vitres et colorants couvrent toutes leurs couleurs). */
	boolean is(String name) {
		String path = BuiltInRegistries.ITEM.getKey(real.getItem()).getPath();
		return switch (name) {
			case "stained_glass_pane" -> path.endsWith("stained_glass_pane");
			case "dye" -> path.endsWith("_dye") || path.equals("bone_meal") || path.equals("ink_sac");
			default -> path.equals(name);
		};
	}

	/** Ancienne couleur de la vitre (14 = rouge, 10 = violet). */
	int getItemDamage() {
		if (is("red_stained_glass_pane")) return 14;
		if (is("purple_stained_glass_pane")) return 10;
		return -1;
	}

	String getDisplayName() {
		return LegacyText.toLegacy(real.getHoverName());
	}

	NBTTagCompound getTagCompound() {
		return ItemUtils.getLegacyTag(real);
	}

	/** Nom puis lignes de description. */
	List<String> raw() {
		List<String> out = new ArrayList<>();
		out.add(getDisplayName());
		var lore = real.get(DataComponents.LORE);
		if (lore != null) for (var line : lore.lines()) out.add(LegacyText.toLegacy(line));
		return out;
	}

	List<String> tooltip() {
		var mc = Minecraft.getInstance();
		List<String> out = new ArrayList<>();
		for (var line : real.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player,
			mc.options.advancedItemTooltips ? TooltipFlag.ADVANCED : TooltipFlag.NORMAL)) {
			out.add(LegacyText.toLegacy(line));
		}
		return out;
	}

	/** Numero de page indique sur les fleches, ou -1. */
	int pageNumber() {
		List<String> lines = raw();
		if (lines.size() < 2) return -1;
		String digits = Utils.cleanColour(lines.get(1)).replaceAll("[^0-9]", "");
		return digits.isEmpty() || digits.length() > 4 ? -1 : Integer.parseInt(digits);
	}
}
