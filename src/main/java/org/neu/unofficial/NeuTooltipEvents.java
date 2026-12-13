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

package org.neu.unofficial;

import io.github.moulberry.notenoughupdates.ItemPriceInformation;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.listener.ItemTooltipExtras;
import io.github.moulberry.notenoughupdates.listener.RngMeterTooltip;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Ajoute les prix BIN / Bazaar aux infobulles d'items (equivalent de l'ItemTooltipEvent de l'original). */
public final class NeuTooltipEvents {
	private NeuTooltipEvents() {}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> {
				ItemTooltipExtras.scrollWheel(sy);
				return true;
			}));
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			if (io.github.moulberry.notenoughupdates.miscfeatures.EnchantingSolvers.hideTooltip(stack) && !lines.isEmpty()
					&& !lines.get(0).getString().trim().replaceAll("\\(#.+\\)$", "").trim().contains(" ")) {
				lines.clear();
				return;
			}
			var customData = io.github.moulberry.notenoughupdates.miscgui.itemcustomization.ItemCustomizeManager.getDataForItem(stack);
			if (customData != null && customData.customName != null && !customData.customName.isEmpty() && !lines.isEmpty()) {
				lines.set(0, Utils.legacy((customData.customNamePrefix == null ? "" : customData.customNamePrefix)
					+ io.github.moulberry.notenoughupdates.miscgui.itemcustomization.ItemCustomizeManager.formatName(customData.customName)));
			}
			try {
				io.github.moulberry.notenoughupdates.miscfeatures.item.enchants.EnchantStyleCustomizer.INSTANCE.onItemTooltip(stack, lines);
			} catch (Exception e) {
				e.printStackTrace();
			}
			try {
				io.github.moulberry.notenoughupdates.miscfeatures.DungeonChestProfit.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.HotmDesires.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.TrophyRewards.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.GardenNpcPrices.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.PowerStoneStatsDisplay.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneFavourites.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneContactHelper.onTooltip(stack, lines);
			} catch (Exception e) {
				e.printStackTrace();
			}
			var neu = NotEnoughUpdates.INSTANCE;
			if (neu == null || neu.manager == null || neu.config == null) return;
			String internalName = neu.manager.getInternalNameForItem(stack);
			if (internalName == null) return;
			io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionHelperOverlay.onTooltip(stack, lines);
			boolean skyblock = neu.hasSkyblockScoreboard();
			if (skyblock) {
				try {
					ItemTooltipExtras.apply(stack, lines, internalName);
					RngMeterTooltip.apply(stack, lines, internalName);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
			var reforge = ReforgeStoneStats.linesFor(lines.stream().map(Component::getString).toList(), internalName);
			if (reforge != null) {
				int at = reforge.index();
				for (String line : reforge.lines()) lines.add(at++, Utils.legacy(line));
			}
			if (neu.config.tooltipTweaks.showPriceInfoInvItem) {

			List<String> text = new ArrayList<>(lines.size() + 4);
			for (Component c : lines) text.add(c.getString());
			int before = text.size();
			ItemPriceInformation.addToTooltip(text, internalName, stack);
			for (int i = before; i < text.size(); i++) lines.add(Utils.legacy(text.get(i)));
			}
			if (skyblock && !lines.isEmpty()) {
				ItemTooltipExtras.scroll(lines);
			}
		});
	}
}
