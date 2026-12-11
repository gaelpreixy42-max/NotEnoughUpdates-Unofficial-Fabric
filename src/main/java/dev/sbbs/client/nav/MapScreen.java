// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.nav;

import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.data.SafariBiome;
import dev.sbbs.data.SafariGraph;
import dev.sbbs.client.SafariAreaMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

/**
 * A map of the Safari's paths, seen from above, with where you are. Click a spot to be led
 * there.
 *
 * <p>Only the walkable paths from the route data are drawn, as in the route finder, and only
 * your own position is shown. Nothing about critters or anyone else.
 */
public final class MapScreen extends Screen {

	private static final int MARGIN = 18;
	private static final int PICK_RADIUS = 10;
	private static final int WAYPOINT_COLOUR = 0xFF55FFFF;
	/** Below this much movement, a press is a click and not the start of a drag. */
	private static final double DRAG_SLOP = 4;

	/** The picture of the Safari, made by tools/bake-map.mjs: where its corner is, and texels per block. */
	private static final Identifier PICTURE = Identifier.fromNamespaceAndPath("sbbs", "textures/gui/safari_map.png");
	private static final double PICTURE_X = -191, PICTURE_Z = -118;
	private static final int TEXELS = 4, PICTURE_W = 1028, PICTURE_H = 928;

	private final double minX, maxX, minZ, maxZ;

	private double centreX, centreZ;
	/** Pixels per block. */
	private double scale;
	private int left, top, right, bottom;

	private double pressX, pressY;
	private boolean pressed, dragged;
	private SafariGraph.Node marked;

	/**
	 * Draws the part of the picture in view. One image, however far in: nothing is drawn
	 * per path, which is what made the first version slow.
	 */
	private void drawPicture(GuiGraphicsExtractor g) {
		double halfW = (right - left) / 2.0 / scale, halfH = (bottom - top) / 2.0 / scale;
		// What is in view, in texels, cut to the picture.
		int u0 = (int) Math.max(0, Math.floor((centreX - halfW - PICTURE_X) * TEXELS));
		int v0 = (int) Math.max(0, Math.floor((centreZ - halfH - PICTURE_Z) * TEXELS));
		int u1 = (int) Math.min(PICTURE_W, Math.ceil((centreX + halfW - PICTURE_X) * TEXELS));
		int v1 = (int) Math.min(PICTURE_H, Math.ceil((centreZ + halfH - PICTURE_Z) * TEXELS));
		if (u1 <= u0 || v1 <= v0) return;
		int x0 = (int) Math.round(screenX(PICTURE_X + u0 / (double) TEXELS));
		int y0 = (int) Math.round(screenZ(PICTURE_Z + v0 / (double) TEXELS));
		int x1 = (int) Math.round(screenX(PICTURE_X + u1 / (double) TEXELS));
		int y1 = (int) Math.round(screenZ(PICTURE_Z + v1 / (double) TEXELS));
		if (x1 <= x0 || y1 <= y0) return;
		g.blit(RenderPipelines.GUI_TEXTURED, PICTURE, x0, y0, (float) u0, (float) v0, x1 - x0, y1 - y0,
			u1 - u0, v1 - v0, PICTURE_W, PICTURE_H);
	}

	public MapScreen() {
		super(Component.literal("Safari map"));
		double loX = Double.MAX_VALUE, hiX = -Double.MAX_VALUE, loZ = Double.MAX_VALUE, hiZ = -Double.MAX_VALUE;
		for (SafariGraph.Node node : SafariGraph.all()) {
			loX = Math.min(loX, node.x);
			hiX = Math.max(hiX, node.x);
			loZ = Math.min(loZ, node.z);
			hiZ = Math.max(hiZ, node.z);
		}
		minX = loX;
		maxX = hiX;
		minZ = loZ;
		maxZ = hiZ;
	}

	@Override
	protected void init() {
		left = MARGIN;
		top = MARGIN + 12;
		right = width - MARGIN;
		bottom = height - MARGIN - 12;
		scale = Math.min((right - left) / (maxX - minX + 20), (bottom - top) / (maxZ - minZ + 20));
		centreX = (minX + maxX) / 2;
		centreZ = (minZ + maxZ) / 2;
		var player = Minecraft.getInstance().player;
		if (player != null && SafariLocation.inside()) {
			centreX = player.getX();
			centreZ = player.getZ();
			scale *= 1.6;
		}
	}

	private double screenX(double worldX) {
		return (left + right) / 2.0 + (worldX - centreX) * scale;
	}

	private double screenZ(double worldZ) {
		return (top + bottom) / 2.0 + (worldZ - centreZ) * scale;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme theme = Theme.current();
		Draw.card(g, left - 8, top - 22, right - left + 16, bottom - top + 44, 0.96f);
		g.text(font, Component.literal("§lSafari map"), left, top - 14, theme.accentAt(0));
		String help = "Scroll: zoom   Drag: move   Click: lead me there   Right-click: stop";
		g.text(font, Component.literal(help), left, bottom + 8, theme.text());

		g.fill(left, top, right, bottom, 0xFF0B0F14);
		g.enableScissor(left, top, right, bottom);

		var player = Minecraft.getInstance().player;
		boolean here = player != null && SafariLocation.inside();

		drawPicture(g);

		// Named places, and what is under the pointer.
		SafariGraph.Node hover = pick(mouseX, mouseY);
		for (SafariGraph.Node node : SafariGraph.all()) {
			if (node.name.isEmpty()) continue;
			int x = (int) screenX(node.x + 0.5), y = (int) screenZ(node.z + 0.5);
			g.fill(x - 2, y - 2, x + 3, y + 3, 0xFFFFFFFF);
		}
		if (hover != null) {
			int x = (int) screenX(hover.x + 0.5), y = (int) screenZ(hover.z + 0.5);
			g.fill(x - 3, y - 3, x + 4, y + 4, WAYPOINT_COLOUR);
			SafariBiome biome = SafariAreaMap.biomeAt(hover.x, hover.y, hover.z);
			String name = !hover.name.isEmpty() ? hover.name : biome != null ? biome.displayName() : "Path";
			g.text(font, Component.literal(name), x + 6, y - 4, 0xFFFFFFFF);
		}

		// The place being led to.
		if (marked != null && Navigator.active()) {
			int x = (int) screenX(marked.x + 0.5), y = (int) screenZ(marked.z + 0.5);
			g.fill(x - 5, y, x + 6, y + 1, WAYPOINT_COLOUR);
			g.fill(x, y - 5, x + 1, y + 6, WAYPOINT_COLOUR);
		}

		// You.
		if (here) {
			int x = (int) screenX(player.getX()), y = (int) screenZ(player.getZ());
			double yaw = Math.toRadians(player.getYRot());
			int tipX = x + (int) Math.round(-Math.sin(yaw) * 9), tipY = y + (int) Math.round(Math.cos(yaw) * 9);
			for (int i = 1; i <= 9; i++) {
				int lx = x + (int) Math.round(-Math.sin(yaw) * i), ly = y + (int) Math.round(Math.cos(yaw) * i);
				g.fill(lx, ly, lx + 2, ly + 2, 0xFFFFFF55);
			}
			g.fill(tipX - 1, tipY - 1, tipX + 3, tipY + 3, 0xFFFFFF55);
			g.fill(x - 3, y - 3, x + 4, y + 4, 0xFF000000);
			g.fill(x - 2, y - 2, x + 3, y + 3, 0xFFFFFFFF);
		} else {
			g.text(font, Component.literal("You are not in the Safari"), left + 4, top + 4, 0xFFFF5555);
		}
		g.disableScissor();
	}

	/** The path point under a position on screen, preferring the one at your height. */
	private SafariGraph.Node pick(double mx, double my) {
		if (mx < left || mx > right || my < top || my > bottom) return null;
		var player = Minecraft.getInstance().player;
		boolean here = player != null && SafariLocation.inside();
		SafariGraph.Node best = null;
		double bestScore = Double.MAX_VALUE;
		for (SafariGraph.Node node : SafariGraph.all()) {
			double d = Math.hypot(screenX(node.x + 0.5) - mx, screenZ(node.z + 0.5) - my);
			if (d > PICK_RADIUS) continue;
			double score = d + (here ? Math.abs(node.y - player.getY()) * 0.4 : 0);
			if (score < bestScore) {
				bestScore = score;
				best = node;
			}
		}
		return best;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (super.mouseClicked(event, doubled)) return true;
		if (event.button() == 1) {
			Navigator.stop();
			marked = null;
			return true;
		}
		if (event.button() == 0) {
			pressed = true;
			dragged = false;
			pressX = event.x();
			pressY = event.y();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!pressed) return super.mouseDragged(event, dx, dy);
		if (!dragged && Math.hypot(event.x() - pressX, event.y() - pressY) < DRAG_SLOP) return true;
		dragged = true;
		centreX -= dx / scale;
		centreZ -= dy / scale;
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (pressed && event.button() == 0) {
			pressed = false;
			if (!dragged) {
				SafariGraph.Node node = pick(event.x(), event.y());
				if (node != null) {
					marked = node;
					Navigator.start("Map waypoint", WAYPOINT_COLOUR, java.util.List.of(node));
					onClose();
				}
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		double before = scale;
		scale = Math.max(0.2, Math.min(6, scale * Math.pow(1.15, scrollY)));
		// Keep the point under the pointer where it is.
		double worldX = centreX + (mouseX - (left + right) / 2.0) / before;
		double worldZ = centreZ + (mouseY - (top + bottom) / 2.0) / before;
		centreX = worldX - (mouseX - (left + right) / 2.0) / scale;
		centreZ = worldZ - (mouseY - (top + bottom) / 2.0) / scale;
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
