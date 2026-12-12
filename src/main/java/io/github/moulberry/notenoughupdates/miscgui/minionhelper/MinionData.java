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

import com.google.common.collect.ArrayListMultimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial.TablistAPI;
import io.github.moulberry.notenoughupdates.profileviewer.ProfileViewer;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Donnees du Minion Helper : depot (recettes, PNJ, prerequis), profil Hypixel, menu « Crafted Minions » et chat. */
public final class MinionData {
	private MinionData() {}

	public static final class Minion {
		public final String id;
		public final int tier;
		public String name;
		public Minion parent;
		/** Recette ou cout chez le PNJ : objet -> quantite. */
		public ArrayListMultimap<String, Integer> items;
		public String npc, customSource;
		public int coins, xp;
		public boolean crafted, meets;
		public final List<Requirement> requirements = new ArrayList<>();

		Minion(String id, int tier) {
			this.id = id;
			this.tier = tier;
		}
	}

	public enum Kind { COLLECTION, SLAYER, REPUTATION, CUSTOM }

	public record Requirement(Kind kind, String what, int level) {}

	public static final class Profile {
		final Map<String, Integer> collections = new HashMap<>(), slayers = new HashMap<>();
		public int mages, barbarians, pelts;
		public boolean collectionsDisabled;
		final List<String> crafted = new ArrayList<>();
	}

	public static final Map<String, Minion> MINIONS = new HashMap<>();
	public static Profile profile;
	public static int needForNextSlot = -1;
	private static final Pattern PAGE = Pattern.compile("^\\((\\d+)/(\\d+)\\)");
	/** Change a chaque mise a jour : le panneau se recalcule. */
	public static int revision = 0;

	private static final Pattern NEXT_SLOT = Pattern.compile("Craft (\\d+) more unique minions");
	private static final Pattern PELTS = Pattern.compile("Pelts: (\\d+)");
	private static final Pattern OWN = Pattern.compile("^You crafted a Tier (\\S+) (.+) Minion! That's a new one!(?s).*");
	private static final Pattern COOP = Pattern.compile("^(?:\\[[^\\]]+\\] )?\\w{1,16} crafted a Tier (\\S+) (.+) Minion!(?s).*");
	private static final Pattern TIER = Pattern.compile("Tier ([IVXL]+)\\b");

	private static volatile JsonObject profilesJson;
	private static boolean profileDirty = false, warnedNoCollections = false;
	private static String lastProfile;
	private static int ticks = 0, localPelts = -1;
	private static Object repoLoaded;

	/** Appele par SkyblockProfiles quand les profils du joueur arrivent (hors du thread de jeu). */
	public static void onProfilesLoaded(JsonObject json) {
		profilesJson = json;
		profileDirty = true;
	}

	public static boolean inCraftedMinions(Object screen) {
		return screen instanceof AbstractContainerScreen<?> gui && gui.getMenu() instanceof ChestMenu
			&& gui.getTitle().getString().trim().endsWith("Crafted Minions")
			&& NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard();
	}

	public static void tick() {
		var neu = NotEnoughUpdates.INSTANCE;
		var mc = Minecraft.getInstance();
		if (mc.player == null || neu.config == null || !neu.config.minionHelper.gui || !neu.hasSkyblockScoreboard()) return;
		if (++ticks % 5 != 0) return;
		MinionMenuData.select(SBInfo.getInstance().currentProfile);

		if (Constants.MISC != null && repoLoaded != Constants.MISC) loadRepo();
		String current = SBInfo.getInstance().currentProfile;
		if (!Objects.equals(current, lastProfile)) {
			lastProfile = current;
			profile = null;
			needForNextSlot = -1;
			profileDirty = true;
			localPelts = -1;
			for (Minion minion : MINIONS.values()) {
				minion.crafted = false;
				minion.meets = false;
			}
			revision++;
		}
		if (profileDirty && !MINIONS.isEmpty()) {
			profileDirty = false;
			readProfile();
		}
		if (mc.gui.screen() instanceof AbstractContainerScreen<?> open) {
			if (inCraftedMinions(open)) readMenu(open);
			else if (!MINIONS.isEmpty()) MinionMenuData.read(open);
		}
		for (String line : TablistAPI.getOptionalWidgetLines(TablistAPI.WidgetNames.TRAPPER)) pelts(line);
		MinionMenuData.save();
	}

	/** Demande le profil si on ne l'a pas encore (a l'ouverture du menu). */
	public static void requestProfile() {
		var mc = Minecraft.getInstance();
		if (profilesJson != null || mc.player == null) return;
		NotEnoughUpdates.getProfileViewer().getOrLoadSkyblockProfiles(
			mc.player.getUUID().toString().replace("-", ""), ignored -> {});
	}

	// ---- depot ----

	private static void loadRepo() {
		JsonObject misc = Constants.MISC;
		var items = NotEnoughUpdates.INSTANCE.manager.getItemInformation();
		if (!misc.has("minions") || items.isEmpty()) return;
		MINIONS.clear();
		for (var entry : misc.getAsJsonObject("minions").entrySet()) {
			for (int tier = 1; tier <= entry.getValue().getAsInt(); tier++) {
				Minion minion = new Minion(entry.getKey() + "_" + tier, tier);
				if (misc.has("minionXp") && misc.getAsJsonObject("minionXp").has(String.valueOf(tier))) {
					minion.xp = misc.getAsJsonObject("minionXp").get(String.valueOf(tier)).getAsInt();
				}
				MINIONS.put(minion.id, minion);
			}
		}
		for (var entry : items.entrySet()) {
			if (entry.getKey().endsWith("_NPC")) loadNpc(entry.getValue());
		}
		for (Minion minion : MINIONS.values()) {
			JsonObject json = items.get(minion.id);
			if (json == null) continue;
			if (json.has("displayname")) {
				String name = Utils.cleanColour(json.get("displayname").getAsString());
				minion.name = StringUtils.removeLastWord(name, " ");
			}
			if (json.has("recipe")) {
				ArrayListMultimap<String, Integer> recipe = ArrayListMultimap.create();
				for (var slot : json.getAsJsonObject("recipe").entrySet()) {
					String line = slot.getValue().getAsString();
					if (!line.isEmpty()) addCost(minion, line, recipe);
				}
				minion.items = recipe;
				minion.npc = null;
				minion.coins = 0;
			}
			loadRequirements(minion, json);
		}
		custom("SNOW_GENERATOR_1", "Gifts");
		custom("FLOWER_GENERATOR_1", "Dark Auction");
		custom("REVENANT_GENERATOR_1", "Zombie Slayer");
		custom("TARANTULA_GENERATOR_1", "Spider Slayer");
		require("FLOWER_GENERATOR_1", "Buy a §cFlower Minion 1 §7from Dark Auction");
		require("SNOW_GENERATOR_1", "Get a §cSnow Minion 1 §7from opening gifts");
		repoLoaded = misc;
		profileDirty = true;
		revision++;
	}

	private static void custom(String id, String source) {
		Minion minion = MINIONS.get(id);
		if (minion != null) minion.customSource = source;
	}

	private static void require(String id, String text) {
		Minion minion = MINIONS.get(id);
		if (minion != null) minion.requirements.add(new Requirement(Kind.CUSTOM, text, 0));
	}

	private static void loadNpc(JsonObject json) {
		if (!json.has("recipes") || !json.has("displayname")) return;
		String npc = Utils.cleanColour(json.get("displayname").getAsString()).split(" \\(")[0];
		for (JsonElement element : json.getAsJsonArray("recipes")) {
			JsonObject recipe = element.getAsJsonObject();
			if (!recipe.has("type") || !recipe.get("type").getAsString().equals("npc_shop")
					|| !recipe.has("result") || !recipe.has("cost")) continue;
			Minion minion = MINIONS.get(recipe.get("result").getAsString().split(":")[0]);
			if (minion == null) continue;
			ArrayListMultimap<String, Integer> cost = ArrayListMultimap.create();
			for (JsonElement line : recipe.getAsJsonArray("cost")) addCost(minion, line.getAsString(), cost);
			int coins = 0;
			for (int amount : cost.get("SKYBLOCK_COIN")) coins += amount;
			cost.removeAll("SKYBLOCK_COIN");
			minion.npc = npc;
			minion.coins = coins;
			minion.items = cost;
		}
	}

	private static void addCost(Minion minion, String line, ArrayListMultimap<String, Integer> into) {
		String[] split = line.split(":");
		Minion part = MINIONS.get(split[0]);
		if (part != null && part.tier == minion.tier - 1 && family(part.id).equals(family(minion.id))) {
			minion.parent = part;
		} else if (split.length == 2) {
			try {
				into.put(split[0], (int) Double.parseDouble(split[1]));
			} catch (NumberFormatException ignored) {
			}
		}
	}

	private static String family(String id) {
		return id.substring(0, id.lastIndexOf('_'));
	}

	private static void loadRequirements(Minion minion, JsonObject json) {
		for (var entry : json.entrySet()) {
			String key = entry.getKey();
			if (!key.endsWith("_req") && !key.equals("crafttext")) continue;
			try {
				String value = entry.getValue().getAsString();
				if (key.equals("reputation_req")) {
					String[] split = value.split(":");
					minion.requirements.add(new Requirement(Kind.REPUTATION, split[0], Integer.parseInt(split[1])));
				} else if (key.equals("slayer_req")) {
					String[] split = value.split("_");
					minion.requirements.add(new Requirement(Kind.SLAYER, split[0].toLowerCase(Locale.ROOT), Integer.parseInt(split[1])));
				} else if (key.equals("crafttext") && minion.tier == 1 && !value.isEmpty()) {
					String raw = value.split(": ")[1];
					String collection = StringUtils.removeLastWord(raw, " ");
					int level = Utils.parseRomanNumeral(raw.substring(collection.length() + 1));
					minion.requirements.add(new Requirement(Kind.COLLECTION, collection, level));
				}
			} catch (RuntimeException ignored) {
			}
		}
	}

	// ---- prerequis ----

	public static List<Requirement> requirements(Minion minion) {
		if (!minion.requirements.isEmpty() || minion.parent == null) return minion.requirements;
		return requirements(minion.parent);
	}

	public static boolean meets(Minion minion, Requirement requirement) {
		Profile p = profile;
		if (p == null) return false;
		return switch (requirement.kind()) {
			case COLLECTION -> p.collectionsDisabled
				|| p.collections.getOrDefault(format(requirement.what()), 0) >= requirement.level();
			// le depot ecrit « eman », l'API « enderman »
			case SLAYER -> p.slayers.getOrDefault(requirement.what().equals("eman") ? "enderman" : requirement.what(), 0) >= requirement.level();
			case REPUTATION -> (requirement.what().equals("BARBARIAN") ? p.barbarians : p.mages) >= requirement.level();
			case CUSTOM -> minion.meets;
		};
	}

	private static boolean meetsAll(Minion minion) {
		for (Requirement requirement : requirements(minion)) {
			if (!meets(minion, requirement)) return false;
		}
		return minion.parent == null || meetsAll(minion.parent);
	}

	public static Boolean status(Minion minion, Requirement requirement) {
		if (profile != null) return meets(minion, requirement);
		var data = MinionMenuData.get();
		Integer have = switch (requirement.kind()) {
			case COLLECTION -> data.collections.get(format(requirement.what()));
			case SLAYER -> data.slayers.get(requirement.what().equals("eman") ? "enderman" : requirement.what());
			case REPUTATION -> data.reputation.get(requirement.what());
			case CUSTOM -> null;
		};
		return have == null ? null : have >= requirement.level();
	}

	/** Sans profil : un minion n'est ecarte que si un prerequis est connu comme non rempli. */
	public static void refresh() {
		if (profile != null) return;
		for (Minion minion : MINIONS.values()) {
			boolean ok = true;
			for (Minion m = minion; m != null && ok; m = m.parent) {
				for (Requirement requirement : requirements(m)) ok &= !Boolean.FALSE.equals(status(m, requirement));
			}
			minion.meets = ok;
			minion.crafted = false;
		}
		for (String id : MinionMenuData.get().crafted) setCrafted(MINIONS.get(id));
	}

	private static void setCrafted(Minion minion) {
		if (minion == null) return;
		minion.crafted = true;
		if (minion.customSource != null) {
			// obtenu autrement : les paliers superieurs deviennent disponibles
			String family = family(minion.id);
			for (Minion other : MINIONS.values()) {
				if (family(other.id).equals(family)) other.meets = true;
			}
		}
	}

	static String format(String name) {
		return name.toUpperCase(Locale.ROOT).replace(" ", "_");
	}

	public static Minion byName(String name, int tier) {
		for (Minion minion : MINIONS.values()) {
			if (minion.tier == tier && name.equals(minion.name)) return minion;
		}
		return null;
	}

	/** Palier ecrit sur une ligne de la description (« Tier IV »), ou -1. */
	public static int tierOf(String line) {
		Matcher matcher = TIER.matcher(Utils.cleanColour(line));
		return matcher.find() ? Utils.parseRomanNumeral(matcher.group(1)) : -1;
	}

	// ---- profil ----

	private static void readProfile() {
		JsonObject json = profilesJson;
		var mc = Minecraft.getInstance();
		if (json == null || mc.player == null || !json.has("profiles")) return;
		try {
			String uuid = mc.player.getUUID().toString().replace("-", "");
			for (JsonElement element : json.getAsJsonArray("profiles")) {
				JsonObject entry = element.getAsJsonObject();
				if (!entry.get("cute_name").getAsString().equalsIgnoreCase(lastProfile)) continue;
				JsonObject members = entry.getAsJsonObject("members");
				JsonObject player = members.getAsJsonObject(uuid);
				if (player == null) return;
				read(player, members);
				return;
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private static void read(JsonObject player, JsonObject members) {
		Profile p = new Profile();
		p.mages = Utils.getElementAsInt(Utils.getElement(player, "nether_island_player_data.mages_reputation"), 0);
		p.barbarians = Utils.getElementAsInt(Utils.getElement(player, "nether_island_player_data.barbarians_reputation"), 0);
		p.pelts = localPelts != -1 ? localPelts : Utils.getElementAsInt(Utils.getElement(player, "quests.trapper_quest.pelt_count"), 0);

		JsonElement tiers = Utils.getElement(player, "player_data.unlocked_coll_tiers");
		if (tiers == null) {
			p.collectionsDisabled = true;
			if (!warnedNoCollections) {
				warnedNoCollections = true;
				Utils.addChatMessage("§cCollection API is disabled! Minion Helper will not filter minions that do not meet the collection requirements!");
			}
		} else {
			var display = ProfileViewer.getCollectionToCollectionDisplayMap();
			for (JsonElement element : tiers.getAsJsonArray()) {
				String text = element.getAsString();
				int split = text.lastIndexOf('_');
				if (split < 0) continue;
				int level;
				try {
					level = Integer.parseInt(text.substring(split + 1));
				} catch (NumberFormatException e) {
					continue;
				}
				String name = text.substring(0, split);
				ItemStack stack = display.get(name);
				if (stack != null) name = format(Utils.cleanColour(stack.getHoverName().getString()));
				else if (name.equals("SAND:1")) name = "RED_SAND";
				else if (name.equals("MYCEL")) name = "MYCELIUM";
				p.collections.merge(name, level, Math::max);
			}
		}

		JsonObject bosses = Utils.getElement(player, "slayer.slayer_bosses") instanceof JsonObject o ? o : new JsonObject();
		JsonObject leveling = Constants.LEVELING == null ? null : Constants.LEVELING.getAsJsonObject("slayer_xp");
		for (var entry : bosses.entrySet()) {
			JsonObject boss = entry.getValue().getAsJsonObject();
			if (leveling == null || !boss.has("xp") || !leveling.has(entry.getKey())) continue;
			long xp = boss.get("xp").getAsLong();
			int tier = 0;
			for (JsonElement need : leveling.getAsJsonArray(entry.getKey())) {
				if (xp >= need.getAsInt()) tier++;
				else break;
			}
			p.slayers.put(entry.getKey(), tier);
		}

		for (var member : members.entrySet()) {
			if (Utils.getElement(member.getValue().getAsJsonObject(), "player_data.crafted_generators") instanceof JsonArray list) {
				for (JsonElement element : list) {
					String raw = element.getAsString();
					int split = raw.lastIndexOf('_');
					if (split > 0) p.crafted.add(raw.substring(0, split) + "_GENERATOR_" + raw.substring(split + 1));
				}
			}
		}

		profile = p;
		for (Minion minion : MINIONS.values()) minion.meets = meetsAll(minion);
		for (String id : p.crafted) setCrafted(MINIONS.get(id));
		revision++;
	}

	private static void pelts(String line) {
		Matcher matcher = PELTS.matcher(Utils.cleanColour(line));
		if (matcher.find()) {
			localPelts = Integer.parseInt(matcher.group(1));
			if (profile != null) profile.pelts = localPelts;
		}
	}

	private static List<String> lore(ItemStack stack) {
		var tag = stack.isEmpty() ? null : ItemUtils.getLegacyTag(stack);
		return tag == null ? List.of() : ItemUtils.getLore(tag);
	}

	// ---- menu et chat ----

	private static void readMenu(AbstractContainerScreen<?> gui) {
		var menu = (ChestMenu) gui.getMenu();
		int size = menu.getRowCount() * 9;
		Matcher page = PAGE.matcher(gui.getTitle().getString().trim());
		int number = 1, pageCount = 1;
		if (page.find()) {
			number = Integer.parseInt(page.group(1));
			pageCount = Integer.parseInt(page.group(2));
		}
		// les objets arrivent apres l'ouverture : la page n'est comptee qu'une fois remplie
		var seen = MinionMenuData.get();
		if (size > 10 && !menu.getSlot(10).getItem().isEmpty()
				&& (seen.pagesSeen.add(number) | seen.pageCount != pageCount)) {
			seen.pageCount = pageCount;
			MinionMenuData.changed();
		}
		if (size > 50) {
			for (String line : lore(menu.getSlot(50).getItem())) {
				Matcher matcher = NEXT_SLOT.matcher(Utils.cleanColour(line));
				if (matcher.find() && needForNextSlot != Integer.parseInt(matcher.group(1))) {
					needForNextSlot = Integer.parseInt(matcher.group(1));
					revision++;
				}
			}
		}
		for (int i = 0; i < size; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (stack.isEmpty()) continue;
			String name = Utils.cleanColour(stack.getHoverName().getString());
			if (!name.endsWith(" Minion")) continue;
			for (String line : lore(stack)) {
				int tier = tierOf(line);
				if (tier < 0 || !line.contains("§a")) continue;
				Minion minion = byName(name, tier);
				if (minion != null && seen.crafted.add(minion.id)) {
					setCrafted(minion);
					MinionMenuData.changed();
				}
			}
		}
	}

	public static void onChat(String message) {
		String text = Utils.cleanColour(message);
		MinionMenuData.onChat(text);
		Matcher matcher = OWN.matcher(text);
		if (!matcher.matches()) matcher = COOP.matcher(text);
		if (!matcher.matches()) return;
		Minion minion = byName(matcher.group(2) + " Minion", Utils.parseRomanNumeral(matcher.group(1)));
		if (minion != null) {
			MinionMenuData.get().crafted.add(minion.id);
			setCrafted(minion);
			MinionMenuData.changed();
		}
	}
}
