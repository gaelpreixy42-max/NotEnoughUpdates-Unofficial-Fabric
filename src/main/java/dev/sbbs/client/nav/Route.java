// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import dev.sbbs.client.ConfigManager;
import dev.sbbs.data.SafariGraph;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The one way this mod draws "walk this way": the shortest way along the Safari's paths,
 * as a smooth thick line starting just in front of the player.
 *
 * <p>The look follows SkyHanni's navigation; the code is our own.
 */
public final class Route {

	/** How many nearby path points are considered as the way onto the network. */
	private static final int ENTRIES = 8;
	/** Closer than this, with nothing between, there is no point following paths. */
	private static final double DIRECT = 10;
	private static final double STEP = 0.6;
	private static final double LIFT = 0.25;

	private Route() {
	}

	/** The line from the player to {@code goal}, or an empty list outside a world. */
	public static List<Vec3> plan(Vec3 goal) {
		return planAll(List.of(goal)).getFirst();
	}

	/** One line per goal, in the same order, from a single search of the network. */
	public static List<List<Vec3>> planAll(List<Vec3> goals) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || goals.isEmpty()) {
			return Collections.nCopies(Math.max(1, goals.size()), List.of());
		}
		Vec3 at = client.player.position();

		// Several ways on, each costing the walk to it: the nearest point is often the
		// wrong end of the path to start from, or on the other side of a wall.
		Map<SafariGraph.Node, Double> entries = new HashMap<>();
		for (SafariGraph.Node node : around(at)) {
			entries.put(node, node.distanceTo(at.x, at.y, at.z));
		}
		SafariGraph.Routes routes = SafariGraph.from(entries);

		List<List<Vec3>> lines = new ArrayList<>(goals.size());
		for (Vec3 goal : goals) {
			List<Vec3> points = new ArrayList<>();
			points.add(at.add(0, LIFT, 0));
			if (at.distanceTo(goal) > DIRECT || Math.abs(goal.y - at.y) > 3 || !clear(at, goal)) {
				SafariGraph.Node exit = null;
				double shortest = Double.MAX_VALUE;
				for (SafariGraph.Node node : around(goal)) {
					double cost = routes.distance().getOrDefault(node.id, Double.MAX_VALUE / 2)
						+ node.distanceTo(goal.x, goal.y, goal.z);
					if (cost < shortest) {
						shortest = cost;
						exit = node;
					}
				}
				if (exit != null) {
					for (SafariGraph.Node node : SafariGraph.path(routes, exit)) points.add(centre(node));
				}
			}
			points.add(goal);
			lines.add(smooth(points));
		}
		return lines;
	}

	public static Vec3 centre(SafariGraph.Node node) {
		return new Vec3(node.x + 0.5, node.y + LIFT, node.z + 0.5);
	}

	/**
	 * The path points near a place that can be reached from it in a straight line, or
	 * simply the nearest one when none can.
	 */
	private static List<SafariGraph.Node> around(Vec3 place) {
		List<SafariGraph.Node> near = SafariGraph.nearest(place.x, place.y, place.z, ENTRIES);
		List<SafariGraph.Node> open = near.stream().filter(n -> clear(place, centre(n))).toList();
		return open.isEmpty() ? near.subList(0, 1) : open;
	}

	/** Whether nothing solid lies between two places, tested at about knee to chest height. */
	private static boolean clear(Vec3 from, Vec3 to) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) return false;
		return client.level.clip(new ClipContext(from.add(0, 1.2, 0), to.add(0, 1.2, 0),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player)).getType() == HitResult.Type.MISS;
	}

	/** Rounds the corners: a Catmull-Rom curve through every point. */
	private static List<Vec3> smooth(List<Vec3> points) {
		List<Vec3> out = new ArrayList<>();
		out.add(points.getFirst());
		for (int i = 0; i + 1 < points.size(); i++) {
			Vec3 a = points.get(Math.max(0, i - 1));
			Vec3 b = points.get(i);
			Vec3 c = points.get(i + 1);
			Vec3 d = points.get(Math.min(points.size() - 1, i + 2));
			int steps = Math.max(1, (int) (b.distanceTo(c) / STEP));
			for (int s = 1; s <= steps; s++) {
				double t = s / (double) steps;
				out.add(new Vec3(spline(a.x, b.x, c.x, d.x, t), spline(a.y, b.y, c.y, d.y, t),
					spline(a.z, b.z, c.z, d.z, t)));
			}
		}
		return out;
	}

	private static double spline(double a, double b, double c, double d, double t) {
		return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t
			+ (3 * b - a - 3 * c + d) * t * t * t);
	}

	/** The first point still ahead of the player, so walked stretches drop off. */
	private static int ahead(List<Vec3> line, Vec3 at) {
		int closest = 0;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < line.size(); i++) {
			double d = line.get(i).distanceToSqr(at);
			if (d < best) {
				best = d;
				closest = i;
			}
		}
		return Math.min(line.size() - 1, closest + 2);
	}

	/** Draws what is left of a line, through walls, starting just ahead of the player. */
	public static void draw(List<Vec3> line, int colour) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || line.isEmpty()) return;
		float width = ConfigManager.get().navigation.routeWidth;
		float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 at = client.player.getPosition(partial);

		int first = ahead(line, at);
		Vec3 next = line.get(first);
		Vec3 towards = next.subtract(at);
		double reach = Math.min(0.9, towards.length());
		Vec3 from = towards.lengthSqr() < 0.01 ? next : at.add(towards.normalize().scale(reach)).add(0, 0.35, 0);
		for (int i = first; i < line.size(); i++) {
			Vec3 to = line.get(i);
			Gizmos.line(from, to, colour, width).setAlwaysOnTop();
			from = to;
		}
	}

	/** Blocks still to walk. */
	public static double length(List<Vec3> line) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || line.isEmpty()) return 0;
		Vec3 at = client.player.position();
		int first = ahead(line, at);
		double total = at.distanceTo(line.get(first));
		for (int i = first; i + 1 < line.size(); i++) total += line.get(i).distanceTo(line.get(i + 1));
		return total;
	}

	/**
	 * Puts places in the order that makes a short round of them from {@code at}: nearest
	 * next, then stretches are reversed for as long as that shortens the whole.
	 */
	public static List<SafariGraph.Node> tour(Vec3 at, List<SafariGraph.Node> places) {
		SafariGraph.Node start = SafariGraph.nearest(at.x, at.y, at.z);
		List<SafariGraph.Node> stops = new ArrayList<>(places);
		Map<Integer, Map<Integer, Double>> distances = new HashMap<>();
		distances.put(start.id, SafariGraph.from(start).distance());
		for (SafariGraph.Node place : stops) {
			distances.computeIfAbsent(place.id, id -> SafariGraph.from(place).distance());
		}

		List<SafariGraph.Node> order = new ArrayList<>();
		order.add(start);
		while (!stops.isEmpty()) {
			Map<Integer, Double> here = distances.get(order.getLast().id);
			SafariGraph.Node next = Collections.min(stops,
				Comparator.comparingDouble(n -> here.getOrDefault(n.id, 1e9)));
			stops.remove(next);
			order.add(next);
		}

		for (int round = 0; round < 30; round++) {
			boolean improved = false;
			for (int i = 1; i < order.size() - 1; i++) {
				for (int j = i + 1; j < order.size(); j++) {
					double change = gap(distances, order, i - 1, j) - gap(distances, order, i - 1, i);
					if (j + 1 < order.size()) {
						change += gap(distances, order, i, j + 1) - gap(distances, order, j, j + 1);
					}
					if (change < -0.01) {
						Collections.reverse(order.subList(i, j + 1));
						improved = true;
					}
				}
			}
			if (!improved) break;
		}
		return new ArrayList<>(order.subList(1, order.size()));
	}

	private static double gap(Map<Integer, Map<Integer, Double>> distances, List<SafariGraph.Node> order,
							  int from, int to) {
		return distances.get(order.get(from).id).getOrDefault(order.get(to).id, 1e9);
	}
}
