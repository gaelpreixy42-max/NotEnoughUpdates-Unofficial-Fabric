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

package io.github.moulberry.notenoughupdates.core;

import io.github.moulberry.notenoughupdates.compat.ScaledResolution;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.ArrayList;
import java.util.List;

/** Pile de zones de decoupe (coordonnees GUI) basee sur enableScissor / disableScissor du moteur moderne. */
public class GlScissorStack {
	private static final List<int[]> stack = new ArrayList<>();

	public static void push(int left, int top, int right, int bottom, ScaledResolution scaledResolution) {
		var g = Utils.graphics();
		if (g == null) return;
		float tx = g.pose().m20(), ty = g.pose().m21();
		g.enableScissor(Math.round(left - tx), Math.round(top - ty), Math.round(right - tx), Math.round(bottom - ty));
		stack.add(new int[]{left, top, right, bottom});
	}

	public static void pop(ScaledResolution scaledResolution) {
		var g = Utils.graphics();
		if (g == null || stack.isEmpty()) return;
		stack.remove(stack.size() - 1);
		g.disableScissor();
	}

	public static void clear() {
		var g = Utils.graphics();
		while (!stack.isEmpty()) {
			stack.remove(stack.size() - 1);
			if (g != null) g.disableScissor();
		}
	}

	public static void disableTemporary() {}

	public static void refresh(ScaledResolution scaledResolution) {}
}
