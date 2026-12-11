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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscgui;

import com.google.common.collect.ImmutableList;
import io.github.moulberry.notenoughupdates.NEUManager;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.EnumChatFormatting;
import io.github.moulberry.notenoughupdates.compat.FontRenderer;
import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.compat.MathHelper;
import io.github.moulberry.notenoughupdates.core.util.ArrowPagesUtils;
import io.github.moulberry.notenoughupdates.recipes.CraftingRecipe;
import io.github.moulberry.notenoughupdates.recipes.NeuRecipe;
import io.github.moulberry.notenoughupdates.recipes.RecipeHistory;
import io.github.moulberry.notenoughupdates.recipes.RecipeSlot;
import io.github.moulberry.notenoughupdates.recipes.RecipeType;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ecran de recettes / usages de NEU (port de GuiItemRecipe vers l'API d'ecrans moderne). */
public class GuiItemRecipe extends Screen {
	public static final Identifier tabsTexture = Identifier.fromNamespaceAndPath("notenoughupdates", "textures/gui/tab.png");
	public static final int SLOT_SIZE = 16;
	public static final int SLOT_SPACING = SLOT_SIZE + 2;
	public static final int TITLE_X = 28;
	public static final int TITLE_Y = 6;
	public static final int HOTBAR_SLOT_X = 8;
	public static final int HOTBAR_SLOT_Y = 197;
	public static final int PLAYER_INVENTORY_X = 8;
	public static final int PLAYER_INVENTORY_Y = 140;
	public static final int TAB_POS_X = -26;
	public static final int TAB_POS_Y = 8;
	public static final int TAB_OFFSET_Y = 30;
	public static final int TAB_SIZE_X = 26;
	public static final int TAB_SIZE_Y = 30;
	public static final int TAB_TEXTURE_SIZE_X = 29;
	private static final Identifier EDITOR = Identifier.parse("notenoughupdates:invbuttons/editor.png");

	private int currentIndex = 0;
	private int currentTab = 0;
	private final Map<RecipeType, List<NeuRecipe>> craftingRecipes = new HashMap<>();
	private final List<RecipeType> tabs = new ArrayList<>();
	private final NEUManager manager;

	public int guiLeft = 0;
	public int guiTop = 0;
	public int xSize = 176;
	public int ySize = 222;

	private List<String> tooltipToDisplay = null;
	private ItemStack tooltipStack = null;

	public GuiItemRecipe(List<NeuRecipe> unsortedRecipes, NEUManager manager) {
		super(Component.literal("NEU Recipe"));
		this.manager = manager;
		for (NeuRecipe recipe : unsortedRecipes) {
			craftingRecipes.computeIfAbsent(recipe.getType(), ignored -> new ArrayList<>()).add(recipe);
			if (!tabs.contains(recipe.getType()))
				tabs.add(recipe.getType());
		}
		tabs.sort(Comparator.naturalOrder());
		changeRecipe(0, 0);
	}

	@Override
	protected void init() {
		org.neu.unofficial.util.PackTheme.reset();
		this.guiLeft = (width - this.xSize) / 2;
		this.guiTop = (height - this.ySize) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	public NeuRecipe getCurrentRecipe() {
		List<NeuRecipe> currentRecipes = getCurrentRecipeList();
		currentIndex = MathHelper.clamp_int(currentIndex, 0, currentRecipes.size() - 1);
		return currentRecipes.get(currentIndex);
	}

	public List<NeuRecipe> getCurrentRecipeList() {
		return craftingRecipes.get(getCurrentTab());
	}

	public RecipeType getCurrentTab() {
		currentTab = MathHelper.clamp_int(currentTab, 0, tabs.size() - 1);
		return tabs.get(currentTab);
	}

	public boolean isWithinRect(int x, int y, int topLeftX, int topLeftY, int width, int height) {
		return topLeftX <= x && x < topLeftX + width
			&& topLeftY <= y && y < topLeftY + height;
	}

	private ImmutableList<RecipeSlot> getAllRenderedSlots() {
		return ImmutableList.<RecipeSlot>builder()
			.addAll(getPlayerInventory())
			.addAll(getCurrentRecipe().getSlots()).build();
	}

	/** Equivalent de Gui.drawTexturedModalRect : texture deja liee via Utils.bindTexture, u/v en pixels. */
	public void drawTexturedModalRect(int x, int y, int u, int v, int w, int h) {
		var tex = Utils.getBoundTexture();
		if (tex == null) return;
		int[] size = Utils.textureSize(tex);
		Utils.drawTexturedRect(x, y, w, h, u / (float) size[0], (u + w) / (float) size[0], v / (float) size[1], (v + h) / (float) size[1]);
	}

	private void drawBackground(Identifier texture) {
		Utils.bindTexture(org.neu.unofficial.util.PackTheme.themed(texture));
		Utils.drawTexturedRect(guiLeft, guiTop, xSize, ySize, 0, xSize / 256f, 0, ySize / 256f);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		super.extractRenderState(g, mouseX, mouseY, partialTicks);
		Utils.beginFrame(g);
		Mouse.setPosition(mouseX, mouseY);
		guiLeft = (width - xSize) / 2;
		guiTop = (height - ySize) / 2;

		NeuRecipe currentRecipe = getCurrentRecipe();
		drawBackground(currentRecipe.getBackground());
		drawTabs();
		currentRecipe.drawExtraBackground(this, mouseX, mouseY);

		List<RecipeSlot> slots = getAllRenderedSlots();
		for (RecipeSlot slot : slots) {
			if (slot.getStackSize() != -1) {
				slot.getItemStack().setCount(1);
			}
			Utils.drawItemStack(slot.getItemStack(), slot.getX(this), slot.getY(this), true);
			if (slot.getStackSize() != -1) {
				String stackSize;
				if (slot.getStackSize() > 10000) {
					stackSize = Utils.shortNumberFormat(slot.getStackSize(), 0);
				} else {
					stackSize = "" + (int) slot.getStackSize();
				}
				FontRenderer.INSTANCE.drawString(
					stackSize,
					(slot.getX(this) + 17 - FontRenderer.INSTANCE.getStringWidth(stackSize)),
					(slot.getY(this) + 9),
					16777215,
					true
				);
			}
		}

		int[] topLeft = currentRecipe.getPageFlipPositionLeftTopCorner();
		ArrowPagesUtils.onDraw(guiLeft, guiTop, topLeft, currentIndex, getCurrentRecipeList().size());

		Utils.drawStringScaledMaxWidth(
			currentRecipe.getTitle(),
			guiLeft + TITLE_X,
			guiTop + TITLE_Y,
			false,
			xSize - 38,
			0x404040
		);

		currentRecipe.drawExtraInfo(this, mouseX, mouseY);

		for (RecipeSlot slot : slots) {
			if (isWithinRect(mouseX, mouseY, slot.getX(this), slot.getY(this), SLOT_SIZE, SLOT_SIZE)) {
				if (slot.getItemStack() == null) continue;
				tooltipStack = slot.getItemStack();
			}
		}

		if (currentRecipe instanceof CraftingRecipe) {
			String internalItemId = ((CraftingRecipe) currentRecipe).getOutput().getInternalItemId();
			if (!NotEnoughUpdates.INSTANCE.manager.auctionManager.isVanillaItem(internalItemId)) {
				int x = guiLeft + 123;
				int y = guiTop + 105;
				Utils.bindTexture(EDITOR);
				Utils.drawTexturedRect(x - 1, y - 1, 18, 18, 0 / 256f, 18 / 256f, 0 / 256f, 18 / 256f, 0);
				Utils.drawItemStack(new ItemStack(Items.GOLDEN_PICKAXE), x, y);
				if (isWithinRect(mouseX, mouseY, x, y, SLOT_SIZE, SLOT_SIZE)) {
					tooltipStack = null;
					tooltipToDisplay = Collections.singletonList("\u00a7aClick for Supercraft");
				}
			}
		}

		currentRecipe.drawHoverInformation(this, mouseX, mouseY);
		drawTabHoverInformation(mouseX, mouseY);

		if (tooltipToDisplay != null) {
			Utils.drawHoveringText(tooltipToDisplay, mouseX, mouseY, width, height, -1);
			tooltipToDisplay = null;
		} else if (tooltipStack != null) {
			g.setTooltipForNextFrame(Minecraft.getInstance().font, tooltipStack, mouseX, mouseY);
		}
		tooltipStack = null;
	}

	/** Permet aux recettes d'afficher une infobulle personnalisee (equivalent de tooltipToDisplay). */
	public void setTooltipToDisplay(List<String> lines) {
		this.tooltipToDisplay = lines;
	}

	private void drawTabHoverInformation(int mouseX, int mouseY) {
		if (tabs.size() < 2) return;
		for (int i = 0; i < tabs.size(); i++) {
			if (isWithinRect(
				mouseX - guiLeft,
				mouseY - guiTop,
				TAB_POS_X,
				TAB_POS_Y + TAB_OFFSET_Y * i,
				TAB_SIZE_X,
				TAB_SIZE_Y
			)) {
				RecipeType type = tabs.get(i);
				tooltipStack = null;
				tooltipToDisplay = Arrays.asList(
					"" + EnumChatFormatting.RESET + EnumChatFormatting.GREEN + type.getLabel(),
					"" + EnumChatFormatting.RESET + EnumChatFormatting.GRAY + craftingRecipes.get(type).size() + " Recipes"
				);
				return;
			}
		}
	}

	private void drawTabs() {
		if (tabs.size() < 2) return;
		int[] size = Utils.textureSize(tabsTexture);
		for (int i = 0; i < tabs.size(); i++) {
			RecipeType recipeType = tabs.get(i);
			int tabPosX = guiLeft + TAB_POS_X, tabPosY = guiTop + TAB_OFFSET_Y * i + TAB_POS_Y;
			int textureOffset = 0;
			if (currentTab == i) {
				textureOffset = 30;
			}
			Utils.bindTexture(org.neu.unofficial.util.PackTheme.themed(tabsTexture));
			Utils.drawTexturedRect(
				tabPosX, tabPosY, TAB_TEXTURE_SIZE_X, TAB_SIZE_Y,
				0, TAB_TEXTURE_SIZE_X / (float) size[0],
				textureOffset / (float) size[1], (textureOffset + TAB_SIZE_Y) / (float) size[1]
			);
			Utils.drawItemStack(recipeType.getIcon(), tabPosX + 7, tabPosY + 7);
		}
	}

	public List<RecipeSlot> getPlayerInventory() {
		List<RecipeSlot> slots = new ArrayList<>();
		var player = Minecraft.getInstance().player;
		if (player == null) return slots;
		int hotbarSize = Inventory.getSelectionSize();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack item = player.getInventory().getItem(i);
			if (item == null || item.isEmpty()) continue;
			int row = i / hotbarSize;
			int col = i % hotbarSize;
			if (row == 0)
				slots.add(new RecipeSlot(HOTBAR_SLOT_X + i * SLOT_SPACING, HOTBAR_SLOT_Y + 1, item));
			else
				slots.add(new RecipeSlot(
					PLAYER_INVENTORY_X + col * SLOT_SPACING,
					PLAYER_INVENTORY_Y + (row - 1) * SLOT_SPACING,
					item
				));
		}
		return slots;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		int keyPressed = io.github.moulberry.notenoughupdates.compat.InputCompat.key(event);
		int mouseX = (int) Mouse.getScaledX();
		int mouseY = (int) Mouse.getScaledY();
		for (RecipeSlot slot : getAllRenderedSlots()) {
			if (isWithinRect(mouseX, mouseY, slot.getX(this), slot.getY(this), SLOT_SIZE, SLOT_SIZE)) {
				ItemStack itemStack = slot.getItemStack();
				if ((keyPressed != 0 && keyPressed == manager.keybindViewRecipe.getKeyCode())) {
					manager.displayGuiItemRecipeKeybind(manager.getInternalNameForItem(itemStack));
				} else if ((keyPressed != 0 && keyPressed == manager.keybindViewUsages.getKeyCode())) {
					manager.displayGuiItemUsagesKeybind(manager.getInternalNameForItem(itemStack));
				}
			}
		}
		if ((keyPressed != 0 && keyPressed == manager.keybindPreviousRecipe.getKeyCode())) {
			NotEnoughUpdates.INSTANCE.openGui(RecipeHistory.getPrevious());
		} else if ((keyPressed != 0 && keyPressed == manager.keybindNextRecipe.getKeyCode())) {
			NotEnoughUpdates.INSTANCE.openGui(RecipeHistory.getNext());
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Fleches gauche / droite : changer de page (GLFW 263 / 262)
		int key = io.github.moulberry.notenoughupdates.compat.InputCompat.key(event);
		io.github.moulberry.notenoughupdates.compat.Keyboard.setEvent(key, (char) 0, true);
		getCurrentRecipe().handleKeyboardInput();
		if (key == 263 && currentIndex > 0) {
			changeRecipe(currentTab, currentIndex - 1);
			return true;
		}
		if (key == 262 && currentIndex < getCurrentRecipeList().size() - 1) {
			changeRecipe(currentTab, currentIndex + 1);
			return true;
		}
		return super.keyPressed(event);
	}

	public void changeRecipe(int tabIndex, int recipeIndex) {
		currentTab = tabIndex;
		currentIndex = recipeIndex;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int mouseX = (int) event.x();
		int mouseY = (int) event.y();
		int mouseButton = io.github.moulberry.notenoughupdates.compat.InputCompat.button(event);
		Mouse.setPosition(event.x(), event.y());
		Mouse.setButtonEvent(mouseButton, true);
		NeuRecipe currentRecipe = getCurrentRecipe();
		int[] topLeft = currentRecipe.getPageFlipPositionLeftTopCorner();

		if (mouseButton == 3) {
			NotEnoughUpdates.INSTANCE.openGui(RecipeHistory.getPrevious());
			return true;
		} else if (mouseButton == 4) {
			NotEnoughUpdates.INSTANCE.openGui(RecipeHistory.getNext());
			return true;
		}

		if (ArrowPagesUtils.onPageSwitchMouse(
			guiLeft,
			guiTop,
			topLeft,
			currentIndex,
			getCurrentRecipeList().size(),
			pageChange -> changeRecipe(currentTab, pageChange)
		)) return true;

		for (int i = 0; i < tabs.size(); i++) {
			if (isWithinRect(
				mouseX - guiLeft,
				mouseY - guiTop,
				TAB_POS_X,
				TAB_POS_Y + TAB_OFFSET_Y * i,
				TAB_SIZE_X,
				TAB_SIZE_Y
			)) {
				changeRecipe(i, 0);
				Utils.playPressSound();
				return true;
			}
		}

		for (RecipeSlot slot : getAllRenderedSlots()) {
			if (isWithinRect(mouseX, mouseY, slot.getX(this), slot.getY(this), SLOT_SIZE, SLOT_SIZE)) {
				ItemStack itemStack = slot.getItemStack();
				if (mouseButton == 0) {
					manager.displayGuiItemRecipe(manager.getInternalNameForItem(itemStack));
					return true;
				} else if (mouseButton == 1) {
					manager.displayGuiItemUsages(manager.getInternalNameForItem(itemStack));
					return true;
				}
			}
		}

		if (currentRecipe instanceof CraftingRecipe) {
			int x = guiLeft + 123;
			int y = guiTop + 105;
			if (isWithinRect(mouseX, mouseY, x, y, SLOT_SIZE, SLOT_SIZE) && mouseButton == 0) {
				String internalItemId = ((CraftingRecipe) currentRecipe).getOutput().getInternalItemId();
				if (!NotEnoughUpdates.INSTANCE.manager.auctionManager.isVanillaItem(internalItemId)) {
					NotEnoughUpdates.INSTANCE.sendChatMessage("/viewrecipe " + internalItemId);
					return true;
				}
			}
		}

		currentRecipe.mouseClicked(this, mouseX, mouseY, mouseButton);
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		Mouse.setButtonEvent(io.github.moulberry.notenoughupdates.compat.InputCompat.button(event), false);
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		Mouse.setPosition(x, y);
		getCurrentRecipe().genericMouseInput((int) x, (int) y);
		// Pagination a la molette
		if (scrollY != 0) {
			int newPage = currentIndex + (scrollY > 0 ? -1 : 1);
			changeRecipe(currentTab, MathHelper.clamp_int(newPage, 0, getCurrentRecipeList().size() - 1));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}
}
