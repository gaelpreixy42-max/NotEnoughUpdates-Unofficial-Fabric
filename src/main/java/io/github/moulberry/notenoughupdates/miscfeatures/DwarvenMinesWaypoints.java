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

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.options.separatesections.Mining;
import io.github.moulberry.notenoughupdates.overlays.MiningOverlay;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port de DwarvenMinesWaypoints : points de repere des Dwarven Mines (lieux de commissions, emissaires,
 * Powder Ghast, Fallen Star). Dessines avec les gizmos du jeu. Masque aussi le nom des emissaires
 * lointains (EmissaryNameMixin).
 */
public class DwarvenMinesWaypoints {
	public static final DwarvenMinesWaypoints INSTANCE = new DwarvenMinesWaypoints();

	private static final Map<String, Vec3> WAYPOINTS = new LinkedHashMap<>();

	static {
		put("Dwarven Village", -37, 199, -122);
		put("Miner's Guild", -74, 220, -122);
		put("Fetchur", 85, 223, -120);
		put("Palace Bridge", 129, 186, 8);
		put("Royal Palace", 129, 194, 194);
		put("Puzzler", 181, 195, 135);
		put("Grand Library", 183, 195, 181);
		put("Barracks of Heroes", 93, 195, 181);
		put("Royal Mines", 178, 149, 71);
		put("Cliffside Veins", 40, 136, 17);
		put("Forge Basin", 0, 169, -2);
		put("The Forge", 0, 148, -69);
		put("Rampart's Quarry", -106, 147, 2);
		put("Far Reserve", -160, 148, 17);
		put("Upper Mines", -123, 170, -71);
		put("Goblin Burrows", -138, 143, 141);
		put("Great Ice Wall", 0, 127, 160);
		put("Aristocrat Passage", 129, 150, 137);
		put("Hanging Court", 91, 186, 129);
		put("Divan's Gateway", 0, 127, 87);
		put("Lava Springs", 57, 196, -15);
		put("The Mist", 0, 75, 82);
	}

	private static void put(String n, double x, double y, double z) {
		WAYPOINTS.put(n, new Vec3(x, y, z));
	}

	private enum Emissary {
		KING("King", 0, new Vec3(129, 196, 196)),
		CEANNA("Emissary Ceanna", 1, new Vec3(42, 134, 22)),
		CARLTON("Emissary Carlton", 1, new Vec3(-73, 153, -11)),
		WILSON("Emissary Wilson", 2, new Vec3(171, 150, 31)),
		LILITH("Emissary Lilith", 2, new Vec3(58, 198, -8)),
		FRAISER("Emissary Frasier", 3, new Vec3(-132, 174, -50)),
		ELIZA("Emissary Eliza", 3, new Vec3(-37, 200, -131));

		final String name;
		final int minMilestone;
		final Vec3 loc;

		Emissary(String name, int minMilestone, Vec3 loc) {
			this.name = name;
			this.minMilestone = minMilestone;
			this.loc = loc;
		}
	}

	private static final Pattern GHAST = Pattern.compile("Find the Powder Ghast near the (.+)!");
	private static final Pattern STAR = Pattern.compile("Fallen Star has crashed at (.+)!");

	private long dynamicMillis = 0;
	private String dynamicLocation = null;
	private String dynamicName = null;

	/** Emissaires dont le point de repere est affiche a cette image : leur nom en jeu est masque. */
	private final java.util.Set<Emissary> shown = java.util.EnumSet.noneOf(Emissary.class);

	/** Nom ou « CLICK » d'un emissaire remplace par son point de repere ? Comme l'original, avec « toujours » ou une commission finie. */
	public boolean hidesName(net.minecraft.world.entity.Entity stand) {
		if (shown.isEmpty()) return false;
		String name = Utils.cleanColour(stand.getName().getString());
		for (Emissary e : shown) {
			if (!name.equals(e.name) && !name.equals("CLICK")) continue;
			double dX = e.loc.x + 0.5 - stand.getX(), dZ = e.loc.z + 0.5 - stand.getZ();
			if (dX * dX + dZ * dZ < 3 * 3 && Math.abs(e.loc.y - stand.getY()) < 5) return true;
		}
		return false;
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(INSTANCE::render);
	}

	private Mining config() {
		return NotEnoughUpdates.INSTANCE.config.mining;
	}

	public void onChat(String unformatted) {
		Matcher g = GHAST.matcher(unformatted);
		if (g.find() && config().powderGhastWaypoint) {
			dynamicLocation = g.group(1).trim();
			dynamicName = "\u00a76Powder Ghast";
			dynamicMillis = System.currentTimeMillis();
			return;
		}
		Matcher s = STAR.matcher(unformatted);
		if (s.find() && config().fallenStarWaypoint) {
			dynamicLocation = s.group(1).trim();
			dynamicName = "\u00a75Fallen Star";
			dynamicMillis = System.currentTimeMillis();
		}
	}

	/** Lit le palier de jalons de commissions quand le menu « Commissions » est ouvert. */
	public void onTick() {
		String loc = SBInfo.getInstance().getLocation();
		if (loc == null || !loc.equals("mining_3")) return;
		NEUConfig.HiddenProfileSpecific hidden = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (hidden == null) return;
		if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
		String title = Utils.getOpenChestName();
		if (title == null || !title.contains("Commissions")) return;
		for (var slot : screen.getMenu().slots) {
			if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
			ItemStack stack = slot.getItem();
			if (stack.isEmpty() || !stack.getHoverName().getString().equals("Commission Milestones")) continue;
			hidden.commissionMilestone = 5;
			ItemLore lore = stack.get(DataComponents.LORE);
			if (lore == null) return;
			for (var line : lore.lines()) {
				switch (Utils.cleanColour(line.getString())) {
					case "Tier I Rewards:" -> hidden.commissionMilestone = 0;
					case "Tier II Rewards:" -> hidden.commissionMilestone = 1;
					case "Tier III Rewards:" -> hidden.commissionMilestone = 2;
					case "Tier IV Rewards:" -> hidden.commissionMilestone = 3;
					case "Tier V Rewards:" -> hidden.commissionMilestone = 4;
					default -> {
					}
				}
			}
			return;
		}
	}

	/** Point de repere : boite autour du bloc + nom flottant et distance, visibles a travers le decor. */
	private static void waypoint(String name, Vec3 pos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 eye = mc.player.getEyePosition();
		Vec3 centre = pos.add(0.5, 0.5, 0.5);
		double dist = centre.distanceTo(eye);
		Gizmos.cuboid(new AABB(pos.x, pos.y, pos.z, pos.x + 1, pos.y + 1, pos.z + 1), GizmoStyle.stroke(0xFFFFFFFF, 2f))
			.setAlwaysOnTop();
		float scale = (float) (0.4 * Math.max(1, dist / 10));
		String label = name + " \u00a7e" + Math.round(dist) + "m";
		Gizmos.billboardText(label, new Vec3(centre.x, pos.y + 1.6 + 0.3 * Math.max(1, dist / 10), centre.z),
			TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale)).setAlwaysOnTop();
	}

	private void render(LevelRenderContext context) {
		shown.clear();
		String sb = SBInfo.getInstance().getLocation();
		if (sb == null || !sb.equals("mining_3")) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Mining config = config();

		if (dynamicLocation != null && dynamicName != null && System.currentTimeMillis() - dynamicMillis < 30 * 1000) {
			Vec3 v = WAYPOINTS.get(dynamicLocation);
			if (v != null) waypoint(dynamicName, v.add(0, 15, 0));
		}

		String skyblockLocation = SBInfo.getInstance().getScoreboardLocation();
		skyblockLocation = skyblockLocation == null ? "" : skyblockLocation.toLowerCase(Locale.ROOT);
		int locWaypoint = config.locWaypoints;
		if (locWaypoint >= 1) {
			for (Map.Entry<String, Vec3> entry : WAYPOINTS.entrySet()) {
				if (locWaypoint >= 2) {
					waypoint("\u00a7b" + entry.getKey(), entry.getValue());
				} else {
					String commissionLocation = entry.getKey().toLowerCase(Locale.ROOT);
					for (String commissionName : MiningOverlay.commissionProgress.keySet()) {
						if (config.hideWaypointIfAtLocation && commissionLocation.replace("'", "").equals(skyblockLocation)) continue;
						if (commissionName.toLowerCase(Locale.ROOT).contains(commissionLocation)) {
							waypoint((commissionName.contains("Titanium") ? "\u00a7f" : "\u00a7b") + entry.getKey(), entry.getValue());
						}
					}
				}
			}
		}

		boolean commissionFinished = config.emissaryWaypoints >= 2;
		if (config.emissaryWaypoints == 0) return;
		String sideBar = SBInfo.getInstance().getScoreboardLocation();
		if (GlaciteTunnelWaypoints.INSTANCE.getGlaciteTunnelLocations().contains(sideBar) && config.hideEmissaryWaypointInTunnels) return;
		if (!commissionFinished) {
			for (float f : MiningOverlay.commissionProgress.values()) {
				if (f >= 1) {
					commissionFinished = true;
					break;
				}
			}
		}
		if (!commissionFinished) return;
		NEUConfig.HiddenProfileSpecific hidden = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (hidden == null) return;
		for (Emissary e : Emissary.values()) {
			if (hidden.commissionMilestone < e.minMilestone) continue;
			double dX = e.loc.x + 0.5 - mc.player.getX();
			double dY = e.loc.y + 0.188 - mc.player.getY();
			double dZ = e.loc.z + 0.5 - mc.player.getZ();
			if (dX * dX + dY * dY + dZ * dZ >= 12 * 12) {
				waypoint("\u00a76" + e.name, e.loc.add(0, 2, 0));
				shown.add(e);
			}
		}
	}
}
