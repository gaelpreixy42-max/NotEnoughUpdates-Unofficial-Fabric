/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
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
package io.github.moulberry.notenoughupdates.overlays;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.GL11;
import io.github.moulberry.notenoughupdates.core.config.Position;
import io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay;
import io.github.moulberry.notenoughupdates.util.Calculator;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.awt.Color;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Barre de carburant des forets (port de FuelBar). */
public class FuelBar {
	public static final Identifier FUEL_BAR = Identifier.parse("notenoughupdates:fuel_bar.png");
	private static final Pattern FUEL_PATTERN = Pattern.compile("\u00a77\u00a77Fuel: .*/([0-9km]+)");

	public static final FuelBar INSTANCE = new FuelBar();

	private int currentFuel = -1;
	private int maxFuel = -1;

	public void onTick() {
		currentFuel = -1;
		var loc = SBInfo.getInstance().getLocation();
		if (loc == null) return;
		if (!(loc.startsWith("mining_") || loc.equals("crystal_hollows") || loc.equals("mineshaft"))) return;
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		if (!NotEnoughUpdates.INSTANCE.config.mining.drillFuelBar) return;

		ItemStack held = player.getMainHandItem();
		if (held.isEmpty()) return;

		String internalname = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(held);
		if (internalname == null || (!internalname.contains("_DRILL_") && !internalname.equals("DIVAN_DRILL"))) return;

		var data = held.get(DataComponents.CUSTOM_DATA);
		if (data == null) return;
		var ea = data.copyTag().getCompound("ExtraAttributes");
		currentFuel = ea.map(t -> t.getIntOr("drill_fuel", 0)).orElse(0);

		String[] lore = NotEnoughUpdates.INSTANCE.manager.getLoreFromNBT(ItemUtils.getLegacyTag(held));
		for (String line : lore) {
			try {
				Matcher matcher = FUEL_PATTERN.matcher(line);
				if (!matcher.matches()) continue;
				maxFuel = Calculator.calculate(matcher.group(1)).intValue();
				if (maxFuel < currentFuel) maxFuel = currentFuel;
			} catch (Exception ignored) {
			}
		}
	}

	/** Appele depuis le HUD, apres beginFrame et avec l'echelle GUI de NEU deja appliquee. */
	public void render() {
		if (currentFuel < 0 || maxFuel <= 0) return;
		if (!NotEnoughUpdates.INSTANCE.config.mining.drillFuelBar) return;

		var cfg = NotEnoughUpdates.INSTANCE.config.mining;
		var scaledResolution = Utils.peekGuiScale();
		Position position = cfg.drillFuelBarPosition;
		int x = position.getAbsX(scaledResolution, cfg.drillFuelBarWidth + 2);
		int y = position.getAbsY(scaledResolution, 5);
		x -= cfg.drillFuelBarWidth / 2 - 1;

		float fuelPercentage = Math.min(1f, ((float) currentFuel) / maxFuel);
		renderBar(x, y + 6, cfg.drillFuelBarWidth + 2, fuelPercentage);

		String str = String.format("\u00a72%d\u00a77/\u00a72%d \u00a76(%d%%)", currentFuel, maxFuel, (int) (fuelPercentage * 100));
		String clean = Utils.cleanColourNotModifiers(str);
		var font = io.github.moulberry.notenoughupdates.compat.FontRenderer.INSTANCE;
		for (int xO = -2; xO <= 2; xO++) {
			for (int yO = -2; yO <= 2; yO++) {
				if (Math.abs(xO) != Math.abs(yO)) {
					font.drawString(
						clean,
						x + 2 + xO / 2f,
						y + yO / 2f,
						new Color(0, 0, 0, 200 / Math.max(Math.abs(xO), Math.abs(yO))).getRGB(),
						false
					);
				}
			}
		}
		font.drawString(str, x + 2, y, 0xffffff, false);
		Utils.color(1, 1, 1, 1);
	}

	private void renderBar(float x, float y, float xSize, float completed) {
		Utils.bindTexture(FUEL_BAR);
		Color c = Color.getHSBColor(148 / 360f * completed - 20 / 360f, 0.9f, 1 - 0.5f * completed);
		Utils.color(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, 1);

		int w = (int) xSize;
		int w_2 = w / 2;
		int k = (int) Math.min(w, Math.ceil(completed * w));

		Utils.drawTexturedRect(x, y, w_2, 5, 0, w_2 / 181f, 0, 0.5f, GL11.GL_NEAREST);
		Utils.drawTexturedRect(x + w_2, y, w_2, 5, 1 - w_2 / 181f, 1f, 0, 0.5f, GL11.GL_NEAREST);

		if (k > 0) {
			Utils.drawTexturedRect(x, y, Math.min(w_2, k), 5, 0, Math.min(w_2, k) / 181f, 0.5f, 1, GL11.GL_NEAREST);
			if (completed > 0.5f) {
				Utils.drawTexturedRect(x + w_2, y, k - w_2, 5, 1 - w_2 / 181f, 1 + (k - w) / 181f, 0.5f, 1, GL11.GL_NEAREST);
			}
		}
	}
}
