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

package io.github.moulberry.notenoughupdates.miscgui;

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.auction.APIManager;
import io.github.moulberry.notenoughupdates.compat.CompressedStreamTools;
import io.github.moulberry.notenoughupdates.compat.NBTTagCompound;
import io.github.moulberry.notenoughupdates.compat.NBTTagList;
import io.github.moulberry.notenoughupdates.compat.ServerClick;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.neu.unofficial.util.LegacyText;
import org.neu.unofficial.util.PackTheme;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fenetre d'echange entre joueurs, concue pour eviter les arnaques (port de TradeWindow). */
public class TradeWindow {
	private static final Identifier TEXTURE = Identifier.parse("notenoughupdates:custom_trade.png");
	private static final Pattern CHECK_PATTERN = Pattern.compile("\\(([0-9]+)\\)");

	private static final int xSize = 176;
	private static final int ySize = 204;
	private static int guiLeft;
	private static int guiTop;

	private static long lastTradeMillis = -1;

	private static final long CHANGE_EXCLAM_MILLIS = 5000;

	private static Integer[] ourTradeIndexes = new Integer[16];
	private static Integer[] theirTradeIndexes = new Integer[16];
	private static String[] theirTradeOld = new String[16];
	private static Long[] theirTradeChangesMillis = new Long[16];

	public static boolean tradeWindowActive(Object screen) {
		if (!(screen instanceof ContainerScreen chest)) return false;
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return false;
		if (!NotEnoughUpdates.INSTANCE.config.tradeMenu.enableCustomTrade) return false;

		if (Utils.cleanColour(chest.getTitle().getString()).trim().startsWith("You     ")
			&& chest.getMenu().slots.size() >= 45 + 36) {
			return true;
		}

		if (lastTradeMillis != -99) {
			lastTradeMillis = -99;
			ourTradeIndexes = new Integer[16];
			theirTradeIndexes = new Integer[16];
			theirTradeOld = new String[16];
			theirTradeChangesMillis = new Long[16];
		}
		return false;
	}

	private static ItemStack stackAt(AbstractContainerScreen<?> screen, int index) {
		return screen.getMenu().getSlot(index).getItem();
	}

	private static String cleanName(ItemStack stack) {
		return Utils.cleanColour(stack.getHoverName().getString()).trim();
	}

	private static List<String> tooltip(ItemStack stack) {
		Minecraft mc = Minecraft.getInstance();
		List<String> out = new ArrayList<>();
		for (var line : stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player,
			mc.options.advancedItemTooltips ? TooltipFlag.ADVANCED : TooltipFlag.NORMAL)) {
			out.add(LegacyText.toLegacy(line));
		}
		return out;
	}

	/** Montant d'une pile « 12.5M coins », ou -1. */
	private static long coins(ItemStack stack) {
		String clean = cleanName(stack);
		if (!clean.endsWith(" coins")) return -1;
		int mult = 1;
		StringBuilder sb = new StringBuilder();
		for (int index = 0; index < clean.length(); index++) {
			char c = clean.charAt(index);
			if ("0123456789.".indexOf(c) >= 0) {
				sb.append(c);
			} else {
				if (c == 'k' || c == 'K') mult = 1000;
				else if (c == 'm' || c == 'M') mult = 1000000;
				else if (c == 'b' || c == 'B') mult = 1000000000;
				break;
			}
		}
		try {
			return (long) (Double.parseDouble(sb.toString()) * mult);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static void drawStringShadow(String str, float x, float y, int len) {
		for (int xOff = -2; xOff <= 2; xOff++) {
			for (int yOff = -2; yOff <= 2; yOff++) {
				if (Math.abs(xOff) != Math.abs(yOff)) {
					int alpha = 100 / Math.max(Math.abs(xOff), Math.abs(yOff));
					Utils.drawStringCenteredScaledMaxWidth(Utils.cleanColourNotModifiers(str),
						x + xOff / 2f, y + yOff / 2f, false, len, alpha << 24 | 0x141414);
				}
			}
		}
		Utils.drawStringCenteredScaledMaxWidth(str, x, y, false, len, 0xff404040);
	}

	private static long getPrice(String internalName) {
		APIManager auctions = NotEnoughUpdates.INSTANCE.manager.auctionManager;
		long pricePer = auctions.getLowestBin(internalName);
		if (pricePer == -1) {
			JsonObject bazaarInfo = auctions.getBazaarInfo(internalName);
			if (bazaarInfo != null && bazaarInfo.has("avg_buy")) {
				pricePer = (long) bazaarInfo.get("avg_buy").getAsDouble();
			}
		}
		if (pricePer == -1) {
			JsonObject info = auctions.getItemAuctionInfo(internalName);
			if (info != null && !auctions.isVanillaItem(internalName) && info.has("price") && info.has("count")) {
				pricePer = (long) (info.get("price").getAsDouble() / info.get("count").getAsDouble());
			}
		}
		if (pricePer == -1) {
			APIManager.CraftInfo craftCost = auctions.getCraftCost(internalName);
			if (craftCost != null) pricePer = (long) craftCost.craftCost;
		}
		return pricePer;
	}

	/** Objets contenus dans un sac a dos (ou sac a gateaux) : nom interne et nombre. */
	private static Map<String, Integer> backpackContents(ItemStack stack) {
		Map<String, Integer> out = new HashMap<>();
		var extra = ItemUtils.extraAttributes(stack);
		if (extra == null) return out;
		for (String key : extra.keySet()) {
			if (!key.endsWith("backpack_data") && !key.equals("new_year_cake_bag_data")) continue;
			byte[] bytes = extra.getByteArray(key).orElse(null);
			if (bytes == null) break;
			try {
				NBTTagCompound contents = CompressedStreamTools.readCompressed(new ByteArrayInputStream(bytes));
				NBTTagList items = contents.getTagList("i", 10);
				for (int k = 0; k < items.tagCount(); k++) {
					NBTTagCompound item = items.getCompoundTagAt(k);
					if (item.getKeySet().isEmpty()) continue;
					String name = NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery()
						.withItemNBT(item.getCompoundTag("tag")).resolveInternalName();
					if (name != null) out.merge(name, (int) item.getByte("Count"), Integer::sum);
				}
			} catch (Exception ignored) {
			}
			break;
		}
		return out;
	}

	private static long getBackpackValue(ItemStack stack) {
		long price = 0;
		for (var entry : backpackContents(stack).entrySet()) {
			long pricePer = getPrice(entry.getKey());
			if (pricePer > 0) price += pricePer * entry.getValue();
		}
		return price;
	}

	/** Les objets les plus chers d'un cote, pour le panneau « Total Value ». */
	private static class TopItems {
		final Map<String, ItemStack> stacks = new HashMap<>();
		final Map<String, Integer> counts = new HashMap<>();
		final Map<String, Long> values = new HashMap<>();
		double total = 0;

		void add(String id, ItemStack stack, long value, int count) {
			stacks.putIfAbsent(id, stack);
			values.merge(id, value, Long::sum);
			counts.merge(id, count, Integer::sum);
			total += value;
		}

		void add(ItemStack stack) {
			if (stack.isEmpty()) return;
			String id = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(stack);
			if (id == null) {
				long coins = coins(stack);
				if (coins >= 0) add("TRADE_COINS", stack, coins, 0);
				return;
			}
			long pricePer = getPrice(id);
			if (pricePer <= 0) return;
			add(id, stack, pricePer * stack.getCount(), stack.getCount());
			for (var entry : backpackContents(stack).entrySet()) {
				long price = getPrice(entry.getKey());
				ItemStack icon = price > 0 ? NotEnoughUpdates.INSTANCE.manager.createItem(entry.getKey()) : null;
				if (icon != null) add(entry.getKey(), icon, price * entry.getValue(), entry.getValue());
			}
		}

		List<String> sorted() {
			List<String> ids = new ArrayList<>(values.keySet());
			ids.sort((a, b) -> Long.compare(values.get(b), values.get(a)));
			return ids;
		}
	}

	private static String uuidOf(ItemStack stack, Map<String, Integer> displayCountMap) {
		var extra = ItemUtils.extraAttributes(stack);
		String uuid = extra == null ? "" : extra.getString("uuid").orElse("");
		if (!uuid.isEmpty()) return uuid;
		String name = stack.getHoverName().getString();
		int count = displayCountMap.merge(name, 1, Integer::sum);
		return name + ":" + (count - 1);
	}

	private static boolean over(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private static void highlight(int x, int y, int colour) {
		Utils.drawGradientRect(x, y, x + 16, y + 16, colour, colour);
	}

	private static void texture(int x, int y, int width, int height, int u, int v, int uWidth, int vHeight) {
		Utils.bindTexture(TEXTURE);
		Utils.drawTexturedRect(x, y, width, height, u / 256f, (u + uWidth) / 256f, v / 256f, (v + vHeight) / 256f);
	}

	/** Trie les emplacements d'un cote par valeur decroissante. */
	private static void sortSide(AbstractContainerScreen<?> screen, int offset, boolean ours,
								 TreeMap<Long, List<Integer>> map) {
		for (int i = 0; i < 16; i++) {
			int containerIndex = i / 4 * 9 + i % 4 + offset;
			ItemStack stack = stackAt(screen, containerIndex);
			if (stack.isEmpty()) continue;

			long price;
			String id = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(stack);
			if (id == null) {
				price = coins(stack);
			} else {
				price = getPrice(id);
				if (ours && price == -1) price = 0;
				price += getBackpackValue(stack);
			}
			map.computeIfAbsent(price, k -> new ArrayList<>()).add(containerIndex);
		}
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Minecraft mc = Minecraft.getInstance();
		int screenWidth = mc.getWindow().getGuiScaledWidth();
		int screenHeight = mc.getWindow().getGuiScaledHeight();
		guiLeft = (screenWidth - xSize) / 2;
		guiTop = (screenHeight - ySize) / 2;
		var config = NotEnoughUpdates.INSTANCE.config.tradeMenu;

		List<String> tooltipToDisplay = null;
		ItemStack stackToRender = null;

		TreeMap<Long, List<Integer>> ourTradeMap = new TreeMap<>();
		for (int i = 0; i < 16; i++) ourTradeIndexes[i] = -1;
		sortSide(screen, 0, true, ourTradeMap);

		long currentTime = System.currentTimeMillis();
		List<String> theirTradeCurrent = new ArrayList<>();
		TreeMap<Long, List<Integer>> theirTradeMap = new TreeMap<>();
		Map<String, Integer> displayCountMap = new HashMap<>();
		for (int i = 0; i < 16; i++) {
			theirTradeIndexes[i] = -1;
			if (theirTradeChangesMillis[i] == null || currentTime - theirTradeChangesMillis[i] > CHANGE_EXCLAM_MILLIS) {
				theirTradeChangesMillis[i] = -1L;
			}
			ItemStack stack = stackAt(screen, i / 4 * 9 + i % 4 + 5);
			if (!stack.isEmpty()) theirTradeCurrent.add(uuidOf(stack, displayCountMap));
		}
		sortSide(screen, 5, false, theirTradeMap);

		int ourTradeIndex = 0;
		for (var entry : ourTradeMap.descendingMap().entrySet()) {
			for (Integer index : entry.getValue()) ourTradeIndexes[ourTradeIndex++] = index;
		}

		// cote adverse : un emplacement d'ou un objet a disparu reste vide et clignote
		int maxMissing = 16 - theirTradeCurrent.size();
		int j = 0;
		for (int i = 0; i < 16; i++) {
			while (j <= 15 && (j - i < maxMissing) && theirTradeChangesMillis[j] >= 0) j++;
			j = Math.min(15, j);

			String oldUUID = theirTradeOld[i];
			if (oldUUID != null && !theirTradeCurrent.contains(oldUUID)) {
				theirTradeChangesMillis[j] = System.currentTimeMillis();
			}
			j++;
		}

		for (int i = 0; i < 16; i++) theirTradeOld[i] = null;
		int theirTradeIndex = 0;
		displayCountMap.clear();
		j = 0;
		for (var entry : theirTradeMap.descendingMap().entrySet()) {
			for (Integer index : entry.getValue()) {
				while (j <= 15 && (j - theirTradeIndex < maxMissing) && theirTradeChangesMillis[j] >= 0) j++;
				j = Math.min(15, j);

				theirTradeIndexes[j] = index;
				theirTradeOld[theirTradeIndex] = uuidOf(stackAt(screen, index), displayCountMap);
				j++;
				theirTradeIndex++;
			}
		}

		int textColour = PackTheme.textColor(0x404040);
		texture(guiLeft, guiTop, xSize, ySize, 0, 0, 176, 204);
		Utils.drawStringF(mc.player.getInventory().getDisplayName().getString(), guiLeft + 8, guiTop + 111, false, textColour);
		Utils.drawStringF("You", guiLeft + 8, guiTop + 5, false, textColour);
		String[] split = Utils.cleanColour(screen.getTitle().getString()).trim().split(" ");
		String other = split[split.length - 1];
		Utils.drawStringF(other, guiLeft + 167 - mc.font.width(other), guiTop + 5, false, textColour);

		for (int index = 0; index < 36; index++) {
			int x = guiLeft + 8 + 18 * (index % 9);
			int y = guiTop + (index < 9 ? 180 : 104 + 18 * (index / 9));
			ItemStack stack = mc.player.getInventory().getItem(index);
			if (!stack.isEmpty()) Utils.drawItemStack(stack, x, y);

			if (over(mouseX, mouseY, x - 1, y - 1, 18, 18)) {
				if (!stack.isEmpty()) stackToRender = stack;
				highlight(x, y, SlotLocking.getInstance().isSlotIndexLocked(index) ? 0x80ff8080 : 0x80ffffff);
			}
		}

		for (int i = 0; i < 16; i++) {
			int x = guiLeft + 10 + i % 4 * 18;
			int y = guiTop + 15 + i / 4 * 18;
			int containerIndex = ourTradeIndexes[i];
			ItemStack stack = containerIndex >= 0 ? stackAt(screen, containerIndex) : ItemStack.EMPTY;
			if (!stack.isEmpty()) Utils.drawItemStack(stack, x, y);
			if (over(mouseX, mouseY, x - 1, y - 1, 18, 18)) {
				if (!stack.isEmpty()) stackToRender = stack;
				highlight(x, y, 0x80ffffff);
			}
		}

		ItemStack bidStack = stackAt(screen, 36);
		if (!bidStack.isEmpty()) {
			Utils.drawItemStack(bidStack, guiLeft + 10, guiTop + 90);
			if (over(mouseX, mouseY, guiLeft + 9, guiTop + 89, 18, 18)) tooltipToDisplay = tooltip(bidStack);
		}

		ItemStack confirmStack = stackAt(screen, 39);
		if (!confirmStack.isEmpty()) {
			String confirm = cleanName(confirmStack);
			if (!confirm.equals("Trading!")) {
				if (over(mouseX, mouseY, guiLeft + 30, guiTop + 91, 51, 14)) tooltipToDisplay = tooltip(confirmStack);
				texture(guiLeft + 30, guiTop + 91, 51, 14, 0, ySize, 51, 14);

				if (!confirm.equals("Warning!") && !confirm.equals("Deal!")) lastTradeMillis = -1;

				Matcher matcher = CHECK_PATTERN.matcher(confirm);
				String label;
				boolean shadow = true;
				if (matcher.find()) {
					label = "§4Check §l" + (char) (9311 + Integer.parseInt(matcher.group(1)));
					shadow = false;
				} else if (confirm.equals("Gift!")) {
					label = "§aAccept";
				} else if (confirm.equals("Deal accepted!")) {
					label = "§aAccepted";
				} else if (lastTradeMillis > 0) {
					long delta = System.currentTimeMillis() - lastTradeMillis;
					label = delta > 2000 ? "§aAccept" : "§eTrade §l" + (char) (9312 + (2000 - delta) / 1000);
				} else {
					label = "§eTrade §l" + (char) 9314;
				}
				Utils.drawStringCentered(label, guiLeft + 56, guiTop + 99, shadow, 0xff404040);
			}
		}

		ItemStack theirConfirmStack = stackAt(screen, 41);
		if (!theirConfirmStack.isEmpty()) {
			String confirm = cleanName(theirConfirmStack);
			if (over(mouseX, mouseY, guiLeft + 95, guiTop + 91, 51, 14)) tooltipToDisplay = tooltip(theirConfirmStack);
			texture(guiLeft + 95, guiTop + 91, 51, 14, 0, ySize, 51, 14);

			String label = null;
			if (confirm.equals("Pending their confirm") || confirm.equals("Deal timer...")) label = "§ePending";
			else if (confirm.equals("Other player confirmed!")) label = "§aAccepted";
			if (label != null) Utils.drawStringCentered(label, guiLeft + 120, guiTop + 99, true, 0xff404040);
		}

		boolean changes = false;
		for (int i = 0; i < 16; i++) {
			int x = guiLeft + 96 + i % 4 * 18;
			int y = guiTop + 15 + i / 4 * 18;
			int containerIndex = theirTradeIndexes[i];
			ItemStack stack = containerIndex >= 0 ? stackAt(screen, containerIndex) : ItemStack.EMPTY;
			if (!stack.isEmpty()) Utils.drawItemStack(stack, x, y);
			changes |= theirTradeChangesMillis[i] > 0;
			if (over(mouseX, mouseY, x - 1, y - 1, 18, 18)) {
				if (!stack.isEmpty()) stackToRender = stack;
				highlight(x, y, 0x80ffffff);
			}
		}
		if (changes && currentTime % 400 > 200) {
			g.nextStratum();
			for (int i = 0; i < 16; i++) {
				if (theirTradeChangesMillis[i] > 0) {
					texture(guiLeft + 96 + i % 4 * 18, guiTop + 15 + i / 4 * 18, 16, 16, 51, 204, 16, 16);
				}
			}
		}

		if (config.customTradePrices) {
			drawPrices(screen, 0, guiLeft - 83, false);
			drawPrices(screen, 5, guiLeft + xSize + 3, true);
		}

		texture(guiLeft + xSize + 3, guiTop + ySize - 19, 17, 17, config.enableCustomTrade ? 17 : 0, 218, 17, 17);
		texture(guiLeft + xSize + 3, guiTop + ySize - 38, 17, 17, config.customTradePrices ? 17 : 0, 218, 17, 17);
		texture(guiLeft + xSize + 3, guiTop + ySize - 57, 17, 17, config.customTradePriceStyle ? 17 : 0, 218, 17, 17);

		if (over(mouseX, mouseY, guiLeft + xSize + 3, guiTop + ySize - 19, 17, 17)) {
			tooltipToDisplay = List.of("§6Enable Custom Trade Menu", "§7Use this menu instead of the default trade window");
		} else if (over(mouseX, mouseY, guiLeft + xSize + 3, guiTop + ySize - 38, 17, 17)) {
			tooltipToDisplay = List.of("§6Price Information", "§7Show the price of items on both sides");
		} else if (over(mouseX, mouseY, guiLeft + xSize + 3, guiTop + ySize - 57, 17, 17)) {
			tooltipToDisplay = List.of("§6Trade Prices Style", "§7Changes the style of the top item prices");
		}

		if (stackToRender != null) tooltipToDisplay = tooltip(stackToRender);
		if (tooltipToDisplay != null) {
			g.nextStratum();
			Utils.drawHoveringText(tooltipToDisplay, mouseX, mouseY, screenWidth, screenHeight, -1);
		}
	}

	private static void drawPrices(AbstractContainerScreen<?> screen, int offset, int left, boolean right) {
		TopItems top = new TopItems();
		for (int i = 0; i < 16; i++) top.add(stackAt(screen, i / 4 * 9 + i % 4 + offset));

		texture(left, guiTop, 80, 106, 176, 0, 80, 106);
		drawStringShadow("§6§lTotal Value", left + 40, guiTop + 11, 72);
		drawStringShadow("§6§l" + StringUtils.formatNumber(top.total), left + 40, guiTop + 21, 72);

		List<String> ids = top.sorted();
		int row = Math.max(0, 3 - ids.size());
		for (String id : ids) {
			ItemStack stack = top.stacks.get(id);
			int count = top.counts.get(id);
			String price = "§6§l" + StringUtils.formatNumber(top.values.get(id));
			if (NotEnoughUpdates.INSTANCE.config.tradeMenu.customTradePriceStyle) {
				String countText;
				if (count > 999999) countText = Math.floor(count / 10000f) / 100f + "m";
				else if (count > 999) countText = Math.floor(count / 10f) / 100f + "k";
				else countText = count > 0 ? "" + count : "";
				Utils.drawItemStackWithText(stack, left + (right ? 6 : 8), guiTop + 49 + 18 * row, countText);
				drawStringShadow(price, left + (right ? 51 : 54), guiTop + 57 + 18 * row, 52);
			} else {
				String name = LegacyText.toLegacy(stack.getHoverName());
				drawStringShadow(right ? name : name + "§7x" + count, left + 40, guiTop + 46 + 20 * row, 72);
				drawStringShadow(price, left + 40, guiTop + 56 + 20 * row, 72);
			}
			if (++row >= 3) break;
		}
	}

	/** Seul le clic gauche agit. Les clics partent au serveur sans prediction cote client. */
	public static void click(AbstractContainerScreen<?> screen, int mouseX, int mouseY, int button) {
		if (button != 0) return;
		Minecraft mc = Minecraft.getInstance();
		var config = NotEnoughUpdates.INSTANCE.config;

		for (Slot slot : screen.getMenu().slots) {
			if (slot.container != mc.player.getInventory()) continue;
			int index = slot.getContainerSlot();
			if (index < 0 || index >= 36 || !slot.hasItem()) continue;
			int x = guiLeft + 8 + 18 * (index % 9);
			int y = guiTop + (index < 9 ? 180 : 104 + 18 * (index / 9));
			if (over(mouseX, mouseY, x, y, 16, 16)) {
				if (!config.slotLocking.lockSlotsInTrade || !SlotLocking.getInstance().isSlotLocked(slot)) {
					ServerClick.left(screen.getMenu(), slot.index);
				}
				return;
			}
		}

		for (int i = 0; i < 16; i++) {
			Integer containerIndex = ourTradeIndexes[i];
			if (containerIndex == null || containerIndex < 0) continue;
			if (over(mouseX, mouseY, guiLeft + 9 + i % 4 * 18, guiTop + 14 + i / 4 * 18, 18, 18)) {
				ServerClick.left(screen.getMenu(), containerIndex);
				return;
			}
		}

		if (over(mouseX, mouseY, guiLeft + 9, guiTop + 89, 18, 18)) {
			ServerClick.left(screen.getMenu(), 36);
			return;
		}

		ItemStack confirmStack = stackAt(screen, 39);
		if (!confirmStack.isEmpty()) {
			String confirm = cleanName(confirmStack);
			if (!confirm.equals("Trading!") && over(mouseX, mouseY, guiLeft + 30, guiTop + 91, 52, 15)) {
				if ((confirm.equals("Warning!") || confirm.equals("Deal!")) && lastTradeMillis < 0) {
					lastTradeMillis = System.currentTimeMillis();
				} else if (lastTradeMillis < 0 || System.currentTimeMillis() - lastTradeMillis > 2000) {
					ServerClick.left(screen.getMenu(), 39);
					return;
				}
			}
		}

		if (over(mouseX, mouseY, guiLeft + xSize + 3, guiTop + ySize - 19, 17, 17)) {
			config.tradeMenu.enableCustomTrade = !config.tradeMenu.enableCustomTrade;
		} else if (over(mouseX, mouseY, guiLeft + xSize + 3, guiTop + ySize - 38, 17, 17)) {
			config.tradeMenu.customTradePrices = !config.tradeMenu.customTradePrices;
		} else if (over(mouseX, mouseY, guiLeft + xSize + 3, guiTop + ySize - 57, 17, 17)) {
			config.tradeMenu.customTradePriceStyle = !config.tradeMenu.customTradePriceStyle;
		}
	}

	/** Touche de verrouillage sur l'inventaire. Seul Echap traverse (pas de jet ni de barre rapide pendant l'echange). */
	public static boolean keyPressed(int key, int mouseX, int mouseY) {
		var config = NotEnoughUpdates.INSTANCE.config.slotLocking;
		if (config.enableSlotLocking && config.lockSlotsInTrade && key == config.slotLockKey) {
			for (int index = 0; index < 36; index++) {
				int x = guiLeft + 8 + 18 * (index % 9);
				int y = guiTop + (index < 9 ? 180 : 104 + 18 * (index / 9));
				if (over(mouseX, mouseY, x, y, 16, 16)) {
					SlotLocking.getInstance().toggleLock(index);
					return false;
				}
			}
		}
		return key == 256;
	}
}
