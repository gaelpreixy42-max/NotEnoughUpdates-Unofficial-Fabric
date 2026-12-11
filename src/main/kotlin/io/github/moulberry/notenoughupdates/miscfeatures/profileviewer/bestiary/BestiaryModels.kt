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
package io.github.moulberry.notenoughupdates.miscfeatures.profileviewer.bestiary

import net.minecraft.world.item.ItemStack


/**
 * Individual mob entry in the Bestiary
 */
data class Mob(
    val name: String, val icon: ItemStack, val kills: Double, val deaths: Double, val mobLevelData: MobLevelData
)

/**
 * A Bestiary category as defined in `constants/bestiary.json`
 */
data class Category(
    val id: String,
    val name: String,
    val icon: ItemStack,
    val mobs: List<Mob>,
    val subCategories: List<Category>,
    val familyData: FamilyData
)

/**
 * Level data for one specific mob
 */
data class MobLevelData(
    val level: Int, val maxLevel: Boolean, val progress: Double, val totalProgress: Double, val mobKillData: MobKillData
)

/**
 * Kills data for one specific mob
 */
data class MobKillData(
    val tierKills: Double, val tierReq: Double, val cappedKills: Double, val cap: Double
)

/**
 * Family data for one specific category
 */
data class FamilyData(
    val found: Int, val completed: Int, val total: Int
)
