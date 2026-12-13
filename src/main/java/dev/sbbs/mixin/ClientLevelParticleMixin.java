// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.miscfeatures.FishingHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Intercepte les particules de sillage de peche (equivalent de SpawnParticleEvent de l'original). */
@Mixin(ClientLevel.class)
public abstract class ClientLevelParticleMixin {
	@Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDDDD)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void neu$fishingParticle(ParticleOptions options, boolean force, boolean decorative,
		double x, double y, double z, double xd, double yd, double zd, CallbackInfo ci) {
		if (FishingHelper.getInstance().onSpawnParticle(options, x, y, z, xd, yd, zd)) ci.cancel();
		if (io.github.moulberry.notenoughupdates.miscfeatures.CustomItemEffects.INSTANCE.hideParticle(options)) ci.cancel();
		io.github.moulberry.notenoughupdates.miscfeatures.WorldHighlighters.onParticle(options, x, y, z);
		io.github.moulberry.notenoughupdates.miscfeatures.CrystalWishingCompassSolver.getInstance().onSpawnParticle(options, x, y, z);
	}
}
