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
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Touches de la garde-robe (port de WardrobeMouseButtons) : une touche ou un bouton de souris presse par le joueur envoie
 * un clic gauche sur la case correspondante du menu.
 */
public final class WardrobeMouseButtons {
	private WardrobeMouseButtons() {}

	private static final Pattern TITLE = Pattern.compile("Wardrobe (\\((?<current>[0-9]+)/(?<total>[0-9]+)\\))");
	private static long lastClick = -1;

	/** @param code touche (code GLFW) ou bouton de souris (bouton - 100) ; vrai si l'evenement est consomme. */
	public static boolean onInput(AbstractContainerScreen<?> screen, int code) {
		var neu = NotEnoughUpdates.INSTANCE;
		var cfg = neu.config.wardrobeKeybinds;
		if (!cfg.enableWardrobeKeybinds || !neu.hasSkyblockScoreboard() || !(screen instanceof ContainerScreen)) return false;
		Matcher title = TITLE.matcher(Utils.cleanColour(screen.getTitle().getString()));
		if (!title.matches() || screen.getMenu().slots.size() < 54 + 36 || code == 0) return false;

		int slot = -1;
		if (code == cfg.wardrobePageNext && !title.group("current").equals(title.group("total"))) {
			slot = 53;
		} else if (code == cfg.wardrobePagePrevious && !title.group("current").equals("1")) {
			slot = 45;
		} else if (code == cfg.wardrobePageUnequip) {
			for (int i = 36; i <= 44; i++) {
				if (name(screen, i).contains("Equipped")) slot = i;
			}
		} else {
			int[] keys = {cfg.wardrobeSlot1, cfg.wardrobeSlot2, cfg.wardrobeSlot3, cfg.wardrobeSlot4, cfg.wardrobeSlot5,
				cfg.wardrobeSlot6, cfg.wardrobeSlot7, cfg.wardrobeSlot8, cfg.wardrobeSlot9};
			if (System.currentTimeMillis() - lastClick > 300) {
				for (int i = 0; i < keys.length; i++) {
					if (code == keys[i]) slot = 36 + i;
				}
			}
		}
		if (slot < 0 || name(screen, slot).isEmpty()) return false;
		ServerClick.left(screen.getMenu(), slot);
		lastClick = System.currentTimeMillis();
		return true;
	}

	private static String name(AbstractContainerScreen<?> screen, int slot) {
		var stack = screen.getMenu().getSlot(slot).getItem();
		return stack.isEmpty() ? "" : Utils.cleanColour(stack.getHoverName().getString());
	}
}
