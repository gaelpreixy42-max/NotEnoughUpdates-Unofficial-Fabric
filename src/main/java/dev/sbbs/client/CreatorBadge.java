// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import net.minecraft.world.entity.Avatar;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The creator's badge in the tab list, in chat and above their head: {@code [SBBS]} after their name, and the name
 * itself in pink and blue flowing from left to right.
 *
 * <p>Drawn by the mod, so it is seen by whoever has the mod installed and nobody else.
 *
 * <p>Other people running the mod, once {@link ModUsers} knows them, get the same
 * {@code [SBBS]} after their name inside the Safari, with the name left as it is.
 */
public final class CreatorBadge {

	private static final String CREATOR = "GaelPreixy";
	private static final int PINK = 0xFF5FC8;
	private static final int BLUE = 0x4FA8FF;
	/** The creator's tag flows between these, the way the name does between pink and blue. */
	private static final int RED = 0xFF2A2A;
	private static final int BLACK = 0x1E1E1E;
	/** Where the letters of the tag start in the badge: after the name, a space and a bracket. */
	private static final int TAG_AT = CREATOR.length() + 2;
	private static final String TAG_WORD = "SBBS";
	/** Minecraft's own dark grey and dark red, which survive being turned into colour codes. */
	private static final int BRACKET_COLOUR = 0x555555;
	private static final int TAG_COLOUR = 0xAA0000;
	/** What follows the name once decorated. */
	private static final String SUFFIX = " " + Chat.TAG.strip();
	/** The name and tag as they read once decorated; only this is animated. */
	private static final int[] BADGE = (CREATOR + SUFFIX).codePoints().toArray();
	/** How long the colours take to travel one full cycle. */
	private static final long CYCLE_MILLIS = 1600;

	private record Letter(int codePoint, Style style) {
	}

	private CreatorBadge() {
	}

	/**
	 * Returns {@code line} with the creator's name decorated, and everything else on it,
	 * level and symbols included, as it was. Lines without the name come back untouched.
	 */
	public static Component decorate(Component line) {
		if (line == null) return line;
		String text = line.getString();
		// Cheap first look: this runs for every tab row and name tag, every frame.
		boolean others = ModUsers.showing();
		if (!text.contains(CREATOR) && !(others && mentionsUser(text))) return line;

		// Read letter by letter, which also resolves colour codes written into the text.
		List<Letter> letters = new ArrayList<>();
		StringBuilder plain = new StringBuilder();
		StringDecomposer.iterateFormatted(line, Style.EMPTY, (index, style, codePoint) -> {
			letters.add(new Letter(codePoint, style));
			// One char per letter, so positions in the two lists agree.
			plain.append(Character.isBmpCodePoint(codePoint) ? (char) codePoint : '?');
			return true;
		});

		// The first of the names to stand in the line is the one it is about.
		String name = null;
		int at = -1;
		List<String> candidates = new ArrayList<>(List.of(CREATOR));
		if (others) candidates.addAll(ModUsers.users());
		if (others && Minecraft.getInstance().player != null) candidates.add(Minecraft.getInstance().player.getScoreboardName());
		for (String candidate : candidates) {
			int found = find(plain, candidate);
			if (found >= 0 && (at < 0 || found < at)) {
				at = found;
				name = candidate;
			}
		}
		if (name == null) return line;

		MutableComponent result = Component.empty();
		int end = at + name.length();
		// A tag already behind the name is replaced, not doubled.
		boolean tagged = plain.substring(end).startsWith(SUFFIX);
		copy(result, letters, 0, at);
		if (name.equals(CREATOR)) {
			for (int i = 0; i < CREATOR.length(); i++) {
				result.append(Component.literal(String.valueOf(CREATOR.charAt(i)))
					.withStyle(letters.get(at + i).style().withColor(TextColor.fromRgb(colourAt(i)))));
			}
		} else {
			copy(result, letters, at, end);
		}
		result.append(tagPart(" [", BRACKET_COLOUR));
		if (name.equals(CREATOR)) {
			for (int i = 0; i < TAG_WORD.length(); i++) {
				result.append(tagPart(String.valueOf(TAG_WORD.charAt(i)), tagColourAt(TAG_AT + i)));
			}
		} else {
			result.append(tagPart(TAG_WORD, TAG_COLOUR));
		}
		result.append(tagPart("]", BRACKET_COLOUR));
		copy(result, letters, tagged ? end + SUFFIX.length() : end, letters.size());
		return result;
	}

	private static boolean mentionsUser(String text) {
		for (String name : ModUsers.users()) {
			if (text.contains(name)) return true;
		}
		Minecraft client = Minecraft.getInstance();
		return client.player != null && text.contains(client.player.getScoreboardName());
	}

	private static Component tagPart(String text, int colour) {
		return Component.literal(text).withStyle(Style.EMPTY.withColor(colour).withBold(false));
	}

	/**
	 * Whether to show {@code avatar}'s name although it is the player's own: only the
	 * creator's, and only when they can see themselves in the world.
	 */
	public static boolean showsOwnName(Avatar avatar) {
		Minecraft client = Minecraft.getInstance();
		return avatar == client.player && CREATOR.equals(client.player.getScoreboardName())
			&& !client.options.getCameraType().isFirstPerson() && !Mc.hudHidden()
			&& !avatar.isInvisible() && !Mc.inContainer();
	}

	/** Whether an old-style string, colour codes and all, has the creator's name in it. */
	public static boolean mentions(String text) {
		return text != null && text.contains(CREATOR);
	}

	/**
	 * Colours the name afresh on every frame wherever the badge is drawn, whoever draws
	 * it. Text without the badge comes back as the very same object.
	 */
	public static FormattedCharSequence animate(FormattedCharSequence text) {
		int start = badgeStart(text);
		if (start < 0) return text;
		return sink -> {
			int[] position = {0};
			return text.accept((index, style, codePoint) -> {
				int letter = position[0]++ - start;
				Style shown = style;
				if (letter >= 0 && letter < CREATOR.length()) {
					shown = style.withColor(TextColor.fromRgb(colourAt(letter)));
				} else if (letter >= TAG_AT && letter < TAG_AT + TAG_WORD.length()) {
					shown = style.withColor(TextColor.fromRgb(tagColourAt(letter)));
				}
				return sink.accept(index, shown, codePoint);
			});
		};
	}

	/** Which letter the badge starts at, or -1. Runs for all text, so it allocates little. */
	private static int badgeStart(FormattedCharSequence text) {
		int[] state = {0, 0, -1}; // letters read, letters matched, where it was found
		text.accept((index, style, codePoint) -> {
			int matched = codePoint == BADGE[state[1]] ? state[1] + 1 : codePoint == BADGE[0] ? 1 : 0;
			state[0]++;
			state[1] = matched;
			if (matched < BADGE.length) return true;
			state[2] = state[0] - BADGE.length;
			return false;
		});
		return state[2];
	}

	/**
	 * The colour of one letter of an {@code OWNER} tag in the chat: the same red and black,
	 * on the same wave, as the creator's {@code [SBBS]}.
	 */
	static int ownerTagColour(int letter) {
		return tagColourAt(TAG_AT + letter);
	}

	/** One letter of the creator's name in the chat: pink and blue, as in the tab list. */
	static int ownerNameColour(int letter) {
		return colourAt(letter);
	}

	/** Pink to blue and back, sliding towards the right as time passes. */
	private static int colourAt(int letter) {
		return mix(PINK, BLUE, wave(letter));
	}

	/** Red to black on the same wave, carried on from the name into the tag. */
	private static int tagColourAt(int letter) {
		return mix(RED, BLACK, wave(letter));
	}

	private static float wave(int letter) {
		double along = letter / (double) CREATOR.length()
			- (System.currentTimeMillis() % CYCLE_MILLIS) / (double) CYCLE_MILLIS;
		return (float) (0.5 - 0.5 * Math.cos(along * Math.PI * 2));
	}

	/** Where the name stands on its own, not as part of a longer one; -1 if nowhere. */
	private static int find(CharSequence text, String name) {
		String line = text.toString();
		for (int at = line.indexOf(name); at >= 0; at = line.indexOf(name, at + 1)) {
			int end = at + name.length();
			if (at > 0 && inName(line.charAt(at - 1))) continue;
			if (end < line.length() && inName(line.charAt(end))) continue;
			return at;
		}
		return -1;
	}

	private static boolean inName(char c) {
		return c == '_' || c < 128 && Character.isLetterOrDigit(c);
	}

	/** Appends letters {@code from} to {@code to}, joining runs of the same style. */
	private static void copy(MutableComponent into, List<Letter> letters, int from, int to) {
		StringBuilder run = new StringBuilder();
		for (int i = from; i < to; i++) {
			run.appendCodePoint(letters.get(i).codePoint());
			if (i + 1 == to || !letters.get(i + 1).style().equals(letters.get(i).style())) {
				into.append(Component.literal(run.toString()).withStyle(letters.get(i).style()));
				run.setLength(0);
			}
		}
	}

	private static int mix(int from, int to, float t) {
		int out = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			int a = (from >> shift) & 0xFF;
			int b = (to >> shift) & 0xFF;
			out |= Math.round(a + (b - a) * t) << shift;
		}
		return out;
	}
}
