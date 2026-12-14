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
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Quand la liste d'objets de NEU est affichee, celle de Roughly Enough Items est masquee (dessin, clics et
 * clavier). Sans REI, ce mixin ne s'applique pas. Le reglage de REI n'est pas modifie.
 */
@Pseudo
@Mixin(targets = "me.shedaniel.rei.impl.client.config.ConfigObjectImpl", remap = false)
public class ReiOverlayMixin {
	@Inject(method = "isOverlayVisible", at = @At("HEAD"), cancellable = true, require = 0)
	private void neu$takeOver(CallbackInfoReturnable<Boolean> cir) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu == null || neu.config == null) return;
		var mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?>) || !neu.isOnSkyblock()) return;
		if (neu.overlay != null && neu.overlay.isDisabled()) return;
		cir.setReturnValue(false);
	}
}
