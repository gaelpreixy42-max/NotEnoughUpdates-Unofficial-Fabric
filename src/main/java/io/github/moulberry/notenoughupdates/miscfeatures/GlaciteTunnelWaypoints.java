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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.options.separatesections.Mining;
import io.github.moulberry.notenoughupdates.overlays.MiningOverlay;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Points de repere des mines de gemmes dans les Tunnels de glacite (selon tes commissions en cours). */
public class GlaciteTunnelWaypoints {
	public static final GlaciteTunnelWaypoints INSTANCE = new GlaciteTunnelWaypoints();

	private final Set<String> glaciteTunnelLocations = Set.of(
		"Glacite Tunnels",
		"Great Glacite Lake",
		"Dwarven Base Camp",
		"Inside the Wall",
		"Fossil Research Center"
	);

	public Set<String> getGlaciteTunnelLocations() {
		return glaciteTunnelLocations;
	}

	private static class Waypoints {
		String title;
		List<Vec3> waypoints = new ArrayList<>();
	}

	private Map<String, Waypoints> waypointsForQuest = new LinkedHashMap<>();

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(INSTANCE::render);
	}

	/** A appeler apres chaque rechargement du depot. */
	public void onRepoReload(File repoRoot) {
		Map<String, Waypoints> loaded = new LinkedHashMap<>();
		File file = new File(repoRoot, "constants/glacite_tunnel_waypoints.json");
		if (file.exists()) {
			try (var reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
				JsonObject root = NotEnoughUpdates.INSTANCE.getGson().fromJson(reader, JsonObject.class);
				for (Map.Entry<String, JsonElement> e : root.entrySet()) {
					JsonObject o = e.getValue().getAsJsonObject();
					Waypoints w = new Waypoints();
					w.title = o.get("title").getAsString();
					for (JsonElement p : o.getAsJsonArray("waypoints")) {
						String[] s = p.getAsString().split(":");
						w.waypoints.add(new Vec3(Integer.parseInt(s[0].trim()), Integer.parseInt(s[1].trim()),
							Integer.parseInt(s[2].trim())));
					}
					loaded.put(e.getKey(), w);
				}
			} catch (Exception ex) {
				NotEnoughUpdates.LOGGER.warn("[NEU] glacite_tunnel_waypoints.json illisible", ex);
			}
		}
		waypointsForQuest = loaded;
	}

	private static int colourOf(String title) {
		if (title.length() >= 2 && title.charAt(0) == '\u00a7') {
			return switch (Character.toLowerCase(title.charAt(1))) {
				case '1' -> 0xFF0000AA;
				case '2' -> 0xFF00AA00;
				case '3' -> 0xFF00AAAA;
				case '4' -> 0xFFAA0000;
				case '5' -> 0xFFAA00AA;
				case '6' -> 0xFFFFAA00;
				case '7' -> 0xFFAAAAAA;
				case '9' -> 0xFF5555FF;
				case 'a' -> 0xFF55FF55;
				case 'b' -> 0xFF55FFFF;
				case 'c' -> 0xFFFF5555;
				case 'd' -> 0xFFFF55FF;
				case 'e' -> 0xFFFFFF55;
				default -> 0xFFFFFFFF;
			};
		}
		return 0xFFFFFFFF;
	}

	private static String stripColour(String s) {
		return s.replaceAll("\u00a7.", "");
	}

	private void render(LevelRenderContext context) {
		Mining config = NotEnoughUpdates.INSTANCE.config.mining;
		if (config.tunnelWaypoints.get() == Mining.GlaciteTunnelWaypointBehaviour.NONE) return;
		String loc = SBInfo.getInstance().getScoreboardLocation();
		if (loc == null || !glaciteTunnelLocations.contains(loc)) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;

		List<String> wanted = config.alwaysShowTunnelWaypoints
			? new ArrayList<>(waypointsForQuest.keySet())
			: MiningOverlay.commissionProgress.entrySet().stream().filter(e -> e.getValue() < 1)
				.map(Map.Entry::getKey).collect(Collectors.toList());
		Vec3 eye = mc.player.getEyePosition();
		for (String entry : wanted) {
			Waypoints w = waypointsForQuest.get(entry);
			if (w == null) continue;
			List<Vec3> list = w.waypoints;
			if (config.tunnelWaypoints.get() == Mining.GlaciteTunnelWaypointBehaviour.SHOW_NEAREST) {
				Vec3 best = null;
				for (Vec3 v : list) if (best == null || v.distanceToSqr(eye) < best.distanceToSqr(eye)) best = v;
				list = best == null ? List.of() : List.of(best);
			}
			int colour = colourOf(w.title);
			for (Vec3 pos : list) {
				Vec3 centre = pos.add(0.5, 0.5, 0.5);
				double dist = centre.distanceTo(eye);
				Gizmos.cuboid(new AABB(pos.x, pos.y, pos.z, pos.x + 1, pos.y + 1, pos.z + 1), GizmoStyle.stroke(colour, 2f))
					.setAlwaysOnTop();
				float scale = (float) (0.4 * Math.max(1, dist / 10));
				Gizmos.billboardText(stripColour(w.title) + " " + Math.round(dist) + "m",
					new Vec3(centre.x, pos.y + 1.6 + 0.3 * Math.max(1, dist / 10), centre.z),
					TextGizmo.Style.forColorAndCentered(colour).withScale(scale)).setAlwaysOnTop();
			}
		}
	}
}
