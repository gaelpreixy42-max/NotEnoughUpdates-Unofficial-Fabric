package io.github.moulberry.notenoughupdates.profileviewer;

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.CompressedStreamTools;
import io.github.moulberry.notenoughupdates.compat.NBTTagList;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class ProfileViewerBase64 {
	private ProfileViewerBase64() {}

	/** Decode un inventaire encode (base64 + NBT compresse) en liste d'objets JSON NEU. */
	public static List<JsonObject> readBase64(String data) {
		List<JsonObject> itemStacks = new ArrayList<>();
		try {
			NBTTagList items = CompressedStreamTools.readCompressed(
				new ByteArrayInputStream(Base64.getDecoder().decode(data))
			).getTagList("i", 10);
			for (int j = 0; j < items.tagCount(); j++) {
				JsonObject item = NotEnoughUpdates.INSTANCE.manager.getJsonFromNBTEntry(items.getCompoundTagAt(j));
				itemStacks.add(item);
			}
		} catch (IOException ignored) {
		}
		return itemStacks;
	}
}
