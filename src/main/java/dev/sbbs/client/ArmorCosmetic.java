// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Draws the armor you were wearing on your own character inside the Safari, where the
 * server takes it off you.
 *
 * <p>Purely a picture. Nothing is put in your inventory or equipped, and nothing goes to
 * Hypixel: the pieces are copies of what the game itself told this client you were
 * wearing, kept in memory, and handed to the renderer in the slots that are empty. Only
 * you see them, unless you share them with your party (see {@link ArmorShare}). Dyes and skins come with the copies because they
 * are part of the item. An animated dye is the server changing the colour over time, so
 * the colours seen outside are recorded for one cycle and played back in a loop.
 */
public final class ArmorCosmetic {

	private static final EquipmentSlot[] SLOTS = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/**
	 * Left after joining a world before anything is recorded: the server may already
	 * have emptied the slots on arrival, before the mod knows it is in the Safari.
	 */
	private static final long SETTLE_MILLIS = 6000;
	private static final int MAX_FRAMES = 2000;
	private static final long MAX_CYCLE_MILLIS = 120_000;
	/** A colour this close to the first one, after straying far, is the cycle coming round. */
	private static final int NEAR = 24;
	private static final int FAR = 90;

	private static final Track[] tracks = new Track[SLOTS.length];
	private static long joinedAt = System.currentTimeMillis();
	/** Slots lent to the character during the picture being worked out, one bit each. */
	private static int lent;
	private static Avatar lentTo;
	/** When the character arrived in the Safari: every animation starts from its first look then. */
	private static long insideSince;

	private ArmorCosmetic() {
	}

	/** One piece worn in one slot: the first look at it, and how its look changed. */
	static final class Track {
		final List<ItemStack> frames = new ArrayList<>();
		final List<Long> offsets = new ArrayList<>();
		final long started;
		long cycle;
		boolean closed;

		Track(ItemStack first, long now) {
			frames.add(first.copy());
			offsets.add(0L);
			started = now;
		}

		boolean strayed;

		ItemStack last() {
			return frames.get(frames.size() - 1);
		}

		/**
		 * The look {@code elapsed} milliseconds into the loop. Between two looks that differ
		 * only by the dye, the colour is blended, so a dye that the server changed every few
		 * ticks moves smoothly instead of stepping.
		 */
		ItemStack now(long elapsed) {
			if (frames.size() == 1) return frames.get(0);
			long length = Math.max(closed ? cycle : offsets.get(offsets.size() - 1) + 50, 1);
			long at;
			if (closed) {
				at = elapsed % length;
			} else {
				// A cycle that was not seen to its end (the player went in before it came round)
				// is played forwards then backwards: looping it would jump from its last colour
				// straight back to its first.
				long span = Math.max(offsets.get(offsets.size() - 1), 1);
				at = elapsed % (2 * span);
				if (at > span) at = 2 * span - at;
				length = span;
			}
			int i = frames.size() - 1;
			while (i > 0 && offsets.get(i) > at) i--;

			boolean wraps = closed;
			if (!wraps && i + 1 >= frames.size()) return frames.get(i);
			int next = (i + 1) % frames.size();
			long from = offsets.get(i);
			long to = i + 1 < frames.size() ? offsets.get(i + 1) : length;
			ItemStack a = frames.get(i);
			ItemStack b = frames.get(next);
			DyedItemColor ca = a.get(DataComponents.DYED_COLOR);
			DyedItemColor cb = b.get(DataComponents.DYED_COLOR);
			if (ca == null || cb == null || to <= from || ca.rgb() == cb.rgb() || !samePiece(a, b)) return a;

			float f = Math.min(1f, (at - from) / (float) (to - from));
			ItemStack blended = a.copy();
			blended.set(DataComponents.DYED_COLOR, new DyedItemColor(mix(ca.rgb(), cb.rgb(), f)));
			return blended;
		}
	}

	private static int mix(int a, int b, float f) {
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * f);
		int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * f);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * f);
		return (r << 16) | (g << 8) | bl;
	}

	private static int distance(int a, int b) {
		return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255))
			+ Math.abs((a & 255) - (b & 255));
	}

	/** A new world: what the slots hold for the next few seconds is not to be trusted. */
	public static void onWorldChange() {
		joinedAt = System.currentTimeMillis();
		ArmorShare.reset();
	}

	public static void tick() {
		SbbsConfig.CosmeticConfig cosmetic = ConfigManager.get().cosmetic;
		if (!cosmetic.showArmor && !cosmetic.shareArmor) return;
		Minecraft client = Minecraft.getInstance();
		// Safety net: nothing is ever left lent between two frames.
		release();
		if (client.player == null || SafariLocation.inside()) return;
		insideSince = 0;
		long now = System.currentTimeMillis();
		if (now - joinedAt < SETTLE_MILLIS) return;

		for (int i = 0; i < SLOTS.length; i++) {
			record(i, client.player.getItemBySlot(SLOTS[i]), now);
		}
	}

	private static void record(int slot, ItemStack worn, long now) {
		Track track = tracks[slot];
		if (track == null || !samePiece(track.frames.get(0), worn)) {
			tracks[slot] = new Track(worn, now);
			return;
		}
		if (track.closed || ItemStack.isSameItemSameComponents(track.last(), worn)) return;

		long offset = now - track.started;
		DyedItemColor first = track.frames.get(0).get(DataComponents.DYED_COLOR);
		DyedItemColor current = worn.get(DataComponents.DYED_COLOR);
		boolean coming = false;
		if (first != null && current != null) {
			int away = distance(first.rgb(), current.rgb());
			if (away >= FAR) track.strayed = true;
			// The colour is never exactly the first again if the cycle is not a whole number
			// of the server's steps, so near enough counts once it has gone far enough away.
			coming = track.strayed && away <= NEAR;
		}
		if (track.frames.size() > 1 && (coming || ItemStack.isSameItemSameComponents(track.frames.get(0), worn))) {
			// Back to where it began: one whole cycle has been seen.
			track.closed = true;
			track.cycle = offset;
		} else if (track.frames.size() >= MAX_FRAMES || offset > MAX_CYCLE_MILLIS) {
			track.closed = true;
			track.cycle = offset + 50;
		} else {
			track.frames.add(worn.copy());
			track.offsets.add(offset);
		}
	}

	/** The same item, not the same colour: a dye changing is a piece changing its look. */
	private static boolean samePiece(ItemStack a, ItemStack b) {
		if (a.isEmpty() || b.isEmpty()) return a.isEmpty() == b.isEmpty();
		return a.getItem() == b.getItem()
			&& Objects.equals(a.get(DataComponents.CUSTOM_DATA), b.get(DataComponents.CUSTOM_DATA));
	}

	/**
	 * Lends the pieces to a character for the moment its picture is being worked out, so
	 * the game and any resource pack mod see them exactly as if they were worn: the armor
	 * layer, player heads and custom head models, dyes, skins and the packs that pick a
	 * texture from the item's data. Your own character gets what was recorded; a party
	 * member gets what they share. Only the empty slots are lent, and {@link #end} takes
	 * them back before anything else runs. Client side only: an equipment change on the
	 * client is never sent, and plays nothing there.
	 */
	public static void begin(Avatar avatar) {
		release();
		if (!SafariLocation.inside()) return;
		SbbsConfig.CosmeticConfig cosmetic = ConfigManager.get().cosmetic;
		Track[] worn;
		if (avatar == Minecraft.getInstance().player) {
			worn = cosmetic.showArmor ? tracks : null;
		} else {
			worn = cosmetic.shareArmor ? ArmorShare.of(avatar.getUUID()) : null;
		}
		if (worn == null) return;

		long now = System.currentTimeMillis();
		if (insideSince == 0) insideSince = now;
		for (int i = 0; i < SLOTS.length; i++) {
			Track track = worn[i];
			if (track == null || !avatar.getItemBySlot(SLOTS[i]).isEmpty()) continue;
			ItemStack piece = track.now(now - insideSince);
			if (piece.isEmpty()) continue;
			lentTo = avatar;
			lent |= 1 << i;
			avatar.setItemSlot(SLOTS[i], piece);
		}
	}

	// ---- What is shared, as text ----------------------------------------------------

	/** Different pictures one shared piece may have, dye colour aside. */
	private static final int MAX_LOOKS = 128;
	private static final int MAX_SHARED_CHARS = 280_000;
	/** What of an item's data resource packs pick a texture by; the rest stays here. */
	private static final String[] LOOK_KEYS = {"id", "skin", "dye_item"};

	/**
	 * The item reduced to what it looks like: no name, enchantments, identifier of the
	 * particular piece or anything else. Applied to what is sent and again to what is
	 * received.
	 */
	private static ItemStack looks(ItemStack stack) {
		ItemStack look = new ItemStack(stack.getItem());
		keep(stack, look, DataComponents.DYED_COLOR);
		keep(stack, look, DataComponents.PROFILE);
		keep(stack, look, DataComponents.ITEM_MODEL);
		keep(stack, look, DataComponents.TRIM);
		keep(stack, look, DataComponents.EQUIPPABLE);
		if (stack.hasFoil()) look.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null) {
			CompoundTag all = data.copyTag();
			CompoundTag kept = new CompoundTag();
			for (String key : LOOK_KEYS) {
				Tag value = all.get(key);
				if (value != null) kept.put(key, value);
			}
			if (!kept.isEmpty()) look.set(DataComponents.CUSTOM_DATA, CustomData.of(kept));
		}
		return look;
	}

	private static <T> void keep(ItemStack from, ItemStack to, DataComponentType<T> type) {
		T value = from.get(type);
		if (value != null) to.set(type, value);
	}

	/** What was recorded, for {@link ArmorShare} to send; null if there is nothing to send. */
	static String export(DynamicOps<JsonElement> ops) {
		String whole = export(ops, MAX_FRAMES);
		// An animation too large to send is sent still.
		return whole != null && whole.length() > MAX_SHARED_CHARS ? export(ops, 1) : whole;
	}

	private static String export(DynamicOps<JsonElement> ops, int most) {
		JsonArray slots = new JsonArray();
		boolean any = false;
		for (Track track : tracks) {
			JsonObject slot = track == null ? null : exportTrack(track, ops, most);
			any |= slot != null;
			slots.add(slot == null ? JsonNull.INSTANCE : slot);
		}
		if (!any) return null;
		JsonObject root = new JsonObject();
		root.add("slots", slots);
		return root.toString();
	}

	private static JsonObject exportTrack(Track track, DynamicOps<JsonElement> ops, int most) {
		List<ItemStack> distinct = new ArrayList<>();
		JsonArray items = new JsonArray();
		JsonArray steps = new JsonArray();
		for (int i = 0; i < Math.min(most, track.frames.size()); i++) {
			ItemStack look = looks(track.frames.get(i));
			if (look.isEmpty()) continue;
			DyedItemColor dye = look.get(DataComponents.DYED_COLOR);
			look.remove(DataComponents.DYED_COLOR);

			int index = 0;
			while (index < distinct.size() && !ItemStack.isSameItemSameComponents(distinct.get(index), look)) index++;
			if (index == distinct.size()) {
				if (index >= MAX_LOOKS) continue;
				JsonElement encoded = ItemStack.CODEC.encodeStart(ops, look).result().orElse(null);
				if (encoded == null) continue;
				distinct.add(look);
				items.add(encoded);
			}
			JsonArray step = new JsonArray();
			step.add(track.offsets.get(i));
			step.add(index);
			step.add(dye == null ? -1 : dye.rgb() & 0xFFFFFF);
			steps.add(step);
		}
		if (steps.isEmpty()) return null;

		JsonObject slot = new JsonObject();
		slot.add("items", items);
		slot.add("steps", steps);
		slot.addProperty("cycle", track.closed ? track.cycle : track.offsets.get(track.offsets.size() - 1) + 50);
		return slot;
	}

	/** Someone else's shared armor. What cannot be understood is left out. */
	static Track[] read(JsonObject armor, DynamicOps<JsonElement> ops) {
		Track[] read = new Track[SLOTS.length];
		JsonArray slots = armor.getAsJsonArray("slots");
		for (int i = 0; i < SLOTS.length && i < slots.size(); i++) {
			if (!slots.get(i).isJsonObject()) continue;
			try {
				read[i] = readTrack(slots.get(i).getAsJsonObject(), ops);
			} catch (RuntimeException broken) {
				read[i] = null;
			}
		}
		return read;
	}

	private static Track readTrack(JsonObject slot, DynamicOps<JsonElement> ops) {
		JsonArray items = slot.getAsJsonArray("items");
		JsonArray steps = slot.getAsJsonArray("steps");
		if (items.size() > MAX_LOOKS || steps.isEmpty() || steps.size() > MAX_FRAMES) return null;

		List<ItemStack> distinct = new ArrayList<>();
		for (JsonElement item : items) {
			distinct.add(looks(ItemStack.CODEC.parse(ops, item).getOrThrow()));
		}
		Track track = null;
		long offset = 0;
		for (JsonElement element : steps) {
			JsonArray step = element.getAsJsonArray();
			ItemStack frame = distinct.get(step.get(1).getAsInt()).copy();
			int rgb = step.get(2).getAsInt();
			if (rgb >= 0) frame.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb & 0xFFFFFF));
			if (track == null) {
				track = new Track(frame, 0);
			} else {
				offset = Math.max(offset, Math.min(step.get(0).getAsLong(), MAX_CYCLE_MILLIS + 1000));
				track.frames.add(frame);
				track.offsets.add(offset);
			}
		}
		track.closed = true;
		track.cycle = Math.max(offset + 50, Math.min(slot.get("cycle").getAsLong(), MAX_CYCLE_MILLIS + 1000));
		return track;
	}

	/**
	 * Takes back whatever is still lent, wherever it was left. Called before every tick of
	 * the game, so the game's own logic, which looks at the equipment, never sees a piece.
	 */
	public static void release() {
		if (lent != 0 && lentTo != null) end(lentTo);
		lent = 0;
		lentTo = null;
	}

	/** Takes back what {@link #begin} lent. */
	public static void end(Avatar avatar) {
		if (lent == 0) return;
		for (int i = 0; i < SLOTS.length; i++) {
			if ((lent & (1 << i)) != 0) avatar.setItemSlot(SLOTS[i], ItemStack.EMPTY);
		}
		lent = 0;
		lentTo = null;
	}
}
