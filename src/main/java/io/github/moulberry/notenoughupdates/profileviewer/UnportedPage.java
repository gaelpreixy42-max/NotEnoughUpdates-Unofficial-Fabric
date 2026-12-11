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

package io.github.moulberry.notenoughupdates.profileviewer;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Page pas encore portee depuis l'original. */
public class UnportedPage extends GuiProfileViewerPage {
	private final GuiProfileViewer.ProfileViewerPage page;

	public UnportedPage(GuiProfileViewer instance, GuiProfileViewer.ProfileViewerPage page) {
		super(instance);
		this.page = page;
	}

	@Override
	public void drawPage(int mouseX, int mouseY, float partialTicks) {
		Utils.drawStringCentered(
			"§eCette page (" + page.name().toLowerCase() + ") n'est pas encore portee.",
			GuiProfileViewer.getGuiLeft() + getInstance().sizeX / 2f,
			GuiProfileViewer.getGuiTop() + 101, true, 0
		);
	}
}
