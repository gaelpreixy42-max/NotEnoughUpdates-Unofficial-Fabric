// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.compat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/** The few game calls that are named differently between versions: this is the 26.2 and 26.3 one. */
public final class Mc {

	public static final EntityType<?> ARMOR_STAND = EntityTypes.ARMOR_STAND;
	public static final EntityType<?> INTERACTION = EntityTypes.INTERACTION;
	public static final EntityType<?> ITEM_DISPLAY = EntityTypes.ITEM_DISPLAY;
	public static final EntityType<?> BLOCK_DISPLAY = EntityTypes.BLOCK_DISPLAY;
	public static final EntityType<?> TEXT_DISPLAY = EntityTypes.TEXT_DISPLAY;
	public static final EntityType<?> PLAYER = EntityTypes.PLAYER;
	public static final EntityType<?> ITEM = EntityTypes.ITEM;

	private Mc() {
	}

	/** Shows a message in chat, to this player only. */
	public static void chat(Component message) {
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
	}

	/** Whether the HUD has been hidden with F1. */
	public static boolean hudHidden() {
		return Minecraft.getInstance().gui.hud.isHidden();
	}

	/** The screen on show, or null while playing. */
	public static Screen screen() {
		return Minecraft.getInstance().gui.screen();
	}

	public static void setScreen(Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}

	/** Whether an inventory or other container is open, with its preview of the player. */
	public static boolean inContainer() {
		return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>;
	}

	public static Camera camera() {
		return Minecraft.getInstance().gameRenderer.mainCamera();
	}
}
