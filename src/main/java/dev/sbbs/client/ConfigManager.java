// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.client.ui.SettingsScreen;
import io.github.notenoughupdates.moulconfig.managed.ManagedConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/**
 * Holds the MoulConfig-managed settings instance.
 *
 * <p>MoulConfig reads and writes {@code config/sbbs.json} but never saves by itself,
 * so whatever changes a setting calls {@link #save()}.
 *
 * <p>Persistence is Gson with {@code excludeFieldsWithoutExposeAnnotation}, so a field
 * of {@link SbbsConfig} is only remembered if it carries {@code @Expose} — and it is
 * remembered by field name, so renaming one silently resets it.
 */
public final class ConfigManager {

	private static ManagedConfig<SbbsConfig> managed;

	private ConfigManager() {
	}

	public static ManagedConfig<SbbsConfig> managed() {
		if (managed == null) {
			managed = ManagedConfig.create(
				FabricLoader.getInstance().getConfigDir().resolve("sbbs.json").toFile(),
				SbbsConfig.class);
		}
		return managed;
	}

	/** The live settings object. Fields may be read directly. */
	public static SbbsConfig get() {
		return managed().getInstance();
	}

	/** Persists the current values; only needed after changing a field in code. */
	public static void save() {
		managed().saveToFile();
	}

	/** The settings screen, for {@code /sbbs settings} and for Mod Menu's Config button. */
	public static Screen createScreen(Screen parent) {
		return new SettingsScreen(parent);
	}
}
