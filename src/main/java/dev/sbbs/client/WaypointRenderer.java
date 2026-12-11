// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.compat.Mc;
import dev.sbbs.client.nav.MobTracker;
import dev.sbbs.client.nav.Navigator;
import dev.sbbs.client.nav.Route;
import dev.sbbs.data.SafariBiome;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Draws the marks: boxes, labels and tracer lines, with the game's own gizmos.
 *
 * <p>A waypoint is drawn on top of the terrain; a highlight stays depth-tested, and
 * never gets a label or a tracer.
 */
public final class WaypointRenderer {

	/** Where the label sits above the top of the box. */
	private static final float LABEL_HEIGHT = 0.5f;
	/** Gizmo text divides this by 16, giving vanilla's name-tag scale of 0.025. */
	private static final float LABEL_SCALE = 0.4f;
	/** Past this many blocks labels grow with distance, to stay the same size on screen. */
	private static final double LABEL_NEAR = 10;

	private record Lead(List<Vec3> line, int colour) {
	}

	private static List<Lead> leads = List.of();
	private static int ticks;

	private WaypointRenderer() {
	}

	/** Works out the routes to waypoints twice a second; drawing them happens every frame. */
	public static void tick() {
		if (++ticks % 10 != 0) return;
		SbbsConfig config = ConfigManager.get();
		SbbsConfig.GuideConfig guide = config.guide;
		Minecraft client = Minecraft.getInstance();
		// One thing leads at a time: a chosen destination, then a critter, then these.
		if (client.player == null || !guide.enabled || guide.tracers == 0 || !config.display.showsHere()
			|| !SafariLocation.inSafari() || Navigator.active() || MobTracker.leading()) {
			leads = List.of();
			return;
		}

		Vec3 at = client.player.position();
		List<Markers.Marker> goals = Markers.collect().stream()
			.filter(m -> m.style() == Markers.Style.WAYPOINT)
			.filter(m -> m.box().getCenter().distanceTo(at) <= guide.maxDistance)
			.filter(m -> !m.label().equals("Hideonwall perch") || SafariLocation.biome() == SafariBiome.HAUNTED)
			.toList();
		if (goals.isEmpty()) {
			leads = List.of();
			return;
		}
		List<List<Vec3>> lines = Route.planAll(goals.stream().map(m -> m.box().getCenter()).toList());
		List<Lead> all = new ArrayList<>(goals.size());
		for (int i = 0; i < goals.size(); i++) all.add(new Lead(lines.get(i), goals.get(i).colour()));
		// Nearest to walk to, which is not always nearest as the crow flies.
		leads = guide.tracers == 2 ? all
			: List.of(Collections.min(all, Comparator.comparingDouble(l -> Route.length(l.line()))));
	}

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(WaypointRenderer::render);
	}

	private static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || Mc.hudHidden()) return;
		SbbsConfig config = ConfigManager.get();
		SbbsConfig.GuideConfig guide = config.guide;
		if (!guide.enabled || !config.display.showsHere()) return;

		List<Markers.Marker> markers = Markers.collect();

		Camera camera = Mc.camera();
		Vec3 eye = camera.position();
		for (Lead lead : leads) Route.draw(lead.line(), lead.colour());

		for (Markers.Marker marker : markers) {
			Vec3 centre = marker.box().getCenter();
			double distance = centre.distanceTo(eye);
			if (distance > guide.maxDistance) continue;

			boolean waypoint = marker.style() == Markers.Style.WAYPOINT;
			AABB box = marker.box();
			int colour = marker.colour();

			// Slightly outset so it does not z-fight whatever it is drawn around.
			int fillAlpha = Math.round(((colour >>> 24) & 0xFF) * guide.fillOpacity);
			GizmoStyle style = waypoint && fillAlpha > 0
				? GizmoStyle.strokeAndFill(colour, guide.lineWidth, (fillAlpha << 24) | (colour & 0xFFFFFF))
				: GizmoStyle.stroke(colour, guide.lineWidth);
			GizmoProperties outline = Gizmos.cuboid(box.inflate(0.005), style);

			if (!waypoint) continue;
			outline.setAlwaysOnTop();

			// A beam above each Hideonwall perch, to pick them out from a distance.
			if (marker.label().startsWith("Hideonwall")) {
				Gizmos.line(new Vec3(centre.x, box.maxY, centre.z), new Vec3(centre.x, box.maxY + 12, centre.z),
					colour, guide.lineWidth * 2).setAlwaysOnTop();
			}

			float scale = LABEL_SCALE * guide.labelSize * (float) Math.max(1, distance / LABEL_NEAR);
			String text = "%s §7%dm".formatted(marker.label(), Math.round(distance));
			Gizmos.billboardText(text,
					new Vec3(centre.x, box.maxY + LABEL_HEIGHT * Math.max(1, distance / LABEL_NEAR), centre.z),
					TextGizmo.Style.forColorAndCentered(colour | 0xFF000000).withScale(scale))
				.setAlwaysOnTop();
		}
	}
}
