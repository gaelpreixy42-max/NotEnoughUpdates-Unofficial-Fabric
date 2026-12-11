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

package io.github.moulberry.notenoughupdates.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.Set;

/** Facade 1.8.9 (NBTTagCompound) au-dessus de CompoundTag. */
public class NBTTagCompound {
	public final CompoundTag tag;

	public NBTTagCompound() {
		this(new CompoundTag());
	}

	public NBTTagCompound(CompoundTag tag) {
		this.tag = tag;
	}

	public boolean hasKey(String key) {
		return tag.contains(key);
	}

	/** @param type id de type NBT 1.8 (ignore : la verification se fait par la presence de la cle) */
	public boolean hasKey(String key, int type) {
		return tag.contains(key);
	}

	public Set<String> getKeySet() {
		return tag.keySet();
	}

	public String getString(String key) {
		return tag.getStringOr(key, "");
	}

	public int getInteger(String key) {
		return tag.getIntOr(key, 0);
	}

	public long getLong(String key) {
		return tag.getLongOr(key, 0);
	}

	public byte getByte(String key) {
		return tag.getByteOr(key, (byte) 0);
	}

	public short getShort(String key) {
		return tag.getShortOr(key, (short) 0);
	}

	public double getDouble(String key) {
		return tag.getDoubleOr(key, 0);
	}

	public float getFloat(String key) {
		return tag.getFloatOr(key, 0);
	}

	public boolean getBoolean(String key) {
		return tag.getBooleanOr(key, false);
	}

	public NBTTagCompound getCompoundTag(String key) {
		return new NBTTagCompound(tag.getCompoundOrEmpty(key));
	}

	public NBTTagList getTagList(String key, int type) {
		return new NBTTagList(tag.getListOrEmpty(key));
	}

	public void setString(String key, String v) { tag.putString(key, v); }

	public void setInteger(String key, int v) { tag.putInt(key, v); }

	public void setLong(String key, long v) { tag.putLong(key, v); }

	public void setByte(String key, byte v) { tag.putByte(key, v); }

	public void setBoolean(String key, boolean v) { tag.putBoolean(key, v); }

	public void setDouble(String key, double v) { tag.putDouble(key, v); }

	public void setTag(String key, NBTTagCompound v) { tag.put(key, v.tag); }

	public void setTag(String key, NBTTagList v) { tag.put(key, v.list); }

	public Tag raw(String key) { return tag.get(key); }

	@Override
	public String toString() {
		return tag.toString();
	}
}
