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
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Champignons lumineux, Ender Nodes, tresors geles, coffres des Crystal Hollows et sortie des mineshafts.
 * Comme dans l'original, un bloc n'est marque que tant qu'on peut le voir.
 */
public class WorldHighlighters {
	/** Montures dont le porte-armure ne doit pas passer pour un tresor. */
	private static final String[] RIDEABLE_PETS = {
		"c1eb6df4736ae24dd12a3d00f91e6e3aa7ade6bbefb0978afef2f0f92461018f",
		"cb2b5d48e57577563aca31735519cb622219bc058b1f34648b67b8e71bc0fa",
		"a8abb471db0ab78703011979dc8b40798a941f3a4dec3ec61cbeec2af8cffe8",
		"41b830eb4082acec836bc835e40a11282bb51193315f91184337e8d3555583"
	};

	private static final Set<BlockPos> mushrooms = new HashSet<>();
	private static final Set<BlockPos> nodes = new HashSet<>();
	private static final Set<BlockPos> treasures = new HashSet<>();
	private static final Set<BlockPos> foundChests = new HashSet<>();
	private static final Set<BlockPos> chests = new HashSet<>();
	private static Object lastLevel;
	private static String lastMode = "";
	private static BlockPos mineshaftEntrance;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(WorldHighlighters::render);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) {
				foundChests.remove(hit.getBlockPos());
				chests.remove(hit.getBlockPos());
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean in(String mode) {
		return mode.equals(SBInfo.getInstance().getLocation());
	}

	private static boolean mushroomsOn() {
		return NotEnoughUpdates.INSTANCE.config.world.highlightGlowingMushrooms && in("farming_1");
	}

	private static boolean nodesOn() {
		return NotEnoughUpdates.INSTANCE.config.world.highlightEnderNodes && in("combat_3");
	}

	private static boolean treasuresOn() {
		return NotEnoughUpdates.INSTANCE.config.world.highlightFrozenTreasures &&
			SBInfo.getInstance().getScoreboardLocation().equals("Glacial Cave");
	}

	private static boolean chestsOn() {
		return NotEnoughUpdates.INSTANCE.config.world.highlightCrystalHollowChests && in("crystal_hollows");
	}

	private static boolean isMushroom(BlockState state) {
		return state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM);
	}

	private static boolean isNode(BlockState state) {
		return state.is(Blocks.END_STONE) || state.is(Blocks.OBSIDIAN) ||
			state.getBlock().getDescriptionId().endsWith("terracotta");
	}

	private static boolean canSee(BlockPos pos) {
		var mc = Minecraft.getInstance();
		Vec3 eye = mc.player.getEyePosition();
		for (int i = 0; i < 9; i++) {
			Vec3 target = i == 8 ? Vec3.atCenterOf(pos) : new Vec3(
				pos.getX() + ((i & 1) == 0 ? 0.01 : 0.99),
				pos.getY() + ((i & 2) == 0 ? 0.01 : 0.99),
				pos.getZ() + ((i & 4) == 0 ? 0.01 : 0.99));
			var hit = mc.level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() != HitResult.Type.BLOCK || hit.getBlockPos().equals(pos)) return true;
		}
		return false;
	}

	private static void add(Set<BlockPos> set, BlockPos pos, Predicate<BlockState> valid) {
		if (!set.contains(pos) && valid.test(Minecraft.getInstance().level.getBlockState(pos)) && canSee(pos)) set.add(pos);
	}

	private static boolean partial(double value, double expected) {
		return Math.abs(Math.abs(value % 1) - expected) < 0.01;
	}

	private static boolean centred(double value) {
		return Math.abs((value - 0.5) % 1) < 0.2;
	}

	/** Appele pour chaque particule recue. */
	public static void onParticle(ParticleOptions options, double x, double y, double z) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || NotEnoughUpdates.INSTANCE.config == null) return;
		if (options.getType() == ParticleTypes.ENTITY_EFFECT && mushroomsOn()) {
			if (partial(x, 0.5) && partial(y, 0.1) && partial(z, 0.5)) {
				add(mushrooms, BlockPos.containing(x, y, z), WorldHighlighters::isMushroom);
			}
		} else if (options.getType() == ParticleTypes.PORTAL && nodesOn()) {
			// les particules d'un node flottent contre l'une des faces du bloc
			boolean xc = centred(x), yc = centred(y), zc = centred(z);
			BlockPos pos = null;
			if (xc && zc && partial(y, 0.25)) pos = BlockPos.containing(x, y - 1, z);
			else if (xc && zc && partial(y, 0.75)) pos = BlockPos.containing(x, y + 1, z);
			else if (yc && zc && partial(x, 0.25)) pos = BlockPos.containing(x + 1, y, z);
			else if (yc && zc && partial(x, 0.75)) pos = BlockPos.containing(x - 1, y, z);
			else if (xc && yc && partial(z, 0.25)) pos = BlockPos.containing(x, y, z + 1);
			else if (xc && yc && partial(z, 0.75)) pos = BlockPos.containing(x, y, z - 1);
			if (pos != null) add(nodes, pos, WorldHighlighters::isNode);
		}
	}

	/** Appele avant qu'un changement de bloc recu du serveur soit applique. */
	public static void onBlockChange(BlockPos pos, BlockState state) {
		var mc = Minecraft.getInstance();
		if (!mc.isSameThread() || mc.level == null || mc.player == null || !state.is(Blocks.CHEST) || !chestsOn()) return;
		BlockState old = mc.level.getBlockState(pos);
		// seulement pres du joueur, pour ne pas marquer les coffres des autres
		if ((old.isAir() || old.is(Blocks.STONE)) &&
			mc.player.getBoundingBox().inflate(10).contains(Vec3.atLowerCornerOf(pos))) {
			foundChests.add(pos.immutable());
		}
	}

	private static boolean isRideable(String texture) {
		try {
			String json = new String(Base64.getDecoder().decode(texture.replace(";", "")), StandardCharsets.UTF_8);
			for (String pet : RIDEABLE_PETS) if (json.contains(pet)) return true;
		} catch (IllegalArgumentException ignored) {
		}
		return false;
	}

	private static void findTreasures(Minecraft mc) {
		for (var entity : mc.level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand)) continue;
			var head = stand.getItemBySlot(EquipmentSlot.HEAD);
			if (head.isEmpty()) continue;
			var profile = head.get(DataComponents.PROFILE);
			if (profile != null && profile.partialProfile().properties().get("textures").stream()
				.anyMatch(property -> isRideable(property.value()))) continue;
			treasures.add(stand.blockPosition().above());
		}
	}

	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			lastMode = "";
			mineshaftEntrance = null;
			mushrooms.clear();
			nodes.clear();
			treasures.clear();
			foundChests.clear();
			chests.clear();
		}
		if (mc.level == null || mc.player == null || NotEnoughUpdates.INSTANCE.config == null) return;

		String mode = SBInfo.getInstance().getLocation();
		if (mode != null && !mode.equals(lastMode)) {
			lastMode = mode;
			mineshaftEntrance = mode.equals("mineshaft") ? mc.player.blockPosition() : null;
		}

		if (treasuresOn()) findTreasures(mc);
		if (chestsOn()) {
			for (BlockPos pos : foundChests) add(chests, pos, state -> state.is(Blocks.CHEST));
			foundChests.removeIf(pos -> !mc.level.getBlockState(pos).is(Blocks.CHEST));
		}
		mushrooms.removeIf(pos -> !isMushroom(mc.level.getBlockState(pos)) || !canSee(pos));
		nodes.removeIf(pos -> !isNode(mc.level.getBlockState(pos)) || !canSee(pos));
		treasures.removeIf(pos -> !mc.level.getBlockState(pos).is(Blocks.ICE) || !canSee(pos));
		chests.removeIf(pos -> !mc.level.getBlockState(pos).is(Blocks.CHEST) || !canSee(pos));
	}

	private static void draw(Set<BlockPos> set, String special) {
		int colour = SpecialColour.specialToChromaRGB(special);
		for (BlockPos pos : set) {
			var shape = Minecraft.getInstance().level.getBlockState(pos).getShape(Minecraft.getInstance().level, pos);
			AABB box = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
			Gizmos.cuboid(box.inflate(0.002), GizmoStyle.strokeAndFill(colour | 0xFF000000, 2f, colour)).setAlwaysOnTop();
		}
	}

	private static void render(LevelRenderContext context) {
		var neu = NotEnoughUpdates.INSTANCE;
		var mc = Minecraft.getInstance();
		if (neu == null || neu.config == null || mc.level == null || mc.player == null) return;
		var cfg = neu.config.world;
		if (mushroomsOn()) draw(mushrooms, cfg.glowingMushroomColor2);
		if (nodesOn()) draw(nodes, cfg.enderNodeColor2);
		if (treasuresOn()) draw(treasures, cfg.frozenTreasuresColor2);
		if (chestsOn()) draw(chests, cfg.crystalHollowChestColor);
		if (neu.config.mining.mineshaftExitWaypoint && mineshaftEntrance != null && in("mineshaft")) {
			Gizmos.cuboid(new AABB(mineshaftEntrance), GizmoStyle.fill(0x7020CC00)).setAlwaysOnTop();
			Vec3 label = Vec3.atCenterOf(mineshaftEntrance.above());
			double scale = Math.max(1, mc.player.position().distanceTo(label) / 10);
			Gizmos.billboardText("\u00a7aExit", label,
				net.minecraft.gizmos.TextGizmo.Style.whiteAndCentered().withScale((float) (0.5 * scale))).setAlwaysOnTop();
		}
	}
}
