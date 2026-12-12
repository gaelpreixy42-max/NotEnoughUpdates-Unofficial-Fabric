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
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.neu.unofficial.util.LegacyText;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Delais de recharge affiches sur les objets : pioches, masques Bonzo et Spirit, Sprayonator, grappin.
 * Celui de la Treecapitator n'est pas repris : Hypixel a remplace le cassage d'arbre par un lancer de hache.
 */
public class ItemCooldowns {
	private static final Pattern PICKAXE_USE = Pattern.compile("You used your .+ Pickaxe Ability!");
	private static final Pattern BONZO_USE = Pattern.compile("Your (\\u269A )*Bonzo's Mask saved your life!");
	private static final Pattern SPIRIT_USE = Pattern.compile("Second Wind Activated! Your Spirit Mask saved your life!");
	private static final Pattern SPRAYONATOR_USE =
		Pattern.compile("SPRAYONATOR! You sprayed Plot - .* with .*!");
	private static final Pattern COOLDOWN = Pattern.compile("Cooldown: (\\d+)s");
	private static final long GRAPPLE_COOLDOWN = 2000;

	public static long pickaxeUseCooldownMillisRemaining = -1;
	public static long firstLoadMillis = 0;
	public static long pickaxeCooldown = -1;
	private static long bonzoMaskCooldown = -1;
	private static long spiritMaskCooldown = -1;
	private static long sprayonatorCooldown = -1;
	private static long bonzoMillisRemaining = -1;
	private static long spiritMillisRemaining = -1;
	private static long sprayonatorMillisRemaining = -1;
	private static long grappleMillisRemaining = -1;

	private static boolean firstLoad = true;
	private static long lastTick = 0;
	private static String lastLocation;
	/** Valeur calculee pour chaque pile, videe a chaque tick (le rendu la demande a chaque image). */
	private static final Map<ItemStack, Float> overrides = new IdentityHashMap<>();

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) onRightClick(player);
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) onRightClick(player);
			return InteractionResult.PASS;
		});
	}

	public static void tick() {
		overrides.clear();
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;
		long now = System.currentTimeMillis();
		long delta = lastTick == 0 ? 0 : now - lastTick;
		lastTick = now;
		if (firstLoad) {
			firstLoadMillis = now;
			firstLoad = false;
		}

		if (pickaxeUseCooldownMillisRemaining >= 0) pickaxeUseCooldownMillisRemaining -= delta;
		if (bonzoMillisRemaining >= 0) bonzoMillisRemaining -= delta;
		if (spiritMillisRemaining >= 0) spiritMillisRemaining -= delta;
		if (sprayonatorMillisRemaining >= 0) sprayonatorMillisRemaining -= delta;
		if (grappleMillisRemaining >= 0) grappleMillisRemaining -= delta;

		String location = SBInfo.getInstance().getLocation();
		if ("mineshaft".equals(location) && !location.equals(lastLocation) && pickaxeCooldown > 0) {
			pickaxeUseCooldownMillisRemaining = 0;
		}
		lastLocation = location;
	}

	private static void onRightClick(Player player) {
		if (grappleMillisRemaining >= 0 || player.fishing == null) return;
		if (!"GRAPPLING_HOOK".equals(internalName(player.getMainHandItem()))) return;
		if (!NotEnoughUpdates.INSTANCE.config.itemOverlays.enableGrappleOverlay || wearsBatArmour(player)) return;
		grappleMillisRemaining = GRAPPLE_COOLDOWN;
	}

	/** L'ensemble Bat Person supprime le delai du grappin. */
	private static boolean wearsBatArmour(Player player) {
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			String name = internalName(player.getItemBySlot(slot));
			if (name == null || !name.startsWith("BAT_PERSON_")) return false;
		}
		return true;
	}

	public static void onChat(String unformatted) {
		var config = NotEnoughUpdates.INSTANCE.config;
		if (PICKAXE_USE.matcher(unformatted).matches()) {
			pickaxeCooldown = findCooldown(ItemCooldowns::isPickaxe, pickaxeCooldown);
			if (pickaxeCooldown > 0) pickaxeUseCooldownMillisRemaining = pickaxeCooldown * 1000;
		}
		if (config.itemOverlays.bonzoAbility && BONZO_USE.matcher(unformatted).matches()) {
			bonzoMaskCooldown = findCooldown(ItemCooldowns::isBonzoMask, bonzoMaskCooldown);
			if (bonzoMaskCooldown > 0) bonzoMillisRemaining = bonzoMaskCooldown * 1000;
		}
		if (config.itemOverlays.spiritAbility && SPIRIT_USE.matcher(unformatted).matches()) {
			spiritMaskCooldown = findCooldown(ItemCooldowns::isSpiritMask, spiritMaskCooldown);
			if (spiritMaskCooldown > 0) spiritMillisRemaining = spiritMaskCooldown * 1000;
		}
		if (config.garden.sprayonatorCooldown && SPRAYONATOR_USE.matcher(unformatted).matches()) {
			sprayonatorCooldown = findCooldown("SPRAYONATOR"::equals, sprayonatorCooldown);
			if (sprayonatorCooldown > 0) sprayonatorMillisRemaining = sprayonatorCooldown * 1000;
		}
		overrides.clear();
	}

	/** Cherche l'objet dans l'inventaire puis sur la tete, et lit son delai dans sa description. */
	private static long findCooldown(Predicate<String> wanted, long fallback) {
		var player = Minecraft.getInstance().player;
		if (player == null) return fallback;
		long found = fallback;
		for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
			found = cooldownIf(stack, wanted, found);
		}
		return cooldownIf(player.getItemBySlot(EquipmentSlot.HEAD), wanted, found);
	}

	private static long cooldownIf(ItemStack stack, Predicate<String> wanted, long fallback) {
		String name = internalName(stack);
		if (name == null || !wanted.test(name)) return fallback;
		long cooldown = readCooldown(stack);
		return cooldown > 0 ? cooldown : fallback;
	}

	private static long readCooldown(ItemStack stack) {
		for (var line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			Matcher m = COOLDOWN.matcher(Utils.cleanColour(LegacyText.toLegacy(line)));
			if (m.find()) return Long.parseLong(m.group(1));
		}
		return -1;
	}

	private static String internalName(ItemStack stack) {
		return stack.isEmpty() ? null : NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(stack);
	}

	private static boolean isPickaxe(String name) {
		if (name.endsWith("_PICKAXE")) return true;
		if (name.contains("_DRILL_")) return Character.isDigit(name.charAt(name.length() - 1));
		return name.equals("GEMSTONE_GAUNTLET") || name.equals("PICKONIMBUS") || name.equals("DIVAN_DRILL") ||
			name.equals("BINGONIMBUS_2000");
	}

	private static boolean isBonzoMask(String name) {
		return name.equals("BONZO_MASK") || name.equals("STARRED_BONZO_MASK");
	}

	private static boolean isSpiritMask(String name) {
		return name.equals("SPIRIT_MASK") || name.equals("STARRED_SPIRIT_MASK");
	}

	/** @return la part du delai qui reste (0 a 1), ou -1 s'il n'y a rien a afficher. */
	private static float remaining(ItemStack stack) {
		String name = internalName(stack);
		if (name == null) return -1;
		var config = NotEnoughUpdates.INSTANCE.config;
		if (isPickaxe(name)) {
			return config.itemOverlays.pickaxeAbility ? fraction(stack, pickaxeUseCooldownMillisRemaining, pickaxeCooldown) : -1;
		}
		if (name.equals("GRAPPLING_HOOK")) {
			return grappleMillisRemaining < 0 ? -1 : grappleMillisRemaining / (float) GRAPPLE_COOLDOWN;
		}
		if (config.itemOverlays.bonzoAbility && isBonzoMask(name)) {
			return fraction(stack, bonzoMillisRemaining, bonzoMaskCooldown);
		}
		if (config.itemOverlays.spiritAbility && isSpiritMask(name)) {
			return fraction(stack, spiritMillisRemaining, spiritMaskCooldown);
		}
		if (config.garden.sprayonatorCooldown && name.equals("SPRAYONATOR")) {
			return fraction(stack, sprayonatorMillisRemaining, sprayonatorCooldown);
		}
		return -1;
	}

	private static float fraction(ItemStack stack, long millisRemaining, long knownCooldown) {
		if (millisRemaining < 0) return -1;
		long own = readCooldown(stack);
		long cooldown = own > 0 ? own : knownCooldown;
		return cooldown <= 0 ? -1 : Math.min(1f, millisRemaining / (cooldown * 1000f));
	}

	/** Dessine le delai restant sur une pile, apres ses decorations habituelles. */
	public static void renderSlot(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu.config == null || stack.isEmpty() || !neu.hasSkyblockScoreboard()) return;
		float left = overrides.computeIfAbsent(stack, ItemCooldowns::remaining);
		if (left < 0) return;

		if (neu.config.itemOverlays.oldCooldowns) {
			int barWidth = Math.round(13f - left * 13f);
			int colour = Math.round(255f - left * 255f);
			g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
			g.fill(x + 2, y + 13, x + 14, y + 14, 0xFF000000 | ((255 - colour) / 4) << 16 | 64 << 8);
			g.fill(x + 2, y + 13, x + 2 + barWidth, y + 14, 0xFF000000 | (255 - colour) << 16 | colour << 8);
		} else {
			g.fill(x, y + Math.round(16f * (1f - left)), x + 16, y + 16, 0x7FFFFFFF);
		}
	}
}
