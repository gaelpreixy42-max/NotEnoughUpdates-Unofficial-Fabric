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

package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Constantes OpenGL gardees pour que le code d'origine compile ; elles n'ont plus d'effet (voir Utils). */
public final class GL11 {
	private GL11() {}

	public static final int GL_NEAREST = 9728, GL_ZERO = 0, GL_PROJECTION = 5889, GL_MODELVIEW = 5888, GL_GREATER = 516, GL_LINEAR = 9729, GL_SRC_ALPHA = 770, GL_ONE_MINUS_SRC_ALPHA = 771,
		GL_ONE = 1, GL_LESS = 513, GL_LEQUAL = 515, GL_EQUAL = 514, GL_SRC_COLOR = 768, GL_TEXTURE_2D = 3553;

	public static void glScalef(float x, float y, float z) { Utils.graphics().pose().scale(x, y); }

	public static void glTranslatef(float x, float y, float z) { Utils.graphics().pose().translate(x, y); }

	public static void glColor4f(float r, float g, float b, float a) { Utils.color(r, g, b, a); }

	public static void glBindTexture(int target, int id) {}
	public static void glPushMatrix() { Utils.graphics().pose().pushMatrix(); }
	public static void glPopMatrix() { Utils.graphics().pose().popMatrix(); }
	public static void glBlendFunc(int a, int b) {}
}
