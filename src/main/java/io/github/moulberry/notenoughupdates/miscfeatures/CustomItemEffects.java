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
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Effets d'objets : apercu du bloc d'etherwarp, treecapitator et block zapper.
 * Teleportation adoucie (AOTE/AOTV/Leech, Hyperion, etherwarp), apercu du Builder's Wand/Ruler (BuildersPreview) et de l'InfiniDirt Wand.
 * Zoom a l'etherwarp (EtherwarpZoomMixin, EtherwarpSensitivityMixin).
 */
public class CustomItemEffects {
	public static final CustomItemEffects INSTANCE = new CustomItemEffects();

	private static final Pattern ETHERWARP_DISTANCE = Pattern.compile("(?:up )?to (?<distance>\\d{2}) blocks away\\.");
	private static final List<BlockPos> ZAPPER_OFFSETS = Arrays.asList(
		new BlockPos(0, 0, -1), new BlockPos(0, 0, 1), new BlockPos(-1, 0, 0),
		new BlockPos(1, 0, 0), new BlockPos(0, 1, 0), new BlockPos(0, -1, 0));
	private static final Set<Block> CROPS = new HashSet<>(Arrays.asList(
		Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.PUMPKIN, Blocks.PUMPKIN_STEM, Blocks.MELON,
		Blocks.MELON_STEM, Blocks.CACTUS, Blocks.SUGAR_CANE, Blocks.NETHER_WART, Blocks.SHORT_GRASS, Blocks.TALL_GRASS,
		Blocks.LARGE_FERN, Blocks.FERN, Blocks.SUNFLOWER, Blocks.LILAC, Blocks.ROSE_BUSH, Blocks.PEONY));

	private String denyTpReason = null;
	private boolean usingEtherwarp = false;
	private BlockPos etherwarpPos = null;
	private final Set<BlockPos> zapperBlocks = new HashSet<>();

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(INSTANCE::render);
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() && hand == net.minecraft.world.InteractionHand.MAIN_HAND) INSTANCE.onUse(player.getMainHandItem());
			return net.minecraft.world.InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() && hand == net.minecraft.world.InteractionHand.MAIN_HAND) INSTANCE.onUse(player.getMainHandItem());
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	private static final Set<String> AOTE = Set.of("ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID",
		"ASPECT_OF_THE_LEECH_1", "ASPECT_OF_THE_LEECH_2", "ASPECT_OF_THE_LEECH_3");
	private static final Set<String> WITHER_BLADES = Set.of("HYPERION", "VALKYRIE", "SCYLLA", "ASTRAEA");

	/** Position affichee (pieds) pendant une teleportation adoucie, et temps de glissade restant. */
	private Vec3 smoothPos = null;
	private int smoothMillis = 0, smoothDuration = 0;
	private long lastUse = 0, lastFrame = 0;

	/** Zoom de l'etherwarp : valeurs visees (1 = aucun) et valeurs affichees, rapprochees a chaque image. */
	private float targetFov = 1, currentFov = 1, targetSens = 1, currentSens = 1;
	private long lastEtherwarpUse = 0, lastFovFrame = 0, lastSensFrame = 0;

	public float fovMultiplier() {
		long now = System.currentTimeMillis();
		float ticks = Math.min(1000, now - lastFovFrame) / 50f;
		lastFovFrame = now;
		currentFov += (targetFov - currentFov) * Math.min(1, ticks * 0.2f);
		if (targetFov >= 1 && currentFov > 0.999f) currentFov = 1;
		return currentFov;
	}

	public float sensitivityMultiplier() {
		long now = System.currentTimeMillis();
		float ticks = Math.min(1000, now - lastSensFrame) / 50f;
		lastSensFrame = now;
		currentSens += (targetSens - currentSens) * Math.min(1, ticks * 0.1f);
		if (targetSens >= 1 && currentSens > 0.999f) currentSens = 1;
		return currentSens;
	}

private long lastImplosion = 0;

/** « Disable Hyperion Particles » : les explosions juste apres un Wither Impact. */
public boolean hideParticle(net.minecraft.core.particles.ParticleOptions options) {
	var neu = NotEnoughUpdates.INSTANCE;
	return neu != null && neu.config != null && neu.config.itemOverlays.disableHyperionParticles &&
		options.getType() == net.minecraft.core.particles.ParticleTypes.EXPLOSION &&
		System.currentTimeMillis() - lastImplosion < 500;
}

private static boolean hasShadowWarp(ItemStack held) {
		var extra = io.github.moulberry.notenoughupdates.util.ItemUtils.extraAttributes(held);
		return extra != null && extra.getListOrEmpty("ability_scroll").toString().contains("SHADOW_WARP_SCROLL");
	}

	private void onUse(ItemStack held) {
		var mc = Minecraft.getInstance();
		var neu = NotEnoughUpdates.INSTANCE;
		if (mc.player == null || neu.config == null) return;
		String internal = neu.manager.getInternalNameForItem(held);
		if (internal == null) return;
		if (WITHER_BLADES.contains(internal)) {
			var extra = io.github.moulberry.notenoughupdates.util.ItemUtils.extraAttributes(held);
			if (extra != null && extra.getListOrEmpty("ability_scroll").toString().contains("IMPLOSION_SCROLL")) {
				lastImplosion = System.currentTimeMillis();
			}
		}
		if (!mc.options.getCameraType().isFirstPerson()) return;
		if (usingEtherwarp) lastEtherwarpUse = System.currentTimeMillis();
		var cfg = neu.config.itemOverlays;
		boolean aote = cfg.enableSmoothAOTE && AOTE.contains(internal);
		boolean hyperion = cfg.enableSmoothHyperion && WITHER_BLADES.contains(internal) && hasShadowWarp(held);
		if (!usingEtherwarp && !aote && !hyperion) return;
		smoothDuration = usingEtherwarp ? cfg.smoothTpMillisEtherwarp : cfg.smoothTpMillis;
		if (smoothDuration <= 0) return;
		lastUse = System.currentTimeMillis();
		if (smoothPos == null) smoothPos = mc.player.position();
	}

	/** Le serveur vient de deplacer le joueur : on lance la glissade si un objet de teleportation a ete utilise. */
	public void onServerTeleport() {
		if (smoothPos != null) smoothMillis = Math.min(smoothDuration * 2, smoothMillis + Math.min(300, smoothDuration));
	}

	/** Appele a chaque image : position des yeux a utiliser pour la camera, ou null hors teleportation. */
	public Vec3 smoothCameraPosition() {
		var mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		int delta = (int) Math.min(1000, now - lastFrame);
		lastFrame = now;
		if (mc.player == null || mc.level == null) smoothPos = null;
		if (smoothPos == null || (smoothMillis <= 0 && now - lastUse > 1000)) {
			smoothPos = null;
			smoothMillis = 0;
			return null;
		}
		if (smoothMillis <= 0) {
			smoothPos = mc.player.position();
			return null;
		}
		int step = Math.min(delta, smoothMillis);
		smoothPos = smoothPos.lerp(mc.player.position(), step / (double) smoothMillis);
		smoothMillis -= step;
		if (!mc.level.getBlockState(BlockPos.containing(smoothPos)).isAir()) {
			smoothPos = new Vec3(smoothPos.x, Math.ceil(smoothPos.y), smoothPos.z);
		}
		return smoothPos.add(0, mc.player.getEyeHeight(), 0);
	}

	private static boolean onPrivateIsland() {
		String loc = SBInfo.getInstance().getLocation();
		return "dynamic".equals(loc) || "garden".equals(loc);
	}

	private static String lineText(ItemLore lore, int i) {
		return lore.lines().get(i).getString();
	}

	private int etherwarpDistance(ItemStack held) {
		ItemLore lore = held.get(DataComponents.LORE);
		if (lore == null) return 0;
		for (int i = 0; i < lore.lines().size(); i++) {
			Matcher m = ETHERWARP_DISTANCE.matcher(Utils.cleanColour(lineText(lore, i)));
			if (m.matches()) return Integer.parseInt(m.group("distance"));
		}
		return 0;
	}

	private static boolean hasEthermerge(ItemStack held) {
		var data = held.get(DataComponents.CUSTOM_DATA);
		return data != null && data.copyTag().contains("ethermerge");
	}

	private BlockPos raycast(Minecraft mc, double dist, double step) {
		var player = mc.player;
		Vec3 pos = player.getEyePosition();
		Vec3 look = player.getLookAngle().normalize().scale(step);
		int steps = (int) Math.ceil(dist / step);
		for (int i = 0; i < steps; i++) {
			pos = pos.add(look);
			if (!mc.level.getBlockState(BlockPos.containing(pos)).isAir()) {
				pos = pos.subtract(look);
				Vec3 fine = look.scale(0.1);
				for (int j = 0; j < 10; j++) {
					pos = pos.add(fine);
					BlockPos p2 = BlockPos.containing(pos);
					if (!mc.level.getBlockState(p2).isAir()) return p2;
				}
				return BlockPos.containing(pos);
			}
		}
		return null;
	}

	private String computeDeny(Minecraft mc, BlockPos pos) {
		var level = mc.level;
		BlockState state = level.getBlockState(pos);
		Block block = state.getBlock();
		boolean sign = state.is(BlockTags.SIGNS);
		boolean noCollision = state.getCollisionShape(level, pos).isEmpty();
		if (block == Blocks.END_PORTAL || block instanceof SkullBlock || block == Blocks.SNOW || block == Blocks.LILY_PAD
			|| state.is(BlockTags.WOOL_CARPETS) || (noCollision && !sign)) {
			return "Not solid!";
		}
		BlockPos up = pos.above();
		BlockState above = level.getBlockState(up);
		BlockState twoAbove = level.getBlockState(pos.above(2));
		boolean aboveSolid = !above.isAir() && !above.is(BlockTags.WOOL_CARPETS) && !(above.getBlock() instanceof SkullBlock)
			&& !above.getCollisionShape(level, up).isEmpty();
		boolean twoBad = !twoAbove.isAir() && !twoAbove.is(Blocks.TALL_GRASS) && !twoAbove.is(Blocks.LARGE_FERN)
			&& !twoAbove.is(BlockTags.WOOL_CARPETS) && !(above.getBlock() instanceof SkullBlock);
		if (aboveSolid || above.is(BlockTags.SIGNS) || twoBad) return "No air above!";
		return null;
	}

	private static AABB boxOf(Minecraft mc, BlockPos pos) {
		var shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
		AABB b = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
		return b.move(pos);
	}

	private static void fill(AABB box, String colour, boolean outline) {
		int argb = SpecialColour.specialToChromaRGB(colour);
		Gizmos.cuboid(box, outline ? GizmoStyle.strokeAndFill(argb | 0xFF000000, 2f, argb) : GizmoStyle.fill(argb));
	}

	private void render(LevelRenderContext ctx) {
		var mc = Minecraft.getInstance();
		usingEtherwarp = false;
		etherwarpPos = null;
		denyTpReason = null;
		// comme l'original : si le zoom n'est pas recalcule pendant l'etherwarp, la cible precedente reste
		float previousFov = targetFov;
		targetFov = 1;
		targetSens = 1;
		if (mc.player == null || mc.level == null) {
			BuildersPreview.clear();
			return;
		}
		ItemStack held = mc.player.getMainHandItem();
		String internal = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(held);
		if (internal == null) {
			BuildersPreview.clear();
			zapperBlocks.clear();
			return;
		}
		var cfg = NotEnoughUpdates.INSTANCE.config.itemOverlays;

		// Etherwarp
		boolean aotv = mc.player.isShiftKeyDown() && (internal.equals("ASPECT_OF_THE_VOID") || internal.equals("ASPECT_OF_THE_END"));
		if (aotv || internal.equals("ETHERWARP_CONDUIT")) {
			usingEtherwarp = aotv ? hasEthermerge(held) : true;
			if (usingEtherwarp) {
				int dist = etherwarpDistance(held);
				if (dist > 0) {
					BlockPos hit = raycast(mc, dist, 0.1);
					// dezoome pendant une demi-seconde apres une teleportation
					boolean zoom = cfg.etherwarpZoom && System.currentTimeMillis() - lastEtherwarpUse > 500;
					if (zoom && (hit == null || !cfg.enableEtherwarpBlockOverlay)) targetFov = previousFov;
					if (zoom && hit != null && cfg.enableEtherwarpBlockOverlay) {
						float near = 1 - (float) Math.sqrt(hit.distSqr(mc.player.blockPosition())) / 60;
						targetFov = Math.max(0.25f, near * near * near * 0.75f + 0.25f);
						targetSens = Math.max(0.25f, Math.min(1, near * 0.76f + 0.25f));
					}
					etherwarpPos = hit;
					denyTpReason = hit == null ? "Too far!" : computeDeny(mc, hit);
					if (hit != null && cfg.enableEtherwarpBlockOverlay
						&& (denyTpReason == null || !cfg.disableOverlayWhenFailed)) {
						String colour = denyTpReason != null && cfg.changeEtherwarpColourWhenFailed
							? cfg.etherwarpFailHighlightColour : cfg.etherwarpHighlightColour;
						Gizmos.cuboid(boxOf(mc, hit).inflate(0.01), GizmoStyle.strokeAndFill(
							SpecialColour.specialToChromaRGB(colour) | 0xFF000000, 2f, SpecialColour.specialToChromaRGB(colour))).setAlwaysOnTop();
					}
					return;
				}
			}
		}

		HitResult hr = mc.hitResult;
		BlockHitResult bhr = hr instanceof BlockHitResult b && hr.getType() == HitResult.Type.BLOCK ? b : null;
		boolean wand = internal.equals("BUILDERS_WAND");
		if ((wand || internal.equals("BUILDERS_RULER")) && cfg.enableWandOverlay && onPrivateIsland()) {
			BuildersPreview.render(mc, held, wand, bhr);
		} else {
			BuildersPreview.clear();
		}
		if (internal.equals("INFINIDIRT_WAND") && cfg.enableWandOverlay && cfg.enableDirtWandOverlay && bhr != null) {
			renderDirtWand(mc, bhr, cfg.wandOverlayColour);
		}
		if (internal.startsWith("HOE_OF_GREAT") && cfg.enableWandOverlay && cfg.enableHoeOverlay && onPrivateIsland()) {
			renderHoe(mc, bhr, internal);
		}
		if ((internal.equals("SAM_SCYTHE") || internal.equals("GARDEN_SCYTHE")) &&
			cfg.enableWandOverlay && cfg.enableScytheOverlay && onPrivateIsland()) {
			renderScythe(mc, bhr, internal.equals("SAM_SCYTHE") ? 1 : 2);
		}
		if (internal.equals("BLOCK_ZAPPER")) {
			renderZapper(mc, bhr, cfg);
		} else {
			zapperBlocks.clear();
			if (cfg.enableTreecapOverlay && bhr != null && (internal.equals("JUNGLE_AXE") || internal.equals("TREECAPITATOR_AXE"))) {
				renderTreecap(mc, bhr.getBlockPos(), internal.equals("TREECAPITATOR_AXE") ? 35 : 10, cfg.treecapOverlayColour);
			}
		}
	}

	private void renderTreecap(Minecraft mc, BlockPos start, int maxWood, String colour) {
		var level = mc.level;
		if (!level.getBlockState(start).is(BlockTags.LOGS)) return;
		int woods = 0;
		Set<BlockPos> done = new HashSet<>();
		LinkedList<BlockPos> candidates = new LinkedList<>();
		LinkedList<BlockPos> next = new LinkedList<>();
		next.add(start);
		while (woods < maxWood && !next.isEmpty()) {
			candidates.addAll(next);
			next.clear();
			woods += candidates.size();
			boolean random = woods > maxWood;
			while (!candidates.isEmpty()) {
				BlockPos c = candidates.pop();
				done.add(c);
				for (int x = -1; x <= 1; x++)
					for (int y = -1; y <= 1; y++)
						for (int z = -1; z <= 1; z++) {
							if (x == 0 && y == 0 && z == 0) continue;
							BlockPos n = c.offset(x, y, z);
							if (!done.contains(n) && !candidates.contains(n) && !next.contains(n)
								&& level.getBlockState(n).is(BlockTags.LOGS)) next.add(n);
						}
				int argb = SpecialColour.specialToChromaRGB(colour);
				if (random) argb = (argb & 0x00FFFFFF) | (((argb >>> 24) / 2) << 24);
				Gizmos.cuboid(boxOf(mc, c).inflate(0.001), GizmoStyle.fill(argb));
			}
		}
	}

	/** Emplacement de la terre que l'InfiniDirt Wand va poser, limite aux plots dans le jardin. */
	/** Blocs que la houe de labour tenue va retourner : un carre (3x3 ou 5x5) ou une rangee droit devant. */
	private static void renderHoe(Minecraft mc, BlockHitResult hit, String internal) {
		if (hit == null) return;
		BlockPos target = hit.getBlockPos();
		if (!isDirtOrGrass(mc.level.getBlockState(target))) return;
		String colour = "0:100:178:34:34";

		if (internal.equals("HOE_OF_GREATEST_TILLING")) {
			Direction facing = Direction.fromYRot(mc.player.getYHeadRot());
			fill(boxOf(mc, target).inflate(0.001), colour, false);
			for (int i = 1; i <= 101; i++) {
				BlockPos pos = target.relative(facing, i);
				if (!isTillable(mc, pos)) break;
				fill(boxOf(mc, pos).inflate(0.001), colour, false);
			}
			return;
		}

		int radius = internal.equals("HOE_OF_GREAT_TILLING") ? 1 : internal.equals("HOE_OF_GREATER_TILLING") ? 2 : 0;
		if (radius == 0) return;
		for (int xOff = -radius; xOff <= radius; xOff++) {
			for (int zOff = -radius; zOff <= radius; zOff++) {
				BlockPos pos = target.offset(xOff, 0, zOff);
				if (isTillable(mc, pos)) fill(boxOf(mc, pos).inflate(0.001), colour, false);
			}
		}
	}

	/** La terre du 1.8.9 (avec ses variantes) et l'herbe. */
	private static boolean isDirtOrGrass(BlockState state) {
		return state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.GRASS_BLOCK);
	}

	/** Comme l'original : l'herbe n'est labourable que s'il y a de l'air au-dessus. */
	private static boolean isTillable(Minecraft mc, BlockPos pos) {
		BlockState state = mc.level.getBlockState(pos);
		return isDirtOrGrass(state) && (!state.is(Blocks.GRASS_BLOCK) || mc.level.getBlockState(pos.above()).isAir());
	}

	/** Herbes, feuilles et fleurs que la faux tenue va couper : un cube de 3x3x3 ou 5x5x5 autour du bloc vise. */
	private static void renderScythe(Minecraft mc, BlockHitResult hit, int radius) {
		if (hit == null || !isScytheBlock(mc.level.getBlockState(hit.getBlockPos()))) return;
		for (int xOff = -radius; xOff <= radius; xOff++) {
			for (int yOff = -radius; yOff <= radius; yOff++) {
				for (int zOff = -radius; zOff <= radius; zOff++) {
					BlockPos pos = hit.getBlockPos().offset(xOff, yOff, zOff);
					if (isScytheBlock(mc.level.getBlockState(pos))) {
						fill(boxOf(mc, pos).inflate(0.001), "0:100:178:34:34", false);
					}
				}
			}
		}
	}

	/** Les blocs du 1.8.9 : feuilles, petites et grandes fleurs, hautes herbes, fougeres et buissons morts. */
	private static boolean isScytheBlock(BlockState state) {
		var block = state.getBlock();
		return block instanceof net.minecraft.world.level.block.LeavesBlock ||
			block instanceof net.minecraft.world.level.block.FlowerBlock ||
			block instanceof net.minecraft.world.level.block.TallGrassBlock ||
			block instanceof net.minecraft.world.level.block.DoublePlantBlock ||
			state.is(Blocks.DEAD_BUSH);
	}

	private static void renderDirtWand(Minecraft mc, BlockHitResult hit, String colour) {
		BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
		if ("garden".equals(SBInfo.getInstance().getLocation()) && (pos.getX() > 239 || pos.getX() < -240
			|| pos.getZ() > 239 || pos.getZ() < -240 || pos.getY() <= 66 || pos.getY() > 76)) return;
		if (mc.level.getBlockState(pos).isAir()) fill(new AABB(pos).inflate(0.001), colour, true);
	}

	private void renderZapper(Minecraft mc, BlockHitResult bhr, io.github.moulberry.notenoughupdates.options.separatesections.ItemOverlays cfg) {
		if (!onPrivateIsland() || !cfg.enableZapperOverlay || bhr == null) {
			zapperBlocks.clear();
			return;
		}
		var level = mc.level;
		zapperBlocks.clear();
		LinkedList<BlockPos> returnable = new LinkedList<>();
		BlockPos pos = bhr.getBlockPos();
		BlockState first = level.getBlockState(pos);
		Block block = first.getBlock();
		Block aboveBlock = level.getBlockState(pos.above()).getBlock();
		if (!CROPS.contains(aboveBlock) && !CROPS.contains(block) && block != Blocks.FARMLAND
			&& !(block instanceof EntityBlock) && first.getDestroySpeed(level, pos) >= 0) {
			for (int i = 0; i < 164; i++) {
				zapperBlocks.add(pos);
				returnable.remove(pos);
				List<BlockPos> available = new ArrayList<>();
				for (BlockPos off : ZAPPER_OFFSETS) {
					BlockPos np = pos.offset(off);
					if (zapperBlocks.contains(np)) continue;
					if (level.getBlockState(np).getBlock() == block && !CROPS.contains(level.getBlockState(np.above()).getBlock())) {
						available.add(np);
					}
				}
				if (available.size() >= 2) {
					returnable.add(pos);
					pos = available.get(0);
				} else if (available.size() == 1) {
					pos = available.get(0);
				} else if (returnable.isEmpty()) {
					break;
				} else {
					i--;
					pos = returnable.getLast();
				}
			}
		}
		for (BlockPos p : zapperBlocks) fill(boxOf(mc, p).inflate(0.001), cfg.zapperOverlayColour, false);
	}

	/** Texte « Can't TP » sous le viseur. */
	public void renderHud(GuiGraphicsExtractor g) {
		BuildersPreview.renderHud(g);
		var cfg = NotEnoughUpdates.INSTANCE.config.itemOverlays;
		if (!usingEtherwarp || denyTpReason == null || !cfg.enableEtherwarpHelperOverlay || cfg.hideEtherwarpFailText) return;
		var mc = Minecraft.getInstance();
		int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		String text = "Can't TP: " + denyTpReason;
		g.text(mc.font, text, w / 2 - mc.font.width(text) / 2, h / 2 + 10, 0xFFFF5555, true);
	}
}
