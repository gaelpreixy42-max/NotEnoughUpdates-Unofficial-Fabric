// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A themed card of stacked rows with a measured layout.
 *
 * <p>Minecraft's font is proportional, so columns are positioned from measured pixel
 * widths rather than padded with spaces.
 */
public final class HudPanel {

	private static final int PADDING = 7;
	private static final int GUTTER = 6;
	private static final int BAR_WIDTH = 48;
	private static final int MIN_WIDTH = 120;
	private static final int TILE_GAP = 4;
	private static final int TILE_HEIGHT = 25;
	private static final int COUNT_WIDTH = 15;
	private static final int PIP = 6;
	private static final int PIP_LABEL = 48;

	private final List<Row> rows = new ArrayList<>();

	/** One cell of a {@link #tiles} grid. */
	public record Tile(String label, int current, int max, int colour) {
	}

	public HudPanel title(String text, int colour) {
		return header(text, null, colour);
	}

	/** A title with a small pill on the right, for a timer or a state. */
	public HudPanel header(String text, String pill, int colour) {
		rows.add(new Row(Kind.TITLE, text, pill, colour, 0, 0, 0, List.of()));
		return this;
	}

	public HudPanel line(String text, int colour) {
		rows.add(new Row(Kind.TEXT, text, null, colour, 0, 0, 0, List.of()));
		return this;
	}

	public HudPanel pair(String label, String value, int labelColour, int valueColour) {
		rows.add(new Row(Kind.PAIR, label, value, labelColour, valueColour, 0, 0, List.of()));
		return this;
	}

	/** A label, a filled progress bar, and a right-aligned {@code current/max} value. */
	public HudPanel bar(String label, int current, int max, int labelColour, int barColour) {
		rows.add(new Row(Kind.BAR, label, current + "/" + max, labelColour, barColour, current, max, List.of()));
		return this;
	}

	/** A label and count with a wide bar under them. */
	public HudPanel hero(String label, int current, int max, int colour) {
		rows.add(new Row(Kind.HERO, label, current + "/" + max, 0, colour, current, max, List.of()));
		return this;
	}

	/** A name with one coloured number per biome, right-aligned in fixed cells. */
	public HudPanel counts(String label, List<Tile> cells, int labelColour) {
		rows.add(new Row(Kind.COUNTS, label, null, labelColour, 0, 0, 0, List.copyOf(cells)));
		return this;
	}

	/** A biome's name, one small square per species, and the count. */
	public HudPanel pips(String label, List<Integer> squares, String count, int colour, boolean here) {
		rows.add(new Row(Kind.PIPS, label, count, colour, here ? 1 : 0, 0, 0,
			squares.stream().map(c -> new Tile("", 0, 0, c)).toList()));
		return this;
	}

	/** A two-column grid of small progress tiles. */
	public HudPanel tiles(List<Tile> tiles) {
		rows.add(new Row(Kind.TILES, "", null, 0, 0, 0, 0, List.copyOf(tiles)));
		return this;
	}

	public HudPanel blank() {
		rows.add(new Row(Kind.BLANK, "", null, 0, 0, 0, 0, List.of()));
		return this;
	}

	public boolean isEmpty() {
		return rows.isEmpty();
	}

	/** Panel width in pixels at scale 1, measured from the widest row. */
	public int width(Font font) {
		int labels = 0;
		int values = 0;
		int full = MIN_WIDTH;
		boolean anyBar = false;
		for (Row row : rows) {
			switch (row.kind()) {
				case PAIR, BAR -> {
					labels = Math.max(labels, font.width(row.label()));
					values = Math.max(values, font.width(row.value()));
					anyBar |= row.kind() == Kind.BAR;
				}
				case COUNTS -> full = Math.max(full,
					font.width(row.label()) + GUTTER + row.tiles().size() * COUNT_WIDTH);
				case PIPS -> full = Math.max(full, PIP_LABEL + 10 * PIP + GUTTER + font.width("10/10"));
				case TEXT -> full = Math.max(full, font.width(row.label()));
				case TITLE -> full = Math.max(full, font.width(row.label())
					+ (row.value() == null ? 0 : font.width(row.value()) + 16));
				case TILES -> {
					for (Tile tile : row.tiles()) {
						int cell = font.width(tile.label()) + font.width(tile.current() + "/" + tile.max()) + 14;
						full = Math.max(full, cell * 2 + TILE_GAP);
					}
				}
				default -> {
				}
			}
		}
		int columns = labels + (values > 0 ? GUTTER + values : 0) + (anyBar ? GUTTER + BAR_WIDTH : 0);
		return Math.max(columns, full) + PADDING * 2;
	}

	/** Panel height in pixels at scale 1. */
	public int height() {
		int height = PADDING * 2;
		for (Row row : rows) height += heightOf(row);
		return height;
	}

	private static int heightOf(Row row) {
		return switch (row.kind()) {
			case TITLE -> 17;
			case HERO -> 21;
			case TILES -> (row.tiles().size() + 1) / 2 * (TILE_HEIGHT + TILE_GAP);
			case BLANK -> 6;
			default -> 11;
		};
	}

	/** Draws the card with its top-left corner at {@code x, y}, scaled about that corner. */
	public void render(GuiGraphicsExtractor graphics, Font font, int x, int y, float scale) {
		if (rows.isEmpty()) return;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		draw(graphics, font);
		graphics.pose().popMatrix();
	}

	private void draw(GuiGraphicsExtractor graphics, Font font) {
		Theme theme = Theme.current();
		int width = width(font);
		Draw.card(graphics, 0, 0, width, height(), ConfigManager.get().look.opacity);

		int left = PADDING;
		int right = width - PADDING;
		int valueWidth = 0;
		for (Row row : rows) {
			if (row.kind() == Kind.BAR) valueWidth = Math.max(valueWidth, font.width(row.value()));
		}
		int barLeft = right - valueWidth - GUTTER - BAR_WIDTH;
		// Identifies this card's bars from one frame to the next.
		String id = rows.getFirst().label().split(" ")[0];
		int y = PADDING;

		for (Row row : rows) {
			switch (row.kind()) {
				case BLANK -> graphics.fill(left, y + 2, right, y + 3, Draw.alpha(theme.border(), 0.35f));
				case TITLE -> {
					text(graphics, font, row.label(), left, y + 1, theme.accentAt(0));
					if (row.value() != null) {
						int pill = font.width(row.value()) + 10;
						Draw.round(graphics, right - pill, y - 1, pill, 12, 6, Draw.alpha(theme.surface(), 0.95f));
						text(graphics, font, row.value(), right - pill + 5, y + 1, theme.text());
					}
					Draw.line(graphics, left, y + 12, right - left, 1);
				}
				case TEXT -> text(graphics, font, row.label(), left, y, row.labelColour());
				case PAIR -> {
					text(graphics, font, row.label(), left, y, row.labelColour());
					text(graphics, font, row.value(), right - font.width(row.value()), y, row.valueColour());
				}
				case BAR -> {
					text(graphics, font, row.label(), left, y, row.labelColour());
					Draw.bar(graphics, id + row.label(), barLeft, y + 1, BAR_WIDTH, 6,
						fraction(row.current(), row.max()), row.valueColour());
					text(graphics, font, row.value(), right - font.width(row.value()), y, row.valueColour());
				}
				case HERO -> {
					text(graphics, font, row.label(), left, y + 2, theme.muted());
					text(graphics, font, row.value(), right - font.width(row.value()), y + 2, row.valueColour());
					Draw.bar(graphics, id + row.label(), left, y + 13, right - left, 5,
						fraction(row.current(), row.max()), row.valueColour());
				}
				case COUNTS -> {
					text(graphics, font, row.label(), left, y, row.labelColour());
					int x = right - row.tiles().size() * COUNT_WIDTH;
					for (Tile cell : row.tiles()) {
						x += COUNT_WIDTH;
						String count = String.valueOf(cell.current());
						text(graphics, font, count, x - font.width(count), y, cell.colour());
					}
				}
				case PIPS -> {
					// The biome you are standing in gets a band behind it.
					if (row.valueColour() == 1) {
						Draw.round(graphics, left - 3, y - 2, right - left + 6, 11, 3,
							Draw.alpha(row.labelColour(), 0.2f));
					}
					text(graphics, font, row.label(), left, y, row.labelColour());
					int x = left + PIP_LABEL;
					for (Tile square : row.tiles()) {
						graphics.fill(x, y, x + PIP - 1, y + 7, square.colour());
						x += PIP;
					}
					text(graphics, font, row.value(), right - font.width(row.value()), y, theme.text());
				}
				case TILES -> drawTiles(graphics, font, row.tiles(), left, y, right - left);
			}
			y += heightOf(row);
		}
	}

	private static void drawTiles(GuiGraphicsExtractor graphics, Font font, List<Tile> tiles,
								  int left, int top, int width) {
		Theme theme = Theme.current();
		int cell = (width - TILE_GAP) / 2;
		for (int i = 0; i < tiles.size(); i++) {
			Tile tile = tiles.get(i);
			int x = left + (i % 2) * (cell + TILE_GAP);
			int y = top + (i / 2) * (TILE_HEIGHT + TILE_GAP) + 2;
			boolean done = tile.current() >= tile.max();
			if (theme.panels()) {
				Draw.gradient(graphics, x, y, cell, TILE_HEIGHT, 3,
					Draw.alpha(tile.colour(), done ? 0.45f : 0.22f), Draw.alpha(theme.surface(), 0.5f));
			}
			text(graphics, font, tile.label(), x + 4, y + 4, tile.colour());
			String count = tile.current() + "/" + tile.max();
			text(graphics, font, count, x + cell - 4 - font.width(count), y + 4, theme.text());
			Draw.bar(graphics, "tile" + tile.label(), x + 4, y + 17, cell - 8, 4,
				fraction(tile.current(), tile.max()), tile.colour());
		}
	}

	private static float fraction(int current, int max) {
		return max <= 0 ? 0 : current / (float) max;
	}

	private static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int colour) {
		graphics.text(font, Component.literal(text), x, y, colour);
	}

	private enum Kind {TITLE, TEXT, PAIR, BAR, HERO, TILES, PIPS, COUNTS, BLANK}

	private record Row(Kind kind, String label, String value,
					   int labelColour, int valueColour, int current, int max, List<Tile> tiles) {
	}
}
