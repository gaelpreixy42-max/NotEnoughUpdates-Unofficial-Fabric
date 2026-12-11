/*
 * Copyright (C) 2022-2026 NotEnoughUpdates contributors and NotEnoughUpdates-Unofficial-Fabric contributors
 *
 * This file is part of NotEnoughUpdates-Unofficial-Fabric, an unofficial and modified port of NotEnoughUpdates
 * to Minecraft 26.x on Fabric. It is not affiliated with Moulberry or the NotEnoughUpdates team.
 *
 * NotEnoughUpdates-Unofficial-Fabric is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates-Unofficial-Fabric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates-Unofficial-Fabric. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.compat;

/** Remplace les utilitaires de net.minecraft.util.MathHelper (1.8.9) utilises par NEU. */
public final class MathHelper {
	private MathHelper() {}

	public static int clamp_int(int v, int min, int max) { return v < min ? min : Math.min(v, max); }

	public static float clamp_float(float v, float min, float max) { return v < min ? min : Math.min(v, max); }

	public static double clamp_double(double v, double min, double max) { return v < min ? min : Math.min(v, max); }

	public static int floor_double(double v) { return (int) Math.floor(v); }

	public static int ceiling_double_int(double v) { return (int) Math.ceil(v); }
}
