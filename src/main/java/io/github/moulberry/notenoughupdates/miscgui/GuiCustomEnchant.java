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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.GlStateManager;
import io.github.moulberry.notenoughupdates.compat.Gui;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.compat.ScaledResolution;
import io.github.moulberry.notenoughupdates.core.GlScissorStack;
import io.github.moulberry.notenoughupdates.core.GuiElementTextField;
import io.github.moulberry.notenoughupdates.core.util.lerp.LerpingFloat;
import io.github.moulberry.notenoughupdates.core.util.lerp.LerpingInteger;
import io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking;
import io.github.moulberry.notenoughupdates.miscgui.util.OrbDisplay;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import org.neu.unofficial.util.LegacyText;
import org.neu.unofficial.util.PackTheme;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interface de la table d'enchantement de SkyBlock (port de GuiCustomEnchant). Chaque clic de l'utilisateur envoie un seul
 * clic (gauche) sur l'emplacement correspondant du menu du serveur.
 */
public class GuiCustomEnchant {
	private static final GuiCustomEnchant INSTANCE = new GuiCustomEnchant();
	private static final Identifier TEXTURE = Identifier.parse("notenoughupdates:custom_enchant_gui.png");
	private static final Identifier BOOK_TEXTURE = Identifier.parse("minecraft:textures/entity/enchantment/enchanting_table_book.png");

	private static final Pattern XP_COST_PATTERN = Pattern.compile("(\\d+) Exp Levels");
	private static final Pattern ENCHANT_LEVEL_PATTERN = Pattern.compile("(.*)_(.*)");
	private static final Pattern ENCHANT_NAME_PATTERN = Pattern.compile("([^IVX]*) ([IVX]*)");

	private static final int X_SIZE = 364, Y_SIZE = 215;

	private enum EnchantState { NO_ITEM, ADDING_ENCHANT, SWITCHING_DONT_UPDATE, INVALID_ITEM, HAS_ITEM }

	private final class Enchantment {
		final int slotIndex;
		final String enchantName;
		final String enchId;
		final List<String> displayLore;
		final int level;
		int xpCost = -1;
		boolean overMaxLevel = false;
		boolean conflicts = false;

		Enchantment(int slotIndex, String enchantName, String rawId, List<String> displayLore, int level,
					boolean useMaxLevelForCost, boolean checkConflicts) {
			this.slotIndex = slotIndex;
			this.enchantName = enchantName;
			this.enchId = ItemUtils.fixEnchantId(rawId, true);
			this.displayLore = displayLore;
			this.level = level;

			JsonObject constants = Constants.ENCHANTS;
			if (constants != null) {
				if (checkConflicts && constants.has("enchant_pools")) {
					for (var poolElement : constants.getAsJsonArray("enchant_pools")) {
						boolean hasThis = false, hasApplied = false;
						for (var element : poolElement.getAsJsonArray()) {
							String id = element.getAsString();
							if (rawId.equalsIgnoreCase(id)) hasThis = true;
							else if (playerEnchantIds.containsKey(id)) hasApplied = true;
						}
						if (hasThis && hasApplied) {
							conflicts = true;
							break;
						}
					}
				}
				if (level >= 1 && constants.has("enchants_xp_cost")) {
					JsonObject allCosts = constants.getAsJsonObject("enchants_xp_cost");
					JsonObject maxLevel = constants.has("max_xp_table_levels") ? constants.getAsJsonObject("max_xp_table_levels") : null;
					if (allCosts.has(enchId) && allCosts.getAsJsonArray(enchId).size() >= 1) {
						JsonArray costs = allCosts.getAsJsonArray(enchId);
						if (useMaxLevelForCost) {
							int max = maxLevel != null && maxLevel.has(enchId) ? maxLevel.get(enchId).getAsInt() : costs.size();
							xpCost = costs.get(Math.max(1, Math.min(max, costs.size())) - 1).getAsInt();
						} else if (level - 1 < costs.size()) {
							xpCost = costs.get(level - 1).getAsInt();
						} else {
							overMaxLevel = true;
						}
					}
				}
			}
			readCost();
		}

		/** Le cout affiche par le serveur (apres reduction) prime sur celui des constantes. */
		void readCost() {
			for (String line : displayLore) {
				Matcher matcher = XP_COST_PATTERN.matcher(Utils.cleanColour(line));
				if (matcher.find()) xpCost = Integer.parseInt(matcher.group(1));
			}
		}
	}

	public final OrbDisplay orbDisplay = new OrbDisplay();
	private final GuiElementTextField searchField = new GuiElementTextField("", GuiElementTextField.SCISSOR_TEXT);

	private AbstractContainerScreen<?> screen = null;
	private int guiLeft, guiTop;
	private BookModel bookModel;
	private float pageOpen, pageOpenLast, pageOpenRandom, pageOpenVelocity, bookOpen, bookOpenLast;
	private int currentPage, expectedMaxPage = 1;
	private boolean isScrollingLeft = true, isClickedScrollLeft = true, isChangingEnchLevel = false;
	private int clickedScrollOffset = -1;
	private int removingEnchantPlayerLevel = -1;
	private ItemStack enchantingItem = null;
	private boolean searchRemovedFromApplicable = false, searchRemovedFromRemovable = false;
	private final HashMap<String, Integer> playerEnchantIds = new HashMap<>();
	private final List<Enchantment> applicable = new ArrayList<>();
	private final List<Enchantment> removable = new ArrayList<>();
	private final HashMap<Integer, Enchantment> enchanterEnchLevels = new HashMap<>();
	private Enchantment enchanterCurrentEnch = null;
	private final Random random = new Random();
	private EnchantState currentState = EnchantState.NO_ITEM, lastState = EnchantState.NO_ITEM;
	private final LerpingInteger leftScroll = new LerpingInteger(0, 150);
	private final LerpingInteger rightScroll = new LerpingInteger(0, 150);
	private final LerpingFloat arrowAmount = new LerpingFloat(0, 100);
	private long cancelButtonAnimTime = 0, confirmButtonAnimTime = 0;
	private int tickCounter = 0;
	private long lastActive = 0;

	public static GuiCustomEnchant getInstance() {
		return INSTANCE;
	}

	/** Vrai si l'interface NEU doit remplacer ce menu. */
	public boolean shouldOverride(AbstractContainerScreen<?> container) {
		var neu = NotEnoughUpdates.INSTANCE;
		boolean active = container instanceof ContainerScreen && neu.config.enchantingSolvers.enableTableGUI
			&& neu.hasSkyblockScoreboard()
			&& Utils.cleanColour(container.getTitle().getString()).startsWith("Enchant Item")
			&& container.getMenu().slots.size() >= 54 + 36
			&& !container.getMenu().getSlot(50).getItem().is(Items.EXPERIENCE_BOTTLE);
		if (active) {
			// Le choix du niveau ouvre une nouvelle fenetre : l'etat (objet a enchanter...) doit la suivre, comme dans
			// l'original. On ne repart de zero que si la table n'etait plus affichee.
			long now = System.currentTimeMillis();
			if (screen != container) {
				if (now - lastActive > 500) reset();
				screen = container;
			}
			lastActive = now;
		}
		return active;
	}

	private void reset() {
		screen = null;
		currentState = lastState = EnchantState.NO_ITEM;
		enchantingItem = null;
		enchanterCurrentEnch = null;
		enchanterEnchLevels.clear();
		applicable.clear();
		removable.clear();
		playerEnchantIds.clear();
		expectedMaxPage = 1;
		currentPage = 0;
		clickedScrollOffset = -1;
		isChangingEnchLevel = false;
		leftScroll.setValue(0);
		rightScroll.setValue(0);
		searchField.setText("");
		searchField.setFocus(false);
		tickCounter = 19;
	}

	public boolean isTyping() {
		return currentState == EnchantState.HAS_ITEM && searchField.getFocus();
	}

	private ItemStack slot(int index) {
		return screen.getMenu().getSlot(index).getItem();
	}

	private static boolean isItem(ItemStack stack, String id) {
		return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(id);
	}

	private static boolean isPane(ItemStack stack) {
		return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("glass_pane");
	}

	private static List<String> rawTooltip(ItemStack stack) {
		List<String> out = new ArrayList<>();
		out.add(LegacyText.toLegacy(stack.getHoverName()));
		var lore = stack.get(DataComponents.LORE);
		if (lore != null) for (var line : lore.lines()) out.add(LegacyText.toLegacy(line));
		return out;
	}

	private static int pageNumber(ItemStack stack) {
		List<String> lines = rawTooltip(stack);
		if (lines.size() < 2) return -1;
		String digits = Utils.cleanColour(lines.get(1)).replaceAll("[^0-9]", "");
		return digits.isEmpty() || digits.length() > 4 ? -1 : Integer.parseInt(digits);
	}

	private static String idFromName(String name) {
		return name.toLowerCase(Locale.ROOT).replace(" ", "_").replace("-", "_").replaceAll("[^a-z_]", "");
	}

	private static String shorten(String name) {
		if (name.equalsIgnoreCase("Bane of Arthropods")) return "Bane of Arth.";
		if (name.equalsIgnoreCase("Projectile Protection")) return "Projectile Prot";
		if (name.equalsIgnoreCase("Blast Protection")) return "Blast Prot";
		if (name.equalsIgnoreCase("Luck of the Sea")) return "Luck of Sea";
		return name;
	}

	private static String capitalize(String id) {
		StringBuilder out = new StringBuilder();
		for (String word : id.split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1).toLowerCase(Locale.ROOT));
		}
		return out.toString();
	}

	public void tick() {
		if (screen == null) return;
		ItemStack stack = slot(23);
		ItemStack arrowStack = slot(45);
		ItemStack enchantingItemStack = slot(19);
		int lastPage = currentPage;
		lastState = currentState;

		if (arrowStack.is(Items.ARROW) && enchantingItem != null) {
			currentState = EnchantState.ADDING_ENCHANT;
		} else if (stack.isEmpty() || enchantingItemStack.isEmpty()) {
			currentState = currentState == EnchantState.SWITCHING_DONT_UPDATE || currentState == EnchantState.NO_ITEM
				? EnchantState.NO_ITEM : EnchantState.SWITCHING_DONT_UPDATE;
		} else if (isItem(stack, "red_dye")) {
			currentState = EnchantState.INVALID_ITEM;
		} else if (isItem(stack, "gray_dye")) {
			currentState = EnchantState.NO_ITEM;
		} else {
			ItemStack sanity = slot(12);
			if (sanity.isEmpty() || sanity.is(Items.ENCHANTED_BOOK)) {
				currentState = EnchantState.HAS_ITEM;
				enchantingItem = enchantingItemStack.copy();
			} else {
				currentState = EnchantState.SWITCHING_DONT_UPDATE;
			}
		}

		if (currentState == EnchantState.HAS_ITEM) {
			ItemStack pageUp = slot(17), pageDown = slot(35);
			if (!pageUp.isEmpty() && !pageDown.isEmpty()) {
				int page = -1;
				expectedMaxPage = 1;
				if (!isPane(pageDown)) {
					int next = pageNumber(pageDown);
					if (next > 0) {
						page = next - 1;
						expectedMaxPage = page + 1;
					}
				}
				if (page == -1 && !isPane(pageUp)) {
					int previous = pageNumber(pageUp);
					if (previous > 0) {
						page = previous + 1;
						expectedMaxPage = page;
					}
				}
				currentPage = page == -1 ? 1 : page;
			}
		}

		orbDisplay.physicsTickOrbs();
		if (++tickCounter >= 20) tickCounter = 0;
		boolean updateItems = tickCounter == 0;

		float arrowTarget = currentState == EnchantState.ADDING_ENCHANT ? 1 : 0;
		if (arrowAmount.getTarget() != arrowTarget) {
			arrowAmount.setTarget(arrowTarget);
			arrowAmount.resetTimer();
		}

		if (lastState != currentState || lastPage != currentPage) {
			leftScroll.setValue(0);
			rightScroll.setValue(0);
			updateItems = true;
		}

		if (updateItems && currentState != EnchantState.SWITCHING_DONT_UPDATE) updateEnchants();

		if (lastState != currentState) {
			do {
				pageOpenRandom += (float) (random.nextInt(4) - random.nextInt(4));
			} while (pageOpen <= pageOpenRandom + 1 && pageOpen >= pageOpenRandom - 1);
		}
		pageOpenLast = pageOpen;
		bookOpenLast = bookOpen;
		boolean open = currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT;
		bookOpen = Math.max(0, Math.min(1, bookOpen + (open ? 0.2f : -0.2f)));
		float turn = Math.max(-0.2f, Math.min(0.2f, (pageOpenRandom - pageOpen) * 0.4f));
		pageOpenVelocity += (turn - pageOpenVelocity) * 0.9f;
		pageOpen += pageOpenVelocity;
	}

	private void updateEnchants() {
		enchanterEnchLevels.clear();
		if (enchantingItem != null) {
			playerEnchantIds.clear();
			var extra = ItemUtils.extraAttributes(enchantingItem);
			if (extra != null) {
				var enchantments = extra.getCompoundOrEmpty("enchantments");
				for (String id : enchantments.keySet()) playerEnchantIds.put(id, enchantments.getIntOr(id, 0));
			}
		}

		if (currentState == EnchantState.ADDING_ENCHANT) {
			updateLevels();
			return;
		}

		isChangingEnchLevel = false;
		enchanterCurrentEnch = null;
		searchRemovedFromRemovable = false;
		searchRemovedFromApplicable = false;
		applicable.clear();
		removable.clear();
		if (currentState != EnchantState.HAS_ITEM) return;

		String search = searchField.getText().trim().toLowerCase(Locale.ROOT);
		for (int i = 0; i < 15; i++) {
			int slotIndex = 12 + (i % 5) + (i / 5) * 9;
			ItemStack book = slot(slotIndex);
			if (book.isEmpty() || isPane(book)) continue;
			String name = Utils.cleanColour(book.getHoverName().getString());
			String enchId = idFromName(name);
			if (enchId.isEmpty() || enchId.equals("_")) continue;
			enchId = ItemUtils.fixEnchantId(enchId, true);
			if (!search.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(search)) {
				if (playerEnchantIds.containsKey(enchId)) searchRemovedFromRemovable = true;
				else searchRemovedFromApplicable = true;
				continue;
			}
			name = shorten(name);
			Matcher matcher = ENCHANT_NAME_PATTERN.matcher(name);
			if (matcher.matches()) name = matcher.group(1);
			if (playerEnchantIds.containsKey(enchId)) {
				Enchantment e = new Enchantment(slotIndex, name, enchId, rawTooltip(book), playerEnchantIds.get(enchId), false, false);
				if (!e.overMaxLevel) removable.add(e);
			} else {
				applicable.add(new Enchantment(slotIndex, name, enchId, rawTooltip(book), 1, true, true));
			}
		}
		var cfg = NotEnoughUpdates.INSTANCE.config.enchantingSolvers;
		int mult = cfg.enchantOrdering == 0 ? 1 : -1;
		Comparator<Enchantment> comparator = cfg.enchantSorting == 0
			? Comparator.comparingInt(e -> mult * e.xpCost)
			: (a, b) -> mult * a.enchId.toLowerCase(Locale.ROOT).compareTo(b.enchId.toLowerCase(Locale.ROOT));
		removable.sort(comparator);
		applicable.sort(comparator);
	}

	/** Niveaux proposes pour l'enchantement choisi. */
	private void updateLevels() {
		removingEnchantPlayerLevel = -1;
		boolean updateLevel = enchanterCurrentEnch == null;
		for (int slotIndex = 9; slotIndex < 36; slotIndex++) {
			ItemStack book = slot(slotIndex);
			if (!book.is(Items.ENCHANTED_BOOK)) continue;
			String name = Utils.cleanColour(book.getHoverName().getString());
			String enchId = idFromName(name);
			int level = -1;
			Matcher matcher = ENCHANT_LEVEL_PATTERN.matcher(enchId);
			if (matcher.matches()) {
				level = Utils.parseRomanNumeral(matcher.group(2).toUpperCase(Locale.ROOT));
				enchId = matcher.group(1);
			}
			List<String> lore = rawTooltip(book);
			lore.remove(0);
			Enchantment enchantment = new Enchantment(slotIndex, shorten(name), enchId, lore, level, false, true);

			if (removingEnchantPlayerLevel == -1 && playerEnchantIds.containsKey(enchId)) {
				removingEnchantPlayerLevel = playerEnchantIds.get(enchId);
			}
			if (removingEnchantPlayerLevel >= 0 && enchantment.level < removingEnchantPlayerLevel) continue;
			if (enchanterCurrentEnch == null) {
				enchanterCurrentEnch = enchantment;
			} else if (updateLevel) {
				if (removingEnchantPlayerLevel < 0 ? enchantment.level > enchanterCurrentEnch.level
					: enchantment.level < enchanterCurrentEnch.level) {
					enchanterCurrentEnch = enchantment;
				}
			}
			enchanterEnchLevels.put(enchantment.level, enchantment);
		}
		if (enchanterCurrentEnch != null && removingEnchantPlayerLevel >= 0) enchanterCurrentEnch.readCost();
	}

	private static void texture(float x, float y, float w, float h, float u, float v, float uw, float vh) {
		Utils.bindTexture(TEXTURE);
		GlStateManager.color(1, 1, 1, 1);
		Utils.drawTexturedRect(x, y, w, h, u / 512f, (u + uw) / 512f, v / 512f, (v + vh) / 512f, 9728);
	}

	private static void texture(float x, float y, float w, float h, float u, float v) {
		texture(x, y, w, h, u, v, w, h);
	}

	/** Nombre entoure d'un contour sombre, comme dans l'original. */
	private static void outlined(String text, int centreX, int y, int colour) {
		var font = Minecraft.getInstance().font;
		int x = centreX - font.width(text) / 2;
		var g = Utils.graphics();
		g.text(font, text, x - 1, y, 0xff2d2102, false);
		g.text(font, text, x + 1, y, 0xff2d2102, false);
		g.text(font, text, x, y - 1, 0xff2d2102, false);
		g.text(font, text, x, y + 1, 0xff2d2102, false);
		g.text(font, text, x, y, 0xff000000 | colour, false);
	}

	private static void label(String text, int x, int y) {
		Utils.graphics().text(Minecraft.getInstance().font, text, x, y, 0xff000000 | PackTheme.textColor(0x404040), false);
	}

	private static void red(int x, int y, String... lines) {
		for (int i = 0; i < lines.length; i++) Utils.drawStringCentered(lines[i], x, y + 10 * i, true, 0xffff5555);
	}

	private static List<String> options(String title, int selected, String... options) {
		List<String> list = new ArrayList<>();
		list.add("§a" + title);
		list.add("");
		for (int i = 0; i < options.length; i++) list.add((i == selected ? "§3 ▶ " : "§7") + options[i]);
		return list;
	}

	/** Liste d'enchantements ; renvoie la description de la ligne survolee, ou null. */
	private List<String> drawList(List<Enchantment> list, int x, int scroll, int playerXp, boolean left, int mouseX, int mouseY,
								  ScaledResolution sr) {
		List<String> hovered = null;
		GlScissorStack.push(0, guiTop + 18, sr.getScaledWidth(), guiTop + 114, sr);
		for (int i = 0; i < 7; i++) {
			int index = i + scroll / 16;
			if (list.size() <= index) break;
			Enchantment ench = list.get(index);
			int top = guiTop - (scroll % 16) + 18 + 16 * i;
			int v = enchanterCurrentEnch != null && enchanterCurrentEnch.enchId.equals(ench.enchId) ? 16 : 0;
			int offset = v / 16;
			texture(x, top, 96, 16, left && ench.conflicts ? 112 : 0, 249 + v);
			if (mouseX > x && mouseX <= x + 96 && mouseY > top && mouseY <= top + 16 && mouseY > guiTop + 18 && mouseY < guiTop + 114) {
				hovered = ench.displayLore;
			}
			outlined(ench.xpCost < 0 ? "?" : String.valueOf(ench.xpCost), x + 8, top + 4, ench.xpCost > playerXp ? 0xff5555 : 0xc8ff8f);
			Utils.graphics().text(Minecraft.getInstance().font, ench.enchantName, x + 18 + offset, top + 4 + offset, 0xffffffdd, true);
		}
		GlScissorStack.pop(sr);
		return hovered;
	}

	private int scrollBar(List<Enchantment> list, LerpingInteger scroll, boolean left, int mouseY) {
		if (list.size() <= 6) return 0;
		if (isClickedScrollLeft == left && clickedScrollOffset >= 0) {
			int offset = Math.max(0, Math.min(81, mouseY - clickedScrollOffset));
			scroll.setValue(Math.round(offset * (float) ((list.size() - 6) * 16) / 81));
			return offset;
		}
		return Math.round(81 * (scroll.getValue() / (float) ((list.size() - 6) * 16)));
	}

	private List<Enchantment> otherLevels(boolean below) {
		List<Enchantment> out = new ArrayList<>();
		for (Enchantment e : enchanterEnchLevels.values()) {
			if (below ? e.level < enchanterCurrentEnch.level : e.level > enchanterCurrentEnch.level) out.add(e);
		}
		out.sort(Comparator.comparingInt(e -> below ? -e.level : e.level));
		return out;
	}

	private int inventoryX(int i) {
		return guiLeft + 102 + 18 * (i % 9);
	}

	private int inventoryY(int i) {
		return guiTop + 133 + 18 * (i / 9) + (i >= 27 ? 4 : 0);
	}

	/** Emplacement de l'inventaire du joueur (0 a 35, ligne par ligne). */
	private Slot playerSlot(int i) {
		var slots = screen.getMenu().slots;
		return slots.get(slots.size() - 36 + i);
	}

	public void render(int mouseX, int mouseY, float partialTicks) {
		var mc = Minecraft.getInstance();
		if (screen == null || mc.player == null || mc.level == null) return;
		var g = Utils.graphics();
		ScaledResolution sr = new ScaledResolution(mc);
		int width = sr.getScaledWidth(), height = sr.getScaledHeight();
		int playerXp = mc.player.experienceLevel;
		var font = mc.font;

		leftScroll.tick();
		rightScroll.tick();
		arrowAmount.tick();
		guiLeft = (width - X_SIZE) / 2;
		guiTop = (height - Y_SIZE) / 2;

		ItemStack hoveredStack = null;
		ItemStack carried = screen.getMenu().getCarried();
		int hoverX = -1, hoverY = -1;
		boolean hoverLocked = false;

		g.fill(0, 0, width, height, 0xd0101010);
		texture(guiLeft, guiTop, X_SIZE, Y_SIZE, 0, 0);
		label("Applicable", guiLeft + 7, guiTop + 7);
		label("Removable", guiLeft + 247, guiTop + 7);

		boolean hasItem = currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT;
		if (hasItem) {
			String page = "Page: " + currentPage + "/" + expectedMaxPage;
			int len = font.width(page);
			label(page, guiLeft + X_SIZE / 2 - len / 2, guiTop + 10);
			texture(guiLeft + X_SIZE / 2 - len / 2 - 17, guiTop + 6, 15, 15, 0, 372);
			texture(guiLeft + X_SIZE / 2 + len / 2 + 2, guiTop + 6, 15, 15, 15, 372);
		}

		var cfg = NotEnoughUpdates.INSTANCE.config.enchantingSolvers;
		texture(guiLeft + 295, guiTop + 147, 16, 16, 0, 387);
		texture(guiLeft + 295, guiTop + 165, 16, 16, cfg.enchantSorting * 16, 419);
		texture(guiLeft + 313, guiTop + 165, 16, 16, cfg.enchantOrdering * 16, 435);

		List<String> tooltip = drawList(applicable, guiLeft + 8, leftScroll.getValue(), playerXp, true, mouseX, mouseY, sr);
		List<String> right = drawList(removable, guiLeft + 248, rightScroll.getValue(), playerXp, false, mouseX, mouseY, sr);
		if (right != null) tooltip = right;
		texture(guiLeft + 104, guiTop + 18 + scrollBar(applicable, leftScroll, true, mouseY), 12, 15, 0, 313);
		texture(guiLeft + 344, guiTop + 18 + scrollBar(removable, rightScroll, false, mouseY), 12, 15, 0, 313);

		renderBook(partialTicks);

		if (currentState == EnchantState.INVALID_ITEM) red(guiLeft + X_SIZE / 2, guiTop + 88, "This item can't", "be enchanted");

		if (arrowAmount.getValue() > 0) {
			float w = 22 * arrowAmount.getValue();
			if (removingEnchantPlayerLevel < 0) texture(guiLeft + 134, guiTop + 58, w, 16, 0, 297);
			else texture(guiLeft + 230 - w, guiTop + 58, w, 16, 44 - w, 297);
		}

		if (hasItem) {
			if (applicable.isEmpty() && removable.isEmpty() && searchRemovedFromApplicable) {
				red(guiLeft + 56, guiTop + 28, "Can't find that", "enchant, perhaps", "it is on", "another page?");
			} else if (applicable.isEmpty() && !searchRemovedFromApplicable) {
				red(guiLeft + 56, guiTop + 28, "No applicable", "enchants on", "this page...");
			}
			if (applicable.isEmpty() && removable.isEmpty() && searchRemovedFromRemovable) {
				red(guiLeft + 296, guiTop + 28, "Can't find that", "enchant, perhaps", "it is on", "another page?");
			} else if (removable.isEmpty() && !searchRemovedFromRemovable) {
				red(guiLeft + 296, guiTop + 28, "No removable", "enchants on", "this page...");
			}
		}

		label(mc.player.getInventory().getDisplayName().getString(), guiLeft + 102, guiTop + Y_SIZE - 94);
		for (int i = 0; i < 36; i++) {
			int x = inventoryX(i), y = inventoryY(i);
			Slot slot = playerSlot(i);
			Utils.drawItemStack(slot.getItem(), x, y);
			if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) {
				hoverX = x;
				hoverY = y;
				hoverLocked = SlotLocking.getInstance().isSlotLocked(slot);
				if (slot.hasItem()) hoveredStack = slot.getItem();
			}
		}

		if (currentState == EnchantState.HAS_ITEM) {
			if (searchField.getText().isEmpty() && !searchField.getFocus()) {
				searchField.setSize(90, 14);
				searchField.setPrependText("§7Search...");
			} else {
				searchField.setSize(searchField.getFocus() ? Math.max(90, font.width(searchField.getTextDisplay()) + 10) : 90, 14);
				searchField.setPrependText("");
			}
			searchField.render(guiLeft + X_SIZE / 2 - searchField.getWidth() / 2, guiTop + 83);
		} else if (currentState == EnchantState.ADDING_ENCHANT && enchanterCurrentEnch != null && !enchanterEnchLevels.isEmpty()) {
			int left = guiLeft + X_SIZE / 2 - 56, top = guiTop + 83;
			Enchantment current = enchanterCurrentEnch;
			texture(left, top, 112, 16, current.conflicts ? 112 : 0, 249);
			if (mouseX > left + 16 && mouseX <= left + 96 && mouseY > top && mouseY <= top + 16) tooltip = current.displayLore;
			outlined(current.xpCost < 0 ? "?" : String.valueOf(current.xpCost), left + 8, top + 4,
				current.xpCost > playerXp ? 0xff5555 : 0xc8ff8f);
			Utils.drawStringCentered(shorten(capitalize(ItemUtils.fixEnchantId(current.enchId, false))), guiLeft + X_SIZE / 2, top + 8,
				true, 0xffffffdd);
			if (isChangingEnchLevel) texture(left + 96, top, 16, 16, 96, 265);
			outlined(current.xpCost < 0 ? "?" : String.valueOf(current.level), left + 104, top + 4, 0xea82ff);

			String confirm = "Apply";
			if (removingEnchantPlayerLevel >= 0) {
				confirm = removingEnchantPlayerLevel == current.level ? "Remove"
					: current.level > removingEnchantPlayerLevel ? "Upgrade" : "Bad Level";
			}
			boolean confirming = System.currentTimeMillis() - confirmButtonAnimTime < 500 && playerXp >= current.xpCost;
			boolean cancelling = System.currentTimeMillis() - cancelButtonAnimTime < 500;
			texture(guiLeft + X_SIZE / 2 - 49, top + 18, 48, 14, 0, confirming ? 342 : 328);
			Utils.drawStringCentered(confirm, guiLeft + X_SIZE / 2 - 25, top + 26, false, 0xff408040);
			if (playerXp < current.xpCost) Gui.drawRect(guiLeft + X_SIZE / 2 - 49, top + 18, guiLeft + X_SIZE / 2 - 1, top + 32, 0x80000000);
			texture(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14, 0, cancelling ? 342 : 328);
			Utils.drawStringCentered("Cancel", guiLeft + X_SIZE / 2 + 25, top + 26, false, 0xffa04040);

			if (mouseY > top + 18 && mouseY <= top + 34) {
				if (mouseX > guiLeft + X_SIZE / 2 - 49 && mouseX <= guiLeft + X_SIZE / 2 - 1) tooltip = current.displayLore;
				else if (mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 49) tooltip = List.of("§cCancel");
			}

			if (isChangingEnchLevel) {
				tooltip = null;
				g.nextStratum();
				List<Enchantment> before = otherLevels(true), after = otherLevels(false);
				for (int i = 0; i < before.size() + after.size(); i++) {
					Enchantment e = i < before.size() ? before.get(i) : after.get(i - before.size());
					int row = i < before.size() ? -i - 1 : i - before.size() + 1;
					int type = i == before.size() ? 2 : i == 0 ? 1 : 0;
					texture(left + 96, top + 16 * row, 16, 16, 16 * type, 356);
					outlined(String.valueOf(e.level), left + 104, top + 16 * row + 4, 0xea82ff);
					if (mouseX > left + 96 && mouseX <= left + 112 && mouseY > top + 16 * row && mouseY <= top + 16 * row + 16) {
						tooltip = e.displayLore.size() > 2 ? e.displayLore.subList(0, e.displayLore.size() - 2) : e.displayLore;
						hoverX = -1;
					}
				}
			}
			if (mouseX > left + 96 && mouseX <= left + 112 && mouseY > top && mouseY <= top + 16) {
				tooltip = List.of(isChangingEnchLevel ? "§cCancel level change" : "§aChange enchant level");
			}
		}

		ItemStack input = slot(19);
		if (isPane(input)) input = enchantingItem == null ? ItemStack.EMPTY : enchantingItem;
		if (input.isEmpty()) texture(guiLeft + 174, guiTop + 58, 16, 16, 0, 281);
		else Utils.drawItemStack(input, guiLeft + 174, guiTop + 58);
		if (mouseX >= guiLeft + 174 && mouseX < guiLeft + 192 && mouseY >= guiTop + 58 && mouseY < guiTop + 76) {
			hoverX = guiLeft + 174;
			hoverY = guiTop + 58;
			if (!input.isEmpty()) hoveredStack = input;
		}

		if (!isChangingEnchLevel && hoverX >= 0) {
			g.fill(hoverX, hoverY, hoverX + 16, hoverY + 16, hoverLocked ? 0x80ff8080 : 0x80ffffff);
		}

		if (mouseX >= guiLeft + 295 && mouseX < guiLeft + 331 && mouseY >= guiTop + 147 && mouseY < guiTop + 183) {
			int index = (mouseX - (guiLeft + 295)) / 18 + (mouseY - (guiTop + 147)) / 18 * 2;
			if (index == 0) tooltip = options("Enable GUI", 0, "On", "Off");
			else if (index == 2) tooltip = options("Sort enchants...", cfg.enchantSorting, "By Cost", "Alphabetically");
			else if (index == 3) tooltip = options("Order enchants...", cfg.enchantOrdering, "Ascending", "Descending");
		}

		g.nextStratum();
		orbDisplay.renderOrbs(guiLeft, guiTop, partialTicks);

		if (!carried.isEmpty()) {
			g.nextStratum();
			Utils.drawItemStack(carried, mouseX - 8, mouseY - 8);
		} else if (tooltip != null) {
			g.nextStratum();
			Utils.drawHoveringText(new ArrayList<>(tooltip), mouseX, mouseY, width, height, -1);
		} else if (hoveredStack != null) {
			List<String> lines = new ArrayList<>();
			for (var line : hoveredStack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player,
				mc.options.advancedItemTooltips ? TooltipFlag.ADVANCED : TooltipFlag.NORMAL)) {
				lines.add(LegacyText.toLegacy(line));
			}
			Utils.drawStackTooltip(hoveredStack, lines, mouseX, mouseY);
		}
	}

	private void renderBook(float partialTicks) {
		if (bookModel == null) bookModel = new BookModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.BOOK));
		float open = bookOpenLast + (bookOpen - bookOpenLast) * partialTicks;
		float page = pageOpenLast + (pageOpen - pageOpenLast) * partialTicks;
		int centre = guiLeft + X_SIZE / 2;
		Utils.graphics().book(bookModel, BOOK_TEXTURE, 55, open, page, centre - 40, guiTop + 16, centre + 40, guiTop + 60);
	}

	/** Un clic de l'utilisateur = un clic molette sur l'emplacement du serveur (aucun objet n'est deplace cote client). */
	private void click(int slot) {
		io.github.moulberry.notenoughupdates.compat.ServerClick.left(screen.getMenu(), slot);
	}

	private void cancelAdding() {
		click(45);
		cancelButtonAnimTime = System.currentTimeMillis();
	}

	/** Clic normal sur un emplacement de l'inventaire ou sur l'objet a enchanter. */
	private void pickUp(Slot slot, int button) {
		var mc = Minecraft.getInstance();
		if (mc.gameMode == null || mc.player == null || SlotLocking.getInstance().isSlotLocked(slot)) return;
		mc.gameMode.handleContainerInput(screen.getMenu().containerId, slot.index, button == 1 ? 1 : 0,
			mc.hasShiftDown() ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP, mc.player);
	}

	public void mouseReleased() {
		clickedScrollOffset = -1;
	}

	public void mouseClicked(int mouseX, int mouseY, int button) {
		if (screen == null) return;
		var font = Minecraft.getInstance().font;
		var cfg = NotEnoughUpdates.INSTANCE.config.enchantingSolvers;
		boolean hasItem = currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT;

		if (hasItem && mouseY > guiTop + 6 && mouseY < guiTop + 21) {
			int len = font.width("Page: " + currentPage + "/" + expectedMaxPage);
			int slot = -1;
			if (mouseX > guiLeft + X_SIZE / 2 - len / 2 - 17 && mouseX <= guiLeft + X_SIZE / 2 - len / 2 - 2) slot = 17;
			else if (mouseX > guiLeft + X_SIZE / 2 + len / 2 + 2 && mouseX <= guiLeft + X_SIZE / 2 + len / 2 + 17) slot = 35;
			if (slot >= 0) {
				if (currentState == EnchantState.ADDING_ENCHANT) cancelAdding();
				else click(slot);
				return;
			}
		}

		if (currentState == EnchantState.HAS_ITEM) {
			if (mouseX > guiLeft + X_SIZE / 2 - searchField.getWidth() / 2 && mouseX < guiLeft + X_SIZE / 2 + searchField.getWidth() / 2
				&& mouseY > guiTop + 80 && mouseY < guiTop + 99) {
				searchField.mouseClicked(mouseX, mouseY, button);
				if (button == 1) tickCounter = 19;
				return;
			}
			searchField.setFocus(false);
		} else if (currentState == EnchantState.ADDING_ENCHANT && !enchanterEnchLevels.isEmpty() && enchanterCurrentEnch != null) {
			if (clickAdding(mouseX, mouseY)) return;
		}

		if (mouseX >= guiLeft + 295 && mouseX < guiLeft + 331 && mouseY >= guiTop + 147 && mouseY < guiTop + 183) {
			int index = (mouseX - (guiLeft + 295)) / 18 + (mouseY - (guiTop + 147)) / 18 * 2;
			if (index == 0) cfg.enableTableGUI = false;
			else if (index == 2) cfg.enchantSorting = 1 - cfg.enchantSorting;
			else if (index == 3) cfg.enchantOrdering = 1 - cfg.enchantOrdering;
			tickCounter = 19;
			return;
		}

		if (button == 0 && mouseY >= guiTop + 18 && mouseY < guiTop + 114) {
			if (mouseX > guiLeft + 104 && mouseX < guiLeft + 116) {
				startScroll(applicable, leftScroll, true, mouseY);
				return;
			}
			if (mouseX > guiLeft + 344 && mouseX < guiLeft + 356) {
				startScroll(removable, rightScroll, false, mouseY);
				return;
			}
			boolean left = mouseX > guiLeft + 8 && mouseX <= guiLeft + 104;
			if (screen.getMenu().getCarried().isEmpty() && (left || (mouseX > guiLeft + 248 && mouseX <= guiLeft + 344))) {
				List<Enchantment> list = left ? applicable : removable;
				int index = (mouseY - (guiTop + 18) + (left ? leftScroll : rightScroll).getValue()) / 16;
				if (index >= 0 && index < list.size()) {
					if (currentState == EnchantState.HAS_ITEM) click(list.get(index).slotIndex);
					else if (currentState == EnchantState.ADDING_ENCHANT) cancelAdding();
				}
				return;
			}
		}

		for (int i = 0; i < 36; i++) {
			if (mouseX >= inventoryX(i) && mouseX < inventoryX(i) + 18 && mouseY >= inventoryY(i) && mouseY < inventoryY(i) + 18) {
				if (currentState == EnchantState.ADDING_ENCHANT) cancelAdding();
				else pickUp(playerSlot(i), button);
				return;
			}
		}
		if (mouseX >= guiLeft + 173 && mouseX < guiLeft + 191 && mouseY >= guiTop + 57 && mouseY < guiTop + 75) {
			if (currentState == EnchantState.ADDING_ENCHANT) cancelAdding();
			else pickUp(screen.getMenu().getSlot(19), button);
		}
	}

	/** Clics sur la ligne de l'enchantement choisi ; vrai si le clic est traite. */
	private boolean clickAdding(int mouseX, int mouseY) {
		int left = guiLeft + X_SIZE / 2 - 56, top = guiTop + 83;
		boolean onButtons = mouseY > top + 18 && mouseY <= top + 32;
		if (!isChangingEnchLevel) {
			if (onButtons && mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 49) {
				cancelAdding();
				return true;
			}
			if ((mouseX > left + 16 && mouseX <= left + 96 && mouseY > top && mouseY <= top + 16)
				|| (onButtons && mouseX > guiLeft + X_SIZE / 2 - 49 && mouseX <= guiLeft + X_SIZE / 2 - 1)) {
				click(enchanterCurrentEnch.slotIndex);
				if (Minecraft.getInstance().player.experienceLevel >= enchanterCurrentEnch.xpCost) {
					if (removingEnchantPlayerLevel >= 0 && enchanterCurrentEnch.level == removingEnchantPlayerLevel) {
						orbDisplay.spawnExperienceOrbs(X_SIZE / 2, 66, X_SIZE / 2, 36, 3);
					} else {
						orbDisplay.spawnExperienceOrbs(mouseX - guiLeft, mouseY - guiTop, X_SIZE / 2, 66, 0);
					}
				}
				confirmButtonAnimTime = System.currentTimeMillis();
				return true;
			}
			if (mouseX > left + 96 && mouseX <= left + 112 && mouseY > top && mouseY < top + 16) {
				isChangingEnchLevel = true;
				return true;
			}
			return false;
		}
		if (mouseX > left + 96 && mouseX <= left + 112) {
			List<Enchantment> before = otherLevels(true), after = otherLevels(false);
			for (int i = 0; i < before.size() + after.size(); i++) {
				int row = i < before.size() ? -i - 1 : i - before.size() + 1;
				if (mouseY > top + 16 * row && mouseY <= top + 16 * row + 16) {
					enchanterCurrentEnch = i < before.size() ? before.get(i) : after.get(i - before.size());
					break;
				}
			}
		}
		isChangingEnchLevel = false;
		return true;
	}

	private void startScroll(List<Enchantment> list, LerpingInteger scroll, boolean left, int mouseY) {
		if (list.size() <= 6) return;
		int offset = Math.round(81 * (scroll.getValue() / (float) ((list.size() - 6) * 16)));
		if (mouseY >= guiTop + 18 + offset && mouseY < guiTop + 18 + offset + 15) {
			isClickedScrollLeft = left;
			clickedScrollOffset = mouseY - offset;
		}
	}

	public void mouseScrolled(int mouseX, double amount) {
		if (amount == 0) return;
		if (mouseX > guiLeft + 8 && mouseX < guiLeft + 116) isScrollingLeft = true;
		else if (mouseX > guiLeft + 248 && mouseX < guiLeft + 356) isScrollingLeft = false;
		LerpingInteger scroll = isScrollingLeft ? leftScroll : rightScroll;
		int max = ((isScrollingLeft ? applicable.size() : removable.size()) - 6) * 16;
		int target = Math.max(0, Math.min(max, scroll.getTarget() + (amount > 0 ? -16 : 16)));
		if (target != scroll.getTarget()) {
			scroll.resetTimer();
			scroll.setTarget(target);
		}
	}

	/** Saisie dans la barre de recherche (caractere ou touche speciale). */
	public void keyTyped(char c, int key) {
		if (!isTyping()) return;
		if (key == Keyboard.KEY_ESCAPE) {
			searchField.setFocus(false);
			return;
		}
		String before = searchField.getText();
		searchField.keyTyped(c, key);
		if (!before.equals(searchField.getText())) tickCounter = 19;
	}
}
