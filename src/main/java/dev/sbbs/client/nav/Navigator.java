// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import dev.sbbs.compat.Mc;
import dev.sbbs.client.Chat;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.data.SafariBiome;
import dev.sbbs.data.SafariGraph;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Walks the player round a set of places: a line along the paths to the closest one,
 * then on to the next once they get there.
 */
public final class Navigator {

	/** Getting this close counts as having checked a place. */
	private static final double ARRIVED = 4.5;
	private static final int REPATH_TICKS = 10;

	/** The four biomes' signs, shown from the middle of the Safari. */
	private record Sign(SafariBiome biome, Vec3 at) {
	}

	private static final List<Sign> SIGNS = List.of(
		new Sign(SafariBiome.FOREST, new Vec3(-27.1, 66, 22.8)),
		new Sign(SafariBiome.HAUNTED, new Vec3(-25.5, 66, -23.2)),
		new Sign(SafariBiome.ICY, new Vec3(-73.3, 65, -23.4)),
		new Sign(SafariBiome.CAVERN, new Vec3(-72.6, 65.5, 23.9)));
	private static final Vec3 MIDDLE = new Vec3(-50, 66, 0);

	private static final List<SafariGraph.Node> remaining = new ArrayList<>();
	private static List<Vec3> line = List.of();
	/** Set until the places have been put in order, which needs a player to start from. */
	private static boolean unsorted;
	private static SafariGraph.Node target;
	private static double targetDistance;
	private static String label;
	private static int colour;
	private static int total;
	private static int ticks;

	private Navigator() {
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(Navigator::render);
	}

	public static void start(String what, int argb, List<SafariGraph.Node> places) {
		if (places.isEmpty()) {
			Chat.say("§cNowhere to go for " + what + ".");
			return;
		}
		remaining.clear();
		remaining.addAll(places);
		label = what;
		colour = argb;
		total = places.size();
		unsorted = places.size() > 1;
		target = null;
		line = List.of();
		ticks = 0;
	}

	public static void stop() {
		remaining.clear();
		line = List.of();
		target = null;
		label = null;
	}

	/** Gives up on the current place and heads for the next closest. */
	public static void skip() {
		if (target == null) return;
		remaining.remove(target);
		target = null;
		line = List.of();
		ticks = 0;
		if (remaining.isEmpty()) finish();
	}

	public static boolean active() {
		return label != null;
	}

	/** What is being sought, e.g. {@code Hideyho spots}. */
	public static String label() {
		return label;
	}

	public static int colour() {
		return colour;
	}

	/** {@code 3/19}-style progress, or null for a single destination. */
	public static String progress() {
		return total <= 1 ? null : (total - remaining.size()) + "/" + total;
	}

	/** Walking distance to the current place, in blocks. */
	public static int distance() {
		return (int) Math.round(targetDistance);
	}

	public static void tick() {
		if (label == null) return;
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !SafariLocation.inSafari()) return;

		Vec3 at = client.player.position();
		// Any place walked past counts, whichever one the line was leading to.
		remaining.removeIf(place -> place != target && place.distanceTo(at.x, at.y, at.z) <= ARRIVED);
		if (target != null && target.distanceTo(at.x, at.y, at.z) <= ARRIVED) skip();
		if (label != null && remaining.isEmpty()) finish();
		if (label == null) return;
		if (unsorted) {
			unsorted = false;
			List<SafariGraph.Node> ordered = Route.tour(at, remaining);
			remaining.clear();
			remaining.addAll(ordered);
			target = null;
		}
		if (target != null && ticks++ % REPATH_TICKS != 0) {
			targetDistance = Route.length(line);
			return;
		}
		target = remaining.getFirst();
		line = Route.plan(Route.centre(target));
		targetDistance = Route.length(line);
	}

	private static void finish() {
		Chat.say("§aAll " + label + " checked.");
		stop();
	}

	private static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden() || !SafariLocation.inSafari()) return;
		var nav = ConfigManager.get().navigation;

		Vec3 eye = Mc.camera().position();
		if (nav.biomeSigns && eye.distanceTo(MIDDLE) < 18) {
			for (Sign sign : SIGNS) {
				float size = (float) (0.4 * Math.max(1, sign.at().distanceTo(eye) / 8));
				Gizmos.billboardText("§l" + sign.biome().displayName(), sign.at(),
						TextGizmo.Style.forColorAndCentered(0xFF000000 | sign.biome().colour()).withScale(size))
					.setAlwaysOnTop();
			}
		}

		if (target == null) return;
		if (nav.pathLine) Route.draw(line, colour);

		for (SafariGraph.Node place : remaining) {
			boolean current = place == target;
			AABB box = new AABB(place.x, place.y, place.z, place.x + 1, place.y + 1, place.z + 1);
			int line = current ? colour : (colour & 0xFFFFFF) | 0x60000000;
			Gizmos.cuboid(box, current
					? GizmoStyle.strokeAndFill(line, nav.routeWidth, (colour & 0xFFFFFF) | 0x40000000)
					: GizmoStyle.stroke(line, 1.5f))
				.setAlwaysOnTop();
		}

		Vec3 top = new Vec3(target.x + 0.5, target.y + 1.8, target.z + 0.5);
		float size = (float) (0.4 * Math.max(1, top.distanceTo(eye) / 10));
		Gizmos.billboardText(label + " §7" + distance() + "m", top,
				TextGizmo.Style.forColorAndCentered(colour).withScale(size))
			.setAlwaysOnTop();
	}
}
