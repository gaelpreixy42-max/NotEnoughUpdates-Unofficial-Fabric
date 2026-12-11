// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import dev.sbbs.compat.Mc;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.CritterEntities;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.data.Critter;
import dev.sbbs.session.SafariSession;
import dev.sbbs.session.SessionManager;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Points at the closest critter you have seen.
 *
 * <p>A critter is only picked up while it is on screen with nothing in the way. Once it
 * goes out of sight the mark stays where it was last seen for a few seconds and does not
 * follow it, so this never tells you where something behind a wall is.
 */
public final class MobTracker {

	private static final long MEMORY_MILLIS = 8_000;

	/** A critter as it was the last time it was in sight. */
	private static final class Seen {
		private Critter critter;
		private boolean sparkling;
		private Entity label;
		private AABB box;
		private long at;
		private boolean now;
	}

	/** The one being pointed at. */
	public record Target(String name, int colour, AABB box, boolean inSight) {
	}

	private static final Map<Integer, Seen> seen = new HashMap<>();
	private static Target target;
	private static List<Vec3> line = List.of();
	private static int ticks;

	private MobTracker() {
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(MobTracker::render);
	}

	/** The critter being pointed at, or null. */
	public static Target target() {
		return target;
	}

	public static void reset() {
		seen.clear();
		target = null;
		line = List.of();
	}

	/** Whether a line to a critter is currently wanted, which other lines make way for. */
	public static boolean leading() {
		return target != null && ConfigManager.get().navigation.trackerLine;
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		var nav = ConfigManager.get().navigation;
		if (!nav.mobTracker || client.player == null || !SafariLocation.inSafari()) {
			reset();
			return;
		}

		long now = System.currentTimeMillis();
		seen.values().forEach(s -> s.now = false);
		for (CritterEntities.Sighting sighting : CritterEntities.all()) {
			if (sighting.label().isRemoved()) continue;
			int id = sighting.label().getId();
			// Newly picked up only when on screen; kept up while the line stays clear.
			if (!(sighting.visible() || sighting.unobstructed() && seen.containsKey(id))) continue;
			Seen entry = seen.computeIfAbsent(id, k -> new Seen());
			entry.critter = sighting.critter();
			entry.sparkling = sighting.sparkling();
			entry.label = sighting.label();
			entry.box = sighting.body().getBoundingBox();
			entry.at = now;
			entry.now = true;
		}
		// Gone means caught or fled, so there is nothing left to walk to.
		seen.values().removeIf(s -> now - s.at > MEMORY_MILLIS || s.label.isRemoved());

		SafariSession session = SessionManager.current();
		Vec3 eye = client.player.getEyePosition();
		Seen best = null;
		int bestRank = 0;
		double bestDistance = 0;
		for (Seen entry : seen.values()) {
			boolean needed = session == null || !session.isComplete(entry.critter);
			if (nav.trackOnlyNeeded && !needed && !entry.sparkling) continue;
			// Sparkling first, then what is still needed, then whatever is closest.
			int rank = entry.sparkling ? 2 : needed ? 1 : 0;
			double distance = entry.box.getCenter().distanceToSqr(eye);
			if (best == null || rank > bestRank || rank == bestRank && distance < bestDistance) {
				best = entry;
				bestRank = rank;
				bestDistance = distance;
			}
		}
		target = best == null ? null : new Target(
			(best.sparkling ? "✦ " : "") + best.critter.name(),
			best.sparkling ? 0xFFFFD700 : 0xFF000000 | best.critter.rarity().colour(),
			best.box, best.now);

		if (target == null || !nav.trackerLine || Navigator.active() || Objectives.routing()) {
			line = List.of();
		} else if (line.isEmpty() || ticks++ % 5 == 0) {
			Vec3 centre = target.box().getCenter();
			line = Route.plan(new Vec3(centre.x, target.box().minY + 0.25, centre.z));
		}
	}

	private static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		Target shown = target;
		if (shown == null || client.player == null || Mc.hudHidden()) return;

		Camera camera = Mc.camera();
		Vec3 eye = camera.position();
		Vec3 centre = shown.box().getCenter();
		float width = ConfigManager.get().navigation.routeWidth * 0.5f;

		if (ConfigManager.get().navigation.trackerLine && !Navigator.active() && !Objectives.routing()) {
			Route.draw(line, shown.colour());
		}
		// Drawn through the terrain only so it does not flicker; it never follows a
		// critter that has gone out of sight.
		Gizmos.cuboid(shown.box().inflate(0.1), GizmoStyle.stroke(shown.colour(), width))
			.setAlwaysOnTop();

		double distance = centre.distanceTo(eye);
		float size = (float) (0.4 * Math.max(1, distance / 10));
		String text = shown.name() + " §7" + Math.round(distance) + "m" + (shown.inSight() ? "" : " (last seen)");
		Gizmos.billboardText(text, new Vec3(centre.x, shown.box().maxY + 0.6 * Math.max(1, distance / 10), centre.z),
				TextGizmo.Style.forColorAndCentered(shown.colour()).withScale(size))
			.setAlwaysOnTop();
	}
}
