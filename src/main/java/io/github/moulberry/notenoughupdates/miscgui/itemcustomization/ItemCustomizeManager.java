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
package io.github.moulberry.notenoughupdates.miscgui.itemcustomization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NEUManager;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.ChromaColour;
import io.github.moulberry.notenoughupdates.core.config.ConfigUtil;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.neu.unofficial.util.LegacyItems;
import org.neu.unofficial.util.LegacyText;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Personnalisation d'objets (nom, glint, couleur de cuir, objet affiche, tetes animees).
 * Version 26.x : au lieu de modifier le rendu OpenGL, on remplace la pile d'items a l'affichage
 * (voir GuiGraphicsExtractorMixin) et dans les infobulles.
 */
public class ItemCustomizeManager {
	public static boolean disableTextureBinding = false;

	public static final String DEFAULT_GLINT_COLOR = ChromaColour.special(0, 0xcc, 0x6419FF);

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ItemDataMap itemDataMap = new ItemDataMap();

	public static class ItemDataMap {
		public HashMap<String, ItemData> itemData = new HashMap<>();
	}

	public static class ItemData {
		public String customName = null;
		public String customNamePrefix = "";
		public boolean overrideEnchantGlint = false;
		public boolean enchantGlintValue;

		public String customGlintColour = DEFAULT_GLINT_COLOR;

		public String customLeatherColour = null;
		public String[] animatedLeatherColours = null;
		public int animatedDyeTicks = 2;
		public DyeMode dyeMode = DyeMode.CYCLING;

		public String defaultItem = null;
		public String customItem = null;
	}

	public static void putItemData(String uuid, ItemData data) {
		itemDataMap.itemData.put(uuid, data);
	}

	public static void removeItemData(String uuid) {
		itemDataMap.itemData.remove(uuid);
	}

	public static ItemData getDataForItem(ItemStack stack) {
		if (stack == null || stack.isEmpty() || itemDataMap.itemData.isEmpty()) return null;
		String uuid = NEUManager.getUUIDForItem(stack);
		return uuid == null ? null : itemDataMap.itemData.get(uuid);
	}

	public static void tick() {
		disableTextureBinding = false;
	}

	public static void loadCustomization(File file) {
		itemDataMap = ConfigUtil.loadConfig(ItemDataMap.class, file, GSON);
		if (itemDataMap == null) itemDataMap = new ItemDataMap();
	}

	public static void saveCustomization(File file) {
		ConfigUtil.saveConfig(itemDataMap, file, GSON);
	}

	// ------------------------------------------------------------------ resolution de l'objet affiche

	/** "diamond_sword", "minecraft:stone:1" (ancien format), "skull:ID"... -> Item, ou null. */
	public static Item resolveItem(String customItem) {
		if (customItem == null || customItem.isEmpty()) return null;
		String[] seg = customItem.split(":");
		if (seg.length == 0) return null;
		String name = seg[0].trim().toLowerCase(Locale.ROOT);
		if (name.equals("minecraft") && seg.length > 1) name = seg[1].trim().toLowerCase(Locale.ROOT);
		if (name.equals("skull")) return Items.PLAYER_HEAD;
		Identifier id = Identifier.tryParse(name.contains(":") ? name : "minecraft:" + name);
		if (id != null) {
			Optional<Item> direct = BuiltInRegistries.ITEM.getOptional(id).map(i -> i);
			if (direct.isPresent() && direct.get() != Items.AIR) return direct.get();
		}
		try {
			int damage = 0;
			if (seg.length > 1 && !seg[0].equals("minecraft")) damage = Integer.parseInt(seg[1].trim());
			Identifier modern = Identifier.tryParse(LegacyItems.modernId("minecraft:" + name, damage));
			if (modern != null) {
				Optional<Item> legacy = BuiltInRegistries.ITEM.getOptional(modern).map(i -> i);
				if (legacy.isPresent() && legacy.get() != Items.BARRIER) return legacy.get();
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	public static String registryName(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	public static boolean isLeather(Item item) {
		return item == Items.LEATHER_HELMET || item == Items.LEATHER_CHESTPLATE || item == Items.LEATHER_LEGGINGS ||
			item == Items.LEATHER_BOOTS;
	}

	public static boolean shouldRenderLeatherColour(ItemStack stack) {
		ItemData data = getDataForItem(stack);
		Item item = data == null ? null : resolveItem(data.customItem);
		return isLeather(item != null ? item : stack.getItem());
	}

	public static boolean hasCustomItem(ItemStack stack) {
		ItemData data = getDataForItem(stack);
		if (data == null || data.customItem == null || data.customItem.isEmpty()) return false;
		Item item = resolveItem(data.customItem);
		if (item == null) return false;
		if (item != stack.getItem()) return true;
		return getCustomSkullStack(stack) != null;
	}

	// ------------------------------------------------------------------ tetes

	private static final java.util.Map<String, List<ItemStack>> animatedSkullCache = new HashMap<>();
	private static final java.util.Map<String, Integer> animatedSkullTicks = new HashMap<>();

	public static void onRepoReload() {
		animatedSkullCache.clear();
		animatedSkullTicks.clear();
	}

	/** Pile portant le profil de la tete choisie via "skull:ID[:index]", ou null. */
	public static ItemStack getCustomSkullStack(ItemStack stack) {
		ItemData data = getDataForItem(stack);
		if (data == null) return null;
		return getCustomSkullStack(data.customItem);
	}

	public static ItemStack getCustomSkullStack(String customItem) {
		if (customItem == null || customItem.isEmpty()) return null;
		try {
			String[] seg = customItem.split(":");
			if (seg.length < 2 || !seg[0].trim().equalsIgnoreCase("skull")) return null;
			String itemID = seg[1].toUpperCase(Locale.ROOT).replace(" ", "_").trim();
			String index = seg.length > 2 ? seg[2] : "";
			ItemStack animated = getAnimatedCustomSkull(itemID, index);
			if (animated != null) return animated;
			ItemStack itemStack = NotEnoughUpdates.INSTANCE.manager.createItem(itemID);
			if (itemStack != null && itemStack.getItem() == Items.PLAYER_HEAD) return itemStack;
		} catch (Exception ignored) {
		}
		return null;
	}

	public static ItemStack getAnimatedCustomSkull(String itemID, String textureIndex) {
		int presetIndex = -1;
		if (!textureIndex.isEmpty()) {
			try {
				presetIndex = Integer.parseInt(textureIndex);
			} catch (NumberFormatException ignored) {
			}
		}
		if (!animatedSkullCache.containsKey(itemID)) {
			List<ItemStack> skulls = null;
			int ticks = 2;
			JsonObject animatedSkulls = Constants.ANIMATEDSKULLS;
			if (animatedSkulls != null && animatedSkulls.has("skins") &&
				animatedSkulls.get("skins").getAsJsonObject().has(itemID)) {
				JsonObject skin = animatedSkulls.get("skins").getAsJsonObject().get(itemID).getAsJsonObject();
				if (skin.has("textures")) {
					skulls = new ArrayList<>();
					ticks = skin.has("ticks") ? skin.get("ticks").getAsInt() : 2;
					for (JsonElement tex : skin.get("textures").getAsJsonArray()) {
						String[] parts = tex.getAsString().split(":");
						if (parts.length < 2) continue;
						skulls.add(Utils.createSkull("test", parts[0], parts[1]));
					}
				}
			}
			animatedSkullCache.put(itemID, skulls);
			animatedSkullTicks.put(itemID, ticks);
		}
		List<ItemStack> skulls = animatedSkullCache.get(itemID);
		if (skulls == null || skulls.isEmpty()) return null;
		int idx = ItemCustomizationUtils.getTicksForList(animatedSkullTicks.get(itemID), skulls.size(), presetIndex);
		return skulls.get(idx);
	}

	public static List<String> getAnimatedSkullHelp(String damageString) {
		if (damageString.replace(":", "").equals("skull")) return ItemCustomizationUtils.skullGuide;
		JsonObject animatedSkulls = Constants.ANIMATEDSKULLS;
		if (animatedSkulls == null || !animatedSkulls.has("help")) return null;
		String[] split = damageString.split(":");
		if (split.length < 2) return null;
		String itemID = split[1].toUpperCase(Locale.ROOT).replace(" ", "_");
		if (!animatedSkulls.get("help").getAsJsonObject().has(itemID)) return null;
		JsonArray helpLines = animatedSkulls.get("help").getAsJsonObject().get(itemID).getAsJsonArray();
		ArrayList<String> out = new ArrayList<>();
		for (int i = 0; i < helpLines.size(); i++) out.add(helpLines.get(i).getAsString());
		return out;
	}

	// ------------------------------------------------------------------ application sur une pile

	/** Applique la personnalisation de {@code data} sur une copie de {@code stack}. */
	public static ItemStack apply(ItemStack stack, ItemData data, String customItemOverride) {
		ItemStack out = stack;
		String customItem = customItemOverride != null ? customItemOverride : data.customItem;
		Item item = resolveItem(customItem);
		ItemStack skull = getCustomSkullStack(customItem);
		if (item != null && item != stack.getItem()) {
			out = new ItemStack(item, stack.getCount());
			out.applyComponents(stack.getComponentsPatch());
			// les composants propres a l'ancien objet restent ; un cuir garde sa couleur
		} else if (skull != null) {
			out = stack.copy();
		} else {
			out = stack.copy();
		}
		if (skull != null && out.getItem() == Items.PLAYER_HEAD) {
			out.set(DataComponents.PROFILE, skull.get(DataComponents.PROFILE));
		}
		if (data.customName != null && !data.customName.isEmpty()) {
			out.set(DataComponents.CUSTOM_NAME, LegacyText.toComponent(
				(data.customNamePrefix == null ? "" : data.customNamePrefix) + formatName(data.customName)));
		}
		if (data.overrideEnchantGlint) {
			out.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, data.enchantGlintValue);
		}
		if (isLeather(out.getItem())) {
			Integer rgb = null;
			if (data.animatedLeatherColours != null && data.animatedLeatherColours.length > 0 && data.animatedDyeTicks > 0) {
				rgb = ItemCustomizationUtils.getAnimatedDyeColour(data.animatedLeatherColours, data.animatedDyeTicks, data.dyeMode);
			} else if (data.customLeatherColour != null) {
				rgb = ChromaColour.specialToChromaRGB(data.customLeatherColour);
			}
			if (rgb != null) out.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb & 0xFFFFFF));
		}
		return out;
	}

	/** Remplace "&&" par le paragraphe, "**" par une etoile etc. (comme l'original). */
	public static String formatName(String name) {
		return name.replace("\u00b6", "\u00a7");
	}

	/** Pile a afficher a la place de {@code stack} (la meme instance s'il n'y a rien a changer). */
	public static ItemStack useCustomItem(ItemStack stack) {
		ItemData data = getDataForItem(stack);
		if (data == null) return stack;
		try {
			return apply(stack, data, null);
		} catch (Exception e) {
			return stack;
		}
	}

	public static boolean hasData() {
		return !itemDataMap.itemData.isEmpty();
	}
}
