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

package org.neu.unofficial;

import io.github.moulberry.notenoughupdates.NEUOverlay;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Remplace RenderListener (Forge) : relie NEUOverlay aux ecrans de conteneur (inventaire, coffres...) via l'API d'ecrans
 * de Fabric. Reprend la logique hoverInv / focusInv de l'original.
 * TODO(skyblock) : l'original n'affiche l'overlay que sur SkyBlock (isOnSkyblock) ; il est ici actif partout pour les tests.
 */
public final class NeuOverlayEvents {
	private NeuOverlayEvents() {}

	private static int savedLeft, savedTop;
	private static boolean hidden = false;
	private static boolean hoverInv = false;
	private static boolean focusInv = false;
	private static Screen lastScreen = null;

	/** Rendus a faire sous les infobulles (voir ScreenTooltipLayerMixin), par ecran. */
	private static final java.util.Map<Screen, ScreenEvents.AfterExtract> UNDER_TOOLTIPS = new java.util.HashMap<>();

	public static void renderUnderTooltips(Screen screen, net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float dt) {
		var renderer = UNDER_TOOLTIPS.get(screen);
		if (renderer != null) renderer.afterExtract(screen, g, mx, my, dt);
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			// ecrans NEU avec champs de texte : sans cela aucun caractere tape ne leur parvient
			if (screen instanceof io.github.moulberry.notenoughupdates.miscgui.GuiEnchantColour
				|| screen instanceof io.github.moulberry.notenoughupdates.miscgui.GuiNavigation
				|| screen instanceof io.github.moulberry.notenoughupdates.miscgui.itemcustomization.GuiItemCustomize
				|| screen instanceof io.github.moulberry.notenoughupdates.profileviewer.GuiProfileViewer) {
				setTextInput(false);
				setTextInput(true);
				ScreenEvents.remove(screen).register(s -> setTextInput(false));
				return;
			}
			if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen sign) {
				setupSearchSign(sign);
				return;
			}
			if (screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen cs) {
				io.github.moulberry.notenoughupdates.util.Utils.lastOpenChestName = cs.getTitle().getString();
				io.github.moulberry.notenoughupdates.miscfeatures.EnchantingSolvers.onGuiOpen(screen);
			}
			if (!(screen instanceof AbstractContainerScreen<?> container)) return;
			// Cree a la premiere ouverture : la fenetre n'existe pas encore pendant l'initialisation du mod.
			if (NotEnoughUpdates.INSTANCE.overlay == null) {
				NotEnoughUpdates.INSTANCE.overlay = new NEUOverlay(NotEnoughUpdates.INSTANCE.manager);
			}
			NEUOverlay overlay = NotEnoughUpdates.INSTANCE.overlay;
			if (lastScreen != screen) {
				if (!(lastScreen instanceof AbstractContainerScreen)) overlay.reset();
				lastScreen = screen;
			}
			ScreenEvents.remove(screen).register(UNDER_TOOLTIPS::remove);
			ScreenEvents.remove(screen).register(s -> {
				if (lastScreen == s) lastScreen = null;
				setTextInput(false);
			});

			ScreenEvents.AfterExtract panels = (s, g, mx, my, dt) -> {
				io.github.moulberry.notenoughupdates.miscfeatures.EnchantingSolvers.render(container, g);
				io.github.moulberry.notenoughupdates.miscfeatures.AuctionSortModeWarning.render(container, g);
				io.github.moulberry.notenoughupdates.miscfeatures.AuctionProfit.render(container, g);
				io.github.moulberry.notenoughupdates.miscfeatures.DungeonNpcProfitOverlay.render(container, g, mx, my);
				io.github.moulberry.notenoughupdates.miscfeatures.DungeonChestProfit.render(container, g);
				io.github.moulberry.notenoughupdates.miscfeatures.TrophyRewards.render(container, g);
				io.github.moulberry.notenoughupdates.miscfeatures.KatSitterInfo.render(container, g);
				io.github.moulberry.notenoughupdates.miscfeatures.AbiphoneFavourites.render(container, g);
				io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionHelperOverlay.render(container, g);
			};
			// les fenetres d'avertissement restent au-dessus de tout
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, dt) -> {
				io.github.moulberry.notenoughupdates.miscfeatures.PresetWarning.render(g);
				io.github.moulberry.notenoughupdates.miscfeatures.AuctionBINWarning.render(g, mx, my);
				io.github.moulberry.notenoughupdates.miscfeatures.BazaarPriceWarning.render(g, mx, my);
				io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial.TablistTutorial.render(container, g);
			});
			ScreenEvents.AfterExtract menus = (s, g, mx, my, dt) -> {
				var calendar = io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance();
				if (calendarActive(container)) {
					g.fill(container.leftPos - 2, container.topPos - 2, container.leftPos + container.imageWidth + 2,
						container.topPos + container.imageHeight + 2, 0xFF141414);
					Mouse.setPosition(mx, my);
					Utils.beginFrame(g);
					g.nextStratum();
					calendar.renderScreen(mx, my);
					return;
				}
				if (tradeActive(container)) {
					Utils.beginFrame(g);
					g.nextStratum();
					io.github.moulberry.notenoughupdates.miscgui.TradeWindow.render(container, g, mx, my);
					setTextInput(false);
					return;
				}
				if (hexActive(container)) {
					Mouse.setPosition(mx, my);
					Utils.beginFrame(g);
					g.nextStratum();
					io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().render(dt, title(container));
					setTextInput(io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().isTyping());
					return;
				}
				if (enchantActive(container)) {
					Mouse.setPosition(mx, my);
					Utils.beginFrame(g);
					g.nextStratum();
					io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().render(mx, my, dt);
					setTextInput(io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().isTyping());
					return;
				}
				if (storageActive(container)) {
					g.fill(container.leftPos - 2, container.topPos - 2, container.leftPos + container.imageWidth + 2,
						container.topPos + container.imageHeight + 2, 0xFF141414);
					Mouse.setPosition(mx, my);
					Utils.beginFrame(g);
					io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance().render();
					return;
				}
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) { setTextInput(false); return; }
				Mouse.setPosition(mx, my);
				Utils.beginFrame(g);
				calendar.onScreenBackground();
				calendar.onScreenPost();
				io.github.moulberry.notenoughupdates.overlays.EquipmentOverlay.INSTANCE.render(container, mx, my);
				io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking.getInstance().render(container, mx, my);
				updateFocus(container, overlay, mx, my);
				overlay.render(hoverInv && focusInv);
				if (NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
					io.github.moulberry.notenoughupdates.miscgui.InventoryButtonsHandler.render(container, mx, my);
				}
				io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionHelperOverlay.renderHover(container, mx, my);
				overlay.renderTooltip();
				syncTextInput(overlay);
			};
			UNDER_TOOLTIPS.put(screen, (s, g, mx, my, dt) -> {
				panels.afterExtract(s, g, mx, my, dt);
				if (!calendarActive(container) && !storageActive(container) && !enchantActive(container) && !hexActive(container) && !tradeActive(container)) menus.afterExtract(s, g, mx, my, dt);
			});
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, dt) -> {
				if (calendarActive(container) || storageActive(container) || enchantActive(container) || hexActive(container) || tradeActive(container)) menus.afterExtract(s, g, mx, my, dt);
			});

			ScreenEvents.afterTick(screen).register(s -> {
				if (hexActive(container)) io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().tick(title(container));
				if (enchantActive(container)) io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().tick();
			});

			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
				if (io.github.moulberry.notenoughupdates.miscfeatures.PresetWarning.mouseClick(e.x(), e.y())) return false;
				if (io.github.moulberry.notenoughupdates.miscfeatures.AuctionBINWarning.mouseClick(e.x(), e.y())) return false;
				if (io.github.moulberry.notenoughupdates.miscfeatures.BazaarPriceWarning.mouseClick(e.x(), e.y())) return false;
				if (tradeActive(container)) {
					io.github.moulberry.notenoughupdates.miscgui.TradeWindow.click(container, (int) e.x(), (int) e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e));
					return false;
				}
				if (NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() && io.github.moulberry.notenoughupdates.overlays.EquipmentOverlay.INSTANCE.click(e.x(), e.y(), container)) return false;
				if (io.github.moulberry.notenoughupdates.miscfeatures.WardrobeMouseButtons.onInput(container, io.github.moulberry.notenoughupdates.compat.InputCompat.button(e) - 100)) return false;
				if (hexActive(container)) {
					Mouse.setPosition(e.x(), e.y());
					Mouse.setButtonEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), true);
					io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().mouseInput((int) e.x(), (int) e.y());
					return false;
				}
				if (enchantActive(container)) {
					io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().mouseClicked((int) e.x(), (int) e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e));
					return false;
				}
				if (calendarActive(container)) {
					Mouse.setPosition(e.x(), e.y());
					Mouse.setButtonEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), true);
					io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance().onMouse();
					return false;
				}
				if (NotEnoughUpdates.INSTANCE.isOnSkyblock() && container.hoveredSlot != null) {
					int btn = io.github.moulberry.notenoughupdates.compat.InputCompat.button(e);
					var hs = container.hoveredSlot;
					if (io.github.moulberry.notenoughupdates.miscfeatures.AntiCoopAdd.onSlotClick(hs)) return false;
					if (io.github.moulberry.notenoughupdates.overlays.AuctionSearchOverlay.onSlotClick(hs, btn)
						|| io.github.moulberry.notenoughupdates.overlays.BazaarSearchOverlay.onSlotClick(hs, btn)
						|| io.github.moulberry.notenoughupdates.overlays.RecipeSearchOverlay.onSlotClick(hs, btn)) return false;
				}
				if (storageActive(container)) return storageMouse(e.x(), e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), true, 0);
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return true;
				if (io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionHelperOverlay.click(container, e.x(), e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e))) return false;
				if (NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() &&
					io.github.moulberry.notenoughupdates.miscgui.InventoryButtonsHandler.mouseClick(container, e.x(), e.y(), true)) {
					return false;
				}
				// menus ameliores : un clic sur le decor devient un clic molette, sans rien prendre sur le curseur (comme l'original)
				var pane = container.hoveredSlot;
				if (pane != null && io.github.moulberry.notenoughupdates.miscfeatures.BetterContainers.isOverriding(container)
					&& io.github.moulberry.notenoughupdates.miscfeatures.BetterContainers.isBlankStack(pane.getItem())
					&& container.getMenu().getCarried().isEmpty() && io.github.moulberry.notenoughupdates.compat.InputCompat.button(e) < 2) {
					Minecraft client = Minecraft.getInstance();
					client.gameMode.handleContainerInput(container.getMenu().containerId, pane.index, 2,
						net.minecraft.world.inventory.ContainerInput.CLONE, client.player);
					return false;
				}
				Mouse.setPosition(e.x(), e.y());
				Mouse.setButtonEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), true);
				updateFocus(container, overlay, e.x(), e.y());
				if (!(hoverInv && focusInv)) {
					return !overlay.mouseInput();
				}
				overlay.mouseInputInv();
				return true;
			});

			ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> {
				if (tradeActive(container)) return false;
				if (calendarActive(container)) return false;
				if (hexActive(container)) {
					Mouse.setButtonEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), false);
					io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().mouseReleased();
					return false;
				}
				if (enchantActive(container)) {
					io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().mouseReleased();
					return false;
				}
				if (storageActive(container)) return storageMouse(e.x(), e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), false, 0);
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return true;
				if (NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() &&
					io.github.moulberry.notenoughupdates.miscgui.InventoryButtonsHandler.mouseClick(container, e.x(), e.y(), false)) {
					return false;
				}
				Mouse.setPosition(e.x(), e.y());
				Mouse.setButtonEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), false);
				updateFocus(container, overlay, e.x(), e.y());
				if (!(hoverInv && focusInv)) {
					return !overlay.mouseInput();
				}
				return true;
			});

			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> {
				if (tradeActive(container)) return false;
				if (calendarActive(container)) return false;
				if (hexActive(container)) {
					Mouse.setPosition(mx, my);
					Mouse.setButtonEvent(-1, false);
					Mouse.setScroll(sy);
					io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().mouseInput((int) mx, (int) my);
					return false;
				}
				if (enchantActive(container)) {
					io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().mouseScrolled((int) mx, sy);
					return false;
				}
				if (storageActive(container)) return storageMouse(mx, my, -1, false, sy);
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return true;
				Mouse.setPosition(mx, my);
				Mouse.setButtonEvent(-1, false);
				Mouse.setScroll(sy);
				updateFocus(container, overlay, mx, my);
				if (!(hoverInv && focusInv)) {
					return !overlay.mouseInput();
				}
				return true;
			});

			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> {
				if (io.github.moulberry.notenoughupdates.miscfeatures.PresetWarning.key(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e))) return false;
				if (io.github.moulberry.notenoughupdates.miscfeatures.AuctionBINWarning.key(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e))) return false;
				if (io.github.moulberry.notenoughupdates.miscfeatures.BazaarPriceWarning.key(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e))) return false;
				if (io.github.moulberry.notenoughupdates.miscfeatures.BazaarAHCtrlF.key(container, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e))) return false;
				if (tradeActive(container)) {
					var mouse = Minecraft.getInstance().mouseHandler;
					var window = Minecraft.getInstance().getWindow();
					return io.github.moulberry.notenoughupdates.miscgui.TradeWindow.keyPressed(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), (int) mouse.getScaledXPos(window), (int) mouse.getScaledYPos(window));
				}
				if (io.github.moulberry.notenoughupdates.miscfeatures.WardrobeMouseButtons.onInput(container, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e))) return false;
				if (io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionHelperOverlay.key(container, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e))) return false;
				if (calendarActive(container)) {
					Keyboard.setEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), (char) 0, true);
					return !io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance().onKeyboard();
				}
				if (hexActive(container)) {
					var hex = io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance();
					if (hex.isTyping()) {
						hex.keyTyped((char) 0, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e));
						return false;
					}
					return io.github.moulberry.notenoughupdates.compat.InputCompat.key(e) == 256 || Minecraft.getInstance().options.keyInventory.matches(e);
				}
				if (enchantActive(container)) {
					var enchant = io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance();
					if (enchant.isTyping()) {
						enchant.keyTyped((char) 0, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e));
						return false;
					}
					// Echap, touche d'inventaire et verrouillage passent ; le reste (jeter, barre rapide) est bloque
					return io.github.moulberry.notenoughupdates.compat.InputCompat.key(e) == 256 || Minecraft.getInstance().options.keyInventory.matches(e);
				}
				if (storageActive(container)) {
					Keyboard.setEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), (char) 0, true);
					return !io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance().keyboardInput();
				}
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return true;
				{
					int k = io.github.moulberry.notenoughupdates.compat.InputCompat.key(e);
					boolean repeat = Keyboard.isKeyDown(k);
					Keyboard.setEvent(k, (char) 0, true);
					io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking.getInstance().keyboardInput(container, true, k, repeat);
				}
				Keyboard.setEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), (char) 0, true);
				return !overlay.keyboardInput(focusInv);
			});

			ScreenKeyboardEvents.allowKeyRelease(screen).register((s, e) -> {
				if (storageActive(container)) {
					Keyboard.setEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), (char) 0, false);
					return true;
				}
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return true;
				Keyboard.setEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), (char) 0, false);
				io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking.getInstance().keyboardInput(container, false, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e), false);
				return true;
			});

			ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> {
				if (tradeActive(container)) return false;
				if (hexActive(container)) {
					if (e.codepoint() <= 0xFFFF) io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().keyTyped((char) e.codepoint(), 0);
					return false;
				}
				if (enchantActive(container)) {
					if (e.codepoint() <= 0xFFFF) io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().keyTyped((char) e.codepoint(), 0);
					return false;
				}
				if (storageActive(container)) {
					if (e.codepoint() > 0xFFFF) return true;
					Keyboard.setEvent(0, (char) e.codepoint(), true);
					return !io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance().keyboardInput();
				}
				if (!NotEnoughUpdates.INSTANCE.isOnSkyblock()) return true;
				if (e.codepoint() > 0xFFFF) return true;
				return !overlay.charTyped((char) e.codepoint());
			});
		});
	}

	private static void setupSearchSign(net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen sign) {
		io.github.moulberry.notenoughupdates.overlays.SearchOverlayScreen overlay = null;
		if (io.github.moulberry.notenoughupdates.overlays.AuctionSearchOverlay.isinAhSign(sign))
			overlay = new io.github.moulberry.notenoughupdates.overlays.AuctionSearchOverlay();
		else if (io.github.moulberry.notenoughupdates.overlays.BazaarSearchOverlay.isinBzSign(sign))
			overlay = new io.github.moulberry.notenoughupdates.overlays.BazaarSearchOverlay();
		if (overlay == null) return;
		final var ov = overlay.bindToSign(sign);
		SearchBridge.bindSign(sign);
		SearchBridge.activate(ov);
		ScreenEvents.remove(sign).register(s -> {
			SearchBridge.unbindSign(sign);
			SearchBridge.deactivate(ov);
		});
		ScreenEvents.afterExtract(sign).register((s, g, mx, my, dt) -> SearchBridge.render(ov, g, mx, my));
		ScreenMouseEvents.allowMouseClick(sign).register((s, e) -> {
			SearchBridge.mouse(ov, e.x(), e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), true);
			return false;
		});
		ScreenMouseEvents.allowMouseRelease(sign).register((s, e) -> {
			SearchBridge.mouse(ov, e.x(), e.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(e), false);
			return false;
		});
		ScreenKeyboardEvents.allowKeyPress(sign).register((s, e) -> {
			SearchBridge.key(ov, io.github.moulberry.notenoughupdates.compat.InputCompat.key(e));
			return false;
		});
		ScreenKeyboardEvents.allowCharType(sign).register((s, e) -> {
			SearchBridge.chr(ov, e.codepoint());
			return false;
		});
	}

	private static boolean calendarActive(AbstractContainerScreen<?> screen) {
		return screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen &&
			io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance().isScreenActive();
	}

	/** L'interface NEU du Hex remplace-t-elle ce menu ? (Hex, gemmes, fioles d'XP) */
	private static boolean hexActive(AbstractContainerScreen<?> screen) {
		return io.github.moulberry.notenoughupdates.miscgui.hex.GuiCustomHex.getInstance().shouldOverride(screen);
	}

	private static String title(AbstractContainerScreen<?> screen) {
		return Utils.cleanColour(screen.getTitle().getString());
	}

	/** L'interface NEU de la table d'enchantement remplace-t-elle ce menu ? */
	private static boolean enchantActive(AbstractContainerScreen<?> screen) {
		return io.github.moulberry.notenoughupdates.miscgui.GuiCustomEnchant.getInstance().shouldOverride(screen);
	}

	private static boolean tradeActive(AbstractContainerScreen<?> screen) {
		return io.github.moulberry.notenoughupdates.miscgui.TradeWindow.tradeWindowActive(screen);
	}

	private static boolean storageActive(AbstractContainerScreen<?> screen) {
		return screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen cs &&
			NotEnoughUpdates.INSTANCE.isOnSkyblock() &&
			io.github.moulberry.notenoughupdates.miscfeatures.StorageManager.getInstance()
				.shouldRenderStorageOverlay(io.github.moulberry.notenoughupdates.util.Utils.cleanColour(cs.getTitle().getString()));
	}

	/** Retourne vrai si l evenement doit continuer vers le jeu (donc faux quand l overlay l a consomme). */
	private static boolean storageMouse(double mx, double my, int button, boolean down, double scroll) {
		Mouse.setPosition(mx, my);
		Mouse.setButtonEvent(button, down);
		if (scroll != 0) Mouse.setScroll(scroll);
		var overlay = io.github.moulberry.notenoughupdates.miscgui.StorageOverlay.getInstance();
		if (overlay.mouseInput((int) mx, (int) my)) return false;
		if (down && button >= 0 && Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen cs) {
			for (var slot : cs.getMenu().slots) {
				var cir = new io.github.moulberry.notenoughupdates.compat.CallbackInfoReturnable<Boolean>();
				overlay.overrideIsMouseOverSlot(slot, (int) mx, (int) my, cir);
				if (Boolean.TRUE.equals(cir.getReturnValue())) {
					boolean shift = Keyboard.isKeyDown(340) || Keyboard.isKeyDown(344);
					Minecraft mc = Minecraft.getInstance();
					mc.gameMode.handleContainerInput(cs.getMenu().containerId, slot.index, button,
						shift ? net.minecraft.world.inventory.ContainerInput.QUICK_MOVE : net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player);
					return false;
				}
			}
		}
		return false;
	}

	private static final Object TEXT_INPUT_OWNER = new Object();
	private static boolean textInputOn = false;

	/** Depuis 26.2, Minecraft ne transmet les caracteres tapes que si un champ de saisie a demande le texte : on le fait pour la barre de recherche. */
	private static void syncTextInput(NEUOverlay overlay) {
		setTextInput(NEUOverlay.searchBarHasFocus);
	}

	public static void setTextInput(boolean on) {
		if (on == textInputOn) return;
		textInputOn = on;
		// Les signatures different entre 26.2 (sans argument) et 26.3 (avec un « proprietaire ») : reflexion.
		Object manager = Minecraft.getInstance().textInputManager();
		String name = on ? "startTextInput" : "stopTextInput";
		try {
			try {
				manager.getClass().getMethod(name, Object.class).invoke(manager, TEXT_INPUT_OWNER);
			} catch (NoSuchMethodException e) {
				manager.getClass().getMethod(name).invoke(manager);
			}
		} catch (ReflectiveOperationException e) {
			NotEnoughUpdates.LOGGER.warn("Saisie de texte indisponible", e);
		}
	}

	/** Calcule hoverInv (souris au-dessus de l'inventaire) et focusInv (les entrees vont a l'inventaire, pas aux panneaux). */
	private static void updateFocus(AbstractContainerScreen<?> screen, NEUOverlay overlay, double mx, double my) {
		int width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		boolean hoverPane = mx < width * overlay.getInfoPaneOffsetFactor() || mx > width * overlay.getItemPaneOffsetFactor();
		hoverInv = mx > screen.leftPos && mx < screen.leftPos + screen.imageWidth && my > screen.topPos &&
			my < screen.topPos + screen.imageHeight;
		if (hoverPane) {
			if (!hoverInv) focusInv = false;
		} else {
			focusInv = true;
		}
	}
}
