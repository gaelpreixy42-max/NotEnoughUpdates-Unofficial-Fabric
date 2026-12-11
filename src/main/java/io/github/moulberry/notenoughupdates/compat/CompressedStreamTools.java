package io.github.moulberry.notenoughupdates.compat;

import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.IOException;
import java.io.InputStream;

public class CompressedStreamTools {
	public static NBTTagCompound readCompressed(InputStream in) throws IOException {
		return new NBTTagCompound(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
	}
}
