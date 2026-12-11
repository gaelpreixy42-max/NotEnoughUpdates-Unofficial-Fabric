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

package io.github.moulberry.notenoughupdates.miscgui;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.mbgui.MBAnchorPoint;
import io.github.moulberry.notenoughupdates.mbgui.MBDeserializer;
import io.github.moulberry.notenoughupdates.mbgui.MBGuiElement;
import io.github.moulberry.notenoughupdates.mbgui.MBGuiGroupFloating;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import io.github.moulberry.notenoughupdates.compat.InputCompat;
import io.github.moulberry.notenoughupdates.compat.Gui;
import io.github.moulberry.notenoughupdates.compat.GlStateManager;
import io.github.moulberry.notenoughupdates.compat.EnumChatFormatting;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import org.joml.Vector2f;

import java.awt.*;

public class NEUOverlayPlacements extends Screen {
	public NEUOverlayPlacements() {
		super(net.minecraft.network.chat.Component.literal("NEU Overlay Placements"));
	}

	private int clickedX;
	private int clickedY;
	private int clickedAnchorX;
	private int clickedAnchorY;
	private MBGuiElement clickedElement;
	private Button guiButton;

	@Override
	protected void init() {
		guiButton = Button.builder(net.minecraft.network.chat.Component.literal("Reset to Default"), b -> resetDefaults())
			.bounds(5, 5, 150, 20).build();
		addRenderableWidget(guiButton);
	}

	private void resetDefaults() {
		NotEnoughUpdates.INSTANCE.config.hidden.overlayQuickCommand = "";
		NotEnoughUpdates.INSTANCE.config.hidden.overlaySearchBar = "";
		NotEnoughUpdates.INSTANCE.overlay.resetAnchors(false);
		NotEnoughUpdates.INSTANCE.overlay.guiGroup.recalculate();
	}

	private final boolean dropdownMenuShown = false;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		Utils.beginFrame(g);
		g.fill(0, 0, width, height, 0xC0101010);

		/*GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		Utils.bindTexture(icons);
		GlStateManager.enableBlend();

		GlStateManager.tryBlendFuncSeparate(775, 769, 1, 0);
		GlStateManager.enableAlpha();
		this.drawTexturedModalRect(width / 2 - 7, height / 2 - 7, 0, 0, 16, 16);*/

		if (mouseX < 300 && mouseY < 300 && clickedElement != null) {
			guiButton.setY(height - 5 - guiButton.getHeight());
		} else {
			guiButton.setY(5);
		}

		EnumChatFormatting GOLD = EnumChatFormatting.GOLD;


		NotEnoughUpdates.INSTANCE.overlay.updateGuiGroupSize();

		Gui.drawRect((width - 176) / 2, (height - 166) / 2,
			(width + 176) / 2, (height + 166) / 2, new Color(100, 100, 100, 200).getRGB()
		);
		Utils.drawStringCentered(GOLD + "Inventory", width / 2f, height / 2f, false, 0);

		MBGuiGroupFloating mainGroup = NotEnoughUpdates.INSTANCE.overlay.guiGroup;
		mainGroup.render(0, 0);
		GlStateManager.translate(0, 0, 500);
		for (MBGuiElement element : mainGroup.getChildren()) {
			MBAnchorPoint anchorPoint = mainGroup.getChildrenMap().get(element);
			Vector2f position = mainGroup.getChildrenPosition().get(element);

			Gui.drawRect(
				(int) position.x,
				(int) position.y,
				(int) position.x + element.getWidth(),
				(int) position.y + element.getHeight(),
				new Color(100, 100, 100, 200).getRGB()
			);

			switch (anchorPoint.anchorPoint) {
				case TOPLEFT:
				case TOPRIGHT:
				case BOTLEFT:
				case BOTRIGHT:
					Gui.drawRect(
						(int) (position.x + element.getWidth() * anchorPoint.anchorPoint.x * 0.9f),
						(int) (position.y + element.getHeight() * anchorPoint.anchorPoint.y * 0.9f),
						(int) (position.x + element.getWidth() * anchorPoint.anchorPoint.x * 0.9f + element.getWidth() * 0.1f),
						(int) (position.y + element.getHeight() * anchorPoint.anchorPoint.y * 0.9f + element.getHeight() * 0.1f),
						new Color(200, 200, 200, 100).getRGB()
					);
					break;
				case TOPMID:
					Gui.drawRect((int) position.x, (int) position.y,
						(int) position.x + element.getWidth(), (int) (position.y + element.getHeight() * 0.1f),
						new Color(200, 200, 200, 100).getRGB()
					);
					break;
				case MIDLEFT:
					Gui.drawRect((int) position.x, (int) position.y,
						(int) (position.x + element.getWidth() * 0.1f), (int) position.y + element.getHeight(),
						new Color(200, 200, 200, 100).getRGB()
					);
					break;
				case MIDRIGHT:
					Gui.drawRect((int) (position.x + element.getWidth() * 0.9f), (int) position.y,
						(int) position.x + element.getWidth(), (int) position.y + element.getHeight(),
						new Color(200, 200, 200, 100).getRGB()
					);
					break;
				case BOTMID:
					Gui.drawRect((int) position.x, (int) (position.y + element.getHeight() * 0.9f),
						(int) position.x + element.getWidth(), (int) position.y + element.getHeight(),
						new Color(200, 200, 200, 100).getRGB()
					);
					break;
				case MIDMID:
					Gui.drawRect((int) (position.x + element.getWidth() * 0.45f), (int) (position.y + element.getHeight() * 0.45f),
						(int) (position.x + element.getWidth() * 0.55f), (int) (position.y + element.getHeight() * 0.55f),
						new Color(200, 200, 200, 100).getRGB()
					);
					break;

			}

			if (anchorPoint.inventoryRelative) {
				Utils.drawStringCentered(
					GOLD + "Inv-Relative",
					position.x + element.getWidth() * 0.5f, position.y + element.getHeight() * 0.5f, false, 0
				);
			}
		}
		GlStateManager.translate(0, 0, -500);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (guiButton.isMouseOver(event.x(), event.y())) return super.mouseClicked(event, doubleClick);
		clicked(Utils.scaleMouse(event.x()), Utils.scaleMouse(event.y()), InputCompat.button(event));
		return true;
	}

	private void clicked(int mouseX, int mouseY, int mouseButton) {

		if (mouseButton != 0 && mouseButton != 1) return;

		MBGuiGroupFloating mainGroup = NotEnoughUpdates.INSTANCE.overlay.guiGroup;
		int index = 0;
		for (MBGuiElement element : mainGroup.getChildren()) {
			MBAnchorPoint anchorPoint = mainGroup.getChildrenMap().get(element);
			Vector2f position = mainGroup.getChildrenPosition().get(element);

			if (mouseX > position.x && mouseX < position.x + element.getWidth()) {
				if (mouseY > position.y && mouseY < position.y + element.getHeight()) {
					if (mouseButton == 0) {
						clickedElement = element;
						clickedX = mouseX;
						clickedY = mouseY;
						clickedAnchorX = (int) anchorPoint.offset.x;
						clickedAnchorY = (int) anchorPoint.offset.y;
					} else {
						if (io.github.moulberry.notenoughupdates.compat.Keyboard.isKeyDown(io.github.moulberry.notenoughupdates.compat.Keyboard.KEY_LCONTROL)) {
							anchorPoint.inventoryRelative = !anchorPoint.inventoryRelative;
						} else {
							MBAnchorPoint.AnchorPoint[] vals = MBAnchorPoint.AnchorPoint.values();
							anchorPoint.anchorPoint = vals[(anchorPoint.anchorPoint.ordinal() + 1) % vals.length];

							mainGroup.recalculate();

							anchorPoint.offset.x += position.x - mainGroup.getChildrenPosition().get(element).x;
							anchorPoint.offset.y += position.y - mainGroup.getChildrenPosition().get(element).y;

							mainGroup.recalculate();

							if (index == 0) {
								NotEnoughUpdates.INSTANCE.config.hidden.overlaySearchBar = anchorPoint.toString();
							} else if (index == 1) {
								NotEnoughUpdates.INSTANCE.config.hidden.overlayQuickCommand = anchorPoint.toString();
							}
						}
					}
					return;
				}
			}
			index++;
		}

		clickedElement = null;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		clickedElement = null;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (clickedElement == null) return super.mouseDragged(event, dx, dy);
		dragged(Utils.scaleMouse(event.x()), Utils.scaleMouse(event.y()));
		return true;
	}

	private void dragged(int mouseX, int mouseY) {
		if (clickedElement != null) {
			MBGuiGroupFloating mainGroup = NotEnoughUpdates.INSTANCE.overlay.guiGroup;
			MBAnchorPoint anchorPoint = mainGroup.getChildrenMap().get(clickedElement);

			if (io.github.moulberry.notenoughupdates.compat.Keyboard.isKeyDown(io.github.moulberry.notenoughupdates.compat.Keyboard.KEY_LCONTROL)) {
				int dX = mouseX - clickedX;
				int dY = mouseY - clickedY;
				if (Math.abs(dX) > Math.abs(dY)) {
					anchorPoint.offset.x = mouseX - clickedX + clickedAnchorX;
					anchorPoint.offset.y = clickedAnchorY;
				} else {
					anchorPoint.offset.x = clickedAnchorX;
					anchorPoint.offset.y = mouseY - clickedY + clickedAnchorY;
				}
			} else {
				anchorPoint.offset.x = mouseX - clickedX + clickedAnchorX;
				anchorPoint.offset.y = mouseY - clickedY + clickedAnchorY;
			}

			int index = 0;
			for (MBGuiElement element : mainGroup.getChildren()) {
				if (element == clickedElement) {
					if (index == 0) {
						NotEnoughUpdates.INSTANCE.config.hidden.overlaySearchBar = anchorPoint.toString();
					} else if (index == 1) {
						NotEnoughUpdates.INSTANCE.config.hidden.overlayQuickCommand = anchorPoint.toString();
					}
					break;
				}
				index++;
			}
			try {
				MBDeserializer.serializeAndSave(mainGroup, "overlay");
			} catch (Exception ignored) {
			}
			mainGroup.recalculate();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
