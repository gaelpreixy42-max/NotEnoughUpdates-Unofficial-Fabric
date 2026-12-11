// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Switches Critter Mod off when both mods are installed. SBBS includes all of Critter Mod's
 * features, so running both would count every catch twice and draw two HUDs. Critter Mod does
 * all its work from this one entry point, so skipping it leaves nothing of it running.
 *
 * <p>{@link Pseudo}: nothing happens, and nothing fails, when Critter Mod is not installed.
 */
@Pseudo
@Mixin(targets = "dev.rok.crittermod.CritterMod", remap = false)
public abstract class CritterModMixin {

	@Inject(method = "onInitializeClient", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
	private void sbbs$leaveItToSbbs(CallbackInfo ci) {
		ci.cancel();
	}
}
