package io.github.moulberry.notenoughupdates.compat;

/** Remplace le Framebuffer 1.8 : jamais utilise (OpenGlHelper.isFramebufferEnabled() est faux), present pour la compilation. */
public class Framebuffer {
	public static final Framebuffer MAIN = new Framebuffer(0, 0, false);
	public int framebufferWidth, framebufferHeight;

	public Framebuffer(int w, int h, boolean depth) {
		framebufferWidth = w;
		framebufferHeight = h;
	}

	public void createBindFramebuffer(int w, int h) {}
	public void framebufferClear() {}
	public void bindFramebuffer(boolean viewport) {}
	public void bindFramebufferTexture() {}
}
