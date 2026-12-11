package io.github.moulberry.notenoughupdates.profileviewer;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;

public class ProfileViewerCommand {
	/** Ouvre le profile viewer pour un pseudo (ou pour le joueur local si vide). */
	public static void open(String name) {
		Minecraft mc = Minecraft.getInstance();
		String target = (name == null || name.isBlank()) ? mc.player.getName().getString() : name.trim();
		NotEnoughUpdates.getProfileViewer().loadPlayerByName(target, profile -> {
			if (profile == null) {
				NotEnoughUpdates.INSTANCE.sendChatMessage("§cJoueur introuvable ou API indisponible : " + target);
				return;
			}
			profile.resetCache();
			ProfileViewerUtils.saveSearch(target.toLowerCase(java.util.Locale.ROOT));
			NotEnoughUpdates.INSTANCE.openGui(new GuiProfileViewer(profile));
		});
	}
}
