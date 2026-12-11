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
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Evite d'ajouter quelqu'un a son coop par erreur (clic sur "Co-op Request" ou commande suspecte). */
public class AntiCoopAdd {
	/** Renvoie true si le clic doit etre annule. */
	public static boolean onSlotClick(Slot slot) {
		if (!NotEnoughUpdates.INSTANCE.config.misc.coopWarning) return false;
		if (slot == null) return false;
		String chest = Utils.getOpenChestName();
		if (chest == null || !chest.contains("Profile")) return false;
		var stack = slot.getItem();
		if (stack.isEmpty() || !stack.is(Items.DIAMOND)) return false;
		String name = Utils.getDisplayName(stack);
		if (name == null || !name.contains("Co-op Request")) return false;

		String ign = chest.split("'s Profile")[0];
		var player = Minecraft.getInstance().player;
		if (player == null) return false;
		Component message = Component.literal(
				"\u00a7e[NEU] \u00a7eYou just clicked on the Co-op add button. If you want to coop add this person, click this chat message")
			.withStyle(Style.EMPTY
				.withClickEvent(new ClickEvent.RunCommand("/coopadd " + ign))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("\u00a7eClick to add " + ign + " to your coop"))));
		player.sendSystemMessage(message);
		return true;
	}

	/** Commande sortante (sans le "/") : renvoie false pour la bloquer. */
	public static boolean allowCommand(String command) {
		if (!NotEnoughUpdates.INSTANCE.config.misc.coopWarning) return true;
		if (command.toLowerCase(Locale.ROOT).startsWith("hypixelcommand:coopadd")) {
			Utils.addChatMessage("\u00a7e[NEU] You just entered a malicious looking Co-op add command! If you truly want to add someone to your coop, type \u00a7e/coopadd <name>");
			return false;
		}
		return true;
	}
}
