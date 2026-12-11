// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import dev.sbbs.client.nav.MobTracker;
import dev.sbbs.client.nav.Navigator;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.data.Critter;
import dev.sbbs.data.Critters;
import dev.sbbs.data.SafariBiome;
import dev.sbbs.session.SafariSession;
import dev.sbbs.session.SessionManager;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Top-left overview panel: party and personal dex progress for this run, a bar per
 * biome, and who is covering which biome.
 */
public final class ProgressHud implements HudElement {

	private static final int HEADER = 0xFFFFAA00;
	private static final int LABEL = 0xFFBBBBBB;
	private static final int DIM = 0xFF888888;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int DONE = 0xFF55FF55;
	/** Gold, as coins are everywhere else in SkyBlock. */
	private static final int COINS = 0xFFFFD700;

	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		SbbsConfig config = ConfigManager.get();
		if (!config.display.hudEnabled || !config.display.showProgress) return;

		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden()) return;
		if (!config.display.showsHere()) return;

		HudPanel panel = buildPanel();
		if (panel == null) return;

		HudBox box = HudBox.PROGRESS;
		panel.render(graphics, client.font,
			box.pixelX(graphics.guiWidth(), panel, client.font),
			box.pixelY(graphics.guiHeight(), panel, client.font),
			box.scale());
	}

	/** Builds the panel for the current run, or {@code null} when there is nothing to show. */
	static HudPanel buildPanel() {
		SbbsConfig config = ConfigManager.get();

		// Standing at the entrance before going in, no run has been tracked yet. Showing
		// an empty tracker is right there: it says the mod is watching and gives the
		// biome targets. Returning nothing just looked like it was broken.
		SafariSession session = SessionManager.currentOrLast();
		boolean waiting = session == null;
		if (waiting) session = new SafariSession(Minecraft.getInstance().getUser().getName(),
			System.currentTimeMillis());

		int total = Critters.total();
		boolean live = SessionManager.current() != null;

		HudPanel panel = new HudPanel();
		SafariBiome standing = SafariLocation.biome();
		Theme theme = Theme.current();
		panel.header(standing == null ? "FIELD GUIDE" : standing.displayName().toUpperCase(Locale.ROOT),
			waiting ? "READY" : live ? formatDuration(session.elapsedMillis(System.currentTimeMillis())) : "ENDED",
			HEADER);

		// A square for every species: solid is yours, faded a partymate's, hollow to do.
		for (SafariBiome biome : SafariBiome.values()) {
			List<Integer> squares = new ArrayList<>();
			for (Critter critter : Critters.inBiome(biome)) {
				float strength = session.isUnavailable(critter) || !session.isComplete(critter) ? 0.16f
					: session.caughtByYou(critter) ? 1f : 0.55f;
				squares.add(Draw.alpha(biome.colour(), strength));
			}
			panel.pips(biome.displayName(), squares, session.partyUnique(biome) + "/" + Critters.totalIn(biome),
				0xFF000000 | biome.colour(), biome == standing);
		}
		panel.pair("Team " + session.partyUnique() + "/" + total, "you " + session.ownUnique(),
			session.dexComplete() ? DONE : theme.text(), theme.muted());

		SafariBiome hotspot = HotspotWatch.biome();
		if (config.display.showHotspot && hotspot != null) {
			panel.pair("Hotspot", hotspot.displayName(), LABEL, 0xFF000000 | hotspot.colour());
		}
		// Under the biome bars: what the run has actually earned so far. Left off until
		// there is a shard and a price to put on it — "0 coins" says nothing true.
		if (config.profit.enabled && config.profit.showOnHud
			&& session.totalShards() > 0 && BazaarPrices.known()) {
			panel.pair("Value", BazaarPrices.coinsText(session), LABEL, COINS);
		}

		MobTracker.Target mob = MobTracker.target();
		if (mob != null) addArrow(panel, mob.name(), mob.box().getCenter(), mob.colour());

		if (Navigator.active()) {
			String progress = Navigator.progress();
			panel.pair("➤ " + Navigator.label() + (progress == null ? "" : " " + progress),
				Navigator.distance() + "m", Navigator.colour(), WHITE);
		} else if (config.guide.enabled && config.guide.nearestOnHud) {
			addNearest(panel, config);
		}

		if (config.display.showPerPlayer) {
			Map<String, Map<SafariBiome, Integer>> perPlayer = session.uniquePerPlayer();
			if (perPlayer.size() > 1) {
				panel.blank();
				perPlayer.forEach((player, counts) -> {
					List<HudPanel.Tile> cells = new ArrayList<>();
					for (SafariBiome biome : SafariBiome.values()) {
						cells.add(new HudPanel.Tile(biome.displayName(), counts.getOrDefault(biome, 0),
							Critters.totalIn(biome), 0xFF000000 | biome.colour()));
					}
					panel.counts(player, cells, 0xFF55FFFF);
				});
			}
		}

		return panel;
	}

	/** Name, distance and direction of the closest waypoint. */
	private static void addNearest(HudPanel panel, SbbsConfig config) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		Vec3 eye = client.player.getEyePosition();
		Markers.Marker nearest = Markers.nearestWaypoint(Markers.collect(), eye, config.guide.maxDistance);
		if (nearest == null) return;

		addArrow(panel, nearest.label(), nearest.box().getCenter(), nearest.colour() | 0xFF000000);
	}

	/** A name with an arrow towards it and how far it is. */
	private static void addArrow(HudPanel panel, String label, Vec3 target, int colour) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		Vec3 eye = client.player.getEyePosition();
		// Minecraft's yaw is 0 towards +Z and grows turning right.
		double bearing = Math.toDegrees(Math.atan2(-(target.x - eye.x), target.z - eye.z));
		double turn = ((bearing - client.player.getYRot()) % 360 + 360) % 360;
		String arrow = ARROWS[(int) Math.round(turn / 45) % ARROWS.length];

		panel.pair(arrow + " " + label, Math.round(target.distanceTo(eye)) + "m", colour, WHITE);
	}

	static String formatDuration(long millis) {
		long seconds = millis / 1000;
		return "%d:%02d".formatted(seconds / 60, seconds % 60);
	}

	static int rarityColour(Critter critter) {
		return 0xFF000000 | critter.rarity().colour();
	}
}
