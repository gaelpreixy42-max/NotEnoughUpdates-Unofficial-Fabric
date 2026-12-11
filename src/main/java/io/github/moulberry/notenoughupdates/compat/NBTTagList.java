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
