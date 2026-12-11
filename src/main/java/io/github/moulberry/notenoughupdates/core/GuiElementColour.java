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

package io.github.moulberry.notenoughupdates.core;

import io.github.moulberry.notenoughupdates.compat.Gui;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.core.util.render.RenderUtils;
import io.github.moulberry.notenoughupdates.core.util.render.TextRenderUtils;
import net.minecraft.client.Minecraft;

import java.awt.*;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Selecteur de couleur (roue + valeur + opacite + chroma). Version 26.x : dessine tout avec des
 * rectangles pleins au lieu de textures dynamiques.
 */
public class GuiElementColour extends GuiElement {
	private final int x;
	private final int y;
	private int xSize = 119;
	private final int ySize = 89;

	private float wheelAngle = 0;
	private float wheelRadius = 0;

	private int clickedComponent = -1;

	private final Consumer<String> colourChangedCallback;
	private final Runnable closeCallback;
	private final Supplier<String> colour;

	private final boolean opacitySlider;
	private final boolean valueSlider;

	private final GuiElementTextField hexField = new GuiElementTextField(
		"",
		GuiElementTextField.SCALE_TEXT | GuiElementTextField.FORCE_CAPS | GuiElementTextField.NO_SPACE
	);

	public GuiElementColour(
		int x, int y, Supplier<String> colour, Consumer<String> colourChangedCallback,
		Runnable closeCallback
	) {
		this(x, y, colour, colourChangedCallback, closeCallback, true, true);
	}

	public GuiElementColour(
		int x, int y, Supplier<String> colour, Consumer<String> colourChangedCallback,
		Runnable closeCallback, boolean opacitySlider, boolean valueSlider
	) {
		int sw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int sh = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		this.y = Math.max(10, Math.min(sh - ySize - 10, y));
		this.x = Math.max(10, Math.min(sw - xSize - 10, x));

		this.colour = colour;
		this.colourChangedCallback = colourChangedCallback;
		this.closeCallback = closeCallback;

		int icolour = ChromaColour.specialToSimpleRGB(colour.get());
		Color c = new Color(icolour);
		float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
		updateAngleAndRadius(hsv);

		this.opacitySlider = opacitySlider;
		this.valueSlider = valueSlider;

		if (!valueSlider) xSize -= 15;
		if (!opacitySlider) xSize -= 15;
	}

	public void updateAngleAndRadius(float[] hsv) {
		this.wheelRadius = hsv[1];
		this.wheelAngle = hsv[0] * 360;
	}

	private static void frame(int x1, int y1, int x2, int y2, int argb) {
		Gui.drawRect(x1, y1, x2, y1 + 1, argb);
		Gui.drawRect(x1, y2 - 1, x2, y2, argb);
		Gui.drawRect(x1, y1, x1 + 1, y2, argb);
		Gui.drawRect(x2 - 1, y1, x2, y2, argb);
	}

	public void render() {
		RenderUtils.drawFloatingRectDark(x, y, xSize, ySize);

		int currentColour = ChromaColour.specialToSimpleRGB(colour.get());
		Color c = new Color(currentColour, true);
		float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);

		// roue 64x64
		for (int px = 0; px < 64; px++) {
			for (int py = 0; py < 64; py++) {
				float radius = (float) Math.sqrt(((px - 32) * (px - 32) + (py - 32) * (py - 32)) / 1024f);
				if (radius > 1) continue;
				float angle = (float) Math.toDegrees(Math.atan((32 - px) / (py - 32 + 1E-5)) + Math.PI / 2);
				if (py < 32) angle += 180;
				int rgb = Color.getHSBColor(angle / 360f, (float) Math.pow(radius, 1.5f), hsv[2]).getRGB();
				Gui.drawRect(x + 5 + px, y + 5 + py, x + 6 + px, y + 6 + py, rgb | 0xff000000);
			}
		}
		int ring = 0xff000000;
		frame(x + 4, y + 4, x + 5 + 64 + 1, y + 5 + 64 + 1, 0x40000000);

		float selradius = (float) Math.pow(wheelRadius, 1 / 1.5f) * 32;
		int selx = (int) (Math.cos(Math.toRadians(wheelAngle)) * selradius);
		int sely = (int) (Math.sin(Math.toRadians(wheelAngle)) * selradius);

		int valueOffset = 0;
		if (valueSlider) {
			valueOffset = 15;
			int bx = x + 5 + 64 + 5;
			for (int py = 0; py < 64; py++) {
				int rgb = Color.getHSBColor(wheelAngle / 360, wheelRadius, (64 - py) / 64f).getRGB();
				Gui.drawRect(bx, y + 5 + py, bx + 10, y + 6 + py, rgb | 0xff000000);
			}
			frame(bx - 1, y + 4, bx + 11, y + 70, ring);
		}

		int opacityOffset = 0;
		if (opacitySlider) {
			opacityOffset = 15;
			int bx = x + 5 + 64 + 5 + valueOffset;
			for (int py = 0; py < 64; py++) {
				boolean chk = ((py / 5) & 1) == 0;
				Gui.drawRect(bx, y + 5 + py, bx + 5, y + 6 + py, chk ? 0xffbbbbbb : 0xff777777);
				Gui.drawRect(bx + 5, y + 5 + py, bx + 10, y + 6 + py, chk ? 0xff777777 : 0xffbbbbbb);
				int a = Math.min(255, (64 - py) * 4);
				Gui.drawRect(bx, y + 5 + py, bx + 10, y + 6 + py, (currentColour & 0x00FFFFFF) | (a << 24));
			}
			frame(bx - 1, y + 4, bx + 11, y + 70, ring);
		}

		int chromaSpeed = ChromaColour.getSpeed(colour.get());
		int currentColourChroma = ChromaColour.specialToChromaRGB(colour.get());
		Color cChroma = new Color(currentColourChroma, true);
		float[] hsvChroma = Color.RGBtoHSB(cChroma.getRed(), cChroma.getGreen(), cChroma.getBlue(), null);
		int cx = x + 5 + 64 + valueOffset + opacityOffset + 5;

		if (chromaSpeed > 0) {
			for (int py = 0; py < 64; py++) {
				Gui.drawRect(cx, y + 5 + py, cx + 10, y + 6 + py,
					Color.HSBtoRGB(hsvChroma[0], 0.8f, 0.3f + 0.7f * (64 - py) / 64f) | 0xff000000);
			}
			frame(cx - 1, y + 4, cx + 11, y + 70, ring);
		} else {
			Gui.drawRect(cx, y + 5 + 27, cx + 10, y + 5 + 37,
				Color.HSBtoRGB((hsvChroma[0] + (System.currentTimeMillis() - ChromaColour.startTime) / 1000f) % 1, 0.8f, 0.8f)
					| 0xff000000);
			frame(cx - 1, y + 5 + 26, cx + 11, y + 5 + 38, ring);
		}

		if (valueSlider) Gui.drawRect(x + 5 + 64 + 5, y + 5 + 64 - (int) (64 * hsv[2]),
			x + 5 + 64 + valueOffset, y + 5 + 64 - (int) (64 * hsv[2]) + 1, 0xFF000000
		);
		if (opacitySlider) Gui.drawRect(x + 5 + 64 + 5 + valueOffset, y + 5 + 64 - c.getAlpha() / 4,
			x + 5 + 64 + valueOffset + opacityOffset, y + 5 + 64 - c.getAlpha() / 4 - 1, 0xFF000000
		);
		if (chromaSpeed > 0) {
			Gui.drawRect(cx, y + 5 + 64 - (int) (chromaSpeed / 255f * 64),
				cx + 10, y + 5 + 64 - (int) (chromaSpeed / 255f * 64) + 1, 0xFF000000);
		}

		// curseur de la roue
		int dx = x + 5 + 32 + selx;
		int dy = y + 5 + 32 + sely;
		frame(dx - 3, dy - 3, dx + 4, dy + 4, 0xff000000);
		frame(dx - 2, dy - 2, dx + 3, dy + 3, 0xffffffff);

		TextRenderUtils.drawStringCenteredScaledMaxWidth("\u00a77" + Math.round(hsv[2] * 100),
			x + 5 + 64 + 5 + 5 - (Math.round(hsv[2] * 100) == 100 ? 1 : 0), y + 5 + 64 + 5 + 5, true, 13, -1
		);
		if (opacitySlider) {
			TextRenderUtils.drawStringCenteredScaledMaxWidth(
				"\u00a77" + Math.round(c.getAlpha() / 255f * 100),
				x + 5 + 64 + 5 + valueOffset + 5, y + 5 + 64 + 5 + 5, true, 13, -1
			);
		}
		if (chromaSpeed > 0) {
			TextRenderUtils.drawStringCenteredScaledMaxWidth("\u00a77" +
					(int) ChromaColour.getSecondsForSpeed(chromaSpeed) + "s",
				x + 5 + 64 + 5 + valueOffset + opacityOffset + 6, y + 5 + 64 + 5 + 5, true, 13, -1
			);
		}

		hexField.setSize(48, 10);
		if (!hexField.getFocus()) hexField.setText(Integer.toHexString(c.getRGB() & 0xFFFFFF).toUpperCase(Locale.ROOT));

		StringBuilder sb = new StringBuilder("\u00a77#");
		for (int i = 0; i < 6 - hexField.getText().length(); i++) sb.append("0");
		sb.append("\u00a7f");

		hexField.setPrependText(sb.toString());
		hexField.render(x + 5 + 8, y + 5 + 64 + 5);
	}

	public boolean mouseInput(int mouseX, int mouseY) {
		float mouseXF = (float) Mouse.getScaledX();
		float mouseYF = (float) Mouse.getScaledY();

		if ((Mouse.getEventButton() == 0 || Mouse.getEventButton() == 1) && Mouse.getEventButtonState()) {
			if (mouseX > x + 5 + 8 && mouseX < x + 5 + 8 + 48) {
				if (mouseY > y + 5 + 64 + 5 && mouseY < y + 5 + 64 + 5 + 10) {
					hexField.mouseClicked(mouseX, mouseY, Mouse.getEventButton());
					clickedComponent = -1;
					return true;
				}
			}
		}
		if (!Mouse.getEventButtonState() && Mouse.getEventButton() == 0) {
			clickedComponent = -1;
		}
		if (Mouse.getEventButtonState() && Mouse.getEventButton() == 0) {
			if (mouseX >= x && mouseX <= x + 119 &&
				mouseY >= y && mouseY <= y + 89) {
				hexField.unfocus();

				int xWheel = mouseX - x - 5;
				int yWheel = mouseY - y - 5;

				if (xWheel > 0 && xWheel < 64) {
					if (yWheel > 0 && yWheel < 64) {
						clickedComponent = 0;
					}
				}

				int xValue = mouseX - (x + 5 + 64 + 5);
				int y = mouseY - this.y - 5;

				int opacityOffset = opacitySlider ? 15 : 0;
				int valueOffset = valueSlider ? 15 : 0;

				if (y > -5 && y <= 69) {
					if (valueSlider) {
						if (xValue > 0 && xValue < 10) {
							clickedComponent = 1;
						}
					}

					if (opacitySlider) {
						int xOpacity = mouseX - (x + 5 + 64 + 5 + valueOffset);

						if (xOpacity > 0 && xOpacity < 10) {
							clickedComponent = 2;
						}
					}
				}

				int chromaSpeed = ChromaColour.getSpeed(colour.get());
				int xChroma = mouseX - (x + 5 + 64 + valueOffset + opacityOffset + 5);
				if (xChroma > 0 && xChroma < 10) {
					if (chromaSpeed > 0) {
						if (y > -5 && y <= 69) {
							clickedComponent = 3;
						}
					} else if (mouseY > this.y + 5 + 27 && mouseY < this.y + 5 + 37) {
						int currentColour = ChromaColour.specialToSimpleRGB(colour.get());
						Color c = new Color(currentColour, true);
						colourChangedCallback.accept(ChromaColour.special(200, c.getAlpha(), currentColour));
					}
				}
			} else {
				hexField.unfocus();
				closeCallback.run();
				return false;
			}
		}
		if (Mouse.isButtonDown(0) && clickedComponent >= 0) {
			int currentColour = ChromaColour.specialToSimpleRGB(colour.get());
			Color c = new Color(currentColour, true);
			float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);

			float xWheel = mouseXF - x - 5;
			float yWheel = mouseYF - y - 5;

			if (clickedComponent == 0) {
				float angle = (float) Math.toDegrees(Math.atan((32 - xWheel) / (yWheel - 32 + 1E-5)) + Math.PI / 2);
				xWheel = Math.max(0, Math.min(64, xWheel));
				yWheel = Math.max(0, Math.min(64, yWheel));
				float radius = (float) Math.sqrt(((xWheel - 32) * (xWheel - 32) + (yWheel - 32) * (yWheel - 32)) / 1024f);
				if (yWheel < 32) angle += 180;

				this.wheelAngle = angle;
				this.wheelRadius = (float) Math.pow(Math.min(1, radius), 1.5f);
				int rgb = Color.getHSBColor(angle / 360f, wheelRadius, hsv[2]).getRGB();
				colourChangedCallback.accept(ChromaColour.special(ChromaColour.getSpeed(colour.get()), c.getAlpha(), rgb));
				return true;
			}

			float y = mouseYF - this.y - 5;
			y = Math.max(0, Math.min(64, y));

			if (clickedComponent == 1) {
				int rgb = Color.getHSBColor(wheelAngle / 360, wheelRadius, 1 - y / 64f).getRGB();
				colourChangedCallback.accept(ChromaColour.special(ChromaColour.getSpeed(colour.get()), c.getAlpha(), rgb));
				return true;
			}

			if (clickedComponent == 2) {
				colourChangedCallback.accept(ChromaColour.special(ChromaColour.getSpeed(colour.get()),
					255 - Math.round(y / 64f * 255), currentColour
				));
				return true;
			}

			if (clickedComponent == 3) {
				colourChangedCallback.accept(ChromaColour.special(255 - Math.round(y / 64f * 255), c.getAlpha(), currentColour));
			}
			return true;
		}
		return false;
	}

	public boolean keyboardInput() {
		if (Keyboard.getEventKeyState() && hexField.getFocus()) {
			if (Keyboard.getEventKey() == Keyboard.KEY_ESCAPE) {
				hexField.unfocus();
				return true;
			}
			String old = hexField.getText();

			hexField.keyTyped(Keyboard.getEventCharacter(), Keyboard.getEventKey());

			if (hexField.getText().length() > 6) {
				hexField.setText(old);
			} else {
				try {
					String text = hexField.getText().toLowerCase(Locale.ROOT);

					int rgb = Integer.parseInt(text, 16);
					int alpha = (ChromaColour.specialToSimpleRGB(colour.get()) >> 24) & 0xFF;
					colourChangedCallback.accept(ChromaColour.special(ChromaColour.getSpeed(colour.get()), alpha, rgb));

					Color c = new Color(rgb);
					float[] hsv = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
					updateAngleAndRadius(hsv);
				} catch (Exception ignored) {
				}
			}

			return true;
		}
		return false;
	}
}
