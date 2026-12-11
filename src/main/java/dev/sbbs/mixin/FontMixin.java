// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.mixin;

import dev.sbbs.client.CreatorBadge;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Colours the creator's name as it is drawn.
 *
 * <p>Done here rather than only in the tab list, because other mods turn the tab list
 * into old-style colour codes, which cannot hold these colours, and draw it themselves.
 */
@Mixin(Font.class)
public abstract class FontMixin {

	@Shadow
	public abstract Font.PreparedText prepareText(FormattedCharSequence text, float x, float y, int colour,
												  boolean shadow, boolean includeEmpty, int background);

	@ModifyVariable(
		method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
		at = @At("HEAD"), argsOnly = true)
	private FormattedCharSequence sbbs$animateBadge(FormattedCharSequence text) {
		return CreatorBadge.animate(text);
	}

	@Inject(
		method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
		at = @At("HEAD"), cancellable = true)
	private void sbbs$animateBadge(String text, float x, float y, int colour, boolean shadow, int background,
								   CallbackInfoReturnable<Font.PreparedText> result) {
		if (!CreatorBadge.mentions(text)) return;
		FormattedCharSequence letters = sink -> StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
		result.setReturnValue(prepareText(letters, x, y, colour, shadow, false, background));
	}
}
