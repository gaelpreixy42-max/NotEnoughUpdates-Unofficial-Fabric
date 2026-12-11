// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.SBBS;
import dev.sbbs.client.nav.NavScreen;
import dev.sbbs.client.nav.Navigator;
import dev.sbbs.client.nav.Objectives;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Key bindings, so the common actions need no command. All can be changed in Controls. */
public final class Keys {

	private static KeyMapping open;
	private static KeyMapping marks;
	private static KeyMapping navigate;
	private static KeyMapping skip;
	private static KeyMapping chat;
	private static KeyMapping finder;
	private static KeyMapping map;

	private Keys() {
	}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(
			Identifier.fromNamespaceAndPath(SBBS.MOD_ID, "main"));
		open = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.open", InputConstants.KEY_K, category));
		marks = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.marks", InputConstants.KEY_N, category));
		navigate = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.navigate", InputConstants.KEY_H, category));
		skip = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.skip", InputConstants.KEY_J, category));
		chat = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.chat", InputConstants.KEY_Y, category));
		map = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.map", InputConstants.KEY_M, category));
		finder = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.sbbs.finder", InputConstants.UNKNOWN.getValue(), category));
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		while (open.consumeClick()) {
			Mc.setScreen(new SafariScreen());
		}
		while (chat.consumeClick()) {
			ChatScreen.open();
		}
		while (map.consumeClick()) {
			Mc.setScreen(new dev.sbbs.client.nav.MapScreen());
		}
		while (finder.consumeClick()) {
			PartyFinderScreen.open();
		}
		while (marks.consumeClick()) {
			toggleMarks();
		}
		while (navigate.consumeClick()) {
			Mc.setScreen(new NavScreen());
		}
		while (skip.consumeClick()) {
			if (Navigator.active()) Navigator.skip();
			else Objectives.skip();
		}
	}

	static void toggleMarks() {
		SbbsConfig config = ConfigManager.get();
		config.guide.enabled = !config.guide.enabled;
		ConfigManager.save();
		Chat.say("§7Marks " + (config.guide.enabled ? "§ashown" : "§chidden"));
	}
}
