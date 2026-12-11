package org.neu.unofficial;

import io.github.moulberry.notenoughupdates.ItemPriceInformation;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Ajoute les prix BIN / Bazaar aux infobulles d'items (equivalent de l'ItemTooltipEvent de l'original). */
public final class NeuTooltipEvents {
	private NeuTooltipEvents() {}

	public static void register() {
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
				io.github.moulberry.notenoughupdates.miscfeatures.GardenNpcPrices.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.PowerStoneStatsDisplay.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneFavourites.onTooltip(stack, lines);
				io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneContactHelper.onTooltip(stack, lines);
			} catch (Exception e) {
				e.printStackTrace();
			}
			var neu = NotEnoughUpdates.INSTANCE;
			if (neu == null || neu.manager == null || neu.config == null) return;
			if (!neu.config.tooltipTweaks.showPriceInfoInvItem) return;
			String internalName = neu.manager.getInternalNameForItem(stack);
			if (internalName == null) return;

			List<String> text = new ArrayList<>(lines.size() + 4);
			for (Component c : lines) text.add(c.getString());
			int before = text.size();
			ItemPriceInformation.addToTooltip(text, internalName, stack);
			for (int i = before; i < text.size(); i++) lines.add(Utils.legacy(text.get(i)));
		});
	}
}
