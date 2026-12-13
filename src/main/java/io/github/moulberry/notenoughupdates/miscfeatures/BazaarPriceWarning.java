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
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.core.util.render.RenderUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Demande confirmation avant un achat instantane au Bazaar plus cher que la limite reglee. */
public class BazaarPriceWarning {
	private static final Pattern PRICE = Pattern.compile("Price: ([0-9.,]+) coins");

	private static int containerId = -1;
	private static int slot = -1;
	private static double price;
	private static String itemName;
	private static List<String> tooltip;
	private static boolean redispatching = false;

	private static ContainerScreen chest() {
		return Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs ? cs : null;
	}

	private static boolean shouldShow() {
		var cs = chest();
		if (cs == null || cs.getMenu().containerId != containerId) containerId = -1;
		return containerId != -1;
	}

	/** Appele depuis MultiPlayerGameMode.handleContainerInput ; true = annuler le clic. */
	public static boolean onContainerInput(int menuId, int slotNum) {
		if (redispatching) return false;
		// la fenetre est ouverte : aucun autre clic ne doit partir vers le menu
		if (shouldShow()) return true;
		var neu = NotEnoughUpdates.INSTANCE;
		var cs = chest();
		if (cs == null || !neu.hasSkyblockScoreboard() || cs.getMenu().containerId != menuId) return false;
		var slots = cs.getMenu().slots;
		if (slots.size() < 17 || slotNum < 0 || slotNum >= slots.size()) return false;

		// memes ecrans que l'original : la case 16 distingue la page d'achat instantane
		ItemStack sign = slots.get(16).getItem();
		String signId = BuiltInRegistries.ITEM.getKey(sign.getItem()).getPath();
		boolean customAmount = (signId.endsWith("_sign") || signId.equals("redstone_block")) &&
			!Utils.cleanColour(sign.getHoverName().getString()).equals("Custom Amount");
		String title = Utils.cleanColour(cs.getTitle().getString());
		if (customAmount && !title.contains("How many do you want?") && !title.contains("Confirm Instant Buy")) return false;

		ItemStack stack = slots.get(slotNum).getItem();
		if (stack.isEmpty()) return false;
		var lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
		if (lore.isEmpty() || !Utils.cleanColour(lore.get(lore.size() - 1).getString()).equals("Click to buy now!")) return false;

		double found = -1;
		List<String> lines = new ArrayList<>();
		lines.add(LegacyText.toLegacy(stack.getHoverName()));
		for (var line : lore) {
			lines.add(LegacyText.toLegacy(line));
			Matcher m = PRICE.matcher(Utils.cleanColour(line.getString()));
			if (found < 0 && m.matches()) {
				try {
					found = Double.parseDouble(m.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
				}
			}
		}
		double limit = neu.config.bazaarTweaks.bazaarOverpayWarning;
		if (limit < 1 || found <= limit) return false;

		containerId = menuId;
		slot = slotNum;
		price = found;
		itemName = lines.size() > 1 ? lines.get(1) : lines.get(0);
		tooltip = lines;
		return true;
	}

	private static void confirm() {
		var mc = Minecraft.getInstance();
		if (chest() != null && mc.gameMode != null && mc.player != null) {
			redispatching = true;
			try {
				mc.gameMode.handleContainerInput(containerId, slot, 0, ContainerInput.PICKUP, mc.player);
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
		center(g, "Are you SURE?", width / 2, height / 2 - 45 + 10, 0xffff4040, false);

		String nameLine = "\u00a77[ \u00a7r" + itemName + "\u00a77 ]";
		center(g, nameLine, width / 2, height / 2 - 45 + 25, 0xffffffff, false);
		String cost = price > 999 ? Utils.shortNumberFormat(price, 0) : "" + (long) price;
		center(g, "will cost you \u00a76" + cost + "\u00a7r coins", width / 2, height / 2 - 45 + 34, 0xffa0a0a0, false);

		RenderUtils.drawFloatingRectDark(width / 2 - 43, height / 2 + 23, 40, 16, false);
		RenderUtils.drawFloatingRectDark(width / 2 + 3, height / 2 + 23, 40, 16, false);
		center(g, "\u00a7a[Y]es", width / 2 - 23, height / 2 + 27, 0xff00ff00, true);
		center(g, "\u00a7c[N]o", width / 2 + 23, height / 2 + 27, 0xffff0000, true);

		int w = font.width(nameLine);
		if (mouseX >= width / 2 - w / 2 && mouseX <= width / 2 + w / 2 &&
			mouseY >= height / 2 - 45 + 20 && mouseY <= height / 2 - 45 + 34) {
			Utils.drawHoveringText(tooltip, mouseX, mouseY, width, height, -1);
		}
	}

	public static boolean mouseClick(double mx, double my) {
		if (!shouldShow()) return false;
		var mc = Minecraft.getInstance();
		int width = mc.getWindow().getGuiScaledWidth();
		int height = mc.getWindow().getGuiScaledHeight();
		boolean onButtons = my >= height / 2 + 23 && my <= height / 2 + 23 + 16;
		if (onButtons && mx >= width / 2 - 43 && mx <= width / 2 - 3) {
			confirm();
			containerId = -1;
		} else if (onButtons && mx >= width / 2 + 3 && mx <= width / 2 + 43 ||
			mx < width / 2 - 90 || mx > width / 2 + 90 || my < height / 2 - 45 || my > height / 2 + 45) {
			containerId = -1;
		}
		return true;
	}

	public static boolean key(int key) {
		if (!shouldShow()) return false;
		if (key == Keyboard.KEY_Y || key == Keyboard.KEY_RETURN) confirm();
		containerId = -1;
		return true;
	}
}
