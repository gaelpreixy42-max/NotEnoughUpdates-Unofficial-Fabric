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

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.ItemResolutionQuery;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.jetbrains.annotations.Nullable;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Panneau de rentabilite des coffres de donjon (menu de Croesus). */
public class DungeonNpcProfitOverlay {
	private static final Identifier IMAGE = Identifier.parse("notenoughupdates:dungeon_chest_worth.png");

	private static final Pattern CHEST_NAME = Pattern.compile(".+ Catacombs - Flo.*");
	private static final Pattern ESSENCE = Pattern.compile("^(?<type>\\w+) Essence x(?<amount>\\d+)$");
	private static final Pattern ENCHANTED_BOOK = Pattern.compile("^Enchanted Book \\((?<name>.*)\\)");
	private static final Map<Integer, DungeonChest> chestProfits = new HashMap<>();
	private static List<DungeonChest> ordered = new ArrayList<>();

	private static boolean isPane(ItemStack s) {
		return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("_stained_glass_pane");
	}

	private static @Nullable ContainerScreen overview() {
		if (!NotEnoughUpdates.INSTANCE.config.dungeons.croesusProfitOverlay) return null;
		if (!(Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs)) return null;
		if (!CHEST_NAME.matcher(Utils.cleanColour(cs.getTitle().getString())).matches()) return null;
		return cs;
	}

	public static boolean isRendering() {
		return NotEnoughUpdates.INSTANCE.config.dungeons.croesusProfitOverlay && !chestProfits.isEmpty();
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mx, int my) {
		ContainerScreen cs = overview();
		if (cs == null || screen != cs) {
			chestProfits.clear();
			return;
		}
		if (cs.getMenu().slots.size() > 11) {
			ItemStack s = cs.getMenu().getSlot(11).getItem();
			if (!s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals("filled_map")) {
				chestProfits.clear();
				return;
			}
		}
		var cfg = NotEnoughUpdates.INSTANCE.config.dungeons;

		// Analyse (une seule fois par emplacement) puis surbrillance du meilleur coffre
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container != cs.getMenu().getContainer()) continue;
			DungeonChest chest = getPotentialChest(slot);
			if (cfg.croesusHighlightHighestProfit && chest != null && chest.shouldHighlight && slot.index == chest.slot) {
				int x = screen.leftPos + slot.x, y = screen.topPos + slot.y;
				g.fill(x, y, x + 16, y + 16, 0x6000FF00);
			}
		}

		int a = screen.leftPos + screen.imageWidth + 4;
		g.nextStratum();
		Utils.beginFrame(g);
		Utils.bindTexture(IMAGE);
		Utils.drawTexturedRect(a, screen.topPos, 180, 101, 0, 180 / 256f, 0, 101 / 256f, 9728);

		for (int i = 0; i < ordered.size(); i++) {
			DungeonChest c = ordered.get(i);
			int x = screen.leftPos + screen.imageWidth + 14;
			int y = screen.topPos + 6 + i * 10;
			Utils.renderAlignedString(c.name,
				c.profit > 0 ? "\u00a7a" + Utils.shortNumberFormat(c.profit, 0) : "\u00a7c-" + Utils.shortNumberFormat(-c.profit, 0),
				x, y, 160);
			if (Utils.isWithinRect(mx, my, x, y, 160, 10)) {
				int w = Minecraft.getInstance().getWindow().getGuiScaledWidth();
				int h = Minecraft.getInstance().getWindow().getGuiScaledHeight();
				Utils.drawHoveringText(c.lore, mx, my, w, h, -1);
			}
		}
	}

	private static @Nullable DungeonChest getPotentialChest(Slot slot) {
		if (!chestProfits.containsKey(slot.index)) updatePotentialChest(slot.getItem(), slot);
		return chestProfits.get(slot.index);
	}

	private static void updatePotentialChest(ItemStack stack, Slot slot) {
		if (stack.isEmpty() || isPane(stack)) return;
		ItemLore itemLore = stack.get(DataComponents.LORE);
		if (itemLore == null || itemLore.lines().isEmpty()) return;
		List<String> lore = new ArrayList<>();
		for (var c : itemLore.lines()) lore.add(Utils.cleanColour(c.getString()));
		if (!"Contents".equals(lore.get(0))) return;

		DungeonChest chest = new DungeonChest();
		chest.slot = slot.index;
		chest.name = LegacyText.toLegacy(stack.getHoverName());
		var cfg = NotEnoughUpdates.INSTANCE.config.dungeons;
		List<SkyblockItem> items = new ArrayList<>();
		boolean isInCost = false;
		int counter = -1;
		for (String s : lore) {
			counter++;
			if ("Contents".equals(s) || s.isEmpty() || "Can't open another chest!".equals(s)
				|| "Already opened!".equals(s) || "Click to open!".equals(s)) continue;
			if ("Cost".equals(s)) {
				isInCost = true;
				continue;
			}
			if (isInCost) {
				if (s.endsWith(" Coins")) {
					int ws = s.indexOf(' ');
					if (ws != -1) {
						try {
							chest.costToOpen = Integer.parseInt(s.substring(0, ws).replace(",", ""));
						} catch (NumberFormatException ignored) {
						}
					}
				} else if (s.equals("FREE")) {
					chest.costToOpen = 0;
				}
				if (cfg.useChestKeyCost && lore.size() > counter + 1) {
					String next = lore.get(counter + 1);
					if (s.contains("Dungeon Chest Key") || next.contains("Dungeon Chest Key")) {
						JsonObject key = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo("DUNGEON_CHEST_KEY");
						if (key != null && key.has("curr_buy")) {
							chest.costToOpen += key.get("curr_buy").getAsFloat();
						}
					}
				}
				break;
			}
			SkyblockItem item = SkyblockItem.fromLoreEntry(s);
			if (item != null) items.add(item);
		}
		chest.items = items;
		if (chest.costToOpen != -1) {
			chest.calculateProfitAndBuildLore();
			chestProfits.put(slot.index, chest);
		}
		ordered = chestProfits.values().stream()
			.sorted(cfg.croesusSortByProfit
				? Comparator.comparing(DungeonChest::getProfit).reversed()
				: Comparator.comparing((DungeonChest c) -> c.slot))
			.collect(Collectors.toList());
		chestProfits.values().forEach(c -> c.shouldHighlight = false);
		chestProfits.values().stream().max(Comparator.comparing(DungeonChest::getProfit)).ifPresent(c -> c.shouldHighlight = true);
	}

	private static class DungeonChest {
		List<SkyblockItem> items = new ArrayList<>();
		List<String> lore;
		int costToOpen = -1;
		String name;
		int slot;
		boolean shouldHighlight;
		double profit;

		double getProfit() {
			return profit;
		}

		void calculateProfitAndBuildLore() {
			profit = 0d;
			lore = new ArrayList<>();
			lore.add(name);
			for (SkyblockItem item : items) {
				double cost = item.calculateCost();
				profit += cost;
				lore.add("\u00a7b - " + item.getDisplayName() + "\u00a7r \u00a7a" + Utils.shortNumberFormat(cost, 0));
			}
			lore.add("");
			profit -= costToOpen;
			lore.add("\u00a7bCost to open: \u00a7c" + Utils.shortNumberFormat(costToOpen, 0));
			lore.add("\u00a7bTotal profit: " + (profit > 0 ? "\u00a7a" + Utils.shortNumberFormat(profit, 0)
				: "\u00a7c-" + Utils.shortNumberFormat(-profit, 0)));
		}
	}

	private static class SkyblockItem {
		final String internalName;
		final int amount;

		SkyblockItem(String internalName, int amount) {
			this.internalName = internalName;
			this.amount = amount;
		}

		static @Nullable SkyblockItem fromLoreEntry(String line) {
			Matcher essence = ESSENCE.matcher(line);
			Matcher book = ENCHANTED_BOOK.matcher(line);
			if (book.matches()) {
				String enchant = ItemResolutionQuery.resolveEnchantmentByName(book.group("name"));
				return enchant == null ? null : new SkyblockItem(enchant, 1);
			} else if (essence.matches() && NotEnoughUpdates.INSTANCE.config.dungeons.useEssenceCostFromBazaar) {
				String internal = "ESSENCE_" + essence.group("type").toUpperCase(Locale.ROOT);
				if (!NotEnoughUpdates.INSTANCE.manager.isValidInternalName(internal)) return null;
				return new SkyblockItem(internal, Integer.parseInt(essence.group("amount")));
			}
			String trimmed = line.trim();
			String id = ItemResolutionQuery.filterInternalNameCandidates(
				ItemResolutionQuery.findInternalNameCandidatesForDisplayName(trimmed.replace("Book", "")), trimmed, true);
			if (id == null || id.equals("DUNGEON_CHEST_KEY")) return null;
			return new SkyblockItem(id, 1);
		}

		double calculateCost() {
			double price = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarOrBin(internalName, true);
			return price != -1 ? price * amount : 0d;
		}

		String getDisplayName() {
			JsonObject entry = NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery()
				.withKnownInternalName(internalName).resolveToItemListJson();
			if (entry == null) return "ERROR";
			String displayName = entry.get("displayname").getAsString();
			if ("Enchanted Book".equals(Utils.cleanColour(displayName))) {
				return entry.get("lore").getAsJsonArray().get(0).getAsString();
			}
			return displayName;
		}
	}
}
