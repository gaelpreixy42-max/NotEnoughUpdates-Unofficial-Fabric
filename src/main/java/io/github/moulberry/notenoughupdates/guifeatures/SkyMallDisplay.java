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

package io.github.moulberry.notenoughupdates.guifeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.StarCultCalculator;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.world.item.ItemStack;

/** Port de SkyMallDisplay : memorise le bonus Sky Mall du jour lu dans le chat. */
public class SkyMallDisplay {
	public static final Companion Companion = new Companion();

	public enum SkyMallPerk {
		PICKAXE_COOLDOWN("20% §6Pickaxe Ability cooldown", "DIAMOND_PICKAXE", "-20% Pickaxe Ability cooldowns."),
		MORE_POWDER("+15% more §6Powder", "MITHRIL_ORE", "Gain +15% more Powder while mining."),
		MINING_FORTUNE("+50 §6☘ Mining Fortune", "ENCHANTED_RABBIT_FOOT", "Gain +50☘ Mining Fortune."),
		MINING_SPEED("+100 §6⸕ Mining Speed", "ENCHANTED_FEATHER", "Gain +100⸕ Mining Speed."),
		MORE_GOBLINS("10x §6Goblin chance", "GOBLIN_HELMET", "10x chance to find Golden and Diamond Goblins."),
		TITANIUM_DROPS("5x §9Titanium drops", "TITANIUM_ORE", "Gain 5x Titanium drops"),
		TITANIUM_DROPS_WITH_DOT("5x §9Titanium drops", "TITANIUM_ORE", "Gain 5x Titanium drops.");

		public final String displayName, displayItemId, chatMessage;

		SkyMallPerk(String displayName, String displayItemId, String chatMessage) {
			this.displayName = displayName;
			this.displayItemId = displayItemId;
			this.chatMessage = chatMessage;
		}
	}

	private static String displayText = "";
	private static ItemStack displayItem = null;
	private static long lastUpdated = 0L;
	private static SkyMallPerk currentPerk = null;

	/** Appele pour chaque message du chat (texte sans codes de couleur). */
	public static void onChat(String unformatted) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;
		String prefix = "New buff: ";
		if (!unformatted.startsWith(prefix)) return;
		String message = unformatted.substring(prefix.length()).trim();
		for (SkyMallPerk perk : SkyMallPerk.values()) {
			if (perk.chatMessage.equals(message)) {
				currentPerk = perk;
				var manager = NotEnoughUpdates.INSTANCE.manager;
				var json = manager.getItemInformation().get(perk.displayItemId);
				if (json != null) displayItem = manager.jsonToStack(json);
				return;
			}
		}
	}

	public static class Companion {
		public String getDisplayText() {
			if (lastUpdated + 1_000 <= System.currentTimeMillis()) update();
			return displayText;
		}

		public ItemStack getDisplayItem() {
			return displayItem != null ? displayItem : net.minecraft.world.item.Items.APPLE.getDefaultInstance();
		}

		private void update() {
			long now = System.currentTimeMillis();
			long nextDay = StarCultCalculator.YEAR_0 +
				(Math.floorDiv(now - StarCultCalculator.YEAR_0, StarCultCalculator.DAY_MS) + 1) * StarCultCalculator.DAY_MS;
			displayText = (currentPerk != null ? currentPerk.displayName : "?") + " §a(" + Utils.prettyTime(nextDay - now) + ")";
			lastUpdated = now;
		}
	}
}
