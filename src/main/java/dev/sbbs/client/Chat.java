// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Every message from the mod, on screen or sent to others, starts with its tag. */
public final class Chat {

	/** What goes in front of a line. */
	public static final String TAG = "[SBBS] ";

	private Chat() {
	}

	/** The tag in gold. What is appended after it keeps its own style. */
	public static MutableComponent prefix() {
		return Component.empty().append(Component.literal(TAG).withStyle(ChatFormatting.GOLD));
	}

	public static void say(String text) {
		Minecraft client = Minecraft.getInstance();
		if (client.gui == null) return;
		Mc.chat(prefix().append(Component.literal(text)));
	}
}
