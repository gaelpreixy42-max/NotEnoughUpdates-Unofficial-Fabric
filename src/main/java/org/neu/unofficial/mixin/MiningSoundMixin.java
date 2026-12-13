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

import io.github.moulberry.notenoughupdates.miscfeatures.MiningSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Le son de minage n'est pas lance au meme endroit en 26.2 et 26.3 : on le reconnait a l'arrivee. */
@Mixin(SoundManager.class)
public class MiningSoundMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true, require = 0)
	private void neu$miningSound(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		SoundInstance replaced = MiningSounds.filter(sound);
		if (replaced == sound) return;
		// le son de remplacement repasse ici et n'est plus reconnu
		cir.setReturnValue(replaced == null
			? SoundEngine.PlayResult.NOT_STARTED : ((SoundManager) (Object) this).play(replaced));
	}
}
