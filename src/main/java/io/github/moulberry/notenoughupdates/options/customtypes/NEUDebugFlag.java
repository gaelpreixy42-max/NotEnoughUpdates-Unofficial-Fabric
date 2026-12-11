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

package io.github.moulberry.notenoughupdates.options.customtypes;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum NEUDebugFlag {
	// NOTE: Removing enum values causes gson to remove all debugFlags on load if any removed value is present
	METAL("Metal Detector Solver"),
	WISHING("Wishing Compass Solver"),
	MAP("Dungeon Map Player Information"),
	SEARCH("SearchString Matches"),
	API_CACHE("Api Cache"),
	ALWAYS_EXPORT_SHOPS("Always export shops even without buy back slot"),
	;

	private final String description;

	NEUDebugFlag(String description) {
		this.description = description;
	}

	public String getDescription() {
		return description;
	}

	// TODO(config) : brancher sur NEUDebugLogger quand NEUConfig sera porte.
	public void log(String message) {}

	public boolean isSet() {
		return false;
	}

	public static String getFlagList() {
		return Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));
	}

	public static List<NEUDebugFlag> all() {
		return Arrays.asList(values());
	}
}
