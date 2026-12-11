// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Two buttons in the corner of the pause menu: the mod's options, and its chat.
 *
 * <p>In the corner rather than among the menu's own buttons, so that they cannot push the
 * menu's layout about or sit under what other mods add there.
 */
public final class MenuButtons {

	private static final int WIDTH = 96;
	private static final int HEIGHT = 20;

	private MenuButtons() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof PauseScreen)) return;
			int unread = ChatClient.unread();
			Screens.getWidgets(screen).add(Button.builder(Component.literal("SBBS Options"),
					button -> Mc.setScreen(ConfigManager.createScreen(screen)))
				.bounds(6, 6, WIDTH, HEIGHT).build());
			Screens.getWidgets(screen).add(Button.builder(
					Component.literal(unread > 0 ? "SBBS Chat (" + unread + ")" : "SBBS Chat"),
					button -> Mc.setScreen(new ChatScreen(screen)))
				.bounds(6, 6 + HEIGHT + 4, WIDTH, HEIGHT).build());
			Screens.getWidgets(screen).add(Button.builder(Component.literal("SBBS Party finder"),
					button -> Mc.setScreen(new PartyFinderScreen(screen)))
				.bounds(6, 6 + (HEIGHT + 4) * 2, WIDTH, HEIGHT).build());
		});
	}
}
