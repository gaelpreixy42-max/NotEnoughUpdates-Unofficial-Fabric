// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.ui;

import dev.sbbs.client.ConfigManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.HashMap;
import java.util.Map;

/** Rounded cards, shadows, animated bars and switches, all out of plain rectangles. */
public final class Draw {

	/** Where each animated value currently is, and when it was last moved. */
	private static final class Eased {
		private float value;
		private long at = System.nanoTime();
	}

	private static final Map<String, Eased> EASED = new HashMap<>();

	private Draw() {
	}

	public static int alpha(int colour, float alpha) {
		int a = Math.round(Math.clamp(alpha, 0f, 1f) * 255);
		return (a << 24) | (colour & 0xFFFFFF);
	}

	public static int mix(int from, int to, float t) {
		int out = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = (from >>> shift) & 0xFF;
			int b = (to >>> shift) & 0xFF;
			out |= Math.round(a + (b - a) * t) << shift;
		}
		return out;
	}

	/** How far in from the side row {@code row} of a rounded rectangle starts. */
	private static int inset(int row, int height, int radius) {
		int edge = Math.min(row, height - 1 - row);
		if (edge >= radius) return 0;
		double dy = radius - edge - 0.5;
		return (int) Math.round(radius - Math.sqrt(radius * radius - dy * dy));
	}

	public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int colour) {
		gradient(g, x, y, w, h, radius, colour, colour);
	}

	/** A rounded rectangle shading from {@code top} to {@code bottom}. */
	public static void gradient(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius,
								int top, int bottom) {
		if (w <= 0 || h <= 0) return;
		int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
		for (int row = 0; row < r; row++) {
			int in = inset(row, h, r);
			g.fill(x + in, y + row, x + w - in, y + row + 1, mix(top, bottom, row / (float) h));
			int low = h - 1 - row;
			g.fill(x + in, y + low, x + w - in, y + low + 1, mix(top, bottom, low / (float) h));
		}
		if (h > r * 2) {
			g.fillGradient(x, y + r, x + w, y + h - r,
				mix(top, bottom, r / (float) h), mix(top, bottom, (h - r) / (float) h));
		}
	}

	/** Soft layers around a card, so it lifts off the world behind it. */
	public static void shadow(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius) {
		for (int i = 3; i >= 1; i--) {
			round(g, x - i, y - i + 2, w + i * 2, h + i * 2, radius + i, 0x16000000);
		}
	}

	/** A themed card with its shadow and a bright accent line along the top. */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, float opacity) {
		Theme theme = Theme.current();
		if (!theme.panels()) return;
		var look = ConfigManager.get().look;
		int radius = Math.round(look.corners);
		if (look.shadows) shadow(g, x, y, w, h, radius);
		round(g, x - 1, y - 1, w + 2, h + 2, radius + 1, alpha(theme.border(), opacity * 0.55f));
		gradient(g, x, y, w, h, radius, alpha(theme.top(), opacity), alpha(theme.bottom(), opacity));
		line(g, x + radius, y, w - radius * 2, 1);
	}

	/** A horizontal accent line, shading between the theme's two accents. */
	public static void line(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Theme theme = Theme.current();
		for (int i = 0; i < w; i += 3) {
			g.fill(x + i, y, x + Math.min(w, i + 3), y + h, theme.accentAt(i / (float) Math.max(1, w)));
		}
	}

	/** Moves smoothly towards {@code target}, remembered under {@code key}. */
	public static float ease(String key, float target) {
		if (!ConfigManager.get().look.animations) return target;
		Eased state = EASED.computeIfAbsent(key, k -> new Eased());
		long now = System.nanoTime();
		double millis = Math.min(100, (now - state.at) / 1_000_000.0);
		state.at = now;
		state.value += (target - state.value) * (float) (1 - Math.exp(-millis / 140.0));
		return state.value;
	}

	/** A rounded progress bar: eases to its value, shimmers, and pulses when full. */
	public static void bar(GuiGraphicsExtractor g, String key, int x, int y, int w, int h,
						   float fraction, int colour) {
		Theme theme = Theme.current();
		round(g, x, y, w, h, h / 2, alpha(theme.surface(), 0.9f));
		float shown = Math.clamp(ease(key, Math.clamp(fraction, 0f, 1f)), 0f, 1f);
		int filled = Math.round(w * shown);
		if (filled <= 0) return;
		filled = Math.max(filled, Math.min(w, h));

		boolean animate = ConfigManager.get().look.animations;
		long now = System.currentTimeMillis();
		if (animate && fraction >= 1) {
			float pulse = (float) (0.5 + 0.5 * Math.sin(now / 250.0));
			round(g, x - 1, y - 1, w + 2, h + 2, h / 2 + 1, alpha(colour, 0.2f + 0.35f * pulse));
		}
		gradient(g, x, y, filled, h, h / 2, mix(colour, 0xFFFFFFFF, 0.3f), colour);
		if (animate) {
			int shine = (int) ((now % 2400) / 2400f * (w + 20)) - 10;
			int from = Math.max(h / 2, shine);
			int to = Math.min(filled - h / 2, shine + 6);
			if (to > from) g.fill(x + from, y, x + to, y + h, 0x38FFFFFF);
		}
	}

	/** An on/off switch, 24 by 12. */
	public static void toggle(GuiGraphicsExtractor g, String key, int x, int y, boolean on) {
		Theme theme = Theme.current();
		float t = Math.clamp(ease(key, on ? 1 : 0), 0f, 1f);
		round(g, x, y, 24, 12, 6, mix(alpha(theme.surface(), 1f), theme.accent(), t));
		round(g, x + 2 + Math.round(12 * t), y + 2, 8, 8, 4,
			theme.panels() ? 0xFFFFFFFF : mix(0xFFFFFFFF, 0xFF202020, t));
	}
}
