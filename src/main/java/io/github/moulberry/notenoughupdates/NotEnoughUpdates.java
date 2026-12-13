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

package io.github.moulberry.notenoughupdates;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.moulberry.notenoughupdates.core.config.ConfigUtil;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.kotlin.KotlinTypeAdapterFactory;
import io.github.notenoughupdates.moulconfig.observer.PropertyTypeAdapterFactory;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;

/**
 * Port Fabric de la classe principale de NEU. Elle se completera (overlays, evenements, commandes...) a mesure que
 * les autres modules seront portes ; pour l'instant : configuration, NEUManager.
 */
public class NotEnoughUpdates {
	public static final String MODID = "notenoughupdates";
	public static final String VERSION = "2.7.3";
	public static final Logger LOGGER = LogManager.getLogger("NotEnoughUpdates");
	public static NotEnoughUpdates INSTANCE = new NotEnoughUpdates();

	private final Gson gson = new GsonBuilder().setPrettyPrinting().excludeFieldsWithoutExposeAnnotation()
		.registerTypeAdapterFactory(new PropertyTypeAdapterFactory())
		.registerTypeAdapterFactory(KotlinTypeAdapterFactory.INSTANCE).create();

	public NEUManager manager;
	public NEUOverlay overlay;
	private static io.github.moulberry.notenoughupdates.profileviewer.ProfileViewer profileViewerInstance;

	/** Instance paresseuse (les items 26.x ne sont pas utilisables avant la fin de l initialisation). */
	public static synchronized io.github.moulberry.notenoughupdates.profileviewer.ProfileViewer getProfileViewer() {
		if (profileViewerInstance == null) {
			profileViewerInstance = new io.github.moulberry.notenoughupdates.profileviewer.ProfileViewer(INSTANCE.manager);
		}
		return profileViewerInstance;
	}
	public NEUConfig config;

	private File neuDir;
	private File configFile;

	public File getNeuDir() { return neuDir; }
	public File getConfigFile() { return configFile; }
	public Gson getGson() { return gson; }

	private boolean hasSkyblockScoreboard = false;
	private static final java.util.Set<String> SKYBLOCK_IN_ALL_LANGUAGES = java.util.Set.of("SKYBLOCK", "\u7A7A\u5C9B\u751F\u5B58", "\u7A7A\u5CF6\u751F\u5B58", "SKIBLOCK");

	public boolean isOnSkyblock() {
		if (!config.misc.onlyShowOnSkyblock) return true;
		return hasSkyblockScoreboard();
	}

	public boolean hasSkyblockScoreboard() {
		return hasSkyblockScoreboard;
	}

	public void updateSkyblockScoreboard() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		var server = mc.getCurrentServer();
		if (server == null || !server.ip.toLowerCase(java.util.Locale.ROOT).contains("hypixel")) {
			io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().resetScoreboardLocation();
			hasSkyblockScoreboard = false;
			return;
		}
		var objective = mc.level.getScoreboard().getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
		if (objective != null) {
			String objectiveName = objective.getDisplayName().getString().replaceAll("(?i)\u00A7.", "");
			for (String skyblock : SKYBLOCK_IN_ALL_LANGUAGES) {
				if (objectiveName.startsWith(skyblock)) {
					if (manager != null) {
						manager.ensureItemList();
						// arrivee sur SkyBlock : on actualise la liste en arriere-plan
						if (!hasSkyblockScoreboard && overlay != null) overlay.updateSearch();
					}
					hasSkyblockScoreboard = true;
					return;
				}
			}
		}
		io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().resetScoreboardLocation();
		hasSkyblockScoreboard = false;
	}

	public final io.github.moulberry.notenoughupdates.miscgui.Navigation navigation = new io.github.moulberry.notenoughupdates.miscgui.Navigation();

	/** Remplace openGui : ouvre un ecran au prochain tick du client. */
	public void openGui(net.minecraft.client.gui.screens.Screen screen) {
		if (screen == null) return;
		var mc = net.minecraft.client.Minecraft.getInstance();
		mc.execute(() -> mc.setScreenAndShow(screen));
	}

/**
 * Envoie une commande au serveur sans repasser par les commandes client : une commande NEU qui se transmet
 * au serveur sous son propre nom (/ah, /recipe...) se rappellerait sinon en boucle.
 */
public void sendToServer(String command) {
	var player = net.minecraft.client.Minecraft.getInstance().player;
	if (player != null) player.connection.send(
		new net.minecraft.network.protocol.game.ServerboundChatCommandPacket(command));
}

public void sendChatMessage(String message) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.player == null) return;
		if (message.startsWith("/")) mc.player.connection.sendCommand(message.substring(1));
		else mc.player.connection.sendChat(message);
	}

	public void init() {
		neuDir = FabricLoader.getInstance().getConfigDir().resolve("notenoughupdates").toFile();
		neuDir.mkdirs();
		configFile = new File(neuDir, "configNew.json");
		backupConfigAtStartup();

		if (configFile.exists()) {
			config = ConfigUtil.loadConfig(NEUConfig.class, configFile, gson);
		}
		// L'equipement HUD a ete retire : on force son desactivation meme si une ancienne config l'activait.
		if (config != null && config.customArmour != null) {
			config.customArmour.enableArmourHud = false;
			config.customArmour.sendWardrobeCommand = false;
		}

		io.github.moulberry.notenoughupdates.miscfeatures.StorageManager.getInstance().loadConfig(new File(neuDir, "storageItems.json"));
		io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking.getInstance().loadConfig(new File(neuDir, "slotLocking.json"));
		io.github.moulberry.notenoughupdates.miscgui.itemcustomization.ItemCustomizeManager.loadCustomization(new File(neuDir, "itemCustomization.json"));
		io.github.moulberry.notenoughupdates.miscfeatures.FairySouls.getInstance().loadFoundSoulsForAllProfiles(new File(neuDir, "collected_fairy_souls.json"), gson);

		if (config == null) {
			config = new NEUConfig();
			saveConfig();
		} else {
			// Reprise de la logique de migration de l'original
			if (config.profileViewer.pageLayout.size() >= 8 && config.profileViewer.pageLayout.size() <= 13) {
				while (config.profileViewer.pageLayout.size() < 14) {
					config.profileViewer.pageLayout.add(config.profileViewer.pageLayout.size());
				}
			}
			if ((config.apiData.repoUser.isEmpty() || config.apiData.repoName.isEmpty() ||
				config.apiData.repoBranch.isEmpty()) && config.apiData.autoupdate_new) {
				config.apiData.repoUser = "NotEnoughUpdates";
				config.apiData.repoName = "NotEnoughUpdates-REPO";
				config.apiData.repoBranch = "master";
			}
			if ("prerelease".equals(config.apiData.repoBranch)) {
				config.apiData.repoBranch = "master";
			}
			if (config.apiData.moulberryCodesApi.isEmpty()) {
				config.apiData.moulberryCodesApi = "moulberry.codes";
			}
			if (config.ahGraph.serverUrl.trim().isEmpty()) {
				config.ahGraph.serverUrl = "pricehistory.notenoughupdates.org";
			}
			saveConfig();
		}

		manager = new NEUManager(this, neuDir);
		ItemPriceInformation.init(new File(neuDir, "auctionable_items.json"), gson);
		manager.loadItemInformation();
	}

	private long lastAutoSave = System.currentTimeMillis();

	/** Sauvegarde periodique (toutes les 2 minutes) pour ne rien perdre en cas de crash. */
	public void autoSaveTick() {
		long now = System.currentTimeMillis();
		if (now - lastAutoSave < 120_000L) return;
		lastAutoSave = now;
		saveConfig();
	}

	/** Garde une copie de la config au demarrage : une mise a jour du mod ne peut ainsi jamais l'ecraser sans filet. */
	private void backupConfigAtStartup() {
		try {
			if (configFile.exists() && configFile.length() > 0) {
				java.nio.file.Files.copy(configFile.toPath(), new File(neuDir, "configNew.json.startup.bak").toPath(),
					java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public void saveConfig() {
		if (config == null || configFile == null) return;
		try {
			if (io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay != null)
				io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay.save();
		} catch (Exception ignored) {
		}
		try {
			io.github.moulberry.notenoughupdates.miscfeatures.StorageManager.getInstance().saveConfig(new File(neuDir, "storageItems.json"));
		} catch (Exception ignored) {
		}
		try {
			io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking.getInstance().saveConfig(new File(neuDir, "slotLocking.json"));
		} catch (Exception ignored) {
		}
		try {
			io.github.moulberry.notenoughupdates.miscgui.itemcustomization.ItemCustomizeManager.saveCustomization(new File(neuDir, "itemCustomization.json"));
		} catch (Exception ignored) {
		}
		try {
			io.github.moulberry.notenoughupdates.miscfeatures.FairySouls.getInstance().saveFoundSoulsForAllProfiles(new File(neuDir, "collected_fairy_souls.json"), gson);
		} catch (Exception ignored) {
		}
		ConfigUtil.saveConfig(config, configFile, gson);
	}
}
