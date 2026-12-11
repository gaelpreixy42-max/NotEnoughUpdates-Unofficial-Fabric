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

package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Equivalent des accesseurs Mixin de l'original, sans mixin : dessin d'un emplacement et test de survol. */
public final class AccessorGuiContainer {
	private final AbstractContainerScreen<?> screen;

	private AccessorGuiContainer(AbstractContainerScreen<?> screen) {
		this.screen = screen;
	}

	public static AccessorGuiContainer of(Object screen) {
		return new AccessorGuiContainer((AbstractContainerScreen<?>) screen);
	}

	/** Dessine l'objet de l'emplacement a sa position propre (le decalage est applique par l'appelant). */
	public void doDrawSlot(Slot slot) {
		Utils.drawItemStack(slot.getItem().isEmpty() ? null : slot.getItem(), slot.x, slot.y);
	}

	public boolean doIsMouseOverSlot(Slot slot, int mouseX, int mouseY) {
		int mx = mouseX - screen.leftPos;
		int my = mouseY - screen.topPos;
		return mx >= slot.x - 1 && mx < slot.x + 17 && my >= slot.y - 1 && my < slot.y + 17;
	}
}
