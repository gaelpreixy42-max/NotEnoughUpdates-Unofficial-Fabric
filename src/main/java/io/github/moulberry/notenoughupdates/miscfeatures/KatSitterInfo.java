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

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.PetLeveling;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.Items;

/** Chez Kat : niveau actuel du familier et niveau qu'il aura dans la rarete superieure. */
public class KatSitterInfo {
	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (!neu.config.petOverlay.showKatSitting || !neu.hasSkyblockScoreboard() ||
			!Utils.cleanColour(screen.getTitle().getString()).equals("Pet Sitter")) return;
		var menu = screen.getMenu();
		if (menu.slots.size() <= 22) return;
		var extra = ItemUtils.extraAttributes(menu.getSlot(13).getItem());
		if (extra == null || !extra.getStringOr("id", "").equals("PET")) return;

		try {
			JsonObject pet = JsonParser.parseString(extra.getStringOr("petInfo", "{}")).getAsJsonObject();
			if (!pet.has("exp") || !pet.has("tier") || !pet.has("type")) return;
			String type = pet.get("type").getAsString();
			float xp = pet.get("exp").getAsFloat();
			var rarity = PetInfoOverlay.Rarity.valueOf(pet.get("tier").getAsString());
			var upgraded = rarity.nextRarity();

			String current = "Current pet level: " +
				PetLeveling.getPetLevelingForPet(type, rarity).getPetLevel(xp).getCurrentLevel();
			String next = null;
			if (upgraded != null && !menu.getSlot(22).getItem().is(Items.BARRIER)) {
				next = "Upgraded pet level: " +
					PetLeveling.getPetLevelingForPet(type, upgraded).getPetLevel(xp).getCurrentLevel();
			}

			var font = Minecraft.getInstance().font;
			int left = screen.leftPos - 30 - Math.max(font.width(current), next == null ? 0 : font.width(next));
			g.nextStratum();
			g.text(font, current, left, screen.topPos + 25, 0xffffd700, false);
			if (next != null) g.text(font, next, left, screen.topPos + 45, 0xffffd700, false);
		} catch (RuntimeException ignored) {
			// familier au format inattendu : rien a afficher
		}
	}
}
