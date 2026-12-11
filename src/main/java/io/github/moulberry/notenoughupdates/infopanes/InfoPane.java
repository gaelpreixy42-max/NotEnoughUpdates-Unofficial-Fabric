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

package io.github.moulberry.notenoughupdates.infopanes;

import io.github.moulberry.notenoughupdates.NEUManager;
import io.github.moulberry.notenoughupdates.NEUOverlay;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Gui;
import io.github.moulberry.notenoughupdates.util.GuiScale;

import java.awt.*;
import java.util.concurrent.CompletableFuture;

public abstract class InfoPane extends Gui {
	final NEUOverlay overlay;
	final NEUManager manager;

	public InfoPane(NEUOverlay overlay, NEUManager manager) {
		this.overlay = overlay;
		this.manager = manager;
	}

	public void reset() {}

	public void tick() {}

	public abstract void render(
		int width, int height, Color bg, Color fg, GuiScale scaledresolution, int mouseX,
		int mouseY
	);

	public abstract void mouseInput(int width, int height, int mouseX, int mouseY, boolean mouseDown);

	public void mouseInputOutside() {}

	public abstract boolean keyboardInput();

	public void renderDefaultBackground(int width, int height, Color bg) {
		int paneWidth = (int) (width / 3 * overlay.getWidthMult());
		int rightSide = (int) (width * overlay.getInfoPaneOffsetFactor());
		int leftSide = rightSide - paneWidth;

		int boxLeft = leftSide + overlay.getBoxPadding() - 5;
		int boxRight = rightSide - overlay.getBoxPadding() + 5;

		drawRect(boxLeft, overlay.getBoxPadding() - 5, boxRight,
			height - overlay.getBoxPadding() + 5, bg.getRGB()
		);
	}

	public static CompletableFuture<? extends InfoPane> create(
		NEUOverlay overlay, NEUManager manager, String infoType,
		String name, String internalName, String infoText
	) {
		// Les pages wiki (WIKI_URL) sont ouvertes dans le navigateur par NEUOverlay.showInfo ; l original les rendait avec un
		// binaire wkhtmltoimage telecharge depuis un serveur tiers, ce que ce portage ne fait pas. Repli sur un panneau texte.
		return CompletableFuture.completedFuture(new TextInfoPane(overlay, manager, name, infoText));
	}
}
