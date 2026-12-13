/*
 * Copyright (C) 2022-2026 NotEnoughUpdates contributors and NotEnoughUpdates-Unofficial-Fabric contributors
 *
 * This file is part of NotEnoughUpdates-Unofficial-Fabric, an unofficial and modified port of NotEnoughUpdates
 * to Minecraft 26.x on Fabric. It is not affiliated with Moulberry or the NotEnoughUpdates team.
 *
 * NotEnoughUpdates-Unofficial-Fabric is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates-Unofficial-Fabric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates-Unofficial-Fabric. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscfeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Remet dans le menu SkyBlock les anciens raccourcis. Ils ne remplacent que des vitres de decor :
 * une case que Hypixel utilise maintenant reste telle quelle.
 */
public class OldSkyBlockMenu {
	private enum Button {
		TRADES(40, "trades", "Trades", false, null, null,
			"View your available trades.", "These trades are always", "available and accessible through", "the SkyBlock Menu."),
		ACCESSORY(53, "accessories", "Accessory Bag", true, "2b73dd76-5fc1-4ac3-8139-6a8992f8ce80",
			"961a918c0c49ba8d053e522cb91abc74689367b4d8aa06bfc1ba9154730985ff",
			"A special bag which can hold", "Talismans, Rings, Artifacts, Relics, and", "Orbs within it. All will still",
			"work while in this bag!"),
		POTION(52, "potionbag", "Potion Bag", true, "991c4a18-3283-4629-b0fc-bbce23cd658c",
			"9f8b82427b260d0a61e6483fc3b2c35a585851e08a9a9df372548b4168cc817c",
			"A handy bag for holding your", "Potions in."),
		QUIVER(44, "quiver", "Quiver", true, "41758912-e6b1-4700-9de5-04f2cfb9c422",
			"4cb3acdc11ca747bf710e59f4c8e9b3d949fdd364c6869831ca878f0763d1787",
			"A masterfully crafted Quiver", "which holds any kind of", "projectile you can think of!"),
		FISHING(43, "fishingbag", "Fishing Bag", true, "508c01d6-eabe-430b-9811-874691ee7ee4",
			"eb8e297df6b8dffcf135dba84ec792d420ad8ecb458d144288572a84603b1631",
			"A useful bag which can hold all", "types of fish, baits, and fishing", "loot!"),
		SACKS(35, "sacks", "Sack of Sacks", false, "a206a7eb-70fc-4f9f-8316-c3f69d6ba2ca",
			"80a077e248d142772ea800864f8c578b9d36885b29daf836b64a706882b6ec10",
			"A sack which contains other", "sacks. Sackception!");

		final int slot;
		final String command, name, uuid, skin;
		final boolean cookie;
		final String[] description;

		Button(int slot, String command, String name, boolean cookie, String uuid, String skin, String... description) {
			this.slot = slot;
			this.command = command;
			this.name = name;
			this.cookie = cookie;
			this.uuid = uuid;
			this.skin = skin;
			this.description = description;
		}

		ItemStack create() {
			List<String> lore = new ArrayList<>();
			for (String line : description) lore.add("\u00a77" + line);
			if (this == ACCESSORY) {
				var profile = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
				if (profile != null && profile.magicalPower > 0) {
					lore.add("");
					lore.add("\u00a77Magical Power: \u00a76" + String.format(Locale.US, "%,d", profile.magicalPower));
				}
			}
			lore.add("");
			if (cookie && !CookieWarning.hasActiveBoosterCookie()) {
				lore.add("\u00a7cYou need a booster cookie active");
				lore.add("\u00a7cto use this shortcut!");
			} else {
				lore.add("\u00a7eClick to execute /" + command);
			}
			String[] array = lore.toArray(new String[0]);
			if (skin == null) {
				var stack = new ItemStack(Items.EMERALD);
				stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Utils.legacy("\u00a7a" + name));
				stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(
					lore.stream().map(line -> (net.minecraft.network.chat.Component) Utils.legacy(line)).toList()));
				return stack;
			}
			String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + skin + "\"}}}";
			return Utils.createSkull("\u00a7a" + name, uuid,
				java.util.Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)), array);
		}
	}

	private static final Map<ItemStack, Button> placed = new IdentityHashMap<>();

	private static ContainerScreen menu() {
		var neu = NotEnoughUpdates.INSTANCE;
		if (!(Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs) || neu.config == null ||
			!neu.config.misc.oldSkyBlockMenu || !neu.hasSkyblockScoreboard() ||
			"rift".equals(SBInfo.getInstance().getLocation()) ||
			!Utils.cleanColour(cs.getTitle().getString()).equals("SkyBlock Menu")) return null;
		return cs;
	}

	private static boolean isFiller(ItemStack stack) {
		return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("stained_glass_pane") &&
			Utils.cleanColour(stack.getHoverName().getString()).isBlank();
	}

	public static void tick() {
		ContainerScreen cs = menu();
		if (cs == null) {
			placed.clear();
			return;
		}
		var menu = cs.getMenu();
		for (Button button : Button.values()) {
			if (button.slot >= menu.slots.size()) continue;
			var slot = menu.getSlot(button.slot);
			if (!isFiller(slot.getItem())) continue;
			var stack = button.create();
			placed.put(stack, button);
			slot.set(stack);
		}
	}

	/** @return true si le clic visait un raccourci : il ne part pas vers le serveur. */
	public static boolean onContainerInput(int containerId, int slotNum) {
		ContainerScreen cs = menu();
		if (cs == null || cs.getMenu().containerId != containerId || slotNum < 0 || slotNum >= cs.getMenu().slots.size()) {
			return false;
		}
		Button button = placed.get(cs.getMenu().getSlot(slotNum).getItem());
		if (button == null) return false;
		if (!button.cookie || CookieWarning.hasActiveBoosterCookie()) {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/" + button.command);
		}
		return true;
	}
}
