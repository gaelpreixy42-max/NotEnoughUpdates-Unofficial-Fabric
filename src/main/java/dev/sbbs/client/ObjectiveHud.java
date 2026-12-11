// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.client.nav.Objectives;
import dev.sbbs.compat.Mc;
import dev.sbbs.data.Critter;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The current objective: the species, how many of it, and how far the next place is. */
public final class ObjectiveHud implements HudElement {

	private static final int HEADER = 0xFFFFAA00;
	private static final int DIM = 0xFF888888;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		SbbsConfig config = ConfigManager.get();
		if (!HudBox.OBJECTIVE.enabled()) return;

		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden()) return;
		if (!config.display.showsHere()) return;

		HudPanel panel = buildPanel();
		if (panel == null) return;

		HudBox box = HudBox.OBJECTIVE;
		panel.render(graphics, client.font,
			box.pixelX(graphics.guiWidth(), panel, client.font),
			box.pixelY(graphics.guiHeight(), panel, client.font),
			box.scale());
	}

	/** The panel, or {@code null} while there is no objective. */
	static HudPanel buildPanel() {
		Critter critter = Objectives.current();
		if (critter == null) return null;

		int colour = 0xFF000000 | critter.biome().colour();
		HudPanel panel = new HudPanel();
		panel.header("Objective", critter.biome().displayName(), HEADER);
		panel.pair("Catch " + critter.name(), Objectives.caught() + "/" + Objectives.wanted(), colour, 0xFFFFFFFF);
		int distance = Objectives.distance();
		if (distance >= 0) {
			panel.pair(Objectives.toSighting() ? "In sight" : "Search", distance + "m", DIM, DIM);
		}
		if (Objectives.next() != null) panel.pair("Next", Objectives.next().name(), DIM, DIM);
		panel.line("J to skip", DIM);
		return panel;
	}
}
