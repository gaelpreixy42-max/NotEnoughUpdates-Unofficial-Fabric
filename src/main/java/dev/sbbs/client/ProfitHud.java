// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Movable box with what the session has earned, in all and per hour. */
public final class ProfitHud implements HudElement {

	private static final int HEADER = 0xFFFFAA00;
	private static final int LABEL = 0xFFBBBBBB;
	private static final int COINS = 0xFFFFD700;
	private static final int DIM = 0xFF888888;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		SbbsConfig config = ConfigManager.get();
		if (!config.display.hudEnabled || !config.profit.enabled || !config.profit.showPanel) return;

		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden()) return;
		if (!config.display.showsHere()) return;

		HudPanel panel = buildPanel();
		if (panel == null) return;

		HudBox box = HudBox.PROFIT;
		panel.render(graphics, client.font,
			box.pixelX(graphics.guiWidth(), panel, client.font),
			box.pixelY(graphics.guiHeight(), panel, client.font),
			box.scale());
	}

	/** The panel, or {@code null} while there is nothing at all to report. */
	static HudPanel buildPanel() {
		ProfitTracker.Tally session = ProfitTracker.session();
		ProfitTracker.Tally total = ProfitTracker.total();
		boolean all = ConfigManager.get().profit.showTotal && !total.isEmpty();
		if (session.isEmpty() && !all) return null;

		HudPanel panel = new HudPanel();
		panel.header("Session profit", session.time(), HEADER);
		if (!BazaarPrices.known()) {
			panel.line(BazaarPrices.lastError() == null ? "Loading bazaar prices..." : "No bazaar prices", DIM);
			return panel;
		}

		row(panel, "Shards", session.shardCount(), session.shardValue());
		row(panel, "Essence", session.essence(), session.essenceValue());
		row(panel, "Feathers", session.feathers(), session.featherValue());
		sums(panel, session);
		if (all) {
			panel.blank();
			panel.header("All runs", total.time(), HEADER);
			sums(panel, total);
		}
		return panel;
	}

	private static void sums(HudPanel panel, ProfitTracker.Tally tally) {
		panel.pair("Total", BazaarPrices.format(tally.totalValue()), LABEL, COINS);
		long rate = tally.perHour();
		panel.pair("Per hour", rate < 0 ? "..." : BazaarPrices.format(rate), LABEL, COINS);
	}

	private static void row(HudPanel panel, String name, long count, long value) {
		if (count == 0) return;
		panel.pair("%s x%,d".formatted(name, count), BazaarPrices.format(value), LABEL, COINS);
	}
}
