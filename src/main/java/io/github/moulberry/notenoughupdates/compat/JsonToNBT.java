package io.github.moulberry.notenoughupdates.compat;

import net.minecraft.nbt.TagParser;

public class JsonToNBT {
	public static NBTTagCompound getTagFromJson(String json) throws NBTException {
		try {
			return new NBTTagCompound(TagParser.parseCompoundFully(json));
		} catch (Exception e) {
			throw new NBTException(e.getMessage());
		}
	}
}
