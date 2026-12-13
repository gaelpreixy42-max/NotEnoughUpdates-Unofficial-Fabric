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

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.SpecialColour;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * Colore les murs fissures, distributeurs, leviers, fils, coffres et chauves-souris des donjons.
 * L'original recolorait les textures ; ici des boites colorees sont posees dessus, cachees par les murs.
 */
public class DungeonBlockOverlay {
	private static final int CHUNKS = 2;
	private static final int HEIGHT = 24;

	private static final List<BlockPos> found = new ArrayList<>();
	private static Object lastLevel;
	private static long lastScan;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(DungeonBlockOverlay::render);
	}

	private static boolean wanted(BlockState state) {
		var block = state.getBlock();
		return block == Blocks.CRACKED_STONE_BRICKS || block == Blocks.DISPENSER || block == Blocks.LEVER ||
			block == Blocks.TRIPWIRE || block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST;
	}

	private static void scan(Minecraft mc) {
		found.clear();
		BlockPos centre = mc.player.blockPosition();
		int cx = SectionPos.blockToSectionCoord(centre.getX());
		int cz = SectionPos.blockToSectionCoord(centre.getZ());
		for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) {
			for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
				if (!(mc.level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
				LevelChunkSection[] sections = chunk.getSections();
				for (int i = 0; i < sections.length; i++) {
					int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
					if (baseY > centre.getY() + HEIGHT || baseY + 15 < centre.getY() - HEIGHT) continue;
					if (!sections[i].maybeHas(DungeonBlockOverlay::wanted)) continue;
					for (int bx = 0; bx < 16; bx++) {
						for (int by = 0; by < 16; by++) {
							for (int bz = 0; bz < 16; bz++) {
								if (wanted(sections[i].getBlockState(bx, by, bz))) {
									found.add(new BlockPos(SectionPos.sectionToBlockCoord(x) + bx, baseY + by,
										SectionPos.sectionToBlockCoord(z) + bz));
								}
							}
						}
					}
				}
			}
		}
	}

	/** @param maxAlpha limite l'opacite pour les petits objets, dont l'etat doit rester visible */
	private static void fill(AABB box, String special, int maxAlpha) {
		int colour = SpecialColour.specialToChromaRGB(special);
		int alpha = colour >>> 24;
		if (alpha < 10) return;
		Gizmos.cuboid(box, GizmoStyle.fill(Math.min(alpha, maxAlpha) << 24 | colour & 0xFFFFFF));
	}

	private static void render(LevelRenderContext context) {
		var neu = NotEnoughUpdates.INSTANCE;
		var mc = Minecraft.getInstance();
		if (neu == null || neu.config == null || mc.level == null || mc.player == null) return;
		var cfg = neu.config.dungeons;
		if (!cfg.enableDungBlockOverlay || !neu.hasSkyblockScoreboard() ||
			!cfg.dungeonBlocksEverywhere && !"dungeon".equals(SBInfo.getInstance().getLocation())) return;

		long now = System.currentTimeMillis();
		if (mc.level != lastLevel || now - lastScan > (cfg.slowDungeonBlocks ? 1000 : 300)) {
			lastLevel = mc.level;
			lastScan = now;
			scan(mc);
		}

		for (BlockPos pos : found) {
			BlockState state = mc.level.getBlockState(pos);
			if (!wanted(state)) continue;
			var shape = state.getShape(mc.level, pos);
			if (shape.isEmpty()) continue;
			AABB box = shape.bounds().move(pos).inflate(0.002);
			var block = state.getBlock();
			if (block == Blocks.CRACKED_STONE_BRICKS) fill(box, cfg.dungCrackedColour, 255);
			else if (block == Blocks.CHEST) fill(box, cfg.dungChestColour, 160);
			else if (block == Blocks.TRAPPED_CHEST) fill(box, cfg.dungTrappedChestColour, 160);
			else if (block == Blocks.LEVER) fill(box, cfg.dungLeverColour, 110);
			else if (block == Blocks.TRIPWIRE) fill(box, cfg.dungTripWireColour, 160);
			else {
				// seule la face avant du distributeur, comme la texture de l'original
				var face = state.getValue(DispenserBlock.FACING);
				if (face.getAxis().isVertical()) continue;
				var n = face.getUnitVec3();
				AABB full = new AABB(pos);
				fill(new AABB(
					n.x > 0 ? full.maxX : full.minX, full.minY, n.z > 0 ? full.maxZ : full.minZ,
					n.x < 0 ? full.minX : full.maxX, full.maxY, n.z < 0 ? full.minZ : full.maxZ
				).inflate(0.003), cfg.dungDispenserColour, 255);
			}
		}

		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		for (var entity : mc.level.entitiesForRendering()) {
			if (!(entity instanceof Bat bat) || bat.isInvisible()) continue;
			fill(bat.getBoundingBox().move(bat.getPosition(partial).subtract(bat.position())), cfg.dungBatColour, 110);
		}
	}
}
