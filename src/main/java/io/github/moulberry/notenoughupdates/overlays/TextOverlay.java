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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.overlays;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.config.Position;
import io.github.moulberry.notenoughupdates.util.GuiScale;
import io.github.moulberry.notenoughupdates.util.Utils;
import io.github.moulberry.notenoughupdates.compat.FontRenderer;
import org.joml.Vector2f;

import java.util.List;
import java.util.function.Supplier;

public abstract class TextOverlay {
	private final Position position;
	protected Supplier<TextOverlayStyle> styleSupplier;
	public int overlayWidth = -1;
	public int overlayHeight = -1;
	public List<String> overlayStrings = null;
	private final Supplier<List<String>> dummyStrings;

	public boolean shouldUpdateFrequent = false;

	private static final int PADDING_X = 5;
	private static final int PADDING_Y = 5;

	public TextOverlay(Position position, Supplier<List<String>> dummyStrings, Supplier<TextOverlayStyle> styleSupplier) {
		this.position = position;
		this.styleSupplier = styleSupplier;
		this.dummyStrings = dummyStrings == null ? () -> null : dummyStrings;
	}

	public Vector2f getDummySize() {
		List<String> dummy = this.dummyStrings.get();
		if (dummy != null) return getSize(dummy);
		return new Vector2f(100, 50);
	}

	public boolean isEnabled() {
		return true;
	}

	public void tick() {
		update();
	}

	public void updateFrequent() {}

	public abstract void update();

	public void renderDummy() {
		render(this.dummyStrings.get(), true);
	}

	public void render() {
		if (shouldUpdateFrequent) {
			updateFrequent();
			shouldUpdateFrequent = false;
		}
		render(overlayStrings, false);
	}

	protected Vector2f getSize(List<String> strings) {
		int h = 0;
		int w = 0;
		for (String s : strings) {
			if (s == null) {
				h += 3;
				continue;
			}
			if (s.startsWith("CUSTOM")) s = s.substring(s.indexOf(':') + 1);
			for (String s2 : s.split("\n")) {
				int sw = FontRenderer.INSTANCE.getStringWidth(s2);
				if (sw > w) w = sw;
				h += 10;
			}
		}
		h -= 2;

		int paddingX = 0;
		int paddingY = 0;
		if (styleSupplier.get() == TextOverlayStyle.BACKGROUND) {
			paddingX = PADDING_X;
			paddingY = PADDING_Y;
		}
		return new Vector2f(w + paddingX * 2, h + paddingY * 2);
	}

	protected Vector2f getTextOffset() {
		return new Vector2f();
	}

	protected Vector2f getPosition(int overlayWidth, int overlayHeight, boolean scaled) {
		GuiScale scale = scaled ? Utils.peekGuiScale() : Utils.peekGuiScale();
		return new Vector2f(position.getAbsX(scale, overlayWidth), position.getAbsY(scale, overlayHeight));
	}

	public Position getPosition() {
		return position;
	}

	protected void renderLine(String line, Vector2f position, boolean dummy) {}

	private void render(List<String> strings, boolean dummy) {
		if (strings == null) return;

		Vector2f size = getSize(strings);
		overlayHeight = (int) size.y;
		overlayWidth = (int) size.x;

		Vector2f position = getPosition(overlayWidth, overlayHeight, !dummy);
		int x = (int) position.x;
		int y = (int) position.y;

		TextOverlayStyle style = styleSupplier.get();
		if (style == TextOverlayStyle.BACKGROUND) Utils.drawRect(x, y, x + overlayWidth, y + overlayHeight, 0x80000000);

		int paddingX = 0;
		int paddingY = 0;
		if (style == TextOverlayStyle.BACKGROUND) {
			paddingX = PADDING_X;
			paddingY = PADDING_Y;
		}

		Vector2f textOffset = getTextOffset();
		paddingX += (int) textOffset.x;
		paddingY += (int) textOffset.y;

		FontRenderer font = FontRenderer.INSTANCE;
		int yOff = 0;
		for (String s : strings) {
			if (s == null) {
				yOff += 3;
				continue;
			}
			for (String s2 : s.split("\n")) {
				Vector2f pos = new Vector2f(x + paddingX, y + paddingY + yOff);
				renderLine(s2, pos, dummy);
				if (s2.startsWith("CUSTOM")) s2 = s2.split(":", 2)[1];

				int xPad = (int) pos.x;
				int yPad = (int) pos.y;

				if (style == TextOverlayStyle.FULL_SHADOW) {
					String clean = Utils.cleanColourNotModifiers(s2);
					for (int xO = -2; xO <= 2; xO++) {
						for (int yO = -2; yO <= 2; yO++) {
							if (Math.abs(xO) != Math.abs(yO)) {
								int a = 200 / Math.max(Math.abs(xO), Math.abs(yO));
								font.drawString(clean, xPad + xO / 2f, yPad + yO / 2f, (a << 24), false);
							}
						}
					}
				}
				font.drawString(s2, xPad, yPad, 0xFFFFFFFF, style == TextOverlayStyle.MC_SHADOW);
				yOff += 10;
			}
		}
	}
}
