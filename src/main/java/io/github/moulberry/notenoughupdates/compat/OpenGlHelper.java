package io.github.moulberry.notenoughupdates.compat;

public final class OpenGlHelper {
	private OpenGlHelper() {}

	/** Les framebuffers hors ecran de l'original ne sont pas utilises : le rendu direct est employe. */
	public static boolean isFramebufferEnabled() { return false; }
}
