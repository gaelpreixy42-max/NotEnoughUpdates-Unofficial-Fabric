// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.data.SafariBiome;
import dev.sbbs.data.SafariGraph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Pick somewhere to be led to. */
public final class NavScreen extends Screen {

	private static final int TILE_WIDTH = 96;
	private static final int TILE_HEIGHT = 24;
	private static final int GAP = 6;
	private static final int COLUMNS = 3;

	/** One destination tile. */
	private record Tile(String label, int colour, Runnable action) {
	}

	private final List<Tile> tiles = new ArrayList<>();
	private int left;
	private int top;

	public NavScreen() {
		super(Component.literal("Safari navigation"));
		tiles.add(new Tile("Hideyho spots", 0xFFFF55FF, HideyhoSeeker::seek));
		tiles.add(tour("Safari bells", 0xFFFFAA00, SafariGraph.tagged("safari_bell")));
		tiles.add(tour("Floor drops", 0xFF55FF55, SafariGraph.tagged("floor_drops")));
		for (SafariBiome biome : SafariBiome.values()) {
			tiles.add(closest(biome.displayName(), 0xFF000000 | biome.colour(),
				SafariGraph.named(biome.areaName())));
		}
		tiles.add(closest("Birdfeeder", 0xFF55FFFF, SafariGraph.named("Birdfeeder")));
		tiles.add(closest("Ritual", 0xFFAA00AA, SafariGraph.named("Ritual")));
		tiles.add(closest("Gem Podiums", 0xFFFFD700, SafariGraph.named("Gem Podiums")));
		boolean tracking = ConfigManager.get().navigation.mobTracker;
		tiles.add(new Tile("Mob tracker: " + (tracking ? "on" : "off"), tracking ? 0xFF55FF55 : 0xFF888888, () -> {
			ConfigManager.get().navigation.mobTracker = !tracking;
			ConfigManager.save();
		}));
		tiles.add(new Tile("Skip spot", 0xFFBBBBBB, Navigator::skip));
		tiles.add(new Tile("Stop", 0xFFFF5555, Navigator::stop));
	}

	/** Every one of these places, nearest first. */
	private static Tile tour(String label, int colour, List<SafariGraph.Node> places) {
		return new Tile(label, colour, () -> Navigator.start(label, colour, places));
	}

	/** Only the nearest of these. */
	private static Tile closest(String label, int colour, List<SafariGraph.Node> places) {
		return new Tile(label, colour, () -> {
			var player = Minecraft.getInstance().player;
			if (player == null) return;
			var at = player.position();
			places.stream()
				.min((a, b) -> Double.compare(a.distanceTo(at.x, at.y, at.z), b.distanceTo(at.x, at.y, at.z)))
				.ifPresent(node -> Navigator.start(label, colour, List.of(node)));
		});
	}

	@Override
	protected void init() {
		int rows = (tiles.size() + COLUMNS - 1) / COLUMNS;
		left = (width - COLUMNS * TILE_WIDTH - (COLUMNS - 1) * GAP) / 2;
		top = (height - rows * (TILE_HEIGHT + GAP)) / 2 + 8;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme theme = Theme.current();
		int rows = (tiles.size() + COLUMNS - 1) / COLUMNS;
		int cardWidth = COLUMNS * TILE_WIDTH + (COLUMNS - 1) * GAP + 20;
		Draw.card(g, left - 10, top - 26, cardWidth, rows * (TILE_HEIGHT + GAP) + 32, 0.94f);
		g.centeredText(font, Component.literal("§lWhere to?"), width / 2, top - 17, theme.accentAt(0));

		for (int i = 0; i < tiles.size(); i++) {
			Tile tile = tiles.get(i);
			int x = left + (i % COLUMNS) * (TILE_WIDTH + GAP);
			int y = top + (i / COLUMNS) * (TILE_HEIGHT + GAP);
			boolean over = over(i, mouseX, mouseY);
			Draw.round(g, x, y, TILE_WIDTH, TILE_HEIGHT, 4, Draw.alpha(tile.colour(), over ? 0.45f : 0.18f));
			Draw.round(g, x + 4, y + 6, 3, TILE_HEIGHT - 12, 1, tile.colour());
			g.text(font, Component.literal(tile.label()), x + 12, y + 8, theme.text());
		}
	}

	private boolean over(int index, double mouseX, double mouseY) {
		int x = left + (index % COLUMNS) * (TILE_WIDTH + GAP);
		int y = top + (index / COLUMNS) * (TILE_HEIGHT + GAP);
		return mouseX >= x && mouseX < x + TILE_WIDTH && mouseY >= y && mouseY < y + TILE_HEIGHT;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		for (int i = 0; i < tiles.size(); i++) {
			if (!over(i, event.x(), event.y())) continue;
			onClose();
			tiles.get(i).action().run();
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
