// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.session;

import dev.sbbs.data.Critters;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Personal bests and trends over the saved runs. Plain Java, no Minecraft imports. */
public final class Records {

	/** How many runs a "recent" average covers. */
	public static final int RECENT = 10;

	private Records() {
	}

	/** The shortest run in which the party caught every species. */
	public static Optional<RunRecord> fastestFullDex(List<RunRecord> runs) {
		int total = Critters.total();
		return runs.stream().filter(run -> run.partyUnique() == total)
			.min(Comparator.comparingLong(RunRecord::durationMillis));
	}

	public static Optional<RunRecord> mostCatches(List<RunRecord> runs) {
		return runs.stream().max(Comparator.comparingInt(RunRecord::partyTotal));
	}

	public static Optional<RunRecord> mostUniqueByYou(List<RunRecord> runs) {
		return runs.stream().max(Comparator.comparingInt(RunRecord::ownUnique));
	}

	public static Optional<RunRecord> mostShards(List<RunRecord> runs) {
		return runs.stream().max(Comparator.comparingInt(run -> run.totalShards));
	}

	/** The latest {@code count} runs, oldest first. */
	public static List<RunRecord> latest(List<RunRecord> runs, int count) {
		return runs.subList(Math.max(0, runs.size() - count), runs.size());
	}

	/** Average party dex of the last {@link #RECENT} runs. */
	public static double recentDex(List<RunRecord> runs) {
		return latest(runs, RECENT).stream().mapToInt(RunRecord::partyUnique).average().orElse(0);
	}

	/** The same for the {@link #RECENT} runs before those; empty until there are any. */
	public static Optional<Double> previousDex(List<RunRecord> runs) {
		List<RunRecord> older = runs.subList(0, Math.max(0, runs.size() - RECENT));
		if (older.isEmpty()) return Optional.empty();
		return Optional.of(latest(older, RECENT).stream()
			.mapToInt(RunRecord::partyUnique).average().orElse(0));
	}

	/** Every run as CSV, for a spreadsheet. */
	public static String csv(List<RunRecord> runs) {
		StringBuilder out = new StringBuilder(
			"started,duration_seconds,party_unique,own_unique,party_catches,own_catches,shards\n");
		for (RunRecord run : runs) {
			out.append(java.time.Instant.ofEpochMilli(run.started)).append(',')
				.append(run.durationMillis() / 1000).append(',')
				.append(run.partyUnique()).append(',')
				.append(run.ownUnique()).append(',')
				.append(run.partyTotal()).append(',')
				.append(run.ownTotal()).append(',')
				.append(run.totalShards).append('\n');
		}
		return out.toString();
	}
}
