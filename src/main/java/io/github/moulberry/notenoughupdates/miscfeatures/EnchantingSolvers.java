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

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Port des solveurs de la table d'experimentation (Chronomatron, Ultrasequencer, Superpairs).
 * Port 26.x : au lieu de remplacer les objets des emplacements, on redessine par-dessus apres le rendu de l'ecran
 * (voir NeuOverlayEvents), et les clics sont reecrits en clic du milieu depuis SlotLockingMixin.
 */
public class EnchantingSolvers {
	public static SolverType currentSolver = SolverType.NONE;

	public enum SolverType {NONE, CHRONOMATRON, ULTRASEQUENCER, SUPERPAIRS}

	private static final String[] COLOURS = {
		"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
		"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
	};

	// Chronomatron
	private static boolean addToChronomatron = false;
	private static boolean chronomatronStartSeq = false;
	private static final List<String> chronomatronOrder = new ArrayList<>();
	private static int chronomatronReplayIndex = 0;
	private static int lastChronomatronSize = 0;
	private static long millisLastClick = 0;

	// Ultrasequencer
	private static class UltrasequencerItem {
		ItemStack stack;
		int containerIndex;

		UltrasequencerItem(ItemStack stack, int containerIndex) {
			this.stack = stack;
			this.containerIndex = containerIndex;
		}
	}

	private static final Map<Integer, UltrasequencerItem> ultraSequencerOrder = new HashMap<>();
	private static int ultrasequencerReplayIndex = 0;

	// Superpairs
	private static final Map<Integer, ItemStack> superpairStacks = new HashMap<>();
	private static int lastSlotClicked = -1;
	private static final HashSet<Integer> successfulMatches = new HashSet<>();
	private static final HashSet<Integer> possibleMatches = new HashSet<>();
	private static final HashSet<Integer> powerupMatches = new HashSet<>();

	private static boolean redispatching = false;
	private static Object lastScreen = null;

	// ------------------------------------------------------------------ helpers

	private static String path(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
	}

	private static boolean isGlass(ItemStack s) {
		return !s.isEmpty() && path(s).endsWith("_stained_glass");
	}

	private static boolean isClay(ItemStack s) {
		String p = path(s);
		return !s.isEmpty() && (p.endsWith("_terracotta") && !p.endsWith("glazed_terracotta") || p.equals("terracotta"));
	}

	private static boolean isPane(ItemStack s) {
		return !s.isEmpty() && path(s).endsWith("_stained_glass_pane");
	}

	private static boolean isBlackPane(ItemStack s) {
		return !s.isEmpty() && path(s).equals("black_stained_glass_pane");
	}

	private static boolean isDye(ItemStack s) {
		return !s.isEmpty() && path(s).endsWith("_dye");
	}

	private static String colourOf(ItemStack s) {
		String p = path(s);
		for (String suffix : new String[]{"_stained_glass_pane", "_stained_glass", "_terracotta"}) {
			if (p.endsWith(suffix)) return p.substring(0, p.length() - suffix.length());
		}
		return "white";
	}

	private static ItemStack item(String id) {
		Item it = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id));
		return it == null ? ItemStack.EMPTY : new ItemStack(it);
	}

	private static ItemStack withGlint(ItemStack s, boolean glint) {
		s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
		return s;
	}

	private static String name(ItemStack s) {
		return s.getHoverName().getString();
	}

	private static Container lowerContainer() {
		var mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof ContainerScreen cs) return cs.getMenu().getContainer();
		return null;
	}

	private static boolean enabled() {
		return NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enableEnchantingSolvers
			&& NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard();
	}

	// ------------------------------------------------------------------ ouverture / tick

	/** Appele a l'initialisation d'un ecran de conteneur. */
	public static void onGuiOpen(Object screen) {
		if (screen == lastScreen) return;
		lastScreen = screen;
		chronomatronOrder.clear();
		currentSolver = SolverType.NONE;
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;

		String name = Utils.getOpenChestName();
		if (name == null || name.contains("Stakes")) return;
		if (name.startsWith("Chronomatron")) currentSolver = SolverType.CHRONOMATRON;
		else if (name.startsWith("Ultrasequencer")) currentSolver = SolverType.ULTRASEQUENCER;
		else if (name.startsWith("Superpairs")) currentSolver = SolverType.SUPERPAIRS;
	}

	public static void tick() {
		if (!(Minecraft.getInstance().gui.screen() instanceof ContainerScreen)) {
			currentSolver = SolverType.NONE;
			lastScreen = null;
			return;
		}
		processInventoryContents();
	}

	public static boolean disableButtons() {
		return currentSolver != SolverType.NONE && NotEnoughUpdates.INSTANCE.config.enchantingSolvers.hideButtons;
	}

	/** Vrai si les infobulles doivent etre masquees pour cet objet. */
	public static boolean hideTooltip(ItemStack stack) {
		if (!NotEnoughUpdates.INSTANCE.config.enchantingSolvers.hideTooltips) return false;
		if (currentSolver != SolverType.CHRONOMATRON && currentSolver != SolverType.ULTRASEQUENCER) return false;
		String internal = NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(stack);
		return internal == null;
	}

	// ------------------------------------------------------------------ rendu

	/** Redessine les emplacements modifies par-dessus l'ecran (apres le rendu normal). */
	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		if (currentSolver == SolverType.NONE || !enabled()) return;
		if (!(screen instanceof ContainerScreen cs)) return;
		Container lower = cs.getMenu().getContainer();
		int size = lower.getContainerSize();
		ItemStack timer = lower.getItem(size - 5);
		if (timer.isEmpty()) return;
		boolean clock = timer.is(Items.CLOCK);
		var cfg = NotEnoughUpdates.INSTANCE.config.enchantingSolvers;
		var font = Minecraft.getInstance().font;

		for (int i = 0; i < size && i < cs.getMenu().slots.size(); i++) {
			Slot slot = cs.getMenu().getSlot(i);
			if (slot.container != lower) continue;
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) continue;
			int x = screen.leftPos + slot.x;
			int y = screen.topPos + slot.y;

			ItemStack replacement = null;

			if (currentSolver == SolverType.CHRONOMATRON) {
				if (clock && addToChronomatron && chronomatronOrder.size() >= lastChronomatronSize + 1
					&& chronomatronReplayIndex < chronomatronOrder.size() && (isGlass(stack) || isClay(stack))) {
					String current = chronomatronOrder.get(chronomatronReplayIndex);
					String dn = name(stack);
					long now = System.currentTimeMillis();
					boolean lastSame = chronomatronReplayIndex > 0 && current.equals(chronomatronOrder.get(chronomatronReplayIndex - 1));
					String col = colourOf(stack);
					if (current.equals(dn)) {
						if (!lastSame || now - millisLastClick > 300) {
							replacement = withGlint(item(col + "_terracotta"), true);
						} else {
							replacement = item(col + "_stained_glass");
						}
					} else {
						boolean next = chronomatronReplayIndex + 1 < chronomatronOrder.size() && cfg.showNextClick
							&& chronomatronOrder.get(chronomatronReplayIndex + 1).equals(dn);
						replacement = item(next ? col + "_stained_glass" : "gray_stained_glass");
					}
				}
			} else if (currentSolver == SolverType.ULTRASEQUENCER) {
				if (clock && isPane(stack) && !isBlackPane(stack)) {
					UltrasequencerItem found = null;
					int foundIndex = -1;
					for (Map.Entry<Integer, UltrasequencerItem> e : ultraSequencerOrder.entrySet()) {
						if (e.getValue().containerIndex == i) {
							found = e.getValue();
							foundIndex = e.getKey();
							break;
						}
					}
					if (found == null) {
						replacement = item("black_stained_glass_pane");
					} else {
						int meta = 0;
						if (foundIndex == ultrasequencerReplayIndex) meta = cfg.seqNext;
						else if (foundIndex == ultrasequencerReplayIndex + 1) meta = cfg.seqUpcoming;
						ItemStack base = found.stack.copy();
						withGlint(base, foundIndex == ultrasequencerReplayIndex);
						g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
						g.item(base, x, y);
						if (meta > 0 && meta <= 16) g.item(item(COLOURS[meta - 1] + "_stained_glass_pane"), x, y);
						if (cfg.seqNumbers && foundIndex >= ultrasequencerReplayIndex) {
							String num = String.valueOf(foundIndex + 1);
							g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
							g.text(font, num, x + 8 - font.width(num) / 2, y + 4, 0xFFC0C0C0, true);
						}
						continue;
					}
				}
			} else if (currentSolver == SolverType.SUPERPAIRS) {
				int meta = 0;
				if (isGlass(stack) && superpairStacks.containsKey(i)) {
					meta = possibleMatches.contains(i) ? cfg.supPossible : cfg.supUnmatched;
				} else if (powerupMatches.contains(i)) {
					meta = cfg.supPower;
				} else if (successfulMatches.contains(i)) {
					meta = cfg.supMatched;
				}
				if (isGlass(stack) && superpairStacks.containsKey(i)) {
					g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
					g.item(superpairStacks.get(i), x, y);
				}
				if (meta > 0 && meta <= 16) g.item(item(COLOURS[meta - 1] + "_stained_glass_pane"), x, y);
				continue;
			}

			if (replacement != null && !replacement.isEmpty()) {
				g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
				g.item(replacement, x, y);
			}
		}
	}

	// ------------------------------------------------------------------ clics

	/**
	 * Appele depuis MultiPlayerGameMode.handleContainerInput. Retourne true pour annuler le clic d'origine
	 * (eventuellement remplace par un clic du milieu, comme usePickblockInstead de l'original).
	 */
	public static boolean onContainerInput(MultiPlayerGameMode gm, int containerId, int slotNum, int buttonNum,
		ContainerInput input, net.minecraft.world.entity.player.Player player) {
		if (redispatching || currentSolver == SolverType.NONE || !enabled()) return false;
		if (input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE) return false;
		var mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof ContainerScreen cs) || cs.getMenu().containerId != containerId) return false;
		Container lower = cs.getMenu().getContainer();
		int size = lower.getContainerSize();
		if (slotNum < 0 || slotNum >= size) return false;
		ItemStack stack = cs.getMenu().getSlot(slotNum).getItem();
		if (stack.isEmpty()) return false;
		ItemStack timer = lower.getItem(size - 5);
		var cfg = NotEnoughUpdates.INSTANCE.config.enchantingSolvers;
		boolean shift = Utils.isShiftKeyDown();

		if (currentSolver == SolverType.CHRONOMATRON) {
			if (timer.isEmpty()) return false;
			boolean clock = timer.is(Items.CLOCK);
			if (timer.is(Items.GLOWSTONE) || (clock && (!addToChronomatron || chronomatronOrder.size() < lastChronomatronSize + 1))) {
				return true;
			}
			if (clock) {
				long now = System.currentTimeMillis();
				if (now - millisLastClick < 150) return true;
				if (chronomatronReplayIndex < chronomatronOrder.size()) {
					String current = chronomatronOrder.get(chronomatronReplayIndex);
					if ((!cfg.preventMisclicks1 || current.equals(name(stack)) || shift)
						&& !isPane(stack) && slotNum != 4 && slotNum != 49) {
						chronomatronReplayIndex++;
						millisLastClick = now;
						redispatch(gm, containerId, slotNum, player);
						return true;
					}
				}
				return true;
			}
		} else if (currentSolver == SolverType.ULTRASEQUENCER) {
			if (timer.isEmpty()) return false;
			if (timer.is(Items.CLOCK)) {
				UltrasequencerItem current = ultraSequencerOrder.get(ultrasequencerReplayIndex);
				long now = System.currentTimeMillis();
				if (current == null) return true;
				if (now - millisLastClick > 150 && (!cfg.preventMisclicks1 || current.containerIndex == slotNum || shift)
					&& slotNum < 45 && slotNum > 8) {
					ultrasequencerReplayIndex++;
					millisLastClick = now;
					redispatch(gm, containerId, slotNum, player);
				}
				return true;
			}
		} else if (currentSolver == SolverType.SUPERPAIRS) {
			lastSlotClicked = slotNum;
		}
		return false;
	}

	private static void redispatch(MultiPlayerGameMode gm, int containerId, int slotNum, net.minecraft.world.entity.player.Player player) {
		redispatching = true;
		try {
			gm.handleContainerInput(containerId, slotNum, 2, ContainerInput.CLONE, player);
		} finally {
			redispatching = false;
		}
	}

	// ------------------------------------------------------------------ analyse du contenu

	private static boolean same(ItemStack a, ItemStack b) {
		return a.getItem() == b.getItem() && name(a).equals(name(b));
	}

	public static void processInventoryContents() {
		if (currentSolver == SolverType.NONE || !enabled()) return;
		Container lower = lowerContainer();
		if (lower == null) return;
		int size = lower.getContainerSize();

		if (currentSolver == SolverType.CHRONOMATRON) {
			ItemStack timer = lower.getItem(size - 5);
			if (timer.isEmpty()) return;

			String clayName = null;
			for (int index = 0; index < size; index++) {
				ItemStack stack = lower.getItem(index);
				if (isClay(stack) && stack.hasFoil()) {
					if (clayName != null && !name(stack).equals(clayName)) return;
					clayName = name(stack);
				}
			}

			boolean clock = timer.is(Items.CLOCK);
			if (timer.is(Items.GLOWSTONE) || (clock && (!addToChronomatron || chronomatronOrder.size() < lastChronomatronSize + 1))) {
				if (chronomatronStartSeq) {
					chronomatronStartSeq = false;
					addToChronomatron = false;
					lastChronomatronSize = chronomatronOrder.size();
					chronomatronOrder.clear();
				}
				if (clayName != null) {
					if (addToChronomatron) chronomatronOrder.add(clayName);
					addToChronomatron = false;
				} else {
					addToChronomatron = true;
					chronomatronReplayIndex = 0;
				}
			} else if (clock) {
				chronomatronStartSeq = true;
			}
		} else {
			chronomatronStartSeq = true;
			addToChronomatron = true;
		}

		if (currentSolver == SolverType.ULTRASEQUENCER) {
			ItemStack timer = lower.getItem(size - 5);
			if (timer.isEmpty()) return;
			if (timer.is(Items.GLOWSTONE)) ultrasequencerReplayIndex = 0;
			for (int index = 0; index < size; index++) {
				ItemStack stack = lower.getItem(index);
				if (isDye(stack)) {
					int key = stack.getCount() - 1;
					UltrasequencerItem existing = ultraSequencerOrder.get(key);
					if (existing != null) {
						existing.containerIndex = index;
						existing.stack = stack;
					} else {
						ultraSequencerOrder.put(key, new UltrasequencerItem(stack, index));
					}
				}
			}
		} else {
			ultraSequencerOrder.clear();
		}

		if (currentSolver == SolverType.SUPERPAIRS) {
			successfulMatches.clear();
			possibleMatches.clear();
			powerupMatches.clear();
			out:
			for (int index = 0; index < size; index++) {
				ItemStack stack = lower.getItem(index);
				if (stack.isEmpty()) continue;
				if (!isGlass(stack) && !isPane(stack)) {
					superpairStacks.put(index, stack);

					ItemLore lore = stack.get(DataComponents.LORE);
					if (lore != null) {
						for (var line : lore.lines()) {
							if (line.getString().toLowerCase(Locale.ROOT).contains("powerup")) {
								powerupMatches.add(index);
								continue out;
							}
						}
					}

					int numMatches = 0;
					for (int index2 = 0; index2 < size; index2++) {
						ItemStack stack2 = lower.getItem(index2);
						if (!stack2.isEmpty() && same(stack, stack2)) numMatches++;
					}
					boolean odd = (numMatches % 2) == 1;

					if ((!odd || index != lastSlotClicked) && !successfulMatches.contains(index)) {
						for (int index2 = 0; index2 < size; index2++) {
							if (index == index2) continue;
							if (odd && index2 == lastSlotClicked) continue;
							ItemStack stack2 = lower.getItem(index2);
							if (!stack2.isEmpty() && same(stack, stack2)) {
								successfulMatches.add(index);
								successfulMatches.add(index2);
							}
						}
					}
				} else if (superpairStacks.get(index) != null && !possibleMatches.contains(index)) {
					ItemStack stack1 = superpairStacks.get(index);
					for (int index2 = 0; index2 < size; index2++) {
						if (index == index2) continue;
						ItemStack stack2 = superpairStacks.get(index2);
						if (stack2 != null && same(stack1, stack2)) {
							possibleMatches.add(index);
							possibleMatches.add(index2);
						}
					}
				}
			}
		} else {
			superpairStacks.clear();
			successfulMatches.clear();
			powerupMatches.clear();
			lastSlotClicked = -1;
		}
	}
}
