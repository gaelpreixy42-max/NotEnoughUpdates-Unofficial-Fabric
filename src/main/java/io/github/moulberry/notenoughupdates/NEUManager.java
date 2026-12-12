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

package io.github.moulberry.notenoughupdates;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.options.customtypes.NEUDebugFlag;
import org.neu.unofficial.util.LegacyItems;
import io.github.moulberry.notenoughupdates.util.Utils;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.util.NeuItemStacks;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class NEUManager {
	private final NotEnoughUpdates neu;
	public final Gson gson;

	private final TreeMap<String, JsonObject> itemMap = new TreeMap<>();
	private boolean hasBeenLoadedBefore = false;

	public final TreeMap<String, HashMap<String, List<Integer>>> titleWordMap = new TreeMap<>();
	private final TreeMap<String, HashMap<String, List<Integer>>> loreWordMap = new TreeMap<>();

	private final Map<String, ItemStack> itemstackCache = new HashMap<>();
	private final Map<String, String> displayNameCache = new HashMap<>();

	private final java.util.Set<io.github.moulberry.notenoughupdates.recipes.NeuRecipe> recipes = new java.util.HashSet<>();
	private final HashMap<String, java.util.Set<io.github.moulberry.notenoughupdates.recipes.NeuRecipe>> recipesMap = new HashMap<>();
	private final HashMap<String, java.util.Set<io.github.moulberry.notenoughupdates.recipes.NeuRecipe>> usagesMap = new HashMap<>();
	public final io.github.moulberry.notenoughupdates.util.ApiUtil apiUtils = new io.github.moulberry.notenoughupdates.util.ApiUtil();
	public final io.github.moulberry.notenoughupdates.util.UrsaClient ursaClient = new io.github.moulberry.notenoughupdates.util.UrsaClient();
	public final io.github.moulberry.notenoughupdates.auction.APIManager auctionManager =
		new io.github.moulberry.notenoughupdates.auction.APIManager(this);

	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindGive =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Add item to inventory (Creative-only)", Keyboard.KEY_L, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindFavourite =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Set item as favourite", Keyboard.KEY_F, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindViewUsages =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Show usages for item", Keyboard.KEY_U, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindViewRecipe =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Show recipe for item", Keyboard.KEY_R, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindPreviousRecipe =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Show previous recipe", Keyboard.KEY_LBRACKET, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindNextRecipe =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Show next recipe", Keyboard.KEY_RBRACKET, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindToggleDisplay =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Toggle NEU overlay", 0, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindClosePanes =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Close NEU panes", 0, "NotEnoughUpdates");
	public final io.github.moulberry.notenoughupdates.compat.KeyBinding keybindItemSelect =
		new io.github.moulberry.notenoughupdates.compat.KeyBinding("Select Item", -98 /*middle*/, "NotEnoughUpdates");

	private long lastKeybind = 0;

	public void showRecipe(JsonObject item) {
		if (item == null || !item.has("internalname")) return;
		String internalName = item.get("internalname").getAsString();
		// objets avec une recette mais sans clickcommand : la bulle propose quand meme "View recipe"
		if (!item.has("clickcommand")) {
			displayGuiItemRecipe(internalName);
			return;
		}
		switch (item.get("clickcommand").getAsString().intern()) {
			case "viewpotion":
				String potionName = internalName.split(";")[0].replace("POTION_", "");
				neu.sendChatMessage("/viewpotion " + potionName.toLowerCase(Locale.ROOT));
				break;
			case "viewrecipe":
			default:
				displayGuiItemRecipe(internalName);
		}
	}

	public void showRecipe(String internalName) {
		showRecipe(getItemInformation().get(internalName));
	}

	public boolean displayGuiItemUsagesKeybind(String internalName) {
		if (System.currentTimeMillis() - lastKeybind < 500) return false;
		lastKeybind = System.currentTimeMillis();
		return displayGuiItemUsages(internalName);
	}

	public boolean displayGuiItemUsages(String internalName) {
		if (internalName == null || !usagesMap.containsKey(internalName)) return false;
		var usages = getAvailableUsagesFor(internalName);
		if (usages.isEmpty()) return false;
		var gui = new io.github.moulberry.notenoughupdates.miscgui.GuiItemRecipe(usages, this);
		io.github.moulberry.notenoughupdates.recipes.RecipeHistory.add(gui);
		neu.openGui(gui);
		return true;
	}

	public boolean displayGuiItemRecipeKeybind(String internalName) {
		if (System.currentTimeMillis() - lastKeybind < 500) return false;
		lastKeybind = System.currentTimeMillis();
		return displayGuiItemRecipe(internalName);
	}

	public boolean displayGuiItemRecipe(String internalName) {
		if (internalName == null || !recipesMap.containsKey(internalName)) {
			NotEnoughUpdates.LOGGER.info("[NEU] Aucune recette pour {}", internalName);
			return false;
		}
		var recipes = getAvailableRecipesFor(internalName);
		if (recipes.isEmpty()) return false;
		var gui = new io.github.moulberry.notenoughupdates.miscgui.GuiItemRecipe(recipes, this);
		io.github.moulberry.notenoughupdates.recipes.RecipeHistory.add(gui);
		neu.openGui(gui);
		return true;
	}

	/** TODO(recipes) : l'original lit l'id SkyBlock dans les donnees personnalisees de l'item. */
	public String getInternalNameForItem(ItemStack stack) {
		var tag = io.github.moulberry.notenoughupdates.util.ItemUtils.extraAttributes(stack);
		if (tag == null) return null;
		return tag.getString("id").filter(s -> !s.isEmpty()).orElse(null);
	}

	public String viewItemAttemptID = null;
	public long viewItemAttemptTime = 0;

	public String latestRepoCommit = null;

	public File configLocation;
	public File repoLocation;

	private static boolean repoDownloadFailed = false;
	public boolean onBackupRepo = false;

	public NEUManager(NotEnoughUpdates neu, File configLocation) {
		this.neu = neu;
		this.configLocation = configLocation;

		gson = new GsonBuilder().setPrettyPrinting().create();

		this.repoLocation = new File(configLocation, "repo");
		repoLocation.mkdir();
	}

	/**
	 * Parses a file in to a JsonObject.
	 */
	public JsonObject getJsonFromFile(File file) {
		try (
			BufferedReader reader = new BufferedReader(new InputStreamReader(
				new FileInputStream(file),
				StandardCharsets.UTF_8
			))
		) {
			JsonObject json = gson.fromJson(reader, JsonObject.class);
			return json;
		} catch (Exception e) {
			return null;
		}
	}

	public void resetRepo() {
		try {
			Utils.recursiveDelete(new File(configLocation, "repo"));
		} catch (Exception ignored) {
		}
		try {
			new File(configLocation, "currentCommit.json").delete();
		} catch (Exception ignored) {
		}
	}

	public CompletableFuture<Boolean> fetchRepository() {
		return CompletableFuture.supplyAsync(() -> {
			try {
				JsonObject currentCommitJSON = getJsonFromFile(new File(configLocation, "currentCommit.json"));

				latestRepoCommit = null;
				String commitApiUrl = neu.config.apiData.getCommitApiUrl();
				try (Reader inReader = new InputStreamReader(new URL(commitApiUrl).openStream())) {
					JsonObject commits = gson.fromJson(inReader, JsonObject.class);
					latestRepoCommit = commits.get("sha").getAsString();
				} catch (Exception e) {
					e.printStackTrace();
				}
				if (latestRepoCommit == null || latestRepoCommit.isEmpty()) {
					repoDownloadFailed = true;
					return false;
				}

				if (isRepoComplete(repoLocation)) {
					if (currentCommitJSON != null && currentCommitJSON.get("sha").getAsString().equals(latestRepoCommit)) {
						return false;
					}
				}

// le nouveau depot est prepare a cote : l'ancien reste utilisable tant qu'il n'est pas complet
File itemsZip = new File(configLocation, "neu-items-download.zip");
File fresh = new File(configLocation, "repo.new");
Utils.recursiveDelete(fresh);

URL url = new URL(neu.config.apiData.getDownloadUrl(latestRepoCommit));
URLConnection urlConnection = url.openConnection();
urlConnection.setConnectTimeout(15000);
urlConnection.setReadTimeout(30000);

try (InputStream is = urlConnection.getInputStream()) {
	Files.copy(is, itemsZip.toPath(), StandardCopyOption.REPLACE_EXISTING);
} catch (IOException e) {
	e.printStackTrace();
	System.err.println("Failed to download NEU Repo! Please report this issue to the mod creator");
	repoDownloadFailed = true;
	return false;
}

boolean unzipped = unzipIgnoreFirstFolder(itemsZip.getAbsolutePath(), fresh.getAbsolutePath());
itemsZip.delete();
if (!unzipped || !isRepoComplete(fresh)) {
	Utils.recursiveDelete(fresh);
	repoDownloadFailed = true;
	return false;
}

// sans ce fichier, un remplacement interrompu sera refait au prochain lancement
new File(configLocation, "currentCommit.json").delete();
Utils.recursiveDelete(repoLocation);
if (!fresh.renameTo(repoLocation)) {
	NotEnoughUpdates.LOGGER.error("[NEU] Impossible de remplacer le depot");
	repoDownloadFailed = true;
	return false;
}

JsonObject newCurrentCommitJSON = new JsonObject();
newCurrentCommitJSON.addProperty("sha", latestRepoCommit);
try {
	writeJson(newCurrentCommitJSON, new File(configLocation, "currentCommit.json"));
} catch (IOException ignored) {
}
			} catch (Exception e) {
				e.printStackTrace();
			}
			return true;
		});
	}

	/**
	 * Called when the game is first loaded. Compares the local repository to the github repository and handles the
	 * downloading of new/updated files. This then calls the "loadItem" method for every item in the local repository.
	 */
	public void loadItemInformation() {
		if (loading) return;
		loading = true;
		loadedFiles = 0;
		totalFiles = 0;
		lastLoadAttempt = System.currentTimeMillis();
		if (neu.config.apiData.autoupdate_new) {
			fetchRepository().thenRun(() -> {
				if (repoDownloadFailed) {
					System.out.println("switching over to the backup repo");
					switchToBackupRepo();
				}
			}).thenCompose(v -> reloadRepository()).exceptionally(ex -> {
				NotEnoughUpdates.LOGGER.error("[NEU] Chargement du depot echoue", ex);
				loading = false;
				return null;
			});
		} else {
			reloadRepository();
		}
	}

	/**
	 * Copies the included backup repo to the location of the download, then pretends that the download worked and continues as normal
	 */
	public void switchToBackupRepo() {
		Path destination = new File(repoLocation, "neu-items-master.zip").toPath();
		onBackupRepo = true;

		try (
			InputStream inputStream = this.getClass().getClassLoader().getResourceAsStream(
				"assets/notenoughupdates/repo.zip")
		) {
			if (inputStream == null) {
				System.out.println("Failed to copy backup repo");
				return;
			}
			Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);

			unzipIgnoreFirstFolder(destination.toAbsolutePath().toString(), repoLocation.getAbsolutePath());
			JsonObject newCurrentCommitJSON = new JsonObject();
			newCurrentCommitJSON.addProperty("sha", "backuprepo");
			try {
				writeJson(newCurrentCommitJSON, new File(configLocation, "currentCommit.json"));
			} catch (IOException ignored) {
			}
			System.out.println("Successfully switched to backup repo");
		} catch (IOException e) {
			e.printStackTrace();
			System.out.println("Failed to load backup repo");
		}
	}

	/**
	 * Loads the item in to the itemMap and also stores various words associated with this item in to titleWordMap and
	 * loreWordMap. These maps are used in the searching algorithm.
	 */
	public void registerNeuRecipe(io.github.moulberry.notenoughupdates.recipes.NeuRecipe recipe) {
		recipes.add(recipe);
		for (var output : recipe.getOutputs())
			recipesMap.computeIfAbsent(output.getInternalItemId(), k -> new java.util.HashSet<>()).add(recipe);
		for (var input : recipe.getIngredients())
			usagesMap.computeIfAbsent(input.getInternalItemId(), k -> new java.util.HashSet<>()).add(recipe);
		for (var catalyst : recipe.getCatalystItems()) {
			recipesMap.computeIfAbsent(catalyst.getInternalItemId(), k -> new java.util.HashSet<>()).add(recipe);
			usagesMap.computeIfAbsent(catalyst.getInternalItemId(), k -> new java.util.HashSet<>()).add(recipe);
		}
	}

	public java.util.Set<io.github.moulberry.notenoughupdates.recipes.NeuRecipe> getRecipesFor(String internalName) {
		return recipesMap.getOrDefault(internalName, java.util.Collections.emptySet());
	}

	public List<io.github.moulberry.notenoughupdates.recipes.NeuRecipe> getAvailableRecipesFor(String internalname) {
		return getRecipesFor(internalname).stream().filter(io.github.moulberry.notenoughupdates.recipes.NeuRecipe::isAvailable).collect(java.util.stream.Collectors.toList());
	}

	public HashMap<String, java.util.Set<io.github.moulberry.notenoughupdates.recipes.NeuRecipe>> getAllRecipes() {
		return recipesMap;
	}

	public java.util.Set<io.github.moulberry.notenoughupdates.recipes.NeuRecipe> getUsagesFor(String internalName) {
		return usagesMap.getOrDefault(internalName, java.util.Collections.emptySet());
	}

	public List<io.github.moulberry.notenoughupdates.recipes.NeuRecipe> getAvailableUsagesFor(String internalname) {
		return getUsagesFor(internalname).stream().filter(io.github.moulberry.notenoughupdates.recipes.NeuRecipe::isAvailable).collect(java.util.stream.Collectors.toList());
	}

	public void loadItem(String internalName) {
		removeItemFromCache(internalName);
		try {
			JsonObject json = getJsonFromFile(getItemFileForInternalName(internalName));
			if (json == null) {
				return;
			}

			if (json.get("itemid") == null) return;

			// L'original resolvait l'id via Item.getByNameOrId ; on convertit les anciens ids 1.8.9 (id + damage).
			String itemid = json.get("itemid").getAsString();
			int damage = json.has("damage") ? json.get("damage").getAsInt() : 0;
			Identifier modern = Identifier.tryParse(LegacyItems.modernId(itemid, damage));
			if (modern != null && BuiltInRegistries.ITEM.getOptional(modern).isPresent()) {
				itemid = modern.toString();
			}
			json.addProperty("itemid", itemid);

			itemMap.put(internalName, json);

			if (json.has("recipe")) {
				var neuRecipe = io.github.moulberry.notenoughupdates.recipes.NeuRecipe.parseRecipe(this, json.getAsJsonObject("recipe"), json);
				if (neuRecipe != null) registerNeuRecipe(neuRecipe);
			}
			if (json.has("recipes")) {
				for (JsonElement element : json.getAsJsonArray("recipes")) {
					var neuRecipe = io.github.moulberry.notenoughupdates.recipes.NeuRecipe.parseRecipe(this, element.getAsJsonObject(), json);
					if (neuRecipe != null) registerNeuRecipe(neuRecipe);
				}
			}

			if (json.has("displayname")) {
				synchronized (titleWordMap) {
					int wordIndex = 0;
					for (String str : json.get("displayname").getAsString().split(" ")) {
						str = cleanForTitleMapSearch(str);
						if (!titleWordMap.containsKey(str)) {
							titleWordMap.put(str, new HashMap<>());
						}
						if (!titleWordMap.get(str).containsKey(internalName)) {
							titleWordMap.get(str).put(internalName, new ArrayList<>());
						}
						titleWordMap.get(str).get(internalName).add(wordIndex);
						wordIndex++;
					}
				}
			}

			if (json.has("lore")) {
				synchronized (loreWordMap) {
					int wordIndex = 0;
					for (JsonElement element : json.get("lore").getAsJsonArray()) {
						for (String str : element.getAsString().split(" ")) {
							str = cleanForTitleMapSearch(str);
							if (!loreWordMap.containsKey(str)) {
								loreWordMap.put(str, new HashMap<>());
							}
							if (!loreWordMap.get(str).containsKey(internalName)) {
								loreWordMap.get(str).put(internalName, new ArrayList<>());
							}
							loreWordMap.get(str).get(internalName).add(wordIndex);
							wordIndex++;
						}
					}
				}
			}
		} catch (Exception e) {
			System.out.println("internalName is : " + internalName);
			e.printStackTrace();
		}
	}

	private static class DebugMatch {
		int index;
		String match;

		DebugMatch(int index, String match) {
			this.index = index;
			this.match = match;
		}
	}

	private String searchDebug(String[] searchArray, ArrayList<DebugMatch> debugMatches) {
		//splitToSearch, debugMatches and query
		final String ANSI_RED = "\u001B[31m";
		final String ANSI_RESET = "\u001B[0m";
		final String ANSI_YELLOW = "\u001B[33m";

		//create debug message
		StringBuilder debugBuilder = new StringBuilder();
		for (int i = 0; i < searchArray.length; i++) {
			final int fi = i;
			Object[] matches = debugMatches.stream().filter((d) -> d.index == fi).toArray();

			if (matches.length > 0) {
				debugBuilder.append(ANSI_YELLOW + "[").append(((DebugMatch) matches[0]).match).append("]");
				debugBuilder.append(ANSI_RED + "[").append(searchArray[i]).append("]").append(ANSI_RESET).append(" ");
			} else {
				debugBuilder.append(searchArray[i]).append(" ");
			}
		}

		//yellow = query match and red = string match
		return debugBuilder.toString();
	}

	/**
	 * SearchString but with AND | OR support
	 */

	public boolean multiSearchString(String match, String query) {
		boolean totalMatches = false;

		StringBuilder query2 = new StringBuilder();
		char lastOp = '|';
		for (char c : query.toCharArray()) {
			if (c == '|' || c == '&') {
				boolean matches = searchString(match, query2.toString());
				totalMatches = lastOp == '|' ? totalMatches || matches : totalMatches && matches;

				query2 = new StringBuilder();
				lastOp = c;
			} else {
				query2.append(c);
			}
		}

		boolean matches = searchString(match, query2.toString());
		totalMatches = lastOp == '|' ? totalMatches || matches : totalMatches && matches;

		return totalMatches;
	}

	/**
	 * Searches a string for a query. This method is used to mimic the behaviour of the more complex map-based search
	 * function. This method is used for the chest-item-search feature.
	 */
	public boolean searchString(String toSearch, String query) {
		final String ANSI_RESET = "\u001B[0m";
		final String ANSI_YELLOW = "\u001B[33m";

		int lastStringMatch = -1;
		ArrayList<DebugMatch> debugMatches = new ArrayList<>();

		toSearch = cleanForTitleMapSearch(toSearch).toLowerCase(Locale.ROOT);
		query = cleanForTitleMapSearch(query).toLowerCase(Locale.ROOT);
		String[] splitToSearch = toSearch.split(" ");
		String[] queryArray = query.split(" ");

		{
			String currentSearch = queryArray[0];
			int queryIndex = 0;
			boolean matchedLastQueryItem = false;

			for (int k = 0; k < splitToSearch.length; k++) {
				if (queryIndex - 1 != -1 && (queryArray.length - queryIndex) > (splitToSearch.length - k)) continue;
				if (splitToSearch[k].startsWith(currentSearch)) {
					if (((lastStringMatch != -1 ? lastStringMatch : k - 1) == k - 1)) {
						debugMatches.add(new DebugMatch(k, currentSearch));
						lastStringMatch = k;
						if (queryIndex + 1 != queryArray.length) {
							queryIndex++;
							currentSearch = queryArray[queryIndex];
						} else {
							matchedLastQueryItem = true;
						}
					}
				} else if (queryIndex != 0) {
					queryIndex = 0;
					currentSearch = queryArray[queryIndex];
					lastStringMatch = -1;
				}
			}

			if (matchedLastQueryItem) {
				if (NEUDebugFlag.SEARCH.isSet()) {
					NotEnoughUpdates.LOGGER.info("Found match for \"" + ANSI_YELLOW + query + ANSI_RESET + "\":\n\t" +
						searchDebug(splitToSearch, debugMatches));
				}
			} else {
				if (NEUDebugFlag.SEARCH.isSet() && lastStringMatch != -1) {
					NotEnoughUpdates.LOGGER.info("Found partial match for \"" + ANSI_YELLOW + query + ANSI_RESET + "\":\n\t" +
						searchDebug(splitToSearch, debugMatches));
				}
			}

			return matchedLastQueryItem;
		}
	}

	/**
	 * Checks whether an itemstack matches a certain query, following the same rules implemented by the more complex
	 * map-based search function.
	 */

	/**
	 * Calls search for each query, separated by | eg. search(A|B) = search(A) + search(B)
	 */
	public Set<String> search(String query, boolean multi) {
		if (multi) {
			Set<String> result = new HashSet<>();

			StringBuilder query2 = new StringBuilder();
			char lastOp = '|';
			for (char c : query.toCharArray()) {
				if (c == '|' || c == '&') {
					if (lastOp == '|') {
						result.addAll(search(query2.toString()));
					} else if (lastOp == '&') {
						result.retainAll(search(query2.toString()));
					}

					query2 = new StringBuilder();
					lastOp = c;
				} else {
					query2.append(c);
				}
			}
			if (lastOp == '|') {
				result.addAll(search(query2.toString()));
			} else if (lastOp == '&') {
				result.retainAll(search(query2.toString()));
			}

			return result;
		} else {
			return search(query);
		}
	}

	/*public TreeMap<ItemStack> searchForStacks(String query, Set<ItemStack> stacks, boolean multi) {
		if (multi) {
			Set<String> result = new HashSet<>();

			StringBuilder query2 = new StringBuilder();
			char lastOp = '|';
			for (char c : query.toCharArray()) {
				if (c == '|' || c == '&') {
					if (lastOp == '|') {
						result.addAll(doesStackMatchSearch(stack, query2.toString()));
					} else if (lastOp == '&') {
						result.retainAll(search(query2.toString()));
					}

					query2 = new StringBuilder();
					lastOp = c;
				} else {
					query2.append(c);
				}
			}
			if (lastOp == '|') {
				result.addAll(search(query2.toString()));
			} else if (lastOp == '&') {
				result.retainAll(search(query2.toString()));
			}

			return result;
		} else {
			return search(query);
		}
	}*/

	/**
	 * Returns the name of items which match a certain search query.
	 */
	public Set<String> search(String query) {
		query = query.trim();
		boolean negate = query.startsWith("!");
		if (negate) query = query.substring(1);

		LinkedHashSet<String> results = new LinkedHashSet<>();
		if (query.startsWith("title:")) {
			query = query.substring(6);
			results.addAll(new TreeSet<>(search(query, titleWordMap)));
		} else if (query.startsWith("desc:")) {
			query = query.substring(5);
			results.addAll(new TreeSet<>(search(query, loreWordMap)));
		} else if (query.startsWith("id:")) {
			query = query.substring(3);
			results.addAll(new TreeSet<>(subMapWithKeysThatAreSuffixes(query.toUpperCase(Locale.ROOT), itemMap).keySet()));
		} else {
			if (!query.trim().contains(" ")) {
				StringBuilder sb = new StringBuilder();
				for (char c : query.toCharArray()) {
					sb.append(c).append(" ");
				}
				results.addAll(new TreeSet<>(search(sb.toString(), titleWordMap)));
			}
			results.addAll(new TreeSet<>(search(query, titleWordMap)));
			results.addAll(new TreeSet<>(search(query, loreWordMap)));
		}
		if (!negate) {
			return results;
		} else {
			Set<String> negatedResults = new HashSet<>();
			for (String internalname : itemMap.keySet()) {
				negatedResults.add(internalname);
			}
			negatedResults.removeAll(results);
			return negatedResults;
		}
	}

	/**
	 * Splits a search query into an array of strings delimited by a space character. Then, matches the query to the
	 * start of words in the various maps (title & lore). The small query does not need to match the whole entry of the
	 * map, only the beginning. eg. "ench" and "encha" will both match "enchanted". All sub queries must follow a word
	 * matching the previous sub query. eg. "ench po" will match "enchanted pork" but will not match "pork enchanted".
	 */
	public Set<String> search(String query, TreeMap<String, HashMap<String, List<Integer>>> wordMap) {
		HashMap<String, List<Integer>> matches = null;

		query = cleanForTitleMapSearch(query).toLowerCase(Locale.ROOT);
		for (String queryWord : query.split(" ")) {
			HashMap<String, List<Integer>> matchesToKeep = new HashMap<>();
			for (HashMap<String, List<Integer>> wordMatches : subMapWithKeysThatAreSuffixes(queryWord, wordMap).values()) {
				if (!(wordMatches != null && !wordMatches.isEmpty())) continue;
				if (matches == null) {
					//Copy all wordMatches to titleMatches
					for (String internalname : wordMatches.keySet()) {
						if (!matchesToKeep.containsKey(internalname)) {
							matchesToKeep.put(internalname, new ArrayList<>());
						}
						matchesToKeep.get(internalname).addAll(wordMatches.get(internalname));
					}
				} else {
					for (String internalname : matches.keySet()) {
						if (!wordMatches.containsKey(internalname)) continue;
						for (Integer newIndex : wordMatches.get(internalname)) {
							if (!matches.get(internalname).contains(newIndex - 1)) continue;
							if (!matchesToKeep.containsKey(internalname)) {
								matchesToKeep.put(internalname, new ArrayList<>());
							}
							matchesToKeep.get(internalname).add(newIndex);
						}
					}
				}
			}
			if (matchesToKeep.isEmpty()) return new HashSet<>();
			matches = matchesToKeep;
		}

		return matches.keySet();
	}

	/**
	 * From https://stackoverflow.com/questions/10711494/get-values-in-treemap-whose-string-keys-start-with-a-pattern
	 */
	public <T> Map<String, T> subMapWithKeysThatAreSuffixes(String prefix, NavigableMap<String, T> map) {
		if ("".equals(prefix)) return map;
		String lastKey = createLexicographicallyNextStringOfTheSameLength(prefix);
		return map.subMap(prefix, true, lastKey, false);
	}

	public String createLexicographicallyNextStringOfTheSameLength(String input) {
		final int lastCharPosition = input.length() - 1;
		String inputWithoutLastChar = input.substring(0, lastCharPosition);
		char lastChar = input.charAt(lastCharPosition);
		char incrementedLastChar = (char) (lastChar + 1);
		return inputWithoutLastChar + incrementedLastChar;
	}

	public static String cleanForTitleMapSearch(String str) {
		return str.replaceAll("(\u00a7.)|[^#0-9a-zA-Z ]", "").toLowerCase(Locale.ROOT).trim();
	}

	public static String getUUIDForItem(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		if (data == null) return null;
		return data.copyTag().getString("uuid").orElse(null);
	}

	public File getItemFileForInternalName(String internalName) {
		return new File(new File(repoLocation, "items"), internalName + ".json");
	}

	private static boolean isRepoComplete(File repo) {
		return new File(repo, "items").isDirectory() && new File(repo, "constants/enchants.json").isFile();
	}

	/** Faux si l'archive n'a pas pu etre extraite en entier. */
	private static boolean unzipIgnoreFirstFolder(String zipFilePath, String destDir) {
		File dir = new File(destDir);
		// create output directory if it doesn't exist
		if (!dir.exists()) dir.mkdirs();
		FileInputStream fis;
		//buffer for read and write data to file
		byte[] buffer = new byte[1024];
		try {
			fis = new FileInputStream(zipFilePath);
			ZipInputStream zis = new ZipInputStream(fis);
			ZipEntry ze = zis.getNextEntry();
			while (ze != null) {
				if (!ze.isDirectory()) {
					String fileName = ze.getName();
					fileName = fileName.substring(fileName.split("/")[0].length() + 1);
					File newFile = new File(destDir + File.separator + fileName);
					//create directories for sub directories in zip
					new File(newFile.getParent()).mkdirs();
					if (!isInTree(dir, newFile)) {
						throw new RuntimeException(
							"Not Enough Updates detected an invalid zip file. This is a potential security risk, please report this in the Moulberry discord.");
					}
					FileOutputStream fos = new FileOutputStream(newFile);
					int len;
					while ((len = zis.read(buffer)) > 0) {
						fos.write(buffer, 0, len);
					}
					fos.close();
				}
				//close this ZipEntry
				zis.closeEntry();
				ze = zis.getNextEntry();
			}
			//close last ZipEntry
			zis.closeEntry();
			zis.close();
			fis.close();
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}
		return true;
	}

	private static boolean isInTree(File rootDirectory, File file) throws IOException {
		file = file.getCanonicalFile();
		rootDirectory = rootDirectory.getCanonicalFile();
		while (file != null) {
			if (file.equals(rootDirectory)) return true;
			file = file.getParentFile();
		}
		return false;
	}

	/**
	 * Modified from https://www.journaldev.com/960/java-unzip-file-example
	 */
	public static void unzip(InputStream src, File dest) {
		//buffer for read and write data to file
		byte[] buffer = new byte[1024];
		try {
			ZipInputStream zis = new ZipInputStream(src);
			ZipEntry ze = zis.getNextEntry();
			while (ze != null) {
				if (!ze.isDirectory()) {
					String fileName = ze.getName();
					File newFile = new File(dest, fileName);
					if (!isInTree(dest, newFile)) {
						throw new RuntimeException(
							"Not Enough Updates detected an invalid zip file. This is a potential security risk, please report this in the Moulberry discord.");
					}
					//create directories for sub directories in zip
					new File(newFile.getParent()).mkdirs();
					FileOutputStream fos = new FileOutputStream(newFile);
					int len;
					while ((len = zis.read(buffer)) > 0) {
						fos.write(buffer, 0, len);
					}
					fos.close();
				}
				//close this ZipEntry
				zis.closeEntry();
				ze = zis.getNextEntry();
			}
			//close last ZipEntry
			zis.closeEntry();
			zis.close();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	/**
	 * From here to the end of the file are various helper functions for creating and writing json files, in particular
	 * json files representing skyblock item data.
	 */

	public void writeJson(JsonObject json, File file) throws IOException {
		file.getParentFile().mkdirs();
		file.createNewFile();

		try (
			BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
				new FileOutputStream(file),
				StandardCharsets.UTF_8
			))
		) {
			writer.write(gson.toJson(json));
		}
	}

	public void writeJsonDefaultDir(JsonObject json, String filename) throws IOException {
		File file = new File(new File(repoLocation, "items"), filename);
		writeJson(json, file);
	}

	public JsonObject readJsonDefaultDir(String filename) throws IOException {
		File f = new File(new File(repoLocation, "items"), filename);
		if (f.exists() && f.isFile() && f.canRead())
			try (Reader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
				return gson.fromJson(reader, JsonObject.class);
			} // rethrow io exceptions
		return null;
	}

	public TreeMap<String, JsonObject> getItemInformation() {
		return itemMap;
	}

	public String removeUnusedDecimal(double num) {
		if (num % 1 == 0) {
			return String.valueOf((int) num);
		} else {
			return String.valueOf(num);
		}
	}

	public ItemStack jsonToStack(JsonObject json) {
		return jsonToStack(json, true);
	}

	public ItemStack jsonToStack(JsonObject json, boolean useCache) {
		return jsonToStack(json, useCache, false);
	}

	public ItemStack jsonToStack(JsonObject json, boolean useCache, boolean useReplacements) {
		return jsonToStack(json, useCache, useReplacements, true);
	}

	public ItemStack jsonToStack(JsonObject json, boolean useCache, boolean useReplacements, boolean copyStack) {
		if (org.neu.unofficial.util.ResourcePackItemModels.refreshIfNeeded()) {
			itemstackCache.clear();
			org.neu.unofficial.util.NeuItemStacks.clearCache();
		}
		// TODO(pets) : useReplacements (getPetLoreReplacements) reviendra avec le portage des pets.
		if (useReplacements) useCache = false;
		if (json == null) return new ItemStack(net.minecraft.world.item.Items.PAINTING);
		String internalname = json.get("internalname").getAsString();
		if ("_".equals(internalname)) useCache = false;

		if (useCache) {
			ItemStack stack = itemstackCache.get(internalname);
			if (stack != null) {
				return copyStack ? stack.copy() : stack;
			}
		}

		ItemStack stack = NeuItemStacks.fromJson(json);
		if (json.has("count")) stack.setCount(json.get("count").getAsInt());

		if (useCache) itemstackCache.put(internalname, stack);
		return copyStack ? stack.copy() : stack;
	}

	public CompletableFuture<List<String>> userFacingRepositoryReload() {
		String lastCommit = this.latestRepoCommit;
		this.resetRepo();
		return this
			.fetchRepository()
			.thenCompose(ignored -> this.reloadRepository())
			.thenApply(ignored -> {
				String newCommitHash = this.latestRepoCommit;
				String newCommitShortHash = (newCommitHash == null ? "MISSING" : newCommitHash.substring(0, 7));
				return Arrays.asList(
					"§aRepository reloaded.",
					(lastCommit == null
						? "§eYou downloaded the repository version §b" + newCommitShortHash + "§e."
						: "§eYou updated your repository from §b" + lastCommit.substring(0, 7) + "§e to §b" +
							newCommitShortHash + "§e."
					)
				);
			})
			.exceptionally(ex -> {
				ex.printStackTrace();
				System.out.println("switching over to the backup repo");
				switchToBackupRepo();
				return Arrays.asList(
					"§cRepository not fully reloaded.",
					"§cThere was an error reloading your repository.",
					"§cThis might be caused by an outdated version of neu",
					"§c(or by not using the prerelease repository if you are using a prerelease of neu).",
					"§aYour repository will still work, but is in a suboptimal state.",
					"§eReport it on §b" + Utils.getDiscordInvite() + "§e."
				);
			});
	}



	/** Etat du chargement de la liste d'objets (barre de progression de la liste). */
	public volatile boolean loading = false;
	public volatile int loadedFiles = 0, totalFiles = 0;
	private long lastLoadAttempt = 0;

	/** Relance silencieusement le chargement si la liste est vide ou partielle (au plus une fois par minute). */
	public void ensureItemList() {
		if (loading || System.currentTimeMillis() - lastLoadAttempt < 60_000L) return;
		String[] files = new File(repoLocation, "items").list();
		if (!isRepoComplete(repoLocation) || files == null || itemMap.isEmpty() || itemMap.size() < files.length * 95 / 100) loadItemInformation();
	}

	public CompletableFuture<Void> reloadRepository() {
		loading = true;
		CompletableFuture<Void> comp = new CompletableFuture<>();
		Thread loader = new Thread(() -> {
			try {
				File items = new File(repoLocation, "items");
				if (items.exists()) {
					itemMap.clear();
					recipes.clear();
					recipesMap.clear();
					usagesMap.clear();
					titleWordMap.clear();
					loreWordMap.clear();

					File[] itemFiles = new File(repoLocation, "items").listFiles();
					if (itemFiles != null) {
						totalFiles = itemFiles.length;
						loadedFiles = 0;
						for (File f : itemFiles) {
							String internalname = f.getName().substring(0, f.getName().length() - 5);
							loadedFiles++;
							try {
								loadItem(internalname);
							} catch (Throwable t) {
								NotEnoughUpdates.LOGGER.warn("[NEU] Objet ignore {} : {}", internalname, t.toString());
							}
						}
					}
				}

				NotEnoughUpdates.LOGGER.info("[NEU] Depot charge : {} objets", itemMap.size());
				Minecraft.getInstance().execute(() -> {
					loading = false;
					try {
						org.neu.unofficial.repo.NeuRepo.INSTANCE.setFrom(itemMap);
						io.github.moulberry.notenoughupdates.util.Constants.reload();
						io.github.moulberry.notenoughupdates.profileviewer.hotm.HotmTreeRenderer.Companion.onRepoReload();
						io.github.moulberry.notenoughupdates.miscgui.itemcustomization.ItemCustomizeManager.onRepoReload();
						io.github.moulberry.notenoughupdates.miscfeatures.GlaciteTunnelWaypoints.INSTANCE.onRepoReload(repoLocation);
						io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance().onRepositoryReload(repoLocation);
						NotEnoughUpdates.INSTANCE.navigation.onRepositoryReload();
						if (NotEnoughUpdates.INSTANCE.overlay != null) NotEnoughUpdates.INSTANCE.overlay.updateSearch();
					} catch (Throwable t) {
						NotEnoughUpdates.LOGGER.error("[NEU] Finalisation du depot echouee", t);
					}
				});
				// TODO(events) : new RepositoryReloadEvent(repoLocation, !hasBeenLoadedBefore).post();
				hasBeenLoadedBefore = true;
				comp.complete(null);
				displayNameCache.clear();
			} catch (Throwable e) {
				NotEnoughUpdates.LOGGER.error("[NEU] Rechargement du depot echoue", e);
				loading = false;
				comp.completeExceptionally(e);
			}
		}, "NEU-RepoLoader");
		loader.setDaemon(true);
		loader.start();
		return comp;
	}

	public boolean isValidInternalName(String internalName) {
		return itemMap.containsKey(internalName);
	}

	public String getDisplayName(String internalName) {
		if (displayNameCache.containsKey(internalName)) {
			return displayNameCache.get(internalName);
		}

		String displayName = null;
		TreeMap<String, JsonObject> itemInformation = getItemInformation();
		if (itemInformation.containsKey(internalName)) {
			JsonObject jsonObject = itemInformation.get(internalName);
			if (jsonObject.has("displayname")) {
				displayName = jsonObject.get("displayname").getAsString();
			}
		}

		if (displayName == null) {
			displayName = internalName;
		}

		displayNameCache.put(internalName, displayName);
		return displayName;
	}

	public void removeItemFromCache(String internalName) {
		itemstackCache.remove(internalName);
		displayNameCache.remove(internalName);
	}

	public net.minecraft.world.item.ItemStack createItem(String internalName) {
		return createItemResolutionQuery().withKnownInternalName(internalName).resolveToItemStack();
	}

	public io.github.moulberry.notenoughupdates.util.ItemResolutionQuery createItemResolutionQuery() {
		return new io.github.moulberry.notenoughupdates.util.ItemResolutionQuery(this);
	}

	public String[] getLoreFromNBT(io.github.moulberry.notenoughupdates.compat.NBTTagCompound tag) {
		return io.github.moulberry.notenoughupdates.util.ItemUtils.getLore(tag).toArray(new String[0]);
	}

	public JsonObject getJsonFromNBT(io.github.moulberry.notenoughupdates.compat.NBTTagCompound tag) {
		return getJsonFromNBTEntry(tag.getTagList("i", 10).getCompoundTagAt(0));
	}

	/** Convertit un objet NBT 1.8.9 (format de l'API Hypixel : id, Count, Damage, tag) en JSON NEU. */
	public JsonObject getJsonFromNBTEntry(io.github.moulberry.notenoughupdates.compat.NBTTagCompound tag) {
		if (tag.getKeySet().size() == 0) return null;

		int id = tag.getShort("id");
		int damage = tag.getShort("Damage");
		int count = tag.getShort("Count");
		tag = tag.getCompoundTag("tag");

		if (id == 141) id = 391; // Hypixel renvoie 141 pour les carottes

		String internalname = createItemResolutionQuery().withItemNBT(tag).resolveInternalName();
		if (internalname == null) return null;

		var display = tag.getCompoundTag("display");
		String[] lore = getLoreFromNBT(tag);

		String legacyName = org.neu.unofficial.util.LegacyItemIds.name(id);
		String itemid = legacyName == null ? "null" : "minecraft:" + legacyName;
		String displayName = display.getString("Name");

		JsonObject item = new JsonObject();
		item.addProperty("internalname", internalname);
		item.addProperty("itemid", itemid);
		item.addProperty("displayname", displayName);

		if (tag.hasKey("ExtraAttributes")) {
			var ea = tag.getCompoundTag("ExtraAttributes");
			byte[] bytes = null;
			for (String key : ea.getKeySet()) {
				if (key.endsWith("backpack_data") || key.equals("new_year_cake_bag_data")) {
					bytes = ea.tag.getByteArray(key).orElse(null);
					break;
				}
			}
			if (bytes != null) {
				com.google.gson.JsonArray bytesArr = new com.google.gson.JsonArray();
				for (byte b : bytes) bytesArr.add(new com.google.gson.JsonPrimitive(b));
				item.add("item_contents", bytesArr);
			}
			if (ea.hasKey("dungeon_item_level")) {
				item.addProperty("dungeon_item_level", ea.getInteger("dungeon_item_level"));
			}
		}

		if (lore != null && lore.length > 0) {
			com.google.gson.JsonArray jsonLore = new com.google.gson.JsonArray();
			for (String line : lore) jsonLore.add(new com.google.gson.JsonPrimitive(line));
			item.add("lore", jsonLore);
		}

		item.addProperty("damage", damage);
		if (count > 1) item.addProperty("count", count);
		item.addProperty("nbttag", tag.toString());

		return item;
	}

	/** Version simplifiee de l'original : JSON NEU d'un objet moderne (nom, lore, id registre, nombre). */
	public JsonObject getJsonForItem(ItemStack stack) {
		var tag = io.github.moulberry.notenoughupdates.util.ItemUtils.getLegacyTag(stack);
		JsonObject json = new JsonObject();
		String internalname = createItemResolutionQuery().withItemNBT(tag).resolveInternalName();
		json.addProperty("internalname", internalname == null ? "_" : internalname);
		json.addProperty("itemid", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		json.addProperty("displayname", tag.getCompoundTag("display").getString("Name"));
		String[] lore = getLoreFromNBT(tag);
		if (lore.length > 0) {
			com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
			for (String l : lore) arr.add(new com.google.gson.JsonPrimitive(l));
			json.add("lore", arr);
		}
		json.addProperty("damage", 0);
		if (stack.getCount() > 1) json.addProperty("count", stack.getCount());
		json.addProperty("nbttag", tag.toString());
		return json;
	}

	public HashMap<String, String> getPetLoreReplacements(String petname, String tier, int level) {
		JsonObject petnums = null;
		if (petname != null && tier != null) {
			petnums = Constants.PETNUMS;
		}

		HashMap<String, String> replacements = new HashMap<>();
		if (level < 1) {
			if (Constants.PETS != null && Constants.PETS.has("custom_pet_leveling") &&
				Constants.PETS.getAsJsonObject("custom_pet_leveling").has(petname) &&
				Constants.PETS.getAsJsonObject("custom_pet_leveling").getAsJsonObject(petname).has("max_level")) {
				int maxLvl =
					Constants.PETS.getAsJsonObject("custom_pet_leveling").getAsJsonObject(petname).get("max_level").getAsInt();
				replacements.put("LVL", "1\u27A1" + maxLvl);
			} else {
				replacements.put("LVL", "1\u27A1100");
			}
		} else {
			replacements.put("LVL", "" + level);
		}

		if (petnums != null) {
			if (petnums.has(petname)) {
				JsonObject petInfo = petnums.get(petname).getAsJsonObject();
				if (petInfo.has(tier)) {
					JsonObject petInfoTier = petInfo.get(tier).getAsJsonObject();
					if (petInfoTier == null || !petInfoTier.has("1") || !petInfoTier.has("100")) {
						return replacements;
					}

					JsonObject min = petInfoTier.get("1").getAsJsonObject();
					JsonObject max = petInfoTier.get("100").getAsJsonObject();

					if (level < 1) {
						JsonArray otherNumsMin = min.get("otherNums").getAsJsonArray();
						JsonArray otherNumsMax = max.get("otherNums").getAsJsonArray();
						boolean addZero = false;
						if (petInfoTier.has("stats_levelling_curve")) {
							String[] stringArray = petInfoTier.get("stats_levelling_curve").getAsString().split(":");
							if (stringArray.length == 3) {
								int type = Integer.parseInt(stringArray[2]);
								if (type == 1) {
									addZero = true;
								}
							}
						}
						for (int i = 0; i < otherNumsMax.size(); i++) {
							replacements.put(
								"" + i,
								(addZero ? "0\u27A1" : "") + StringUtils.formatNumber(otherNumsMin.get(i).getAsDouble()) +
									"\u27A1" + StringUtils.formatNumber(otherNumsMax.get(i).getAsDouble())
							);
						}

						for (Map.Entry<String, JsonElement> entry : max.get("statNums").getAsJsonObject().entrySet()) {
							double statMax = entry.getValue().getAsDouble();
							double statMin = min.get("statNums").getAsJsonObject().get(entry.getKey()).getAsDouble();

							String statStr =
								(statMin > 0 ? "+" : "") + StringUtils.formatNumber(statMin) + "\u27A1" + StringUtils.formatNumber(
									statMax);
							statStr = (addZero ? "0\u27A1" : "") + statStr;
							replacements.put(entry.getKey(), statStr);
						}
					} else {

						int minStatsLevel = 0;
						int maxStatsLevel = 100;
						int statsLevelingType = -1;

						int statsLevel = level;

						if (petInfoTier.has("stats_levelling_curve")) {
							String[] stringArray = petInfoTier.get("stats_levelling_curve").getAsString().split(":");
							if (stringArray.length == 3) {
								minStatsLevel = Integer.parseInt(stringArray[0]);
								maxStatsLevel = Integer.parseInt(stringArray[1]);
								statsLevelingType = Integer.parseInt(stringArray[2]);
								switch (statsLevelingType) {
									//Case for maybe a pet that might exist
									case 0:
									case 1:
										if (level < minStatsLevel) {
											statsLevel = 1;
										} else if (level < maxStatsLevel) {
											statsLevel = level - minStatsLevel + 1;
										} else {
											statsLevel = maxStatsLevel - minStatsLevel + 1;
										}
										break;

								}
							}
						}
						float minMix = (maxStatsLevel - (minStatsLevel - (statsLevelingType == -1 ? 0 : 1)) - statsLevel) / 99f;
						float maxMix = (statsLevel - 1) / 99f;

						JsonArray otherNumsMin = min.get("otherNums").getAsJsonArray();
						JsonArray otherNumsMax = max.get("otherNums").getAsJsonArray();
						for (int i = 0; i < otherNumsMax.size(); i++) {
							float val = otherNumsMin.get(i).getAsFloat() * minMix + otherNumsMax.get(i).getAsFloat() * maxMix;
							if (statsLevelingType == 1 && level < minStatsLevel) {
								replacements.put("" + i, "0");
							} else {
								replacements.put("" + i, removeUnusedDecimal(Math.floor(val * 10) / 10f));
							}
						}

						for (Map.Entry<String, JsonElement> entry : max.get("statNums").getAsJsonObject().entrySet()) {
							if (statsLevelingType == 1 && level < minStatsLevel) {
								replacements.put(entry.getKey(), "0");
							} else {
								float statMax = entry.getValue().getAsFloat();
								float statMin = min.get("statNums").getAsJsonObject().get(entry.getKey()).getAsFloat();
								float val = statMin * minMix + statMax * maxMix;
								String statStr = (statMin > 0 ? "+" : "") + removeUnusedDecimal(Math.floor(val * 10) / 10);
								replacements.put(entry.getKey(), statStr);
							}
						}
					}
				}
			}
		}

		return replacements;
	}


	/** Vrai si l'objet correspond a la requete (memes regles que la recherche par table de l'original). */
	public boolean doesStackMatchSearch(ItemStack stack, String query) {
		String name = Utils.getDisplayName(stack);
		var loreComp = stack.get(net.minecraft.core.component.DataComponents.LORE);
		StringBuilder loreSb = new StringBuilder();
		if (loreComp != null) {
			for (var line : loreComp.lines()) loreSb.append(org.neu.unofficial.util.LegacyText.toLegacy(line)).append(' ');
		}
		String lore = loreSb.toString();
		if (query.startsWith("title:")) {
			return multiSearchString(name, query.substring(6));
		} else if (query.startsWith("desc:")) {
			return multiSearchString(lore, query.substring(5));
		} else if (query.startsWith("id:")) {
			return query.substring(3).equalsIgnoreCase(getInternalNameForItem(stack));
		}
		boolean result = false;
		if (!query.trim().contains(" ")) {
			StringBuilder sb = new StringBuilder();
			for (char c : query.toCharArray()) sb.append(c).append(" ");
			result = multiSearchString(name, sb.toString());
		}
		return result || multiSearchString(name, query) || multiSearchString(lore, query);
	}
}
