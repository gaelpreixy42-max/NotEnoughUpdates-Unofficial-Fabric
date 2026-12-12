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

package org.neu.unofficial.mixin;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.miscfeatures.BetterContainers;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Menus SkyBlock ameliores : titre recolore, vitres de fond masquees (objet, surbrillance et infobulle). */
@Mixin(AbstractContainerScreen.class)
public abstract class ImprovedMenuMixin {
	@Shadow
	protected Slot hoveredSlot;

	@Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
	private void neu$hidePane(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (BetterContainers.isOverriding(this) && !BetterContainers.shouldRenderStack(slot.getItem())) ci.cancel();
	}

	@ModifyArg(method = "extractLabels", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"), index = 4)
	private int neu$labelColour(int colour) {
		return BetterContainers.isOverriding(this) ? BetterContainers.getTextColour() : colour;
	}

	@Inject(method = {"extractTooltip", "extractSlotHighlightBack", "extractSlotHighlightFront"}, at = @At("HEAD"), cancellable = true)
	private void neu$noPaneHover(CallbackInfo ci) {
		// fenetre d'echange : elle dessine ses propres infobulles par-dessus le coffre
		if (io.github.moulberry.notenoughupdates.miscgui.TradeWindow.tradeWindowActive(this)) ci.cancel();
		if (NotEnoughUpdates.INSTANCE.config.improvedSBMenu.hideEmptyPanes && BetterContainers.isOverriding(this)
			&& hoveredSlot != null && BetterContainers.isBlankStack(hoveredSlot.getItem())) ci.cancel();
	}
}
