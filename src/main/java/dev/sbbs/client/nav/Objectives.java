// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.sbbs.client.Chat;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.CritterEntities;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.compat.Mc;
import dev.sbbs.data.Critter;
import dev.sbbs.data.Critters;
import dev.sbbs.data.SafariBiome;
import dev.sbbs.data.SafariGraph;
import dev.sbbs.session.RunHistory;
import dev.sbbs.session.RunRecord;
import dev.sbbs.session.SafariSession;
import dev.sbbs.session.SessionManager;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One thing to do at a time in the biome you are standing in: "Foxtrot 2/7", with a way
 * to the next one. Off unless turned on.
 *
 * <p>Species are taken in a set order, and a finished one makes way for the next at once.
 * Once everything left has been skipped, the skipped ones come round again. Few spawn a fixed number per run, so
 * for the others the target is what a run usually gives: the middle count of your own
 * saved runs, or of a sample of runs until you have some. {@link #skip} moves past one.
 *
 * <p>The way leads, in order of preference, to one of the species you have in sight, to the
 * place the species is known to live where there is one, to a
 * place where you have seen it before, to a place the path data names for it, and
 * otherwise round the biome to look. Nothing here uses a critter you have not seen.
 */
public final class Objectives {

	/** What the species with no fixed number usually give, from 46 recorded runs. */
	private static final Map<String, Integer> USUAL = Map.ofEntries(
		Map.entry("Foxtrot", 7), Map.entry("Bluebird", 6), Map.entry("Honeybug", 3),
		Map.entry("Treefrog", 3), Map.entry("Woodchucker", 3), Map.entry("Fluffling", 2),
		Map.entry("Hideonfloor", 2), Map.entry("Parakeet", 2), Map.entry("Cavernfish", 6),
		Map.entry("Flitter", 7), Map.entry("Shyworm", 4), Map.entry("Driftling", 3),
		Map.entry("Chuckwalla", 3), Map.entry("Rockmite", 2), Map.entry("Scrappy", 2),
		Map.entry("Snoozle", 2), Map.entry("Strongarm", 6), Map.entry("Tepid", 7),
		Map.entry("Polaris", 3), Map.entry("Shuddersquid", 4), Map.entry("Billygoat", 2),
		Map.entry("Mantis Shrimp", 4), Map.entry("Nozzlenose", 3), Map.entry("Areita", 5),
		Map.entry("Bloodbat", 4), Map.entry("Duplico", 2), Map.entry("Litterbug", 4),
		Map.entry("Solsnatcher", 4), Map.entry("Gimmiegold", 4), Map.entry("Hideonwall", 2));

	/** The order the species of each biome are taken in. */
	private static final List<String> FOREST_ORDER = List.of("Foxtrot", "Fluffling", "Honeybug",
		"Hideonfloor", "Parakeet", "Woodchucker", "Treefrog", "Bluebird", "Macaw");
	private static final List<String> HAUNTED_ORDER = List.of("Solsnatcher", "Bloodbat", "Doomspiral",
		"Litterbug", "Duplico", "Hideonwall", "Gazer", "Areita", "Gimmiegold", "Hideyho");
	private static final List<String> ICY_ORDER = List.of("Tepid", "Nozzlenose", "Mantis Shrimp",
		"Polaris", "Troodon", "Strongarm", "Shuddersquid", "Billygoat", "Wumpa");
	private static final List<String> CAVERN_ORDER = List.of("Cavernfish", "Flitter", "Shyworm",
		"Chuckwalla", "Snoozle", "Rockmite", "Gemzie", "Driftling", "Scrappy");

	private static final Vec3 BIRDS = new Vec3(-1.5, 90, 44.5);
	/** Species that live in one known place, which is where the way leads until one is in sight. */
	private static final Map<String, Vec3> HOMES = Map.of(
		"Cavernfish", new Vec3(-76, 66, 88),
		"Bluebird", BIRDS,
		"Parakeet", BIRDS,
		"Macaw", BIRDS);
	/** This close to a home, you are there: no line is needed. */
	private static final double AT_HOME = 8;

	/** Runs with fewer catches than this were cut short and would drag the targets down. */
	private static final int FULL_RUN = 60;
	private static final int ENOUGH_RUNS = 10;

	private static final long MEMORY_MILLIS = 8_000;
	private static final double CHECKED = 5;
	/** Sightings closer than this to a known spot are the same spot. */
	private static final double SAME_SPOT = 6;
	private static final int SPOTS_PER_SPECIES = 40;
	private static final int REPATH_TICKS = 10;

	/** Species name -> places you have seen it, kept between runs. */
	private static Map<String, List<double[]>> spots = new HashMap<>();
	private static Path file;
	private static boolean unsaved;
	private static long savedAt;

	private static SafariSession run;
	private static final Set<Critter> skipped = new HashSet<>();
	private static final Set<Critter> announced = new HashSet<>();
	/** Places already walked to for the current species. */
	private static final List<Vec3> checked = new ArrayList<>();

	private static Critter current;
	private static Critter next;
	private static SafariBiome biome;
	private static int caught;
	private static int wanted;
	private static Vec3 goal;
	private static boolean goalSeen;
	private static Vec3 lastSeen;
	private static long lastSeenAt;
	private static List<Vec3> line = List.of();
	private static int distance;
	private static int ticks;

	private Objectives() {
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(Objectives::render);
	}

	public static void load(Path path) {
		file = path;
		try {
			if (!Files.exists(path)) return;
			Map<String, List<double[]>> read = new Gson().fromJson(Files.readString(path),
				new TypeToken<Map<String, List<double[]>>>() {
				}.getType());
			if (read != null) spots = read;
		} catch (IOException | RuntimeException unreadable) {
			// Only hints; they are learned again.
		}
	}

	public static void save() {
		if (!unsaved || file == null) return;
		try {
			Files.writeString(file, new Gson().toJson(spots));
			unsaved = false;
		} catch (IOException failed) {
			// Tried again at the next save.
		}
	}

	/** The species being worked on, or {@code null} when there is no objective. */
	public static Critter current() {
		return current;
	}

	public static Critter next() {
		return next;
	}

	public static SafariBiome biome() {
		return biome;
	}

	public static int caught() {
		return caught;
	}

	public static int wanted() {
		return wanted;
	}

	/** Walking distance to where the way leads, in blocks, or -1 without one. */
	public static int distance() {
		return line.isEmpty() ? -1 : distance;
	}

	/** Whether the way leads to one in sight, rather than to somewhere to look. */
	public static boolean toSighting() {
		return goalSeen;
	}

	/** Whether a line is being drawn, which the tracker's line makes way for. */
	public static boolean routing() {
		return current != null && !line.isEmpty() && ConfigManager.get().objectives.route;
	}

	/** Gives up on the current species for this run. */
	public static void skip() {
		if (current == null) return;
		skipped.add(current);
		Chat.say("§7Objective skipped: " + current.name());
		clear();
	}

	public static void reset() {
		run = null;
		skipped.clear();
		announced.clear();
		clear();
	}

	private static void clear() {
		current = null;
		next = null;
		goal = null;
		lastSeen = null;
		line = List.of();
		checked.clear();
		ticks = 0;
	}

	public static void tick() {
		long now = System.currentTimeMillis();
		if (now - savedAt >= 30_000) {
			savedAt = now;
			save();
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !SafariLocation.inSafari()) {
			if (current != null) clear();
			return;
		}
		learn();
		if (!ConfigManager.get().objectives.enabled) {
			if (current != null) clear();
			return;
		}

		SafariSession session = SessionManager.current();
		if (session != run) {
			run = session;
			skipped.clear();
			announced.clear();
			clear();
		}

		biome = SafariLocation.biome();
		if (biome == null) {
			if (current != null) clear();
			return;
		}
		pick(session);
		if (current == null) return;

		Vec3 at = client.player.position();
		Vec3 seen = nearestInSight(at);
		if (seen != null) {
			lastSeen = seen;
			lastSeenAt = now;
		} else if (lastSeen != null && (now - lastSeenAt > MEMORY_MILLIS || lastSeen.distanceTo(at) <= CHECKED)) {
			lastSeen = null;
		}

		Vec3 to;
		Vec3 home = HOMES.get(current.name());
		if (lastSeen != null) {
			to = lastSeen;
		} else if (home != null) {
			// Never sent elsewhere from here: between two of them, you wait where they come.
			to = home.distanceTo(at) <= AT_HOME ? null : home;
		} else {
			if (goal != null && !goalSeen && goal.distanceTo(at) <= CHECKED) {
				checked.add(goal);
				goal = null;
			}
			to = goal != null && !goalSeen ? goal : somewhereToLook(at);
		}
		boolean changed = to != null && (goal == null || goal.distanceTo(to) > 1.5);
		goal = to;
		goalSeen = lastSeen != null;

		if (goal == null || !ConfigManager.get().objectives.route) {
			line = List.of();
			return;
		}
		if (changed || line.isEmpty() || ticks++ % REPATH_TICKS == 0) {
			line = Route.plan(goal);
		}
		distance = (int) Math.round(Route.length(line));
	}

	/** The first species of the biome still to do, and the one after it. */
	private static void pick(SafariSession session) {
		if (current != null && current.biome() == biome && session != null) {
			int target = target(current);
			int have = session.partyCatches(current);
			if (target > 0 && have >= target && announced.add(current)) {
				Chat.say("§aObjective done: " + current.name() + " " + have + "/" + target);
			}
		}

		List<Critter> open = new ArrayList<>();
		boolean passedOver = false;
		for (Critter critter : order()) {
			int target = target(critter);
			int have = session == null ? 0 : session.partyCatches(critter);
			if (target <= 0 || have >= target || session != null && session.isUnavailable(critter)) continue;
			if (skipped.contains(critter)) passedOver = true;
			else open.add(critter);
		}
		// Everything left was skipped: round again, from the first not completed.
		if (open.isEmpty() && passedOver) {
			skipped.removeIf(critter -> critter.biome() == biome);
			pick(session);
			return;
		}

		Critter first = open.isEmpty() ? null : open.get(0);
		if (first != current) {
			clear();
			current = first;
		}
		next = open.size() > 1 ? open.get(1) : null;
		if (first != null) {
			caught = session == null ? 0 : session.partyCatches(first);
			wanted = target(first);
		}
	}

	private static List<Critter> order() {
		List<String> names = switch (biome) {
			case FOREST -> FOREST_ORDER;
			case CAVERN -> CAVERN_ORDER;
			case ICY -> ICY_ORDER;
			case HAUNTED -> HAUNTED_ORDER;
		};
		return names.stream().map(Critters::byName).toList();
	}

	/** How many of {@code critter} to aim for, or 0 for none: it may well not come at all. */
	private static int target(Critter critter) {
		// Not guaranteed to come, but it has its place at the end of the Forest's list.
		if (critter == Critters.MACAW) return 1;
		if (critter.hasQuota()) return critter.spawnQuota();
		int usual = USUAL.getOrDefault(critter.name(), 0);
		if (usual == 0) return 0;

		List<Integer> counts = new ArrayList<>();
		for (RunRecord record : RunHistory.runs()) {
			int all = record.own.values().stream().mapToInt(Integer::intValue).sum()
				+ record.shared.values().stream().mapToInt(Integer::intValue).sum();
			if (all >= FULL_RUN) counts.add(record.caught(critter));
		}
		if (counts.size() < ENOUGH_RUNS) return usual;
		counts.sort(null);
		return Math.max(1, counts.get(counts.size() / 2));
	}

	/** Remembers where each species has been seen. */
	private static void learn() {
		for (CritterEntities.Sighting sighting : CritterEntities.all()) {
			if (!sighting.visible() || sighting.label().isRemoved()) continue;
			Vec3 at = sighting.body().position();
			List<double[]> known = spots.computeIfAbsent(sighting.critter().name(), k -> new ArrayList<>());
			if (known.stream().anyMatch(s -> at.distanceTo(new Vec3(s[0], s[1], s[2])) < SAME_SPOT)) continue;
			known.add(new double[]{Math.floor(at.x) + 0.5, Math.floor(at.y), Math.floor(at.z) + 0.5});
			while (known.size() > SPOTS_PER_SPECIES) known.remove(0);
			unsaved = true;
		}
	}

	private static Vec3 nearestInSight(Vec3 at) {
		Vec3 best = null;
		for (CritterEntities.Sighting sighting : CritterEntities.all()) {
			if (sighting.critter() != current || !sighting.visible() || sighting.label().isRemoved()) continue;
			Vec3 there = sighting.body().position();
			if (best == null || there.distanceToSqr(at) < best.distanceToSqr(at)) best = there;
		}
		return best;
	}

	/** The closest place not yet looked at for the current species. */
	private static Vec3 somewhereToLook(Vec3 at) {
		List<Vec3> places = new ArrayList<>();
		for (double[] spot : spots.getOrDefault(current.name(), List.of())) {
			places.add(new Vec3(spot[0], spot[1], spot[2]));
		}
		for (SafariGraph.Node node : SafariGraph.named(current.name())) {
			places.add(Route.centre(node));
		}
		Vec3 best = closestUnchecked(places, at);
		if (best != null) return best;

		// Nothing known, or all of it looked at: walk the biome.
		places.clear();
		for (SafariGraph.Node node : SafariGraph.tagged("floor_drops")) {
			Vec3 there = Route.centre(node);
			if (dev.sbbs.client.SafariAreaMap.biomeAt(there.x, there.y, there.z) == biome) places.add(there);
		}
		best = closestUnchecked(places, at);
		if (best == null) checked.clear();
		return best;
	}

	private static Vec3 closestUnchecked(List<Vec3> places, Vec3 at) {
		Vec3 best = null;
		for (Vec3 place : places) {
			if (place.distanceTo(at) <= CHECKED) continue;
			if (checked.stream().anyMatch(done -> done.distanceTo(place) < SAME_SPOT)) continue;
			if (best == null || place.distanceToSqr(at) < best.distanceToSqr(at)) best = place;
		}
		return best;
	}

	private static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden() || !routing() || Navigator.active()) return;

		int colour = 0xFF000000 | current.biome().colour();
		Route.draw(line, colour);

		Vec3 eye = Mc.camera().position();
		Vec3 top = goal.add(0, 1.8, 0);
		float size = (float) (0.4 * Math.max(1, top.distanceTo(eye) / 10));
		String text = current.name() + " " + caught + "/" + wanted + " §7" + distance + "m";
		Gizmos.billboardText(text, top, TextGizmo.Style.forColorAndCentered(colour).withScale(size))
			.setAlwaysOnTop();
	}
}
