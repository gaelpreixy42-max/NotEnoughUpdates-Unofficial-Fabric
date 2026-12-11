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

package io.github.moulberry.notenoughupdates.miscgui;

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.InputCompat;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.core.GuiElementTextField;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Menu de choix du waypoint a suivre. */
public class GuiNavigation extends Screen {
	public static Identifier BACKGROUND = Identifier.fromNamespaceAndPath("notenoughupdates", "textures/gui/navigation.png");
	public static final int PIN_POSITION_U = 182;
	public static final int PIN_POSITION_V = 3;
	public static final int TICK_POSITION_U = 182;
	public static final int TICK_POSITION_V = 34;
	public static final int ICON_SIZE = 26;

	public static final int SEARCH_BAR_X = 14;
	public static final int SEARCH_BAR_Y = 11;
	public static final int SEARCH_BAR_WIDTH = 151;
	public static final int SEARCH_BAR_HEIGHT = 24;
	public static final int LIST_START_X = 14;
	public static final int LIST_START_Y = 43;
	public static final int LIST_OFFSET_Y = 28;
	public static final int TEXT_OFFSET_X = 28;
	public static final int LIST_COUNT = 6;

	private List<String> searchResults = new ArrayList<>();
	private final int xSize = 176;
	private final int ySize = 222;
	private int guiLeft, guiTop;
	private final GuiElementTextField textField = new GuiElementTextField("", SEARCH_BAR_WIDTH, SEARCH_BAR_HEIGHT, 0);

	public GuiNavigation() {
		super(Component.literal("Navigation"));
	}

	@Override
	protected void init() {
		NotEnoughUpdates.INSTANCE.config.hidden.hasOpenedWaypointMenu = true;
		guiLeft = (width - xSize) / 2;
		guiTop = (height - ySize) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void blit(int x, int y, int u, int v, int w, int h) {
		Utils.drawTexturedRect(x, y, w, h, u / 256f, (u + w) / 256f, v / 256f, (v + h) / 256f, 9728);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		g.fill(0, 0, width, height, 0xA0101010);
		Utils.beginFrame(g);
		Utils.bindTexture(BACKGROUND);
		blit(guiLeft, guiTop, 0, 0, xSize, ySize);
		textField.render(guiLeft + SEARCH_BAR_X, guiTop + SEARCH_BAR_Y);

		refreshResults();
		var nav = NotEnoughUpdates.INSTANCE.navigation;
		var font = net.minecraft.client.Minecraft.getInstance().font;
		for (int i = 0; i < LIST_COUNT && i < searchResults.size(); i++) {
			String name = searchResults.get(i);
			JsonObject json = nav.getWaypoints().get(name);
			if (json == null) continue;
			boolean selected = name.equals(nav.getInternalname());
			int baseX = guiLeft + LIST_START_X;
			int baseY = guiTop + LIST_START_Y + LIST_OFFSET_Y * i;
			Utils.bindTexture(BACKGROUND);
			blit(baseX, baseY, selected ? TICK_POSITION_U : PIN_POSITION_U, selected ? TICK_POSITION_V : PIN_POSITION_V,
				ICON_SIZE, ICON_SIZE);
			Utils.drawStringF(json.get("displayname").getAsString(), baseX + TEXT_OFFSET_X,
				baseY + LIST_OFFSET_Y / 2F - font.lineHeight / 2F, false, 0x000000);
		}
	}

	private void refreshResults() {
		String text = textField.getText().toLowerCase(Locale.ROOT);
		var nav = NotEnoughUpdates.INSTANCE.navigation;
		List<String> results = nav.getWaypoints().values().stream()
			.filter(it -> it.get("internalname").getAsString().toLowerCase(Locale.ROOT).contains(text)
				|| it.get("displayname").getAsString().toLowerCase(Locale.ROOT).contains(text))
			.map(it -> it.get("internalname").getAsString())
			.sorted(Comparator.comparing(String::length).thenComparing(String.CASE_INSENSITIVE_ORDER))
			.collect(Collectors.toList());
		String tracked = nav.getInternalname();
		if (tracked != null) {
			results.remove(tracked);
			results.add(0, tracked);
		}
		searchResults = results;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int mouseX = (int) event.x();
		int mouseY = (int) event.y();
		int button = InputCompat.button(event);
		if (Utils.isWithinRect(mouseX, mouseY, guiLeft + SEARCH_BAR_X, guiTop + SEARCH_BAR_Y, SEARCH_BAR_WIDTH, SEARCH_BAR_HEIGHT)) {
			textField.mouseClicked(mouseX, mouseY, button);
		} else {
			textField.setFocus(false);
		}
		var nav = NotEnoughUpdates.INSTANCE.navigation;
		for (int i = 0; i < LIST_COUNT && i < searchResults.size(); i++) {
			int baseX = guiLeft + LIST_START_X;
			int baseY = guiTop + LIST_START_Y + LIST_OFFSET_Y * i;
			if (Utils.isWithinRect(mouseX, mouseY, baseX, baseY, ICON_SIZE, ICON_SIZE)) {
				String thing = searchResults.get(i);
				if (thing.equals(nav.getInternalname())) nav.untrackWaypoint();
				else nav.trackWaypoint(thing);
				Utils.playPressSound();
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = InputCompat.key(event);
		Keyboard.setEvent(key, (char) 0, true);
		if (textField.getFocus() && key != 256) {
			textField.keyTyped((char) 0, key);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (event.codepoint() > 0xFFFF) return true;
		Keyboard.setEvent(0, (char) event.codepoint(), true);
		if (textField.getFocus()) textField.keyTyped((char) event.codepoint(), 0);
		return true;
	}
}
