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
import io.github.moulberry.notenoughupdates.overlays.MiningOverlay;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Map;

/** Alerte titane (bloc de diorite polie apparu a proximite) et solveur du Puzzler. */
public class MiningStuff {
	private static BlockPos overlayLoc = null;
	private static long titaniumNotifMillis = 0;
	private static Object lastLevel = null;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(MiningStuff::renderWorld);
	}

	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			overlayLoc = null;
		}
	}

	/** Appele par dev.sbbs.mixin.BlockUpdateMixin a la reception d'un changement de bloc. */
	public static void onBlockChange(BlockPos pos, BlockState state) {
		if (!NotEnoughUpdates.INSTANCE.config.mining.titaniumAlert) return;
		String loc = SBInfo.getInstance().getLocation();
		if (loc == null || !loc.startsWith("mining_") || !state.is(Blocks.POLISHED_DIORITE)) return;
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;

		for (Map.Entry<String, Float> entry : MiningOverlay.commissionProgress.entrySet()) {
			if (!entry.getKey().contains("Titanium")) continue;
			if (entry.getValue() == 1f) return;
			if (mc.level.getBlockState(pos).is(Blocks.POLISHED_DIORITE)) return;
			boolean anyAir = false;
			for (var dir : net.minecraft.core.Direction.values()) {
				if (mc.level.getBlockState(pos.relative(dir)).isAir()) {
					anyAir = true;
					break;
				}
			}
			if (!anyAir && NotEnoughUpdates.INSTANCE.config.mining.titaniumAlertMustBeVisible) return;
			if (pos.distSqr(mc.player.blockPosition()) < 12 * 12) titaniumNotifMillis = System.currentTimeMillis();
			return;
		}
	}

	public static void renderHud(GuiGraphicsExtractor g) {
		if (!NotEnoughUpdates.INSTANCE.config.mining.titaniumAlert || titaniumNotifMillis <= 0) return;
		int delta = (int) (System.currentTimeMillis() - titaniumNotifMillis);
		int notifLen = 5000;
		int fadeLen = 500;
		if (delta <= 0 || delta >= notifLen) return;

		var mc = Minecraft.getInstance();
		int width = mc.getWindow().getGuiScaledWidth();
		int height = mc.getWindow().getGuiScaledHeight();
		double factor = (Math.sin(delta * 2 * Math.PI / 1000) + 1) / 2;
		int colour = (int) (0xcc * factor + 0xff * (1 - factor));
		int alpha = 255;
		if (delta < fadeLen) alpha = delta * 255 / fadeLen;
		else if (delta > notifLen - fadeLen) alpha = (notifLen - delta) * 255 / fadeLen;
		if (alpha <= 10) return;

		String text = "Titanium has spawned nearby!";
		var font = mc.font;
		float scale = Math.min(4f, (width - 40f) / Math.max(1, font.width(text)));
		g.pose().pushMatrix();
		g.pose().translate(width / 2f, height / 2f);
		g.pose().scale(scale, scale);
		g.text(font, text, -font.width(text) / 2, -4, colour | (colour << 8) | (colour << 16) | (alpha << 24), true);
		g.pose().popMatrix();
	}

	private static void renderWorld(LevelRenderContext context) {
		if (overlayLoc == null) return;
		Gizmos.cuboid(new AABB(overlayLoc).inflate(0.01), GizmoStyle.strokeAndFill(0xFF00FF64, 2f, 0x6600FF64)).setAlwaysOnTop();
	}

	/** Appele pour chaque message de chat (texte brut). */
	public static void onChat(String plain) {
		if (!NotEnoughUpdates.INSTANCE.config.mining.puzzlerSolver) {
			overlayLoc = null;
			return;
		}
		if (!plain.startsWith("[NPC] Puzzler") || !plain.contains(":")) return;
		String clean = Utils.cleanColour(plain).split(":", 2)[1].trim();

		BlockPos pos = new BlockPos(181, 195, 135);
		for (int i = 0; i < clean.length(); i++) {
			char c = clean.charAt(i);
			if (c == '\u25C0') pos = pos.offset(1, 0, 0);
			else if (c == '\u25B2') pos = pos.offset(0, 0, 1);
			else if (c == '\u25BC') pos = pos.offset(0, 0, -1);
			else if (c == '\u25B6') pos = pos.offset(-1, 0, 0);
			else return;
		}
		overlayLoc = pos;
	}
}
