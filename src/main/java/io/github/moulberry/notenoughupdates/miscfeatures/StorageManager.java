/*
 * Copyright (C) 2022 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import com.mojang.serialization.JsonOps;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.config.ConfigUtil;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

import java.io.File;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port Fabric du gestionnaire de stockage : memorise le contenu des coffres ender et des sacs a dos.
 * L'original interceptait les paquets reseau ; ici on lit directement le contenu de l'ecran ouvert a chaque tick,
 * ce qui donne le meme resultat (la page affichee est a jour des qu'elle est ouverte).
 */
public class StorageManager {
	private static final StorageManager INSTANCE = new StorageManager();

	private static final Gson GSON = new GsonBuilder()
		.registerTypeAdapter(ItemStack.class, new ItemStackSerializer())
		.registerTypeAdapter(ItemStack.class, new ItemStackDeserializer())
		.create();

	private static HolderLookup.Provider lookupCache;

	/** Le nom de la methode differe entre 26.2 et 26.3 : on essaie les deux. */
	private static RegistryOps<JsonElement> ops() {
		var mcLevel = Minecraft.getInstance().level;
		if (mcLevel != null) return mcLevel.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		if (lookupCache == null) {
			for (String name : new String[]{"createWorldLookup", "createLookup"}) {
				try {
					lookupCache = (HolderLookup.Provider) net.minecraft.data.registries.VanillaRegistries.class.getMethod(name).invoke(null);
					break;
				} catch (ReflectiveOperationException ignored) {
				}
			}
		}
		return lookupCache.createSerializationContext(JsonOps.INSTANCE);
	}

	/** Les objets sont sauves avec le codec officiel de Minecraft (format du jeu, composants inclus). */
	public static class ItemStackSerializer implements JsonSerializer<ItemStack> {
		@Override
		public JsonElement serialize(ItemStack src, Type typeOfSrc, JsonSerializationContext context) {
			return ItemStack.OPTIONAL_CODEC.encodeStart(ops(), src).result().orElse(null);
		}
	}

	public static class ItemStackDeserializer implements JsonDeserializer<ItemStack> {
		@Override
		public ItemStack deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
			throws JsonParseException {
			try {
				var res = ItemStack.OPTIONAL_CODEC.parse(ops(), json);
				if (res.error().isPresent()) System.err.println("[NEU] Storage: objet illisible : " + res.error().get().message());
				return res.result().orElse(null);
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
		}
	}

	public static StorageManager getInstance() {
		return INSTANCE;
	}

	private final AtomicInteger searchId = new AtomicInteger(0);

	public static class StoragePage {
		public ItemStack[] items = new ItemStack[45];
		public ItemStack backpackDisplayStack;
		public String customTitle;
		public int rows = -1;
		public boolean[] shouldDarkenIfNotSelected = new boolean[45];

		public transient boolean matchesSearch;
		public transient int searchedId;
	}

	public static int MAX_ENDER_CHEST_PAGES = 9;

	private static ItemStack lockedCache;

	public static ItemStack lockedEnderchestStack() {
		if (lockedCache == null) {
			lockedCache = Utils.createItemStack(
				io.github.moulberry.notenoughupdates.compat.Blocks.stained_glass_pane,
				"\u00a7cLocked Page", 14,
				"\u00a77Unlock more Ender Chest",
				"\u00a77pages in the community",
				"\u00a77shop!"
			);
		}
		return lockedCache;
	}

	public static class StorageConfig {
		public HashMap<String, StoragePage[]> pages = new HashMap<>();
		public final HashMap<Integer, Integer> displayToStorageIdMap = new HashMap<>();
		public final HashMap<Integer, Integer> displayToStorageIdMapRender = new HashMap<>();
	}

	public StorageConfig storageConfig = new StorageConfig();

	private int currentStoragePage = -1;
	public boolean onStorageMenu = false;
	private String lastSearch = "";
	private boolean[] storagePresent = null;
	public long storageOpenSwitchMillis = 0;
	private final ItemStack[] missingBackpackStacks = new ItemStack[18];
	public boolean isStorageOpen = false;
	private int lastWindowId = -1;
	private String lastTitle = null;

	private static final Pattern WINDOW_REGEX = Pattern.compile(".+ Backpack (?:✦ )?\\(Slot #(\\d+)\\)");
	private static final Pattern ECHEST_WINDOW_REGEX = Pattern.compile("Ender Chest \\((\\d+)/(\\d+)\\)");

	private File storageFile;
	private long lastAutoSave = 0;

	public void loadConfig(File file) {
		storageFile = file;
		// Le chargement reel attend l'entree dans un monde : les objets se decodent avec le registre du serveur.
		pendingLoad = true;
	}

	private boolean pendingLoad = false;

	private void ensureLoaded() {
		if (!pendingLoad || Minecraft.getInstance().level == null) return;
		pendingLoad = false;
		try {
			if (storageFile.exists()) java.nio.file.Files.copy(storageFile.toPath(), new File(storageFile.getParentFile(), "storageItems.json.bak").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception ignored) {
		}
		StorageConfig loaded = ConfigUtil.loadConfig(StorageConfig.class, storageFile, GSON, true);
		if (loaded != null) storageConfig = loaded;
	}

	public void saveConfig(File file) {
		if (pendingLoad) return; // ne jamais ecraser le fichier avant de l'avoir relu
		if (file == null) file = storageFile;
		if (file == null) return;
		ConfigUtil.saveConfig(storageConfig, file, GSON, true);
	}

	public ItemStack getMissingBackpackStack(int storageId) {
		if (missingBackpackStacks[storageId] != null) return missingBackpackStacks[storageId];
		ItemStack stack = Utils.createItemStack(
			io.github.moulberry.notenoughupdates.compat.Blocks.stained_glass_pane,
			"\u00a7eEmpty Backpack Slot " + (storageId + 1), 12, storageId + 1,
			"",
			"\u00a7eLeft-click a backpack",
			"\u00a7eitem on this slot to place",
			"\u00a7eit!"
		);
		missingBackpackStacks[storageId] = stack;
		return stack;
	}

	private ContainerScreen currentChest() {
		return Minecraft.getInstance().gui.screen() instanceof ContainerScreen cs ? cs : null;
	}

	/** Vrai si l'overlay de stockage doit etre dessine pour le conteneur ouvert. */
	public boolean shouldRenderStorageOverlay(String containerName) {
		isStorageOpen = false;
		if (!NotEnoughUpdates.INSTANCE.config.storageGUI.enableStorageGUI3) return false;
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return false;
		if (currentChest() == null) return false;
		if (getCurrentWindowId() != -1 && getCurrentPageId() != -1) {
			isStorageOpen = true;
			return true;
		}
		isStorageOpen = containerName != null && containerName.trim().equals("Storage");
		return isStorageOpen;
	}

	public boolean shouldRenderStorageOverlayFast() {
		return isStorageOpen;
	}

	private StoragePage[] getPagesForProfile() {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return null;
		if (SBInfo.getInstance().currentProfile == null) return null;
		return storageConfig.pages.computeIfAbsent(SBInfo.getInstance().currentProfile, k -> new StoragePage[27]);
	}

	public StoragePage getPage(int pageIndex, boolean createPage) {
		if (pageIndex == -1) return null;
		StoragePage[] pages = getPagesForProfile();
		if (pages == null) return null;
		if (createPage && pages[pageIndex] == null) pages[pageIndex] = new StoragePage();
		return pages[pageIndex];
	}

	public void removePage(int pageIndex) {
		if (pageIndex == -1) return;
		StoragePage[] pages = getPagesForProfile();
		if (pages == null) return;
		pages[pageIndex] = null;
	}

	public StoragePage getCurrentPage() {
		return getPage(getCurrentPageId(), true);
	}

	public int getCurrentPageId() {
		if (currentChest() == null) {
			currentStoragePage = -1;
			return -1;
		}
		return currentStoragePage;
	}

	public int getCurrentWindowId() {
		ContainerScreen cs = currentChest();
		if (cs == null) {
			currentStoragePage = -1;
			return -1;
		}
		return cs.getMenu().containerId;
	}

	public void sendToPage(int page) {
		if (System.currentTimeMillis() - storageOpenSwitchMillis < 100) return;
		if (getCurrentPageId() == page) return;
		if (page < MAX_ENDER_CHEST_PAGES) {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/enderchest " + (page + 1));
		} else {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/backpack " + (page + 1 - MAX_ENDER_CHEST_PAGES));
		}
		storageOpenSwitchMillis = System.currentTimeMillis();
	}

	public int getDisplayIdForStorageId(int storageId) {
		if (storageId < 0) return -1;
		for (Map.Entry<Integer, Integer> entry : storageConfig.displayToStorageIdMap.entrySet()) {
			if (entry.getValue() == storageId) return entry.getKey();
		}
		return -1;
	}

	public int getDisplayIdForStorageIdRender(int storageId) {
		if (storageId < 0) return -1;
		for (Map.Entry<Integer, Integer> entry : storageConfig.displayToStorageIdMapRender.entrySet()) {
			if (entry.getValue() == storageId) return entry.getKey();
		}
		return -1;
	}

	/** Appele a chaque tick : equivalent des paquets OpenWindow / SetSlot / WindowItems de l'original. */
	public void tick() {
		ensureLoaded();
		ContainerScreen cs = currentChest();
		if (cs == null || !NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
			if (cs == null) {
				if (lastWindowId != -1) {
					try {
						saveConfig(storageFile);
					} catch (Exception e) {
						e.printStackTrace();
					}
				}
				lastWindowId = -1;
				lastTitle = null;
			}
			return;
		}
		ChestMenu menu = cs.getMenu();
		String title = Utils.cleanColour(cs.getTitle().getString());
		if (menu.containerId != lastWindowId || !title.equals(lastTitle)) {
			lastWindowId = menu.containerId;
			lastTitle = title;
			onWindowOpened(title, menu.getRowCount() * 9);
		}
		if (currentStoragePage != -1) {
			readPage(menu);
		} else if (onStorageMenu) {
			readStorageMenu(menu);
		}
	}

	private void onWindowOpened(String windowTitle, int slotCount) {
		Matcher matcher = WINDOW_REGEX.matcher(windowTitle);
		Matcher matcherEchest = ECHEST_WINDOW_REGEX.matcher(windowTitle);
		currentStoragePage = -1;
		onStorageMenu = false;
		isStorageOpen = false;

		if (windowTitle.trim().equals("Storage")) {
			onStorageMenu = true;
		} else if (matcher.matches()) {
			int page = Integer.parseInt(matcher.group(1));
			if (page > 0 && page <= 18) {
				currentStoragePage = page - 1 + MAX_ENDER_CHEST_PAGES;
				int did = getDisplayIdForStorageId(currentStoragePage);
				if (did >= 0) io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance().scrollToStorage(did, false);
				StoragePage spage = getCurrentPage();
				if (spage != null) spage.rows = slotCount / 9 - 1;
			}
		} else if (matcherEchest.matches()) {
			int page = Integer.parseInt(matcherEchest.group(1));
			if (page > 0 && page <= 9) {
				currentStoragePage = page - 1;
				int did = getDisplayIdForStorageId(currentStoragePage);
				if (did >= 0) io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance().scrollToStorage(did, false);
				StoragePage spage = getCurrentPage();
				if (spage != null) spage.rows = slotCount / 9 - 1;
			}
		} else {
			io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance().clearSearch();
			return;
		}
	}

	private void readPage(ChestMenu menu) {
		StoragePage page = getCurrentPage();
		if (page == null || page.rows <= 0) return;
		int max = Math.min(9 + page.rows * 9, menu.getContainer().getContainerSize());
		for (int i = 9; i < max; i++) {
			ItemStack s = menu.getContainer().getItem(i);
			page.items[i - 9] = s.isEmpty() ? null : s.copy();
		}
	}

	private void readStorageMenu(ChestMenu menu) {
		if (storagePresent == null) storagePresent = new boolean[27];
		boolean changed = false;
		var inv = menu.getContainer();
		int size = inv.getContainerSize();
		for (int slot = 9; slot < Math.min(18, size); slot++) {
			changed |= updatePresence(slot - 9, inv.getItem(slot), isLockedMarker(inv.getItem(slot)));
		}
		for (int slot = 27; slot < Math.min(45, size); slot++) {
			int index = (slot - 27) % 9 + (slot - 27) / 9 * 9 + MAX_ENDER_CHEST_PAGES;
			ItemStack s = inv.getItem(slot);
			changed |= updatePresence(index, s, isLockedMarker(s) || path(s).endsWith("stained_glass_pane"));
		}
		if (changed) rebuildDisplayMaps();
	}

	private static String path(ItemStack s) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
	}

	/** Pane rouge ou teinture grise : emplacement verrouille/vide dans le menu Storage. */
	private static boolean isLockedMarker(ItemStack s) {
		String p = path(s);
		return p.equals("red_stained_glass_pane") || p.equals("gray_dye");
	}

	public static boolean matches(ItemStack stack, String search) {
		String q = search.toLowerCase(java.util.Locale.ROOT).trim();
		if (Utils.cleanColour(org.neu.unofficial.util.LegacyText.toLegacy(stack.getHoverName())).toLowerCase(java.util.Locale.ROOT).contains(q)) return true;
		var lore = stack.get(net.minecraft.core.component.DataComponents.LORE);
		if (lore != null) {
			for (var line : lore.lines()) {
				if (line.getString().toLowerCase(java.util.Locale.ROOT).contains(q)) return true;
			}
		}
		return false;
	}

	private boolean updatePresence(int index, ItemStack stack, boolean absent) {
		boolean was = storagePresent[index];
		if (absent || stack.isEmpty()) {
			storagePresent[index] = false;
			removePage(index);
			return was;
		}
		storagePresent[index] = true;
		StoragePage page = getPage(index, true);
		if (page != null) page.backpackDisplayStack = stack.copy();
		return !was;
	}

	private void rebuildDisplayMaps() {
		synchronized (storageConfig.displayToStorageIdMap) {
			storageConfig.displayToStorageIdMap.clear();
			storageConfig.displayToStorageIdMapRender.clear();
			int displayIndex = 0;
			for (int i = 0; i < storagePresent.length; i++) {
				if (!storagePresent[i]) continue;
				storageConfig.displayToStorageIdMap.put(displayIndex, i);
				if (lastSearch != null && !lastSearch.isEmpty()) {
					StoragePage page = getPage(i, false);
					if (page != null) {
						updateSearchForPage(lastSearch, page);
						if (page.matchesSearch) storageConfig.displayToStorageIdMapRender.put(displayIndex++, i);
					}
				} else {
					storageConfig.displayToStorageIdMapRender.put(displayIndex++, i);
				}
			}
		}
	}

	public void updateSearchForPage(String searchStr, StoragePage page) {
		if (page == null) return;
		if (page.rows <= 0) {
			page.matchesSearch = true;
			return;
		}
		if (page.searchedId > searchId.get()) {
			page.searchedId = -1;
			return;
		}
		if (page.searchedId == searchId.get()) return;
		page.searchedId = searchId.get();
		if (searchStr == null || searchStr.trim().isEmpty()) {
			page.matchesSearch = true;
			return;
		}
		for (ItemStack stack : page.items) {
			if (stack != null && !stack.isEmpty()
				&& matches(stack, searchStr)) {
				page.matchesSearch = true;
				return;
			}
		}
		page.matchesSearch = false;
	}

	public void searchDisplay(String searchStr) {
		if (storagePresent == null) return;
		synchronized (storageConfig.displayToStorageIdMapRender) {
			storageConfig.displayToStorageIdMapRender.clear();
			lastSearch = searchStr;
			int sid = searchId.incrementAndGet();
			int displayIndex = 0;
			for (int i = 0; i < storagePresent.length; i++) {
				if (!storagePresent[i]) continue;
				StoragePage page = getPage(i, false);
				if (page == null) continue;
				if (page.rows > 0) {
					updateSearchForPage(searchStr, page);
					if (page.matchesSearch) storageConfig.displayToStorageIdMapRender.put(displayIndex++, i);
				} else {
					storageConfig.displayToStorageIdMapRender.put(displayIndex++, i);
					page.matchesSearch = true;
					page.searchedId = sid;
				}
			}
		}
	}
}
