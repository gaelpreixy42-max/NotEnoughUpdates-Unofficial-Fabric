// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import dev.sbbs.client.CreatorBadge;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The creator badge in chat. Changed only as a message goes on screen, so everything
 * that reads messages as they arrive still sees what the server sent.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

	@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;"
		+ "Lnet/minecraft/network/chat/MessageSignature;"
		+ "Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;"
		+ "Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true)
	private Component sbbs$badge(Component message) {
		return CreatorBadge.decorate(message);
	}
}
