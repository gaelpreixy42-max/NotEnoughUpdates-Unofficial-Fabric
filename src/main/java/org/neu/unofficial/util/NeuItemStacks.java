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

package org.neu.unofficial.util;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import org.neu.unofficial.repo.NeuItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Construit des ItemStack d'affichage a partir des items du NEU-REPO. */
public final class NeuItemStacks {
	private static final Map<String, ItemStack> CACHE = new ConcurrentHashMap<>();
	private static final Pattern TEXTURE_VALUE = Pattern.compile("Value:\"([A-Za-z0-9+/=]+)\"");
	private static final Pattern DISPLAY_COLOR = Pattern.compile("display:\\{[^}]*?\\bcolor:(-?\\d+)");
	private static final Pattern SKULL_ID = Pattern.compile("SkullOwner:\\{Id:\"([0-9a-fA-F-]{32,36})\"");

	private NeuItemStacks() {}

	public static ItemStack of(NeuItem item) {
		return CACHE.computeIfAbsent(item.internalName(), k -> build(item));
	}

	public static void clearCache() { CACHE.clear(); }

	/** Construit l'item d'affichage a partir du JSON d'un item du repo (equivalent de NEUManager.jsonToStack). */
	public static ItemStack fromJson(com.google.gson.JsonObject json) {
		NeuItem item = org.neu.unofficial.repo.NeuRepo.parseItem(json);
		return item == null ? new ItemStack(Items.BARRIER) : build(item).copy();
	}

	private static Item resolveItem(NeuItem item) {
		// 1) l'id tel quel (le repo est en partie migre vers les ids modernes)
		Identifier id = Identifier.tryParse(item.itemId());
		if (id != null && !isLegacySkull(item)) {
			var direct = BuiltInRegistries.ITEM.getOptional(id);
			if (direct.isPresent()) return direct.get();
		}
		// 2) conversion des anciens ids 1.8.9 (id + damage)
		Identifier modern = Identifier.tryParse(LegacyItems.modernId(item.itemId(), item.damage()));
		if (modern != null) return BuiltInRegistries.ITEM.getOptional(modern).orElse(Items.BARRIER);
		return Items.BARRIER;
	}

	/** Tete personnalisee a partir d'une texture Base64 (equivalent du SkullOwner construit a la main dans NEUOverlay). */
	public static ItemStack headFromTexture(String base64) {
		ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
		applySkin(stack, "Value:\"" + base64 + "\"");
		return stack;
	}

	private static boolean isLegacySkull(NeuItem item) {
		return item.itemId().equals("minecraft:skull");
	}

	private static ItemStack build(NeuItem item) {
		Item base = resolveItem(item);
		ItemStack stack = new ItemStack(base);
		if (base == Items.PLAYER_HEAD) applySkin(stack, item.nbtTag());
		applyDyeColor(stack, item.nbtTag());
		stack.set(DataComponents.CUSTOM_NAME, LegacyText.toComponent(item.displayName()));
		Identifier packModel = ResourcePackItemModels.modelFor(item.internalName(), item.nbtTag());
		if (packModel != null) stack.set(DataComponents.ITEM_MODEL, packModel);
		List<Component> lore = new ArrayList<>(item.lore().size());
		for (String line : item.lore()) lore.add(LegacyText.toComponent(line));
		stack.set(DataComponents.LORE, new ItemLore(lore));
		Identifier style = rarityTooltipStyle(item.lore());
		if (style != null) stack.set(DataComponents.TOOLTIP_STYLE, style);
		return stack;
	}

	private static final String[] RARITIES = {"VERY SPECIAL", "ULTIMATE", "SUPREME", "MYTHIC", "LEGENDARY", "DIVINE", "EPIC", "UNCOMMON", "COMMON", "RARE", "SPECIAL", "ADMIN"};

	/** Style de bulle "hypixel_skyblock:<rarete>" (pack officiel Hypixel) : cadre colore selon la ligne de rarete du lore. Sans le pack, Minecraft retombe sur le style normal. */
	public static Identifier rarityTooltipStyle(List<String> lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			// un objet recombobule a un caractere parasite devant la rarete ("a LEGENDARY ...")
			String line = lore.get(i).replaceAll("\u00a7.", "").trim().replaceFirst("^\\S{1,2} (?=[A-Z]{4})", "");
			for (String r : RARITIES) {
				if (line.startsWith(r)) {
					String n = r.toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
					// Sans le pack Hypixel les sprites n'existent pas : on garde le tooltip normal (sinon texture magenta).
					var rm = net.minecraft.client.Minecraft.getInstance().getResourceManager();
					for (String part : new String[]{"_frame", "_background"}) {
						if (rm.getResource(Identifier.fromNamespaceAndPath("hypixel_skyblock", "textures/gui/sprites/tooltip/" + n + part + ".png")).isEmpty()) return null;
					}
					return Identifier.fromNamespaceAndPath("hypixel_skyblock", n);
				}
			}
		}
		return null;
	}

	/** Couleur des armures en cuir : display.color (NBT 1.8) -> composant DYED_COLOR. */
	private static void applyDyeColor(ItemStack stack, String nbt) {
		if (nbt == null) return;
		Matcher m = DISPLAY_COLOR.matcher(nbt);
		if (!m.find()) return;
		try {
			stack.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(Integer.parseInt(m.group(1)) & 0xFFFFFF));
		} catch (NumberFormatException ignored) {
		}
	}

	/** Applique la texture de tete (SkullOwner...textures...Value) trouvee dans le NBT 1.8.9 de l'item. */
	private static void applySkin(ItemStack stack, String nbt) {
		if (nbt == null) return;
		Matcher tex = TEXTURE_VALUE.matcher(nbt);
		if (!tex.find()) return;
		UUID uuid;
		Matcher idm = SKULL_ID.matcher(nbt);
		try {
			uuid = idm.find() ? UUID.fromString(idm.group(1)) : UUID.nameUUIDFromBytes(tex.group(1).getBytes());
		} catch (IllegalArgumentException e) {
			uuid = UUID.nameUUIDFromBytes(tex.group(1).getBytes());
		}
		// Quelques items du repo ont une texture mal encodee : on les ignore plutot que de laisser Minecraft journaliser une erreur.
		try {
			String decoded = new String(java.util.Base64.getDecoder().decode(tex.group(1)), java.nio.charset.StandardCharsets.UTF_8);
			com.google.gson.JsonParser.parseString(decoded);
			if (!decoded.contains("textures")) return;
		} catch (RuntimeException e) {
			return;
		}
		PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", tex.group(1))));
		stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(uuid, "neu", props)));
	}
}
