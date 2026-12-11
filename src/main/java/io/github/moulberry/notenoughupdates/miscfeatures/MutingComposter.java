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
import io.github.moulberry.notenoughupdates.util.SBInfo;

import java.util.Set;

/** Coupe les sons du composteur dans le jardin (appele par dev.sbbs.mixin.SoundEngineMuteMixin). */
public class MutingComposter {
	// Equivalents modernes de mob.wolf.growl, tile.piston.out, liquid.water, mob.chicken.plop
	private static final Set<String> MUTABLE = Set.of(
		"entity.wolf.growl", "block.piston.extend", "block.water.ambient", "entity.chicken.egg");

	public static boolean shouldMute(String soundPath) {
		return MUTABLE.contains(soundPath)
			&& "garden".equals(SBInfo.getInstance().getLocation())
			&& NotEnoughUpdates.INSTANCE.config.garden.muteComposterSounds;
	}
}
