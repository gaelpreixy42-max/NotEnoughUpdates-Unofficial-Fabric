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

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.ServerClick;
import io.github.moulberry.notenoughupdates.overlays.AuctionSearchOverlay;
import io.github.moulberry.notenoughupdates.overlays.BazaarSearchOverlay;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;

/** Ctrl+F dans le Bazaar et l'hotel des ventes : appuie sur le panneau « Search ». */
public class BazaarAHCtrlF {
	/** @return true si la touche a ete utilisee. */
	public static boolean key(AbstractContainerScreen<?> screen, int key) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (key != 70 || !net.minecraft.client.Minecraft.getInstance().hasControlDown() || !neu.hasSkyblockScoreboard()) return false;

		String title = Utils.cleanColour(screen.getTitle().getString());
		int slotId;
		if (title.startsWith("Bazaar") && neu.config.bazaarTweaks.ctrlFSearch) slotId = 45;
		else if (title.startsWith("Auctions") && neu.config.ahTweaks.ctrlFSearch) slotId = 48;
		else return false;

		var menu = screen.getMenu();
		if (menu.slots.size() <= slotId) return false;
		var slot = menu.getSlot(slotId);
		var stack = slot.getItem();
		if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_sign") ||
			!Utils.cleanColour(stack.getHoverName().getString()).equals("Search")) return false;

		// comme un clic sur le panneau : l'interface de recherche NEU s'ouvre si elle est activee
		if (!AuctionSearchOverlay.onSlotClick(slot, 0) && !BazaarSearchOverlay.onSlotClick(slot, 0)) {
			ServerClick.left(menu, slotId);
		}
		return true;
	}
}
