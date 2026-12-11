// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The full-screen call, for the two things a run turns on.
 *
 * <p>Deliberately louder than the encounter banners. A sparkling critter and a Macaw are
 * both rare, both worth crossing the map for and both easy to walk past — so this takes
 * the whole screen rather than sharing the strip the other alerts use, and it holds long
 * enough to be seen by someone who was looking at their inventory when it landed.
 *
 * <p>The wash is drawn in the caller's colour, so the two read differently at a glance
 * without either needing to be read.
 */
public final class FullScreenAlert implements HudElement {

	private static final long DISPLAY_MILLIS = 7000;
	private static final long FADE_MILLIS = 1200;
	private static final float TITLE_SCALE = 3.0f;
	private static final long POP_MILLIS = 220;

	/** A sparkling critter. */
	public static final int SPARKLING = 0xFFD700;
	/** A Macaw, in its own rarity's orange so the two calls are not the same flash. */
	public static final int MACAW = 0xFFAA00;

	private static final int WHITE = 0xFFFFFF;

	private static String headline;
	private static String subject;
	private static String where;
	private static int tint = SPARKLING;
	private static long shownAtMillis;

	/**
	 * Puts one on screen.
	 *
	 * @param call    the word across the middle, e.g. {@code SPARKLING!}
	 * @param subject what it is about, e.g. the species
	 * @param detail  where it is, or null when the position is not known
	 * @param colour  the wash and headline colour
	 */
	public static void show(String call, String subject, String detail, int colour) {
		headline = call;
		FullScreenAlert.subject = subject;
		where = detail;
		tint = colour;
		shownAtMillis = System.currentTimeMillis();
	}

	public static void clear() {
		headline = null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		if (headline == null) return;

		long age = System.currentTimeMillis() - shownAtMillis;
		if (age > DISPLAY_MILLIS) {
			headline = null;
			return;
		}

		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden()) return;

		float alpha = Math.min(1f, (DISPLAY_MILLIS - age) / (float) FADE_MILLIS);
		// Text drawn with next to no alpha comes out solid, so stop just short of it.
		if (alpha <= 0.04f) return;

		boolean animate = ConfigManager.get().look.animations;
		float pulse = animate ? (float) (0.5 + 0.5 * Math.sin(age / 160.0)) : 1;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();

		// A glow from the edges rather than a curtain: it catches the eye without hiding
		// the critter the alert is about.
		graphics.fill(0, 0, width, height, Draw.alpha(tint, alpha * 0.05f));
		int glow = height / 5;
		int strong = Draw.alpha(tint, alpha * (0.3f + 0.35f * pulse));
		int clear = Draw.alpha(tint, 0);
		graphics.fillGradient(0, 0, width, glow, strong, clear);
		graphics.fillGradient(0, height - glow, width, height, clear, strong);
		for (int i = 0; i < 12; i++) {
			int side = Draw.alpha(tint, alpha * (0.3f + 0.35f * pulse) * (1 - i / 12f));
			graphics.fill(i * 3, 0, i * 3 + 3, height, side);
			graphics.fill(width - i * 3 - 3, 0, width - i * 3, height, side);
		}

		// The headline lands slightly oversized and settles.
		float scale = TITLE_SCALE;
		if (animate && age < POP_MILLIS) {
			scale += 0.6f * (float) Math.sin(Math.PI * age / POP_MILLIS);
		}
		Font font = client.font;
		graphics.pose().pushMatrix();
		graphics.pose().translate(width / 2f, height * 0.36f);
		graphics.pose().scale(scale, scale);
		graphics.centeredText(font, Component.literal(headline), 0, -4, Draw.alpha(tint, alpha));
		graphics.pose().popMatrix();

		int cardWidth = Math.max(140, 24 + Math.max(font.width(subject), where == null ? 0 : font.width(where)));
		int cardHeight = where == null ? 22 : 34;
		int x = (width - cardWidth) / 2;
		int y = Math.round(height * 0.36f) + 20;
		Draw.card(graphics, x, y, cardWidth, cardHeight, ConfigManager.get().look.opacity * alpha);
		graphics.centeredText(font, Component.literal(subject), width / 2, y + 7, Draw.alpha(WHITE, alpha));
		if (where != null) {
			graphics.centeredText(font, Component.literal(where), width / 2, y + 20,
				Draw.alpha(Theme.current().muted(), alpha));
		}
	}
}
