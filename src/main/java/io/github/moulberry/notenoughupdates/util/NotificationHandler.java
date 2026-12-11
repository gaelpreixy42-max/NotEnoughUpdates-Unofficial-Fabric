package io.github.moulberry.notenoughupdates.util;

import java.util.List;

/** TODO(notifications) : l'original affiche une notification animee ; ici, repli sur des messages de chat. */
public class NotificationHandler {
	public static void displayNotification(List<String> lines, boolean showForever, boolean useChroma) {
		for (String line : lines) Utils.addChatMessage(line);
	}
}
