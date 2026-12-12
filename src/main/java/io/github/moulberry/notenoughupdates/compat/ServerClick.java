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

package io.github.moulberry.notenoughupdates.compat;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.client.Minecraft;
import net.minecraft.network.HashedStack;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;

/** Clic gauche sur un bouton d'un menu du serveur, envoye comme dans l'original (C0EPacketClickWindow). */
public final class ServerClick {
	private ServerClick() {}

	/**
	 * Le paquet part sans prediction cote client : l'objet-bouton ne doit pas se retrouver sur le curseur.
	 * Un clic molette ne convient pas, Hypixel ne le traite pas dans ces menus.
	 */
	public static void left(AbstractContainerMenu menu, int slot) {
		var connection = Minecraft.getInstance().getConnection();
		if (connection == null) return;
		connection.send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) slot, (byte) 0,
			ContainerInput.PICKUP, Int2ObjectMaps.emptyMap(), HashedStack.EMPTY));
	}
}
