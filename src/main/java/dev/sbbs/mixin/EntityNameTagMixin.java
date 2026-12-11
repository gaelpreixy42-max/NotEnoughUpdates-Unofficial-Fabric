// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.miscfeatures.DamageCommas;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Equivalent de MixinRendererLivingEntity (DamageCommas) : remplace le nom flottant des entites. */
@Mixin(EntityRenderer.class)
public abstract class EntityNameTagMixin {
	@Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true, require = 0)
	private void neu$damageCommas(Entity entity, CallbackInfoReturnable<Component> cir) {
		Component replaced = DamageCommas.replaceName(entity, cir.getReturnValue());
		if (replaced != cir.getReturnValue()) cir.setReturnValue(replaced);
	}
}
