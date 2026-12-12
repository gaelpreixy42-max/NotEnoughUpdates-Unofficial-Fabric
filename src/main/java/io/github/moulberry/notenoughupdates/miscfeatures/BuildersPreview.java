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
import io.github.moulberry.notenoughupdates.compat.CompressedStreamTools;
import io.github.moulberry.notenoughupdates.compat.NBTTagCompound;
import io.github.moulberry.notenoughupdates.compat.NBTTagList;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.SpecialColour;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.neu.unofficial.util.LegacyItemIds;
import org.neu.unofficial.util.LegacyItems;

import java.io.ByteArrayInputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Apercu des blocs que le Builder's Wand ou le Builder's Ruler vont poser, et compteur sous le viseur. */
final class BuildersPreview {
	private BuildersPreview() {}

	/** Nombre maximal de blocs poses d'un coup. */
	private static final int MAX_BLOCKS = 241;
	private static final String RED = "0:255:255:0:0";

	/** Une entree du stockage integre : identifiant d'objet moderne, nombre, nom interne SkyBlock. */
	private record Stored(String id, int count, String internal) {}

	private static List<BlockPos> outlines = List.of();
	private static Object cacheKey = null;
	private static long cacheTime = 0;
	private static String colour = null, label = null;
	private static ItemStack icon = null;
	private static int owned = 0;

	static void clear() {
		outlines = List.of();
		cacheKey = null;
		label = null;
		icon = null;
	}

	/** Appele a chaque image quand le wand ou le ruler est en main. */
	static void render(Minecraft mc, ItemStack held, boolean wand, BlockHitResult hit) {
		var cfg = NotEnoughUpdates.INSTANCE.config.itemOverlays;
		if (hit == null || !mc.level.getBlockState(hit.getBlockPos().relative(hit.getDirection())).isAir()) {
			clear();
			return;
		}
		boolean sneaking = mc.player.isShiftKeyDown();
		Object key = List.of(hit.getBlockPos(), hit.getDirection(), wand, sneaking, mc.player.getDirection());
		long now = System.currentTimeMillis();
		if (!key.equals(cacheKey) || now - cacheTime > 200) {
			cacheKey = key;
			cacheTime = now;
			compute(mc, held, wand, sneaking, hit.getBlockPos(), hit.getDirection());
		}
		if (colour == null) return;
		int argb = SpecialColour.specialToChromaRGB(colour.equals(RED) ? RED : cfg.wandOverlayColour);
		var style = GizmoStyle.strokeAndFill(argb | 0xFF000000, 1.5f, argb);
		for (BlockPos pos : outlines) Gizmos.cuboid(new AABB(pos).inflate(0.001), style);
	}

	private static void compute(Minecraft mc, ItemStack held, boolean wand, boolean sneaking, BlockPos start, Direction face) {
		outlines = List.of();
		colour = null;
		label = null;
		icon = null;
		BlockState match = mc.level.getBlockState(start);
		Item item = match.getBlock().asItem();

		List<Stored> stored = storedItems(held, wand ? "builder's_wand_data" : "builder's_ruler_data");
		Set<BlockPos> blocks;
		if (wand) {
			if (item == Items.AIR) return;
			blocks = faceBlocks(mc, match, start, face);
		} else {
			if (face != Direction.UP) return;
			blocks = lineBlocks(mc, match, start, sneaking);
			// hors accroupi, le ruler pose le premier objet de son stockage
			if (!sneaking) {
				item = stored.isEmpty() ? Items.AIR : itemById(stored.get(0).id());
				if (item == Items.AIR) return;
			}
		}
		if (blocks.isEmpty()) return;

		int count = blocks.size();
		boolean dirtWand = item == Items.DIRT && hasDirtWand(mc, stored);
		owned = dirtWand ? count : count(mc, item, stored);
		boolean enough = owned >= Math.min(count, MAX_BLOCKS);
		icon = new ItemStack(dirtWand ? Items.GOLD_NUGGET : item);

		if (count > MAX_BLOCKS) {
			label = "§c" + count + "/" + MAX_BLOCKS;
			return;
		}
		label = (enough ? "§a" : "§c") + Math.min(count, owned) + "/" + count;
		// accroupi, le ruler ramasse les blocs : on les entoure eux-memes
		boolean collect = !wand && sneaking;
		List<BlockPos> out = new ArrayList<>(count);
		for (BlockPos pos : blocks) out.add(collect ? pos : pos.relative(face));
		outlines = out;
		colour = enough || collect ? "" : RED;
	}

	private static boolean same(BlockState a, BlockState b) {
		return a.getBlock() == b.getBlock()
			&& a.getOptionalValue(BlockStateProperties.AXIS).equals(b.getOptionalValue(BlockStateProperties.AXIS))
			&& a.getOptionalValue(BlockStateProperties.SLAB_TYPE).equals(b.getOptionalValue(BlockStateProperties.SLAB_TYPE));
	}

	/** Blocs identiques relies entre eux sur la face visee et libres devant. */
	private static Set<BlockPos> faceBlocks(Minecraft mc, BlockState match, BlockPos start, Direction face) {
		Set<BlockPos> found = new LinkedHashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		found.add(start);
		queue.add(start);
		while (!queue.isEmpty() && found.size() < 999) {
			BlockPos pos = queue.poll();
			for (Direction side : Direction.values()) {
				if (side.getAxis() == face.getAxis()) continue;
				BlockPos next = pos.relative(side);
				if (found.contains(next) || !same(mc.level.getBlockState(next), match)
					|| !mc.level.getBlockState(next.relative(face)).isAir()) continue;
				found.add(next);
				queue.add(next);
				if (found.size() >= 999) break;
			}
		}
		return found;
	}

	/** Ligne dans la direction regardee : libre au-dessus, ou faite du meme bloc quand on est accroupi. */
	private static Set<BlockPos> lineBlocks(Minecraft mc, BlockState match, BlockPos start, boolean sneaking) {
		boolean garden = "garden".equals(SBInfo.getInstance().getLocation());
		Direction direction = mc.player.getDirection();
		Set<BlockPos> found = new LinkedHashSet<>();
		BlockPos pos = start;
		while (found.size() <= MAX_BLOCKS) {
			// limites d'un plot du jardin
			if (garden && (pos.getY() < 66 || pos.getY() >= 76)) break;
			found.add(pos);
			BlockPos next = pos.relative(direction);
			if (garden) {
				int x = Math.floorDiv(next.getX() + 48, 96), z = Math.floorDiv(next.getZ() + 48, 96);
				if (x != Math.floorDiv(pos.getX() + 48, 96) || z != Math.floorDiv(pos.getZ() + 48, 96)
					|| Math.abs(x) > 2 || Math.abs(z) > 2) break;
			}
			if (sneaking ? !same(mc.level.getBlockState(next), match) : !mc.level.getBlockState(next.above()).isAir()) break;
			pos = next;
		}
		return found;
	}

	/** Contenu du stockage integre, au format 1.8 conserve par Hypixel. */
	private static List<Stored> storedItems(ItemStack held, String key) {
		List<Stored> out = new ArrayList<>();
		var extra = ItemUtils.extraAttributes(held);
		byte[] bytes = extra == null ? null : extra.getByteArray(key).orElse(null);
		if (bytes == null) return out;
		try {
			NBTTagList items = CompressedStreamTools.readCompressed(new ByteArrayInputStream(bytes)).getTagList("i", 10);
			for (int i = 0; i < items.tagCount(); i++) {
				NBTTagCompound entry = items.getCompoundTagAt(i);
				if (entry.getKeySet().isEmpty()) continue;
				int damage = entry.getShort("Damage");
				String legacy = LegacyItemIds.name(entry.getShort("id"));
				String internal = entry.getCompoundTag("tag").getCompoundTag("ExtraAttributes").getString("id");
				out.add(new Stored(legacy == null ? "" : LegacyItems.modernId(legacy, damage), entry.getByte("Count"), internal));
			}
		} catch (Exception ignored) {
		}
		return out;
	}

	private static Item itemById(String id) {
		for (Item item : BuiltInRegistries.ITEM) {
			if (BuiltInRegistries.ITEM.getKey(item).getPath().equals(id)) return item;
		}
		return Items.AIR;
	}

	private static int count(Minecraft mc, Item item, List<Stored> stored) {
		int count = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack stack = mc.player.getInventory().getItem(i);
			if (stack.getItem() == item) count += stack.getCount();
		}
		String id = BuiltInRegistries.ITEM.getKey(item).getPath();
		for (Stored entry : stored) if (entry.id().equals(id)) count += entry.count();
		return count;
	}

	private static boolean hasDirtWand(Minecraft mc, List<Stored> stored) {
		for (int i = 0; i < 36; i++) {
			if ("INFINIDIRT_WAND".equals(NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(mc.player.getInventory().getItem(i)))) return true;
		}
		return stored.stream().anyMatch(entry -> entry.internal().equals("INFINIDIRT_WAND"));
	}

	/** « blocs poses / possedes » sous le viseur, puis le total en stock. */
	static void renderHud(GuiGraphicsExtractor g) {
		if (label == null) return;
		var mc = Minecraft.getInstance();
		int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		g.text(mc.font, label, w / 2 - mc.font.width(label) / 2, h / 2 + 10, 0xFFFFFFFF, true);
		if (!NotEnoughUpdates.INSTANCE.config.itemOverlays.wandBlockCount || icon == null) return;
		String total = "§8x§r" + owned;
		int x = w / 2 - (mc.font.width(total) + 16) / 2;
		g.item(icon, x, h / 2 + 20);
		g.text(mc.font, total, x + 16, h / 2 + 24, 0xFFFFFFFF, true);
	}
}
