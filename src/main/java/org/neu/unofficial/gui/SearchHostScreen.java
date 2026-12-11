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

package org.neu.unofficial.gui;

import io.github.moulberry.notenoughupdates.overlays.SearchOverlayScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.neu.unofficial.SearchBridge;

/** Ecran hote d un overlay de recherche ouvert cote client (commandes /ahs /bzs /recipe ou clic sur le bouton Search). */
public class SearchHostScreen extends Screen {
	public final SearchOverlayScreen overlay;

	public SearchHostScreen(SearchOverlayScreen overlay) {
		super(Component.literal("Search"));
		this.overlay = overlay;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		SearchBridge.render(overlay, g, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		SearchBridge.mouse(overlay, event.x(), event.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(event), true);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		SearchBridge.mouse(overlay, event.x(), event.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(event), false);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		SearchBridge.key(overlay, io.github.moulberry.notenoughupdates.compat.InputCompat.key(event));
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		SearchBridge.chr(overlay, event.codepoint());
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		// La fermeture est geree par l overlay (close / escFullClose) pour envoyer la commande de recherche.
		SearchBridge.key(overlay, io.github.moulberry.notenoughupdates.compat.Keyboard.KEY_ESCAPE);
	}

	@Override
	public void removed() {
		SearchBridge.deactivate(overlay);
	}
}
