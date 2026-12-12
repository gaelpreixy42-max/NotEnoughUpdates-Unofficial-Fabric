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

package io.github.moulberry.notenoughupdates.miscgui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NEUManager;
import io.github.moulberry.notenoughupdates.NEUOverlay;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.auction.APIManager;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.core.util.ArrowPagesUtils;
import io.github.moulberry.notenoughupdates.profileviewer.GuiProfileViewer;
import io.github.moulberry.notenoughupdates.profileviewer.PlayerStats;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.neu.unofficial.util.PackTheme;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resume a cote du sac a accessoires (port de AccessoryBagOverlay) : raretes, stats, doublons, manquants. */
public class AccessoryBagOverlay {
	private enum Tabs {
		TAB_BASIC, TAB_TOTAL, TAB_DUP, TAB_MISSING
	}

	private record Missing(String id, String name) {}

	private static final Identifier TEXTURE = Identifier.parse("notenoughupdates:accessory_bag_overlay_v2.png");

	private static int statsPageActive = 0;
	private static int statsPagesTotal = 0;
	private static int dupePageActive = 0;
	private static int dupePagesTotal = 0;
	private static int missingPageActive = 0;
	private static int missingPagesTotal = 0;

	private static boolean dupeHighlight = true;
	private static boolean dupeShowPersonal = false;
	private static boolean missingShowAllTiers = true;
	private static boolean missingUseMP = true;

	private static Tabs currentTab = Tabs.TAB_BASIC;
	private static List<String> tooltipToDisplay = null;
	private static Missing hovered = null;
	/** Position du panneau tel que dessine a la derniere image (les clics s'y referent). */
	private static AbstractContainerScreen<?> shownOn = null;
	private static long shownAt = 0;

	private static Set<ItemStack> accessoryStacks = new LinkedHashSet<>();
	private static Set<Integer> pagesVisited = new HashSet<>();
	private static TreeMap<Integer, Integer> rarityCounts = null;
	private static PlayerStats.Stats totalStats = null;
	private static List<ItemStack> duplicates = null;
	private static List<Missing> missing = null;

	private static String containerName(Object screen) {
		return screen instanceof ContainerScreen chest ? Utils.cleanColour(chest.getTitle().getString()).trim() : null;
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			String name = containerName(mc.gui.screen());
			if (name == null || !name.startsWith("Accessory Bag")) resetCache();
		});
	}

	public static void resetCache() {
		if (accessoryStacks.isEmpty() && pagesVisited.isEmpty()) return;
		accessoryStacks = new LinkedHashSet<>();
		pagesVisited = new HashSet<>();
		rarityCounts = null;
		totalStats = null;
		duplicates = null;
		missing = null;
	}

	public static boolean active(Object screen) {
		String name = containerName(screen);
		return name != null && NotEnoughUpdates.INSTANCE.config.accessoryBag.enableOverlay
			&& NotEnoughUpdates.INSTANCE.isOnSkyblock()
			&& name.startsWith("Accessory Bag") && !name.contains("Thaumaturgy") && !name.contains("Upgrades");
	}

	/** Vrai si le panneau couvre ce point (le reste de l'interface ne doit pas y reagir). */
	public static boolean contains(AbstractContainerScreen<?> screen, double x, double y) {
		if (screen != shownOn || System.currentTimeMillis() - shownAt > 500 || !active(screen)) return false;
		int left = screen.leftPos + screen.imageWidth + 3;
		return x >= left && x <= left + 193 && y >= screen.topPos && y <= screen.topPos + 128;
	}

	private static String internalName(ItemStack stack) {
		return NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery().withItemStack(stack).resolveInternalName();
	}

	private static String name(ItemStack stack) {
		return org.neu.unofficial.util.LegacyText.toLegacy(stack.getHoverName());
	}

	private static List<String> lore(ItemStack stack) {
		return ItemUtils.getLore(ItemUtils.getLegacyTag(stack));
	}

	public static boolean isAccessory(ItemStack stack) {
		if (stack.isEmpty()) return false;
		List<String> lore = lore(stack);
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = Utils.cleanColour(lore.get(i)).trim();
			for (String rarity : Utils.rarityArr) {
				for (String type : new String[]{"ACCESSORY", "HATCESSORY"}) {
					if (line.contains(rarity + " " + type) || line.contains(rarity + " DUNGEON " + type)) return true;
				}
			}
		}
		return false;
	}

	private static int getRarity(ItemStack stack) {
		List<String> lore = lore(stack);
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = Utils.cleanColour(lore.get(i));
			for (int j = Utils.rarityArrC.length - 1; j >= 0; j--) {
				if (line.contains(Utils.cleanColour(Utils.rarityArrC[j]))) return j;
			}
		}
		return -1;
	}

	private static void texture(int x, int y, int width, int height, int u, int v, int uWidth, int vHeight) {
		Utils.bindTexture(TEXTURE);
		Utils.drawTexturedRect(x, y, width, height, u / 196f, (u + uWidth) / 196f, v / 128f, (v + vHeight) / 128f);
	}

	private static void drawTitle(int x, int y, String title) {
		Utils.drawStringCenteredScaledMaxWidth(title, x + 84, y + 12, false, 158, PackTheme.textColor(0xff505050));
	}

	private static void renderVisit(int x, int y) {
		Utils.drawStringCenteredScaledMaxWidth("Please visit all", x + 80, y + 60, true, 140, -1);
		Utils.drawStringCenteredScaledMaxWidth("pages of the bag", x + 80, y + 72, true, 140, -1);
	}

	private static void renderBasic(int x, int y) {
		if (rarityCounts == null) {
			rarityCounts = new TreeMap<>();
			for (ItemStack stack : accessoryStacks) {
				int rarity = getRarity(stack);
				if (rarity >= 0) rarityCounts.merge(rarity, 1, Integer::sum);
			}
		}
		drawTitle(x, y, "Total Counts By Rarity");

		int yIndex = 0;
		for (var entry : rarityCounts.descendingMap().entrySet()) {
			Utils.renderAlignedString(Utils.rarityArrC[entry.getKey()], "§f" + entry.getValue(),
				x + 34, y + 20 + 11 * yIndex++, 100);
		}

		var profile = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		int mp = profile == null ? 0 : profile.magicalPower;
		Utils.renderAlignedString("§bMagical Power", mp != 0 ? "§f" + mp : "§cNO DATA, DO /PV",
			x + 20, y + 113, 130);
	}

	/** Bonus lus dans la description d'un accessoire. */
	private static void addStats(ItemStack stack, PlayerStats.Stats total) {
		String id = internalName(stack);
		if (id == null) return;
		PlayerStats.Stats stats = new PlayerStats.Stats();
		for (String line : lore(stack)) {
			for (var entry : PlayerStats.STAT_PATTERN_MAP.entrySet()) {
				Matcher matcher = entry.getValue().matcher(Utils.cleanColour(line));
				if (matcher.find()) stats.addStat(entry.getKey(), Float.parseFloat(matcher.group(1)));
			}
			if (line.contains("Current Bonus: ")) {
				for (var entry : PlayerStats.STAT_PATTERN_MAP.entrySet()) {
					int index = Arrays.asList(PlayerStats.defaultStatNames).indexOf(entry.getKey());
					if (index < 0) continue;
					String pretty = Utils.cleanColour(PlayerStats.defaultStatNamesPretty[index]);
					Matcher matcher = Pattern.compile("Current Bonus: \\+?(-?[0-9.]+)\\D*" + Pattern.quote(pretty))
						.matcher(Utils.cleanColour(line));
					if (matcher.find()) stats.addStat(entry.getKey(), Float.parseFloat(matcher.group(1)));
				}
			}
		}
		if (id.equals("DAY_CRYSTAL") || id.equals("NIGHT_CRYSTAL")) {
			stats.addStat(PlayerStats.STRENGTH, 2.5f);
			stats.addStat(PlayerStats.DEFENCE, 2.5f);
		}
		total.add(stats);
	}

	private static void renderStats(int x, int y) {
		if (totalStats == null) {
			totalStats = new PlayerStats.Stats();
			for (ItemStack stack : accessoryStacks) addStats(stack, totalStats);
		}
		drawTitle(x, y, "Total Stats");

		List<String[]> pairs = new ArrayList<>();
		for (int i = 0; i < PlayerStats.defaultStatNames.length; i++) {
			int value = Math.round(totalStats.get(PlayerStats.defaultStatNames[i]));
			if (value != 0) pairs.add(new String[]{PlayerStats.defaultStatNamesPretty[i], "§f" + value});
		}

		statsPageActive = Math.min(statsPageActive, pairs.size() / 8);
		int yIndex = 0;
		for (String[] pair : pairs.subList(Math.min(statsPageActive * 8, pairs.size()), pairs.size())) {
			Utils.renderAlignedString(pair[0], pair[1], x + 6, y + 20 + 11 * yIndex, 158);
			if (yIndex++ >= 7 && pairs.size() > 9) break;
		}
		statsPagesTotal = (int) Math.ceil(pairs.size() / 8.0);
		if (pairs.size() > 9) ArrowPagesUtils.onDraw(x, y, new int[]{60, 110}, statsPageActive, statsPagesTotal);
	}

	private static void fillDuplicates() {
		if (duplicates != null || Constants.MISC == null) return;
		JsonElement element = Constants.MISC.get("talisman_upgrades");
		if (element == null) {
			Utils.showOutdatedRepoNotification("misc.json talisman_upgrades");
			return;
		}
		JsonObject upgradeMap = element.getAsJsonObject();

		Map<ItemStack, String> ids = new java.util.LinkedHashMap<>();
		for (ItemStack stack : accessoryStacks) {
			String id = internalName(stack);
			if (id != null) ids.put(stack, id);
		}

		Set<ItemStack> found = new LinkedHashSet<>();
		Set<String> duplicateIds = new HashSet<>();
		Set<String> previous = new HashSet<>();
		for (var entry : ids.entrySet()) {
			ItemStack stack = entry.getKey();
			String id = entry.getValue();
			if (!previous.add(id)) {
				found.add(stack);
				duplicateIds.add(id);
				continue;
			}
			if (!upgradeMap.has(id)) continue;
			JsonArray upgrades = upgradeMap.getAsJsonArray(id);
			Set<String> upgradeIds = new HashSet<>();
			for (JsonElement upgrade : upgrades) upgradeIds.add(upgrade.getAsString());
			for (var other : ids.entrySet()) {
				if (other.getKey() != stack && upgradeIds.contains(other.getValue())) {
					found.add(stack);
					duplicateIds.addAll(upgradeIds);
				}
			}
		}
		for (var entry : ids.entrySet()) {
			if (duplicateIds.contains(entry.getValue())) found.add(entry.getKey());
		}
		duplicates = new ArrayList<>(found);
		duplicates.sort(Comparator.comparing(AccessoryBagOverlay::name));
	}

	private static void renderButton(ItemStack stack, int x, int y, List<String> tooltip, int mouseX, int mouseY) {
		texture(x, y, 17, 17, 168, 112, 16, 16);
		if (stack != null) Utils.drawItemStack(stack, x, y, false);
		if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) tooltipToDisplay = tooltip;
	}

	private static void renderDuplicates(int x, int y, int mouseX, int mouseY) {
		if (duplicates == null) {
			drawTitle(x, y, "Duplicates: REPO ERROR");
			return;
		}
		if (duplicates.isEmpty()) {
			drawTitle(x, y, "No Duplicates");
		} else {
			drawTitle(x, y, "Duplicates: " + duplicates.size());
			dupePageActive = Math.min(dupePageActive, duplicates.size() / 8);
			int yIndex = 0;
			for (ItemStack duplicate : duplicates.subList(Math.min(dupePageActive * 8, duplicates.size()), duplicates.size())) {
				String s = name(duplicate);
				Utils.renderShadowedString(s.substring(0, Math.min(s.length(), 35)), x + 84, y + 20 + 11 * yIndex, 158);
				if (++yIndex >= 8 && duplicates.size() > 9) break;
			}
			dupePagesTotal = (int) Math.ceil(duplicates.size() / 8.0);
			if (duplicates.size() > 9) ArrowPagesUtils.onDraw(x, y, new int[]{60, 110}, dupePageActive, dupePagesTotal);
		}

		renderButton(new ItemStack(dupeHighlight ? Items.ENDER_EYE : Items.ENDER_PEARL), x + 120, y + 107,
			dupeHighlight
				? List.of("§aHighlight dupes", "§7Will highlight accessories", "§7you have duplicates of.")
				: List.of("§cDon't highlight dupes", "§7Will not highlight accessories", "§7you have duplicates of."),
			mouseX, mouseY);
		renderButton(
			NotEnoughUpdates.INSTANCE.manager.createItem(dupeShowPersonal ? "PERSONAL_DELETOR_4000" : "DISPENSER"),
			x + 141, y + 107,
			dupeShowPersonal
				? List.of("§aHighlight Compactors & Deletors", "§7Will highlight all duplicates.")
				: List.of("§cDon't highlight Compactors & Deletors", "§7Duplicates allow you to specify",
					"§7more things to compact and delete,", "§7but they do not give more MP!"),
			mouseX, mouseY);
	}

	private static double getItemPrice(String id) {
		APIManager.CraftInfo info = NotEnoughUpdates.INSTANCE.manager.auctionManager.getCraftCost(id);
		double bin = NotEnoughUpdates.INSTANCE.manager.auctionManager.getLowestBin(id);
		if (info == null) return bin;
		if (bin == -1) return info.craftCost;
		return Math.min(info.craftCost, bin);
	}

	private static int getMagicalPower(String id) {
		JsonObject info = NotEnoughUpdates.INSTANCE.manager.getItemInformation().get(id);
		if (info == null || !info.has("lore")) return 0;
		int rarity = Utils.getRarityFromLore(info.getAsJsonArray("lore"));
		if (id.equals("HEGEMONY_ARTIFACT") && (rarity == 4 || rarity == 5)) return rarity == 4 ? 16 : 22;
		int abiphone = id.contains("ABICASE") ? getAbiphoneMagicPower() : 0;
		return switch (rarity) {
			case 0, 6 -> abiphone + 3;
			case 1, 7 -> abiphone + 5;
			case 2 -> abiphone + 8;
			case 3 -> abiphone + 12;
			case 4 -> abiphone + 16;
			case 5 -> abiphone + 22;
			default -> 0;
		};
	}

	private static boolean isAccessoryLore(JsonArray lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = lore.get(i).getAsString().trim();
			for (String rarity : Utils.rarityArr) {
				for (String type : new String[]{"ACCESSORY", "HATCESSORY", "DUNGEON ACCESSORY"}) {
					if (line.endsWith(rarity + " " + type)) return true;
				}
			}
		}
		return false;
	}

	private static boolean fillMissing() {
		if (missing != null) return true;
		JsonObject misc = Constants.MISC;
		if (misc == null || misc.get("talisman_upgrades") == null) {
			Utils.showOutdatedRepoNotification("misc.json talisman_upgrades");
			return false;
		}
		JsonObject upgradeMap = misc.getAsJsonObject("talisman_upgrades");
		Set<String> ignored = new HashSet<>();
		if (misc.has("ignored_talisman")) {
			for (JsonElement element : misc.getAsJsonArray("ignored_talisman")) ignored.add(element.getAsString());
		}

		var items = NotEnoughUpdates.INSTANCE.manager.getItemInformation();
		List<String> ids = new ArrayList<>();
		for (var entry : items.entrySet()) {
			if (ignored.contains(entry.getKey()) || !entry.getValue().has("lore")) continue;
			if (isAccessoryLore(entry.getValue().getAsJsonArray("lore"))) ids.add(entry.getKey());
		}

		for (ItemStack stack : accessoryStacks) {
			String id = internalName(stack);
			if (id == null) continue;
			ids.remove(id);
			// posseder une amelioration rend le palier precedent inutile
			for (var upgrade : upgradeMap.entrySet()) {
				for (JsonElement element : upgrade.getValue().getAsJsonArray()) {
					if (id.equals(element.getAsString())) {
						ids.remove(upgrade.getKey());
						break;
					}
				}
			}
			if (id.contains("ABICASE")) ids.removeIf(s -> s.contains("ABICASE"));
		}

		Map<String, Double> costs = new HashMap<>();
		for (String id : ids) {
			double cost = getItemPrice(id);
			// sans prix : en fin de liste
			if (cost != -1 && missingUseMP) cost /= Math.max(1, getMagicalPower(id));
			costs.put(id, cost == -1 ? Double.MAX_VALUE : cost);
		}
		ids.sort(Comparator.<String>comparingDouble(costs::get).thenComparing(Comparator.naturalOrder()));

		missing = new ArrayList<>();
		Set<String> names = new HashSet<>();
		Set<String> remaining = new HashSet<>(ids);
		for (String id : ids) {
			boolean hasUpgrade = false;
			if (upgradeMap.has(id)) {
				for (JsonElement element : upgradeMap.getAsJsonArray(id)) hasUpgrade |= remaining.contains(element.getAsString());
			}
			String displayName = items.get(id).get("displayname").getAsString();
			if (!names.add(displayName)) continue;
			if (hasUpgrade) {
				if (!missingShowAllTiers) continue;
				displayName += "*";
			}
			missing.add(new Missing(id, displayName));
		}
		return true;
	}

	private static void renderMissing(int x, int y, int mouseX, int mouseY) {
		if (!fillMissing()) {
			drawTitle(x, y, "Missing: REPO ERROR");
			return;
		}
		if (missing.isEmpty()) {
			drawTitle(x, y, "No Missing");
			return;
		}
		drawTitle(x, y, "Missing: " + missing.size());

		missingPageActive = Math.min(missingPageActive, missing.size() / 8);
		int yIndex = 0;
		for (Missing entry : missing.subList(Math.min(missingPageActive * 8, missing.size()), missing.size())) {
			if (entry.id().equals("RIFT_PRISM") && hasConsumedRiftPrism()) continue;
			double price = getItemPrice(entry.id());
			Utils.renderAlignedString(entry.name(),
				price != -1 ? "§6" + Utils.shortNumberFormat(price, 0) : "§cNO DATA",
				x + 5, y + 20 + 11 * yIndex, 158);
			if (mouseX >= x && mouseX < x + 168 && mouseY >= y + 20 + 11 * yIndex && mouseY < y + 31 + 11 * yIndex) {
				hovered = entry;
				tooltipToDisplay = List.of(entry.name().replace("*", ""), "", "§eClick to learn more!",
					"§eCtrl+Click to search on ah!");
			}
			if (++yIndex >= 8 && missing.size() > 9) break;
		}

		missingPagesTotal = (int) Math.ceil(missing.size() / 8.0);
		if (missing.size() > 9) ArrowPagesUtils.onDraw(x, y, new int[]{60, 110}, missingPageActive, missingPagesTotal);

		renderButton(ItemUtils.getCoinItemStack(missingUseMP ? 10_000_000 : 100_000), x + 120, y + 107,
			missingUseMP
				? List.of("§bSort by Magical Power", "§7Will sort the accessories", "§7by the best MP gain.")
				: List.of("§6Sort by Coins", "§7Will sort the accessories", "§7by the cheapest options."),
			mouseX, mouseY);
		renderButton(new ItemStack(missingShowAllTiers ? Items.COAL : Items.DIAMOND), x + 141, y + 107,
			missingShowAllTiers
				? List.of("§aShow all tiers", "§7Will show all the tiers", "§7to get the cheapest options.")
				: List.of("§6Show highest tier", "§7Will show only the highest tier",
					"§7to avoid wasting money on lower ones."),
			mouseX, mouseY);
	}

	/** Memorise les accessoires des pages deja ouvertes. Retourne faux tant qu'il en reste a visiter. */
	private static boolean collect(AbstractContainerScreen<?> screen) {
		var inventory = Minecraft.getInstance().player.getInventory();
		if (accessoryStacks.isEmpty()) {
			for (int i = 0; i < 36; i++) {
				ItemStack stack = inventory.getItem(i);
				if (isAccessory(stack)) accessoryStacks.add(stack);
			}
		}

		List<Slot> chest = new ArrayList<>();
		for (Slot slot : screen.getMenu().slots) {
			if (slot.container != inventory) chest.add(slot);
		}

		String title = containerName(screen);
		Matcher page = Pattern.compile("\\((\\d+)/(\\d+)\\)").matcher(title);
		boolean paged = page.find();
		if (!paged && !pagesVisited.isEmpty()) return true;

		boolean hasStack = false;
		for (int i = 0; i < chest.size(); i++) {
			ItemStack stack = chest.get(i).getItem();
			if (stack.isEmpty()) continue;
			hasStack |= !paged || i < 45;
			if (!isAccessory(stack)) continue;
			String uuid = NEUManager.getUUIDForItem(stack);
			boolean known = accessoryStacks.contains(stack) || uuid != null && accessoryStacks.stream()
				.anyMatch(other -> uuid.equals(NEUManager.getUUIDForItem(other)));
			if (!known) {
				accessoryStacks.add(stack);
				rarityCounts = null;
				totalStats = null;
				duplicates = null;
				missing = null;
			}
		}
		if (!paged) {
			if (hasStack) pagesVisited.add(1);
			return true;
		}

		int current = Integer.parseInt(page.group(1));
		int total = Integer.parseInt(page.group(2));
		if (hasStack) {
			pagesVisited.add(current);
		} else if (!pagesVisited.isEmpty() && !pagesVisited.contains(total)) {
			pagesVisited.clear();
			for (int i = 1; i <= total; i++) pagesVisited.add(i);
		}
		return total <= pagesVisited.size();
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		hovered = null;
		tooltipToDisplay = null;
		if (!active(screen)) return;
		shownOn = screen;
		shownAt = System.currentTimeMillis();
		int left = screen.leftPos + screen.imageWidth;
		int top = screen.topPos;
		int x = left + 3;

		try {
			boolean complete = collect(screen);
			if (!complete) {
				texture(left + 4, top, 168, 128, 0, 0, 168, 128);
				renderVisit(x, top);
				return;
			}

			g.nextStratum();
			Tabs[] tabs = Tabs.values();
			ItemStack[] icons = {item("lime_dye"), new ItemStack(Items.DIAMOND_SWORD),
				item("gray_dye"), new ItemStack(Items.BARRIER)};
			for (int i = 0; i < tabs.length; i++) {
				if (tabs[i] == currentTab) continue;
				texture(left + 168, top + 20 * i, 25, 22, 168, 0, 25, 22);
				Utils.drawItemStack(icons[i], left + 173, top + 20 * i + 3, false);
			}
			texture(left + 4, top, 168, 128, 0, 0, 168, 128);
			if (pagesVisited.isEmpty()) {
				renderVisit(x, top);
				return;
			}
			texture(left + 168, top + 20 * currentTab.ordinal(), 28, 22, 168, 22, 28, 22);
			Utils.drawItemStack(icons[currentTab.ordinal()], left + 176, top + 20 * currentTab.ordinal() + 3, false);

			fillDuplicates();
			Mouse.setPosition(mouseX, mouseY);
			switch (currentTab) {
				case TAB_BASIC -> renderBasic(x, top);
				case TAB_TOTAL -> renderStats(x, top);
				case TAB_DUP -> renderDuplicates(x, top, mouseX, mouseY);
				case TAB_MISSING -> renderMissing(x, top, mouseX, mouseY);
			}
			if (dupeHighlight) highlightDuplicates(screen, g);
		} catch (RuntimeException e) {
			NotEnoughUpdates.LOGGER.warn("[NEU] Resume du sac a accessoires indisponible", e);
		}

		if (tooltipToDisplay != null) {
			g.nextStratum();
			Utils.drawHoveringText(tooltipToDisplay, mouseX, mouseY);
		}
	}

	private static void highlightDuplicates(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		if (duplicates == null || duplicates.isEmpty()) return;
		Set<String> names = new HashSet<>();
		for (ItemStack stack : duplicates) names.add(name(stack));
		g.nextStratum();
		for (Slot slot : screen.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (stack.isEmpty() || !names.contains(name(stack)) || !isAccessory(stack)) continue;
			String id = internalName(stack);
			if (!dupeShowPersonal && id != null && id.matches("PERSONAL_(DELETOR|COMPACTOR)_[0-9]+")) continue;
			int x = screen.leftPos + slot.x, y = screen.topPos + slot.y;
			g.fill(x, y, x + 16, y + 16, 0xBBFF0000);
		}
	}

	/** Clic dans le panneau (voir contains). */
	public static void click(AbstractContainerScreen<?> screen, int mouseX, int mouseY, int button) {
		if (button != 0) return;
		int left = screen.leftPos + screen.imageWidth + 3;
		int top = screen.topPos;
		Tabs[] tabs = Tabs.values();

		if (mouseX > left + 168 && mouseY < top + 20 * tabs.length + 22) {
			currentTab = tabs[Math.min(Math.max(0, (mouseY - top) / 20), tabs.length - 1)];
			playPressSound();
			return;
		}

		Mouse.setPosition(mouseX, mouseY);
		Mouse.setButtonEvent(0, true);
		Keyboard.setEvent(0, (char) 0, false);
		int pages = currentTab == Tabs.TAB_TOTAL ? statsPagesTotal
			: currentTab == Tabs.TAB_DUP ? dupePagesTotal : currentTab == Tabs.TAB_MISSING ? missingPagesTotal : 0;
		if (pages > 1) {
			int active = currentTab == Tabs.TAB_TOTAL ? statsPageActive
				: currentTab == Tabs.TAB_DUP ? dupePageActive : missingPageActive;
			Tabs tab = currentTab;
			ArrowPagesUtils.onPageSwitchMouse(left, top, new int[]{60, 110}, active, pages, page -> {
				if (tab == Tabs.TAB_TOTAL) statsPageActive = page;
				else if (tab == Tabs.TAB_DUP) dupePageActive = page;
				else missingPageActive = page;
			});
		}

		boolean first = over(mouseX, mouseY, left + 120, top + 107);
		boolean second = over(mouseX, mouseY, left + 141, top + 107);
		if (currentTab == Tabs.TAB_DUP && (first || second)) {
			if (first) dupeHighlight = !dupeHighlight;
			else dupeShowPersonal = !dupeShowPersonal;
			playPressSound();
		} else if (currentTab == Tabs.TAB_MISSING && (first || second)) {
			if (first) missingUseMP = !missingUseMP;
			else missingShowAllTiers = !missingShowAllTiers;
			missing = null;
			playPressSound();
		} else if (currentTab == Tabs.TAB_MISSING && hovered != null) {
			openMissing(hovered);
		}
	}

	private static boolean over(int mouseX, int mouseY, int x, int y) {
		return mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16;
	}

	private static void openMissing(Missing entry) {
		if (Keyboard.isKeyDown(341) || Keyboard.isKeyDown(345)) {
			String displayName = Utils.cleanColour(entry.name()).replace("*", "");
			NotEnoughUpdates.INSTANCE.sendChatMessage("/ahs " + displayName);
		} else if (!NotEnoughUpdates.INSTANCE.manager.displayGuiItemRecipe(entry.id())) {
			NEUOverlay.getTextField().setText("id:" + entry.id());
			NotEnoughUpdates.INSTANCE.overlay.updateSearch();
			NotEnoughUpdates.INSTANCE.overlay.setSearchBarFocus(true);
		}
	}

	private static boolean hasConsumedRiftPrism() {
		var profile = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (profile == null) return false;
		try {
			JsonObject info = GuiProfileViewer.getSelectedProfile().getProfileJson();
			if (info.has("rift") && info.getAsJsonObject("rift").has("access")) {
				profile.hasConsumedRiftPrism = info.getAsJsonObject("rift").getAsJsonObject("access").has("consumed_prism");
			}
		} catch (NullPointerException ignored) {
		}
		return profile.hasConsumedRiftPrism;
	}

	private static int getAbiphoneMagicPower() {
		var profile = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (profile == null) return 0;
		try {
			JsonObject info = GuiProfileViewer.getSelectedProfile().getProfileJson();
			if (info.has("nether_island_player_data")) {
				JsonObject data = info.getAsJsonObject("nether_island_player_data");
				if (data.has("abiphone") && data.getAsJsonObject("abiphone").has("active_contacts")) {
					profile.abiphoneMagicPower = data.getAsJsonObject("abiphone").getAsJsonArray("active_contacts").size() / 2;
				}
			}
		} catch (NullPointerException ignored) {
		}
		return profile.abiphoneMagicPower;
	}

	/** Objet par son identifiant (les teintures n'ont pas le meme champ Java en 26.2 et 26.3). */
	private static ItemStack item(String id) {
		return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)));
	}

	private static void playPressSound() {
		if (NotEnoughUpdates.INSTANCE.config.misc.guiButtonClicks) Utils.playPressSound();
	}
}
