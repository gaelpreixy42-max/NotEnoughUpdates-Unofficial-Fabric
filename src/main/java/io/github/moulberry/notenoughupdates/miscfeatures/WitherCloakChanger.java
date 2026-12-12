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

package io.github.moulberry.notenoughupdates.miscfeatures;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/** Remplace le halo de creepers du Wither Cloak (Creeper Veil) par des boucliers qui tournent autour du joueur. */
public class WitherCloakChanger {
	private static final Identifier SHIELD = Identifier.parse("notenoughupdates:wither_cloak_shield.png");

	public static boolean isCloakActive = false;
	private static long lastCreeperRender = 0;
	private static long lastDeactivate = 0;
	private static Object level = null;

	public static void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) onChat(Utils.cleanColour(message.getString()));
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(WitherCloakChanger::render);
	}

	private static void onChat(String message) {
		if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return;
		if (message.equals("Creeper Veil Activated!")) {
			isCloakActive = true;
			// laisse aux creepers le temps d'apparaitre avant de conclure que le voile est tombe
			lastCreeperRender = System.currentTimeMillis();
		} else if (message.startsWith("Creeper Veil ") || message.startsWith("Not enough mana! Creeper Veil De-activated!")) {
			deactivate();
		}
	}

	private static void deactivate() {
		isCloakActive = false;
		lastDeactivate = System.currentTimeMillis();
	}

	/** Vrai si ce creeper charge fait partie du voile : son halo ne doit pas etre dessine. */
	public static boolean hidesCharge(Creeper creeper) {
		var player = Minecraft.getInstance().player;
		boolean cloak = NotEnoughUpdates.INSTANCE.config.itemOverlays.customWitherCloakToggle && player != null
			&& creeper.isInvisible() && creeper.getMaxHealth() == 20.0f && creeper.distanceTo(player) < 7.5f
			&& (isCloakActive || System.currentTimeMillis() - lastDeactivate < 300)
			&& NotEnoughUpdates.INSTANCE.isOnSkyblock();
		if (cloak) lastCreeperRender = System.currentTimeMillis();
		return cloak;
	}

	private static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != level) {
			level = mc.level;
			isCloakActive = false;
		}
		if (!isCloakActive || mc.player == null) return;
		// plus aucun creeper dessine depuis 2 s : voile coupe sans message (objet pris dans l'inventaire par exemple)
		if (System.currentTimeMillis() - lastCreeperRender >= 2000) {
			deactivate();
			return;
		}
		var config = NotEnoughUpdates.INSTANCE.config.itemOverlays;
		if (!config.customWitherCloakToggle || !NotEnoughUpdates.INSTANCE.isOnSkyblock()) return;

		double width = 0.8, height = 2.0, accuracy = 4.0;
		Vec3 player = mc.player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
		Vec3 camera = mc.gameRenderer.mainCamera().position();
		PoseStack stack = context.poseStack();
		for (int i = 0; i < config.customWitherCloakCount; i++) {
			double angle = (int) ((System.currentTimeMillis() / 30 * config.customWitherCloakSpeed * -0.5 * accuracy)
				% (360 * accuracy)) / accuracy;
			angle = (angle + 360d / config.customWitherCloakCount * i) % 360;
			double radians = Math.toRadians(angle), cos = Math.cos(radians), sin = Math.sin(radians);
			double z = config.customWitherCloakDistance;
			// les deux bords verticaux du bouclier, tournes autour du joueur
			float x1 = (float) (player.x + cos * (-width / 2) + sin * z - camera.x);
			float z1 = (float) (player.z - sin * (-width / 2) + cos * z - camera.z);
			float x2 = (float) (player.x + cos * (width / 2) + sin * z - camera.x);
			float z2 = (float) (player.z - sin * (width / 2) + cos * z - camera.z);
			float bottom = (float) (player.y - camera.y), top = bottom + (float) height;
			context.submitNodeCollector().submitCustomGeometry(stack, RenderTypes.entityTranslucentEmissive(SHIELD), (pose, buffer) -> {
				vertex(buffer, pose, x1, top, z1, 0, 0);
				vertex(buffer, pose, x2, top, z2, 1, 0);
				vertex(buffer, pose, x2, bottom, z2, 1, 1);
				vertex(buffer, pose, x1, bottom, z1, 0, 1);
			});
		}
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v) {
		buffer.addVertex(pose, x, y, z).setColor(0xFFFFFFFF).setUv(u, v)
			.setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0, 1, 0);
	}
}
