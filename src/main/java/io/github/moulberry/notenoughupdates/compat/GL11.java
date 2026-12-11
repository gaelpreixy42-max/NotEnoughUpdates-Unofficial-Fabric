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
