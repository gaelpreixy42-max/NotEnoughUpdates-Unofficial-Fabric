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
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.core.util.render.RenderUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Confirmation avant de supprimer un preset de parcelle (« Plot Modification »). */
public class PresetWarning {
	private static boolean showWarning = false;
	private static String presetName = null;
	private static int presetSlot = -1;
	private static boolean redispatching = false;

	private static boolean shouldPerformCheck() {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
			showWarning = false;
			return false;
		}
		String name = Utils.getOpenChestName();
		if (name != null && name.startsWith("Plot Modification: ")) return true;
		showWarning = false;
		return false;
	}

	public static boolean shouldShow() {
		return shouldPerformCheck() && showWarning;
	}

	/** Appele depuis MultiPlayerGameMode.handleContainerInput ; true = annuler le clic. */
	public static boolean onContainerInput(int containerId, int slotNum, int buttonNum, ContainerInput input) {
		if (redispatching || !shouldPerformCheck() || !NotEnoughUpdates.INSTANCE.config.garden.presetDeleteWarning) return false;
		if (slotNum < 0 || buttonNum == 0) return false;
		if (!(Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs) || cs.getMenu().containerId != containerId) return false;
		if (slotNum >= cs.getMenu().slots.size()) return false;

		ItemStack clicked = cs.getMenu().getSlot(slotNum).getItem();
		if (clicked.isEmpty()) return false;
		ItemLore lore = clicked.get(DataComponents.LORE);
		if (lore == null || lore.lines().isEmpty()) return false;
		String last = lore.lines().get(lore.lines().size() - 1).getString();
		if (last.contains("Right-Click to delete!")) {
			showWarning = true;
			presetName = clicked.getHoverName().getString();
			presetSlot = slotNum;
			return true;
		}
		return false;
	}

	private static void makeClick() {
		if (presetSlot == -1) return;
		var mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof ContainerScreen cs && mc.gameMode != null && mc.player != null) {
			redispatching = true;
			try {
				mc.gameMode.handleContainerInput(cs.getMenu().containerId, presetSlot, 1, ContainerInput.PICKUP, mc.player);
			} finally {
				redispatching = false;
			}
		}
		presetSlot = -1;
	}

	public static void render(GuiGraphicsExtractor g) {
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
		center(g, "\u00a77[ \u00a7r" + presetName + "\u00a77 ]", width / 2, height / 2 - 45 + 23, 0xffffffff, false);
		center(g, "Continue removing this preset?", width / 2, height / 2 - 45 + 48, 0xffa0a0a0, false);
		RenderUtils.drawFloatingRectDark(width / 2 - 43, height / 2 + 23, 40, 16, false);
		RenderUtils.drawFloatingRectDark(width / 2 + 3, height / 2 + 23, 40, 16, false);
		center(g, "\u00a7a[Y]es", width / 2 - 23, height / 2 + 27, 0xff00ff00, true);
		center(g, "\u00a7c[N]o", width / 2 + 23, height / 2 + 27, 0xffff0000, true);
	}

	private static void center(GuiGraphicsExtractor g, String text, int cx, int y, int colour, boolean shadow) {
		var font = Minecraft.getInstance().font;
		g.text(font, text, cx - font.width(text) / 2, y, colour, shadow);
	}

	/** Clic souris pendant l'avertissement ; true = evenement consomme. */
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

	/** Touche pendant l'avertissement ; true = evenement consomme. */
	public static boolean key(int key) {
		if (!shouldShow()) return false;
		if (key == Keyboard.KEY_Y || key == Keyboard.KEY_RETURN) makeClick();
		showWarning = false;
		return true;
	}
}
