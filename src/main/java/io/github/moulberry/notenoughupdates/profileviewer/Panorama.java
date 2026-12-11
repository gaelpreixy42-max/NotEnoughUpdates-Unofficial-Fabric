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

package io.github.moulberry.notenoughupdates.profileviewer;

import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.HashMap;

/**
 * Fond panoramique de la page des familiers. Difference avec l'original : l'original dessinait un cube en 3D
 * avec OpenGL ; ici on fait defiler lentement l'image de face, comme le faisait deja son mode de repli.
 */
public class Panorama {
	private static final HashMap<String, Identifier[]> panoramasMap = new HashMap<>();

	private static boolean exists(Identifier id) {
		return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
	}

	public static synchronized Identifier[] getPanoramasForLocation(String location, String identifier) {
		String key = location + identifier;
		if (panoramasMap.containsKey(key)) return panoramasMap.get(key);
		Identifier[] result = new Identifier[6];
		String base = "notenoughupdates:panoramas/" + location + "_" + identifier + "/panorama_";
		if (!exists(Identifier.parse(base + "0.jpg"))) {
			base = "notenoughupdates:panoramas/" + location + "/panorama_";
			if (!exists(Identifier.parse(base + "0.jpg"))) base = "notenoughupdates:panoramas/unknown/panorama_";
		}
		for (int i = 0; i < 6; i++) result[i] = Identifier.parse(base + i + ".jpg");
		panoramasMap.put(key, result);
		return result;
	}

	private static final HashMap<Identifier, Identifier> loaded = new HashMap<>();

	/** Minecraft 26.x ne charge que des PNG : les panoramas JPG sont decodes avec ImageIO dans une texture dynamique. */
	private static Identifier resolve(Identifier jpg) {
		Identifier cached = loaded.get(jpg);
		if (cached != null) return cached;
		Identifier dyn = Identifier.fromNamespaceAndPath("notenoughupdates", "dyn_pano/" + jpg.getPath().replaceAll("[^a-z0-9_/.-]", "_") + ".png");
		try (var in = Minecraft.getInstance().getResourceManager().getResource(jpg).orElseThrow().open()) {
			java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(in);
			com.mojang.blaze3d.platform.NativeImage img = new com.mojang.blaze3d.platform.NativeImage(bi.getWidth(), bi.getHeight(), false);
			for (int py = 0; py < bi.getHeight(); py++) {
				for (int px = 0; px < bi.getWidth(); px++) img.setPixel(px, py, 0xFF000000 | bi.getRGB(px, py));
			}
			Minecraft.getInstance().getTextureManager().register(dyn, new net.minecraft.client.renderer.texture.DynamicTexture(() -> dyn.toString(), img));
			loaded.put(jpg, dyn);
			return dyn;
		} catch (Exception e) {
			e.printStackTrace();
			loaded.put(jpg, jpg);
			return jpg;
		}
	}

	public static void drawPanorama(float angle, int x, int y, int width, int height, float yOffset, float zOffset, Identifier[] panoramas) {
		Utils.bindTexture(resolve(panoramas[0]));
		float aspect = width / (float) height;
		float span = Math.min(1f, aspect);
		float start = ((angle % 360f) + 360f) % 360f / 360f * (1f - span);
		Utils.drawTexturedRect(x, y, width, height, start, start + span, 0, 1);
	}
}
