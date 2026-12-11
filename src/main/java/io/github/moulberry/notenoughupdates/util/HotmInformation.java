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

package io.github.moulberry.notenoughupdates.util;

/** Port partiel de HotmInformation : seul le multiplicateur de Quick Forge est necessaire aux recettes. */
public class HotmInformation {
	private static final int[] QUICK_FORGE_MULTIPLIERS = {
		985, 970, 955, 940, 925, 910, 895, 880, 865, 850,
		845, 840, 835, 830, 825, 820, 815, 810, 805, 700
	};

	/** 1000 = 100% du temps restant, 700 = 70%. */
	public static int getQuickForgeMultiplier(int level) {
		if (level <= 0) return 1000;
		return level > 20 ? -1 : QUICK_FORGE_MULTIPLIERS[level - 1];
	}
}
