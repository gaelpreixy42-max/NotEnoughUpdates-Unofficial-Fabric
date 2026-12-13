// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Verrouillage d'emplacements : filtre les clics de conteneur et le lancer d'objets. */
@Mixin(MultiPlayerGameMode.class)
public abstract class SlotLockingMixin {
	@Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
	private void neu$slotLockClick(int containerId, int slotNum, int buttonNum, ContainerInput input, Player player, CallbackInfo ci) {
		io.github.moulberry.notenoughupdates.miscfeatures.HotmDesires.onContainerInput(containerId, slotNum);
		if (io.github.moulberry.notenoughupdates.miscfeatures.OldSkyBlockMenu.onContainerInput(containerId, slotNum)) ci.cancel();
		else if (SlotLocking.getInstance().onContainerInput(containerId, slotNum, buttonNum, input)) ci.cancel();
		else if (io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneFavourites.onContainerInput(containerId, slotNum, buttonNum, input)) ci.cancel();
		else if (io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneContactHelper.onContainerInput(containerId, slotNum)) ci.cancel();
		else if (io.github.moulberry.notenoughupdates.miscfeatures.AuctionBINWarning.onContainerInput(containerId, slotNum)) ci.cancel();
		else if (io.github.moulberry.notenoughupdates.miscfeatures.BazaarPriceWarning.onContainerInput(containerId, slotNum)) ci.cancel();
		else if (io.github.moulberry.notenoughupdates.miscfeatures.PresetWarning.onContainerInput(containerId, slotNum, buttonNum, input)) ci.cancel();
		else if (io.github.moulberry.notenoughupdates.miscfeatures.EnchantingSolvers.onContainerInput((MultiPlayerGameMode) (Object) this, containerId, slotNum, buttonNum, input, player)) ci.cancel();
	}

	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true, require = 0)
	private void neu$slotLockDrop(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
		if (SBInfo.getInstance().isInDungeon) return;
		int slot = player.getInventory().getSelectedSlot();
		if (SlotLocking.getInstance().isSlotIndexLocked(slot) || SlotLocking.getInstance().isSwapedSlotLocked()) {
			ci.cancel();
			Utils.addChatMessage("\u00a7cNotEnoughUpdates has prevented you from dropping that locked item!");
		}
	}
}
