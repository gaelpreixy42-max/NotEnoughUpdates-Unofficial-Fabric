/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscfeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Affiche la zone d'effet des cristaux de minions / zones (coque spherique de blocs). */
public class CrystalOverlay {
	private enum CrystalType {
		FARMING_MINION(8, 0xDAA520),
		MINING_MINION(40, 0x6e5a49),
		FORAGING_MINION(12, 0x01a552),
		DESERT(16, 0xfff178),
		FISHING(15, 0x1972a6),
		WART(5, 0x821530),
		WHEAT(6, 0xff9d00),
		WINTER(16, 0x3ffcff);

		final int radius, rgb;
		int updates = 0;
		Set<BlockPos> offsets;

		CrystalType(int radius, int rgb) {
			this.radius = radius;
			this.rgb = rgb;
		}

		Set<BlockPos> offsets() {
			if (offsets != null) return offsets;
			offsets = new HashSet<>();
			for (int x = -radius; x <= radius; x++)
				for (int y = -radius; y <= radius; y++)
					for (int z = -radius; z <= radius; z++) {
						float distSq = (x - 0.5f) * (x - 0.5f) + y * y + (z - 0.5f) * (z - 0.5f);
						if (distSq > (radius - 1) * (radius - 1) && distSq < radius * radius) offsets.add(new BlockPos(x, y, z));
					}
			return offsets;
		}
	}

	private static final Map<String, CrystalType> SKULL_ID = new HashMap<>();

	static {
		SKULL_ID.put("d9c3168a-8654-3dd8-b297-4d3b7e55b95a", CrystalType.FARMING_MINION);
		SKULL_ID.put("949d100c-aa74-3b09-a642-af5529f808aa", CrystalType.MINING_MINION);
		SKULL_ID.put("bd79a474-cf07-3f8c-b5a4-98657c33520a", CrystalType.FORAGING_MINION);
		SKULL_ID.put("2e474ee3-5361-3218-84db-880eb1cface1", CrystalType.FISHING);
		SKULL_ID.put("7a237e5c-ca9a-3dc1-b1d9-b385fc200aa7", CrystalType.WINTER);
	}

	private static long displayMillis = 0;
	private static final HashMap<CrystalType, BlockPos> crystals = new HashMap<>();
	private static Object lastLevel;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(CrystalOverlay::render);
	}

	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			crystals.clear();
		}
		var cfg = NotEnoughUpdates.INSTANCE.config.itemOverlays;
		if (!cfg.enableCrystalOverlay || mc.level == null || mc.player == null) return;

		long now = System.currentTimeMillis();
		if (cfg.alwaysShowCrystal) {
			displayMillis = now;
		} else {
			if (now - displayMillis > 10_000) {
				crystals.clear();
				displayMillis = -1;
			}
			String internal = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(mc.player.getMainHandItem());
			if (internal != null && internal.endsWith("_CRYSTAL") && !internal.equals("POWER_CRYSTAL")) displayMillis = now;
			if (displayMillis < 0) return;
		}

		Set<CrystalType> found = new HashSet<>();
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand) || !stand.isSmall()) continue;
			ItemStack helmet = stand.getItemBySlot(EquipmentSlot.HEAD);
			if (!helmet.is(Items.PLAYER_HEAD)) continue;
			ResolvableProfile profile = helmet.get(DataComponents.PROFILE);
			if (profile == null || profile.partialProfile() == null || profile.partialProfile().id() == null) continue;
			CrystalType type = SKULL_ID.get(profile.partialProfile().id().toString());
			if (type == null) continue;
			found.add(type);
			BlockPos pos = BlockPos.containing(stand.getX(), stand.getY() + 0.5, stand.getZ());
			BlockPos old = crystals.get(type);
			if (old == null) {
				crystals.put(type, pos);
			} else if (old.equals(pos)) {
				type.updates = 0;
			} else if (++type.updates >= 3) {
				type.updates = 0;
				crystals.put(type, pos);
			}
		}
		crystals.keySet().retainAll(found);
	}

	private static void render(LevelRenderContext context) {
		if (!NotEnoughUpdates.INSTANCE.config.itemOverlays.enableCrystalOverlay || displayMillis < 0 || crystals.isEmpty()) return;
		var mc = Minecraft.getInstance();
		if (mc.player == null) return;
		double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
		int drawn = 0;
		for (Map.Entry<CrystalType, BlockPos> e : crystals.entrySet()) {
			CrystalType type = e.getKey();
			BlockPos c = e.getValue();
			int fill = (0x50 << 24) | type.rgb;
			double grow = 0.001 * (type.ordinal() + 1);
			for (BlockPos o : type.offsets()) {
				double x = c.getX() + o.getX(), y = c.getY() + o.getY(), z = c.getZ() + o.getZ();
				double dx = x - px, dy = y - py, dz = z - pz;
				if (dx * dx + dy * dy + dz * dz > 32 * 32) continue; // limite de distance (perf)
				if (++drawn > 6000) return;
				Gizmos.cuboid(new AABB(x, y, z, x + 1, y + 1, z + 1).inflate(grow), GizmoStyle.fill(fill));
			}
		}
	}
}
