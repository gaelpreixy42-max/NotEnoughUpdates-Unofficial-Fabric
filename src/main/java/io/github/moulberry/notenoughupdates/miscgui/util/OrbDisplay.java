/*
 * Copyright (C) 2022 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscgui.util;

import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.resources.Identifier;
import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Orbes d'experience animees de la table d'enchantement. */
public class OrbDisplay {
	private static final Identifier TEXTURE = Identifier.parse("notenoughupdates:custom_enchant_gui.png");

	private static final class Orb {
		Vector2f position, positionLast, velocity, target;
		int type, rotationDeg;
	}

	private final List<Orb> orbs = new ArrayList<>();
	private final Random random = new Random();

	public void spawnExperienceOrbs(int startX, int startY, int targetX, int targetY, int baseType) {
		for (int i = 0; i < 30; i++) {
			Orb orb = new Orb();
			orb.position = new Vector2f(startX, startY);
			orb.positionLast = new Vector2f(startX, startY);
			orb.velocity = new Vector2f(random.nextFloat() * 20 - 10, random.nextFloat() * 20 - 10);
			orb.target = new Vector2f(targetX, targetY);
			orb.type = baseType;
			orb.rotationDeg = random.nextInt(4) * 90;
			float v = random.nextFloat();
			if (v > 0.6) orb.type++;
			if (v > 0.9) orb.type++;
			orbs.add(orb);
		}
	}

	public void physicsTickOrbs() {
		orbs.removeIf(orb -> {
			Vector2f delta = new Vector2f(orb.target).sub(orb.position);
			float length = delta.length();
			if (length < 8 && orb.velocity.lengthSquared() < 20) return true;
			orb.velocity.add(delta.mul(2 / length)).mul(0.9f);
			orb.positionLast.set(orb.position);
			orb.position.add(orb.velocity);
			return false;
		});
	}

	public void renderOrbs(int offsetX, int offsetY, float partialTicks) {
		var g = Utils.graphics();
		for (Orb orb : orbs) {
			float x = orb.positionLast.x + (orb.position.x - orb.positionLast.x) * partialTicks;
			float y = orb.positionLast.y + (orb.position.y - orb.positionLast.y) * partialTicks;
			g.pose().pushMatrix();
			g.pose().translate(offsetX + x, offsetY + y);
			g.pose().rotate((float) Math.toRadians(orb.rotationDeg));
			int u = (orb.type % 3) * 16, v = (orb.type / 3) * 16 + 217;
			Utils.bindTexture(TEXTURE);
			Utils.drawTexturedRect(-8, -8, 16, 16, u / 512f, (u + 16) / 512f, v / 512f, (v + 16) / 512f, 9728);
			g.pose().popMatrix();
		}
	}
}
