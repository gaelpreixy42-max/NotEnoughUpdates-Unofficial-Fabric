// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import dev.sbbs.client.nav.NavScreen;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.data.Critter;
import dev.sbbs.data.Critters;
import dev.sbbs.data.SafariBiome;
import dev.sbbs.session.MissingReport;
import dev.sbbs.session.Records;
import dev.sbbs.session.RunHistory;
import dev.sbbs.session.RunRecord;
import dev.sbbs.session.SafariSession;
import dev.sbbs.session.SessionManager;
import dev.sbbs.session.TrackingMode;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Full-screen view of the current run, opened by {@code /sbbs} or {@code /sbbs}.
 *
 * <p>One column per biome listing every species, colour-coded by who has it: green if
 * you caught it, aqua if only a partymate did, grey if nobody has. That makes the two
 * questions the run actually turns on — what is left, and who is covering it —
 * answerable at a glance instead of by reading chat.
 */
public final class SafariScreen extends Screen {

	/** Never narrower than this, however small the window is. */
	private static final int MIN_COLUMN_WIDTH = 70;
	/** Blank space between the longest species name and its count. */
	private static final int COLUMN_GAP = 8;
	/** Blank space between a column's count and the next column. */
	private static final int COLUMN_PAD = 8;
	/** The widest count any column draws — "303/41" on the Stats tab. */
	private static final String WIDEST_NOTE = "000/00";
	private static final int LINE_HEIGHT = 11;
	private static final int PANEL_PADDING = 10;
	private static final int CHART_HEIGHT = 60;
	/** As many past runs as fit without the panel needing to scroll. */
	private static final int HISTORY_ROWS = 12;
	/** The tab strip above the content and the button row below it. */
	private static final int TOP = 24;
	private static final int BOTTOM = 22;

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM  HH:mm", Locale.ENGLISH);

	private static final int CAUGHT_BY_YOU = 0xFF55FF55;
	private static final int CAUGHT_BY_PARTY = 0xFF55FFFF;
	private static final int UNCAUGHT = 0xFF777777;
	/** Gold, as coins are everywhere else in SkyBlock. */
	private static final int COINS = 0xFFFFD700;
	private static final int LABEL = 0xFFBBBBBB;
	private static final int DIM = 0xFF888888;
	private static final int WHITE = 0xFFFFFFFF;

	private final SafariSession session;
	private final boolean live;

	/** Which view is showing. Static so it survives closing and reopening the screen. */
	private static Tab tab = Tab.RUN;

	/** The three things there are to look at. */
	private enum Tab {
		/** This run, or the last one if there is none. */
		RUN("Now"),
		/** Every saved run, newest first. */
		HISTORY("Log"),
		/** Totals per species across every saved run. */
		STATS("Species"),
		/** Personal bests and the trend over recent runs. */
		RECORDS("Bests");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	/** Shrinks from the preferred width when the window cannot fit four columns. */
	private int columnWidth;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	/** The theme's accent, for headings. Read once a frame. */
	private int heading;

	/** A flat button drawn by this screen. */
	private record Spot(String label, int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Spot> tabSpots = new ArrayList<>();
	private final List<Spot> buttonSpots = new ArrayList<>();

	public SafariScreen() {
		super(Component.literal("Critter Safari"));
		this.session = SessionManager.currentOrLast();
		this.live = SessionManager.current() != null;
		// The screen is the one place the prices are read outside the Safari, so opening
		// it is the thing that asks for them.
		BazaarPrices.refreshIfStale();
	}

	/** Whether the money columns and lines are wanted at all. */
	private static boolean showValue() {
		return ConfigManager.get().profit.enabled;
	}

	/** Saved runs that cannot be priced, because they kept no shard breakdown. */
	private static int unpricedRuns() {
		return RunHistory.size() - RunHistory.pricedRuns();
	}

	/**
	 * Whether there is any point telling the player to import.
	 *
	 * <p>Only until the logs have been read once. What is left unpriced after that is a
	 * run whose log has since rotated away — importing again will never find it, so it is
	 * simply an unpriced run rather than something still to be done about.
	 */
	private static boolean suggestImport() {
		return unpricedRuns() > 0 && !ConfigManager.get().profit.importedOnce;
	}

	@Override
	protected void init() {
		int columns = SafariBiome.values().length;
		int available = width - PANEL_PADDING * 2 - 8;
		// Measured from the longest species name rather than guessed at: "Mantis Shrimp"
		// and "Shuddersquid" ran into their own counts at a fixed width.
		columnWidth = Math.max(MIN_COLUMN_WIDTH, Math.min(measureColumnWidth(), available / columns));
		panelWidth = columnWidth * columns + PANEL_PADDING * 2;
		// The value line is one more row in the header, and one more in the Stats summary —
		// two there while runs are still waiting on an import to be priceable.
		int valueRows = showValue() ? 1 : 0;
		int statsValueRows = valueRows + (showValue() && suggestImport() ? 1 : 0);
		int players = session == null ? 0 : session.uniquePerPlayer().size();
		int content = switch (tab) {
			// Summary, the longest biome column (Haunted has 10), then the player table.
			case RUN -> 13 + valueRows * 13 + 4 + 13 + 10 * LINE_HEIGHT + 13 + Math.max(1, (players + 1) / 2) * LINE_HEIGHT;
			// A summary block, then one line per run shown.
			case HISTORY -> 45 + HISTORY_ROWS * LINE_HEIGHT;
			// A summary block, then the species columns.
			case STATS -> (2 + statsValueRows) * LINE_HEIGHT + 18 + 10 * LINE_HEIGHT;
			case RECORDS -> 9 * LINE_HEIGHT + CHART_HEIGHT + 12;
		};
		panelHeight = Math.min(Math.max(content, 150) + TOP + BOTTOM + 4, height - 4);
		panelLeft = Math.max(4, (width - panelWidth) / 2);
		panelTop = Math.max(2, (height - panelHeight) / 2);

		addSpots();
	}

	/** Tabs along the top of the card, actions along the bottom. */
	private void addSpots() {
		tabSpots.clear();
		buttonSpots.clear();

		Tab[] tabs = Tab.values();
		int tabWidth = 50;
		int x = panelLeft + panelWidth - PANEL_PADDING - tabWidth * tabs.length - 2 * (tabs.length - 1);
		for (Tab value : tabs) {
			tabSpots.add(new Spot(value.label, x, panelTop + 5, tabWidth, 14, () -> switchTo(value)));
			x += tabWidth + 2;
		}

		int unread = ChatClient.unread();
		String[] labels = {"Navigate", "Copy needs", "Share", "CSV", "Move HUD", unread > 0 ? "Chat (" + unread + ")" : "Chat",
			"Party", "Options", "Close"};
		Runnable[] actions = {
			() -> Mc.setScreen(new NavScreen()),
			this::copyMissing,
			this::shareMissing,
			this::exportCsv,
			() -> Mc.setScreen(new HudEditorScreen()),
			() -> Mc.setScreen(new ChatScreen(this)),
			() -> Mc.setScreen(new PartyFinderScreen(this)),
			() -> Mc.setScreen(ConfigManager.createScreen(this)),
			this::onClose
		};
		int spacing = 4;
		int text = 0;
		for (String label : labels) text += font.width(label);
		int free = panelWidth - PANEL_PADDING * 2 - spacing * (labels.length - 1) - text;
		int pad = Math.max(2, Math.min(16, free / labels.length));
		int total = text + pad * labels.length + spacing * (labels.length - 1);
		int buttonX = panelLeft + (panelWidth - total) / 2;
		for (int i = 0; i < labels.length; i++) {
			int w = font.width(labels[i]) + pad;
			buttonSpots.add(new Spot(labels[i], buttonX, panelTop + panelHeight - 19, w, 15, actions[i]));
			buttonX += w + spacing;
		}
	}

	/** Wide enough for the longest name, a gap, the widest count and the next column. */
	private int measureColumnWidth() {
		int widestName = 0;
		for (Critter critter : Critters.all()) {
			widestName = Math.max(widestName, font.width(critter.name()));
		}
		return widestName + COLUMN_GAP + font.width(WIDEST_NOTE) + COLUMN_PAD;
	}

	private void switchTo(Tab value) {
		tab = value;
		// The panel is a different height per tab, so everything is laid out again.
		init();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		for (List<Spot> spots : List.of(tabSpots, buttonSpots)) {
			for (Spot spot : spots) {
				if (!spot.contains(event.x(), event.y())) continue;
				spot.action().run();
				return true;
			}
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		Theme theme = Theme.current();
		heading = theme.accent();
		Draw.card(graphics, panelLeft, panelTop, panelWidth, panelHeight, 0.94f);
		if (!theme.panels()) Draw.round(graphics, panelLeft, panelTop, panelWidth, panelHeight, 4, 0xD0101010);

		Font font = this.font;
		String title = tab != Tab.RUN || session == null ? "§lSBBS"
			: live ? "§lSBBS§r  " + formatDuration(session.elapsedMillis(System.currentTimeMillis()))
			: "§lSBBS§r  last run";
		graphics.text(font, Component.literal(title), panelLeft + PANEL_PADDING, panelTop + 8, theme.accentAt(0));
		for (Spot spot : tabSpots) drawSpot(graphics, spot, spot.contains(mouseX, mouseY),
			spot.label().equals(tab.label), theme);
		Draw.line(graphics, panelLeft + PANEL_PADDING, panelTop + 21, panelWidth - PANEL_PADDING * 2, 1);
		for (Spot spot : buttonSpots) drawSpot(graphics, spot, spot.contains(mouseX, mouseY), false, theme);

		graphics.enableScissor(panelLeft, panelTop + TOP, panelLeft + panelWidth,
			panelTop + panelHeight - BOTTOM);
		drawContent(graphics, font, panelTop + TOP + 3);
		graphics.disableScissor();
	}

	private void drawSpot(GuiGraphicsExtractor graphics, Spot spot, boolean over, boolean active, Theme theme) {
		int fill = active ? theme.accent() : Draw.alpha(theme.surface(), over ? 1f : 0.6f);
		Draw.round(graphics, spot.x(), spot.y(), spot.w(), spot.h(), 4, fill);
		if (over && !active) Draw.line(graphics, spot.x() + 4, spot.y() + spot.h() - 1, spot.w() - 8, 1);
		int x = spot.x() + (spot.w() - font.width(spot.label())) / 2;
		// Dark text on the bright active tab, without the shadow that would muddy it.
		graphics.text(font, Component.literal(spot.label()), x, spot.y() + (spot.h() - 8) / 2,
			active ? 0xFF101018 : theme.text(), !active);
	}

	private void drawContent(GuiGraphicsExtractor graphics, Font font, int y) {
		switch (tab) {
			case RUN -> {
				if (session == null) {
					graphics.text(font, Component.literal("No Critter Safari run tracked yet."),
						panelLeft + PANEL_PADDING, y, LABEL);
					return;
				}
				y = drawHeader(graphics, font, y);
				y = drawBiomeColumns(graphics, font, y + 4);
				drawPlayers(graphics, font, y + 3);
			}
			case HISTORY -> drawHistory(graphics, font, y);
			case STATS -> drawStats(graphics, font, y);
			case RECORDS -> drawRecords(graphics, font, y);
		}
	}

	private int drawHeader(GuiGraphicsExtractor graphics, Font font, int y) {
		int total = Critters.total();
		int left = panelLeft + PANEL_PADDING;
		int half = (panelWidth - PANEL_PADDING * 3) / 2;

		drawSummaryBar(graphics, font, left, y, half, "Team", session.partyUnique(), total,
			session.dexComplete() ? CAUGHT_BY_YOU : WHITE);
		drawSummaryBar(graphics, font, left + half + PANEL_PADDING, y, half, "You", session.ownUnique(), total,
			CAUGHT_BY_PARTY);
		y += LINE_HEIGHT + 2;
		if (showValue()) y = drawValue(graphics, font, left, y);
		return y;
	}

	/**
	 * What the shards this run has given you are worth.
	 *
	 * <p>Yours and loot-shared together, since both land in your inventory — and only
	 * yours, because a partymate's own catches are never itemised to this client.
	 */
	private int drawValue(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		graphics.text(font, Component.literal("Value"), x, y, LABEL);

		int shards = session.totalShards();
		String text;
		int colour = COINS;
		if (!BazaarPrices.known()) {
			text = shards == 0 ? "no shards yet" : "%d shards  ·  bazaar prices not loaded".formatted(shards);
			colour = DIM;
		} else {
			long coins = BazaarPrices.valueOf(session);
			text = "%s  ·  %d shard%s".formatted(
				BazaarPrices.coinsText(session), shards, shards == 1 ? "" : "s");
			// Per hour only once there is enough of a run to divide by; a minute in, the
			// rate says more about the last catch than about the run.
			long elapsed = live ? session.elapsedMillis(System.currentTimeMillis())
				: session.durationMillis();
			if (elapsed >= 60_000 && coins > 0) {
				text += "  ·  %s/h".formatted(BazaarPrices.format(coins * 3_600_000L / elapsed));
			}
		}
		graphics.text(font, Component.literal(text), x + 40, y, colour);
		return y + LINE_HEIGHT + 2;
	}

	private void drawSummaryBar(GuiGraphicsExtractor graphics, Font font, int x, int y, int width,
								String label, int current, int max, int colour) {
		graphics.text(font, Component.literal(label), x, y, LABEL);
		String count = current + "/" + max;
		int barWidth = width - 34 - font.width(count) - 6;
		Draw.bar(graphics, "screen" + label, x + 34, y + 1, barWidth, 6, current / (float) max, colour);
		graphics.text(font, Component.literal(count), x + width - font.width(count), y, colour);
	}

	private int drawBiomeColumns(GuiGraphicsExtractor graphics, Font font, int y) {
		int bottom = y;
		SafariBiome[] biomes = SafariBiome.values();

		for (int i = 0; i < biomes.length; i++) {
			SafariBiome biome = biomes[i];
			int x = panelLeft + PANEL_PADDING + i * columnWidth;
			int rowY = y;

			boolean complete = session.biomeComplete(biome);
			int max = Critters.totalIn(biome);
			graphics.text(font, Component.literal(biome.displayName()), x, rowY,
				0xFF000000 | biome.colour());
			String count = session.partyUnique(biome) + "/" + max;
			graphics.text(font, Component.literal(count), x + columnWidth - COLUMN_PAD - font.width(count), rowY,
				complete ? CAUGHT_BY_YOU : WHITE);
			rowY += LINE_HEIGHT + 2;

			for (Critter critter : Critters.inBiome(biome)) {
				// What is done recedes into a tinted chip; what is left stays bright, with a
				// stripe in its rarity.
				boolean done = !session.isUnavailable(critter) && session.isComplete(critter);
				boolean mine = done && session.caughtByYou(critter);
				int chip = columnWidth - 4;
				if (done) {
					Draw.round(graphics, x - 3, rowY - 1, chip, LINE_HEIGHT - 1, 3,
						Draw.alpha(biome.colour(), mine ? 0.42f : 0.18f));
				} else {
					graphics.fill(x - 3, rowY, x - 1, rowY + 8, 0xFF000000 | critter.rarity().colour());
				}
				int colour = session.isUnavailable(critter) ? UNCAUGHT : done ? LABEL : WHITE;
				graphics.text(font, Component.literal(critter.name()), x, rowY, colour);

				// Quota species show progress towards their total; the rest show repeat
				// catches, or an attempt count meaning it is around and escaping.
				int caught = session.partyCatches(critter);
				int total = session.required(critter);
				boolean known = total > 1 && !TrackingMode.uniqueOnly();
				String note = session.isUnavailable(critter) ? "n/a"
					: known ? caught + "/" + total
					: caught > 1 ? "x" + caught
					: caught == 0 && session.attempts(critter) > 0 ? session.attempts(critter) + "t" : "";
				if (!note.isEmpty()) {
					graphics.text(font, Component.literal(note),
						x + columnWidth - COLUMN_PAD - font.width(note), rowY, DIM);
				}
				rowY += LINE_HEIGHT;
			}
			bottom = Math.max(bottom, rowY);
		}
		return bottom;
	}

	private void drawPlayers(GuiGraphicsExtractor graphics, Font font, int y) {
		Map<String, Map<SafariBiome, Integer>> perPlayer = session.uniquePerPlayer();
		int left = panelLeft + PANEL_PADDING;

		Draw.line(graphics, left, y, panelWidth - PANEL_PADDING * 2, 1);
		y += 4;

		if (perPlayer.isEmpty()) {
			graphics.text(font, Component.literal("Nobody has caught anything yet."), left, y, DIM);
			return;
		}

		// Two players a line, each followed by a count per biome in that biome's colour.
		int half = (panelWidth - PANEL_PADDING * 2) / 2;
		SafariBiome[] biomes = SafariBiome.values();
		int index = 0;
		for (Map.Entry<String, Map<SafariBiome, Integer>> entry : perPlayer.entrySet()) {
			boolean self = entry.getKey().equals(session.selfName());
			int x = left + (index % 2) * half;
			int rowY = y + (index / 2) * LINE_HEIGHT;
			graphics.text(font, Component.literal(entry.getKey()), x, rowY, self ? CAUGHT_BY_YOU : WHITE);
			for (int i = 0; i < biomes.length; i++) {
				int value = entry.getValue().getOrDefault(biomes[i], 0);
				graphics.text(font, Component.literal(String.valueOf(value)),
					x + half - PANEL_PADDING - (biomes.length - i) * 16, rowY,
					value == 0 ? UNCAUGHT : 0xFF000000 | biomes[i].colour());
			}
			index++;
		}
	}

	/**
	 * Every saved run, newest first.
	 *
	 * <p>Runs are written when the next one starts, so the one you are in is not here
	 * yet — that is what the Run tab is for.
	 */
	private void drawHistory(GuiGraphicsExtractor graphics, Font font, int y) {
		int left = panelLeft + PANEL_PADDING;
		int right = panelLeft + panelWidth - PANEL_PADDING;
		List<RunRecord> runs = RunHistory.runs();

		graphics.text(font, Component.literal("Saved runs"), left, y, heading);
		String count = runs.size() + " kept";
		graphics.text(font, Component.literal(count), right - font.width(count), y, DIM);
		y += LINE_HEIGHT + 3;

		if (runs.isEmpty()) {
			graphics.text(font, Component.literal("No runs saved yet."), left, y, LABEL);
			y += LINE_HEIGHT;
			graphics.text(font, Component.literal("A run is saved when the next one starts."),
				left, y, DIM);
			y += LINE_HEIGHT;
			graphics.text(font, Component.literal("/sbbs import reads past runs out of your logs."),
				left, y, DIM);
			return;
		}

		boolean value = showValue();
		String summary = "%d run%s  ·  %s played  ·  %d caught  ·  best %d/%d".formatted(
			runs.size(), runs.size() == 1 ? "" : "s", formatHours(RunHistory.totalTimeMillis()),
			RunHistory.totalCatches(), RunHistory.bestDex(), Critters.total());
		if (value && BazaarPrices.known()) {
			summary += "  ·  %s coins".formatted(BazaarPrices.format(BazaarPrices.totalValue(runs)));
			// Says why some rows read "—", right next to the column they read it in. The
			// way to fix it is only offered until the logs have been read once.
			if (unpricedRuns() > 0) {
				summary += suggestImport()
					? "  ·  %d unpriced (/sbbs import)".formatted(unpricedRuns())
					: "  ·  %d unpriced".formatted(unpricedRuns());
			}
		}
		graphics.text(font, Component.literal(summary), left, y, LABEL);
		y += LINE_HEIGHT + 5;

		// Fixed columns: the proportional font makes padded text impossible to align.
		int columns = value ? 5 : 4;
		int timeWidth = Math.min(120, panelWidth / 3);
		int cell = Math.max(40, (panelWidth - PANEL_PADDING * 2 - timeWidth) / columns);
		graphics.text(font, Component.literal("When"), left, y, LABEL);
		graphics.text(font, Component.literal("Length"), left + timeWidth, y, LABEL);
		graphics.text(font, Component.literal("Party"), left + timeWidth + cell, y, LABEL);
		graphics.text(font, Component.literal("You"), left + timeWidth + cell * 2, y, LABEL);
		graphics.text(font, Component.literal("Caught"), left + timeWidth + cell * 3, y, LABEL);
		if (value) {
			graphics.text(font, Component.literal("Coins"), left + timeWidth + cell * 4, y, LABEL);
		}
		y += LINE_HEIGHT + 2;

		int total = Critters.total();
		for (int i = runs.size() - 1, shown = 0; i >= 0 && shown < HISTORY_ROWS; i--, shown++) {
			RunRecord run = runs.get(i);
			boolean perfect = run.partyUnique() == total;
			graphics.text(font, Component.literal(formatWhen(run.started)), left, y, WHITE);
			graphics.text(font, Component.literal(formatDuration(run.durationMillis())),
				left + timeWidth, y, DIM);
			graphics.text(font, Component.literal(run.partyUnique() + "/" + total),
				left + timeWidth + cell, y, perfect ? CAUGHT_BY_YOU : WHITE);
			graphics.text(font, Component.literal(run.ownUnique() + "/" + total),
				left + timeWidth + cell * 2, y, CAUGHT_BY_PARTY);
			graphics.text(font, Component.literal(String.valueOf(run.partyTotal())),
				left + timeWidth + cell * 3, y, DIM);
			if (value) {
				// A run saved before the shards were kept per species can never be priced,
				// so it says so rather than showing a zero it does not mean.
				boolean priced = run.hasShardData() && BazaarPrices.known();
				graphics.text(font, Component.literal(
						priced ? BazaarPrices.format(BazaarPrices.valueOf(run)) : "—"),
					left + timeWidth + cell * 4, y, priced ? COINS : UNCAUGHT);
			}
			y += LINE_HEIGHT;
		}
	}

	/**
	 * What every species has been worth across the saved runs.
	 *
	 * <p>Two numbers per species, because they answer different questions: the total
	 * says how much of it you have caught, and how many runs it turned up in says how
	 * reliably it appears at all. A species with a big total from few runs comes in
	 * numbers when it comes.
	 */
	private void drawStats(GuiGraphicsExtractor graphics, Font font, int y) {
		int left = panelLeft + PANEL_PADDING;
		int right = panelLeft + panelWidth - PANEL_PADDING;
		int runs = RunHistory.size();

		String legend = "total/runs";
		graphics.text(font, Component.literal(legend), right - font.width(legend), y, heading);

		if (runs == 0) {
			graphics.text(font, Component.literal("Nothing saved yet."), left, y, LABEL);
			return;
		}

		int never = RunHistory.neverCaught().size();
		graphics.text(font, Component.literal("%d runs  ·  %s played  ·  %d catches (%d yours)".formatted(
			runs, formatHours(RunHistory.totalTimeMillis()),
			RunHistory.totalCatches(), RunHistory.ownCatches())), left, y, LABEL);
		y += LINE_HEIGHT;
		graphics.text(font, Component.literal(String.format(Locale.ENGLISH, "%d shards  ·  %.1f catches a run  ·  %d full dex  ·  %d never caught", RunHistory.totalShards(), (double) RunHistory.totalCatches() / runs,
				RunHistory.perfectRuns(), never)), left, y, LABEL);
		y += LINE_HEIGHT;

		if (showValue()) {
			y = drawValueTotals(graphics, font, left, y);
		}
		y += 5;

		SafariBiome[] biomes = SafariBiome.values();
		for (int i = 0; i < biomes.length; i++) {
			SafariBiome biome = biomes[i];
			int x = panelLeft + PANEL_PADDING + i * columnWidth;
			int rowY = y;

			graphics.text(font, Component.literal(biome.displayName()), x, rowY,
				0xFF000000 | biome.colour());
			rowY += LINE_HEIGHT + 2;

			for (Critter critter : Critters.inBiome(biome)) {
				RunHistory.SpeciesStat stat = RunHistory.statFor(critter);
				graphics.text(font, Component.literal(critter.name()), x, rowY,
					stat.total() == 0 ? UNCAUGHT : WHITE);
				String note = stat.total() == 0 ? "—"
					: "%d/%d".formatted(stat.total(), stat.runsSeen());
				graphics.text(font, Component.literal(note),
					x + columnWidth - COLUMN_PAD - font.width(note), rowY,
					stat.total() == 0 ? UNCAUGHT : DIM);
				rowY += LINE_HEIGHT;
			}
		}
	}

	/**
	 * Money across the saved runs: everything they were worth, and what that is a run.
	 *
	 * <p>Averaged over the runs that can be priced rather than over all of them, and it
	 * says how many those are — runs saved before the shards were kept per species would
	 * otherwise drag the average down as free zeroes.
	 */
	private int drawValueTotals(GuiGraphicsExtractor graphics, Font font, int x, int y) {
		List<RunRecord> runs = RunHistory.runs();
		int priced = RunHistory.pricedRuns();

		if (!BazaarPrices.known()) {
			graphics.text(font, Component.literal(BazaarPrices.lastError() == null
					? "Waiting for bazaar prices…"
					: "No bazaar prices: " + BazaarPrices.lastError()),
				x, y, DIM);
			return y + LINE_HEIGHT;
		}

		if (priced > 0) {
			long total = BazaarPrices.totalValue(runs);
			String text = "%s coins  ·  %s a run  ·  %d of %d runs priced".formatted(
				BazaarPrices.format(total), BazaarPrices.format(total / priced), priced, runs.size());
			graphics.text(font, Component.literal(text), x, y, COINS);
			y += LINE_HEIGHT;
		}

		// The one thing to do about an unpriced run, said once and then dropped: after the
		// logs have been read, what is left is unpriced for good.
		if (suggestImport()) {
			int unpriced = runs.size() - priced;
			graphics.text(font, Component.literal(
				"%d run%s kept no shard breakdown — run /sbbs import to read it out of your logs."
					.formatted(unpriced, unpriced == 1 ? "" : "s")), x, y, DIM);
			y += LINE_HEIGHT;
		}
		return y;
	}

	/** Personal bests, then a bar per recent run showing how far its dex got. */
	private void drawRecords(GuiGraphicsExtractor graphics, Font font, int y) {
		int left = panelLeft + PANEL_PADDING;
		int right = panelLeft + panelWidth - PANEL_PADDING;
		List<RunRecord> runs = RunHistory.runs();
		int total = Critters.total();

		graphics.text(font, Component.literal("Records"), left, y, heading);
		y += LINE_HEIGHT + 3;
		if (runs.isEmpty()) {
			graphics.text(font, Component.literal("No runs saved yet."), left, y, LABEL);
			return;
		}

		y = record(graphics, left, y, "Fastest full dex", Records.fastestFullDex(runs)
			.map(run -> formatDuration(run.durationMillis()) + "  ·  " + formatWhen(run.started))
			.orElse("not yet"));
		y = record(graphics, left, y, "Most catches", Records.mostCatches(runs)
			.map(run -> run.partyTotal() + "  ·  " + formatWhen(run.started)).orElse("-"));
		y = record(graphics, left, y, "Your best dex", Records.mostUniqueByYou(runs)
			.map(run -> run.ownUnique() + "/" + total + "  ·  " + formatWhen(run.started)).orElse("-"));
		y = record(graphics, left, y, "Most shards", Records.mostShards(runs)
			.map(run -> run.totalShards + "  ·  " + formatWhen(run.started)).orElse("-"));

		long time = RunHistory.totalTimeMillis();
		if (showValue() && BazaarPrices.known() && time > 0) {
			// Only priced runs count towards both the coins and the hours.
			List<RunRecord> priced = runs.stream().filter(RunRecord::hasShardData).toList();
			long pricedTime = priced.stream().mapToLong(RunRecord::durationMillis).sum();
			if (pricedTime > 0) {
				y = record(graphics, left, y, "Coins an hour",
					BazaarPrices.format(BazaarPrices.totalValue(priced) * 3_600_000L / pricedTime));
			}
		}

		double recent = Records.recentDex(runs);
		String trend = String.format(Locale.ENGLISH, "%.1f/%d", recent, total) + Records.previousDex(runs)
			.map(before -> String.format(Locale.ENGLISH, "  (%+.1f)", recent - before)).orElse("");
		y = record(graphics, left, y, "Last " + Records.RECENT + " average", trend);

		y += 6;
		graphics.text(font, Component.literal("Party dex, recent runs"), left, y, LABEL);
		y += LINE_HEIGHT + 2;

		int bar = 7;
		List<RunRecord> shown = Records.latest(runs, Math.max(1, (right - left) / bar));
		// Shorter in a small window, so it stays clear of the buttons.
		int chartHeight = Math.max(8, Math.min(CHART_HEIGHT, panelTop + panelHeight - BOTTOM - 3 - y));
		int bottom = y + chartHeight;
		int accent = heading;
		graphics.fill(left, y, right, y + 1, 0x50FFFFFF);
		graphics.fill(left, bottom, right, bottom + 1, 0x50FFFFFF);
		for (int i = 0; i < shown.size(); i++) {
			int unique = shown.get(i).partyUnique();
			int height = chartHeight * unique / total;
			graphics.fill(left + i * bar, bottom - height, left + i * bar + bar - 2, bottom,
				unique == total ? COINS : accent);
		}
	}

	private int record(GuiGraphicsExtractor graphics, int x, int y, String label, String value) {
		graphics.text(font, Component.literal(label), x, y, LABEL);
		graphics.text(font, Component.literal(value), x + 100, y, WHITE);
		return y + LINE_HEIGHT;
	}

	private void exportCsv() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("sbbs-runs.csv");
		try {
			Files.writeString(file, Records.csv(RunHistory.runs()));
			feedback("Saved " + RunHistory.size() + " runs to config/sbbs-runs.csv");
		} catch (IOException failed) {
			feedback("Could not write the CSV: " + failed.getMessage());
		}
	}

	/** Date and time of day, which is how you recognise a run you remember. */
	private static String formatWhen(long millis) {
		return WHEN.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));
	}

	/** Hours and minutes, for spans far longer than one run. */
	private static String formatHours(long millis) {
		long minutes = millis / 60_000;
		return minutes < 60 ? minutes + "m" : "%dh %02dm".formatted(minutes / 60, minutes % 60);
	}

	private void copyMissing() {
		if (session == null) return;
		Minecraft.getInstance().keyboardHandler.setClipboard(MissingReport.text(session));
		feedback("Copied what you still need to the clipboard.");
	}

	private void shareMissing() {
		if (session == null) return;
		List<String> lines = MissingReport.lines(session);
		if (lines.isEmpty()) lines = List.of(MissingReport.text(session));

		String channel = ConfigManager.get().party.shareCommand();
		boolean asCommand = channel != null && !channel.isBlank();
		for (String line : lines) {
			ChatQueue.enqueue(asCommand ? channel.trim() + " " + line : line, asCommand);
		}
		onClose();
	}

	private void feedback(String text) {
		Minecraft client = Minecraft.getInstance();
		if (client.gui == null) return;
		Mc.chat(
			Chat.prefix()
				.append(Component.literal(text).withStyle(ChatFormatting.YELLOW)));
	}

	private static String formatDuration(long millis) {
		long seconds = millis / 1000;
		return "%d:%02d".formatted(seconds / 60, seconds % 60);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
