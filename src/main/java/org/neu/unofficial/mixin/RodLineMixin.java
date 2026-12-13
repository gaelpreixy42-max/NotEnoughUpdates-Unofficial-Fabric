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

package org.neu.unofficial.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.moulberry.notenoughupdates.miscfeatures.RodLineColour;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.client.renderer.entity.state.FishingHookRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.projectile.FishingHook;
import org.neu.unofficial.util.RodLineState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Le jeu dessine la ligne en noir, plus tard que submit : la couleur est rangee dans l'etat de rendu,
 * puis posee autour du dessin de la ligne.
 */
@Mixin(FishingHookRenderer.class)
public class RodLineMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/projectile/FishingHook;Lnet/minecraft/client/renderer/entity/state/FishingHookRenderState;F)V",
		at = @At("TAIL"), require = 0)
	private void neu$rodOwner(FishingHook hook, FishingHookRenderState state, float partial, CallbackInfo ci) {
		((RodLineState) state).neu$setLine(RodLineColour.forOwner(hook.getPlayerOwner()));
	}

	// le second dessin de submit est la ligne, le premier le bouchon
	@ModifyArg(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/FishingHookRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitCustomGeometry(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/SubmitNodeCollector$CustomGeometryRenderer;)V"),
		index = 2, require = 0)
	private SubmitNodeCollector.CustomGeometryRenderer neu$rodColour(
		SubmitNodeCollector.CustomGeometryRenderer line,
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true) FishingHookRenderState state) {
		var colour = ((RodLineState) state).neu$getLine();
		if (colour == null) return line;
		return (pose, buffer) -> {
			RodLineColour.drawing = colour;
			try {
				line.render(pose, buffer);
			} finally {
				RodLineColour.drawing = null;
			}
		};
	}

	@ModifyArg(method = "stringVertex",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setColor(I)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),
		require = 0)
	private static int neu$rodVertexColour(int colour,
		// quatrieme float de stringVertex : la position sur la ligne
		@com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 3) float fraction) {
		return RodLineColour.colour(colour, fraction);
	}
}
