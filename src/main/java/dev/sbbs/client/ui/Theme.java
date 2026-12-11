// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.ui;

import dev.sbbs.client.Colours;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.SbbsConfig;

/** The palette everything is drawn with, resolved from the Look settings each time. */
public record Theme(int top, int bottom, int surface, int border, int accent, int accent2,
					int text, int muted, boolean panels) {

	private static final Theme[] PRESETS = {
		// Aurora
		new Theme(0x1B2140, 0x0E1022, 0x2A3158, 0x4A5590, 0xFF4DE8C2, 0xFF9B7BFF, 0xFFF2F4FF, 0xFF9AA3C7, true),
		// Safari
		new Theme(0x2B2A18, 0x17130C, 0x3E3A22, 0x7A6A35, 0xFFF2B544, 0xFF8FD16A, 0xFFFFF6E0, 0xFFBDAF8C, true),
		// Neon
		new Theme(0x12081C, 0x05040A, 0x24123A, 0x7B2FA8, 0xFFFF4FD8, 0xFF37E6FF, 0xFFFFFFFF, 0xFFB49BCB, true),
		// Glass
		new Theme(0x4A5A6E, 0x232C38, 0x64758C, 0xAFC3DC, 0xFF8FD3FF, 0xFFD7F0FF, 0xFFFFFFFF, 0xFFC3CEDB, true),
		// Minimal
		new Theme(0x000000, 0x000000, 0x303030, 0x606060, 0xFFFFFFFF, 0xFFBBBBBB, 0xFFFFFFFF, 0xFFAAAAAA, false),
	};

	public static Theme current() {
		SbbsConfig.LookConfig look = ConfigManager.get().look;
		Theme base = PRESETS[look.theme >= 0 && look.theme < PRESETS.length ? look.theme : 0];
		if (!look.customAccent) return base;
		int accent = Colours.argb(look.accent, base.accent);
		return new Theme(base.top, base.bottom, base.surface, base.border, accent, accent,
			base.text, base.muted, base.panels);
	}

	/** The accent at a point along an edge; it drifts between the two when animation is on. */
	public int accentAt(float position) {
		SbbsConfig.LookConfig look = ConfigManager.get().look;
		float phase = look.flowingAccent && look.animations ? (System.currentTimeMillis() % 4000) / 4000f : 0;
		float wave = (float) (0.5 - 0.5 * Math.cos((position + phase) * Math.PI * 2));
		return Draw.mix(accent, accent2, wave);
	}
}
