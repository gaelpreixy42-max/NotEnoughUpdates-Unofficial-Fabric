// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.data.Critter;
import dev.sbbs.data.Critters;
import dev.sbbs.parse.ChatParser;
import dev.sbbs.parse.CritterEvent;
import dev.sbbs.session.RunHistory;
import dev.sbbs.session.RunRecord;
import com.google.gson.Gson;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Safari has earned: this play session (since the game started or the last
 * {@code /sbbs profit reset}), and all runs together, which is kept across restarts.
 *
 * <p>Counted from chat alone: shards from catches, loot shares and floor drops, Safari
 * Essence from floor drops and the reward summary, and Rainbow Feathers. Priced when shown,
 * so the figures follow the bazaar. The idea of a session profit tracker with a rate per
 * hour is SkyHanni's; the code is our own.
 */
public final class ProfitTracker {

	public static final String ESSENCE_ID = "ESSENCE_SAFARI";
	public static final String FEATHER_ID = "RAINBOW_FEATHER";

	/** A rate worked out from less time than this says more about luck than about profit. */
	private static final long MIN_RATE_MILLIS = 60_000;
	/** This long outside the Safari and a run with no summary was given up. */
	private static final long LEFT_MILLIS = 10_000;
	/** What the Safari Manager says on letting you in, paid just now or earlier. */
	private static final Pattern TICKET_TAKEN = Pattern.compile(
		"^\\[NPC] Safari Manager: (?:Looks good to me\\.|I already saw your ticket).*");
	/** How long after the summary's heading its lines are still expected. */
	private static final long SUMMARY_MILLIS = 5_000;

	private static final Pattern FLOOR = Pattern.compile(
		"^FLOOR DROP! You found (?:an? )?(.+?)(?: x([\\d,]+))? on the ground!$");
	private static final Pattern SUMMARY_ESSENCE = Pattern.compile("^\\+([\\d,]+) Safari Essence$");
	private static final Pattern FEATHERS = Pattern.compile("(?:([\\d,]+)x )?Rainbow Feather");

	/** What one run gave and how long it took, kept so each can be rated on its own. */
	private static final class Run {

		private Map<String, Integer> shards = new LinkedHashMap<>();
		private long essence;
		private long feathers;
		private long millis;

		private boolean earned() {
			return !shards.isEmpty() || essence > 0 || feathers > 0;
		}

		private double perHour() {
			double value = shardWorth(shards) + BazaarPrices.price(ESSENCE_ID) * essence
				+ BazaarPrices.price(FEATHER_ID) * feathers;
			return value * 3_600_000.0 / millis;
		}
	}

	/** One set of counts; priced only when asked, so it follows the bazaar. */
	public static final class Tally {

		/** By species name, so the saved file survives the roster being edited. */
		private Map<String, Integer> shards = new LinkedHashMap<>();
		private long essence;
		private long feathers;
		private long activeMillis;
		private int runs;
		/** Finished runs, for the all-runs total only; {@code null} on the session. */
		private List<Run> history;
		private transient long rate;
		private transient long ratedAt;

		public boolean isEmpty() {
			return shards.isEmpty() && essence == 0 && feathers == 0 && activeMillis == 0;
		}

		public long shardCount() {
			return shards.values().stream().mapToLong(Integer::longValue).sum();
		}

		public long essence() {
			return essence;
		}

		public long feathers() {
			return feathers;
		}

		public int runs() {
			return runs;
		}

		public long shardValue() {
			return shardWorth(shards);
		}

		public long essenceValue() {
			return Math.round(BazaarPrices.price(ESSENCE_ID) * essence);
		}

		public long featherValue() {
			return Math.round(BazaarPrices.price(FEATHER_ID) * feathers);
		}

		public long totalValue() {
			return shardValue() + essenceValue() + featherValue();
		}

		/**
		 * Coins an hour, or {@code -1} while there is too little to say. For all runs, each
		 * finished run's profit is taken over its own length and those rates are averaged.
		 */
		public long perHour() {
			if (history == null) {
				return activeMillis < MIN_RATE_MILLIS ? -1
					: Math.round(totalValue() * 3_600_000.0 / activeMillis);
			}
			// Asked every frame by the panel, and the list can be long.
			long now = System.currentTimeMillis();
			if (now - ratedAt >= 1000) {
				ratedAt = now;
				rate = Math.round(history.stream().mapToDouble(Run::perHour).average().orElse(-1));
			}
			return rate;
		}

		public String time() {
			long seconds = activeMillis / 1000;
			return seconds >= 3600 ? "%dh %02dm".formatted(seconds / 3600, seconds / 60 % 60)
				: "%d:%02d".formatted(seconds / 60, seconds % 60);
		}
	}

	private static final long SAVE_MILLIS = 30_000;
	private static final int MAX_RUNS = 500;
	private static final Gson GSON = new Gson();

	private static Tally session = new Tally();
	private static Tally total = new Tally();
	private static Path file;
	private static boolean unsaved;
	/** The run being timed: from the Safari Manager taking the ticket to the summary. */
	private static Run current;
	private static long awayMillis;
	/** On the alpha server, whose scoreboard says so: nothing counts, the run just waits. */
	private static boolean alpha;
	private static long savedAt;

	/** Essence already picked up this run, which the summary's total is taken to include. */
	private static long runFloorEssence;
	private static long summaryUntil;
	private static long lastTick;

	private ProfitTracker() {
	}

	/**
	 * Reads the all-runs total. The first time there is no file, so it starts from the saved
	 * run history, which kept shards and lengths but neither essence nor feathers.
	 * Call after {@link RunHistory#load}.
	 */
	public static void load(Path path) {
		file = path;
		total = new Tally();
		boolean fresh = !Files.isRegularFile(path);
		if (!fresh) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				Tally read = GSON.fromJson(reader, Tally.class);
				if (read != null && read.shards != null) total = read;
			} catch (IOException | RuntimeException unreadable) {
				// Not seeded over: leave the file to be looked at until something new is earned.
				total.history = new ArrayList<>();
				return;
			}
		}
		if (total.history != null) return;

		total.history = new ArrayList<>();
		for (RunRecord record : RunHistory.runs()) {
			if (!record.hasShardData()) continue;
			if (fresh) {
				record.shards.forEach((name, count) -> total.shards.merge(name, count, Integer::sum));
				total.activeMillis += record.durationMillis();
				total.runs++;
			}
			Run run = new Run();
			run.shards.putAll(record.shards);
			run.millis = record.durationMillis();
			keep(run);
		}
		unsaved = true;
		save();
	}

	/** Called as the game closes, so the run under way is not lost. */
	public static void stop() {
		closeRun();
		save();
	}

	private static void closeRun() {
		if (current != null) keep(current);
		current = null;
	}

	/** A run too short or empty to have a meaningful rate is left out of the average. */
	private static void keep(Run run) {
		if (run.millis < MIN_RATE_MILLIS || !run.earned()) return;
		total.history.add(run);
		while (total.history.size() > MAX_RUNS) total.history.remove(0);
		total.ratedAt = 0;
		unsaved = true;
	}

	private static long shardWorth(Map<String, Integer> shards) {
		Map<Critter, Integer> known = new LinkedHashMap<>();
		shards.forEach((name, count) -> {
			Critter critter = Critters.byName(name);
			if (critter != null) known.put(critter, count);
		});
		return BazaarPrices.valueOf(known, ConfigManager.get().profit.priceSource());
	}

	public static void save() {
		if (file == null || !unsaved) return;
		savedAt = System.currentTimeMillis();
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(total, writer);
			}
			unsaved = false;
		} catch (IOException | RuntimeException failed) {
			// Tried again at the next save.
		}
	}

	public static void onChatMessage(String line) {
		if (alpha) return;
		CritterEvent event = ChatParser.parse(line, null);
		if (event != null && (event.type() == CritterEvent.Type.OWN_CATCH
			|| event.type() == CritterEvent.Type.SHARED_CATCH)) {
			addShards(event.critter(), event.shards());
		}

		if (line.startsWith("CAPTURE!") || line.startsWith("LOOT SHARE!")) {
			Matcher feather = FEATHERS.matcher(line);
			if (feather.find()) addFeathers(number(feather.group(1)));
			return;
		}

		Matcher floor = FLOOR.matcher(line);
		if (floor.matches()) {
			String item = floor.group(1);
			long amount = number(floor.group(2));
			if (item.equals("Safari Essence")) {
				addEssence(amount);
				runFloorEssence += amount;
			} else if (item.equals("Rainbow Feather")) {
				addFeathers(amount);
			} else if (item.endsWith(" Shard")) {
				Critter critter = Critters.byName(item.substring(0, item.length() - " Shard".length()));
				if (critter != null) addShards(critter, (int) amount);
			}
			return;
		}

		if (TICKET_TAKEN.matcher(line).matches()) {
			// Said again if you talk to the Manager mid-run, which must not restart it.
			if (current == null) {
				current = new Run();
				runFloorEssence = 0;
				awayMillis = 0;
			}
		} else if (line.equals("SAFARI REWARD SUMMARY")) {
			summaryUntil = System.currentTimeMillis() + SUMMARY_MILLIS;
		} else if (System.currentTimeMillis() < summaryUntil) {
			Matcher sum = SUMMARY_ESSENCE.matcher(line);
			if (sum.matches()) {
				addEssence(Math.max(0, number(sum.group(1)) - runFloorEssence));
				runFloorEssence = 0;
				summaryUntil = 0;
				session.runs++;
				total.runs++;
				closeRun();
				save();
			}
		}
	}

	private static void addShards(Critter critter, int amount) {
		session.shards.merge(critter.name(), amount, Integer::sum);
		total.shards.merge(critter.name(), amount, Integer::sum);
		if (current != null) current.shards.merge(critter.name(), amount, Integer::sum);
		unsaved = true;
	}

	private static void addEssence(long amount) {
		session.essence += amount;
		total.essence += amount;
		if (current != null) current.essence += amount;
		unsaved = true;
	}

	private static void addFeathers(long amount) {
		session.feathers += amount;
		total.feathers += amount;
		if (current != null) current.feathers += amount;
		unsaved = true;
	}

	/** Counts the time of the run under way, which is what the hourly rates are over. */
	public static void tick() {
		long now = System.currentTimeMillis();
		alpha = onAlpha();
		if (alpha) {
			// Paused: no time, no earnings, and the run is not closed for being away.
			lastTick = now;
			return;
		}
		if (current != null && Minecraft.getInstance().player != null && lastTick != 0) {
			long passed = Math.min(1000, now - lastTick);
			if (SafariLocation.inside()) {
				awayMillis = 0;
				current.millis += passed;
				session.activeMillis += passed;
				total.activeMillis += passed;
				unsaved = true;
			} else if ((awayMillis += passed) >= LEFT_MILLIS) {
				closeRun();
			}
		}
		lastTick = now;
		if (now - savedAt >= SAVE_MILLIS) save();
	}

	/** Whether the scoreboard says this is the alpha server, not the real one. */
	private static boolean onAlpha() {
		if (Minecraft.getInstance().player == null) return false;
		for (String line : SafariLocation.sidebarLines()) {
			if (SafariLocation.strip(line).toLowerCase(java.util.Locale.ROOT).contains("alpha.hypixel.net")) return true;
		}
		return false;
	}

	/** Whether the profit is paused because this is the alpha server. */
	public static boolean paused() {
		return alpha;
	}

	/** Starts the session over; the all-runs total is left alone. */
	public static void reset() {
		session = new Tally();
		runFloorEssence = 0;
		summaryUntil = 0;
	}

	/** Starts the all-runs total over from nothing. */
	public static void resetTotal() {
		total = new Tally();
		total.history = new ArrayList<>();
		current = null;
		unsaved = true;
		save();
	}

	public static Tally session() {
		return session;
	}

	public static Tally total() {
		return total;
	}

	private static long number(String text) {
		if (text == null) return 1;
		try {
			return Long.parseLong(text.replace(",", ""));
		} catch (NumberFormatException e) {
			return 1;
		}
	}
}
