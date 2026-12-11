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
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.TabListUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;

/** Solveur de la boussole de souhait (Crystal Hollows) : deux utilisations -> intersection des deux droites de particules. */
public class CrystalWishingCompassSolver {
	enum SolverState {
		NOT_STARTED, PROCESSING_FIRST_USE, NEED_SECOND_COMPASS, PROCESSING_SECOND_USE, SOLVED,
		FAILED_EXCEPTION, FAILED_TIMEOUT_NO_REPEATING, FAILED_TIMEOUT_NO_PARTICLES,
		FAILED_INTERSECTION_CALCULATION, FAILED_INVALID_SOLUTION
	}

	enum CompassTarget {GOBLIN_QUEEN, GOBLIN_KING, BAL, JUNGLE_TEMPLE, ODAWA, PRECURSOR_CITY, MINES_OF_DIVAN, CRYSTAL_NUCLEUS}

	enum Crystal {AMBER, AMETHYST, JADE, SAPPHIRE, TOPAZ}

	enum HollowsZone {CRYSTAL_NUCLEUS, JUNGLE, MITHRIL_DEPOSITS, GOBLIN_HOLDOUT, PRECURSOR_REMNANTS, MAGMA_FIELDS}

	enum CompassState {WAITING_FOR_FIRST_PARTICLE, COMPUTING_LAST_PARTICLE, COMPLETED, FAILED_TIMEOUT_NO_REPEATING, FAILED_TIMEOUT_NO_PARTICLES}

	enum HandleCompassResult {SUCCESS, LOCATION_TOO_CLOSE, STILL_PROCESSING_PRIOR_USE, POSSIBLE_TARGETS_CHANGED, NO_PARTICLES_FOR_PREVIOUS_COMPASS, PLAYER_IN_NUCLEUS}

	private static final CrystalWishingCompassSolver INSTANCE = new CrystalWishingCompassSolver();

	public static CrystalWishingCompassSolver getInstance() { return INSTANCE; }

	private static final AABB NUCLEUS_BB = new AABB(462, 63, 461, 564, 181, 565);
	private static final AABB HOLLOWS_BB = new AABB(201, 30, 201, 824, 189, 824);
	private static final AABB PRECURSOR_REMNANTS_BB = new AABB(512, 63, 512, 824, 189, 824);
	private static final AABB MITHRIL_DEPOSITS_BB = new AABB(512, 63, 201, 824, 189, 513);
	private static final AABB GOBLIN_HOLDOUT_BB = new AABB(201, 63, 512, 513, 189, 824);
	private static final AABB JUNGLE_BB = new AABB(201, 63, 201, 513, 189, 513);
	private static final AABB MAGMA_FIELDS_BB = new AABB(201, 30, 201, 824, 64, 824);
	private static final AABB PRECURSOR_CITY_BB = new AABB(0, 0, 0, 107, 122, 107);
	private static final AABB GOBLIN_KING_BB = new AABB(0, 0, 0, 59, 53, 56);
	private static final AABB GOBLIN_QUEEN_BB = new AABB(0, 0, 0, 108, 114, 108);
	private static final AABB JUNGLE_TEMPLE_BB = new AABB(0, 0, 0, 108, 120, 108);
	private static final AABB ODAWA_BB = new AABB(0, 0, 0, 53, 46, 54);
	private static final AABB MINES_OF_DIVAN_BB = new AABB(0, 0, 0, 108, 125, 108);
	private static final Vec3 JUNGLE_DOOR_OFFSET_FROM_CRYSTAL = new Vec3(-57, 36, -21);
	private static final double MAX_DISTANCE_BETWEEN_PARTICLES = 0.6;
	private static final double MAX_DISTANCE_FROM_USE_TO_FIRST_PARTICLE = 9.0;
	private static final double MINIMUM_DISTANCE_SQ_BETWEEN_COMPASSES = 64.0;
	public static final long ALL_PARTICLES_MAX_MILLIS = 5000L;

	private SolverState solverState = SolverState.NOT_STARTED;
	private Compass firstCompass, secondCompass;
	private EnumSet<CompassTarget> possibleTargets;
	private Vec3 solution;
	private EnumSet<CompassTarget> solutionPossibleTargets;
	private Object lastLevel;

	private static boolean inside(AABB bb, Vec3 v) {
		return v.x > bb.minX && v.x < bb.maxX && v.y > bb.minY && v.y < bb.maxY && v.z > bb.minZ && v.z < bb.maxZ;
	}

	public static HollowsZone getZoneForCoords(Vec3 c) {
		if (inside(NUCLEUS_BB, c)) return HollowsZone.CRYSTAL_NUCLEUS;
		if (inside(JUNGLE_BB, c)) return HollowsZone.JUNGLE;
		if (inside(MITHRIL_DEPOSITS_BB, c)) return HollowsZone.MITHRIL_DEPOSITS;
		if (inside(GOBLIN_HOLDOUT_BB, c)) return HollowsZone.GOBLIN_HOLDOUT;
		if (inside(PRECURSOR_REMNANTS_BB, c)) return HollowsZone.PRECURSOR_REMNANTS;
		if (inside(MAGMA_FIELDS_BB, c)) return HollowsZone.MAGMA_FIELDS;
		throw new IllegalArgumentException("Coordinates do not fall in known zone: " + c);
	}

	private static Vec3 vec(BlockPos p) { return new Vec3(p.getX(), p.getY(), p.getZ()); }

	private void reset() {
		solverState = SolverState.NOT_STARTED;
		firstCompass = null;
		secondCompass = null;
		possibleTargets = null;
		solution = null;
		solutionPossibleTargets = null;
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player
				&& INSTANCE.onUse(player.getItemInHand(hand))) return InteractionResult.FAIL;
			return InteractionResult.PASS;
		});
		LevelRenderEvents.BEFORE_GIZMOS.register(INSTANCE::render);
	}

	public void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			reset();
		}
	}

	/** @return true si l'utilisation doit etre annulee */
	private boolean onUse(ItemStack held) {
		var mc = Minecraft.getInstance();
		if (!NotEnoughUpdates.INSTANCE.config.mining.wishingCompassSolver
			|| !"crystal_hollows".equals(SBInfo.getInstance().getLocation()) || mc.player == null) return false;
		if (!"WISHING_COMPASS".equals(NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(held))) return false;
		try {
			switch (handleCompassUse(mc.player.blockPosition())) {
				case SUCCESS:
					return false;
				case STILL_PROCESSING_PRIOR_USE:
					Utils.addChatMessage("\u00a7e[NEU] Wait a little longer before using the wishing compass again.");
					return true;
				case LOCATION_TOO_CLOSE:
					Utils.addChatMessage("\u00a7e[NEU] Move a little further before using the wishing compass again.");
					return true;
				case POSSIBLE_TARGETS_CHANGED:
					Utils.addChatMessage("\u00a7e[NEU] Possible wishing compass targets have changed. Solver has been reset.");
					return true;
				case NO_PARTICLES_FOR_PREVIOUS_COMPASS:
					Utils.addChatMessage("\u00a7e[NEU] No particles detected for prior compass use. Need another position to solve.");
					return false;
				case PLAYER_IN_NUCLEUS:
					Utils.addChatMessage("\u00a7e[NEU] Wishing compass must be used outside the nucleus for accurate results.");
					return true;
			}
		} catch (Exception e) {
			Utils.addChatMessage("\u00a7c[NEU] Error processing wishing compass action - see log for details");
			e.printStackTrace();
			solverState = SolverState.FAILED_EXCEPTION;
			return true;
		}
		return false;
	}

	private HandleCompassResult handleCompassUse(BlockPos playerPos) {
		long now = System.currentTimeMillis();
		switch (solverState) {
			case PROCESSING_SECOND_USE:
			case PROCESSING_FIRST_USE: {
				long last = solverState == SolverState.PROCESSING_SECOND_USE && secondCompass != null
					? secondCompass.whenUsedMillis : (firstCompass != null ? firstCompass.whenUsedMillis : 0);
				if (last != 0 && now > last + ALL_PARTICLES_MAX_MILLIS) return HandleCompassResult.NO_PARTICLES_FOR_PREVIOUS_COMPASS;
				return HandleCompassResult.STILL_PROCESSING_PRIOR_USE;
			}
			case SOLVED, FAILED_EXCEPTION, FAILED_TIMEOUT_NO_REPEATING, FAILED_TIMEOUT_NO_PARTICLES,
				FAILED_INTERSECTION_CALCULATION, FAILED_INVALID_SOLUTION, NOT_STARTED:
				reset();
				if (inside(NUCLEUS_BB, vec(playerPos))) return HandleCompassResult.PLAYER_IN_NUCLEUS;
				firstCompass = new Compass(playerPos, now);
				solverState = SolverState.PROCESSING_FIRST_USE;
				possibleTargets = calculatePossibleTargets();
				return HandleCompassResult.SUCCESS;
			case NEED_SECOND_COMPASS:
				if (firstCompass.whereUsed.distSqr(playerPos) < MINIMUM_DISTANCE_SQ_BETWEEN_COMPASSES) return HandleCompassResult.LOCATION_TOO_CLOSE;
				if (!possibleTargets.equals(calculatePossibleTargets())
					|| getZoneForCoords(vec(firstCompass.whereUsed)) != getZoneForCoords(vec(playerPos))) {
					reset();
					return HandleCompassResult.POSSIBLE_TARGETS_CHANGED;
				}
				secondCompass = new Compass(playerPos, now);
				solverState = SolverState.PROCESSING_SECOND_USE;
				return HandleCompassResult.SUCCESS;
		}
		throw new IllegalStateException("Unexpected compass state");
	}

	/** Appele pour chaque particule ; true = jamais (on ne bloque pas les particules). */
	public void onSpawnParticle(ParticleOptions options, double x, double y, double z) {
		if (!NotEnoughUpdates.INSTANCE.config.mining.wishingCompassSolver
			|| options.getType() != ParticleTypes.HAPPY_VILLAGER
			|| !"crystal_hollows".equals(SBInfo.getInstance().getLocation())) return;
		try {
			SolverState original = solverState;
			solveUsingParticle(x, y, z, System.currentTimeMillis());
			if (solverState == original) return;
			switch (solverState) {
				case SOLVED -> showSolution();
				case FAILED_EXCEPTION -> Utils.addChatMessage("\u00a7c[NEU] Unable to determine wishing compass target.");
				case FAILED_TIMEOUT_NO_REPEATING -> Utils.addChatMessage("\u00a7c[NEU] Timed out waiting for repeat set of compass particles.");
				case FAILED_TIMEOUT_NO_PARTICLES -> Utils.addChatMessage("\u00a7c[NEU] Timed out waiting for compass particles.");
				case FAILED_INTERSECTION_CALCULATION -> Utils.addChatMessage("\u00a7c[NEU] Unable to determine intersection of wishing compasses.");
				case FAILED_INVALID_SOLUTION -> Utils.addChatMessage("\u00a7c[NEU] Failed to find solution.");
				case NEED_SECOND_COMPASS -> Utils.addChatMessage("\u00a7e[NEU] Need another position to determine wishing compass target.");
				default -> {
				}
			}
		} catch (Exception e) {
			Utils.addChatMessage("\u00a7c[NEU] Exception while calculating wishing compass solution - see log for details");
			e.printStackTrace();
		}
	}

	private void solveUsingParticle(double x, double y, double z, long now) {
		Compass current;
		switch (solverState) {
			case PROCESSING_FIRST_USE -> current = firstCompass;
			case PROCESSING_SECOND_USE -> current = secondCompass;
			default -> {
				return;
			}
		}
		current.processParticle(x, y, z, now);
		switch (current.state) {
			case FAILED_TIMEOUT_NO_PARTICLES -> {
				solverState = SolverState.FAILED_TIMEOUT_NO_PARTICLES;
				return;
			}
			case FAILED_TIMEOUT_NO_REPEATING -> {
				solverState = SolverState.FAILED_TIMEOUT_NO_REPEATING;
				return;
			}
			case WAITING_FOR_FIRST_PARTICLE, COMPUTING_LAST_PARTICLE -> {
				return;
			}
			case COMPLETED -> {
				if (solverState == SolverState.PROCESSING_FIRST_USE) {
					solverState = SolverState.NEED_SECOND_COMPASS;
					return;
				}
			}
		}
		Vec3[] seg = intersection(firstCompass.p1, firstCompass.p2, secondCompass.p1, secondCompass.p2);
		if (seg == null) {
			solverState = SolverState.FAILED_INTERSECTION_CALCULATION;
			return;
		}
		solution = seg[0].add(seg[1]).scale(0.5);
		Vec3 d1 = firstCompass.dir(), s1 = firstCompass.dirTo(solution);
		Vec3 d2 = secondCompass.dir(), s2 = secondCompass.dirTo(solution);
		if (!sameSigns(d1, s1) || !sameSigns(d2, s2) || !inside(HOLLOWS_BB, solution)) {
			solverState = SolverState.FAILED_INVALID_SOLUTION;
			return;
		}
		solutionPossibleTargets = getSolutionTargets(getZoneForCoords(vec(firstCompass.whereUsed)), foundCrystals(), possibleTargets, solution);
		if (solutionPossibleTargets.size() == 1 && solutionPossibleTargets.contains(CompassTarget.JUNGLE_TEMPLE)) {
			solution = solution.add(JUNGLE_DOOR_OFFSET_FROM_CRYSTAL);
		}
		solverState = SolverState.SOLVED;
	}

	private static boolean sameSigns(Vec3 a, Vec3 b) {
		return a != null && b != null && Math.signum(a.x) == Math.signum(b.x) && Math.signum(a.y) == Math.signum(b.y)
			&& Math.signum(a.z) == Math.signum(b.z);
	}

	/** Segment le plus court entre deux droites (http://paulbourke.net/geometry/pointlineplane/). */
	private static Vec3[] intersection(Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4) {
		final double eps = 4.94065645841247E-324;
		Vec3 p13 = p1.subtract(p3), p43 = p4.subtract(p3), p21 = p2.subtract(p1);
		if (p43.lengthSqr() < eps || p21.lengthSqr() < eps) return null;
		double d1343 = p13.dot(p43), d4321 = p43.dot(p21), d1321 = p13.dot(p21), d4343 = p43.dot(p43), d2121 = p21.dot(p21);
		double denom = d2121 * d4343 - d4321 * d4321;
		if (Math.abs(denom) < eps) return null;
		double mua = (d1343 * d4321 - d1321 * d4343) / denom;
		double mub = (d1343 + d4321 * mua) / d4343;
		return new Vec3[]{p1.add(p21.scale(mua)), p3.add(p43.scale(mub))};
	}

	private boolean isKeyInInventory() {
		var p = Minecraft.getInstance().player;
		if (p == null) return false;
		for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
			if (!s.isEmpty() && s.getHoverName().getString().contains("Jungle Key")) return true;
		}
		return false;
	}

	private boolean isKingsScentPresent() {
		if (SBInfo.getInstance().footer != null && SBInfo.getInstance().footer.contains("King's Scent I")) return true;
		for (String name : TabListUtils.getTabList()) {
			if (Utils.cleanColour(name).contains("King's Scent I")) return true;
		}
		return false;
	}

	private EnumSet<Crystal> foundCrystals() {
		EnumSet<Crystal> found = EnumSet.noneOf(Crystal.class);
		NEUConfig.HiddenProfileSpecific cfg = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (cfg == null) return found;
		HashMap<String, Integer> crystals = cfg.crystals;
		for (String name : crystals.keySet()) {
			Integer st = crystals.get(name);
			if (st != null && st > 0) {
				try {
					found.add(Crystal.valueOf(name.toUpperCase(Locale.US).replace("\u0130", "I")));
				} catch (IllegalArgumentException ignored) {
				}
			}
		}
		return found;
	}

	static EnumSet<CompassTarget> getSolutionTargets(HollowsZone usedZone, EnumSet<Crystal> found,
		EnumSet<CompassTarget> possible, Vec3 s) {
		EnumSet<CompassTarget> t = possible.clone();
		if (getZoneForCoords(s) == HollowsZone.CRYSTAL_NUCLEUS) return t;
		t.remove(CompassTarget.CRYSTAL_NUCLEUS);
		if (t.contains(CompassTarget.BAL) && s.y > 75) t.remove(CompassTarget.BAL);
		if (t.contains(CompassTarget.GOBLIN_KING) && s.y < 82 || s.y > 168) t.remove(CompassTarget.GOBLIN_KING);
		if (t.contains(CompassTarget.GOBLIN_QUEEN) && (s.y < 125 || s.y > 140)) t.remove(CompassTarget.GOBLIN_QUEEN);
		if (t.contains(CompassTarget.JUNGLE_TEMPLE) && (s.y < 72 || s.y > 81)) t.remove(CompassTarget.JUNGLE_TEMPLE);
		if (t.contains(CompassTarget.ODAWA) && (s.y < 73 || s.y > 155)) t.remove(CompassTarget.ODAWA);
		if (t.contains(CompassTarget.PRECURSOR_CITY) && (s.y < 121 || s.y > 130)) t.remove(CompassTarget.PRECURSOR_CITY);
		if (t.contains(CompassTarget.MINES_OF_DIVAN) && (s.y < 97 || s.y > 102)) t.remove(CompassTarget.MINES_OF_DIVAN);
		if (t.contains(CompassTarget.GOBLIN_KING)
			&& (s.x > GOBLIN_HOLDOUT_BB.maxX + GOBLIN_KING_BB.maxX || s.z < GOBLIN_HOLDOUT_BB.minZ - GOBLIN_KING_BB.maxZ)) t.remove(CompassTarget.GOBLIN_KING);
		if (t.contains(CompassTarget.GOBLIN_QUEEN)
			&& (s.x > GOBLIN_HOLDOUT_BB.maxX + GOBLIN_QUEEN_BB.maxX || s.z < GOBLIN_HOLDOUT_BB.minZ - GOBLIN_QUEEN_BB.maxZ)) t.remove(CompassTarget.GOBLIN_QUEEN);
		if (t.contains(CompassTarget.JUNGLE_TEMPLE)
			&& (s.x > JUNGLE_BB.maxX + JUNGLE_TEMPLE_BB.maxX || s.z > JUNGLE_BB.maxZ + JUNGLE_TEMPLE_BB.maxZ)) t.remove(CompassTarget.JUNGLE_TEMPLE);
		if (t.contains(CompassTarget.ODAWA)
			&& (s.x > JUNGLE_BB.maxX + ODAWA_BB.maxX || s.z > JUNGLE_BB.maxZ + ODAWA_BB.maxZ)) t.remove(CompassTarget.ODAWA);
		if (t.contains(CompassTarget.PRECURSOR_CITY)
			&& (s.x < PRECURSOR_REMNANTS_BB.minX - PRECURSOR_CITY_BB.maxX || s.z < PRECURSOR_REMNANTS_BB.minZ - PRECURSOR_CITY_BB.maxZ)) t.remove(CompassTarget.PRECURSOR_CITY);
		if (t.contains(CompassTarget.MINES_OF_DIVAN)
			&& (s.x < MITHRIL_DEPOSITS_BB.minX - MINES_OF_DIVAN_BB.maxX || s.z > MITHRIL_DEPOSITS_BB.maxZ + MINES_OF_DIVAN_BB.maxZ)) t.remove(CompassTarget.MINES_OF_DIVAN);
		if (t.contains(CompassTarget.JUNGLE_TEMPLE) && t.contains(CompassTarget.BAL)
			&& !found.contains(Crystal.AMETHYST) && usedZone == HollowsZone.JUNGLE) t.remove(CompassTarget.BAL);
		return t;
	}

	private EnumSet<CompassTarget> calculatePossibleTargets() {
		EnumSet<CompassTarget> c = EnumSet.of(CompassTarget.CRYSTAL_NUCLEUS);
		EnumSet<Crystal> found = foundCrystals();
		for (Crystal cr : Crystal.values()) {
			if (found.contains(cr)) continue;
			switch (cr) {
				case JADE -> c.add(CompassTarget.MINES_OF_DIVAN);
				case AMBER -> c.add(isKingsScentPresent() ? CompassTarget.GOBLIN_QUEEN : CompassTarget.GOBLIN_KING);
				case TOPAZ -> c.add(CompassTarget.BAL);
				case AMETHYST -> c.add(isKeyInInventory() ? CompassTarget.JUNGLE_TEMPLE : CompassTarget.ODAWA);
				case SAPPHIRE -> c.add(CompassTarget.PRECURSOR_CITY);
			}
		}
		return c;
	}

	private String friendlyName(CompassTarget t) {
		return switch (t) {
			case BAL -> "\u00a7cBal";
			case ODAWA -> "\u00a7aOdawa";
			case JUNGLE_TEMPLE -> "\u00a7bthe \u00a7aJungle Temple";
			case GOBLIN_KING -> "\u00a76King Yolkar";
			case GOBLIN_QUEEN -> "\u00a7bthe \u00a7eGoblin Queen";
			case PRECURSOR_CITY -> "\u00a7bthe \u00a7fPrecursor City";
			case MINES_OF_DIVAN -> "\u00a7bthe \u00a79Mines of Divan";
			default -> "\u00a7fan undetermined location";
		};
	}

	private String coordsText() {
		return solution == null ? "" : String.format("%.0f %.0f %.0f", solution.x, solution.y, solution.z);
	}

	private void showSolution() {
		if (solution == null) return;
		if (inside(NUCLEUS_BB, solution)) {
			Utils.addChatMessage("\u00a7e[NEU] \u00a7bWishing compass target is the Crystal Nucleus");
			return;
		}
		StringBuilder sb = new StringBuilder("\u00a7e[NEU] \u00a7bWishing compass points to ");
		int i = 1;
		for (CompassTarget t : solutionPossibleTargets) {
			if (i > 1) sb.append("\u00a7b").append(i == solutionPossibleTargets.size() ? " or " : ", ");
			sb.append(friendlyName(t));
			i++;
		}
		sb.append("\u00a7b (").append(coordsText()).append(")");
		Utils.addChatMessage(sb.toString());
	}

	private void render(LevelRenderContext context) {
		if (solverState != SolverState.SOLVED || solution == null || solutionPossibleTargets == null) return;
		if (!"crystal_hollows".equals(SBInfo.getInstance().getLocation())) return;
		BlockPos p = BlockPos.containing(solution);
		Gizmos.cuboid(new AABB(p), GizmoStyle.strokeAndFill(0xFFFFFF55, 2f, 0x55FFFF55)).setAlwaysOnTop();
		String label = solutionPossibleTargets.size() == 1
			? Utils.cleanColour(friendlyName(solutionPossibleTargets.iterator().next())) : "Wishing target";
		Gizmos.billboardText(label, new Vec3(p.getX() + 0.5, p.getY() + 2.5, p.getZ() + 0.5),
			TextGizmo.Style.forColorAndCentered(0xFFFFFF55).withScale(0.8f)).setAlwaysOnTop();
	}

	static class Compass {
		CompassState state = CompassState.WAITING_FOR_FIRST_PARTICLE;
		final BlockPos whereUsed;
		final long whenUsedMillis;
		Vec3 p1, p2; // premiere et derniere particule de la sequence
		private Vec3 previous;

		Compass(BlockPos whereUsed, long whenUsedMillis) {
			this.whereUsed = whereUsed;
			this.whenUsedMillis = whenUsedMillis;
		}

		Vec3 dir() { return p1 == null || p2 == null ? null : p2.subtract(p1).normalize(); }

		Vec3 dirTo(Vec3 target) { return p1 == null || target == null ? null : target.subtract(p1).normalize(); }

		void processParticle(double x, double y, double z, long t) {
			if (state != CompassState.WAITING_FOR_FIRST_PARTICLE && state != CompassState.COMPUTING_LAST_PARTICLE) return;
			if (t - whenUsedMillis > ALL_PARTICLES_MAX_MILLIS) {
				state = CompassState.FAILED_TIMEOUT_NO_REPEATING;
				return;
			}
			Vec3 cur = new Vec3(x, y, z);
			if (state == CompassState.WAITING_FOR_FIRST_PARTICLE) {
				if (cur.distanceTo(vec(whereUsed)) < MAX_DISTANCE_FROM_USE_TO_FIRST_PARTICLE) {
					p1 = cur;
					previous = cur;
					state = CompassState.COMPUTING_LAST_PARTICLE;
				}
				return;
			}
			if (cur.distanceTo(previous) <= MAX_DISTANCE_BETWEEN_PARTICLES) {
				previous = cur;
				return;
			}
			if (cur.distanceTo(p1) > MAX_DISTANCE_BETWEEN_PARTICLES) return;
			p2 = previous;
			state = CompassState.COMPLETED;
		}
	}
}
