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
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Panneau « Manage Auctions » : pieces a recuperer et valeur si tout est vendu. */
public class AuctionProfit {
	private static final Identifier IMAGE = Identifier.parse("notenoughupdates:auction_profit.png");

	public static boolean inAuctionPage() {
		if (!NotEnoughUpdates.INSTANCE.config.ahTweaks.enableAhSellValue || !NotEnoughUpdates.INSTANCE.isOnSkyblock()) return false;
		return Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs
			&& cs.getTitle().getString().equalsIgnoreCase("Manage Auctions");
	}

	private static double removeTax(double coins) {
		if (coins < 10_000_000) return coins / 1.01;
		if (coins < 100_000_000) return coins / 1.02;
		return coins / 1.025;
	}

	private static double tryParse(String s) {
		try {
			return Double.parseDouble(s.replace(",", "").trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static double coinsAfter(String line, String marker) {
		String s = line.substring(line.indexOf(marker) + marker.length());
		return tryParse(s.split("coins")[0]);
	}

	/** Le panneau est-il affiche a droite de l'inventaire ? */
	public static boolean isRendering() {
		return inAuctionPage();
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		if (!inAuctionPage()) return;
		double coinsToCollect = 0, coinsIfAllSold = 0;
		int expired = 0, unclaimed = 0;
		for (var slot : screen.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) continue;
			ItemLore lore = stack.get(DataComponents.LORE);
			if (lore == null) continue;
			boolean isBin = false;
			double check = 0;
			for (var component : lore.lines()) {
				String line = component.getString();
				if (line.contains("Buy it now: ")) {
					isBin = true;
					check += coinsAfter(line, "Buy it now: ");
				}
				if (line.contains("Top bid: ")) check += coinsAfter(line, "Top bid: ");
				if (line.contains("Sold for: ")) {
					double c = coinsAfter(line, "Sold for: ");
					if (c != 0) coinsToCollect += removeTax(c);
				}
				if (line.contains("Status: Sold!") || line.contains("Status: Ended!")) {
					if (check != 0) {
						coinsToCollect += removeTax(check);
						check = 0;
					}
					unclaimed++;
				} else if (line.contains("Status: Expired!")) {
					expired++;
				}
				if (isBin && line.contains("Ends in") && check != 0) {
					coinsIfAllSold += check;
					check = 0;
				}
			}
		}

		int a = screen.leftPos + screen.imageWidth + 4;
		int top = screen.topPos;
		g.nextStratum();
		Utils.beginFrame(g);
		Utils.bindTexture(IMAGE);
		Utils.drawTexturedRect(a, top, 180, 101, 0, 180 / 256f, 0, 101 / 256f, 9728);
		var font = Minecraft.getInstance().font;
		String tc = org.neu.unofficial.util.PackTheme.isDark() ? "\u00a7l\u00a77" : "\u00a7l\u00a78";
		g.text(font, "\u00a72" + unclaimed + "" + tc + " Unclaimed auctions", a + 6, top + 6, -1, false);
		g.text(font, "\u00a7c" + expired + "" + tc + " Expired auctions", a + 6, top + 16, -1, false);
		g.text(font, "" + tc + "Coins to collect: \u00a7r\u00a72" + Utils.shortNumberFormat(coinsToCollect, 0), a + 6, top + 32, -1, false);
		g.text(font, "" + tc + "Value if all sold: \u00a7r\u00a72" + Utils.shortNumberFormat(coinsIfAllSold, 0), a + 6, top + 42, -1, false);
	}
}
