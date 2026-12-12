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

package io.github.moulberry.notenoughupdates.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.util.NeuItemStacks;

import java.text.DecimalFormat;
import java.util.Map;
import java.util.function.BiFunction;

/** Port partiel d'ItemUtils (les parties liees aux NBT 1.8.9 sont reecrites avec les composants modernes). */
public class ItemUtils {
	private static final DecimalFormat COINS = new DecimalFormat("#,##0.#");

	public static void appendLore(ItemStack is, java.util.List<String> moreLore) {
		net.minecraft.world.item.component.ItemLore lore = is.getOrDefault(DataComponents.LORE, net.minecraft.world.item.component.ItemLore.EMPTY);
		for (String s : moreLore) lore = lore.withLineAdded(Utils.legacy(s));
		is.set(DataComponents.LORE, lore);
	}

	public static String formatNumber(double n) { return COINS.format(n); }

	public static ItemStack getCoinItemStack(double coinAmount) {
		String texture =
			"eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNTM4MDcxNzIxY2M1YjRjZDQwNmNlNDMxYTEzZjg2MDgzYTg5NzNlMTA2NGQyZjg4OTc4Njk5MzBlZTZlNTIzNyJ9fX0=";
		if (coinAmount >= 100000) {
			texture =
				"eyJ0aW1lc3RhbXAiOjE2MzU5NTczOTM4MDMsInByb2ZpbGVJZCI6ImJiN2NjYTcxMDQzNDQ0MTI4ZDMwODllMTNiZGZhYjU5IiwicHJvZmlsZU5hbWUiOiJsYXVyZW5jaW8zMDMiLCJzaWduYXR1cmVSZXF1aXJlZCI6dHJ1ZSwidGV4dHVyZXMiOnsiU0tJTiI6eyJ1cmwiOiJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlL2M5Yjc3OTk5ZmVkM2EyNzU4YmZlYWYwNzkzZTUyMjgzODE3YmVhNjQwNDRiZjQzZWYyOTQzM2Y5NTRiYjUyZjYiLCJtZXRhZGF0YSI6eyJtb2RlbCI6InNsaW0ifX19fQo=";
		}
		if (coinAmount >= 10000000) {
			texture =
				"ewogICJ0aW1lc3RhbXAiIDogMTYzNTk1NzQ4ODQxNywKICAicHJvZmlsZUlkIiA6ICJmNThkZWJkNTlmNTA0MjIyOGY2MDIyMjExZDRjMTQwYyIsCiAgInByb2ZpbGVOYW1lIiA6ICJ1bnZlbnRpdmV0YWxlbnQiLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvN2I5NTFmZWQ2YTdiMmNiYzIwMzY5MTZkZWM3YTQ2YzRhNTY0ODE1NjRkMTRmOTQ1YjZlYmMwMzM4Mjc2NmQzYiIsCiAgICAgICJtZXRhZGF0YSIgOiB7CiAgICAgICAgIm1vZGVsIiA6ICJzbGltIgogICAgICB9CiAgICB9CiAgfQp9";
		}
		ItemStack skull = NeuItemStacks.headFromTexture(texture);
		skull.set(DataComponents.CUSTOM_NAME, Utils.legacy("\u00a7r\u00a76" + formatNumber(coinAmount) + " Coins"));
		return skull;
	}

	/** Id 1.8.9 (« minecraft:xxx » ou « xxx », avec damage eventuel « xxx:n ») vers un objet moderne. */
	public static ItemStack createItemStackFromId(String id, String displayname) {
		String base = id;
		int damage = 0;
		int colon = id.lastIndexOf(':');
		if (colon > 0 && id.substring(colon + 1).matches("\\d+")) {
			base = id.substring(0, colon);
			damage = Integer.parseInt(id.substring(colon + 1));
		}
		var item = new io.github.moulberry.notenoughupdates.compat.LegacyItem(base, damage).resolve(damage);
		if (item == net.minecraft.world.item.Items.BARRIER && !base.contains("barrier")) return null;
		ItemStack itemStack = new ItemStack(item);
		itemStack.set(DataComponents.CUSTOM_NAME, Utils.legacy(displayname));
		return itemStack;
	}

	/** Correspondance entre l'id d'enchantement des objets et celui des livres (table du depot). */
	public static String fixEnchantId(String enchId, boolean useId) {
		var constants = Constants.ENCHANTS;
		if (constants != null && constants.has("enchant_mapping_id") && constants.has("enchant_mapping_item")) {
			var from = constants.getAsJsonArray("enchant_mapping_" + (useId ? "id" : "item"));
			var to = constants.getAsJsonArray("enchant_mapping_" + (useId ? "item" : "id"));
			for (int i = 0; i < from.size(); i++) {
				if (from.get(i).getAsString().equals(enchId)) return to.get(i).getAsString();
			}
		}
		return enchId;
	}

	/**
	 * Donnees SkyBlock d'un objet. Depuis Minecraft 1.20.5, Hypixel les place directement dans custom_data ;
	 * le sous-tag ExtraAttributes n'existe plus que sur les objets reconstruits a partir de donnees 1.8.
	 */
	public static net.minecraft.nbt.CompoundTag extraAttributes(ItemStack stack) {
		var data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return null;
		var root = data.copyTag();
		return root.getCompound("ExtraAttributes").orElse(root);
	}

	/** Reconstruit un tag « 1.8 » (display, ExtraAttributes) a partir des composants d'un objet moderne. */
	public static io.github.moulberry.notenoughupdates.compat.NBTTagCompound getLegacyTag(ItemStack stack) {
		var out = new net.minecraft.nbt.CompoundTag();
		var extra = extraAttributes(stack);
		if (extra != null) out.put("ExtraAttributes", extra);
		var display = new net.minecraft.nbt.CompoundTag();
		var name = stack.get(DataComponents.CUSTOM_NAME);
		if (name != null) display.putString("Name", org.neu.unofficial.util.LegacyText.toLegacy(name));
		var lore = stack.get(DataComponents.LORE);
		if (lore != null) {
			var list = new net.minecraft.nbt.ListTag();
			for (Component c : lore.lines()) list.add(net.minecraft.nbt.StringTag.valueOf(org.neu.unofficial.util.LegacyText.toLegacy(c)));
			display.put("Lore", list);
		}
		out.put("display", display);
		return new io.github.moulberry.notenoughupdates.compat.NBTTagCompound(out);
	}

	public static java.util.List<String> getLore(io.github.moulberry.notenoughupdates.compat.NBTTagCompound tag) {
		java.util.List<String> out = new java.util.ArrayList<>();
		if (tag == null) return out;
		var lore = tag.getCompoundTag("display").getTagList("Lore", 8);
		for (int i = 0; i < lore.tagCount(); i++) out.add(lore.getStringTagAt(i));
		return out;
	}

	public static String getDisplayName(io.github.moulberry.notenoughupdates.compat.NBTTagCompound tag) {
		if (tag == null) return null;
		var display = tag.getCompoundTag("display");
		return display.hasKey("Name") ? display.getString("Name") : null;
	}
	public static <T> void modifyReplacement(
		Map<String, String> baseValues,
		Map<String, T> modifiers,
		BiFunction<String, T, String> mapper
	) {
		if (modifiers == null || baseValues == null) return;
		for (Map.Entry<String, T> modifier : modifiers.entrySet()) {
			String baseValue = baseValues.get(modifier.getKey());
			if (baseValue == null) continue;
			try {
				baseValues.put(modifier.getKey(), mapper.apply(baseValue, modifier.getValue()));
			} catch (Exception e) {
				System.out.println("Exception during replacement mapping: ");
				e.printStackTrace();
			}
		}
	}

	public static String applyReplacements(Map<String, String> replacements, String text) {
		for (Map.Entry<String, String> replacement : replacements.entrySet()) {
			String search = "{" + replacement.getKey() + "}";
			text = text.replace(search, replacement.getValue());
		}
		return text;
	}


	public static ItemStack createQuestionMarkSkull(String label) {
		ItemStack s = Utils.createSkull(label, "00000000-0000-0000-0000-000000000000",
			"eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmM4ZWExZjUxZjI1M2ZmNTE0MmNhMTFhZTQ1MTkzYTRhZDhjM2FiNWU5YzZlZWM4YmE3YTRmY2I3YmFjNDAifX19");
		return s;
	}

	/** Remplace {LVL}, {0}... dans une ligne. */
	public static ItemStack createPetItemstackFromPetInfo(io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay.Pet currentPet) {
		var NEU = io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE;
		if (currentPet == null) {
			ItemStack stack = createQuestionMarkSkull("\u00a7cUnknown Pet");
			appendLore(stack, java.util.Arrays.asList("\u00a7cNull Pet", "",
				"\u00a7cIf you expected it to be there please send a message in",
				"\u00a7cReport it on \u00a7l" + Utils.getDiscordInvite()));
			return stack;
		}
		String petname = currentPet.petType;
		String tier = Utils.getRarityFromInt(currentPet.rarity.petId).toUpperCase(java.util.Locale.ROOT);
		String heldItem = currentPet.petItem;
		String skin = currentPet.skin;
		com.google.gson.JsonObject heldItemJson = heldItem == null ? null : NEU.manager.getItemInformation().get(heldItem);
		String petId = currentPet.getPetId(false);
		float exp = currentPet.petLevel.getExpTotal();

		var levelObj = io.github.moulberry.notenoughupdates.util.PetLeveling
			.getPetLevelingForPet(petname, io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay.Rarity.valueOf(tier))
			.getPetLevel(exp);
		int level = levelObj.getCurrentLevel();

		ItemStack petItemstack = NEU.manager.createItemResolutionQuery().withKnownInternalName(petId).resolveToItemStack(false);
		if (petItemstack == null) {
			petItemstack = createQuestionMarkSkull("\u00a7cUnknown Pet");
			appendLore(petItemstack, java.util.Arrays.asList("\u00a7cThis pet is not saved in the repository", "",
				"\u00a7cIf you expected it to be there please send a message in",
				"\u00a7cReport it on \u00a7l" + Utils.getDiscordInvite()));
		}
		java.util.Map<String, String> replacements = NEU.manager.getPetLoreReplacements(petname, tier, (int) Math.floor(level));
		if (heldItem != null) {
			modifyReplacement(replacements, io.github.moulberry.notenoughupdates.profileviewer.GuiProfileViewer.PET_STAT_BOOSTS.get(heldItem),
				(original, modifier) -> "" + (int) Math.floor(Float.parseFloat(original) + modifier));
			modifyReplacement(replacements, io.github.moulberry.notenoughupdates.profileviewer.GuiProfileViewer.PET_STAT_BOOSTS_MULT.get(heldItem),
				(original, modifier) -> "" + (int) Math.floor(Float.parseFloat(original) * modifier));
		}

		var loreComp = petItemstack.get(DataComponents.LORE);
		if (loreComp != null) {
			java.util.List<String> newLore = new java.util.ArrayList<>();
			int secondLastBlankLine = -1, lastBlankLine = -1;
			java.util.List<Component> lines = loreComp.lines();
			for (int j = 0; j < lines.size(); j++) {
				String line = org.neu.unofficial.util.LegacyText.toLegacy(lines.get(j));
				if (Utils.cleanColour(line).trim().isEmpty()) {
					secondLastBlankLine = lastBlankLine;
					lastBlankLine = j;
				}
				newLore.add(applyReplacements(replacements, line));
			}
			for (int i = 0; i < newLore.size(); i++) {
				String cleaned = Utils.cleanColour(newLore.get(i));
				if (cleaned.startsWith("Right-click to add this pet to")) {
					if (heldItem == null && i + 2 < newLore.size()) newLore.remove(i + 2);
					if (i + 1 < newLore.size()) newLore.remove(i + 1);
					newLore.remove(i);
					secondLastBlankLine = i - 1;
					break;
				}
			}
			if (secondLastBlankLine != -1) {
				java.util.List<String> petItemLore = new java.util.ArrayList<>();
				if (heldItem != null) {
					if (heldItemJson == null) {
						petItemLore.add("\u00a7cCould not find held item in repo!");
					} else {
						petItemLore.add("\u00a76Held Item: " + heldItemJson.get("displayname").getAsString());
						java.util.List<String> heldItemLore = JsonUtils.getJsonArrayOrEmpty(heldItemJson, "lore", com.google.gson.JsonElement::getAsString);
						int blanks = 0;
						for (String heldItemLoreLine : heldItemLore) {
							if (heldItemLoreLine.trim().isEmpty()) {
								blanks++;
							} else if (blanks == 2) {
								petItemLore.add(heldItemLoreLine);
							} else if (blanks > 2) {
								break;
							}
						}
					}
				}
				if (currentPet.candyUsed > 0) {
					if (petItemLore.size() > 0) petItemLore.add("");
					petItemLore.add("\u00a7a(" + currentPet.candyUsed + "/10) Pet Candy Used");
					if (heldItem == null) petItemLore.add("");
				}
				newLore.addAll(secondLastBlankLine + 1, petItemLore);
			}
			java.util.List<Component> comps = new java.util.ArrayList<>();
			for (String l : newLore) comps.add(Utils.legacy(l));
			petItemstack.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(comps));
		}
		Component name = petItemstack.get(DataComponents.CUSTOM_NAME);
		if (name != null) {
			String displayName = applyReplacements(replacements, org.neu.unofficial.util.LegacyText.toLegacy(name));
			petItemstack.set(DataComponents.CUSTOM_NAME, Utils.legacy(displayName));
		}
		return petItemstack;
	}

	public static ItemStack createSkullItemStack(String displayName, String uuid, String skinAbsoluteUrl) {
		com.google.gson.JsonObject object = new com.google.gson.JsonObject();
		com.google.gson.JsonObject textures = new com.google.gson.JsonObject();
		com.google.gson.JsonObject skin = new com.google.gson.JsonObject();
		skin.addProperty("url", skinAbsoluteUrl);
		textures.add("SKIN", skin);
		object.add("textures", textures);
		return Utils.createSkull(displayName, uuid,
			java.util.Base64.getEncoder().encodeToString(object.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
	}

	public static void setLore(ItemStack is, java.util.List<String> newLore) {
		java.util.List<Component> comps = new java.util.ArrayList<>();
		for (String s : newLore) comps.add(Utils.legacy(s));
		is.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(comps));
	}
}
