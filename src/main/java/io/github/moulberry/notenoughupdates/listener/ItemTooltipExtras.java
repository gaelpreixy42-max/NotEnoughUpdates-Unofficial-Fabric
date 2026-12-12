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

package io.github.moulberry.notenoughupdates.listener;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.ItemPriceInformation;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.util.LegacyText;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Complements d'infobulle de l'original (ItemTooltipListener, ItemTooltipEssenceShopListener, TooltipTextScrolling). */
public final class ItemTooltipExtras {
	private ItemTooltipExtras() {}

	private static final Pattern PET = Pattern.compile("(Farming|Combat|Fishing|Mining|Foraging|Enchanting|Alchemy) (Mount|Pet|Morph).*");
	private static final Pattern PET_XP = Pattern.compile(".* [\\d,.]+[kKmM]?/[\\d,.]+[kKmM]?");
	private static final Pattern GEM = Pattern.compile(
		"(ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_(RUBY|AMBER|SAPPHIRE|JADE|AMETHYST|TOPAZ|JASPER|OPAL|AQUAMARINE|CITRINE|ONYX|PERIDOT)_GEM");
	private static final Pattern ESSENCE = Pattern.compile("([\\d,]+) (.+) Essence");
	private static final DecimalFormat XP_FORMAT = new DecimalFormat("#,###,###.###");

	private static String gemRarity = "COMMON";
	private static boolean showGem = true, pressedShift = false, pressedArrow = false;

	public static String clean(Component line) {
		return line.getString().replaceAll("§.", "");
	}

	public static void apply(ItemStack stack, List<Component> lines, String internalName) {
		var config = NotEnoughUpdates.INSTANCE.config.tooltipTweaks;
		if (lines.isEmpty()) return;
		if (config.petExtendExp) petXp(stack, lines);
		if (config.hideDefaultReforgeStats) hideReforgeStats(lines);
		if (config.showGemstoneStats) gemstone(lines, internalName);
		if (config.missingEnchantList) missingEnchants(stack, lines);
		if (config.essencePriceInEssenceShop) essenceShop(lines);
		if (config.showPriceInfoAucItem) auctionPrices(stack, lines, internalName);
	}

	private static void petXp(ItemStack stack, List<Component> lines) {
		if (lines.size() < 7 || !PET.matcher(clean(lines.get(1))).matches()) return;
		int xpLine = -1;
		for (int i = lines.size() - 1; i >= 0; i--) {
			String text = clean(lines.get(i)).trim();
			if (text.equals("MAX LEVEL")) return;
			if (PET_XP.matcher(text).matches()) {
				xpLine = i;
				break;
			}
		}
		if (xpLine < 0) return;
		var tag = ItemUtils.getLegacyTag(stack);
		if (tag == null) return;
		PetInfoOverlay.Pet pet = PetInfoOverlay.getPetFromStack(tag);
		if (pet == null || pet.petLevel == null) return;
		String legacy = LegacyText.toLegacy(lines.get(xpLine));
		int space = legacy.lastIndexOf(' ');
		if (space > 0) lines.set(xpLine, Utils.legacy(legacy.substring(0, space)));
		lines.add(xpLine + 1, Utils.legacy("§7EXP: §e" + XP_FORMAT.format(pet.petLevel.getExpInCurrentLevel())
			+ "§6/§e" + XP_FORMAT.format(pet.petLevel.getExpRequiredForNextLevel())));
	}

	private static void hideReforgeStats(List<Component> lines) {
		if (lines.size() < 3 || !clean(lines.get(1)).trim().equals("Reforge Stone")) return;
		int start = -1, end = -1;
		for (int i = lines.size() - 1; i >= 0; i--) {
			String text = clean(lines.get(i));
			if (text.contains("REFORGE STONE") || text.contains("Requires Mining Skill Level")) end = i;
			if (text.contains("(Legendary):")) {
				start = i;
				break;
			}
		}
		if (start >= 0 && start < end) lines.subList(start, end).clear();
	}

	private static void gemstone(List<Component> lines, String internalName) {
		if (!GEM.matcher(internalName).matches() || Constants.GEMSTONES == null) return;
		String[] split = internalName.split("_");
		String tier = split[0], type = split[1];
		JsonObject types = Constants.GEMSTONES.getAsJsonObject("gemstoneTypes");
		if (types == null || !types.has(type) || !types.getAsJsonObject(type).getAsJsonObject("stats").has(tier)) return;
		JsonObject info = types.getAsJsonObject(type);

		boolean shift = Minecraft.getInstance().hasShiftDown();
		if (!pressedShift && shift) showGem = !showGem;
		pressedShift = shift;

		List<String> out = new ArrayList<>();
		out.add("§8[Press SHIFT to " + (showGem ? "hide" : "show") + " extra info]");
		if (showGem) {
			List<Map.Entry<String, JsonElement>> rarities = new ArrayList<>(info.getAsJsonObject("stats").getAsJsonObject(tier).entrySet());
			if (rarities.isEmpty()) return;
			int index = rarities.size() - 1;
			for (int i = 0; i < rarities.size(); i++) {
				if (rarities.get(i).getKey().equalsIgnoreCase(gemRarity)) {
					index = i;
					break;
				}
			}
			boolean left = Keyboard.isKeyDown(Keyboard.KEY_LEFT);
			boolean right = Keyboard.isKeyDown(Keyboard.KEY_RIGHT);
			if (!pressedArrow && (left || right)) {
				index = Math.max(0, Math.min(rarities.size() - 1, index + (left ? -1 : 1)));
				gemRarity = rarities.get(index).getKey();
			}
			pressedArrow = left || right;

			double stat = rarities.get(index).getValue().getAsDouble();
			String statText = stat == 0 ? "???" : stat % 1 == 0 ? String.valueOf(Math.round(stat)) : String.valueOf(stat);
			int removal = Constants.GEMSTONES.getAsJsonObject("removalCosts").get(tier).getAsInt();
			if (info.has("chiselBonus")) {
				out.add("");
				String bonus = info.get("chiselBonus").getAsString().replace("{}",
					Constants.GEMSTONES.getAsJsonObject("chiselPercentages").get(tier).getAsString());
				StringBuilder line = new StringBuilder("§9Chisel bonus:");
				int length = 13;
				for (String word : bonus.split(" ")) {
					if (length + word.length() > 32) {
						out.add(line.toString());
						line = new StringBuilder("  §9");
						length = 2;
					}
					line.append(' ').append(word);
					length += word.length() + 1;
				}
				out.add(line.toString());
				out.add("");
			}
			String rarity = rarities.get(index).getKey();
			out.add("§9Stats for " + org.neu.unofficial.ReforgeStoneStats.RARITY.getOrDefault(rarity, rarity) + "§9: [§l← §9Switch §l→§9]");
			out.add("  §7" + info.get("statName").getAsString() + ": §a+" + statText);
			out.add("");
			out.add("§9Removal Cost: §6" + String.format(Locale.US, "%,d", removal) + (removal == 1 ? " coin" : " coins"));
			out.add("§8Combinable in Gemstone Grinder or The Hex");
			out.add("");
		}
		int at = lines.size() > 1 && clean(lines.get(1)).contains("Collection Item") ? 3 : 1;
		at = Math.min(at, lines.size());
		for (String line : out) lines.add(at++, Utils.legacy(line));
	}

	private static void missingEnchants(ItemStack stack, List<Component> lines) {
		if (!Minecraft.getInstance().hasShiftDown() || Constants.ENCHANTS == null) return;
		CompoundTag attributes = ItemUtils.extraAttributes(stack);
		if (attributes == null) return;
		Set<String> ids = attributes.getCompoundOrEmpty("enchantments").keySet();
		if (ids.isEmpty()) return;
		try {
			Set<String> ignored = new HashSet<>();
			for (JsonElement pool : Constants.ENCHANTS.getAsJsonArray("enchant_pools")) {
				Set<String> current = new HashSet<>();
				for (JsonElement id : pool.getAsJsonArray()) current.add(id.getAsString());
				if (current.stream().anyMatch(ids::contains)) ignored.addAll(current);
			}
			JsonArray all = null;
			JsonObject byType = Constants.ENCHANTS.getAsJsonObject("enchants");
			for (int i = lines.size() - 1; i >= 0 && all == null; i--) {
				String text = clean(lines.get(i));
				for (String rarity : Utils.rarityArr) {
					String name = rarity.replaceAll("§.", "");
					for (var entry : byType.entrySet()) {
						if (text.contains(name + " " + entry.getKey()) || text.contains(name + " DUNGEON " + entry.getKey())) {
							all = entry.getValue().getAsJsonArray();
						}
					}
					if (all != null) break;
				}
			}
			if (all == null) return;

			boolean found = false;
			int at = -1;
			for (int i = 0; i < lines.size(); i++) {
				String text = clean(lines.get(i));
				if (ids.stream().anyMatch(id -> text.contains(pretty(id)))) {
					found = true;
				} else if (found && text.trim().isEmpty()) {
					at = i;
					break;
				}
			}
			if (at < 0) return;

			List<String> missing = new ArrayList<>();
			for (JsonElement e : all) {
				String id = e.getAsString();
				if (!id.startsWith("ultimate_") && !ignored.contains(id) && !ids.contains(id)) missing.add(pretty(id));
			}
			if (missing.isEmpty()) return;
			List<String> out = new ArrayList<>();
			out.add("");
			StringBuilder line = new StringBuilder("§cMissing: §7");
			int length = 9;
			for (int i = 0; i < missing.size(); i++) {
				String name = missing.get(i);
				if (length + name.length() > 40) {
					out.add(line.toString());
					line = new StringBuilder("§7");
					length = 0;
				}
				line.append(name);
				if (i < missing.size() - 1) line.append(", ");
				length += name.length() + 2;
			}
			out.add(line.toString());
			for (String s : out) lines.add(at++, Utils.legacy(s));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private static String pretty(String id) {
		StringBuilder sb = new StringBuilder();
		for (String word : id.split("_")) {
			if (word.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1).toLowerCase(Locale.ROOT));
		}
		return sb.toString();
	}

	private static void essenceShop(List<Component> lines) {
		if (!Utils.getOpenChestName().endsWith(" Essence Shop")) return;
		for (int i = 1; i < lines.size(); i++) {
			if (!clean(lines.get(i - 1)).contains("Cost")) continue;
			Matcher matcher = ESSENCE.matcher(clean(lines.get(i)).trim());
			if (!matcher.matches()) continue;
			JsonObject bazaar = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(
				"ESSENCE_" + matcher.group(2).toUpperCase(Locale.ROOT));
			if (bazaar == null || !bazaar.has("curr_sell")) continue;
			double price = bazaar.get("curr_sell").getAsDouble() * Integer.parseInt(matcher.group(1).replace(",", ""));
			lines.set(i, lines.get(i).copy().append(Utils.legacy(" §7(§6" + Utils.shortNumberFormat(price, 0) + " coins§7)")));
		}
	}

	private static void auctionPrices(ItemStack stack, List<Component> lines, String internalName) {
		for (int i = 0; i < lines.size(); i++) {
			String text = clean(lines.get(i)).trim();
			if (!text.startsWith("Buy it now: ") && !text.startsWith("Bidder: ") && !text.startsWith("Starting bid: ")) continue;
			List<String> out = new ArrayList<>();
			if (!Minecraft.getInstance().hasShiftDown()) {
				out.add("");
				out.add("§7[SHIFT for Price Info]");
			} else {
				ItemPriceInformation.addToTooltip(out, internalName, stack);
			}
			int at = i + 1;
			for (String s : out) lines.add(at++, Utils.legacy(s));
			return;
		}
	}

	// Defilement des infobulles (TooltipTextScrolling)
	private static String lastContent = null;
	private static long lastShown = 0;
	private static int scrollOffset = 0, lastSize = 0;

	public static void scrollWheel(double amount) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu == null || neu.config == null || !neu.config.tooltipTweaks.scrollableTooltips || amount == 0) return;
		int max = Math.max(lastSize - 1, 0);
		scrollOffset = Math.max(-max, Math.min(max, scrollOffset + (amount > 0 ? 1 : -1)));
	}

	public static void scroll(List<Component> lines) {
		if (!NotEnoughUpdates.INSTANCE.config.tooltipTweaks.scrollableTooltips) return;
		StringBuilder content = new StringBuilder();
		for (Component line : lines) content.append(line.getString()).append('\n');
		long now = System.currentTimeMillis();
		if (!content.toString().equals(lastContent) || now - lastShown > 200) scrollOffset = 0;
		lastContent = content.toString();
		lastShown = now;
		lastSize = lines.size();
		for (int i = 0; i < scrollOffset && lines.size() > 1; i++) lines.remove(0);
		for (int i = 0; i < -scrollOffset && lines.size() > 1; i++) lines.remove(lines.size() - 1);
	}
}
