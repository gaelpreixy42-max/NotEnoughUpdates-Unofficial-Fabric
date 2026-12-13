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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Taille des infobulles (« Tooltip Scale »). La signature de tooltip() differe entre 26.2 et 26.3 : les points
 * d'injection ne nomment que les parametres communs.
 */
@Mixin(GuiGraphicsExtractor.class)
public class TooltipScaleMixin {
	private static float neu$factor() {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu == null || neu.config == null) return 1;
		int setting = neu.config.tooltipTweaks.guiScale;
		if (setting == 0) return 1;
		var window = Minecraft.getInstance().getWindow();
		return window.calculateScale(setting == 4 ? 0 : setting, false) / (float) window.getGuiScale();
	}

	@Inject(method = "tooltip", at = @At("HEAD"), require = 0)
	private void neu$scale(CallbackInfo ci) {
		var pose = ((GuiGraphicsExtractor) (Object) this).pose();
		pose.pushMatrix();
		pose.scale(neu$factor(), neu$factor());
	}

	@Inject(method = "tooltip", at = @At("RETURN"), require = 0)
	private void neu$restore(CallbackInfo ci) {
		((GuiGraphicsExtractor) (Object) this).pose().popMatrix();
	}

	@ModifyVariable(method = "tooltip", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int neu$mouseX(int x) {
		return Math.round(x / neu$factor());
	}

	@ModifyVariable(method = "tooltip", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
	private int neu$mouseY(int y) {
		return Math.round(y / neu$factor());
	}

	@ModifyVariable(method = "tooltip", at = @At("HEAD"), argsOnly = true, require = 0)
	private ClientTooltipPositioner neu$screen(ClientTooltipPositioner positioner) {
		float factor = neu$factor();
		if (factor == 1) return positioner;
		return (width, height, x, y, w, h) ->
			positioner.positionTooltip((int) (width / factor), (int) (height / factor), x, y, w, h);
	}
}
