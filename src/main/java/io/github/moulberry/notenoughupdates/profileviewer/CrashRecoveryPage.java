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

public class CrashRecoveryPage extends GuiProfileViewerPage {
	private final Exception exception;

	public CrashRecoveryPage(
		GuiProfileViewer instance,
		Exception exception,
		GuiProfileViewer.ProfileViewerPage lastViewedPage
	) {
		super(instance);
		this.exception = exception;
		exception.printStackTrace();
	}

	@Override
	public void drawPage(int mouseX, int mouseY, float partialTicks) {
		float cx = GuiProfileViewer.getGuiLeft() + getInstance().sizeX / 2f;
		int y = GuiProfileViewer.getGuiTop() + 30;
		Utils.drawStringCentered("§cLooks like your profile viewer crashed.", cx, y, true, 0);
		Utils.drawStringCentered("§7" + exception, cx, y + 12, true, 0);
		StackTraceElement[] st = exception.getStackTrace();
		for (int i = 0; i < Math.min(st.length, 8); i++) {
			Utils.drawStringCentered("§8" + st[i], cx, y + 28 + i * 10, true, 0);
		}
	}
}
