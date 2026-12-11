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

package io.github.moulberry.notenoughupdates.overlays;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.EnumChatFormatting;
import io.github.moulberry.notenoughupdates.core.config.Position;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class BonemerangOverlay extends TextOverlay {
	public BonemerangOverlay(
		Position position,
		Supplier<List<String>> dummyStrings,
		Supplier<TextOverlayStyle> styleSupplier
	) {
		super(position, dummyStrings, styleSupplier);
		INSTANCE = this;
	}

	public static BonemerangOverlay INSTANCE;

	public final Set<LivingEntity> bonemeragedEntities = new HashSet<>();

	@Override
	public boolean isEnabled() {
		return NotEnoughUpdates.INSTANCE.config.itemOverlays.enableBonemerangOverlay;
	}

	@Override
	public void updateFrequent() {
		if (NotEnoughUpdates.INSTANCE.config.itemOverlays.bonemerangFastUpdate) {
			updateOverlay();
		}
	}

	@Override
	public void update() {
		if (!NotEnoughUpdates.INSTANCE.config.itemOverlays.bonemerangFastUpdate) {
			updateOverlay();
		}
	}

	private void updateOverlay() {
		if (!isEnabled() &&
			NotEnoughUpdates.INSTANCE.config.itemOverlays.highlightTargeted) {
			overlayStrings = null;
			return;
		}
		overlayStrings = new ArrayList<>();

		bonemeragedEntities.clear();
		var p = Minecraft.getInstance().player;
		var level = Minecraft.getInstance().level;
		if (p == null || level == null) return;

		ItemStack held = p.getMainHandItem();
		String internal = held.isEmpty() ? null : NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(held);

		if (internal != null && (internal.equals("BONE_BOOMERANG") || internal.equals("STARRED_BONE_BOOMERANG"))) {
			HashMap<Integer, String> map = new HashMap<>();

			float stepSize = 0.15f;
			float bonemerangDistance = 15;

			Vec3 position = p.getEyePosition();
			Vec3 look = p.getLookAngle();
			Vec3 step = look.scale(stepSize / look.length());

			for (int i = 0; i < Math.floor(bonemerangDistance / stepSize) - 2; i++) {
				AABB bb = new AABB(position.x - 0.75f, position.y - 0.1, position.z - 0.75f,
					position.x + 0.75f, position.y + 0.25, position.z + 0.75
				);

				BlockPos blockPos = BlockPos.containing(position);
				var state = level.getBlockState(blockPos);
				if (!state.isAir() && state.isCollisionShapeFullBlock(level, blockPos)) {
					map.put(0, EnumChatFormatting.RED + "Bonemerang will break!");
					break;
				}

				for (Entity entity : level.getEntities(p, bb)) {
					if (entity instanceof LivingEntity living && !(entity instanceof ArmorStand) && !entity.isInvisible()) {
						bonemeragedEntities.add(living);
					}
				}

				position = position.add(step);
			}
			if (NotEnoughUpdates.INSTANCE.config.itemOverlays.enableBonemerangOverlay) {
				map.put(
					1,
					EnumChatFormatting.GRAY + "Targets: " + EnumChatFormatting.GOLD + EnumChatFormatting.BOLD +
						bonemeragedEntities.size()
				);
				for (int index : NotEnoughUpdates.INSTANCE.config.itemOverlays.bonemerangOverlayText) {
					if (map.containsKey(index)) {
						overlayStrings.add(map.get(index));
					}
				}
			}
		}

		if (overlayStrings.isEmpty()) overlayStrings = null;
	}
}
