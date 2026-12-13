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

package io.github.moulberry.notenoughupdates.miscgui;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.core.config.KeybindHelper;
import io.github.moulberry.notenoughupdates.miscfeatures.StorageManager;
import io.github.moulberry.notenoughupdates.options.separatesections.StorageGUI;
import io.github.moulberry.notenoughupdates.util.GuiScale;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.neu.unofficial.util.LegacyText;

/** La « 10e case » de la barre : un acces rapide aux sacs a dos et a l'Ender Chest, comme dans NEU 1.8.9. */
public class InventoryStorageSelector {
	private static final InventoryStorageSelector INSTANCE = new InventoryStorageSelector();
	private static final Identifier ICONS = Identifier.parse("notenoughupdates:storage_gui/hotbar_icons.png");
	private static final Identifier PANE_CTM = Identifier.parse("notenoughupdates:storage_gui/storage_gui_pane_ctm.png");

	private boolean isOverridingSlot = false;
	private boolean hotkeyDown, leftDown, rightDown, openDown;

	public static InventoryStorageSelector getInstance() {
		return INSTANCE;
	}

	public static void init() {
		// au debut du tick, avant que le jeu ne traite les clics
		ClientTickEvents.START_CLIENT_TICK.register(mc -> INSTANCE.tick(mc));
	}

	private static StorageGUI config() {
		return NotEnoughUpdates.INSTANCE.config.storageGUI;
	}

	private static boolean enabled() {
		var neu = NotEnoughUpdates.INSTANCE;
		return neu.config != null && neu.hasSkyblockScoreboard() && config().showInvBackpack;
	}

	public boolean isSlotSelected() {
		var mc = Minecraft.getInstance();
		if (!enabled() || mc.player == null) {
			isOverridingSlot = false;
			return false;
		}
		if (mc.gui.screen() != null) return false;
		if (mc.player.getInventory().getSelectedSlot() != 0) isOverridingSlot = false;
		return isOverridingSlot;
	}

	private void tick(Minecraft mc) {
		if (!enabled() || mc.player == null) {
			isOverridingSlot = false;
			return;
		}
		var config = config();
		boolean hotkey = down(config.backpackHotkey);
		boolean left = down(config.arrowLeftKey);
		boolean right = down(config.arrowRightKey);
		boolean open = down(config.arrowDownKey);

		if (mc.gui.screen() == null) {
			if (hotkey && !hotkeyDown) {
				mc.player.getInventory().setSelectedSlot(0);
				isOverridingSlot = true;
			}
			if (config.arrowKeyBackpacks) {
				if (left && !leftDown) moveSelection(-1);
				else if (right && !rightDown) moveSelection(1);
				else if (open && !openDown) sendToPage();
			}
			if (isSlotSelected()) {
				// la case 1 de la barre fait quitter le sac
				if (consume(mc.options.keyHotbarSlots[0])) isOverridingSlot = false;
			}
			if (isSlotSelected()) {
				// un clic ouvre le sac, et rien ne doit agir sur l'objet de la case 1 cachee dessous
				boolean clicked = consume(mc.options.keyAttack) | consume(mc.options.keyUse);
				consume(mc.options.keyDrop);
				consume(mc.options.keySwapOffhand);
				if (clicked) sendToPage();
			}
		}

		hotkeyDown = hotkey;
		leftDown = left;
		rightDown = right;
		openDown = open;
	}

	private static boolean down(int key) {
		return key > 0 && Keyboard.physicallyDown(key);
	}

	private static boolean consume(KeyMapping key) {
		boolean clicked = false;
		while (key.consumeClick()) clicked = true;
		if (clicked || key.isDown()) key.setDown(false);
		return clicked;
	}

	private void moveSelection(int offset) {
		config().selectedIndex += offset;
		clampSelection();
	}

	private static void clampSelection() {
		var config = config();
		int max = StorageManager.getInstance().storageConfig.displayToStorageIdMap.size() - 1;
		if (config.selectedIndex > max) config.selectedIndex = max;
		if (config.selectedIndex < 0) config.selectedIndex = 0;
	}

	private void sendToPage() {
		int displayId = config().selectedIndex;
		var map = StorageManager.getInstance().storageConfig.displayToStorageIdMap;
		if (!map.containsKey(displayId)) return;
		if (getPage(displayId) == null) {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/storage");
		} else {
			StorageManager.getInstance().sendToPage(map.get(displayId));
		}
	}

	/** Molette : @return la case de la barre a selectionner a la place de {@code result}. */
	public int onScroll(int current, int result) {
		if (!enabled() || Minecraft.getInstance().gui.screen() != null || current == result) return result;
		var config = config();
		int direction = result == (current + 1) % 9 ? -1 : 1;

		if (isOverridingSlot && KeybindHelper.isKeyDown(config.backpackScrollKey)) {
			config.selectedIndex -= direction;
			clampSelection();
			return 0;
		}

		boolean allowScroll = config.scrollToBackpack2 == 0
			? KeybindHelper.isKeyDown(config.backpackScrollKey)
			: config.scrollToBackpack2 == 1;

		if (allowScroll && result == 0 && direction == -1 && !isOverridingSlot) {
			isOverridingSlot = true;
			return 0;
		} else if (result == 1 && direction == -1 && isOverridingSlot) {
			isOverridingSlot = false;
			return 0;
		} else if (allowScroll && result == 8 && direction == 1 && !isOverridingSlot) {
			isOverridingSlot = true;
			return 0;
		}
		return result;
	}

	private StorageManager.StoragePage getPage(int displayId) {
		var map = StorageManager.getInstance().storageConfig.displayToStorageIdMap;
		if (!map.containsKey(displayId)) return null;
		return StorageManager.getInstance().getPage(map.get(displayId), false);
	}

	public ItemStack getHeldItemOverride() {
		var page = getPage(config().selectedIndex);
		if (page == null) return new ItemStack(Items.CHEST);
		ItemStack stack = page.backpackDisplayStack;
		if (stack == null || stack.isEmpty() ||
			BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("stained_glass_pane")) {
			return new ItemStack(Items.ENDER_CHEST);
		}
		return stack;
	}

	public ItemStack getNamedHeldItemOverride() {
		var page = getPage(config().selectedIndex);
		return page != null && page.backpackDisplayStack != null ? page.backpackDisplayStack : new ItemStack(Items.CHEST);
	}

	/** A appeler depuis le HUD, apres Utils.beginFrame. */
	public void render() {
		var mc = Minecraft.getInstance();
		if (!enabled() || mc.player == null || mc.gui.screen() != null) return;
		clampSelection();
		var config = config();

		GuiScale screen = Utils.peekGuiScale();
		int width = screen.getScaledWidth();
		int height = screen.getScaledHeight();
		int centerX = width / 2;

		int offset = 91 + 10 + 12;
		if (config.backpackHotbarSide == 1) offset = -offset;

		ItemStack held = getHeldItemOverride();
		int left = centerX - offset - 12;
		int top = height - 22;

		if (config.showInvBackpackPreview && isSlotSelected()) {
			var page = getPage(config.selectedIndex);
			if (page != null && page.rows > 0) {
				renderPreview(page, held, centerX, height);
			} else if (page == null) {
				Utils.drawStringCentered("Run /storage to enable this feature!", centerX, height - 80, true, 0xffff0000);
			} else {
				Utils.drawStringCentered("Right-click to load items", centerX, height - 80, true, 0xffff0000);
			}
		}

		Utils.color(1, 1, 1, 1);
		Utils.bindTexture(ICONS);
		Utils.drawTexturedRect(left + 1, top, 22, 22, 0, 22 / 64f, 0, 22 / 64f);
		if (isSlotSelected()) {
			Utils.drawTexturedRect(left, top - 1, 24, 22, 0, 24 / 64f, 22 / 64f, 44 / 64f);
		}

		int number = 1;
		var map = StorageManager.getInstance().storageConfig.displayToStorageIdMap;
		if (map.containsKey(config.selectedIndex)) {
			int storageId = map.get(config.selectedIndex);
			number = storageId < 9 ? storageId + 1 : storageId - 8;
		}
		Utils.drawItemStackWithText(held, left + 4, top + 3, "" + number, false);
	}

	/** Le contenu du sac selectionne, au-dessus de la barre, avec le meme dessin des vitres que l'overlay. */
	private void renderPreview(StorageManager.StoragePage page, ItemStack held, int centerX, int height) {
		var config = config();
		int rows = page.rows;
		int startX = centerX - 172 / 2;
		int startY = height - 80 - (10 + 18 * rows);

		Utils.color(1, 1, 1, config.backpackOpacity / 100f);
		Utils.bindTexture(StorageOverlay.STORAGE_PREVIEW_TEXTURES[config.displayStyle]);
		Utils.drawTexturedRect(startX, startY, 176, 7, 0, 1, 0, 7 / 32f);
		for (int i = 0; i < rows; i++) {
			Utils.drawTexturedRect(startX, startY + 7 + 18 * i, 176, 18, 0, 1, 7 / 32f, 25 / 32f);
		}
		Utils.drawTexturedRect(startX, startY + 7 + 18 * rows, 176, 7, 0, 1, 25 / 32f, 1);
		Utils.color(1, 1, 1, 1);

		int[] isPaneCache = new int[rows * 9];
		int[] ctmIndexCache = new int[rows * 9];

		for (int i = 0; i < rows * 9; i++) {
			ItemStack stack = page.items[i];
			if (stack == null || stack.isEmpty()) continue;
			int itemX = startX + 8 + 18 * (i % 9);
			int itemY = startY + 8 + 18 * (i / 9);

			int paneType = StorageOverlay.getPaneType(stack, i, isPaneCache);
			if (paneType > 0) {
				int ctmIndex = StorageOverlay.getCTMIndex(page, i, isPaneCache, ctmIndexCache);
				int startCtmX = (ctmIndex % 12) * 19;
				int startCtmY = (ctmIndex / 12) * 19;
				ctmIndexCache[i] = ctmIndex;
				if (paneType != 17) {
					tint(StorageOverlay.getRGBFromPane(paneType - 1));
					Utils.bindTexture(PANE_CTM);
					Utils.drawTexturedRect(itemX - 1, itemY - 1, 18, 18,
						startCtmX / 227f, (startCtmX + 18) / 227f, startCtmY / 75f, (startCtmY + 18) / 75f);
					Utils.color(1, 1, 1, 1);
					Utils.graphics().itemDecorations(Minecraft.getInstance().font, stack, itemX, itemY);
				}
				page.shouldDarkenIfNotSelected[i] = false;
				continue;
			}

			renderPaneLinks(page, i, itemX, itemY, isPaneCache, ctmIndexCache);
			Utils.drawItemStack(stack, itemX, itemY);
		}

		String title = page.customTitle != null && !page.customTitle.isEmpty()
			? page.customTitle
			: LegacyText.toLegacy(getNamedHeldItemOverride().getHoverName());
		Utils.drawItemStack(held, centerX - 8, startY - 8);
		Utils.drawStringCentered(title, centerX, height - 76, true, 0xffff0000);

		int key = config.backpackScrollKey;
		if (KeybindHelper.isKeyValid(key) && !KeybindHelper.isKeyDown(key)) {
			Utils.drawStringCentered("[" + KeybindHelper.getKeyName(key) + "] Scroll Backpacks", centerX, startY - 10,
				true, 0xff32CD32);
		}
	}

	/** Les raccords entre une case vide ou remplie et les vitres voisines. */
	private void renderPaneLinks(StorageManager.StoragePage page, int i, int itemX, int itemY, int[] isPaneCache,
		int[] ctmIndexCache) {
		int upIndex = i - 9;
		int leftIndex = i % 9 > 0 ? i - 1 : -1;
		int rightIndex = i % 9 < 8 ? i + 1 : -1;
		int downIndex = i + 9;
		int[] neighbours = {rightIndex, downIndex, leftIndex, upIndex};

		for (int j = 0; j < 4; j++) {
			int index = neighbours[j];
			if (index < 0 || index >= isPaneCache.length) continue;
			int type = StorageOverlay.getPaneType(page.items[index], index, isPaneCache);
			if (type <= 0) continue;
			int ctmIndex = StorageOverlay.getCTMIndex(page, index, isPaneCache, ctmIndexCache);
			if (ctmIndex < 0) continue;

			boolean horizontal = ctmIndex == 1 || ctmIndex == 2 || ctmIndex == 3;
			boolean vertical = ctmIndex == 12 || ctmIndex == 24 || ctmIndex == 36;
			boolean connect;
			if ((i % 9 == 0 && index % 9 == 0) || (i % 9 == 8 && index % 9 == 8)) {
				connect = horizontal || vertical;
			} else if (index == leftIndex || index == rightIndex) {
				connect = horizontal;
			} else {
				connect = vertical;
			}
			if (!connect) continue;

			tint(StorageOverlay.getRGBFromPane(type - 1));
			Utils.bindTexture(PANE_CTM);
			var pose = Utils.graphics().pose();
			pose.pushMatrix();
			pose.translate(itemX - 1 + 9, itemY - 1 + 9);
			pose.rotate((float) Math.toRadians(j * 90));
			// le raccord est symetrique autour du centre : un miroir vertical remplace les UV inverses
			if (index == leftIndex || index == downIndex) pose.scale(1, -1);
			Utils.drawTexturedRect(0, -9, 8, 18, 209 / 227f, 217 / 227f, 57 / 75f, 1);
			Utils.drawTexturedRect(8, -9, 10, 18, 217 / 227f, 1, 57 / 75f, 1);
			pose.popMatrix();
			Utils.color(1, 1, 1, 1);
		}
	}

	private static void tint(int argb) {
		Utils.color((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f);
	}
}
