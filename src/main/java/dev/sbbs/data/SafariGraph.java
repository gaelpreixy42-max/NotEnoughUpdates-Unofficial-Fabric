// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * The walkable points of the Critter Safari and how they connect.
 *
 * <p>The data is {@code constants/island_graphs/SAFARI.json} from SkyHanni-REPO
 * (MIT, Copyright (c) 2022 hannibal2), shipped unchanged beside its licence.
 */
public final class SafariGraph {

	public static final class Node {
		public final int id;
		public final double x;
		public final double y;
		public final double z;
		public final String name;
		public final Set<String> tags = new LinkedHashSet<>();
		private final Map<Integer, Double> neighbours = new HashMap<>();

		private Node(int id, double x, double y, double z, String name) {
			this.id = id;
			this.x = x;
			this.y = y;
			this.z = z;
			this.name = name;
		}

		/** The points this one connects to. */
		public Set<Integer> neighbourIds() {
			return neighbours.keySet();
		}

		public double distanceTo(double px, double py, double pz) {
			double dx = x + 0.5 - px;
			double dy = y - py;
			double dz = z + 0.5 - pz;
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
	}

	/** Shortest paths from one node: how far every other is, and the way there. */
	public record Routes(Map<Integer, Double> distance, Map<Integer, Integer> previous) {
	}

	private static Map<Integer, Node> nodes;

	private SafariGraph() {
	}

	private static Map<Integer, Node> nodes() {
		if (nodes != null) return nodes;
		try (InputStream in = SafariGraph.class.getResourceAsStream("/assets/sbbs/safari_graph.json")) {
			if (in == null) throw new IOException("safari_graph.json is missing from the jar");
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
				.getAsJsonObject();
			Map<Integer, Node> read = new HashMap<>();
			for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
				JsonObject json = entry.getValue().getAsJsonObject();
				String[] at = json.get("Position").getAsString().split(":");
				Node node = new Node(Integer.parseInt(entry.getKey()), Double.parseDouble(at[0]),
					Double.parseDouble(at[1]), Double.parseDouble(at[2]),
					json.has("Name") ? json.get("Name").getAsString() : "");
				if (json.has("Tags")) {
					json.getAsJsonArray("Tags").forEach(tag -> node.tags.add(tag.getAsString()));
				}
				json.getAsJsonObject("Neighbours").entrySet().forEach(next ->
					node.neighbours.put(Integer.parseInt(next.getKey()), next.getValue().getAsDouble()));
				read.put(node.id, node);
			}
			nodes = read;
		} catch (IOException failed) {
			throw new UncheckedIOException(failed);
		}
		return nodes;
	}

	/** Every point, for drawing the map. */
	public static java.util.Collection<Node> all() {
		return nodes().values();
	}

	public static Node get(int id) {
		return nodes().get(id);
	}

	public static List<Node> tagged(String tag) {
		return nodes().values().stream().filter(n -> n.tags.contains(tag))
			.sorted((a, b) -> Integer.compare(a.id, b.id)).toList();
	}

	public static List<Node> named(String name) {
		return nodes().values().stream().filter(n -> n.name.equalsIgnoreCase(name))
			.sorted((a, b) -> Integer.compare(a.id, b.id)).toList();
	}

	public static Node nearest(double x, double y, double z) {
		Node best = null;
		double distance = Double.MAX_VALUE;
		for (Node node : nodes().values()) {
			double d = node.distanceTo(x, y, z);
			if (d < distance) {
				distance = d;
				best = node;
			}
		}
		return best;
	}

	/** The {@code count} points closest to a place, closest first. */
	public static List<Node> nearest(double x, double y, double z, int count) {
		return nodes().values().stream()
			.sorted((a, b) -> Double.compare(a.distanceTo(x, y, z), b.distanceTo(x, y, z)))
			.limit(count).toList();
	}

	public static Routes from(Node start) {
		return from(Map.of(start, 0.0));
	}

	/** Dijkstra over the whole graph, which is small enough to redo twice a second. */
	/** The same search from several places at once, each with what it costs to get to it. */
	public static Routes from(Map<Node, Double> starts) {
		Map<Integer, Double> distance = new HashMap<>();
		Map<Integer, Integer> previous = new HashMap<>();
		record Step(int id, double cost) {
		}
		PriorityQueue<Step> queue = new PriorityQueue<>((a, b) -> Double.compare(a.cost(), b.cost()));
		starts.forEach((node, cost) -> {
			distance.put(node.id, cost);
			queue.add(new Step(node.id, cost));
		});
		while (!queue.isEmpty()) {
			Step step = queue.poll();
			if (step.cost() > distance.get(step.id())) continue;
			for (Map.Entry<Integer, Double> next : nodes().get(step.id()).neighbours.entrySet()) {
				if (!nodes().containsKey(next.getKey())) continue;
				double cost = step.cost() + next.getValue();
				if (cost < distance.getOrDefault(next.getKey(), Double.MAX_VALUE)) {
					distance.put(next.getKey(), cost);
					previous.put(next.getKey(), step.id());
					queue.add(new Step(next.getKey(), cost));
				}
			}
		}
		return new Routes(distance, previous);
	}

	/** The nodes to walk through, from the start of {@code routes} to {@code target}. */
	public static List<Node> path(Routes routes, Node target) {
		List<Node> path = new ArrayList<>();
		for (Integer id = target.id; id != null; id = routes.previous().get(id)) {
			path.add(nodes().get(id));
		}
		return path.reversed();
	}
}
