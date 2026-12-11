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
package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.config.ConfigUtil;
import io.github.moulberry.notenoughupdates.core.config.KeybindHelper;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Verrouillage et liaison d'emplacements de l'inventaire (port de SlotLocking). */
public class SlotLocking {
	private static final SlotLocking INSTANCE = new SlotLocking();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final LockedSlot DEFAULT_LOCKED_SLOT = new LockedSlot();
	private static final Identifier LOCK = Identifier.parse("notenoughupdates:slotlocking/lock.png");
	private static final Identifier BOUND = Identifier.parse("notenoughupdates:slotlocking/bound.png");

	/** Vrai pendant l'envoi d'un echange de slot par le mod lui-meme (evite de se re-filtrer). */
	public static boolean sendingOwnClick = false;

	public static SlotLocking getInstance() {
		return INSTANCE;
	}

	public static class LockedSlot {
		public boolean locked = false;
		public int boundTo = -1;
	}

	public static class SlotLockData {
		public LockedSlot[] lockedSlots = new LockedSlot[40];
		public LockedSlot[] riftLockedSlots = new LockedSlot[40];
	}

	public static class SlotLockProfile {
		public SlotLockData[] slotLockData = new SlotLockData[1];
	}

	public static class SlotLockingConfig {
		public HashMap<String, SlotLockProfile> profileData = new HashMap<>();
	}

	private SlotLockingConfig config = new SlotLockingConfig();
	private boolean lockKeyHeld = false;
	private Slot pairingSlot = null;
	private boolean setTopHalfBarrier = false;
	private final long[] slotChanges = new long[9];

	public void loadConfig(File file) {
		config = ConfigUtil.loadConfig(SlotLockingConfig.class, file, GSON);
		if (config == null) config = new SlotLockingConfig();
	}

	public void saveConfig(File file) {
		ConfigUtil.saveConfig(config, file, GSON);
	}

	// ------------------------------------------------------------------ delai apres changement de slot

	public void changedSlot(int slotNumber) {
		int pingModifier = NotEnoughUpdates.INSTANCE.config.slotLocking.slotLockSwapDelay;
		if (pingModifier == 0 || slotNumber < 0 || slotNumber >= slotChanges.length) return;
		if (!isSlotIndexLocked(slotNumber)) return;
		long now = System.currentTimeMillis();
		for (int i = 0; i < slotChanges.length; i++) {
			if (i != slotNumber && slotChanges[i] != 0 && (slotChanges[i] + (long) pingModifier) > now) slotChanges[i] = 0;
		}
		slotChanges[slotNumber] = now;
	}

	public boolean isSwapedSlotLocked() {
		int pingModifier = NotEnoughUpdates.INSTANCE.config.slotLocking.slotLockSwapDelay;
		if (pingModifier == 0) return false;
		long now = System.currentTimeMillis();
		for (int i = 0; i < slotChanges.length; i++) {
			if (slotChanges[i] != 0 && isSlotIndexLocked(i) && (slotChanges[i] + (long) pingModifier) > now) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ donnees

	private static final Pattern WINDOW_REGEX = Pattern.compile(".+ Backpack (?:\u2726 )?\\(Slot #(\\d+)\\)");
	private static final Pattern ECHEST_WINDOW_REGEX = Pattern.compile("Ender Chest \\((\\d+)/(\\d+)\\)");

	private LockedSlot[] getDataForProfile() {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() ||
			!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotLocking) return null;

		if (NotEnoughUpdates.INSTANCE.config.slotLocking.disableInStorage) {
			if (StorageManager.getInstance().isStorageOpen) return null;
			String openChestName = Utils.getOpenChestName();
			if (openChestName.trim().equals("Storage")) return null;
			openChestName = Utils.cleanColour(openChestName);
			Matcher matcher = WINDOW_REGEX.matcher(openChestName);
			Matcher matcherEchest = ECHEST_WINDOW_REGEX.matcher(openChestName);
			if (matcher.matches() || matcherEchest.matches()) return null;
		}

		String profileName = SBInfo.getInstance().currentProfile;
		if (profileName == null) profileName = "generic";
		SlotLockProfile profile = config.profileData.computeIfAbsent(profileName, k -> new SlotLockProfile());
		if (profile.slotLockData[0] == null) profile.slotLockData[0] = new SlotLockData();
		if (!"rift".equals(SBInfo.getInstance().getLocation())) return profile.slotLockData[0].lockedSlots;
		return profile.slotLockData[0].riftLockedSlots;
	}

	private LockedSlot getLockedSlot(LockedSlot[] lockedSlots, int index) {
		if (lockedSlots == null) return DEFAULT_LOCKED_SLOT;
		LockedSlot slot = lockedSlots[index];
		return slot == null ? DEFAULT_LOCKED_SLOT : slot;
	}

	public LockedSlot getLockedSlot(Slot slot) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() ||
			!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotLocking) return null;
		if (slot == null) return null;
		var player = Minecraft.getInstance().player;
		if (player == null || slot.container != player.getInventory()) return null;
		int index = slot.getContainerSlot();
		if (index < 0 || index > 39) return null;
		return getLockedSlotIndex(index);
	}

	public LockedSlot getLockedSlotIndex(int index) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() ||
			!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotLocking) return null;
		if (index < 0 || index > 39) return null;
		LockedSlot[] lockedSlots = getDataForProfile();
		if (lockedSlots == null) return null;
		return getLockedSlot(lockedSlots, index);
	}

	public boolean isSlotLocked(Slot slot) {
		LockedSlot locked = getLockedSlot(slot);
		return locked != null &&
			(locked.locked || (NotEnoughUpdates.INSTANCE.config.slotLocking.bindingAlsoLocks && locked.boundTo != -1));
	}

	public boolean isSlotIndexLocked(int index) {
		LockedSlot locked = getLockedSlotIndex(index);
		return locked != null &&
			(locked.locked || (NotEnoughUpdates.INSTANCE.config.slotLocking.bindingAlsoLocks && locked.boundTo != -1));
	}

	public void resetSlotLocking() {
		String profileName = SBInfo.getInstance().currentProfile;
		if (profileName == null) profileName = "generic";
		SlotLockProfile slotLockProfile = config.profileData.get(profileName);
		if (slotLockProfile != null) slotLockProfile.slotLockData[0] = new SlotLockData();
	}

	// ------------------------------------------------------------------ touches

	private boolean isPlayerInventorySlot(Slot slot) {
		var player = Minecraft.getInstance().player;
		return slot != null && player != null && slot.container == player.getInventory();
	}

	/** Appele sur un appui (pressed) ou un relachement de touche dans un ecran de conteneur ; Keyboard.setEvent doit deja avoir ete appele. */
	public void keyboardInput(AbstractContainerScreen<?> container, boolean pressed, int key, boolean repeat) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() ||
			!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotLocking) return;
		int lockKey = NotEnoughUpdates.INSTANCE.config.slotLocking.slotLockKey;

		if (pressed && key == lockKey && !lockKeyHeld && !repeat) {
			Slot slot = container.hoveredSlot;
			if (slot != null && slot.getContainerSlot() != 8 && isPlayerInventorySlot(slot)) {
				int slotNum = slot.getContainerSlot();
				if (slotNum >= 0 && slotNum <= 39) {
					boolean isHotbar = slotNum < 9;
					pairingSlot = isHotbar ? null : slot;
					LockedSlot[] lockedSlots = getDataForProfile();
					if (lockedSlots != null) {
						if (lockedSlots[slotNum] == null) lockedSlots[slotNum] = new LockedSlot();
						lockedSlots[slotNum].locked = !lockedSlots[slotNum].locked;
						lockedSlots[slotNum].boundTo = -1;
						playLockSound(lockedSlots[slotNum].locked);
						if (isHotbar && lockedSlots[slotNum].locked) {
							for (int i = 9; i <= 39; i++) {
								if (lockedSlots[i] != null && lockedSlots[i].boundTo == slotNum) lockedSlots[i].boundTo = -1;
							}
						}
					}
				}
			}
		}
		if (key == lockKey) lockKeyHeld = pressed;
		if (!lockKeyHeld) pairingSlot = null;
	}

	/** Equivalent de MouseInputEvent.Pre : lie le slot d'appariement au slot de hotbar survole (appele a chaque image). */
	public void frameUpdate(AbstractContainerScreen<?> container) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() ||
			!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotLocking) return;
		if (!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotBinding || !lockKeyHeld || pairingSlot == null) return;
		Slot slot = container.hoveredSlot;
		int pairingNum = pairingSlot.getContainerSlot();
		if (slot != null && slot.getContainerSlot() != 8 && isPlayerInventorySlot(slot)) {
			int slotNum = slot.getContainerSlot();
			if (slotNum >= 0 && slotNum <= 39) {
				boolean isHotbar = slotNum < 9;
				if (isHotbar && slotNum != pairingNum) {
					LockedSlot[] lockedSlots = getDataForProfile();
					if (lockedSlots != null) {
						if (lockedSlots[slotNum] == null) lockedSlots[slotNum] = new LockedSlot();
						if (!lockedSlots[slotNum].locked) {
							if (lockedSlots[pairingNum] == null) lockedSlots[pairingNum] = new LockedSlot();
							lockedSlots[pairingNum].boundTo = slotNum;
							lockedSlots[pairingNum].locked = false;
							lockedSlots[slotNum].boundTo = pairingNum;
						}
					}
				}
			}
		} else {
			LockedSlot[] lockedSlots = getDataForProfile();
			if (lockedSlots != null && lockedSlots[pairingNum] != null) {
				if (lockedSlots[pairingNum].boundTo >= 0) lockedSlots[lockedSlots[pairingNum].boundTo] = null;
				lockedSlots[pairingNum] = null;
			}
		}
	}

	public void toggleLock(int lockIndex) {
		if (lockIndex == 8) return;
		LockedSlot[] lockedSlots = getDataForProfile();
		if (lockedSlots != null && lockIndex >= 0 && lockIndex < lockedSlots.length) {
			if (lockedSlots[lockIndex] == null) lockedSlots[lockIndex] = new LockedSlot();
			lockedSlots[lockIndex].locked = !lockedSlots[lockIndex].locked;
			lockedSlots[lockIndex].boundTo = -1;
			playLockSound(lockedSlots[lockIndex].locked);
			if (lockIndex < 9 && lockedSlots[lockIndex].locked) {
				for (int i = 9; i <= 39; i++) {
					if (lockedSlots[i] != null && lockedSlots[i].boundTo == lockIndex) lockedSlots[i].boundTo = -1;
				}
			}
		}
	}

	private void playLockSound(boolean locked) {
		if (!NotEnoughUpdates.INSTANCE.config.slotLocking.slotLockSound) return;
		float vol = NotEnoughUpdates.INSTANCE.config.slotLocking.slotLockSoundVol / 100f;
		if (vol <= 0) return;
		if (vol > 1) vol = 1;
		Minecraft.getInstance().getSoundManager().play(
			SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, locked ? 0.943f : 0.1f, vol));
	}

	// ------------------------------------------------------------------ clics (appele depuis le mixin de handleContainerInput)

	/** Retourne vrai si le clic doit etre annule. */
	public boolean onContainerInput(int containerId, int slotNum, int buttonNum, ContainerInput input) {
		if (sendingOwnClick) return false;
		var mc = Minecraft.getInstance();
		var player = mc.player;
		if (player == null || player.containerMenu == null || player.containerMenu.containerId != containerId) return false;
		var menu = player.containerMenu;
		if (slotNum < 0 || slotNum >= menu.slots.size()) return false;
		Slot slot = menu.slots.get(slotNum);
		LockedSlot locked = getLockedSlot(slot);
		if (locked == null) return false;

		if (locked.locked || (input == ContainerInput.SWAP && isSlotIndexLocked(buttonNum))) return true;

		var cfg = NotEnoughUpdates.INSTANCE.config.slotLocking;
		if (cfg.enableSlotBinding && input == ContainerInput.QUICK_MOVE && locked.boundTo != -1) {
			Slot boundSlot = null;
			for (Slot s : menu.slots) {
				if (s.container == player.getInventory() && s.getContainerSlot() == locked.boundTo) {
					boundSlot = s;
					break;
				}
			}
			if (boundSlot == null) return false;
			LockedSlot boundLocked = getLockedSlot(boundSlot);
			if (boundLocked == null) return false;

			int from, to;
			int id = slot.getContainerSlot();
			if (id >= 9 && 0 <= locked.boundTo && locked.boundTo < 8 && !boundLocked.locked) {
				from = slotNum;
				to = locked.boundTo;
				if (boundLocked == DEFAULT_LOCKED_SLOT) {
					LockedSlot[] lockedSlots = getDataForProfile();
					lockedSlots[locked.boundTo] = new LockedSlot();
					lockedSlots[locked.boundTo].boundTo = id;
				} else {
					boundLocked.boundTo = id;
				}
			} else if (0 <= id && id < 8 && locked.boundTo >= 9 && locked.boundTo <= 39) {
				if (boundLocked.locked || boundLocked.boundTo != id) {
					locked.boundTo = -1;
					return false;
				}
				from = boundSlot.index;
				to = id;
			} else {
				return false;
			}
			try {
				sendingOwnClick = true;
				mc.gameMode.handleContainerInput(containerId, from, to, ContainerInput.SWAP, player);
			} finally {
				sendingOwnClick = false;
			}
			return true;
		} else if (cfg.enableSlotBinding && locked.boundTo != -1 && cfg.bindingAlsoLocks) {
			return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ rendu

	/** Dessine les cadenas, liaisons et fleche d'apparaige ; a appeler apres le rendu de l'ecran, avec Utils.beginFrame(g) deja fait. */
	public void render(AbstractContainerScreen<?> container, int mouseX, int mouseY) {
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard() ||
			!NotEnoughUpdates.INSTANCE.config.slotLocking.enableSlotLocking) return;
		GuiGraphicsExtractor g = Utils.graphics();
		if (g == null) return;
		frameUpdate(container);

		g.nextStratum();
		int left = container.leftPos;
		int top = container.topPos;
		var cfg = NotEnoughUpdates.INSTANCE.config.slotLocking;

		// Fleche d'apparaige
		setTopHalfBarrier = false;
		if (cfg.enableSlotBinding && pairingSlot != null && lockKeyHeld) {
			LockedSlot[] lockedSlots = getDataForProfile();
			LockedSlot lockedSlot = getLockedSlot(lockedSlots, pairingSlot.getContainerSlot());
			if (!(lockedSlot.boundTo >= 0 && lockedSlot.boundTo < 8)) {
				int x1 = left + pairingSlot.x + 8;
				int y1 = top + pairingSlot.y + 8;
				if (!(mouseX > x1 - 8 && mouseX < x1 + 8 && mouseY > y1 - 8 && mouseY < y1 + 8)) {
					drawLinkArrow(x1, y1, mouseX, mouseY);
					setTopHalfBarrier = true;
				}
			}
		}

		for (Slot slot : container.getMenu().slots) {
			if (!isPlayerInventorySlot(slot)) continue;
			drawSlot(container, slot, mouseX, mouseY);
		}

		// Barrieres sur les slots non liables
		if (setTopHalfBarrier) {
			for (Slot slot : container.getMenu().slots) {
				if (!isPlayerInventorySlot(slot)) continue;
				if (shouldShowBarrier(slot.getContainerSlot(), slot.index)) {
					int sx = left + slot.x;
					int sy = top + slot.y;
					g.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
					g.item(new ItemStack(Items.BARRIER), sx, sy);
				}
			}
			Slot focused = container.hoveredSlot;
			if (focused != null && isPlayerInventorySlot(focused) && shouldShowBarrier(focused.getContainerSlot(), focused.index)) {
				g.nextStratum();
				Utils.drawHoveringText(Arrays.asList(
					"\u00a7cYou cannot bind slots to anything except the hotbar.",
					"\u00a7cBinding to a normal inventory slot would require cheats.",
					"\u00a7cAnd you are not a cheater, are you?",
					"\u00a7cWe certainly hope you are not."
				), mouseX, mouseY);
			}
		}
	}

	private boolean shouldShowBarrier(int inventoryIndex, int menuIndex) {
		if (inventoryIndex < 9) return false;
		if (pairingSlot != null && (menuIndex == pairingSlot.index
			|| isArmourSlot(inventoryIndex, pairingSlot.getContainerSlot()))) return false;
		return setTopHalfBarrier;
	}

	private boolean isArmourSlot(int eventSlotNumber, int pairingSlotNumber) {
		return (eventSlotNumber == 39 && pairingSlotNumber == 5) || (eventSlotNumber == 38 && pairingSlotNumber == 6)
			|| (eventSlotNumber == 37 && pairingSlotNumber == 7) || (eventSlotNumber == 36 && pairingSlotNumber == 8);
	}

	private void drawSlot(AbstractContainerScreen<?> container, Slot slot, int mouseX, int mouseY) {
		GuiGraphicsExtractor g = Utils.graphics();
		LockedSlot locked = getLockedSlot(slot);
		if (locked == null) return;
		var cfg = NotEnoughUpdates.INSTANCE.config.slotLocking;
		int left = container.leftPos;
		int top = container.topPos;
		int sx = left + slot.x;
		int sy = top + slot.y;
		boolean hovered = container.hoveredSlot == slot;
		var player = Minecraft.getInstance().player;

		if (locked.locked) {
			Utils.bindTexture(LOCK);
			Utils.color(1, 1, 1, 0.5f);
			Utils.drawTexturedRect(sx, sy, 16, 16, 0);
			Utils.color(1, 1, 1, 1);
			if (hovered) g.fill(sx, sy, sx + 16, sy + 16, 0x80ff8080);
		} else if (cfg.enableSlotBinding && locked.boundTo >= 0 && locked.boundTo <= 39) {
			Slot boundSlot = null;
			for (Slot s : container.getMenu().slots) {
				if (s.container == player.getInventory() && s.getContainerSlot() == locked.boundTo) {
					boundSlot = s;
					break;
				}
			}
			if (boundSlot == null) return;
			if (hovered || slot.getContainerSlot() >= 9) {
				Utils.bindTexture(BOUND);
				Utils.color(1, 1, 1, 0.7f);
				Utils.drawTexturedRect(sx, sy, 16, 16, 0);
				Utils.color(1, 1, 1, 1);
				if (!slot.getItem().isEmpty()) g.itemDecorations(Minecraft.getInstance().font, slot.getItem(), sx, sy);
			} else if (pairingSlot != null && lockKeyHeld && slot.getContainerSlot() < 8) {
				int x1 = left + pairingSlot.x;
				int y1 = top + pairingSlot.y;
				if (mouseX <= x1 || mouseX >= x1 + 16 || mouseY <= y1 || mouseY >= y1 + 16) {
					g.fill(sx, sy, sx + 16, sy + 16, 0x80ffffff);
				}
			}
			if (hovered) {
				LockedSlot boundLocked = getLockedSlot(boundSlot);
				if (boundLocked == null || boundLocked.locked ||
					(boundSlot.getContainerSlot() >= 9 && boundLocked.boundTo != slot.getContainerSlot())) {
					locked.boundTo = -1;
					return;
				}
				int bx = left + boundSlot.x;
				int by = top + boundSlot.y;
				Utils.bindTexture(BOUND);
				Utils.color(1, 1, 1, 0.7f);
				Utils.drawTexturedRect(bx, by, 16, 16, 0);
				Utils.color(1, 1, 1, 1);
				if (!boundSlot.getItem().isEmpty()) {
					g.itemDecorations(Minecraft.getInstance().font, boundSlot.getItem(), bx, by);
				}
				int maxIter = 100;
				float x1 = sx + 8, y1 = sy + 8, x2 = bx + 8, y2 = by + 8;
				float dx = x2 - x1, dy = y2 - y1;
				float len = (float) Math.sqrt(dx * dx + dy * dy);
				if (len == 0) return;
				dx /= len;
				dy /= len;
				while (x1 > sx && x1 < sx + 16 && y1 > sy && y1 < sy + 16) {
					if (maxIter-- < 50) break;
					x1 += dx;
					y1 += dy;
				}
				while (x2 > bx && x2 < bx + 16 && y2 > by && y2 < by + 16) {
					if (maxIter-- < 0) break;
					x2 -= dx;
					y2 -= dy;
				}
				drawLinkArrow((int) x1, (int) y1, (int) x2, (int) y2);
			}
		} else if (cfg.enableSlotBinding && slot.getContainerSlot() < 8 && pairingSlot != null && lockKeyHeld) {
			int x1 = left + pairingSlot.x;
			int y1 = top + pairingSlot.y;
			if (mouseX <= x1 || mouseX >= x1 + 16 || mouseY <= y1 || mouseY >= y1 + 16) {
				g.fill(sx, sy, sx + 16, sy + 16, 0x80ffffff);
			}
		}
	}

	private void drawLinkArrow(int x1, int y1, int x2, int y2) {
		float dx = x2 - x1, dy = y2 - y1;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len == 0) return;
		dx /= len;
		dy /= len;
		float sideX = dy, sideY = -dx;
		int lines = 6;
		for (int i = 0; i < lines; i++) {
			float ox = -sideX + sideX * i / lines;
			float oy = -sideY + sideY * i / lines;
			Utils.drawLine(x1 + ox, y1 + oy, x2 + ox, y2 + oy, 1, 0xFF33eedd);
		}
	}
}
