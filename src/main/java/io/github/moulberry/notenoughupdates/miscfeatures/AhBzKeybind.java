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
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.world.item.ItemStack;

/** Raccourci vers /bz ou /ahs pour l'objet survole (version simplifiee : sans la verification du cookie). */
public class AhBzKeybind {
	public static void onKeyPressed(ItemStack hoveredStack) {
		if (hoveredStack == null || hoveredStack.isEmpty()) return;
		String name = Utils.cleanColour(org.neu.unofficial.util.LegacyText.toLegacy(hoveredStack.getHoverName())).trim();
		String internalName = NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery()
			.withItemStack(hoveredStack).resolveInternalName();
		if (internalName != null && NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(internalName) != null) {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/bz " + name);
		} else {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/ahs " + name);
		}
	}
}
