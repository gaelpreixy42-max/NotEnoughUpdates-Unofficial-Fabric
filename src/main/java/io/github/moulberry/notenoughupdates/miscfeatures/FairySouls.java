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

package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.common.reflect.TypeToken;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.config.ConfigUtil;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Suivi des ames de fee : memorise celles deja trouvees (par profil et par lieu) et affiche les plus proches
 * manquantes. Port 26.x : boite + texte (gizmos) a la place du rayon de balise.
 */
public class FairySouls {
	private static FairySouls instance = null;
	private static final String unknownProfile = "unknown";

	private boolean trackSouls;
	private boolean showSouls;
	private HashMap<String, HashMap<String, Set<Integer>>> allProfilesFoundSouls = new HashMap<>();
	private List<BlockPos> allSoulsInCurrentLocation;
	private Set<Integer> foundSoulsInLocation;
	private TreeMap<Double, BlockPos> missingSoulsDistanceSqMap = new TreeMap<>();
	private List<BlockPos> closestMissingSouls = new ArrayList<>();
	private String currentLocation;
	private BlockPos lastPlayerPos = BlockPos.ZERO;
	private Object lastLevel = null;

	public static FairySouls getInstance() {
		if (instance == null) instance = new FairySouls();
		return instance;
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(getInstance()::render);
	}

	public boolean isTrackSouls() { return trackSouls; }

	public boolean isShowSouls() { return showSouls; }

	private void onWorldLoad() {
		currentLocation = null;
		trackSouls = NotEnoughUpdates.INSTANCE.config.misc.trackFairySouls;
		showSouls = NotEnoughUpdates.INSTANCE.config.misc.fariySoul;
	}

	public void initializeLocation() {
		if (!trackSouls || currentLocation == null) return;

		foundSoulsInLocation = null;
		closestMissingSouls = new ArrayList<>();
		missingSoulsDistanceSqMap = new TreeMap<>();
		lastPlayerPos = BlockPos.ZERO;

		allSoulsInCurrentLocation = loadLocationFairySoulsFromConfig(currentLocation);
		if (allSoulsInCurrentLocation == null) return;

		foundSoulsInLocation = getFoundSoulsForProfile().computeIfAbsent(currentLocation, k -> new HashSet<>());
		refreshMissingSoulInfo(true);
	}

	private void refreshMissingSoulInfo(boolean force) {
		if (allSoulsInCurrentLocation == null || foundSoulsInLocation == null) return;
		var player = Minecraft.getInstance().player;
		if (player == null) return;

		BlockPos currentPlayerPos = player.blockPosition();
		if (lastPlayerPos.equals(currentPlayerPos) && !force) return;
		lastPlayerPos = currentPlayerPos;

		missingSoulsDistanceSqMap.clear();
		for (int i = 0; i < allSoulsInCurrentLocation.size(); i++) {
			if (foundSoulsInLocation.contains(i)) continue;
			BlockPos pos = allSoulsInCurrentLocation.get(i);
			missingSoulsDistanceSqMap.put(pos.distSqr(lastPlayerPos), pos);
		}
		closestMissingSouls.clear();
		if (missingSoulsDistanceSqMap.isEmpty()) return;

		int maxSouls = 15;
		int souls = 0;
		for (BlockPos pos : missingSoulsDistanceSqMap.values()) {
			closestMissingSouls.add(pos);
			if (++souls >= maxSouls) break;
		}
	}

	private int interpolateColors(int color1, int color2, double factor) {
		int r1 = (color1 >> 16) & 0xff;
		int g1 = (color1 >> 8) & 0xff;
		int b1 = color1 & 0xff;
		int r2 = (color2 >> 16) & 0xff;
		int g2 = (color2 >> 8) & 0xff;
		int b2 = color2 & 0xff;
		int r3 = r1 + (int) Math.round(factor * (r2 - r1));
		int g3 = g1 + (int) Math.round(factor * (g2 - g1));
		int b3 = b1 + (int) Math.round(factor * (b2 - b1));
		return (r3 & 0xff) << 16 | (g3 & 0xff) << 8 | (b3 & 0xff);
	}

	private double normalize(double value, double min, double max) {
		return max == min ? 0 : (value - min) / (max - min);
	}

	private void render(LevelRenderContext context) {
		if (!showSouls || !trackSouls || currentLocation == null || closestMissingSouls.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;

		int closeColor = 0x772991;
		int farColor = 0xCEB4D1;
		double farSoulDistSq = lastPlayerPos.distSqr(closestMissingSouls.get(closestMissingSouls.size() - 1));
		Vec3 eye = mc.player.getEyePosition();
		for (BlockPos soul : new ArrayList<>(closestMissingSouls)) {
			double currentDistSq = lastPlayerPos.distSqr(soul);
			double factor = normalize(currentDistSq, 0.0, farSoulDistSq);
			int rgb = interpolateColors(closeColor, farColor, Math.min(0.40, factor));
			int fill = rgb | 0x66000000;
			int stroke = rgb | 0xFF000000;
			Gizmos.cuboid(new AABB(soul), GizmoStyle.strokeAndFill(stroke, 2f, fill)).setAlwaysOnTop();
			if (NotEnoughUpdates.INSTANCE.config.misc.fairySoulWaypointDistance) {
				Vec3 centre = Vec3.atCenterOf(soul);
				double dist = centre.distanceTo(eye);
				float scale = (float) (0.4 * Math.max(1, dist / 10));
				Gizmos.billboardText("§5Fairy Soul §e" + Math.round(dist) + "m",
					new Vec3(centre.x, soul.getY() + 1.6 + 0.3 * Math.max(1, dist / 10), centre.z),
					TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale)).setAlwaysOnTop();
			}
		}
	}

	public void setShowFairySouls(boolean enabled) {
		NotEnoughUpdates.INSTANCE.config.misc.fariySoul = enabled;
		showSouls = enabled;
	}

	public void setTrackFairySouls(boolean enabled) {
		NotEnoughUpdates.INSTANCE.config.misc.trackFairySouls = enabled;
		trackSouls = enabled;
	}

	public void markClosestSoulFound() {
		var player = Minecraft.getInstance().player;
		if (!trackSouls || player == null || allSoulsInCurrentLocation == null || allSoulsInCurrentLocation.isEmpty()) return;
		int closestIndex = -1;
		double closestDistSq = 10 * 10;
		for (int i = 0; i < allSoulsInCurrentLocation.size(); i++) {
			double distSq = allSoulsInCurrentLocation.get(i).distSqr(player.blockPosition());
			if (distSq < closestDistSq) {
				closestDistSq = distSq;
				closestIndex = i;
			}
		}
		if (closestIndex != -1 && foundSoulsInLocation != null) {
			foundSoulsInLocation.add(closestIndex);
			refreshMissingSoulInfo(true);
		}
	}

	public void markAllAsFound() {
		if (!trackSouls) {
			print("§cFairy soul tracking is turned off, turn it on using /neu");
			return;
		}
		if (allSoulsInCurrentLocation == null || foundSoulsInLocation == null) {
			print("§cNo fairy souls found in your current world");
			return;
		}
		for (int i = 0; i < allSoulsInCurrentLocation.size(); i++) foundSoulsInLocation.add(i);
		refreshMissingSoulInfo(true);
		print("§5Marked all fairy souls as found");
	}

	public void markAllAsMissing() {
		if (!trackSouls) {
			print("§cFairy soul tracking is turned off, turn it on using /neu");
			return;
		}
		if (allSoulsInCurrentLocation == null || foundSoulsInLocation == null) {
			print("§cNo fairy souls found in your current world");
			return;
		}
		foundSoulsInLocation.clear();
		refreshMissingSoulInfo(true);
		print("§5Marked all fairy souls as not found");
	}

	private HashMap<String, Set<Integer>> getFoundSoulsForProfile() {
		String profile = SBInfo.getInstance().currentProfile;
		if (profile == null) {
			if (allProfilesFoundSouls.containsKey(unknownProfile)) return allProfilesFoundSouls.get(unknownProfile);
		} else {
			profile = profile.toLowerCase(Locale.getDefault());
			if (allProfilesFoundSouls.containsKey(unknownProfile)) {
				HashMap<String, Set<Integer>> unknownProfileData = allProfilesFoundSouls.remove(unknownProfile);
				allProfilesFoundSouls.put(profile, unknownProfileData);
				return unknownProfileData;
			}
			if (allProfilesFoundSouls.containsKey(profile)) return allProfilesFoundSouls.get(profile);
			HashMap<String, Set<Integer>> profileData = new HashMap<>();
			allProfilesFoundSouls.put(profile, profileData);
			return profileData;
		}
		return new HashMap<>();
	}

	private static List<BlockPos> loadLocationFairySoulsFromConfig(String currentLocation) {
		JsonObject fairySoulList = Constants.FAIRYSOULS;
		if (fairySoulList == null) return null;
		if (!fairySoulList.has(currentLocation) || !fairySoulList.get(currentLocation).isJsonArray()) return null;

		JsonArray locations = fairySoulList.get(currentLocation).getAsJsonArray();
		List<BlockPos> locationSouls = new ArrayList<>();
		for (int i = 0; i < locations.size(); i++) {
			try {
				String[] split = locations.get(i).getAsString().split(",");
				if (split.length == 3) {
					locationSouls.add(new BlockPos(
						Integer.parseInt(split[0].trim()), Integer.parseInt(split[1].trim()), Integer.parseInt(split[2].trim())));
				}
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
		}
		return locationSouls.isEmpty() ? null : locationSouls;
	}

	public void loadFoundSoulsForAllProfiles(File file, Gson gson) {
		allProfilesFoundSouls = new HashMap<>();
		String fileContent;
		try (BufferedReader br = Files.newBufferedReader(file.toPath())) {
			fileContent = br.lines().collect(Collectors.joining(System.lineSeparator()));
		} catch (IOException e) {
			return;
		}

		try {
			Type multiProfileSoulsType = new TypeToken<HashMap<String, HashMap<String, Set<Integer>>>>() {}.getType();
			allProfilesFoundSouls = gson.fromJson(fileContent, multiProfileSoulsType);
			if (allProfilesFoundSouls == null) allProfilesFoundSouls = new HashMap<>();
		} catch (JsonSyntaxException e) {
			// Ancien format : une seule liste, rangee sous le profil "unknown".
			try {
				Type singleProfileSoulsType = new TypeToken<HashMap<String, Set<Integer>>>() {}.getType();
				allProfilesFoundSouls.put(unknownProfile, gson.fromJson(fileContent, singleProfileSoulsType));
			} catch (JsonSyntaxException e2) {
				System.err.println("Can't read file containing collected fairy souls, resetting.");
			}
		}
	}

	public void saveFoundSoulsForAllProfiles(File file, Gson gson) {
		ConfigUtil.saveConfig(allProfilesFoundSouls, file, gson);
	}

	/** Appele a chaque tick client. */
	public void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (lastLevel != mc.level) {
			lastLevel = mc.level;
			onWorldLoad();
		}
		if (!trackSouls) return;
		String location = SBInfo.getInstance().getLocation();
		if (location == null || location.isEmpty()) return;

		if (!location.equals(currentLocation)) {
			currentLocation = location;
			initializeLocation();
		}
		refreshMissingSoulInfo(false);
	}

	private static void print(String s) {
		Utils.addChatMessage(s);
	}

	/** Appele pour chaque message de chat. */
	public void onChat(String message) {
		if (!trackSouls) return;
		String cleanString = Utils.cleanColour(message);
		if (cleanString.equals("You have already found that Fairy Soul!") || cleanString.equals("SOUL! You found a Fairy Soul!")) {
			markClosestSoulFound();
		}
	}
}
