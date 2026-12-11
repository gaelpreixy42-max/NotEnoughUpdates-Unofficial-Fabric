package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;

/**
 * Remplace GlStateManager (1.8.9). Les operations de matrice sont traduites vers la pile 2D du GuiGraphicsExtractor ;
 * les etats (blend, depth, lighting...) sont geres par le moteur et deviennent sans effet.
 */
public final class GlStateManager {
	private GlStateManager() {}

	public static void pushMatrix() { Utils.graphics().pose().pushMatrix(); }

	public static void popMatrix() { Utils.graphics().pose().popMatrix(); }

	public static void translate(float x, float y, float z) { Utils.graphics().pose().translate(x, y); }

	public static void scale(float x, float y, float z) { Utils.graphics().pose().scale(x, y); }

	public static void color(float r, float g, float b) { Utils.color(r, g, b, 1f); }

	public static void color(float r, float g, float b, float a) { Utils.color(r, g, b, a); }

	public static void bindTexture(int id) { if (id == 0) Utils.bindTexture(null); }

	public static void enableDepth() {}
	public static void disableDepth() {}
	public static void depthFunc(int f) {}
	public static void depthMask(boolean b) {}
	public static void enableBlend() {}
	public static void disableBlend() {}
	public static void enableAlpha() {}
	public static void disableAlpha() {}
	public static void alphaFunc(int a, float b) {}
	public static void enableLighting() {}
	public static void disableLighting() {}
	public static void enableRescaleNormal() {}
	public static void disableRescaleNormal() {}
	public static void enableTexture2D() {}
	public static void disableTexture2D() {}
	public static void blendFunc(int a, int b) {}

	public static void matrixMode(int mode) {}
	public static void loadIdentity() {}
	public static void ortho(double l, double r, double b, double t, double n, double f) {}
	public static void colorMask(boolean r, boolean g, boolean b, boolean a) {}
	public static void tryBlendFuncSeparate(int a, int b, int c, int d) {}

	/** Rotation autour de l'axe Z uniquement (le seul cas utilise par le code porte). */
	public static void rotate(float angle, float x, float y, float z) {
		if (z != 0) Utils.graphics().pose().rotate((float) Math.toRadians(angle * Math.signum(z)));
	}

	public static void disableFog() {}
	public static void disableColorMaterial() {}
}
