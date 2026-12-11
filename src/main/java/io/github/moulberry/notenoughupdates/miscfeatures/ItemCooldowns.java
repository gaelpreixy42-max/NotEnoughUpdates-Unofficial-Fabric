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

import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.util.LegacyText;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Version reduite d'ItemCooldowns : seul le delai de la capacite de pioche est suivi (utilise par l'overlay de minage).
 * Les barres de durabilite des autres objets ne sont pas portees.
 */
public class ItemCooldowns {
	private static final Pattern PICKAXE_USE = Pattern.compile("You used your .+ Pickaxe Ability!");
	private static final Pattern COOLDOWN = Pattern.compile("Cooldown: (\\d+)s");

	public static long pickaxeUseCooldownMillisRemaining = -1;
	public static long firstLoadMillis = 0;
	public static long pickaxeCooldown = -1;
	private static long lastTick = 0;

	public static void tick() {
		long now = System.currentTimeMillis();
		long delta = lastTick == 0 ? 0 : now - lastTick;
		lastTick = now;
		if (pickaxeUseCooldownMillisRemaining >= 0) pickaxeUseCooldownMillisRemaining -= delta;

		var player = Minecraft.getInstance().player;
		if (player == null) return;
		ItemStack held = player.getMainHandItem();
		if (held.isEmpty()) return;
		String name = BuiltInName.of(held);
		if (!name.endsWith("_pickaxe") && !name.endsWith("_drill") && !name.endsWith("_gauntlet")) return;
		for (var line : held.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY, player,
			net.minecraft.world.item.TooltipFlag.NORMAL)) {
			Matcher m = COOLDOWN.matcher(Utils.cleanColour(LegacyText.toLegacy(line)));
			if (m.find()) {
				pickaxeCooldown = Long.parseLong(m.group(1));
				return;
			}
		}
	}

	public static void onChat(String unformatted) {
		if (pickaxeCooldown != 0 && PICKAXE_USE.matcher(unformatted).matches() && pickaxeCooldown > 0) {
			pickaxeUseCooldownMillisRemaining = pickaxeCooldown * 1000;
		}
	}

	private static class BuiltInName {
		static String of(ItemStack s) {
			return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
		}
	}
}
