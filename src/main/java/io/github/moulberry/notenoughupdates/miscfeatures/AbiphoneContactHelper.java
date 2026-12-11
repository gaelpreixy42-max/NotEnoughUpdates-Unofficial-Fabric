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

package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Prerequis des contacts de l'Abiphone + marqueur (clic) / teleportation vers le warp le plus proche (Maj-clic).
 */
public class AbiphoneContactHelper {
	private static String selectedWaypointName = "";
	private static long lastClick = 0L;

	private static JsonObject dataFor(String npcName) {
		JsonObject abiphone = Constants.ABIPHONE;
		if (abiphone == null) return null;
		JsonElement e = abiphone.get(npcName);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
	}

	public static void resetMarker() {
		selectedWaypointName = "";
	}

	/** Clic sur un contact ; true = annuler le clic. */
	public static boolean onContainerInput(int containerId, int slotNum) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return false;
		if (!NotEnoughUpdates.INSTANCE.config.tooltipTweaks.abiphoneContactMarker) return false;
		if (!"Contacts Directory".equals(Utils.getOpenChestName())) return false;
		var screen = net.minecraft.client.Minecraft.getInstance().gui.screen();
		if (!(screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen cs)) return false;
		if (cs.getMenu().containerId != containerId || slotNum < 0 || slotNum >= cs.getMenu().slots.size()) return false;
		ItemStack stack = cs.getMenu().getSlot(slotNum).getItem();
		if (stack.isEmpty()) return false;
		String rawName = org.neu.unofficial.util.LegacyText.toLegacy(stack.getHoverName());
		String npcName = Utils.cleanColour(rawName);
		JsonObject data = dataFor(npcName);
		if (data == null || !data.has("x") || !data.has("island")) return false;
		if (lastClick + 500 > System.currentTimeMillis()) return false;
		lastClick = System.currentTimeMillis();
		boolean shift = Utils.isShiftKeyDown();
		var nav = NotEnoughUpdates.INSTANCE.navigation;
		if (selectedWaypointName.equals(npcName) && !shift) {
			nav.untrackWaypoint();
			selectedWaypointName = "";
		} else {
			JsonObject wp = new JsonObject();
			wp.addProperty("x", data.get("x").getAsInt());
			wp.addProperty("y", data.get("y").getAsInt());
			wp.addProperty("z", data.get("z").getAsInt());
			wp.addProperty("displayname", rawName);
			wp.addProperty("island", data.get("island").getAsString());
			wp.addProperty("internalname", "abiphone-contact-" + rawName);
			nav.trackWaypoint(wp);
			if (shift) nav.useWarpCommand();
			selectedWaypointName = npcName;
		}
		Utils.playPressSound();
		return false;
	}

	public static void onTooltip(ItemStack stack, List<Component> lines) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() || lines.isEmpty()) return;
		if (!"Contacts Directory".equals(Utils.getOpenChestName())) return;
		String npcName = Utils.cleanColour(stack.getHoverName().getString());
		JsonObject data = dataFor(npcName);
		if (data == null) return;

		if (NotEnoughUpdates.INSTANCE.config.tooltipTweaks.abiphoneContactRequirements && data.has("requirement")) {
			JsonArray requirements = data.get("requirement").getAsJsonArray();
			if (requirements.size() > 0) {
				lines.add(Component.literal(" "));
				lines.add(Utils.legacy("\u00a7e\u00a7lRequirements:"));
				for (JsonElement r : requirements) lines.add(Utils.legacy(r.getAsString()));
			}
		}

		if (NotEnoughUpdates.INSTANCE.config.tooltipTweaks.abiphoneContactMarker && data.has("x")) {
			boolean selected = selectedWaypointName.equals(npcName);
			if (selected) lines.set(0, Utils.legacy(npcName + " \u00a7f- \u00a7aMarker set!"));
			lines.add(Component.literal(" "));
			lines.add(Utils.legacy(selected ? "\u00a7eClick to remove the marker!" : "\u00a7eClick to set a marker!"));
			lines.add(Utils.legacy("\u00a7eShift-Click to teleport to the nearest waypoint!"));
		}
	}
}
