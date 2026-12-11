package io.github.moulberry.notenoughupdates.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lit la liste des joueurs (tab) sous forme de lignes avec codes de couleur, dans l'ordre d'affichage d'Hypixel. */
public class TabListUtils {
	public static List<String> getTabList() {
		List<String> out = new ArrayList<>();
		var connection = Minecraft.getInstance().getConnection();
		if (connection == null) return out;
		List<PlayerInfo> infos = new ArrayList<>(connection.getListedOnlinePlayers());
		infos.sort(Comparator.comparing((PlayerInfo p) -> p.getTeam() == null ? "" : p.getTeam().getName())
			.thenComparing(p -> p.getProfile().name()));
		for (PlayerInfo info : infos) {
			var name = info.getTabListDisplayName();
			out.add(name != null ? LegacyText.toLegacy(name) : info.getProfile().name());
		}
		return out;
	}
}
