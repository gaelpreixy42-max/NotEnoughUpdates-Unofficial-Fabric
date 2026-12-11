package io.github.moulberry.notenoughupdates.compat;

/** Remplace les utilitaires de net.minecraft.util.MathHelper (1.8.9) utilises par NEU. */
public final class MathHelper {
	private MathHelper() {}

	public static int clamp_int(int v, int min, int max) { return v < min ? min : Math.min(v, max); }

	public static float clamp_float(float v, float min, float max) { return v < min ? min : Math.min(v, max); }

	public static double clamp_double(double v, double min, double max) { return v < min ? min : Math.min(v, max); }

	public static int floor_double(double v) { return (int) Math.floor(v); }

	public static int ceiling_double_int(double v) { return (int) Math.ceil(v); }
}
