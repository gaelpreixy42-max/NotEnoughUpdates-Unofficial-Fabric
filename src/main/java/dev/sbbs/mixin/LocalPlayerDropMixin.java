// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Variante 26.2 du blocage de lancer d'objet verrouille (en 26.3 c'est MultiPlayerGameMode.dropItem, voir SlotLockingMixin). */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerDropMixin {
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true, require = 0)
	private void neu$slotLockDrop(boolean fullStack, CallbackInfoReturnable<Boolean> cir) {
		if (SBInfo.getInstance().isInDungeon) return;
		int slot = ((LocalPlayer) (Object) this).getInventory().getSelectedSlot();
		if (SlotLocking.getInstance().isSlotIndexLocked(slot) || SlotLocking.getInstance().isSwapedSlotLocked()) {
			cir.setReturnValue(false);
			Utils.addChatMessage("\u00a7cNotEnoughUpdates has prevented you from dropping that locked item!");
		}
	}
}
