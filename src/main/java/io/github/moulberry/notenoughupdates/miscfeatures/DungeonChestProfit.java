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
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Gain ou perte d'un coffre de recompenses de donjon, affiche a cote, dans le titre ou dans l'info-bulle. */
public class DungeonChestProfit {
	private static final Identifier IMAGE = Identifier.parse("notenoughupdates:dungeon_chest_worth.png");
	private static final Pattern ESSENCE = Pattern.compile("^(\\w+) Essence x(\\d+)$");

	private record Line(String name, double value) {}

	/** total < 0 : un prix manque, voir missing. */
	private record Result(double total, double profit, String missing, double kismet, List<Line> items) {}

	private static String mayor = "";
	private static long mayorFetched;

	private static List<String> lore(ItemStack stack) {
		List<String> out = new ArrayList<>();
		for (var line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			out.add(Utils.cleanColour(line.getString()));
		}
		return out;
	}

	private static boolean isRewardButton(ItemStack stack) {
		return !stack.isEmpty() && Utils.cleanColour(stack.getHoverName().getString()).endsWith("Open Reward Chest");
	}

	private static ContainerScreen chest() {
		if (!(Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs)) return null;
		var menu = cs.getMenu();
		return menu.slots.size() > 50 && isRewardButton(menu.getSlot(31).getItem()) ? cs : null;
	}

	private static double bazaar(String internal, String key) {
		JsonObject info = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(internal);
		return info != null && info.has(key) ? info.get(key).getAsDouble() : -1;
	}

	private static double auctionAverage(String internal) {
		JsonObject info = NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAuctionInfo(internal);
		if (info == null) return -1;
		if (info.has("clean_price")) return info.get("clean_price").getAsDouble();
		return info.has("price") && info.has("count") ? info.get("price").getAsDouble() / info.get("count").getAsDouble() : -1;
	}

	private static double worth(String internal) {
		var auctions = NotEnoughUpdates.INSTANCE.manager.auctionManager;
		double price = -1;
		if (auctions.getBazaarInfo(internal) != null) price = Math.max(0, bazaar(internal, "curr_sell"));
		if (internal.equals("RECOMBOBULATOR_3000") && price < 5_000_000) return 5_000_000;
		if (price >= 0) return price;
		int type = NotEnoughUpdates.INSTANCE.config.dungeons.profitType;
		price = type == 1 ? auctions.getItemAvgBin(internal) : type == 2 ? auctionAverage(internal) : auctions.getLowestBin(internal);
		if (price <= 0) price = auctions.getLowestBin(internal);
		if (price <= 0) price = auctions.getItemAvgBin(internal);
		if (price <= 0) price = auctionAverage(internal);
		return price;
	}

	private static Result calculate(ContainerScreen cs) {
		var neu = NotEnoughUpdates.INSTANCE;
		var cfg = neu.config.dungeons;
		var menu = cs.getMenu();

		double cost = 0;
		List<String> button = lore(menu.getSlot(31).getItem());
		int at = button.indexOf("Cost") + 1;
		if (at == 0) at = 6;
		if (button.size() > at) {
			String digits = button.get(at).replaceAll("[^0-9]", "");
			if (!digits.isEmpty()) cost = Double.parseDouble(digits);
			String next = button.size() > at + 1 ? button.get(at + 1) : "";
			if (cfg.useChestKeyCost && (button.get(at).contains("Dungeon Chest Key") || next.contains("Dungeon Chest Key"))) {
				cost += Math.max(0, bazaar("DUNGEON_CHEST_KEY", "curr_buy"));
			}
		}

		double total = 0;
		String missing = null;
		List<Line> items = new ArrayList<>();
		for (int i = 10; i <= 16; i++) {
			ItemStack item = menu.getSlot(i).getItem();
			if (item.isEmpty() || BuiltInRegistries.ITEM.getKey(item.getItem()).getPath().endsWith("glass_pane")) continue;
			List<String> itemLore = lore(item);
			if (itemLore.stream().anyMatch(line -> line.contains("Soulbound"))) continue;
			String name = LegacyText.toLegacy(item.getHoverName());

			Matcher essence = ESSENCE.matcher(Utils.cleanColour(name));
			if (cfg.useEssenceCostFromBazaar && essence.matches()) {
				double price = bazaar("ESSENCE_" + essence.group(1).toUpperCase(Locale.ROOT), "curr_sell");
				if (price >= 0) {
					price *= Integer.parseInt(essence.group(2));
					items.add(new Line(name, price));
					total += price;
				}
				continue;
			}

			String internal = neu.manager.getInternalNameForItem(item);
			if (internal == null) continue;
			internal = internal.replace("\u00CD", "I").replace("\u0130", "I");
			double price = worth(internal);
			if (price < 0) {
				missing = internal;
				continue;
			}
			if (Utils.cleanColour(name).equals("Enchanted Book") && !itemLore.isEmpty()) name = "\u00a79" + itemLore.get(0);
			items.add(new Line(name, price));
			total += price;
		}
		if (missing != null) total = -1;

		double kismet = 0;
		double profit = total - cost;
		if (cfg.useKismetOnDungeonProfit &&
			lore(menu.getSlot(50).getItem()).stream().anyMatch(line -> line.contains("You already rerolled a chest!"))) {
			kismet = Math.max(0, bazaar("KISMET_FEATHER", "curr_buy"));
			profit -= kismet;
		}
		return new Result(total, profit, missing, kismet, items);
	}

	private static String coins(double value) {
		return String.format(Locale.US, "%,d", Math.round(value));
	}

	private static String profitText(Result r) {
		if (r.total() < 0) return "\u00a7eCan't find price: " + r.missing();
		return (r.profit() >= 0 ? "\u00a72+" : "\u00a7c-") + coins(Math.abs(r.profit())) + " coins";
	}

	/** AH fermee sous Derpy : les prix ne sont plus fiables. Liste publique des maires, sans cle API. */
	private static boolean derpy() {
		long now = System.currentTimeMillis();
		if (now - mayorFetched > 30 * 60_000) {
			mayorFetched = now;
			NotEnoughUpdates.INSTANCE.manager.apiUtils.request()
				.url("https://api.hypixel.net/v2/resources/skyblock/election")
				.requestJson()
				.thenAccept(json -> {
					if (json != null && json.has("mayor")) mayor = json.getAsJsonObject("mayor").get("name").getAsString();
				});
		}
		return "Derpy".equals(mayor);
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		var neu = NotEnoughUpdates.INSTANCE;
		var cfg = neu.config.dungeons;
		if (cfg.profitDisplayLoc > 1 || !neu.hasSkyblockScoreboard()) return;
		ContainerScreen cs = chest();
		if (cs == null || screen != cs) return;
		Result r = calculate(cs);

		g.nextStratum();
		Utils.beginFrame(g);
		if (cfg.profitDisplayLoc == 1) {
			if (r.total() < 0) return;
			String text = profitText(r);
			g.text(Minecraft.getInstance().font, text,
				screen.leftPos + screen.imageWidth - 5 - Minecraft.getInstance().font.width(text), screen.topPos + 5, 0xffffffff, true);
			return;
		}

		int left = screen.leftPos + screen.imageWidth + 4;
		int x = left + 10;
		int y = screen.topPos;
		Utils.bindTexture(IMAGE);
		Utils.drawTexturedRect(left, y, 180, 101, 0, 180 / 256f, 0, 101 / 256f, 9728);
		Utils.renderAlignedString(r.total() >= 0 ? "\u00a7eValue (BIN): " : "\u00a7eCan't find price: ",
			r.total() >= 0 ? "\u00a76" + coins(r.total()) + " coins" : r.missing(), x, y + 14, 160);
		int line = 24;
		if (r.kismet() > 0) {
			Utils.renderAlignedString("\u00a7eKismet Feather: ", "\u00a7c" + coins(r.kismet()) + " coins", x, y + line, 160);
			line += 10;
		}
		if (r.total() >= 0) Utils.renderAlignedString("\u00a7eProfit/Loss: ", profitText(r), x, y + line, 160);
		line += 5;
		for (Line item : r.items()) {
			line += 10;
			Utils.renderAlignedString(item.name(), "\u00a72" + coins(item.value()), x, y + line, 160);
		}
		if (cfg.shouldWarningDerpy && derpy()) {
			Utils.drawStringScaled("\u00a7c\u00a7lMayor Derpy active!", x, y + 85, true, 0, 1.3f);
		}
	}

	/** Affichage « Lore » : les lignes sont ajoutees au bouton « Open Reward Chest ». */
	public static void onTooltip(ItemStack stack, List<Component> lines) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu.config.dungeons.profitDisplayLoc != 2 || !neu.hasSkyblockScoreboard() || !isRewardButton(stack)) return;
		ContainerScreen cs = chest();
		if (cs == null) return;
		Result r = calculate(cs);
		lines.add(Utils.legacy(""));
		if (r.total() >= 0) lines.add(Utils.legacy("\u00a7eValue (BIN): \u00a76" + coins(r.total()) + " coins"));
		lines.add(Utils.legacy(r.total() >= 0 ? "\u00a7eProfit/Loss: " + profitText(r) : profitText(r)));
	}
}
