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
