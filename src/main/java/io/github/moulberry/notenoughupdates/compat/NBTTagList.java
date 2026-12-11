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

import net.minecraft.nbt.ListTag;

/** Facade 1.8.9 (NBTTagList) au-dessus de ListTag. */
public class NBTTagList {
	public final ListTag list;

	public NBTTagList() {
		this(new ListTag());
	}

	public NBTTagList(ListTag list) {
		this.list = list;
	}

	public int tagCount() {
		return list.size();
	}

	public NBTTagCompound getCompoundTagAt(int i) {
		return new NBTTagCompound(list.getCompoundOrEmpty(i));
	}

	public String getStringTagAt(int i) {
		return list.getStringOr(i, "");
	}

	public void appendTag(NBTTagCompound c) {
		list.add(c.tag);
	}

	public void appendTag(net.minecraft.nbt.Tag t) {
		list.add(t);
	}
}
