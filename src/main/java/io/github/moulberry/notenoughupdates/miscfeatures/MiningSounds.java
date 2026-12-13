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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/** Remplace le son entendu en minant du mithril, du titane ou des gemmes. */
public class MiningSounds {
	/** Delai minimal entre deux sons, comme les « debouncer: 20 » (ticks) de l'original. */
	private static final long DELAY = 1000;

	private static final Map<String, Long> lastPlayed = new HashMap<>();
	private static final Map<String, JsonObject> columns = new HashMap<>();

	/** @return null si le son du jeu reste, "" s'il faut se taire, sinon le nom du son a jouer. */
	private static String replacement(SoundInstance sound, BlockPos pos, BlockState state) {
		var cfg = NotEnoughUpdates.INSTANCE.config.mining;
		String mode = SBInfo.getInstance().getLocation();
		boolean hollows = "crystal_hollows".equals(mode);
		boolean dwarven = "mining_3".equals(mode);
		boolean mineshaft = "mineshaft".equals(mode);
		if (!hollows && !dwarven && !mineshaft) return null;
		// les tunnels de glacite ont du titane et des gemmes, pas le reste des mines naines
		boolean tunnels = dwarven && pos.getX() >= -130 && pos.getX() <= 130 && pos.getY() >= -50 &&
			pos.getY() <= 180 && pos.getZ() >= 185 && pos.getZ() <= 480;

		var block = state.getBlock();
		String name = null;
		if (cfg.mithrilSounds) {
			boolean prismarine = block == Blocks.PRISMARINE || block == Blocks.PRISMARINE_BRICKS ||
				block == Blocks.DARK_PRISMARINE;
			boolean mithril = prismarine || block == Blocks.WOOL.lightBlue() ||
				dwarven && (block == Blocks.WOOL.gray() || block == Blocks.DYED_TERRACOTTA.cyan());
			if ((dwarven || hollows) && mithril && (hollows || tunnels || realMithril(pos))) name = "mithril";
			if ((tunnels || mineshaft || dwarven && realMithril(pos)) && block == Blocks.POLISHED_DIORITE) name = "titanium";
		}
		if (cfg.gemstoneSounds && (hollows || mineshaft || tunnels)) {
			String gem = gemstone(state);
			if (gem != null) name = "gemstone" + gem;
		}
		if (name == null) return null;

		long now = System.currentTimeMillis();
		if (now - lastPlayed.getOrDefault(name, 0L) < DELAY) return "";
		lastPlayed.put(name, now);
		return name;
	}

	private static String gemstone(BlockState state) {
		String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		int glass = id.indexOf("_stained_glass");
		if (glass < 0) return null;
		return switch (id.substring(0, glass)) {
			case "red" -> "ruby";
			case "yellow" -> "topaz";
			case "pink" -> "jasper";
			case "light_blue" -> "sapphire";
			case "orange" -> "amber";
			case "purple" -> "amethyst";
			case "lime" -> "jade";
			default -> null;
		};
	}

	private static JsonObject data(String name) {
		return columns.computeIfAbsent(name, key -> {
			var id = Identifier.fromNamespaceAndPath("notenoughupdates", "dwarven_data/" + key + ".json");
			var resource = Minecraft.getInstance().getResourceManager().getResource(id);
			if (resource.isEmpty()) return new JsonObject();
			try (Reader reader = resource.get().openAsReader()) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			} catch (Exception e) {
				e.printStackTrace();
				return new JsonObject();
			}
		});
	}

	/** Ecarte les blocs de decor des mines naines qui ressemblent a du mithril (donnees de l'original). */
	private static boolean realMithril(BlockPos pos) {
		var level = Minecraft.getInstance().level;
		if (level.getBlockState(pos).is(Blocks.POLISHED_DIORITE)) {
			for (Direction side : Direction.values()) {
				if (level.getBlockState(pos.relative(side)).is(Blocks.SMOOTH_STONE)) return false;
			}
		}
		String chunk = Math.floorDiv(pos.getX(), 16) + "_" + Math.floorDiv(pos.getZ(), 16);
		if (data("all").has(chunk)) return false;
		if (level.getBlockState(pos).is(Blocks.POLISHED_DIORITE)) return true;
		JsonElement column = data(chunk).get(Math.floorMod(pos.getX(), 16) + ":" + Math.floorMod(pos.getZ(), 16));
		if (column == null) return true;
		if (column.isJsonArray()) {
			var range = column.getAsJsonArray();
			return pos.getY() < range.get(0).getAsInt() || pos.getY() > range.get(1).getAsInt();
		}
		var value = column.getAsJsonPrimitive();
		return value.isNumber() && value.getAsInt() != pos.getY();
	}

	/**
	 * Appele pour chaque son lance.
	 *
	 * @return le son a jouer a la place, le son lui-meme s'il ne change pas, null s'il faut le taire
	 */
	public static SoundInstance filter(SoundInstance sound) {
		var mc = Minecraft.getInstance();
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu == null || neu.config == null || mc.level == null || sound.getSource() != SoundSource.BLOCKS ||
			!neu.config.mining.mithrilSounds && !neu.config.mining.gemstoneSounds ||
			!(mc.hitResult instanceof BlockHitResult hit) || !neu.hasSkyblockScoreboard()) return sound;

		BlockPos pos = hit.getBlockPos();
		if (!pos.equals(BlockPos.containing(sound.getX(), sound.getY(), sound.getZ()))) return sound;
		BlockState state = mc.level.getBlockState(pos);
		var type = state.getSoundType();
		if (!sound.getIdentifier().equals(type.getHitSound().location())) return sound;

		String name = replacement(sound, pos, state);
		if (name == null) return sound;
		if (name.isEmpty()) return null;
		return new SimpleSoundInstance(
			SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("notenoughupdates", name + ".break")),
			SoundSource.BLOCKS, (type.getVolume() + 1) / 8, type.getPitch() * 0.5f, SoundInstance.createUnseededRandom(), pos);
	}
}
