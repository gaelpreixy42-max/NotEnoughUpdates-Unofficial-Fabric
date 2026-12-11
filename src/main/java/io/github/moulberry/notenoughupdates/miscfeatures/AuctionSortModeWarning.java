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
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Avertit quand le tri de l'hotel des ventes n'est pas « Lowest Price ». */
public class AuctionSortModeWarning {
	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		if (!NotEnoughUpdates.INSTANCE.config.ahTweaks.enableSortWarning) return;
		if (!(screen instanceof ContainerScreen cs)) return;
		String title = Utils.getOpenChestName();
		if (title == null || !(title.startsWith("Auctions Browser") || title.startsWith("Auctions: \""))) return;
		if (cs.getMenu().slots.size() <= 50) return;
		ItemStack stack = cs.getMenu().getSlot(50).getItem();
		if (stack.isEmpty()) return;
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) return;

		String selected = null;
		for (var line : lore.lines()) {
			String s = line.getString();
			if (s.startsWith("\u25B6 ")) selected = s.substring(2).trim();
		}
		if (selected == null || selected.equals("Lowest Price")) return;

		String colour = selected.equals("Highest Price") ? "\u00a7c" : "\u00a7e";
		String text = "\u00a7aSort: " + colour + selected;
		var font = Minecraft.getInstance().font;
		int w = font.width(text);
		int cx = screen.leftPos + screen.imageWidth / 2 + 9;
		int cy = screen.topPos + 26;
		g.nextStratum();
		g.fill(cx - w / 2 - 4, cy - 6, cx + w / 2 + 4, cy + 6, 0xE0101010);
		g.text(font, text, cx - w / 2, cy - 4, 0xFFFFFFFF, true);
	}
}
