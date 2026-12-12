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

package io.github.moulberry.notenoughupdates.listener;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.overlays.SlayerOverlay;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.List;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port de ChatListener : lit les messages recus (via ClientReceiveMessageEvents) pour alimenter les overlays et l'etat SkyBlock.
 * Inclut aussi les extras de chat : liens sociaux vers /pv ou /ah, groupes de donjon vers /pv, filtre de niveau,
 * calcul automatique de QUICK MATHS et suppression du texte « Drill Fuel » de la barre d action.
 * Pas porte : detecteur de metaux, noeuds d Ender, ecran de victoire de donjon.
 */
public class ChatListener {
	private static final Pattern SKY_BLOCK_LEVEL_PATTERN = Pattern.compile("\\[(\\d{1,4})\\] .*");
	private static final Pattern PARTY_FINDER_PATTERN = Pattern.compile("Party Finder > (.+?) joined the (?:dungeon )?group!.*");
	private static final Pattern GUILD_OR_PARTY_MESSAGE_PATTERN = Pattern.compile(
		"(?:Party|Guild|Officer|P|G|O) > (?:\\[.*\\] )?([a-zA-Z0-9_]+):? (?:\\[.*\\]: )?");
	private static final Pattern SLAYER_EXP_PATTERN = Pattern.compile(
		"   (Spider|Zombie|Wolf|Enderman|Blaze) Slayer LVL (\\d) - (?:Next LVL in ([\\d,]+) XP!|LVL MAXED OUT!)");

	/** @param message le texte du message, avec ou sans codes de couleur. */
	public static void onChatMessage(String message) {
		String unformatted = Utils.cleanColour(message);
		io.github.moulberry.notenoughupdates.miscfeatures.ItemCooldowns.onChat(unformatted);
		if (unformatted.startsWith("You consumed a Booster Cookie!")) {
			io.github.moulberry.notenoughupdates.miscfeatures.CookieWarning.resetNotification();
		}
		if (io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay != null)
			io.github.moulberry.notenoughupdates.overlays.OverlayManager.powderGrindingOverlay.onMessage(unformatted);
		if (io.github.moulberry.notenoughupdates.overlays.OverlayManager.crystalHollowOverlay != null && (unformatted.startsWith("[NPC] Keeper of ") || unformatted.startsWith("[NPC] Professor Robot: ")
			|| unformatted.startsWith("  ") || unformatted.startsWith("\u2726") || unformatted.equals("  You've earned a Crystal Loot Bundle!")))
			io.github.moulberry.notenoughupdates.overlays.OverlayManager.crystalHollowOverlay.message(unformatted);
		if (io.github.moulberry.notenoughupdates.overlays.OverlayManager.timersOverlay != null)
			io.github.moulberry.notenoughupdates.overlays.OverlayManager.timersOverlay.onChatMessageReceived(message);
		if (io.github.moulberry.notenoughupdates.overlays.OverlayManager.petInfoOverlay != null)
			io.github.moulberry.notenoughupdates.overlays.OverlayManager.petInfoOverlay.onChatReceived(message);
		io.github.moulberry.notenoughupdates.guifeatures.SkyMallDisplay.onChat(unformatted);
		quickMaths(unformatted);
		io.github.moulberry.notenoughupdates.miscfeatures.DwarvenMinesWaypoints.INSTANCE.onChat(unformatted);
		Matcher matcher = SLAYER_EXP_PATTERN.matcher(unformatted);
		if (unformatted.startsWith("You are playing on profile: ")) {
			SBInfo.getInstance().setCurrentProfile(unformatted
				.substring("You are playing on profile: ".length()).split(" ")[0].trim());
		} else if (unformatted.startsWith("Your profile was changed to: ")) {
			SBInfo.getInstance().setCurrentProfile(unformatted
				.substring("Your profile was changed to: ".length()).split(" ")[0].trim());
		} else if (unformatted.equals("  SLAYER QUEST FAILED!")) {
			SlayerOverlay.isSlain = false;
			SlayerOverlay.timeSinceLastBoss = 0;
		} else if (unformatted.equals("  NICE! SLAYER BOSS SLAIN!")) {
			SlayerOverlay.isSlain = true;
		} else if (unformatted.equals("  SLAYER QUEST STARTED!")) {
			SlayerOverlay.isSlain = false;
			if (SlayerOverlay.timeSinceLastBoss != 0) SlayerOverlay.timeSinceLastBoss2 = SlayerOverlay.timeSinceLastBoss;
			SlayerOverlay.timeSinceLastBoss = System.currentTimeMillis();
		} else if (unformatted.startsWith("   RNG Meter")) {
			SlayerOverlay.RNGMeter = unformatted.substring("   RNG Meter - ".length());
		} else if (matcher.matches()) {
			SlayerOverlay.slayerLVL = matcher.group(2);
			SlayerOverlay.slayerXp = SlayerOverlay.slayerLVL.equals("9") ? "maxed" : matcher.group(3);
		} else if (unformatted.startsWith("Sending to server") ||
			unformatted.startsWith("Your Slayer Quest has been cancelled!")) {
			SlayerOverlay.slayerQuest = false;
			SlayerOverlay.unloadOverlayTimer = System.currentTimeMillis();
		}
	}

	// ------------------------------------------------------------------ extras de chat

	/** QUICK MATHS : lance le calcul automatiquement (1 fois sur 5, mode « automatique » du menu Misc). */
	private static void quickMaths(String unformatted) {
		if (!unformatted.startsWith("QUICK MATHS! Solve:") || !NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;
		if (Math.random() < 0.2 && NotEnoughUpdates.INSTANCE.config.misc.calculationMode == 2) {
			calculate(unformatted.substring("QUICK MATHS! Solve: ".length()));
		}
	}

	/** Calcul affiche dans le chat (commande /neucalc). */
	public static void calculate(String calculation) {
		try {
			var result = io.github.moulberry.notenoughupdates.util.Calculator.calculate(
				calculation, io.github.moulberry.notenoughupdates.miscgui.NeuSearchCalculator.PROVIDE_LOWEST_BIN);
			String formatted = io.github.moulberry.notenoughupdates.util.Calculator.getDecimalFormat().format(result);
			Utils.addChatMessage("\u00a7f" + calculation + " \u00a7e= \u00a7a" + formatted);
		} catch (io.github.moulberry.notenoughupdates.util.Calculator.CalculatorException e) {
			int off = Math.max(0, Math.min(e.offset, calculation.length()));
			int end = Math.max(off, Math.min(e.offset + e.length, calculation.length()));
			Utils.addChatMessage("\u00a7cError during calculation: " + e.getMessage() + "\n\u00a7f" + calculation.substring(0, off)
				+ "\u00a74" + calculation.substring(off, end) + "\u00a77" + calculation.substring(end));
		}
	}

	/** Vrai si le message doit etre affiche (filtre de niveau SkyBlock). */
	public static boolean allowMessage(Component message) {
		if (!io.github.moulberry.notenoughupdates.dungeons.DungeonWin.allowMessage(message)) return false;
		int filter = NotEnoughUpdates.INSTANCE.config.misc.filterChatLevel;
		if (filter == 0) return true;
		String unformatted = Utils.cleanColour(message.getString());
		Matcher m = SKY_BLOCK_LEVEL_PATTERN.matcher(unformatted);
		if (m.matches()) {
			try {
				if (Integer.parseInt(m.group(1)) < filter) {
					var player = Minecraft.getInstance().player;
					if (player == null || !unformatted.contains(player.getName().getString())) return false;
				}
			} catch (NumberFormatException ignored) {
			}
		}
		return true;
	}

	/** Modifie le message avant affichage (barre d'action : carburant ; chat : liens vers le profil). */
	public static Component modifyMessage(Component message, boolean overlay) {
		try {
			if (overlay) return processActionBar(message);
			if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return message;
			if (NotEnoughUpdates.INSTANCE.config.misc.streamerMode && message.getString().startsWith("Sending to server")) {
				String legacy = org.neu.unofficial.util.LegacyText.toLegacy(message);
				String filtered = io.github.moulberry.notenoughupdates.miscfeatures.StreamerMode.filterChat(legacy);
				if (!legacy.equals(filtered)) message = org.neu.unofficial.util.LegacyText.toComponent(filtered);
			}
			Component replaced = replaceSocialControlsWithPV(message);
			if (NotEnoughUpdates.INSTANCE.config.misc.dungeonGroupsPV) replaced = dungeonPartyJoinPV(replaced);
			return replaced;
		} catch (Exception e) {
			e.printStackTrace();
			return message;
		}
	}

	private static Component processActionBar(Component message) {
		var loc = SBInfo.getInstance().getLocation();
		if (loc == null) return message;
		if (!loc.startsWith("mining_") && !loc.equals("crystal_hollows")) return message;
		if (!NotEnoughUpdates.INSTANCE.config.mining.drillFuelBar) return message;
		String legacy = org.neu.unofficial.util.LegacyText.toLegacy(message);
		if (!legacy.contains("Drill Fuel")) return message;
		String processed = Utils.trimIgnoreColour(legacy.replaceAll("\u00a72\\S+ Drill Fuel", ""));
		return org.neu.unofficial.util.LegacyText.toComponent(processed);
	}

	private static String clickCommand(Component component) {
		var click = component.getStyle().getClickEvent();
		if (click instanceof net.minecraft.network.chat.ClickEvent.RunCommand rc) {
			String c = rc.command();
			return c.startsWith("/") ? c.substring(1) : c;
		}
		return null;
	}

	private static String socialCommandType(Component component) {
		String c = clickCommand(component);
		if (c == null) return null;
		if (c.startsWith("socialoptions")) return "socialoptions";
		if (c.startsWith("viewprofile")) return "viewprofile";
		return null;
	}

	private static Style clickStyle(String command, String hover) {
		return Style.EMPTY
			.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand(command))
			.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(org.neu.unofficial.util.LegacyText.toComponent(hover)));
	}

	private static Style pvStyle(String username) {
		username = username.replaceAll("[^a-zA-Z0-9_]", "");
		return clickStyle("pv " + username, "\u00a7eClick to open \u00a7b\u00a7l" + username + "\u00a7r\u00a7e's profile in \u00a75\u00a7lNEU's\u00a7r\u00a7e profile viewer.");
	}

	private static Component replaceSocialControlsWithPV(Component message) {
		int option = NotEnoughUpdates.INSTANCE.config.misc.replaceSocialOptions1;
		if (option == 0) return message;
		List<Component> siblings = message.getSiblings();
		if (siblings.size() < 2) return message;

		int targetIndex = siblings.size() - 2;
		Component target = siblings.get(targetIndex);
		String type = socialCommandType(siblings.get(0));
		if (type == null) type = socialCommandType(target);
		if (type == null) return message;
		String targetCommand = clickCommand(target);
		if (targetCommand == null) return message;

		String username;
		if (type.equals("viewprofile")) {
			Matcher m = GUILD_OR_PARTY_MESSAGE_PATTERN.matcher(Utils.cleanColour(siblings.get(0).getString()));
			username = m.matches() ? m.group(1) : "idk_bruh";
		} else {
			username = targetCommand.replaceFirst("^socialoptions\\s*", "");
		}
		username = username.replaceAll("[^a-zA-Z0-9_]", "");

		Style newStyle;
		if (option == 1) {
			newStyle = pvStyle(username);
		} else if (option == 2) {
			newStyle = clickStyle("ah " + username,
				"\u00a7eClick to open \u00a7b\u00a7l" + username + "\u00a7r\u00a7e's /ah page");
		} else {
			return message;
		}

		// Reconstruit le message en remplacant uniquement le style du composant cible (les autres restent intacts).
		MutableComponent out = MutableComponent.create(message.getContents()).withStyle(message.getStyle());
		for (int i = 0; i < siblings.size(); i++) {
			Component sib = siblings.get(i);
			if (i == targetIndex) {
				MutableComponent copy = MutableComponent.create(sib.getContents()).withStyle(sib.getStyle().withClickEvent(newStyle.getClickEvent()).withHoverEvent(newStyle.getHoverEvent()));
				for (Component inner : sib.getSiblings()) copy.append(inner);
				out.append(copy);
			} else {
				out.append(sib);
			}
		}
		return out;
	}

	private static Component dungeonPartyJoinPV(Component message) {
		Matcher matcher = PARTY_FINDER_PATTERN.matcher(Utils.cleanColour(message.getString()));
		if (!matcher.matches()) return message;
		String name = matcher.group(1).trim();
		Style pv = pvStyle(name);
		MutableComponent out = MutableComponent.create(message.getContents())
			.withStyle(message.getStyle().withClickEvent(pv.getClickEvent()).withHoverEvent(pv.getHoverEvent()));
		for (Component sib : message.getSiblings()) out.append(sib);
		return out;
	}
}
