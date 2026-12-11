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
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.Comparator;

public class AuctionSearchOverlay extends SearchOverlayScreen {

	private static final Comparator<String> salesComparator = (o1, o2) -> {
		JsonObject auctionInfo1 = NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAuctionInfo(o1);
		JsonObject auctionInfo2 = NotEnoughUpdates.INSTANCE.manager.auctionManager.getItemAuctionInfo(o2);

		boolean auc1Invalid = auctionInfo1 == null || !auctionInfo1.has("sales");
		boolean auc2Invalid = auctionInfo2 == null || !auctionInfo2.has("sales");

		if (auc1Invalid && auc2Invalid) return o1.compareTo(o2);
		if (auc1Invalid) return 1;
		if (auc2Invalid) return -1;

		int sales1 = auctionInfo1.get("sales").getAsInt();
		int sales2 = auctionInfo2.get("sales").getAsInt();

		if (sales1 == sales2) return o1.compareTo(o2);
		if (sales1 > sales2) return -1;
		return 1;
	};

	public AuctionSearchOverlay() {
		this.guiType = GuiType.AUCTION_HOUSE;
	}

	public static boolean shouldReplace() {
		return org.neu.unofficial.SearchBridge.isActive(AuctionSearchOverlay.class);
	}

	public static boolean isinAhSign(AbstractSignEditScreen screen) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return false;
		if (!NotEnoughUpdates.INSTANCE.config.ahTweaks.enableSearchOverlay) return false;
		String lastContainer = Utils.getLastOpenChestName();
		if (!lastContainer.equals("Auctions Browser") && !lastContainer.startsWith("Auctions: ")) return false;
		return isSearchSign(screen);
	}

	/** Reinitialise la recherche quand on n est plus dans un panneau (comme isinAhSign dans l original). */
	public static void resetIfIdle() {
		if (!NotEnoughUpdates.INSTANCE.config.ahTweaks.keepPreviousSearch) searchString = "";
	}

	/** Clic sur le bouton Search de l hotel des ventes : ouvre l overlay cote client. Retourne vrai si le clic est consomme. */
	public static boolean onSlotClick(Slot slot, int button) {
		AuctionSearchOverlay probe = new AuctionSearchOverlay();
		if (!probe.enableSearchOverlay()) return false;
		if (probe.disableClientSideGUI()) return false;
		if (button == 1) return false;
		if (!CookieWarning.hasActiveBoosterCookie()) return false;
		if (!Utils.getOpenChestName().startsWith("Auctions")) return false;
		var stack = slot.getItem();
		if (slot.getContainerSlot() == 48 && !stack.isEmpty() && nameOf(stack).equals("\u00a7aSearch") &&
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
		return NotEnoughUpdates.INSTANCE.config.ahTweaks.enableSearchOverlay;
	}

	@Override
	public ArrayList<String> previousSearches() {
		return NotEnoughUpdates.INSTANCE.config.hidden.previousAuctionSearches;
	}

	@Override
	public int searchHistorySize() {
		return NotEnoughUpdates.INSTANCE.config.ahTweaks.ahSearchHistorySize;
	}

	@Override
	public boolean showPastSearches() {
		return NotEnoughUpdates.INSTANCE.config.ahTweaks.showPastSearches;
	}

	@Override
	public boolean escFullClose() {
		return NotEnoughUpdates.INSTANCE.config.ahTweaks.escFullClose;
	}

	@Override
	public boolean keepPreviousSearch() {
		return NotEnoughUpdates.INSTANCE.config.ahTweaks.keepPreviousSearch;
	}

	@Override
	public GuiType currentGuiType() {
		return GuiType.AUCTION_HOUSE;
	}
}
