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

package io.github.moulberry.notenoughupdates.miscfeatures;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Sphere de blocs colores autour d'un point choisi (/neuzeesphere). */
public class NullzeeSphere {
	/** Seuls les blocs proches du joueur sont dessines, pour qu'un grand rayon reste fluide. */
	private static final int VIEW = 48;
	public static final float MAX_RADIUS = 100;

	public static boolean enabled = false;
	public static BlockPos center = BlockPos.ZERO;
	private static float radius = 20;
	private static List<BlockPos> shell = null;

	public static void setRadius(float value) {
		radius = Math.min(value, MAX_RADIUS);
		shell = null;
	}

	public static float getRadius() {
		return radius;
	}

	private static List<BlockPos> shell() {
		if (shell != null) return shell;
		shell = new ArrayList<>();
		int r = (int) Math.ceil(radius) + 1;
		double min = (radius - 0.5) * (radius - 0.5);
		double max = (radius + 0.5) * (radius + 0.5);
		for (int x = -r; x <= r; x++) {
			for (int y = -r; y <= r; y++) {
				for (int z = -r; z <= r; z++) {
					int distance = x * x + y * y + z * z;
					if (distance >= min && distance <= max) shell.add(new BlockPos(x, y, z));
				}
			}
		}
		return shell;
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
			var player = Minecraft.getInstance().player;
			if (!enabled || player == null) return;
			BlockPos near = player.blockPosition().subtract(center);
			for (BlockPos offset : shell()) {
				if (offset.distSqr(near) > VIEW * VIEW) continue;
				Gizmos.cuboid(new AABB(center.offset(offset)).inflate(0.001), GizmoStyle.fill(0xB4FF9900));
			}
		});
	}
}
