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

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.miscfeatures.CookieWarning;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class BazaarSearchOverlay extends SearchOverlayScreen {
	private static final Comparator<String> salesComparator = (o1, o2) -> {
		JsonObject bazaarInfo1 = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(o1);
		JsonObject bazaarInfo2 = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(o2);

		boolean auc1Invalid = bazaarInfo1 == null || !bazaarInfo1.has("curr_sell");
		boolean auc2Invalid = bazaarInfo2 == null || !bazaarInfo2.has("curr_sell");

		if (auc1Invalid && auc2Invalid) return o1.compareTo(o2);
		if (auc1Invalid) return 1;
		if (auc2Invalid) return -1;

		int sales1 = bazaarInfo1.get("curr_sell").getAsInt();
		int sales2 = bazaarInfo2.get("curr_sell").getAsInt();

		if (sales1 == sales2) return o1.compareTo(o2);
		if (sales1 > sales2) return -1;
		return 1;
	};

	public BazaarSearchOverlay() {
		this.guiType = GuiType.BAZAAR;
	}

	public static boolean shouldReplace() {
		return org.neu.unofficial.SearchBridge.isActive(BazaarSearchOverlay.class);
	}

	public static boolean isinBzSign(AbstractSignEditScreen screen) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return false;
		if (!NotEnoughUpdates.INSTANCE.config.bazaarTweaks.enableSearchOverlay) return false;
		if (!Utils.getLastOpenChestName().startsWith("Bazaar \u279c ")) return false;
		return isSearchSign(screen);
	}

	public static void resetIfIdle() {
		if (!NotEnoughUpdates.INSTANCE.config.bazaarTweaks.keepPreviousSearch) searchString = "";
	}

	public static boolean onSlotClick(Slot slot, int button) {
		BazaarSearchOverlay probe = new BazaarSearchOverlay();
		if (!probe.enableSearchOverlay()) return false;
		if (probe.disableClientSideGUI()) return false;
		var stack = slot.getItem();
		if (button == 1 && !stack.isEmpty()) {
			List<String> lore = ItemUtils.getLore(ItemUtils.getLegacyTag(stack));
			String clearLine = lore.size() > 4 ? lore.get(4) : null;
			if (clearLine != null && clearLine.equals("\u00a7bRight-Click to clear!")) return false;
		}
		if (!CookieWarning.hasActiveBoosterCookie()) return false;
		if (!Utils.getOpenChestName().startsWith("Bazaar \u279c")) return false;
		if (slot.getContainerSlot() == 45 && !stack.isEmpty() && nameOf(stack).equals("\u00a7aSearch") &&
			net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_sign")) {
			NotEnoughUpdates.INSTANCE.openGui(new org.neu.unofficial.gui.SearchHostScreen(probe));
			return true;
		}
		return false;
	}

	@Override
	public Comparator<String> getSearchComparator() {
		return salesComparator;
	}

	@Override
	public boolean enableSearchOverlay() {
		return NotEnoughUpdates.INSTANCE.config.bazaarTweaks.enableSearchOverlay;
	}

	@Override
	public ArrayList<String> previousSearches() {
		return NotEnoughUpdates.INSTANCE.config.hidden.previousBazaarSearches;
	}

	@Override
	public int searchHistorySize() {
		return NotEnoughUpdates.INSTANCE.config.bazaarTweaks.bzSearchHistorySize;
	}

	@Override
	public boolean showPastSearches() {
		return NotEnoughUpdates.INSTANCE.config.bazaarTweaks.showPastSearches;
	}

	@Override
	public boolean escFullClose() {
		return NotEnoughUpdates.INSTANCE.config.bazaarTweaks.escFullClose;
	}

	@Override
	public boolean keepPreviousSearch() {
		return NotEnoughUpdates.INSTANCE.config.bazaarTweaks.keepPreviousSearch;
	}

	@Override
	public GuiType currentGuiType() {
		return GuiType.BAZAAR;
	}
}
