/*
 * Copyright (C) 2022 NotEnoughUpdates contributors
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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscgui;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;

/** Boutons d'inventaire (port de la partie boutons de RenderListener) : rendu, infobulle et execution des commandes. */
public final class InventoryButtonsHandler {
	private InventoryButtonsHandler() {}

	private static final Identifier EDITOR = Identifier.parse("notenoughupdates:invbuttons/editor.png");

	private static final Set<String> dungeonMenuSet = new HashSet<>(Arrays.asList(
		"Spirit Leap",
		"Revive A Teammate",
		"Click in order!",
		"Click the button on time!",
		"Correct all the panes!",
		"Change all to same color!"
	));

	private static final NavigableSet<String> dungeonMenuStartsWithSet = new TreeSet<>(Arrays.asList(
		"What starts with",
		"Select all the"
	));

	private static NEUConfig.InventoryButton buttonHovered = null;
	private static long buttonHoveredMillis = 0;

	/** Rectangle de bouton : x, y, largeur, hauteur. */
	public record Rect(int x, int y, int w, int h) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}
	}

	private static boolean isInDungeonMenu(String chestName) {
		if (!SBInfo.getInstance().isInDungeon) return false;
		String nearestStartsWith = dungeonMenuStartsWithSet.floor(chestName);
		return dungeonMenuSet.contains(chestName) ||
			(nearestStartsWith != null && chestName.startsWith(nearestStartsWith));
	}

	public static void iterateButtons(AbstractContainerScreen<?> gui, BiConsumer<NEUConfig.InventoryButton, Rect> accept) {
		var cfg = NotEnoughUpdates.INSTANCE.config;
		if (gui == null || !cfg.inventoryButtons.enableInventoryButtons ||
			(cfg.inventoryButtons.hideInDungeonMenus && isInDungeonMenu(gui.getTitle().getString()))) {
			return;
		}
		// une autre fenetre NEU est ouverte a cote de l'inventaire : pas de boutons (ni rendu, ni clic)
		var overlay = NotEnoughUpdates.INSTANCE.overlay;
		if (io.github.moulberry.notenoughupdates.miscfeatures.AuctionProfit.isRendering()
			|| io.github.moulberry.notenoughupdates.miscfeatures.DungeonNpcProfitOverlay.isRendering()
			|| (overlay != null && overlay.getActiveInfoPane() != null)) {
			return;
		}
		List<NEUConfig.InventoryButton> buttons = new ArrayList<>(cfg.hidden.inventoryButtons);
		for (NEUConfig.InventoryButton button : buttons) {
			if (!button.isActive()) continue;
			if (button.playerInvOnly && !(gui instanceof InventoryScreen)) continue;
			int x = gui.leftPos + button.x + (button.anchorRight ? gui.imageWidth : 0);
			int y = gui.topPos + button.y + (button.anchorBottom ? gui.imageHeight : 0);
			// les boutons recouverts par le panneau du Minion Helper sont pousses a sa droite
			int right = gui.leftPos + gui.imageWidth;
			if (io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionHelperOverlay.active(gui) && x + 18 > right && x < right + 172 && y + 18 > gui.topPos && y < gui.topPos + 128) {
				x += 172;
			}
			accept.accept(button, new Rect(x, y, 18, 18));
		}
	}

	public static void render(AbstractContainerScreen<?> gui, int mouseX, int mouseY) {
		iterateButtons(gui, (button, pos) -> {
			Utils.bindTexture(EDITOR);
			Utils.drawTexturedRect(
				pos.x(), pos.y(), 18, 18,
				button.backgroundIndex * 18 / 256f,
				(button.backgroundIndex * 18 + 18) / 256f,
				18 / 256f,
				36 / 256f,
				1
			);
			if (button.icon != null && !button.icon.trim().isEmpty()) {
				GuiInvButtonEditor.renderIcon(button.icon, pos.x() + 1, pos.y() + 1);
			}
		});

		final boolean[] hovering = {false};
		iterateButtons(gui, (button, pos) -> {
			if (!pos.contains(mouseX, mouseY)) return;
			hovering[0] = true;
			long now = System.currentTimeMillis();
			if (buttonHovered != button) {
				buttonHoveredMillis = now;
				buttonHovered = button;
			}
			if (now - buttonHoveredMillis <= NotEnoughUpdates.INSTANCE.config.inventoryButtons.tooltipDelay) return;
			String command = button.command.trim();
			if (!command.startsWith("/")) command = "/" + command;
			Utils.drawHoveringText(List.of("\u00a77" + command), mouseX, mouseY);
		});
		if (!hovering[0]) buttonHovered = null;
	}

	/**
	 * @return true si le clic doit etre annule (bouton touche, ou item tenu par le curseur comme dans l'original)
	 */
	public static boolean mouseClick(AbstractContainerScreen<?> gui, double mouseX, double mouseY, boolean pressed) {
		var mc = Minecraft.getInstance();
		boolean[] cancel = {false};
		iterateButtons(gui, (button, pos) -> {
			if (cancel[0] || !pos.contains(mouseX, mouseY)) return;
			if (mc.player == null) return;
			if (mc.player.containerMenu.getCarried().isEmpty()) {
				int clickType = NotEnoughUpdates.INSTANCE.config.inventoryButtons.clickType;
				if ((clickType == 0 && pressed) || (clickType == 1 && !pressed)) {
					String command = button.command.trim();
					if (!command.startsWith("/")) command = "/" + command;
					NotEnoughUpdates.INSTANCE.sendChatMessage(command);
				}
			} else {
				cancel[0] = true;
			}
		});
		return cancel[0];
	}
}
