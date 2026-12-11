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
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.core.util.render.RenderUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Avertit avant de mettre un objet en vente BIN a un prix tres different du BIN le plus bas. */
public class AuctionBINWarning {
	private static final Pattern ITEM_PRICE_REGEX = Pattern.compile("Item price: ([0-9,]+) coins");

	private static boolean showWarning = false;
	private static List<String> sellingTooltip;
	private static String sellingName;
	private static long sellingPrice;
	private static long lowestPrice;
	private static int sellStackAmount;
	private static boolean redispatching = false;

	private static boolean shouldPerformCheck() {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
			sellingTooltip = null;
			showWarning = false;
			return false;
		}
		String name = Utils.getOpenChestName();
		if (name != null && name.startsWith("Create BIN Auction")) return true;
		sellingTooltip = null;
		showWarning = false;
		return false;
	}

	public static boolean shouldShow() {
		return shouldPerformCheck() && showWarning;
	}

	/** Appele depuis MultiPlayerGameMode.handleContainerInput ; true = annuler le clic. */
	public static boolean onContainerInput(int containerId, int slotNum) {
		if (redispatching || slotNum != 29 || !shouldPerformCheck()) return false;
		var mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof ContainerScreen cs) || cs.getMenu().containerId != containerId) return false;
		if (cs.getMenu().slots.size() <= 31) return false;

		sellingPrice = -1;
		ItemStack priceStack = cs.getMenu().getSlot(31).getItem();
		if (!priceStack.isEmpty()) {
			Matcher m = ITEM_PRICE_REGEX.matcher(priceStack.getHoverName().getString());
			if (m.matches()) {
				try {
					sellingPrice = Long.parseLong(m.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
				}
			}
		}

		ItemStack sellStack = cs.getMenu().getSlot(13).getItem();
		if (sellStack.isEmpty()) return false;
		String internalname = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(sellStack);
		sellStackAmount = sellStack.getCount();
		if (internalname == null) return false;

		JsonObject info = NotEnoughUpdates.INSTANCE.manager.getItemInformation().get(internalname);
		sellingName = info == null || !info.has("displayname") ? internalname : info.get("displayname").getAsString();

		sellingTooltip = new ArrayList<>();
		for (var c : sellStack.getTooltipLines(Item.TooltipContext.EMPTY, mc.player, TooltipFlag.NORMAL)) {
			sellingTooltip.add(LegacyText.toLegacy(c));
		}

		var ah = NotEnoughUpdates.INSTANCE.config.ahTweaks;
		lowestPrice = NotEnoughUpdates.INSTANCE.manager.auctionManager.getLowestBin(internalname);
		if (lowestPrice <= 0) lowestPrice = (long) NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAvgBin(internalname);

		float undercut = Math.max(0, Math.min(1, 1 - ah.warningThreshold / 100));
		float overcut = Math.max(0, Math.min(1, 1 - ah.overcutWarningThreshold / 100));
		if (lowestPrice == -1) return false;

		if (ah.underCutWarning && sellingPrice > 0 && lowestPrice > 0 && sellingPrice < sellStackAmount * lowestPrice * undercut) {
			showWarning = true;
			return true;
		}
		if (ah.overCutWarning && sellingPrice > 0 && lowestPrice > 0 && sellingPrice > sellStackAmount * lowestPrice * (overcut + 1)) {
			showWarning = true;
			return true;
		}
		return false;
	}

	private static void makeClick() {
		var mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof ContainerScreen cs && mc.gameMode != null && mc.player != null) {
			redispatching = true;
			try {
				mc.gameMode.handleContainerInput(cs.getMenu().containerId, 29, 0, ContainerInput.PICKUP, mc.player);
			} finally {
				redispatching = false;
			}
		}
	}

	private static void center(GuiGraphicsExtractor g, String text, int cx, int y, int colour, boolean shadow) {
		var font = Minecraft.getInstance().font;
		g.text(font, text, cx - font.width(text) / 2, y, colour, shadow);
	}

	public static void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (!shouldShow()) return;
		var mc = Minecraft.getInstance();
		int width = mc.getWindow().getGuiScaledWidth();
		int height = mc.getWindow().getGuiScaledHeight();
		var font = mc.font;

		g.nextStratum();
		g.fill(0, 0, width, height, 0x80000000);
		Utils.beginFrame(g);
		RenderUtils.drawFloatingRectDark(width / 2 - 90, height / 2 - 45, 180, 90);
		g.text(font, "\u00a7lNEU", width / 2 + 90 - font.width("\u00a7lNEU") - 3, height / 2 - 45 + 4, 0xff000000, false);
		center(g, "Are you SURE?", width / 2, height / 2 - 45 + 8, 0xffff4040, false);

		long total = lowestPrice * sellStackAmount;
		String lowestStr = total > 999 ? Utils.shortNumberFormat(total, 0) : "" + total;
		String sellingStr = sellingPrice > 999 ? Utils.shortNumberFormat(sellingPrice, 0) : "" + sellingPrice;
		String sellLine = "\u00a77[ \u00a7r" + sellingName + "\u00a77 ]";

		center(g, sellLine, width / 2, height / 2 - 45 + 23, 0xffffffff, false);
		center(g, lowestPrice > 0 ? "has a lowest BIN of \u00a76" + lowestStr + "\u00a7r coins" : "\u00a7cWarning: No lowest BIN found!",
			width / 2, height / 2 - 45 + 32, 0xffa0a0a0, false);

		long buyPercentage = 0;
		boolean isALoss = true;
		if (total > 0) {
			if (sellingPrice > total) {
				buyPercentage = sellingPrice * 100 / total;
				isALoss = false;
			} else if (sellingPrice < total) {
				buyPercentage = 100 - sellingPrice * 100 / total;
				if (buyPercentage <= 0) buyPercentage = 1;
			}
		}
		center(g, "Continue selling it for", width / 2, height / 2 - 45 + 48, 0xffa0a0a0, false);
		center(g, "\u00a76" + sellingStr + "\u00a7r coins?" + (lowestPrice > 0
				? "(\u00a7" + (isALoss ? "c-" : "a+") + (buyPercentage >= 100 ? buyPercentage - 100 : buyPercentage) + "%\u00a7r)" : ""),
			width / 2, height / 2 - 45 + 57, 0xffa0a0a0, false);

		RenderUtils.drawFloatingRectDark(width / 2 - 43, height / 2 + 23, 40, 16, false);
		RenderUtils.drawFloatingRectDark(width / 2 + 3, height / 2 + 23, 40, 16, false);
		center(g, "\u00a7a[Y]es", width / 2 - 23, height / 2 + 27, 0xff00ff00, true);
		center(g, "\u00a7c[N]o", width / 2 + 23, height / 2 + 27, 0xffff0000, true);

		if (sellingTooltip != null) {
			int w = font.width(sellLine);
			if (mouseX >= width / 2 - w / 2 && mouseX <= width / 2 + w / 2
				&& mouseY >= height / 2 - 45 + 20 && mouseY <= height / 2 - 45 + 30) {
				Utils.drawHoveringText(sellingTooltip, mouseX, mouseY, width, height, -1);
			}
		}
	}

	public static boolean mouseClick(double mx, double my) {
		if (!shouldShow()) return false;
		var mc = Minecraft.getInstance();
		int width = mc.getWindow().getGuiScaledWidth();
		int height = mc.getWindow().getGuiScaledHeight();
		if (my >= height / 2 + 23 && my <= height / 2 + 23 + 16) {
			if (mx >= width / 2 - 43 && mx <= width / 2 - 3) makeClick();
			showWarning = false;
		}
		if (mx < width / 2 - 90 || mx > width / 2 + 90 || my < height / 2 - 45 || my > height / 2 + 45) showWarning = false;
		return true;
	}

	public static boolean key(int key) {
		if (!shouldShow()) return false;
		if (key == Keyboard.KEY_Y || key == Keyboard.KEY_RETURN) makeClick();
		showWarning = false;
		return true;
	}
}
