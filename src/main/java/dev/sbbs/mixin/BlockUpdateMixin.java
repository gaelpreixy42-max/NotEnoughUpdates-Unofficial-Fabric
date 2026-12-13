/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.miscfeatures.MiningStuff;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Alerte titane : observe les changements de bloc recus du serveur. */
@Mixin(ClientPacketListener.class)
public abstract class BlockUpdateMixin {
	@Inject(method = "handleBlockUpdate", at = @At("HEAD"), require = 0)
	private void neu$blockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
		MiningStuff.onBlockChange(packet.getPos(), packet.getBlockState());
		io.github.moulberry.notenoughupdates.miscfeatures.WorldHighlighters.onBlockChange(packet.getPos(), packet.getBlockState());
	}

	@Inject(method = "handleChunkBlocksUpdate", at = @At("HEAD"), require = 0)
	private void neu$sectionUpdate(net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
		packet.runUpdates(io.github.moulberry.notenoughupdates.miscfeatures.WorldHighlighters::onBlockChange);
	}
}
