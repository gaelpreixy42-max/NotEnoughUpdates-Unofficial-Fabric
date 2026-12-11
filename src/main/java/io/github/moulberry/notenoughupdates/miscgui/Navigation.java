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

package io.github.moulberry.notenoughupdates.miscgui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.config.KeybindHelper;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.JsonUtils;
import io.github.moulberry.notenoughupdates.util.NotificationHandler;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Suivi de waypoints (touche « waypoint » : menu, Maj : warp le plus proche). */
public class Navigation {
	private List<Teleporter> teleporters = new ArrayList<>();
	private Map<String, String> areaNames = new HashMap<>();
	private Map<String, WarpPoint> warps = new HashMap<>();
	private Map<String, JsonObject> waypoints = new HashMap<>();

	public Map<String, JsonObject> getWaypoints() { return waypoints; }

	public static class WarpPoint {
		public final BlockPos blockPos;
		public final String warpName, modeName;

		public WarpPoint(double x, double y, double z, String warpName, String modeName) {
			this.blockPos = BlockPos.containing(x, y, z);
			this.warpName = warpName;
			this.modeName = modeName;
		}
	}

	public static class Teleporter {
		public final double x, y, z;
		public final String from, to;

		public Teleporter(double x, double y, double z, String from, String to) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.from = from;
			this.to = to;
		}
	}

	private JsonObject currentlyTrackedWaypoint = null;
	private BlockPos position = null;
	private String island = null;
	private String displayName = null;
	private String internalname = null;
	private String warpAgainTo = null;
	private Instant lastWarpAttemptedTime = null;
	private String lastWarpAttempted;
	private Instant warpAgainTiming = null;
	private Teleporter nextTeleporter = null;
	private Object lastLevel = null;
	private String lastMode = null;
	private boolean keyWasDown = false;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(NotEnoughUpdates.INSTANCE.navigation::render);
	}

	public boolean isValidWaypoint(JsonObject object) {
		return object != null && object.has("x") && object.has("y") && object.has("z")
			&& object.has("island") && object.has("displayname") && object.has("internalname");
	}

	public void trackWaypoint(String trackNow) {
		if (trackNow == null) {
			trackWaypoint((JsonObject) null);
			return;
		}
		JsonObject json = waypoints.get(trackNow);
		if (json == null) {
			showError("Could not track waypoint " + trackNow + ". This is likely due to an outdated or broken repository.", true);
			return;
		}
		trackWaypoint(json);
	}

	public void trackWaypoint(JsonObject trackNow) {
		if (trackNow != null && !isValidWaypoint(trackNow)) {
			showError("Could not track waypoint. This is likely due to an outdated or broken repository.", true);
			return;
		}
		if (!NotEnoughUpdates.INSTANCE.config.hidden.hasOpenedWaypointMenu) {
			NotificationHandler.displayNotification(Arrays.asList(
				"You just tracked a waypoint.",
				"Press [N] to open the waypoint menu to untrack it",
				"or to find other waypoints to track.",
				"Press [X] to close this message."), true, false);
		}
		currentlyTrackedWaypoint = trackNow;
		updateData();
	}

	/** Appele apres le chargement du depot. */
	public void onRepositoryReload() {
		JsonObject obj = Constants.getConstant("islands");
		if (obj == null) return;
		List<Teleporter> list = JsonUtils.getJsonArrayOrEmpty(obj, "teleporters", e -> {
			JsonObject t = e.getAsJsonObject();
			return new Teleporter(t.get("x").getAsDouble(), t.get("y").getAsDouble(), t.get("z").getAsDouble(),
				t.get("from").getAsString(), t.get("to").getAsString());
		});
		for (Teleporter t : list) {
			if (t.from.equals(t.to)) showError("Found self referencing teleporter: " + t.from, true);
		}
		this.teleporters = list;
		this.waypoints = NotEnoughUpdates.INSTANCE.manager.getItemInformation().values().stream()
			.filter(this::isValidWaypoint)
			.collect(Collectors.toMap(it -> it.get("internalname").getAsString(), it -> it, (a, b) -> a));
		this.areaNames = obj.has("area_names")
			? JsonUtils.transformJsonObjectToMap(obj.getAsJsonObject("area_names"), JsonElement::getAsString)
			: new HashMap<>();
		this.warps = JsonUtils.getJsonArrayOrEmpty(obj, "island_warps", e -> {
			JsonObject w = e.getAsJsonObject();
			return new WarpPoint(w.get("x").getAsDouble(), w.get("y").getAsDouble(), w.get("z").getAsDouble(),
				w.get("warp").getAsString(), w.get("mode").getAsString());
		}).stream().collect(Collectors.toMap(it -> it.warpName, it -> it, (a, b) -> a));
	}

	public Map<String, WarpPoint> getWarps() { return warps; }

	/** Appele pour chaque message de chat (texte brut). */
	public void onChatMessage(String plain) {
		if (plain.startsWith("You may now fast travel to")) {
			getNonUnlockedWarpScrolls().clear();
			return;
		}
		if (!plain.equals("You haven't unlocked this fast travel destination!")) return;
		Instant lwa = lastWarpAttemptedTime;
		if (lwa == null || Duration.between(lwa, Instant.now()).compareTo(Duration.ofSeconds(1)) > 0) return;
		lastWarpAttemptedTime = null;
		getNonUnlockedWarpScrolls().add(lastWarpAttempted);
		Utils.addChatMessage("\u00a7e[NEU] This warp has been marked as non available.");
		Utils.addChatMessage("\u00a7e[NEU] Try navigating to that same position again to check if you have another warp available on that island.");
		Utils.addChatMessage("\u00a7e[NEU] To reset, type /neuclearwarps");
	}

	public void clearWarps() {
		getNonUnlockedWarpScrolls().clear();
	}

	private Set<String> getNonUnlockedWarpScrolls() {
		NEUConfig.HiddenProfileSpecific p = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		return p == null ? new HashSet<>() : p.nonUnlockedWarpScrolls;
	}

	public WarpPoint getClosestWarp(String mode, Vec3i pos, boolean checkAvailable) {
		double minDistance = -1;
		Set<String> locked = getNonUnlockedWarpScrolls();
		WarpPoint min = null;
		for (WarpPoint w : warps.values()) {
			if (!w.modeName.equals(mode)) continue;
			if (checkAvailable && locked.contains(w.warpName)) continue;
			double d = w.blockPos.distSqr(pos);
			if (d < minDistance || min == null) {
				minDistance = d;
				min = w;
			}
		}
		return min;
	}

	public void useWarpCommand() {
		var player = Minecraft.getInstance().player;
		if (currentlyTrackedWaypoint == null || player == null) return;
		WarpPoint closest = getClosestWarp(island, position, true);
		if (closest == null) {
			showError("Could not find an unlocked warp that could be used.", false);
			return;
		}
		if (!island.equals(SBInfo.getInstance().mode)) {
			warpAgainTiming = Instant.now();
			warpAgainTo = closest.warpName;
		} else if (player.blockPosition().distSqr(position) < closest.blockPos.distSqr(position)) {
			showError("You are already on the same island and nearer than the closest unlocked warp scroll.", false);
			return;
		}
		lastWarpAttemptedTime = Instant.now();
		lastWarpAttempted = closest.warpName;
		player.connection.sendCommand("warp " + closest.warpName);
	}

	public String getNameForAreaMode(String mode) { return areaNames.get(mode); }

	public String getNameForAreaModeOrUnknown(String mode) { return areaNames.getOrDefault(mode, "Unknown"); }

	public void untrackWaypoint() { trackWaypoint((JsonObject) null); }

	public JsonObject getTrackedWaypoint() { return currentlyTrackedWaypoint; }

	public String getIsland() { return island; }

	public String getDisplayName() { return displayName; }

	public BlockPos getPosition() { return position; }

	public String getInternalname() { return internalname; }

	private void updateData() {
		if (currentlyTrackedWaypoint == null) {
			position = null;
			island = null;
			displayName = null;
			nextTeleporter = null;
			internalname = null;
			return;
		}
		position = BlockPos.containing(currentlyTrackedWaypoint.get("x").getAsDouble(),
			currentlyTrackedWaypoint.get("y").getAsDouble(), currentlyTrackedWaypoint.get("z").getAsDouble());
		internalname = currentlyTrackedWaypoint.get("internalname").getAsString();
		island = currentlyTrackedWaypoint.get("island").getAsString();
		displayName = currentlyTrackedWaypoint.get("displayname").getAsString();
		recalculateNextTeleporter(SBInfo.getInstance().mode);
	}

	public Teleporter recalculateNextTeleporter(String from) {
		String to = island;
		if (from == null || to == null) return null;
		List<Teleporter> path = findNextTeleporter0(from, to, new HashSet<>());
		this.nextTeleporter = path == null || path.isEmpty() ? null : path.get(0);
		return this.nextTeleporter;
	}

	private List<Teleporter> findNextTeleporter0(String from, String to, Set<String> visited) {
		if (from.equals(to)) return new ArrayList<>();
		if (visited.contains(from)) return null;
		visited.add(from);
		int minLen = 0;
		List<Teleporter> minPath = null;
		for (Teleporter t : teleporters) {
			if (!t.from.equals(from)) continue;
			List<Teleporter> next = findNextTeleporter0(t.to, to, visited);
			if (next == null) continue;
			if (minPath == null || next.size() < minLen) {
				minLen = next.size();
				next.add(0, t);
				minPath = next;
			}
		}
		visited.remove(from);
		return minPath;
	}

	private void showError(String message, boolean log) {
		if (Minecraft.getInstance().player != null) Utils.addChatMessage("\u00a74[NEU-Waypoint] " + message);
		if (log) new RuntimeException("[NEU-Waypoint] " + message).printStackTrace();
	}

	/** Appele a chaque tick client (fin). */
	public void tick() {
		var mc = Minecraft.getInstance();
		var player = mc.player;
		if (player == null || mc.level == null) return;
		var cfg = NotEnoughUpdates.INSTANCE.config;

		// Changement de monde : second /warp automatique (comme l'original) et reinitialisation
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			if (cfg.misc.warpTwice && warpAgainTo != null && warpAgainTiming != null
				&& warpAgainTiming.plusSeconds(1).isAfter(Instant.now())) {
				warpAgainTiming = null;
				String saved = warpAgainTo;
				warpAgainTo = null;
				player.connection.sendCommand("warp " + saved);
			}
		}
		String mode = SBInfo.getInstance().mode;
		if (mode != null && !mode.equals(lastMode)) {
			lastMode = mode;
			recalculateNextTeleporter(mode);
		}

		// Touche de waypoint
		int key = cfg.misc.keybindWaypoint;
		if (key > 0 && mc.gui.screen() == null) {
			boolean down = KeybindHelper.isKeyPressed(key);
			if (down && !keyWasDown) {
				if (Utils.isShiftKeyDown()) {
					if (currentlyTrackedWaypoint != null) useWarpCommand();
				} else {
					NotEnoughUpdates.INSTANCE.openGui(new GuiNavigation());
				}
			}
			keyWasDown = down;
		} else {
			keyWasDown = false;
		}

		if (currentlyTrackedWaypoint != null && cfg.misc.untrackCloseWaypoints && island.equals(mode)
			&& player.blockPosition().distSqr(position) < 16) {
			untrackWaypoint();
		}
	}

	private static void waypoint(List<String> lines, BlockPos pos) {
		var mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 eye = mc.player.getEyePosition();
		Vec3 centre = Vec3.atCenterOf(pos);
		double dist = centre.distanceTo(eye);
		Gizmos.cuboid(new AABB(pos), GizmoStyle.stroke(0xFFFFFFFF, 2f)).setAlwaysOnTop();
		float scale = (float) (0.4 * Math.max(1, dist / 10));
		double y = pos.getY() + 1.6 + 0.3 * Math.max(1, dist / 10);
		for (int i = 0; i < lines.size(); i++) {
			Gizmos.billboardText(lines.get(i), new Vec3(centre.x, y + (lines.size() - 1 - i) * 0.3 * scale * 2.5, centre.z),
				TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale)).setAlwaysOnTop();
		}
		Gizmos.billboardText("\u00a7e" + Math.round(dist) + "m", new Vec3(centre.x, y - 0.4 * scale * 2.5, centre.z),
			TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale)).setAlwaysOnTop();
	}

	private void render(LevelRenderContext context) {
		if (currentlyTrackedWaypoint == null) return;
		if (island.equals(SBInfo.getInstance().mode)) {
			waypoint(List.of(displayName), position);
		} else if (nextTeleporter != null) {
			waypoint(Arrays.asList("Teleporter to " + getNameForAreaModeOrUnknown(nextTeleporter.to), "(towards " + displayName + "\u00a7r)"),
				BlockPos.containing(nextTeleporter.x, nextTeleporter.y, nextTeleporter.z));
		}
	}
}
