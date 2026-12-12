/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscfeatures;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mode streamer : masque le numero reel des lobbies (message "Sending to server ..." et scoreboard). */
public class StreamerMode {
	private static final Pattern lobbyPattern = Pattern.compile("(mini|mega|m|M)([0-9]{1,3}[A-Z])");

	public static String filterLobbyNames(String line) {
		Matcher matcher = lobbyPattern.matcher(line);
		if (matcher.find() && matcher.groupCount() == 2) {
			String lobbyType = matcher.group(1);
			String lobbyId = matcher.group(2);
			long lobbyNum = Long.parseLong(lobbyId.substring(0, lobbyId.length() - 1));
			long obfLobbyNum = (lobbyNum * 9182739 + 11) % 500;
			char obfLobbyLetter = "ABCDEFGHIJKLMNOPQRSTUVWXYZ".charAt((int) (obfLobbyNum % 26));
			line = line.replaceAll("(mini|mega|m|M)([0-9]{1,3}[A-Z])", lobbyType + obfLobbyNum + obfLobbyLetter);
		}
		return line;
	}

	/**
	 * Ligne du scoreboard : le numero peut etre coupe par des codes couleur ou des emojis (nom de l'entree),
	 * on le cherche donc dans les seuls caracteres visibles. La ligne est rendue telle quelle sans numero.
	 */
	public static MutableComponent filterScoreboard(MutableComponent line) {
		StringBuilder visible = new StringBuilder();
		List<Style> styles = new ArrayList<>();
		line.visit((style, text) -> {
			Style current = style;
			for (int i = 0; i < text.length(); i++) {
				char c = text.charAt(i);
				if (c == '\u00a7' && i + 1 < text.length()) {
					ChatFormatting code = ChatFormatting.getByCode(text.charAt(++i));
					if (code != null) current = code == ChatFormatting.RESET ? style : current.applyLegacyFormat(code);
					continue;
				}
				visible.append(c);
				styles.add(current);
			}
			return Optional.empty();
		}, Style.EMPTY);

		// les emojis sont ignores pour la recherche ; index garde la position de chaque caractere utile
		StringBuilder search = new StringBuilder();
		List<Integer> index = new ArrayList<>();
		for (int i = 0; i < visible.length(); i++) {
			if (Character.isSurrogate(visible.charAt(i))) continue;
			search.append(visible.charAt(i));
			index.add(i);
		}
		Matcher matcher = lobbyPattern.matcher(search);
		if (!matcher.find()) return line;
		int from = index.get(matcher.start()), to = index.get(matcher.end() - 1) + 1;
		String hidden = filterLobbyNames(matcher.group());

		MutableComponent out = Component.empty();
		append(out, visible, styles, 0, from);
		out.append(Component.literal(hidden).withStyle(styles.get(from)));
		append(out, visible, styles, to, visible.length());
		return out;
	}

	/** Recopie un morceau de la ligne en regroupant les caracteres de meme style. */
	private static void append(MutableComponent out, CharSequence text, List<Style> styles, int from, int to) {
		for (int start = from, i = from + 1; i <= to; i++) {
			if (i < to && styles.get(i).equals(styles.get(start))) continue;
			out.append(Component.literal(text.subSequence(start, i).toString()).withStyle(styles.get(start)));
			start = i;
		}
	}

	public static String filterChat(String line) {
		return filterLobbyNames(line);
	}
}
