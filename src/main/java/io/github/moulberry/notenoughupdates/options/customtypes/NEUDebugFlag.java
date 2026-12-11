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
