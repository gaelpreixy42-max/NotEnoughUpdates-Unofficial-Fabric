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
import io.github.moulberry.notenoughupdates.util.SpecialColour;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Couleur de la ligne des cannes a peche, la sienne et celle des autres. */
public class RodLineColour {
	/** Couleur d'une ligne ; segments : teinte decalee le long de la ligne (chroma). */
	public record Line(int colour, boolean chroma) {}

	/** La ligne en cours de dessin, null = couleur du jeu. */
	public static Line drawing;

	public static Line forOwner(Player owner) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (owner == null || neu == null || neu.config == null || !neu.config.fishing.enableRodColours ||
			!neu.hasSkyblockScoreboard()) return null;
		var held = owner.getMainHandItem();
		if (!held.is(Items.FISHING_ROD)) held = owner.getOffhandItem();
		if (!held.is(Items.FISHING_ROD)) return null;
		String name = neu.manager.getInternalNameForItem(held);
		if (name == null || name.equals("GRAPPLING_HOOK") || name.endsWith("_WHIP")) return null;
		String special = owner == Minecraft.getInstance().player
			? neu.config.fishing.ownRodColour : neu.config.fishing.otherRodColour;
		return new Line(SpecialColour.specialToChromaRGB(special), SpecialColour.getSpeed(special) > 0);
	}

	/** @param fraction position sur la ligne, de 0 (bouchon) a 1 (main) */
	public static int colour(int vanilla, float fraction) {
		if (drawing == null) return vanilla;
		return drawing.chroma() ? SpecialColour.rotateHue(drawing.colour(), Math.round(fraction * 160)) : drawing.colour();
	}
}
