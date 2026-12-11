/*
 * Copyright (C) 2022 NotEnoughUpdates contributors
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

package io.github.moulberry.notenoughupdates.miscfeatures.item.enchants;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.LRUCache;
import io.github.moulberry.notenoughupdates.util.LateBindingChroma;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;

public class EnchantStyleCustomizer {

	public static EnchantStyleCustomizer INSTANCE = new EnchantStyleCustomizer();

	LRUCache<String, LateBindingChroma> enchantLineCache = LRUCache.memoize(this::replaceEnchantLine, 1000);
	List<String> lastEnchant = new ArrayList<>();

	public LateBindingChroma replaceEnchantLine(String originalLine) {
		var line = originalLine;
		Set<String> alreadyReplacedEnchants = new HashSet<>();
		for (String enchantMatcherStr : NotEnoughUpdates.INSTANCE.config.hidden.enchantColours) {
			var enchantMatcherP = EnchantMatcher.fromSaveFormatMemoized.apply(enchantMatcherStr);
			if (!enchantMatcherP.isPresent()) continue;
			var enchantMatcher = enchantMatcherP.get();
			Matcher matcher;
			var matchIterations = 0;
			var last = 0;
			while ((matcher = enchantMatcher.getPatternWithLevels().matcher(line)).find(last) && matchIterations++ < 5) {
				var enchantName = matcher.group(EnchantMatcher.GROUP_ENCHANT_NAME);
				var levelText = matcher.group(EnchantMatcher.GROUP_LEVEL);
				if (enchantName == null || levelText == null
					|| levelText.isEmpty() || enchantName.isEmpty()) continue;
				String cleanEnchantName = Utils.cleanColour(enchantName);
				if (cleanEnchantName.startsWith(" ")) {
					last = matcher.end();
					continue;
				}

				var level = Utils.parseIntOrRomanNumeral(levelText);
				if (!enchantMatcher.doesLevelMatch(level)) {
					last = matcher.end();
					continue;
				}

				if (alreadyReplacedEnchants.contains(cleanEnchantName)) continue;
				alreadyReplacedEnchants.add(cleanEnchantName);

				var startMatch = matcher.start();
				var endLevel = matcher.end(EnchantMatcher.GROUP_LEVEL);

				var parsed = line.substring(0, startMatch)
					+ enchantMatcher.getFormatting() + enchantName + " " + levelText;
				line = parsed + (endLevel >= line.length() ? "" : line.substring(endLevel));
				last = parsed.length();
			}
		}
		return LateBindingChroma.of(line);
	}

	public void cacheInvalidate() {
		enchantLineCache.clearCache();
	}

	public void onItemTooltip(net.minecraft.world.item.ItemStack stack, java.util.List<net.minecraft.network.chat.Component> lines) {
		if (NotEnoughUpdates.INSTANCE.config.hidden.enchantColours.isEmpty()) return;
		var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (data == null) return;
		var extraAttributes = data.copyTag().getCompound("ExtraAttributes").orElse(null);
		if (extraAttributes == null) return;
		boolean hasEnchants = extraAttributes.getCompound("enchantments").map(t -> !t.keySet().isEmpty()).orElse(false)
			|| extraAttributes.getCompound("attributes").map(t -> !t.keySet().isEmpty()).orElse(false);
		if (!hasEnchants) return;
		if (!lastEnchant.equals(NotEnoughUpdates.INSTANCE.config.hidden.enchantColours)
			|| !NotEnoughUpdates.INSTANCE.config.misc.cacheItemEnchant) {
			cacheInvalidate();
			lastEnchant = new ArrayList<>(NotEnoughUpdates.INSTANCE.config.hidden.enchantColours);
		}
		int lineIndex = 0;
		for (var iterator = lines.listIterator(); iterator.hasNext(); ) {
			String nextLine = org.neu.unofficial.util.LegacyText.toLegacy(iterator.next());
			String replacedLine = enchantLineCache.apply(nextLine).render(lineIndex++);
			if (!nextLine.equals(replacedLine)) {
				iterator.set(Utils.legacy(replacedLine));
			}
		}
	}

}
