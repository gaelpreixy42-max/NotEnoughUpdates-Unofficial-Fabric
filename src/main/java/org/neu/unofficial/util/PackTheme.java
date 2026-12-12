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

package org.neu.unofficial.util;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Adapte les textures de menus de NEU (dessinees avec la palette vanilla : gris clair, fentes grises...)
 * a la palette du pack de ressources actif, en lisant les couleurs de minecraft:textures/gui/container/generic_54.png.
 * Sans pack, les couleurs sont identiques : la texture d'origine est utilisee telle quelle.
 */
public final class PackTheme {
	private PackTheme() {}

	private static final Identifier PALETTE_SOURCE = Identifier.parse("minecraft:textures/gui/container/generic_54.png");
	private static final Map<Identifier, Identifier> THEMED = new HashMap<>();
	/** Couleurs vanilla (RGB) et point de generic_54.png dont le pack fournit l'equivalent. */
	private static final int[] VANILLA = {0xC6C6C6, 0x8B8B8B, 0xFFFFFF, 0x373737, 0x555555, 0x000000};
	private static final int[][] POINTS = {{100, 6}, {16, 26}, {3, 3}, {7, 17}, {173, 219}, {1, 1}};

	private static int[] argbPalette;

	/** Couleurs du pack en ARGB, dans l'ordre : panneau, fente, clair, fente sombre, ombre, noir. */
	public static int[] palette() {
		if (argbPalette != null) return argbPalette;
		int[] out = new int[VANILLA.length];
		for (int i = 0; i < out.length; i++) out[i] = 0xFF000000 | VANILLA[i];
		try (InputStream in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(PALETTE_SOURCE).open(); NativeImage pal = NativeImage.read(in)) {
			int[] px = pal.getPixelsABGR();
			for (int i = 0; i < out.length; i++) {
				int c = px[POINTS[i][1] * pal.getWidth() + POINTS[i][0]];
				out[i] = (c & 0xFF00FF00) | ((c & 0xFF) << 16) | ((c >> 16) & 0xFF);
			}
		} catch (Throwable t) {
			System.err.println("[NEU] Palette du pack illisible : " + t);
		}
		// menus transparents : on garde les couleurs d'origine, opaques
		if ((out[0] >>> 24) != 0xFF || (out[1] >>> 24) != 0xFF) {
			for (int i = 0; i < out.length; i++) out[i] = 0xFF000000 | VANILLA[i];
		}
		return argbPalette = out;
	}

	private static final Map<Identifier, Boolean> PANEL = new HashMap<>();
	private static long lastCheck;
	private static int[] lastPalette;

	/** Theme automatique des textures NEU qui ressemblent a un panneau vanilla (beaucoup de gris C6C6C6). */
	public static Identifier auto(Identifier source) {
		String path = source.getPath();
		if (!source.getNamespace().equals("notenoughupdates") || path.startsWith("textures/themed/")
			// styles choisis par le joueur : on n'y touche pas
			|| path.contains("dynamic_54") || path.startsWith("invbuttons/")) return source;
		if (!PANEL.computeIfAbsent(source, PackTheme::isPanel)) return source;
		refresh();
		return themed(source);
	}

	/** Le pack peut changer en cours de partie : on relit la palette au plus toutes les 2 secondes. */
	public static void refresh() {
		long now = System.currentTimeMillis();
		if (now - lastCheck < 2000) return;
		lastCheck = now;
		argbPalette = null;
		int[] current = palette();
		if (lastPalette != null && !java.util.Arrays.equals(lastPalette, current)) THEMED.clear();
		lastPalette = current;
	}

/** Vrai si le pack actif change les couleurs des menus. */
public static boolean isCustom() {
	int[] current = palette();
	// pack a menus transparents (panneau ou fente) : on ne l'imite pas, le menu resterait illisible
	if ((current[0] >>> 24) != 0xFF || (current[1] >>> 24) != 0xFF) return false;
	for (int i = 0; i < VANILLA.length; i++) if (current[i] != (0xFF000000 | VANILLA[i])) return true;
	return false;
}

/** Remplace sur place les gris vanilla d'une image (ARGB) par ceux du pack. */
public static void recolour(NativeImage image) {
	int[] pack = palette();
	for (int y = 0; y < image.getHeight(); y++) {
		for (int x = 0; x < image.getWidth(); x++) {
			int c = image.getPixel(x, y);
			if ((c >>> 24) != 0xFF) continue;
			int rgb = c & 0xFFFFFF;
			// gris du remplissage des boutons NEU : entre la fente et le panneau
			if (rgb == 0xB4B4B4) image.setPixel(x, y, mix(pack[1], pack[0], 0.69f));
			else for (int i = 0; i < VANILLA.length; i++) {
				if (rgb == VANILLA[i]) {
					image.setPixel(x, y, pack[i]);
					break;
				}
			}
		}
	}
}

private static int mix(int a, int b, float t) {
	int out = 0xFF000000;
	for (int shift = 0; shift <= 16; shift += 8) {
		int va = (a >> shift) & 0xFF, vb = (b >> shift) & 0xFF;
		out |= Math.round(va + (vb - va) * t) << shift;
	}
	return out;
}

/** Vrai si le pack actif utilise un fond de menu sombre. */
	public static boolean isDark() {
		int c = palette()[0];
		return ((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF) < 3 * 0x80;
	}

	/** Couleur de texte des menus : le gris fonce vanilla (0x404040) devient clair sur un fond sombre. */
	public static int textColor(int vanilla) {
		return isDark() ? 0xFFAAAAAA : vanilla;
	}

	private static boolean isPanel(Identifier source) {
		try (InputStream in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(source).open(); NativeImage img = NativeImage.read(in)) {
			long opaque = 0, panel = 0;
			for (int c : img.getPixelsABGR()) {
				if ((c >>> 24) != 0xFF) continue;
				opaque++;
				if ((c & 0xFFFFFF) == VANILLA[0]) panel++;
			}
			return opaque > 0 && panel * 100 >= opaque * 25;
		} catch (Throwable t) {
			return false;
		}
	}

	/** A appeler a l'ouverture d'un menu : le pack a pu changer depuis. */
	public static void reset() {
		PANEL.clear();
		argbPalette = null;
		THEMED.clear();
	}

	public static Identifier themed(Identifier source) {
		Identifier cached = THEMED.get(source);
		if (cached != null) return cached;
		Identifier result = source;
		try {
			result = build(source);
		} catch (Throwable t) {
			System.err.println("[NEU] Theme du menu non applique (" + source + ") : " + t);
		}
		THEMED.put(source, result);
		return result;
	}

	private static Identifier build(Identifier source) throws Exception {
		var rm = Minecraft.getInstance().getResourceManager();
		int[] target = new int[VANILLA.length];
		try (InputStream in = rm.getResourceOrThrow(PALETTE_SOURCE).open(); NativeImage pal = NativeImage.read(in)) {
			int[] px = pal.getPixelsABGR();
			boolean same = true;
			for (int i = 0; i < target.length; i++) {
				target[i] = px[POINTS[i][1] * pal.getWidth() + POINTS[i][0]];
				if ((target[i] & 0xFFFFFF) != VANILLA[i] || (target[i] >>> 24) != 0xFF) same = false;
			}
			if (same || (target[0] >>> 24) != 0xFF || (target[1] >>> 24) != 0xFF) return source;
		}
		try (InputStream in = rm.getResourceOrThrow(source).open(); NativeImage img = NativeImage.read(in)) {
			int[] px = img.getPixelsABGR();
			NativeImage out = new NativeImage(img.getWidth(), img.getHeight(), false);
			for (int y = 0; y < img.getHeight(); y++) {
				for (int x = 0; x < img.getWidth(); x++) {
					int c = px[y * img.getWidth() + x];
					if ((c >>> 24) == 0xFF) {
						for (int i = 0; i < VANILLA.length; i++) {
							if ((c & 0xFFFFFF) == VANILLA[i]) { c = target[i]; break; }
						}
					}
					out.setPixelABGR(x, y, c);
				}
			}
			Identifier id = Identifier.fromNamespaceAndPath("notenoughupdates", "textures/themed/" + source.getNamespace() + "/" + source.getPath());
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> id.toString(), out));
			return id;
		}
	}
}
