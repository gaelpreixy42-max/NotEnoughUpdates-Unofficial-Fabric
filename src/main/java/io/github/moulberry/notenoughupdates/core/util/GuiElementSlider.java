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
package io.github.moulberry.notenoughupdates.core.util;

import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.core.GuiElement;
import io.github.moulberry.notenoughupdates.util.GuiTextures;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.function.Consumer;

/** Barre de reglage horizontale. Version 26.x : l'etat de la souris est lu a chaque rendu. */
public class GuiElementSlider extends GuiElement {
	public int x;
	public int y;
	public int width;
	private static final int HEIGHT = 16;

	private final float minValue;
	private final float maxValue;
	private final float minStep;

	private float value;
	private final Consumer<Float> setCallback;

	private boolean clicked = false;

	public GuiElementSlider(
		int x, int y, int width, float minValue, float maxValue, float minStep,
		float value, Consumer<Float> setCallback
	) {
		if (minStep < 0) minStep = 0.01f;
		this.x = x;
		this.y = y;
		this.width = width;
		this.minValue = minValue;
		this.maxValue = maxValue;
		this.minStep = minStep;
		this.value = value;
		this.setCallback = setCallback;
	}

	public void setValue(float value) {
		this.value = value;
	}

	private float valueAt(double mouseX) {
		float v = (float) ((mouseX - x) * (maxValue - minValue) / width + minValue);
		v = Math.max(minValue, Math.min(maxValue, v));
		return (float) (Math.round(v / minStep) * (double) minStep);
	}

	@Override
	public void render() {
		if (clicked && !Mouse.isButtonDown(0)) clicked = false;
		if (clicked) {
			value = valueAt(Mouse.getScaledX());
			setCallback.accept(value);
		}
		float sliderAmount = Math.max(0, Math.min(1, (value - minValue) / (maxValue - minValue)));
		int sliderAmountI = (int) (width * sliderAmount);

		Utils.bindTexture(GuiTextures.slider_on_cap);
		Utils.drawTexturedRect(x, y, 4, HEIGHT, 9728);
		Utils.bindTexture(GuiTextures.slider_off_cap);
		Utils.drawTexturedRect(x + width - 4, y, 4, HEIGHT, 9728);
		if (sliderAmountI > 5) {
			Utils.bindTexture(GuiTextures.slider_on_segment);
			Utils.drawTexturedRect(x + 4, y, sliderAmountI - 4, HEIGHT, 9728);
		}
		if (sliderAmountI < width - 5) {
			Utils.bindTexture(GuiTextures.slider_off_segment);
			Utils.drawTexturedRect(x + sliderAmountI, y, width - 4 - sliderAmountI, HEIGHT, 9728);
		}
		for (int i = 1; i < 4; i++) {
			int notchX = x + width * i / 4 - 1;
			Utils.bindTexture(notchX > x + sliderAmountI ? GuiTextures.slider_off_notch : GuiTextures.slider_on_notch);
			Utils.drawTexturedRect(notchX, y + (HEIGHT - 4) / 2, 2, 4, 9728);
		}
		Utils.bindTexture(GuiTextures.slider_button_new);
		Utils.drawTexturedRect(x + sliderAmountI - 4, y, 8, HEIGHT, 9728);
	}

	/** Appele au clic : demarre le glissement si la souris est sur la barre. */
	@Override
	public boolean mouseInput(int mouseX, int mouseY) {
		if (mouseX > x && mouseX < x + width && mouseY > y && mouseY < y + HEIGHT) {
			clicked = true;
			value = valueAt(mouseX);
			setCallback.accept(value);
			return true;
		}
		return false;
	}

	@Override
	public boolean keyboardInput() {
		return false;
	}
}
