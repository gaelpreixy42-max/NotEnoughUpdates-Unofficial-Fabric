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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.util;

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port de SBInfo : etat SkyBlock deduit du scoreboard, de la tab list et du chat (/locraw).
 * Les parties liees aux overlays non portes (slayer, mayor, quetes...) reviendront avec leurs modules.
 */
public class SBInfo {
	private static final SBInfo INSTANCE = new SBInfo();

	public static SBInfo getInstance() {
		return INSTANCE;
	}

	private static final Pattern timePattern = Pattern.compile(".+(am|pm)");
	private static final Pattern JSON_BRACKET_PATTERN = Pattern.compile("^\\{.+}");
	private static final Pattern PROFILE_TAB_PATTERN = Pattern.compile("^Profile: ([^ ]+).*");
	private static final Pattern PROFILE_CHAT_PATTERN = Pattern.compile("^You are playing on profile: ([^ ]+).*");

	public String location = "";
	public String lastLocation = "";
	public String date = "";
	public String time = "";
	public String objective = "";
	public String slayer = "";
	public boolean stranded = false;
	public boolean bingo = false;
	public String footer = "";
	public java.util.ArrayList<String> completedQuests = new java.util.ArrayList<>();
	private static final String completedFactionQuests = "\u00a7r \u00a7r\u00a7a(?!(Paul|Finnegan|Aatrox|Cole|Diana|Diaz|Foxy|Marina)).*";
	public boolean isInDungeon = false;
	public @Nullable String mode = null;
	public String currentProfile = null;
	public JsonObject locraw = null;
	public long joinedWorld = -1;
	public long unloadedWorld = -1;
	public String currentlyOpenChestName = "";
	public String lastOpenChestName = "";

	private long lastLocRaw = -1;
	private long lastManualLocRaw = -1;
	private List<String> lastLines = new ArrayList<>();

	public enum Gamemode {
		NORMAL("", ""), IRONMAN("Ironman", "\u2672"), STRANDED("Stranded", "\u2600");

		private final String name;
		private final String emoji;

		Gamemode(String name, String emoji) {
			this.name = name;
			this.emoji = emoji;
		}

		public static Gamemode find(String type) {
			for (Gamemode gamemode : values()) {
				if (type.contains(gamemode.name)) return gamemode;
			}
			return null;
		}
	}

	public Gamemode getCurrentMode() {
		return stranded ? Gamemode.STRANDED : Gamemode.NORMAL;
	}

	/** @return le mode courant retourne par /locraw (generalement le type d'ile SkyBlock). */
	public @Nullable String getLocation() {
		return mode;
	}

	public void setLocation(String location) {
		mode = location == null ? null : location.intern();
	}

	/** @return le lieu affiche sur le scoreboard */
	public @NotNull String getScoreboardLocation() {
		return location;
	}

	public void resetScoreboardLocation() {
		this.location = "";
	}

	public @NotNull String getLastScoreboardLocation() {
		return lastLocation;
	}

	public boolean checkForSkyblockLocation() {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() || getLocation() == null) {
			Utils.addChatMessage("\u00a7c[NEU] This command is not available outside SkyBlock");
			return false;
		}
		return true;
	}

	public void setCurrentProfile(String newProfile) {
		if (!newProfile.equals(currentProfile)) {
			currentProfile = newProfile;
			io.github.moulberry.notenoughupdates.miscfeatures.CookieWarning.resetNotification();
			if (NotEnoughUpdates.INSTANCE.config != null && NotEnoughUpdates.INSTANCE.config.mining.powderGrindingTrackerResetMode == 2
				&& io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay != null)
				io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay.load();
		}
	}

	public void onWorldLoad() {
		if (NotEnoughUpdates.INSTANCE.config != null && NotEnoughUpdates.INSTANCE.config.mining.powderGrindingTrackerResetMode == 0
			&& io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay != null)
			io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay.reset();
		joinedWorld = System.currentTimeMillis();
		locraw = null;
		mode = null;
		lastLocRaw = -1;
	}

	public void onWorldUnload() {
		unloadedWorld = System.currentTimeMillis();
		locraw = null;
		mode = null;
	}

	/** Gere un message du chat ; retourne false s'il doit etre masque (reponse automatique de /locraw). */
	public boolean onChatMessage(Component message) {
		String text = message.getString();
		Matcher matcher = JSON_BRACKET_PATTERN.matcher(text);
		if (matcher.find()) {
			try {
				JsonObject obj = NotEnoughUpdates.INSTANCE.getGson().fromJson(matcher.group(), JsonObject.class);
				if (obj != null && obj.has("server")) {
					if (obj.has("gametype") && obj.has("mode") && obj.has("map")) {
						locraw = obj;
						setLocation(locraw.get("mode").getAsString());
					}
					return System.currentTimeMillis() - lastManualLocRaw <= 5000;
				}
			} catch (Exception ignored) {
			}
		}
		Matcher profile = PROFILE_CHAT_PATTERN.matcher(Utils.cleanColour(text));
		if (profile.matches()) setCurrentProfile(profile.group(1));
		return true;
	}

	/** Lignes du scoreboard (colonne de droite), de haut en bas. */
	public static List<String> readSidebarLines() {
		List<String> lines = new ArrayList<>();
		var mc = Minecraft.getInstance();
		if (mc.level == null) return lines;
		Scoreboard scoreboard = mc.level.getScoreboard();
		Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (objective == null) return lines;
		List<PlayerScoreEntry> scores = new ArrayList<>(scoreboard.listPlayerScores(objective));
		scores.removeIf(PlayerScoreEntry::isHidden);
		scores.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
		for (PlayerScoreEntry entry : scores) {
			PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
			lines.add(PlayerTeam.formatNameForTeam(team, entry.ownerName()).getString());
		}
		return lines;
	}

	public void tick() {
		var mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		long currentTime = System.currentTimeMillis();

		if (locraw == null && (currentTime - joinedWorld) > 1000 && (currentTime - lastLocRaw) > 15000
			&& NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
			lastLocRaw = currentTime;
			NotEnoughUpdates.INSTANCE.sendChatMessage("/locraw");
		}

		if ("crimson_isle".equals(getLocation())) {
			for (String s : TabListUtils.getTabList()) {
				if (s.matches(completedFactionQuests) && !completedQuests.contains(s)) completedQuests.add(s);
			}
		}

		if (mc.getConnection() != null) {
			for (var info : mc.getConnection().getListedOnlinePlayers()) {
				Component name = info.getTabListDisplayName();
				if (name == null) continue;
				Matcher m = PROFILE_TAB_PATTERN.matcher(Utils.cleanColour(name.getString()).trim());
				if (m.matches()) {
					String newProfile = m.group(1);
					if (Character.isLowerCase(newProfile.charAt(0)))
						newProfile = new StringBuilder(newProfile).reverse().toString();
					setCurrentProfile(newProfile);
					break;
				}
			}
		}

		try {
			List<String> lines = readSidebarLines();
			if (lines.equals(lastLines)) return;
			lastLines = lines;

			boolean tempIsInDungeon = false;
			for (String line : lines) {
				if (line.contains("Cleared:") && line.contains("%")) {
					tempIsInDungeon = true;
					break;
				}
			}
			isInDungeon = tempIsInDungeon;

			boolean containsStranded = false;
			boolean containsBingo = false;
			for (String line : lines) {
				if (line.contains("Tarantula Broodfather")) slayer = "Tarantula";
				else if (line.contains("Revenant Horror")) slayer = "Revenant";
				else if (line.contains("Sven Packmaster")) slayer = "Sven";
				else if (line.contains("Voidgloom Seraph")) slayer = "Enderman";
				else if (line.contains("Inferno Demonlord")) slayer = "Blaze";
				if (line.contains("Slayer Quest") && (io.github.moulberry.notenoughupdates.overlays.SlayerOverlay.unloadOverlayTimer == -1 ||
					System.currentTimeMillis() - io.github.moulberry.notenoughupdates.overlays.SlayerOverlay.unloadOverlayTimer > 500)) {
					io.github.moulberry.notenoughupdates.overlays.SlayerOverlay.slayerQuest = true;
				}
				if (io.github.moulberry.notenoughupdates.overlays.SlayerOverlay.slayerQuest) {
					int tier = line.contains(" V") ? 5 : line.contains(" IV") ? 4 : line.contains(" III") ? 3 : line.contains(" II") ? 2 : line.contains(" I") ? 1 : 0;
					if (tier > 0) io.github.moulberry.notenoughupdates.overlays.SlayerOverlay.slayerTier = tier;
				}
				if (line.contains("Stranded")) containsStranded = true;
				if (line.contains("Bingo")) containsBingo = true;
			}
			stranded = containsStranded;
			bingo = containsBingo;

			if (lines.size() >= 5) {
				date = Utils.cleanColour(lines.get(1)).trim();
				Matcher matcher = timePattern.matcher(lines.get(2));
				if (matcher.find()) time = Utils.cleanColour(matcher.group()).trim();
				// Boucle plutot qu'un index fixe : en Crystal Hollows avec evenements la ligne peut bouger.
				for (String line : lines) {
					if (line.contains("\u23E3")) {
						String l = Utils.cleanColour(line).replaceAll("[^A-Za-z0-9() ]", "").trim();
						if (!l.equals(location)) {
							lastLocation = location;
							location = l;
						}
						break;
					}
				}
			}
			objective = null;
			boolean objTextLast = false;
			for (String line : lines) {
				if (objTextLast) objective = line;
				objTextLast = Utils.cleanColour(line).trim().equals("Objective");
			}
		} catch (Exception e) {
			NotEnoughUpdates.LOGGER.warn("Lecture du scoreboard impossible", e);
		}
	}
}
