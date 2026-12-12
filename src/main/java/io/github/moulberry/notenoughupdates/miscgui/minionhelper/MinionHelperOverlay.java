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

package io.github.moulberry.notenoughupdates.miscgui.minionhelper;

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.core.util.ArrowPagesUtils;
import io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionData.Kind;
import io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionData.Minion;
import io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionData.Requirement;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Panneau du Minion Helper a cote du menu « Crafted Minions ». */
public final class MinionHelperOverlay {
	private MinionHelperOverlay() {}

	private static final Identifier BACKGROUND = Identifier.parse("notenoughupdates:minion_overlay.png");
	private static final Identifier GREEN_CHECK = Identifier.parse("notenoughupdates:dungeon_map/green_check.png");
	private static final Identifier WHITE_CHECK = Identifier.parse("notenoughupdates:dungeon_map/white_check.png");
	// a gauche du menu, pour ne pas gener la liste d'objets des autres mods
	private static final int[] ARROWS = {-115, 110};
	private static final int PER_PAGE = 7;

	/** Une ligne du panneau : un minion, ou un texte avec son infobulle. */
	private record Line(String text, Minion minion, List<String> hover) {}

	private static boolean filter = true, instantBuy = true;
	private static int page = 0;
	private static List<Line> cache;
	private static int cacheRevision = -1, totalPages = 0;
	private static Object lastScreen;
	private static boolean pressedShift = false, showFullCost = false;

	private static int panelX(AbstractContainerScreen<?> gui) {
		return gui.leftPos - 172;
	}

	public static boolean active(Object screen) {
		var config = NotEnoughUpdates.INSTANCE.config;
		return config != null && config.minionHelper.gui && MinionData.inCraftedMinions(screen);
	}

	// ---- prix ----

	private static double price(String id) {
		Minion minion = MinionData.MINIONS.get(id);
		if (minion != null) return cost(minion, false);
		var auction = NotEnoughUpdates.INSTANCE.manager.auctionManager;
		JsonObject bazaar = auction.getBazaarInfo(id);
		if (bazaar != null) {
			// pas d'offre de vente : on prend l'ordre d'achat (ex. inferno apex)
			String mode = instantBuy && bazaar.has("curr_buy") ? "curr_buy" : "curr_sell";
			return bazaar.has(mode) ? bazaar.get(mode).getAsDouble() : 0;
		}
		double bin = auction.getItemAvgBin(id);
		if (bin >= 1) return bin;
		JsonObject info = auction.getItemAuctionInfo(id);
		if (info == null || !info.has("price")) return 1;
		return info.get("price").getAsDouble() / info.get("count").getAsDouble();
	}

	private static double cost(Minion minion, boolean upgradeOnly) {
		if (minion.items == null || upgradeOnly && minion.customSource != null) return 0;
		double total = minion.coins;
		for (var entry : minion.items.entries()) {
			if (!entry.getKey().equals("SKYBLOCK_PELT")) total += price(entry.getKey()) * entry.getValue();
		}
		if (!upgradeOnly && minion.parent != null) total += cost(minion.parent, false);
		return total;
	}

	private static String coins(double amount) {
		return "§6" + Utils.shortNumberFormat(amount, amount < 3 ? 1 : 0) + " coins";
	}

	private static String costFormat(Minion minion, boolean upgradeOnly) {
		if (upgradeOnly && minion.customSource != null) return minion.customSource;
		if (minion.items == null) return "§c?";
		String result = coins(cost(minion, upgradeOnly));
		if (!upgradeOnly) result = result.replace("§6", "§6§o");
		int pelts = amount(minion, "SKYBLOCK_PELT");
		if (pelts > 0) result += " §8+ §5" + pelts + " Pelts";
		int stars = amount(minion, "SKYBLOCK_NORTH_STAR");
		if (stars > 0) result += " §8+ §d" + stars + " North Stars";
		return result;
	}

	private static int amount(Minion minion, String item) {
		int total = 0;
		if (minion.items != null) for (int n : minion.items.get(item)) total += n;
		return total;
	}

	// ---- lignes ----

	private static List<Line> lines() {
		if (cache != null && cacheRevision == MinionData.revision) return cache;
		cacheRevision = MinionData.revision;
		boolean known = MinionData.profile != null;
		MinionData.refresh();

		Map<Minion, Double> prices = new LinkedHashMap<>();
		MinionData.MINIONS.values().stream()
			.filter(m -> !m.crafted && (!filter || m.meets) && m.name != null)
			.sorted(Comparator.comparing((Minion m) -> m.id))
			.forEach(m -> prices.put(m, cost(m, true)));
		List<Map.Entry<Minion, Double>> sorted = new ArrayList<>(prices.entrySet());
		sorted.sort(Map.Entry.comparingByValue());
		totalPages = (sorted.size() + PER_PAGE - 1) / PER_PAGE;
		page = Math.max(0, Math.min(page, totalPages - 1));

		List<Line> out = new ArrayList<>();
		if (known) {
			out.add(new Line("§8" + sorted.size() + " " + (filter ? "craftable" : "total") + " minions", null, List.of()));
		} else {
			int seen = MinionMenuData.get().pagesSeen.size(), pages = MinionMenuData.get().pageCount;
			out.add(new Line("§8" + sorted.size() + " " + (filter ? "craftable" : "total") + " minions"
				+ (seen < pages ? " §c(pages " + seen + "/" + pages + ")" : ""), null,
				List.of("§cProfile API unavailable", "§7Browse every page of this menu once,",
					"§7then your Collections and Slayer menus", "§7to check requirements.")));
		}

		int need = MinionData.needForNextSlot;
		if (need == -1) {
			out.add(new Line("§8Next slot: ?", null, List.of()));
		} else {
			double total = 0;
			int xp = 0, count = 0, pelts = 0, stars = 0;
			for (var entry : sorted) {
				total += entry.getValue();
				xp += entry.getKey().xp;
				pelts += amount(entry.getKey(), "SKYBLOCK_PELT");
				stars += amount(entry.getKey(), "SKYBLOCK_NORTH_STAR");
				if (++count == need) break;
			}
			String text = coins(total).replace(" coins", "");
			if (pelts > 0) text += " §8+ §5" + pelts + " Pelts";
			if (stars > 0) text += " §8+ §d" + stars + " North Stars";
			List<String> hover;
			if (xp != 0) {
				hover = List.of("§3" + xp + " Skyblock XP §efor next slot",
					"§8DISCLAIMER: This only works if", "§8you follow the helper.");
			} else if (count == 0) {
				hover = List.of("§aAll minions bought!", "§cNo more SkyBlock XP to gain!");
			} else {
				hover = List.of("§cCould not load SkyBlock XP for next slot!");
			}
			out.add(new Line("§8Next slot: §3" + need + " minions", null, hover));
			out.add(new Line("§8Cost: " + text, null, hover));
		}

		for (int i = page * PER_PAGE; i < Math.min(sorted.size(), (page + 1) * PER_PAGE); i++) {
			Minion minion = sorted.get(i).getKey();
			out.add(new Line((minion.meets ? "§9" : "§c") + minion.name.replace(" Minion", "") + " " + minion.tier
				+ " §8- " + costFormat(minion, true).replace(" coins", ""), minion, null));
		}
		cache = out;
		return out;
	}

	private static List<Line> shown() {
		if (MinionData.MINIONS.isEmpty()) {
			NotEnoughUpdates.INSTANCE.manager.ensureItemList();
			return List.of(new Line("§cLoading...", null, List.of("§7If this stays, run §e/neuu reload")));
		}
		return lines();
	}

	private static Line lineAt(AbstractContainerScreen<?> gui, double mx, double my) {
		var font = Minecraft.getInstance().font;
		int x = panelX(gui) + 5;
		int y = gui.topPos + 5;
		int i = 0;
		for (Line line : shown()) {
			int width = font.width(Utils.cleanColour(line.text()));
			if (mx > x && mx < x + width + 4 && my > y && my < y + 11) return line;
			y += ++i == 3 ? 13 : 10;
		}
		return null;
	}

	// ---- rendu ----

	public static void render(AbstractContainerScreen<?> gui, GuiGraphicsExtractor g) {
		if (!active(gui)) return;
		if (lastScreen != gui) {
			lastScreen = gui;
			cache = null;
			MinionData.requestProfile();
		}
		Utils.beginFrame(g);
		int left = panelX(gui);
		int top = gui.topPos;
		List<Line> lines = shown();

		Utils.bindTexture(BACKGROUND);
		Utils.drawTexturedRect(left, top, 168, 128, 0, 1, 0, 1);
		Utils.bindTexture(filter ? GREEN_CHECK : WHITE_CHECK);
		Utils.drawTexturedRect(left + 149, top + 109, 10, 10, 0, 1, 0, 1);
		Utils.drawItemStack(ItemUtils.getCoinItemStack(instantBuy ? 10_000_000 : 100_000), left + 130, top + 106);

		var font = Minecraft.getInstance().font;
		int x = left + 6;
		int y = top + 6;
		int i = 0;
		for (Line line : lines) {
			String text = line.text();
			// le prix (a partir de §6) est en gras avec une ombre, comme dans l'original
			int gold = text.indexOf("§6");
			if (gold >= 0) {
				String price = "§6§l" + text.substring(gold + 2);
				text = text.substring(0, gold);
				int grey = price.indexOf("§8");
				String after = "";
				if (grey >= 0) {
					after = price.substring(grey);
					price = price.substring(0, grey);
				}
				int width = font.width(text);
				Utils.drawStringF(price, x + width, y, true, -1);
				if (!after.isEmpty()) Utils.drawStringF(after, x + width + font.width(price), y, false, -1);
			}
			Utils.drawStringF(text, x, y, false, -1);
			y += ++i == 3 ? 13 : 10;
		}

		if (totalPages > 0) {
			ArrowPagesUtils.onDraw(gui.leftPos, gui.topPos, ARROWS, page, totalPages);
		}
	}

	/** Infobulles du panneau, dessinees apres la liste d'objets NEU. */
	public static void renderHover(AbstractContainerScreen<?> gui, int mx, int my) {
		if (!active(gui)) return;
		List<String> tooltip = null;
		Line line = lineAt(gui, mx, my);
		if (line != null) tooltip = line.minion() != null ? describe(line.minion()) : line.hover();
		if (onButton(gui, mx, my, 149)) {
			tooltip = new ArrayList<>(filter
				? List.of("§aFilter enabled", "§7Only show minions that can be", "§7crafted and meet requirements.")
				: List.of("§cFilter disabled", "§7Show all minions. §cRed ones §7have", "§7missing requirements."));
			tooltip.add("");
			tooltip.add("§eClick to toggle!");
		} else if (onButton(gui, mx, my, 130)) {
			tooltip = new ArrayList<>(instantBuy
				? List.of("§bUse Instant Buy price", "§7Use the price to pay when", "§7buying the item right now.", "§7This will be more expensive!")
				: List.of("§6Use Buy Offer price", "§7Use the price for creating an", "§7offer to buy the item cheaper.", "§7This can take longer!"));
			tooltip.add("");
			tooltip.add("§eClick to toggle!");
		}
		if (tooltip != null && !tooltip.isEmpty()) Utils.drawHoveringText(tooltip, mx, my);
	}

	private static boolean onButton(AbstractContainerScreen<?> gui, double mx, double my, int offset) {
		double x = mx - (panelX(gui) + offset - 3);
		double y = my - (gui.topPos + 106);
		return x > 0 && x < 16 && y > 0 && y < 16;
	}

	private static List<String> describe(Minion minion) {
		List<String> lines = new ArrayList<>();
		lines.add("§9" + minion.name + " " + minion.tier);
		List<Requirement> requirements = MinionData.requirements(minion);
		if (requirements.isEmpty()) lines.add("§cNo requirements loaded!");
		for (Requirement requirement : requirements) lines.add(" §8- §7" + describe(minion, requirement));

		if (minion.items != null && minion.customSource == null) {
			lines.add("");
			if (minion.npc == null) {
				lines.add("§7" + (minion.tier == 1 ? "Full crafting cost: " : "Upgrade cost: ") + costFormat(minion, true));
			} else {
				lines.add("§7Buy from: §9" + minion.npc + " (NPC)");
				lines.add("");
				lines.add("§7Cost: " + costFormat(minion, true));
				if (minion.coins != 0) lines.add(" §8- " + coins(minion.coins));
			}
			for (var entry : grouped(minion).entrySet()) {
				String id = entry.getKey();
				int amount = entry.getValue();
				if (id.equals("SKYBLOCK_PELT")) {
					int have = MinionData.profile == null ? 0 : MinionData.profile.pelts;
					lines.add(" §8- §5" + have + "§8/§5" + amount + " Pelts");
				} else if (id.equals("SKYBLOCK_NORTH_STAR")) {
					lines.add(" §8- §a" + amount + "§7x §dNorth Star");
				} else if (!id.equals("AIR")) {
					lines.add(" §8- §a" + amount + "§7x §f" + NotEnoughUpdates.INSTANCE.manager.getDisplayName(id)
						+ " " + coins(price(id) * amount));
				}
			}
		}
		lines.add("");
		lines.add("§eClick to view recipe!");
		lines.add("§eCtrl-Click to open bazaar!");
		return lines;
	}

	private static Map<String, Integer> grouped(Minion minion) {
		Map<String, Integer> out = new LinkedHashMap<>();
		if (minion.items != null) for (var entry : minion.items.entries()) out.merge(entry.getKey(), entry.getValue(), Integer::sum);
		return out;
	}

	private static String describe(Minion minion, Requirement requirement) {
		Boolean status = MinionData.status(minion, requirement);
		boolean met = Boolean.TRUE.equals(status);
		String colour = status == null ? "§7" : met ? "§a" : "§c";
		String what = requirement.what();
		return switch (requirement.kind()) {
			case COLLECTION -> "Collection: " + colour + what + " level " + requirement.level()
				+ (MinionData.profile != null && MinionData.profile.collectionsDisabled ? " §cAPI DISABLED! §7" : "");
			case SLAYER -> "Slayer: " + colour + capital(what) + " level " + requirement.level();
			case REPUTATION -> {
				String need = String.format(Locale.GERMANY, "%,d", requirement.level());
				if (met || status == null) yield "Reputation: " + colour + need + " §7" + capital(what) + " Reputation";
				int have = Math.max(0, MinionData.profile == null ? MinionMenuData.get().reputation.get(what)
					: what.equals("BARBARIAN") ? MinionData.profile.barbarians : MinionData.profile.mages);
				yield "Reputation: §c" + String.format(Locale.GERMANY, "%,d", have) + "§8/§c" + need
					+ " §7" + capital(what) + " Reputation";
			}
			case CUSTOM -> what;
		};
	}

	private static String capital(String s) {
		return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1).toLowerCase(Locale.ROOT);
	}

	// ---- saisie ----

	public static boolean click(AbstractContainerScreen<?> gui, double mx, double my, int button) {
		if (!active(gui)) return false;
		Line line = lineAt(gui, mx, my);
		if (line != null) {
			if (line.minion() != null) open(line.minion(), button);
			return true;
		}
		Mouse.setPosition(mx, my);
		Mouse.setButtonEvent(button, true);
		if (ArrowPagesUtils.onPageSwitchMouse(gui.leftPos, gui.topPos, ARROWS, page, totalPages, newPage -> {
			page = newPage;
			cache = null;
		})) return true;
		if (onButton(gui, mx, my, 149)) {
			filter = !filter;
		} else if (onButton(gui, mx, my, 130)) {
			instantBuy = !instantBuy;
		} else {
			// le reste du panneau ne doit pas laisser tomber l'objet tenu
			double x = mx - panelX(gui);
			return x >= 0 && x < 168 && my >= gui.topPos && my < gui.topPos + 128;
		}
		page = 0;
		cache = null;
		return true;
	}

	public static boolean key(AbstractContainerScreen<?> gui, int key) {
		if (!active(gui) || totalPages == 0 || key != Keyboard.KEY_LEFT && key != Keyboard.KEY_RIGHT) return false;
		page = Math.max(0, Math.min(totalPages - 1, page + (key == Keyboard.KEY_LEFT ? -1 : 1)));
		cache = null;
		return true;
	}

	private static void open(Minion minion, int button) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (button != 0 || !Minecraft.getInstance().hasControlDown()) {
			neu.manager.displayGuiItemRecipe(minion.id);
			return;
		}
		// Ctrl-clic : ouvre le bazar sur la ressource principale et copie la quantite
		grouped(minion).entrySet().stream()
			.filter(e -> !e.getKey().startsWith("SKYBLOCK_") && neu.manager.auctionManager.getBazaarInfo(e.getKey()) != null)
			.max(Map.Entry.comparingByValue())
			.ifPresent(e -> {
				Minecraft.getInstance().keyboardHandler.setClipboard(String.valueOf(e.getValue()));
				neu.sendChatMessage("/bz " + Utils.cleanColour(neu.manager.getDisplayName(e.getKey())));
			});
	}

	// ---- infobulle des minions du menu ----

	public static void onTooltip(ItemStack stack, List<Component> tooltip) {
		var config = NotEnoughUpdates.INSTANCE.config;
		if (config == null || !config.minionHelper.tooltip
			|| !MinionData.inCraftedMinions(Minecraft.getInstance().gui.screen()) || tooltip.size() < 2) return;
		String name = Utils.cleanColour(stack.getHoverName().getString());
		if (!name.endsWith(" Minion") || tooltip.get(1).getString().contains("You haven't crafted this minion.")) return;

		boolean shift = Minecraft.getInstance().hasShiftDown();
		if (!pressedShift && shift) showFullCost = !showFullCost;
		pressedShift = shift;

		boolean changed = false;
		for (int i = 1; i < tooltip.size(); i++) {
			Minion minion = MinionData.byName(name, MinionData.tierOf(tooltip.get(i).getString()));
			if (minion == null || minion.items == null) continue;
			tooltip.set(i, tooltip.get(i).copy().append(LegacyText.toComponent(" §8- " + costFormat(minion, !showFullCost))));
			changed = true;
		}
		if (changed) {
			tooltip.add(Utils.legacy("§8[Press SHIFT to show " + (showFullCost ? "upgrade" : "full") + " cost]"));
		}
	}
}
