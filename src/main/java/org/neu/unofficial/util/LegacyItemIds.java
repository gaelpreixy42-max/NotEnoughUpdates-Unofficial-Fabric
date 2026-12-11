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

package org.neu.unofficial.util;

import java.util.Map;

/** Identifiants numeriques 1.8.9 des objets les plus courants (l'API Hypixel renvoie encore des ids numeriques). */
public final class LegacyItemIds {
	private LegacyItemIds() {}

	private static final Map<Integer, String> IDS = Map.ofEntries(
		Map.entry(1, "stone"), Map.entry(2, "grass"), Map.entry(3, "dirt"), Map.entry(4, "cobblestone"),
		Map.entry(5, "planks"), Map.entry(6, "sapling"), Map.entry(7, "bedrock"), Map.entry(12, "sand"),
		Map.entry(13, "gravel"), Map.entry(14, "gold_ore"), Map.entry(15, "iron_ore"), Map.entry(16, "coal_ore"),
		Map.entry(17, "log"), Map.entry(18, "leaves"), Map.entry(20, "glass"), Map.entry(21, "lapis_ore"),
		Map.entry(24, "sandstone"), Map.entry(35, "wool"), Map.entry(41, "gold_block"), Map.entry(42, "iron_block"),
		Map.entry(46, "tnt"), Map.entry(49, "obsidian"), Map.entry(54, "chest"), Map.entry(56, "diamond_ore"),
		Map.entry(57, "diamond_block"), Map.entry(58, "crafting_table"), Map.entry(79, "ice"),
		Map.entry(80, "snow"), Map.entry(81, "cactus"), Map.entry(86, "pumpkin"), Map.entry(87, "netherrack"),
		Map.entry(89, "glowstone"), Map.entry(95, "stained_glass"), Map.entry(97, "monster_egg"),
		Map.entry(103, "melon_block"), Map.entry(106, "vine"), Map.entry(110, "mycelium"),
		Map.entry(116, "enchanting_table"), Map.entry(120, "end_portal_frame"), Map.entry(121, "end_stone"),
		Map.entry(130, "ender_chest"), Map.entry(133, "emerald_block"), Map.entry(145, "anvil"),
		Map.entry(160, "stained_glass_pane"), Map.entry(171, "carpet"), Map.entry(174, "packed_ice"),
		Map.entry(256, "iron_shovel"), Map.entry(257, "iron_pickaxe"), Map.entry(258, "iron_axe"),
		Map.entry(260, "apple"), Map.entry(261, "bow"), Map.entry(262, "arrow"), Map.entry(263, "coal"),
		Map.entry(264, "diamond"), Map.entry(265, "iron_ingot"), Map.entry(266, "gold_ingot"),
		Map.entry(267, "iron_sword"), Map.entry(268, "wooden_sword"), Map.entry(272, "stone_sword"),
		Map.entry(276, "diamond_sword"), Map.entry(277, "diamond_shovel"), Map.entry(278, "diamond_pickaxe"),
		Map.entry(279, "diamond_axe"), Map.entry(280, "stick"), Map.entry(283, "golden_sword"),
		Map.entry(287, "string"), Map.entry(288, "feather"), Map.entry(289, "gunpowder"),
		Map.entry(293, "diamond_hoe"), Map.entry(294, "golden_hoe"), Map.entry(295, "wheat_seeds"),
		Map.entry(296, "wheat"), Map.entry(297, "bread"), Map.entry(298, "leather_helmet"),
		Map.entry(299, "leather_chestplate"), Map.entry(300, "leather_leggings"), Map.entry(301, "leather_boots"),
		Map.entry(306, "iron_helmet"), Map.entry(307, "iron_chestplate"), Map.entry(308, "iron_leggings"),
		Map.entry(309, "iron_boots"), Map.entry(310, "diamond_helmet"), Map.entry(311, "diamond_chestplate"),
		Map.entry(312, "diamond_leggings"), Map.entry(313, "diamond_boots"), Map.entry(314, "golden_helmet"),
		Map.entry(315, "golden_chestplate"), Map.entry(316, "golden_leggings"), Map.entry(317, "golden_boots"),
		Map.entry(318, "flint"), Map.entry(319, "porkchop"), Map.entry(322, "golden_apple"),
		Map.entry(323, "sign"), Map.entry(325, "bucket"), Map.entry(334, "leather"), Map.entry(337, "clay_ball"),
		Map.entry(338, "reeds"), Map.entry(339, "paper"), Map.entry(340, "book"), Map.entry(341, "slime_ball"),
		Map.entry(344, "egg"), Map.entry(345, "compass"), Map.entry(346, "fishing_rod"), Map.entry(347, "clock"),
		Map.entry(348, "glowstone_dust"), Map.entry(349, "fish"), Map.entry(351, "dye"), Map.entry(352, "bone"),
		Map.entry(354, "cake"), Map.entry(358, "map"), Map.entry(360, "melon"), Map.entry(361, "pumpkin_seeds"),
		Map.entry(363, "beef"), Map.entry(365, "chicken"), Map.entry(367, "rotten_flesh"),
		Map.entry(368, "ender_pearl"), Map.entry(369, "blaze_rod"), Map.entry(370, "ghast_tear"),
		Map.entry(371, "gold_nugget"), Map.entry(372, "nether_wart"), Map.entry(373, "potion"),
		Map.entry(375, "spider_eye"), Map.entry(377, "blaze_powder"), Map.entry(378, "magma_cream"),
		Map.entry(379, "brewing_stand"), Map.entry(381, "ender_eye"), Map.entry(383, "spawn_egg"),
		Map.entry(384, "experience_bottle"), Map.entry(388, "emerald"), Map.entry(391, "carrot"),
		Map.entry(392, "potato"), Map.entry(395, "map"), Map.entry(397, "skull"), Map.entry(399, "nether_star"),
		Map.entry(406, "quartz"), Map.entry(409, "prismarine_shard"), Map.entry(410, "prismarine_crystals"),
		Map.entry(411, "rabbit"), Map.entry(423, "mutton"), Map.entry(425, "banner")
	);

	/** Nom 1.8.9 sans namespace, ou null si l'id n'est pas dans la table. */
	public static String name(int id) {
		return IDS.get(id);
	}
}
