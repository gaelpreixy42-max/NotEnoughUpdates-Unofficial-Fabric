// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import dev.sbbs.client.ArmorCosmetic;
import dev.sbbs.client.CreatorBadge;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The creator badge on the name above a player's head. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

	/** A character is lent the armor the Safari takes off, for the length of this call. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;"
		+ "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("HEAD"))
	private void sbbs$lendArmor(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo info) {
		ArmorCosmetic.begin(avatar);
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;"
		+ "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
	private void sbbs$badge(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo info) {
		if (state.nameTag != null) state.nameTag = CreatorBadge.decorate(state.nameTag);
		ArmorCosmetic.end(avatar);
	}

	/** The game never shows your own name; the creator sees theirs in third person. */
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"), cancellable = true)
	private void sbbs$ownName(Avatar avatar, double distance, CallbackInfoReturnable<Boolean> info) {
		if (!info.getReturnValue() && CreatorBadge.showsOwnName(avatar)) info.setReturnValue(true);
	}
}
