package io.github.moulberry.notenoughupdates.core;

import io.github.moulberry.notenoughupdates.compat.ScaledResolution;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.ArrayList;
import java.util.List;

/** Pile de zones de decoupe (coordonnees GUI) basee sur enableScissor / disableScissor du moteur moderne. */
public class GlScissorStack {
	private static final List<int[]> stack = new ArrayList<>();

	public static void push(int left, int top, int right, int bottom, ScaledResolution scaledResolution) {
		var g = Utils.graphics();
		if (g == null) return;
		float tx = g.pose().m20(), ty = g.pose().m21();
		g.enableScissor(Math.round(left - tx), Math.round(top - ty), Math.round(right - tx), Math.round(bottom - ty));
		stack.add(new int[]{left, top, right, bottom});
	}

	public static void pop(ScaledResolution scaledResolution) {
		var g = Utils.graphics();
		if (g == null || stack.isEmpty()) return;
		stack.remove(stack.size() - 1);
		g.disableScissor();
	}

	public static void clear() {
		var g = Utils.graphics();
		while (!stack.isEmpty()) {
			stack.remove(stack.size() - 1);
			if (g != null) g.disableScissor();
		}
	}

	public static void disableTemporary() {}

	public static void refresh(ScaledResolution scaledResolution) {}
}
