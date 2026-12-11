// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Option NEU « Always Hide "Crafting" Text » : masque le libelle Crafting de l'inventaire (MixinGuiInventory d'origine). */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenLabelsMixin {
	@Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true, require = 0)
	private void neu$hideCrafting(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu != null && neu.config != null && neu.config.inventoryButtons.hideCrafting) ci.cancel();
	}
}
