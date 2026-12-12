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

package io.github.moulberry.notenoughupdates.core.config;

import io.github.moulberry.notenoughupdates.compat.Gui;
import io.github.moulberry.notenoughupdates.compat.InputCompat;
import io.github.moulberry.notenoughupdates.overlays.OverlayManager;
import io.github.moulberry.notenoughupdates.overlays.TextOverlay;
import io.github.moulberry.notenoughupdates.util.GuiScale;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.function.Supplier;

/** Editeur de position des overlays texte (/neu > Edit Gui Locations). */
public class GuiPositionEditor extends Screen {
	private final ArrayList<Position> positions;
	private final ArrayList<Position> originalPositions;
	private final ArrayList<Integer> elementWidths;
	private final ArrayList<Integer> elementHeights;
	private final ArrayList<Supplier<Boolean>> shouldRenderSupplier;
	private final Runnable positionChangedCallback;
	private final Runnable closedCallback;
	private int grabbedX = 0;
	private int grabbedY = 0;
	private int clickedPos = -1;
	public static boolean renderDrill = false;

	public GuiPositionEditor(
		LinkedHashMap<TextOverlay, Position> overlayPositions,
		Runnable positionChangedCallback,
		Runnable closedCallback
	) {
		super(Component.literal("Position Editor"));
		shouldRenderSupplier = new ArrayList<>();
		ArrayList<Position> pos = new ArrayList<>();
		ArrayList<Position> ogPos = new ArrayList<>();
		ArrayList<Integer> width = new ArrayList<>();
		ArrayList<Integer> height = new ArrayList<>();
		ArrayList<TextOverlay> overlays = new ArrayList<>(overlayPositions.keySet());
		for (int i = 0; i < overlays.size(); i++) {
			TextOverlay overlay = overlays.get(i);
			pos.add(overlayPositions.get(overlay));
			ogPos.add(pos.get(i).clone());
			width.add((int) overlay.getDummySize().x);
			height.add((int) overlay.getDummySize().y);
			shouldRenderSupplier.add(() -> {
				if (overlay.isEnabled()) {
					overlay.renderDummy();
					OverlayManager.dontRenderOverlay.add(overlay.getClass());
					return true;
				}
				return false;
			});
		}
		this.positions = pos;
		this.originalPositions = ogPos;
		this.elementWidths = width;
		this.elementHeights = height;
		this.positionChangedCallback = positionChangedCallback;
		this.closedCallback = closedCallback;
	}

	@Override
	public void removed() {
		closedCallback.run();
		renderDrill = false;
		clickedPos = -1;
		for (Position p : positions) p.setClicked(false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseXRaw, int mouseYRaw, float partialTicks) {
		Utils.beginFrame(g);
		g.fill(0, 0, width, height, 0x80101010);
		// l'editeur montre les overlays a la meme echelle que sur le HUD
		Utils.pushGuiScale(Utils.hudScale());
		GuiScale scaled = Utils.peekGuiScale();
		int mouseX = Utils.scaleMouse(mouseXRaw);
		int mouseY = Utils.scaleMouse(mouseYRaw);

		renderDrill = true;
		for (int i = 0; i < positions.size(); i++) {
			Position position = positions.get(i);
			if (!shouldRenderSupplier.get(i).get()) continue;
			int elementHeight = elementHeights.get(i);
			int elementWidth = elementWidths.get(i);
			if (position.getClicked()) {
				grabbedX += position.moveX(mouseX - grabbedX, elementWidth, scaled);
				grabbedY += position.moveY(mouseY - grabbedY, elementHeight, scaled);
				positionChangedCallback.run();
			}

			int x = position.getAbsX(scaled, elementWidth);
			int y = position.getAbsY(scaled, elementHeight);
			if (position.isCenterX()) x -= elementWidth / 2;
			if (position.isCenterY()) y -= elementHeight / 2;
			Gui.drawRect(x, y, x + elementWidth, y + elementHeight, 0x80404040);
		}
		Utils.drawStringCentered("Position Editor", scaled.getScaledWidth() / 2, 8, true, 0xffffff);
		Utils.drawStringCentered("R to Reset - Arrow keys/mouse to move", scaled.getScaledWidth() / 2, 18, true, 0xffffff);
		Utils.pushGuiScale(-1);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (InputCompat.button(event) == 0) {
			GuiScale scaled = Utils.hudGuiScale();
			int mouseX = (int) (event.x() * scaled.getScaledWidth() / width);
			int mouseY = (int) (event.y() * scaled.getScaledHeight() / height);
			for (int i = positions.size() - 1; i >= 0; i--) {
				Position position = positions.get(i);
				int elementHeight = elementHeights.get(i);
				int elementWidth = elementWidths.get(i);
				int x = position.getAbsX(scaled, elementWidth);
				int y = position.getAbsY(scaled, elementHeight);
				if (position.isCenterX()) x -= elementWidth / 2;
				if (position.isCenterY()) y -= elementHeight / 2;
				if (!position.getClicked() && mouseX >= x && mouseY >= y &&
					mouseX <= x + elementWidth && mouseY <= y + elementHeight) {
					clickedPos = i;
					position.setClicked(true);
					grabbedX = mouseX;
					grabbedY = mouseY;
					break;
				}
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = InputCompat.key(event);
		if (key == 256) {
			onClose();
			return true;
		}
		if (clickedPos != -1) {
			Position position = positions.get(clickedPos);
			int elementHeight = elementHeights.get(clickedPos);
			int elementWidth = elementWidths.get(clickedPos);
			GuiScale scaled = Utils.hudGuiScale();
			if (key == 82) { // R
				position.set(originalPositions.get(clickedPos));
			} else if (!position.getClicked()) {
				int dist = Utils.isShiftKeyDown() ? 10 : 1;
				if (key == 264) position.moveY(dist, elementHeight, scaled);
				else if (key == 265) position.moveY(-dist, elementHeight, scaled);
				else if (key == 263) position.moveX(-dist, elementWidth, scaled);
				else if (key == 262) position.moveX(dist, elementWidth, scaled);
				positionChangedCallback.run();
			}
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		for (Position position : positions) position.setClicked(false);
		return true;
	}
}
