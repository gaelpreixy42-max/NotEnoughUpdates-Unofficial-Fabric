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
package io.github.moulberry.notenoughupdates.overlays;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;

public class RecipeSearchOverlay extends SearchOverlayScreen {
	public RecipeSearchOverlay() {
		this.guiType = GuiType.RECIPE;
	}

	public static boolean shouldReplace() {
		return org.neu.unofficial.SearchBridge.isActive(RecipeSearchOverlay.class);
	}

	/** Clic sur le bouton Search Recipes du menu /recipes. Retourne vrai si le clic est consomme. */
	public static boolean onSlotClick(Slot slot, int button) {
		RecipeSearchOverlay probe = new RecipeSearchOverlay();
		var stack = slot.getItem();
		int index = slot.getContainerSlot();
		if (probe.enableSearchOverlay() && (index == 50 || index == 51) && !stack.isEmpty() &&
			nameOf(stack).equals("\u00a7aSearch Recipes") &&
			net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_sign")) {
			NotEnoughUpdates.INSTANCE.openGui(new org.neu.unofficial.gui.SearchHostScreen(probe));
			return true;
		}
		return false;
	}

	@Override
	public boolean enableSearchOverlay() { // active le bouton dans /recipes, pas tout l overlay
		return NotEnoughUpdates.INSTANCE.config.recipeTweaks.enableSearchOverlay;
	}

	public boolean shouldAddPickaxe() {
		return NotEnoughUpdates.INSTANCE.config.recipeTweaks.addPickaxeStack;
	}

	@Override
	public ArrayList<String> previousSearches() {
		return NotEnoughUpdates.INSTANCE.config.hidden.previousRecipeSearches;
	}

	@Override
	public int searchHistorySize() {
		return NotEnoughUpdates.INSTANCE.config.recipeTweaks.recipeSearchHistorySize;
	}

	@Override
	public boolean showPastSearches() {
		return NotEnoughUpdates.INSTANCE.config.recipeTweaks.showPastSearches;
	}

	@Override
	public boolean escFullClose() {
		return NotEnoughUpdates.INSTANCE.config.recipeTweaks.escFullClose;
	}

	@Override
	public boolean keepPreviousSearch() {
		return NotEnoughUpdates.INSTANCE.config.recipeTweaks.keepPreviousSearch;
	}

	@Override
	public GuiType currentGuiType() {
		return GuiType.RECIPE;
	}
}
