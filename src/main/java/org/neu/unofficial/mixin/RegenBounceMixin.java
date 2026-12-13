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

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** « Stop Hearts Bouncing » : le jeu ne fait pas onduler les coeurs pendant la regeneration. */
@Mixin(Hud.class)
public class RegenBounceMixin {
	@ModifyExpressionValue(method = "extractPlayerHealth",
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;hasEffect(Lnet/minecraft/core/Holder;)Z"),
		require = 0)
	private boolean neu$noRegenBounce(boolean regenerating) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu != null && neu.config != null && neu.config.misc.hideRegenBounce && neu.hasSkyblockScoreboard()) return false;
		return regenerating;
	}
}
