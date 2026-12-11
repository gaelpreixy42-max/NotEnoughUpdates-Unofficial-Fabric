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
import io.github.moulberry.notenoughupdates.core.config.KeybindHelper;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/** Contacts favoris de l'Abiphone : surbrillance, filtre « favoris uniquement » et bascule par Maj-clic. */
public class AbiphoneFavourites {
	private static long lastClick = 0L;

	private static final String[] ONLY_FAV = {
		"\u00a76Show only favourite contacts", "\u00a77Non favourite contacts are hidden.",
		"\u00a77Only favourite contacts can be called.", "\u00a78This is a NEU feature and not made by hypixel.",
		" ", "\u00a7eClick to show all contacts!"};
	private static final String[] ALL = {
		"\u00a7aShow all contacts", "\u00a77Favourite contacts are marked \u00a76orange\u00a77.",
		"\u00a77All contacts can be called.", "\u00a78This is a NEU feature and not made by hypixel.",
		" ", "\u00a7eClick to show only favourite contacts!"};

	private static ContainerScreen screen() {
		return Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs ? cs : null;
	}

	private static boolean isWrongInventory() {
		var cs = screen();
		if (cs == null || !NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()
			|| !NotEnoughUpdates.INSTANCE.config.misc.abiphoneFavourites) return true;
		String name = Utils.getOpenChestName();
		if (name == null || name.equals("Abiphone Shop")) return true;
		if (!(name.startsWith("Abiphone ") || name.equals("A\u24B7iphone"))) return true;
		if (cs.getMenu().slots.size() > 13) {
			ItemStack check = cs.getMenu().getSlot(13).getItem();
			if (!check.isEmpty() && check.getHoverName().getString().contains("Abiphone ")) return true;
		}
		return false;
	}

	private static boolean isContact(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore == null) return false;
		for (var line : lore.lines()) {
			String s = line.getString();
			if (s.equals("Left-click to call!") || s.equals("Click to call!")) return true;
		}
		return false;
	}

	private static boolean isPane(ItemStack s) {
		return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("_stained_glass_pane");
	}

	private static List<String> favourites() {
		NEUConfig.HiddenProfileSpecific p = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		return p != null ? p.abiphoneFavouriteContacts : new ArrayList<>();
	}

	private static boolean onlyFavourites() {
		NEUConfig.HiddenProfileSpecific p = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		return p != null && p.abiphoneShowOnlyFavourites;
	}

	private static String cleanName(ItemStack s) {
		return Utils.cleanColour(s.getHoverName().getString());
	}

	private static void toggleFavourite(String rawName, String name) {
		if (favourites().contains(name)) {
			favourites().remove(name);
			Utils.addChatMessage("\u00a7e[NEU] Removed \u00a7r" + rawName + " \u00a7efrom your favourite contacts!");
		} else {
			favourites().add(name);
			Utils.addChatMessage("\u00a7e[NEU] Added \u00a7r" + rawName + " \u00a7eto your favourite contacts!");
		}
	}

	private static boolean isToggleSlot(Slot slot) {
		var cs = screen();
		return cs != null && slot != null && slot.container == cs.getMenu().getContainer()
			&& slot.index > 2 && slot.index < 6 && isPane(slot.getItem());
	}

	public static void onTooltip(ItemStack stack, List<Component> lines) {
		if (isWrongInventory() || lines.isEmpty()) return;
		var cs = screen();

		// Bouton de bascule (a la place des vitres)
		if (cs.hoveredSlot != null && cs.hoveredSlot.getItem() == stack && isToggleSlot(cs.hoveredSlot)) {
			lines.clear();
			for (String l : onlyFavourites() ? ONLY_FAV : ALL) lines.add(Utils.legacy(l));
			return;
		}

		if (!isContact(stack)) return;
		String rawName = stack.getHoverName().getString();
		String name = Utils.cleanColour(rawName);

		if (onlyFavourites()) {
			if (!favourites().contains(name)) {
				lines.clear();
				return;
			}
			lines.removeIf(c -> c.getString().contains("Right-click to remove!"));
			return;
		}

		int index = lines.size() - 1;
		if (favourites().contains(name)) {
			lines.set(0, Utils.legacy(rawName + " \u00a7f- \u00a76Favourite"));
			lines.add(index, Utils.legacy("\u00a7eShift-click to remove from the favourites!"));
		} else {
			lines.add(index, Utils.legacy("\u00a7eShift-click to add to the favourites!"));
		}

		if (KeybindHelper.isKeyPressed(NotEnoughUpdates.INSTANCE.manager.keybindFavourite.getKeyCode())
			&& System.currentTimeMillis() > lastClick + 500) {
			toggleFavourite(rawName, name);
			lastClick = System.currentTimeMillis();
		}
	}

	/** Appele depuis MultiPlayerGameMode.handleContainerInput ; true = annuler le clic. */
	public static boolean onContainerInput(int containerId, int slotNum, int buttonNum, ContainerInput input) {
		if (isWrongInventory()) return false;
		var cs = screen();
		if (cs.getMenu().containerId != containerId || slotNum < 0 || slotNum >= cs.getMenu().slots.size()) return false;
		Slot slot = cs.getMenu().getSlot(slotNum);
		ItemStack stack = slot.getItem();
		if (stack.isEmpty()) return false;

		if (isToggleSlot(slot)) {
			if (System.currentTimeMillis() > lastClick + 200) {
				NEUConfig.HiddenProfileSpecific p = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
				if (p != null) {
					p.abiphoneShowOnlyFavourites = !onlyFavourites();
					lastClick = System.currentTimeMillis();
				}
			}
			return true;
		}
		if (!isContact(stack)) return false;

		int clickType = input == ContainerInput.QUICK_MOVE ? 1 : input == ContainerInput.PICKUP ? 0 : -1;
		if (clickType < 0) return false;
		String rawName = stack.getHoverName().getString();
		String name = Utils.cleanColour(rawName);

		if (clickType == 0 && buttonNum == 1 && !onlyFavourites()) return false; // permet de retirer le contact
		if (clickType == 0 && buttonNum == 0 && (!onlyFavourites() || favourites().contains(name))) return false; // appel
		if (clickType == 1 && !onlyFavourites()) toggleFavourite(rawName, name);
		return true;
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		if (isWrongInventory() || !(screen instanceof ContainerScreen cs)) return;
		boolean only = onlyFavourites();
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container != cs.getMenu().getContainer()) continue;
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) continue;
			int x = screen.leftPos + slot.x;
			int y = screen.topPos + slot.y;

			if (isToggleSlot(slot)) {
				g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
				g.item(new ItemStack(only ? Items.DIAMOND : Items.EMERALD), x, y);
				continue;
			}
			if (!isContact(stack)) continue;
			boolean fav = favourites().contains(cleanName(stack));
			if (only && !fav) g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
			else if (!only && fav) g.fill(x, y, x + 16, y + 16, 0x80FFA500);
		}
	}
}
