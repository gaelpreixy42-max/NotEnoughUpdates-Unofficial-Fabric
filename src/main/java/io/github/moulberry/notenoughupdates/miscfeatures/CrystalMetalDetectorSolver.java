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
import io.github.moulberry.notenoughupdates.util.SpecialColour;
import io.github.moulberry.notenoughupdates.util.TitleUtil;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.stream.Collectors;

/** Solveur du detecteur de metaux (Mines of Divan, Crystal Hollows). */
public class CrystalMetalDetectorSolver {
	enum SolutionState {NOT_STARTED, MULTIPLE, MULTIPLE_KNOWN, FOUND, FOUND_KNOWN, FAILED, INVALID}

	private static Vec3 prevPlayerPos;
	private static double prevDistToTreasure;
	private static HashSet<BlockPos> possibleBlocks = new HashSet<>();
	private static final HashMap<Vec3, Double> evaluatedPlayerPositions = new HashMap<>();
	private static boolean chestRecentlyFound;
	private static long chestLastFoundMillis;

	private static BlockPos minesCenter = null; // null = pas encore decouvert
	private static boolean visitKeeperMessagePrinted;
	private static Object lastLevel = null;

	private static final String KEEPER_OF = "Keeper of ";
	private static final HashMap<String, BlockPos> KEEPER_OFFSETS = new HashMap<>();

	static {
		KEEPER_OFFSETS.put("diamond", new BlockPos(33, 0, 3));
		KEEPER_OFFSETS.put("lapis", new BlockPos(-33, 0, -3));
		KEEPER_OFFSETS.put("emerald", new BlockPos(-3, 0, 33));
		KEEPER_OFFSETS.put("gold", new BlockPos(3, 0, -33));
	}

	// Positions de coffres connues, relatives au centre (encodage BlockPos.toLong de 1.8)
	private static final HashSet<Long> KNOWN_CHEST_OFFSETS = new HashSet<>(Arrays.asList(
		-10171958951910L, 10718829084646L, -10721714765806L, -10996458455018L, -1100920913904L, 11268584898530L,
		-11271269253148L, -11546281377832L, 11818542038999L, 12093285728240L, -1409286164L, 1922736062492L,
		2197613969419L, 2197613969430L, -3024999153708L, 3571936395295L, 3572003504106L, 3572003504135L,
		3572070612949L, -3574822076373L, -3574822076394L, -4399455797228L, -5224156626944L, 548346527764L,
		5496081743901L, 5770959650816L, 5771093868518L, -6048790347736L, 6320849682418L, -6323668254708L,
		6595593371674L, 6595660480473L, 6870471278619L, 7145349185553L, 8244995030996L, -8247679385612L,
		-8247679385640L, 8519872937959L, -8522557292584L, -9622068920278L, -9896946827278L, -9896946827286L));

	static SolutionState currentState = SolutionState.NOT_STARTED;
	static SolutionState previousState = SolutionState.NOT_STARTED;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(CrystalMetalDetectorSolver::render);
	}

	private static long toLong18(BlockPos p) {
		return ((long) p.getX() & 0x3FFFFFFL) << 38 | ((long) p.getY() & 0xFFFL) << 26 | ((long) p.getZ() & 0x3FFFFFFL);
	}

	/** Reinitialise a chaque changement de monde (a appeler a chaque tick). */
	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			initWorld();
		}
	}

	/** Appele pour chaque message de la barre d'action (texte brut). */
	public static void process(String message) {
		String loc = SBInfo.getInstance().getLocation();
		var cfg = NotEnoughUpdates.INSTANCE.config.mining;
		if (loc == null || !cfg.metalDetectorEnabled || !loc.equals("crystal_hollows") || !message.contains("TREASURE: ")) return;
		var mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;

		boolean centerNewlyDiscovered = locateMinesCenterIfNeeded();

		double distToTreasure;
		try {
			distToTreasure = Double.parseDouble(message.split("TREASURE: ")[1].split("m")[0].replaceAll("(?!\\.)\\D", ""));
		} catch (Exception e) {
			return;
		}

		if (chestRecentlyFound) {
			long now = System.currentTimeMillis();
			if (now - chestLastFoundMillis < 1000 && distToTreasure < 5.0) return;
			chestLastFoundMillis = now;
			chestRecentlyFound = false;
		}

		SolutionState originalState = currentState;
		int originalCount = possibleBlocks.size();
		findPossibleSolutions(distToTreasure, playerPosAdjusted(), centerNewlyDiscovered);
		if (currentState == originalState && originalCount == possibleBlocks.size()) return;

		switch (currentState) {
			case FOUND_KNOWN, FOUND -> {
				Utils.addChatMessage("\u00a7e[NEU] Found solution.");
				title("Found Solution", cfg.metalDetectorFoundColor);
			}
			case INVALID -> {
				Utils.addChatMessage("\u00a7c[NEU] Previous solution is invalid.");
				resetSolution(false);
			}
			case FAILED -> {
				Utils.addChatMessage("\u00a7c[NEU] Failed to find a solution.");
				title("Failed to find a solution!", cfg.metalDetectorFailedColor);
				resetSolution(false);
			}
			case MULTIPLE_KNOWN, MULTIPLE -> {
				Utils.addChatMessage("\u00a7e[NEU] Need another position to find solution. Possible blocks: " + possibleBlocks.size());
				title("Need another position!", cfg.metalDetectorMoveColor);
			}
			default -> {
			}
		}
	}

	private static void title(String text, String colour) {
		var cfg = NotEnoughUpdates.INSTANCE.config.mining;
		if (cfg.metalDetectorTitle) {
			TitleUtil.getInstance().createTitle(text, cfg.metalDetectorTicks, SpecialColour.specialToChromaRGB(colour));
		}
	}

	private static Vec3 playerPosAdjusted() {
		var p = Minecraft.getInstance().player;
		return new Vec3(p.getX(), p.getY() + (p.getEyeHeight() - 1.62), p.getZ());
	}

	private static Vec3 above(BlockPos pos) {
		return new Vec3(pos.getX(), pos.getY() + 1, pos.getZ());
	}

	static void findPossibleSolutions(double distToTreasure, Vec3 playerPos, boolean centerNewlyDiscovered) {
		if (prevPlayerPos != null && Math.abs(prevDistToTreasure - distToTreasure) < 0.2
			&& prevPlayerPos.distanceTo(playerPos) <= 0.1 && !evaluatedPlayerPositions.containsKey(playerPos)) {
			evaluatedPlayerPositions.put(playerPos, distToTreasure);
			if (possibleBlocks.isEmpty()) {
				for (int zOffset = (int) Math.floor(-distToTreasure); zOffset <= Math.ceil(distToTreasure); zOffset++) {
					for (int y = 65; y <= 75; y++) {
						for (int sign : new int[]{1, -1}) {
							double calculatedDist = 0;
							int xOffset = 0;
							while (calculatedDist < distToTreasure) {
								BlockPos pos = BlockPos.containing(Math.floor(playerPos.x) + sign * xOffset, y, Math.floor(playerPos.z) + zOffset);
								calculatedDist = playerPos.distanceTo(above(pos));
								if (round(calculatedDist, 1) == distToTreasure && treasureAllowed(pos)) possibleBlocks.add(pos);
								xOffset++;
							}
						}
					}
				}
				updateSolutionState();
			} else if (possibleBlocks.size() != 1) {
				HashSet<BlockPos> temp = new HashSet<>();
				for (BlockPos pos : possibleBlocks) {
					if (round(playerPos.distanceTo(above(pos)), 1) == distToTreasure) temp.add(pos);
				}
				possibleBlocks = temp;
				updateSolutionState();
			} else {
				BlockPos pos = possibleBlocks.iterator().next();
				if (Math.abs(distToTreasure - playerPos.distanceTo(new Vec3(pos.getX(), pos.getY(), pos.getZ()))) > 5) {
					currentState = SolutionState.INVALID;
				}
			}
		} else if (centerNewlyDiscovered && possibleBlocks.size() > 1) {
			updateSolutionState();
		}
		prevPlayerPos = playerPos;
		prevDistToTreasure = distToTreasure;
	}

	public static void resetSolution(boolean chestFound) {
		if (chestFound) {
			prevPlayerPos = null;
			prevDistToTreasure = 0;
		}
		chestRecentlyFound = chestFound;
		possibleBlocks.clear();
		evaluatedPlayerPositions.clear();
		previousState = currentState;
		currentState = SolutionState.NOT_STARTED;
	}

	public static void initWorld() {
		minesCenter = null;
		visitKeeperMessagePrinted = false;
		chestLastFoundMillis = 0;
		prevDistToTreasure = 0;
		prevPlayerPos = null;
		currentState = SolutionState.NOT_STARTED;
		resetSolution(false);
	}

	/** Appele pour chaque message de chat : « You found ... » = coffre trouve. */
	public static void onChat(String plain) {
		if (plain.startsWith("You found ") && "crystal_hollows".equals(SBInfo.getInstance().getLocation())) resetSolution(true);
	}

	private static void render(LevelRenderContext context) {
		String loc = SBInfo.getInstance().getLocation();
		String sbLoc = SBInfo.getInstance().getScoreboardLocation();
		if (!"crystal_hollows".equals(loc) || !"Mines of Divan".equals(sbLoc)) return;
		var cfg = NotEnoughUpdates.INSTANCE.config.mining;
		int colour = 0xFF1FD8F1;
		var mc = Minecraft.getInstance();
		if (mc.player == null) return;

		if (possibleBlocks.size() == 1) {
			BlockPos block = possibleBlocks.iterator().next();
			beacon(block, colour, "Treasure");
			if (cfg.metalDetectorLineToSolution) {
				Gizmos.line(mc.player.getEyePosition().add(mc.player.getLookAngle().scale(0.5)), Vec3.atCenterOf(block.above()), colour, 2f).setAlwaysOnTop();
			}
		} else if (possibleBlocks.size() > 1 && cfg.metalDetectorShowPossible) {
			for (BlockPos block : new ArrayList<>(possibleBlocks)) beacon(block, colour, "Possible Treasure Location");
		}
	}

	private static void beacon(BlockPos block, int colour, String label) {
		Gizmos.cuboid(new AABB(block.above()), GizmoStyle.strokeAndFill(colour, 2f, 0x661FD8F1)).setAlwaysOnTop();
		Vec3 top = Vec3.atBottomCenterOf(block.above());
		Gizmos.line(top, top.add(0, 80, 0), colour, 3f).setAlwaysOnTop();
		Gizmos.billboardText(label, new Vec3(block.getX() + 0.5, block.getY() + 3.5, block.getZ() + 0.5),
			TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(0.8f)).setAlwaysOnTop();
	}

	private static boolean locateMinesCenterIfNeeded() {
		if (minesCenter != null) return false;
		var mc = Minecraft.getInstance();
		ArmorStand keeper = null;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof ArmorStand stand && stand.hasCustomName() && stand.getCustomName().getString().contains(KEEPER_OF)) {
				keeper = stand;
				break;
			}
		}
		if (keeper == null) {
			if (!visitKeeperMessagePrinted) {
				Utils.addChatMessage("\u00a7e[NEU] Approach a Keeper while holding the metal detector to enable faster treasure hunting.");
				visitKeeperMessagePrinted = true;
			}
			return false;
		}
		String name = keeper.getCustomName().getString();
		String type = name.substring(name.indexOf(KEEPER_OF) + KEEPER_OF.length()).trim().toLowerCase(Locale.ROOT);
		BlockPos offset = KEEPER_OFFSETS.get(type);
		if (offset == null) return false;
		minesCenter = keeper.blockPosition().offset(offset);
		Utils.addChatMessage("\u00a7e[NEU] Faster treasure hunting is now enabled based on Keeper location.");
		return true;
	}

	private static double round(double value, int precision) {
		int scale = (int) Math.pow(10, precision);
		return (double) Math.round(value * scale) / scale;
	}

	private static void updateSolutionState() {
		previousState = currentState;
		if (possibleBlocks.isEmpty()) {
			currentState = SolutionState.FAILED;
			return;
		}
		if (possibleBlocks.size() == 1) {
			currentState = SolutionState.FOUND;
			return;
		}
		if (minesCenter == null) {
			currentState = SolutionState.MULTIPLE;
			return;
		}
		HashSet<BlockPos> known = possibleBlocks.stream()
			.filter(b -> KNOWN_CHEST_OFFSETS.contains(toLong18(b.subtract(minesCenter))))
			.collect(Collectors.toCollection(HashSet::new));
		if (known.isEmpty()) {
			currentState = SolutionState.MULTIPLE;
		} else if (known.size() == 1) {
			possibleBlocks = known;
			currentState = SolutionState.FOUND_KNOWN;
		} else {
			currentState = SolutionState.MULTIPLE_KNOWN;
		}
	}

	private static boolean isKnownOffset(BlockPos pos) {
		return minesCenter != null && KNOWN_CHEST_OFFSETS.contains(toLong18(pos.subtract(minesCenter)));
	}

	private static boolean isAllowedBlockType(BlockPos pos) {
		var state = Minecraft.getInstance().level.getBlockState(pos);
		String p = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		return p.equals("gold_block") || p.equals("prismarine") || p.equals("chest") || p.endsWith("_stained_glass")
			|| p.endsWith("_stained_glass_pane") || p.endsWith("_wool") || p.endsWith("_terracotta") || p.equals("terracotta");
	}

	private static boolean treasureAllowed(BlockPos pos) {
		var level = Minecraft.getInstance().level;
		return isKnownOffset(pos) || (level.getBlockState(pos.above()).isAir() && isAllowedBlockType(pos));
	}
}
