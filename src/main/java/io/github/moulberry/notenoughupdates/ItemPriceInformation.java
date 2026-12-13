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

package io.github.moulberry.notenoughupdates;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.auction.APIManager;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import io.github.moulberry.notenoughupdates.compat.EnumChatFormatting;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import net.minecraft.world.item.ItemStack;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public class ItemPriceInformation {
	private static File file;
	private static HashSet<String> auctionableItems;
	private static Gson gson;
	private static final NumberFormat format = new DecimalFormat("#,##0.#", new DecimalFormatSymbols(Locale.US));
	public static String STACKSIZE_OVERRIDE = "NEU_STACKSIZE_OVERRIDE";

	private static final Pattern SACK_STORED_AMOUNT = Pattern.compile(
		".*Stored: §.(?<amount>[\\d,]+)§.\\/.*");

	private static final Pattern GEMSTONE_STORED_AMOUNT = Pattern.compile(
		".*Amount: §.(?<amount>[\\d,]+)");

	private static final Pattern COMPOSTER_STORED_AMOUNT = Pattern.compile(
		".*Compost Available: §.(?<amount>[\\d,]+)");

	private static final Pattern BAZAAR_STORED_AMOUNT = Pattern.compile(
		".*(?:Offer|Order) amount: §.(?<amount>[\\d,]+)§.x");

	public static void addToTooltip(List<String> tooltip, String internalName, ItemStack stack) {
		addToTooltip(tooltip, internalName, stack, true);
	}

/** Cout en essence de la prochaine etoile de donjon (ou de la « dungeonisation »). */
private static void addEssenceCost(List<String> tooltip, String internalname, ItemStack stack) {
	var costs = io.github.moulberry.notenoughupdates.util.Constants.ESSENCECOSTS;
	if (costs == null || !costs.has(internalname) || stack == null) return;
	var itemCosts = costs.get(internalname).getAsJsonObject();
	String essence = itemCosts.get("type").getAsString();

	var extra = io.github.moulberry.notenoughupdates.util.ItemUtils.extraAttributes(stack);
	int stars = extra == null ? -1 : extra.getIntOr("upgrade_level", extra.getIntOr("dungeon_item_level", -1));
	if (stars == -1) {
		int dungeonize = itemCosts.has("dungeonize") ? itemCosts.get("dungeonize").getAsInt() : 0;
		if (dungeonize > 0) tooltip.add("\u00a7e\u00a7lDungeonize Cost: \u00a76\u00a7l" + dungeonize + " " + essence);
		return;
	}

	String next = "" + (stars + 1);
	if (!itemCosts.has(next)) return;
	tooltip.add("\u00a7e\u00a7lUpgrade to " + io.github.moulberry.notenoughupdates.util.Utils.getStarsString(stars + 1) +
		"\u00a7e\u00a7l: \u00a76\u00a7l" + itemCosts.get(next).getAsInt() + " " + essence);
	if (!itemCosts.has("items") || !itemCosts.get("items").getAsJsonObject().has(next)) return;
	if (!NotEnoughUpdates.INSTANCE.config.tooltipTweaks.alwaysShowRequiredItems &&
		!net.minecraft.client.Minecraft.getInstance().hasControlDown()) {
		tooltip.add("\u00a78[CTRL to show required items]");
		return;
	}
	tooltip.add("\u00a7e\u00a7lRequired Items:");
	for (var element : itemCosts.get("items").getAsJsonObject().get(next).getAsJsonArray()) {
		String item = element.getAsString();
		int colon = item.indexOf(':');
		if (item.contains("\u00a7") || colon < 0) {
			tooltip.add("  - " + item);
			continue;
		}
		String id = item.substring(0, colon);
		String amount = item.substring(colon + 1);
		if (id.equals("SKYBLOCK_COIN")) {
			tooltip.add("  - \u00a76" + amount + " Coins");
			continue;
		}
		var json = NotEnoughUpdates.INSTANCE.manager.getItemInformation().get(id);
		if (json != null && json.has("displayname")) {
			tooltip.add("  - " + json.get("displayname").getAsString() + "\u00a78 x" + amount);
		}
	}
}

public static void init(File saveLocation, Gson neuGson) {
		file = saveLocation;
		gson = neuGson;
		if (file.exists()) {
			try (
				BufferedReader reader = new BufferedReader(new InputStreamReader(
					new FileInputStream(file),
					StandardCharsets.UTF_8
				))
			) {
				auctionableItems = gson.fromJson(reader, HashSet.class);
			} catch (Exception ignored) {
			}
		}
	}

	public static void updateAuctionableItemsList() {
		Set<String> items = NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAuctionInfoKeySet();
		if (!items.isEmpty()) {
			auctionableItems = (HashSet<String>) items;
			try (
				BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
					new FileOutputStream(file),
					StandardCharsets.UTF_8
				))
			) {
				//noinspection ResultOfMethodCallIgnored
				file.createNewFile();
				writer.write(gson.toJson(items));
			} catch (IOException ignored) {
			}
		}
	}

	public static void addToTooltip(List<String> tooltip, String internalname, ItemStack stack, boolean useStackSize) {
		if (NotEnoughUpdates.INSTANCE.config.tooltipTweaks.disablePriceKey &&
			!Keyboard.isKeyDown(NotEnoughUpdates.INSTANCE.config.tooltipTweaks.disablePriceKeyKeybind)) {
			return;
		}
		if (internalname.equals("SKYBLOCK_MENU")) {
			return;
		}
		JsonObject auctionInfo = NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAuctionInfo(internalname);
		JsonObject bazaarInfo = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(internalname);
		double lowestBinAvg = NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAvgBin(internalname);

		double lowestBin = NotEnoughUpdates.INSTANCE.manager.auctionManager.getLowestBin(internalname);
		APIManager.CraftInfo craftCost = NotEnoughUpdates.INSTANCE.manager.auctionManager.getCraftCost(internalname);
		boolean bazaarItem = bazaarInfo != null;

		boolean auctionItem = !bazaarItem;
		boolean auctionInfoErrored = auctionInfo == null && lowestBin < 0;
		if (auctionItem) {
			long currentTime = System.currentTimeMillis();
			long lastUpdate = NotEnoughUpdates.INSTANCE.manager.auctionManager.getLastLowestBinUpdateTime();
			//check if info is older than 10 minutes
			if (currentTime - lastUpdate > 600 * 1000 && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
				tooltip.add(EnumChatFormatting.RED + "[NEU] Price info is outdated.");
				tooltip.add(EnumChatFormatting.RED + "It will be updated again as soon as possible.");
			}
		}

		int shiftStackMultiplier = useStackSize && stack.getCount() > 1 ? stack.getCount() : stack.getMaxStackSize();
		int stackMultiplier = 1;
		boolean foundMulti = false;
		for (int i = 1; i < tooltip.size(); i++) {
			if (foundMulti) break;
			for (Pattern pattern : new Pattern[]{SACK_STORED_AMOUNT, GEMSTONE_STORED_AMOUNT, COMPOSTER_STORED_AMOUNT, BAZAAR_STORED_AMOUNT}) {
				java.util.regex.Matcher matcher = pattern.matcher(tooltip.get(i));
				if (matcher.matches()) {
					String amountString = matcher.group("amount").replace(",", "");
					try {
						int parsedValue = Integer.parseInt(amountString);
						if (parsedValue != 0) {
							shiftStackMultiplier = parsedValue;
							foundMulti = true;
						}
					} catch (NumberFormatException e) {
						e.printStackTrace();
					}
				}
			}
		}
		boolean shiftPressed = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT);
		if (shiftPressed) {
			stackMultiplier = shiftStackMultiplier;
		}
		boolean added = false;
		if (bazaarItem) {
			List<Integer> lines = NotEnoughUpdates.INSTANCE.config.tooltipTweaks.priceInfoBaz;
			//values = {"", "Buy", "Sell", "Buy (Insta)", "Sell (Insta)", "Raw Craft Cost", "Instabuys (Hourly)", "Instasells (Hourly)", "Instabuys (Daily)", "Instasells (Daily)", "Instabuys (Weekly)", "Instasells (Weekly)"}
			for (int lineId : lines) {
				switch (lineId) {
					case 0:
						if (bazaarInfo.has("avg_buy")) {
							if (!added) {
								tooltip.add("");
								if (!shiftPressed)
									tooltip.add(EnumChatFormatting.DARK_GRAY + "[SHIFT show x" + shiftStackMultiplier + "]");
								added = true;
							}
							double bazaarBuyPrice = bazaarInfo.get("avg_buy").getAsFloat() * stackMultiplier;
							tooltip.add(formatPrice("Bazaar Buy: ", bazaarBuyPrice));
						}
						break;
					case 1:
						if (bazaarInfo.has("avg_sell")) {
							if (!added) {
								tooltip.add("");
								if (!shiftPressed)
									tooltip.add(EnumChatFormatting.DARK_GRAY + "[SHIFT show x" + shiftStackMultiplier + "]");
								added = true;
							}
							double bazaarSellPrice = bazaarInfo.get("avg_sell").getAsDouble() * stackMultiplier;
							tooltip.add(formatPrice("Bazaar Sell: ", bazaarSellPrice));
						}
						break;
					case 2:
						if (bazaarInfo.has("curr_buy")) {
							if (!added) {
								tooltip.add("");
								if (!shiftPressed)
									tooltip.add(EnumChatFormatting.DARK_GRAY + "[SHIFT show x" + shiftStackMultiplier + "]");
								added = true;
							}
							double bazaarInstantBuyPrice = bazaarInfo.get("curr_buy").getAsFloat() * stackMultiplier;
							tooltip.add(formatPrice("Bazaar Insta-Buy: ", bazaarInstantBuyPrice));
						}
						break;
					case 3:
						if (bazaarInfo.has("curr_sell")) {
							if (!added) {
								tooltip.add("");
								if (!shiftPressed)
									tooltip.add(EnumChatFormatting.DARK_GRAY + "[SHIFT show x" + shiftStackMultiplier + "]");
								added = true;
							}
							double bazaarInstantSellPrice = bazaarInfo.get("curr_sell").getAsFloat() * stackMultiplier;
							tooltip.add(formatPrice("Bazaar Insta-Sell: ", bazaarInstantSellPrice));
						}
						break;
					case 4:
						if (craftCost != null && craftCost.fromRecipe) {
							if (craftCost.craftCost == 0) {
								continue;
							}
							if (!added) {
								tooltip.add("");
								added = true;
							}
							double cost = craftCost.craftCost;
							if (shiftPressed) cost = cost * shiftStackMultiplier;
							tooltip.add(formatPrice("Raw Craft Cost: ", cost));
						}
						break;
					case 5:
						if (bazaarInfo.has("instabuys_hourly")) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD +
								"Insta-Buys (Hourly): " +
								EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
								format.format(bazaarInfo.get("instabuys_hourly").getAsFloat()));
						}
						break;
					case 6:
						if (bazaarInfo.has("instasells_hourly")) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD +
								"Insta-Sells (Hourly): " +
								EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
								format.format(bazaarInfo.get("instasells_hourly").getAsFloat()));
						}
						break;
					case 7:
						if (bazaarInfo.has("instabuys_daily")) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD +
								"Insta-Buys (Daily): " +
								EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
								format.format(bazaarInfo.get("instabuys_daily").getAsFloat()));
						}
						break;
					case 8:
						if (bazaarInfo.has("instasells_daily")) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD +
								"Insta-Sells (Daily): " +
								EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
								format.format(bazaarInfo.get("instasells_daily").getAsFloat()));
						}
						break;
					case 9:
						if (bazaarInfo.has("instabuys_weekly")) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD +
								"Insta-Buys (Weekly): " +
								EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
								format.format(bazaarInfo.get("instabuys_weekly").getAsFloat()));
						}
						break;
					case 10:
						if (bazaarInfo.has("instasells_weekly")) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD +
								"Insta-Sells (Weekly): " +
								EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
								format.format(bazaarInfo.get("instasells_weekly").getAsFloat()));
						}
						break;
				}
			}

		} else if (auctionItem && !auctionInfoErrored) {
			List<Integer> lines = NotEnoughUpdates.INSTANCE.config.tooltipTweaks.priceInfoAuc;


			for (int lineId : lines) {
				switch (lineId) {
					case 0:
						if (lowestBin > 0) {
							if (!added) {
								tooltip.add("");
								added = true;
							}
							tooltip.add(formatPrice("Lowest BIN: ", lowestBin));
						}
						break;
					case 1:
						if (auctionInfo != null) {
							if (!added) {
								tooltip.add("");
								added = true;
							}

							if (auctionInfo.has("clean_price")) {
								double cleanPrice = auctionInfo.get("clean_price").getAsDouble();
								tooltip.add(formatPrice("AH Price (Clean): ", cleanPrice));
							} else {
								double auctionPrice = auctionInfo.get("price").getAsDouble() / auctionInfo.get("count").getAsFloat();
								tooltip.add(formatPrice("AH Price: ", auctionPrice));
							}

						}
						break;
					case 2:
						if (auctionInfo != null) {
							if (!added) {
								tooltip.add("");
								added = true;
							}
							if (auctionInfo.has("clean_price")) {
								tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD + "AH Sales (Clean): " +
									EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
									(auctionInfo.get("clean_sales").getAsFloat() < 2 ?
										format.format(auctionInfo.get("clean_sales").getAsFloat()) + " sale/day"
										:
											format.format(auctionInfo.get("clean_sales").getAsFloat()) + " sales/day"));
							} else {
								tooltip.add(EnumChatFormatting.YELLOW.toString() + EnumChatFormatting.BOLD + "AH Sales: " +
									EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
									(auctionInfo.get("sales").getAsFloat() < 2 ? format.format(auctionInfo.get("sales").getAsFloat()) +
										" sale/day"
										: format.format(auctionInfo.get("sales").getAsFloat()) +
											" sales/day"));
							}
						}
						break;
					case 3:
						if (craftCost != null && craftCost.fromRecipe) {
							if (craftCost.craftCost == 0) {
								continue;
							}
							if (!added) {
								tooltip.add("");
								added = true;
							}
							tooltip.add(formatPrice("Raw Craft Cost: ", craftCost.craftCost));
						}
						break;
					case 4:
						if (lowestBinAvg > 0) {
							if (!added) {
								tooltip.add("");
								added = true;
							}
							tooltip.add(formatPrice("AVG Lowest BIN: ", lowestBinAvg));
						}
						break;
					case 5:
						addEssenceCost(tooltip, internalname, stack);
						break;
				}
			}

		} else if (NotEnoughUpdates.INSTANCE.config.tooltipTweaks.rawCraft && craftCost != null && craftCost.fromRecipe) {
			if (craftCost.craftCost != 0) {
				double cost = craftCost.craftCost;
				cost = cost * stackMultiplier;
				added = true;
				tooltip.add("");
				tooltip.add(formatPrice("Raw Craft Cost: ", cost));
			}
		} else if (auctionInfoErrored && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()
			&& NotEnoughUpdates.INSTANCE.manager.auctionManager.getLowestBinKeySet().isEmpty()) {
			// Message seulement si AUCUN prix n'a ete charge ; un objet sans prix n'affiche rien.
			String message = EnumChatFormatting.RED.toString() + EnumChatFormatting.BOLD + "[NEU] API is down";
			if (auctionableItems != null && !auctionableItems.isEmpty()) {
				if (auctionableItems.contains(internalname)) {
					tooltip.add(message);
				}
			} else {
				tooltip.add(message + " and no item data is cached");
			}
		}
		Double npcSellPrice = io.github.moulberry.notenoughupdates.util.hypixelapi.HypixelItemAPI.getNPCSellPrice(internalname);
		if (NotEnoughUpdates.INSTANCE.config.tooltipTweaks.npcSellPrice && npcSellPrice != null && npcSellPrice != 0) {
			if (!added)
				tooltip.add("");
			tooltip.add(formatPrice("NPC Sell Price: ", npcSellPrice * stackMultiplier));
		}
	}

	private static String formatPrice(String label, double price) {
		boolean shortNumber = NotEnoughUpdates.INSTANCE.config.tooltipTweaks.shortNumberFormatPrices;
		String number = (shortNumber && price > 1000
			? Utils.shortNumberFormat(price, 0)
			: price > 5 && Integer.MAX_VALUE > price ? format.format((int) price) : format.format(price));
		return "§e§l" + label + "§6§l" + number + " coins";
	}

}
