// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.client.ui.Draw;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** A small notice at the top right for a new line of the SBBS chat, while the chat is closed. */
public final class ChatPopup implements HudElement {

	private static final long SHOW_MILLIS = 5000;
	private static final int WIDTH = 170;

	private static String who = "";
	private static String said = "";
	private static long shownAt;

	static void show(String name, String text) {
		who = name;
		said = text;
		shownAt = System.currentTimeMillis();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		long age = System.currentTimeMillis() - shownAt;
		if (shownAt == 0 || age > SHOW_MILLIS) return;
		Minecraft client = Minecraft.getInstance();
		if (dev.sbbs.compat.Mc.hudHidden()) return;
		Font font = client.font;
		int x = g.guiWidth() - WIDTH - 8;
		int y = 8;
		float fade = age > SHOW_MILLIS - 600 ? (SHOW_MILLIS - age) / 600f : 1f;
		Draw.round(g, x - 1, y - 1, WIDTH + 2, 30, 4, Draw.alpha(0xFF3C8DDE, fade));
		Draw.round(g, x, y, WIDTH, 28, 4, Draw.alpha(0xFF161A22, fade * 0.95f));
		g.text(font, Component.literal("SBBS Chat"), x + 6, y + 4, Draw.alpha(0xFF55AAFF, fade));
		String line = font.plainSubstrByWidth(who + ": " + said, WIDTH - 12);
		g.text(font, Component.literal(line), x + 6, y + 15, Draw.alpha(0xFFFFFFFF, fade));
	}
}
