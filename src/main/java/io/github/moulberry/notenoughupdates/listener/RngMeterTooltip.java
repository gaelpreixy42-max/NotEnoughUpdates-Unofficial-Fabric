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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** RNG Meter : chances en fractions, runs / boss restants et pieces par unite (ItemTooltipRngListener). */
public final class RngMeterTooltip {
	private RngMeterTooltip() {}

	private static final Pattern ODDS = Pattern.compile("Odds: (.+?) \\(([\\d.]+)%(?: ([\\d.]+)%)?\\)");
	private static final Pattern PROGRESS = Pattern.compile("([\\d,.]+[kKmM]?)\\s*/\\s*([\\d,.]+[kKmM]?)\\s*$");
	private static final Pattern TIER_AMOUNT = Pattern.compile("Tier (.+) amount: (\\d+).*");
	private static final Pattern FLOOR = Pattern.compile("\\b([FM][1-7])\\b");

	private static boolean showFractions = false, pressedShift = false, pressedArrow = false;
	private static int selected = 0;

	public static void apply(ItemStack stack, List<Component> lines, String internalName) {
		var config = NotEnoughUpdates.INSTANCE.config.tooltipTweaks;
		if (!config.rngMeterFractionDisplay && !config.rngMeterRunsNeeded && !config.rngMeterProfitPerUnit) return;
		String title = Utils.getOpenChestName();
		if (!title.endsWith(" RNG Meter") && !slayers().containsKey(title)
			&& lines.stream().noneMatch(l -> ItemTooltipExtras.clean(l).trim().equals("RNG Meter"))) return;

		boolean afterProgress = false;
		for (int i = 0; i < lines.size(); i++) {
			String text = ItemTooltipExtras.clean(lines.get(i)).trim();
			Matcher odds = ODDS.matcher(text);
			if (config.rngMeterFractionDisplay && odds.matches()) {
				boolean shift = Minecraft.getInstance().hasShiftDown();
				if (!pressedShift && shift) showFractions = !showFractions;
				pressedShift = shift;
				if (showFractions) {
					String base = fraction(odds.group(2));
					String chance = odds.group(3) == null ? "§7(1/" + base + ")"
						: "§7(§8§m1/" + base + "§r §71/" + fraction(odds.group(3)) + ")";
					lines.set(i, Utils.legacy("§7Odds: " + odds.group(1) + " " + chance));
				}
				lines.add(++i, Utils.legacy("§8[Press SHIFT to show odds as " + (showFractions ? "percentages" : "fractions") + "]"));
				continue;
			}

			if (afterProgress || text.contains("Dungeon Score:") || text.contains("Slayer XP:") || text.contains("Nucleus XP:")) {
				Matcher progress = PROGRESS.matcher(text);
				if (progress.find()) {
					double having = number(progress.group(1));
					double needed = number(progress.group(2));
					List<String> extra = new ArrayList<>();
					if (config.rngMeterRunsNeeded) {
						runsNeeded(extra, lines, internalName, title, having, needed);
					} else if (config.rngMeterProfitPerUnit) {
						String coins = coinsPer(internalName, needed, 1, 1, 0, title.contains("Catacombs") ? "Score" : "XP");
						if (coins != null) extra.add(coins);
					}
					int at = i + 1;
					for (String s : extra) lines.add(at++, Utils.legacy(s));
					i = at - 1;
				}
				afterProgress = false;
			}
			if (text.contains("Progress:")) afterProgress = true;
		}
	}

	private static void runsNeeded(List<String> out, List<Component> lines, String internalName, String title,
			double having, double needed) {
		Map<String, Integer> data;
		String plural = "Runs", singular = "Run", category;
		if (title.contains("Catacombs")) {
			data = map(Constants.LEVELING, "rng_meter_dungeon_score");
			category = "catacombs";
		} else if (title.contains("Crystal Nucleus")) {
			data = Map.of("§6Completion", 1000);
			category = "nucleus";
		} else {
			if (!title.endsWith(" RNG Meter")) return;
			data = slayers().get(title.substring(0, title.length() - " RNG Meter".length()));
			plural = "Bosses";
			singular = "Boss";
			category = "slayer";
		}
		if (data == null || data.isEmpty()) return;

		int score = repoScore(category, repoType(title, category, lines), internalName);
		if (score != -1) needed = score;

		boolean left = Keyboard.isKeyDown(Keyboard.KEY_LEFT);
		boolean right = Keyboard.isKeyDown(Keyboard.KEY_RIGHT);
		if (!pressedArrow && (left || right)) {
			boolean previous = title.contains("Catacombs") ? right : left;
			selected = Math.max(0, Math.min(data.size() - 1, selected + (previous ? -1 : 1)));
		}
		pressedArrow = left || right;
		if (selected >= data.size()) selected = 0;

		String name = new ArrayList<>(data.keySet()).get(selected);
		int gain = data.get(name);
		if (gain <= 0) return;
		out.add("§9Stats for " + name + "§9: " + (data.size() != 1 ? "[§l← §9Switch §l→§9]" : ""));
		out.add("   §7" + plural + " completed: §e" + format((long) (having / gain))
			+ " §7(of §e" + format((long) (needed / gain)) + " §7needed)");

		if (NotEnoughUpdates.INSTANCE.config.tooltipTweaks.rngMeterProfitPerUnit) {
			int amount = 1;
			for (Component line : lines) {
				Matcher matcher = TIER_AMOUNT.matcher(ItemTooltipExtras.clean(line).trim());
				if (matcher.matches() && Utils.parseRomanNumeral(matcher.group(1)) == selected + 1) {
					amount = Integer.parseInt(matcher.group(2));
				}
			}
			int cost = 0;
			if (category.equals("slayer") && Constants.MISC != null && Constants.MISC.has("slayer_cost")
					&& selected < Constants.MISC.getAsJsonArray("slayer_cost").size()) {
				cost = Constants.MISC.getAsJsonArray("slayer_cost").get(selected).getAsInt();
			}
			String coins = coinsPer(internalName, needed, gain, amount, cost, singular);
			if (coins != null) out.add("   " + coins);
		}
		out.add(" ");
	}

	private static String coinsPer(String internalName, double needed, int multiplier, int amount, int cost, String label) {
		double profit = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarOrBin(internalName, false) * amount;
		if (profit <= 0 || needed <= 0) return null;
		double coins = profit / needed * multiplier - cost;
		return "§7Coins per " + label + ": " + (coins >= 0 ? "§a" : "§c-")
			+ Utils.shortNumberFormat(Math.abs(coins), 0) + " coins";
	}

	private static Map<String, LinkedHashMap<String, Integer>> slayers() {
		Map<String, LinkedHashMap<String, Integer>> out = new LinkedHashMap<>();
		JsonObject leveling = Constants.LEVELING;
		if (leveling == null || !leveling.has("slayer_highest_tier") || !leveling.has("fancy_name_to_slayer")
				|| !leveling.has("slayer_boss_xp") || !leveling.has("slayer_boss_xp_type") || !leveling.has("slayer_tier_colors")) {
			return out;
		}
		for (var entry : leveling.getAsJsonObject("slayer_highest_tier").entrySet()) {
			JsonElement slayer = leveling.getAsJsonObject("fancy_name_to_slayer").get(entry.getKey());
			if (slayer == null) continue;
			JsonElement own = leveling.getAsJsonObject("slayer_boss_xp_type").get(slayer.getAsString());
			var xp = own != null ? own.getAsJsonArray() : leveling.getAsJsonArray("slayer_boss_xp");
			var colours = leveling.getAsJsonArray("slayer_tier_colors");
			LinkedHashMap<String, Integer> tiers = new LinkedHashMap<>();
			for (int i = 0; i < entry.getValue().getAsInt() && i < xp.size() && i < colours.size(); i++) {
				tiers.put(colours.get(i).getAsString() + "Tier " + (i + 1), xp.get(i).getAsInt());
			}
			out.put(entry.getKey(), tiers);
		}
		return out;
	}

	private static Map<String, Integer> map(JsonObject object, String key) {
		Map<String, Integer> out = new LinkedHashMap<>();
		if (object != null && object.has(key)) {
			for (var e : object.getAsJsonObject(key).entrySet()) out.put(e.getKey(), e.getValue().getAsInt());
		}
		return out;
	}

	private static String repoType(String title, String category, List<Component> lines) {
		if (category.equals("catacombs")) {
			Matcher matcher = FLOOR.matcher(title);
			if (matcher.find()) return matcher.group(1);
			for (Component line : lines) {
				matcher = FLOOR.matcher(ItemTooltipExtras.clean(line));
				if (matcher.find()) return matcher.group(1);
			}
			return "";
		}
		return title.endsWith(" RNG Meter") ? title.substring(0, title.length() - " RNG Meter".length()) : title;
	}

	private static int repoScore(String category, String type, String internalName) {
		JsonObject scores = Constants.RNGSCORE;
		if (scores == null || !scores.has(category)) return -1;
		JsonObject types = scores.getAsJsonObject(category);
		if (!types.has(type) || !types.getAsJsonObject(type).has(internalName)) return -1;
		return types.getAsJsonObject(type).get(internalName).getAsInt();
	}

	private static String format(long value) {
		return String.format(Locale.US, "%,d", value);
	}

	private static String fraction(String percent) {
		double value = Double.parseDouble(percent);
		return value <= 0 ? "?" : format((long) (100.0 / value));
	}

	private static double number(String text) {
		String s = text.replace(",", "").toLowerCase(Locale.ROOT);
		double multiplier = s.endsWith("k") ? 1_000 : s.endsWith("m") ? 1_000_000 : 1;
		if (multiplier > 1) s = s.substring(0, s.length() - 1);
		try {
			return Double.parseDouble(s) * multiplier;
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
