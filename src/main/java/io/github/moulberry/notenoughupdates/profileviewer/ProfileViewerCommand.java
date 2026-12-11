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

package io.github.moulberry.notenoughupdates.profileviewer;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;

public class ProfileViewerCommand {
	/** Ouvre le profile viewer pour un pseudo (ou pour le joueur local si vide). */
	public static void open(String name) {
		Minecraft mc = Minecraft.getInstance();
		String target = (name == null || name.isBlank()) ? mc.player.getName().getString() : name.trim();
		NotEnoughUpdates.getProfileViewer().loadPlayerByName(target, profile -> {
			if (profile == null) {
				NotEnoughUpdates.INSTANCE.sendChatMessage("§cJoueur introuvable ou API indisponible : " + target);
				return;
			}
			profile.resetCache();
			ProfileViewerUtils.saveSearch(target.toLowerCase(java.util.Locale.ROOT));
			NotEnoughUpdates.INSTANCE.openGui(new GuiProfileViewer(profile));
		});
	}
}
