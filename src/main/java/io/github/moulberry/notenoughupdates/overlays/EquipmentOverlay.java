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
package io.github.moulberry.notenoughupdates.overlays;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Affichage de l'equipement et du familier a gauche de l'inventaire (port d'EquipmentOverlay). */
public class EquipmentOverlay {
	public static EquipmentOverlay INSTANCE = new EquipmentOverlay();

	private static Identifier id(String path) {
		return Identifier.parse("notenoughupdates:" + path);
	}

	private static final Identifier ARMOR_DISPLAY = id("armordisplay/armordisplay.png");
	private static final Identifier ARMOR_DISPLAY_GREY = id("armordisplay/armordisplay_grey.png");
	private static final Identifier ARMOR_DISPLAY_DARK = id("armordisplay/armordisplay_phq_dark.png");
	private static final Identifier ARMOR_DISPLAY_FSR = id("armordisplay/armordisplay_fsr.png");
	private static final Identifier ARMOR_DISPLAY_TRANSPARENT = id("armordisplay/armordisplay_transparent.png");
	private static final Identifier ARMOR_DISPLAY_TRANSPARENT_PET = id("armordisplay/armordisplay_transparent_pet.png");
	private static final Identifier QUESTION_MARK = id("pv_unknown.png");
	private static final Identifier PET_DISPLAY = id("petdisplay/petdisplaysolo.png");
	private static final Identifier PET_DISPLAY_GREY = id("petdisplay/petdisplaysolo_dark.png");
	private static final Identifier PET_DISPLAY_DARK = id("petdisplay/petdisplaysolo_phqdark.png");
	private static final Identifier PET_DISPLAY_FSR = id("petdisplay/petdisplaysolo_fsr.png");
	private static final Identifier PET_DISPLAY_TRANSPARENT = id("petdisplay/petdisplaysolo_transparent.png");
	private static final Identifier PET_ARMOR_DISPLAY = id("petdisplay/petdisplayarmor.png");
	private static final Identifier PET_ARMOR_DISPLAY_GREY = id("petdisplay/petdisplayarmor_dark.png");
	private static final Identifier PET_ARMOR_DISPLAY_DARK = id("petdisplay/petdisplayarmor_phqdark.png");
	private static final Identifier PET_ARMOR_DISPLAY_FSR = id("petdisplay/petdisplayarmor_fsr.png");
	private static final Identifier PET_ARMOR_DISPLAY_TRANSPARENT = id("petdisplay/petdisplayarmor_transparent.png");

	public Identifier getCustomEquipmentTexture(boolean isPetRendering) {
		switch (NotEnoughUpdates.INSTANCE.config.customArmour.colourStyle) {
			case 0: return ARMOR_DISPLAY;
			case 1: return ARMOR_DISPLAY_GREY;
			case 2: return ARMOR_DISPLAY_DARK;
			case 3:
				return NotEnoughUpdates.INSTANCE.config.petOverlay.colourStyle == 3 && isPetRendering
					? ARMOR_DISPLAY_TRANSPARENT_PET : ARMOR_DISPLAY_TRANSPARENT;
			case 4: return ARMOR_DISPLAY_FSR;
		}
		return null;
	}

	public Identifier getCustomPetTexture(boolean isArmorRendering) {
		switch (NotEnoughUpdates.INSTANCE.config.petOverlay.colourStyle) {
			case 0: return isArmorRendering ? PET_ARMOR_DISPLAY : PET_DISPLAY;
			case 1: return isArmorRendering ? PET_ARMOR_DISPLAY_GREY : PET_DISPLAY_GREY;
			case 2: return isArmorRendering ? PET_ARMOR_DISPLAY_DARK : PET_DISPLAY_DARK;
			case 3: return isArmorRendering ? PET_ARMOR_DISPLAY_TRANSPARENT : PET_DISPLAY_TRANSPARENT;
			case 4: return isArmorRendering ? PET_ARMOR_DISPLAY_FSR : PET_DISPLAY_FSR;
		}
		return null;
	}

	public static final int EQUIPMENT_SLOT_OFFSET_Y = 8;
	public static final int ARMOR_OVERLAY_OVERHAND_WIDTH = 24;
	public static final int ARMOR_OVERLAY_HEIGHT = 86;
	public static final int ARMOR_OVERLAY_WIDTH = 31;
	static final int PET_OVERLAY_HEIGHT = 32;
	static final int PET_OVERLAY_WIDTH = 31;
	public static final int PET_OVERLAY_OFFSET_Y = ARMOR_OVERLAY_HEIGHT - 14;

	public boolean shouldRenderPets;
	public boolean shouldRenderArmorHud;
	public ItemStack petStack;
	public ItemStack slot1 = null;
	public ItemStack slot2 = null;
	public ItemStack slot3 = null;
	public ItemStack slot4 = null;
	private String lastProfile;
	private boolean wardrobeOpen = false;
	private final Map<String, Map<Integer, ItemStack>> profileCache = new HashMap<>();
	private final Map<ItemStack, Integer> itemsToAdd = new HashMap<>();

	public static boolean isRenderingArmorHud() { return INSTANCE.shouldRenderArmorHud; }

	public static boolean isRenderingPetHud() { return INSTANCE.shouldRenderPets; }

	// ------------------------------------------------------------------ evenements

	public void tick() {
		updateGuiInfo(Minecraft.getInstance().gui.screen());
	}

	/** Clic dans l'inventaire : ouvre /equipment ou /pets. Retourne vrai si le clic est consomme. */
	public boolean click(double mx, double my, AbstractContainerScreen<?> screen) {
		if (!(screen instanceof InventoryScreen)) return false;
		int left = screen.leftPos - ARMOR_OVERLAY_OVERHAND_WIDTH;
		int top = screen.topPos;
		var cursor = screen.getMenu().getCarried();
		if (!cursor.isEmpty()) return false;
		if (shouldRenderArmorHud) {
			if (slot1 == null) {
				if (Utils.isWithinRect((int) mx, (int) my, left + 8, top + 8, 16, 70)
					&& NotEnoughUpdates.INSTANCE.config.customArmour.sendWardrobeCommand) {
					NotEnoughUpdates.INSTANCE.sendChatMessage("/equipment");
					return true;
				}
			} else {
				for (int i = 0; i < 4; i++) {
					if (Utils.isWithinRect((int) mx, (int) my, left + 8, top + EQUIPMENT_SLOT_OFFSET_Y + 18 * i, 16, 16)
						&& NotEnoughUpdates.INSTANCE.config.customArmour.sendWardrobeCommand) {
						NotEnoughUpdates.INSTANCE.sendChatMessage("/equipment");
						return true;
					}
				}
			}
		}
		if (shouldRenderPets && petStack != null &&
			Utils.isWithinRect((int) mx, (int) my, left + 8, top + PET_OVERLAY_OFFSET_Y + 8, 16, 16)
			&& NotEnoughUpdates.INSTANCE.config.petOverlay.sendPetsCommand) {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/pets");
			return true;
		}
		return false;
	}

	/** Clic droit avec un objet d'equipement en main : memorise l'emplacement pour le message de confirmation. */
	public void onUseItem(ItemStack heldItem) {
		if (heldItem == null || heldItem.isEmpty()) return;
		List<String> heldItemLore = ItemUtils.getLore(ItemUtils.getLegacyTag(heldItem));
		if (heldItemLore.isEmpty()) return;
		String itemType = Objects.requireNonNull(
			StringUtils.substringAfterLast(heldItemLore.get(heldItemLore.size() - 1), " "), "null");
		if (!Arrays.asList("NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET").contains(itemType)) return;
		NEUConfig.HiddenProfileSpecific profileSpecific = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (profileSpecific == null) return;
		int slot;
		switch (itemType) {
			case "NECKLACE": slot = 10; break;
			case "CLOAK": slot = 19; break;
			case "BELT": slot = 28; break;
			case "GLOVES": case "BRACELET": slot = 37; break;
			default: return;
		}
		JsonObject currentEquipment = profileSpecific.savedEquipment.get(slot);
		if (currentEquipment == null) return;
		ItemStack itemInSlot = NotEnoughUpdates.INSTANCE.manager.jsonToStack(currentEquipment.getAsJsonObject(), false);
		if (itemInSlot != null && SearchOverlayScreen.nameOf(itemInSlot).contains("Empty")) itemsToAdd.put(heldItem, slot);
	}

	/** Message de chat non formate ("You equipped a ..."). */
	public void onChat(String unformatted) {
		if (!unformatted.startsWith("You equipped a ") || itemsToAdd.isEmpty()) return;
		for (ItemStack item : new ArrayList<>(itemsToAdd.keySet())) {
			if (unformatted.contains(Utils.cleanColour(SearchOverlayScreen.nameOf(item)))) {
				NEUConfig.HiddenProfileSpecific profileSpecific = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
				if (profileSpecific == null) return;
				int slot = itemsToAdd.get(item);
				profileSpecific.savedEquipment.put(slot, enrichItemStack(item));
				profileCache.computeIfAbsent(SBInfo.getInstance().currentProfile, k -> new HashMap<>()).put(slot, item);
				itemsToAdd.remove(item);
				return;
			}
		}
	}

	// ------------------------------------------------------------------ rendu

	public void render(AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
		if (!(screen instanceof InventoryScreen) || Utils.graphics() == null) return;
		if (!shouldRenderArmorHud && !shouldRenderPets) return;
		GuiGraphicsExtractor g = Utils.graphics();
		g.nextStratum();
		int overlayLeft = screen.leftPos - ARMOR_OVERLAY_OVERHAND_WIDTH;
		int overlayTop = screen.topPos;
		renderHudBackground(overlayLeft, overlayTop);
		if (shouldRenderArmorHud) renderEquipmentGui(overlayLeft, overlayTop, mouseX, mouseY);
		if (shouldRenderPets) renderPets(overlayLeft, overlayTop + PET_OVERLAY_OFFSET_Y, mouseX, mouseY);
	}

	private void renderHudBackground(int overlayLeft, int overlayTop) {
		if (shouldRenderArmorHud) {
			Utils.bindTexture(getCustomEquipmentTexture(shouldRenderPets));
			Utils.color(1, 1, 1, 1);
			Utils.drawTexturedRect(overlayLeft, overlayTop, ARMOR_OVERLAY_WIDTH, ARMOR_OVERLAY_HEIGHT, 0);
		}
		if (shouldRenderPets) {
			Utils.bindTexture(getCustomPetTexture(shouldRenderArmorHud));
			Utils.color(1, 1, 1, 1);
			Utils.drawTexturedRect(overlayLeft, overlayTop + PET_OVERLAY_OFFSET_Y, PET_OVERLAY_WIDTH, PET_OVERLAY_HEIGHT, 0);
		}
	}

	private void renderEquipmentGui(int overlayLeft, int overlayTop, int mouseX, int mouseY) {
		List<String> tooltipToDisplay = new ArrayList<>();
		drawSlot(slot1, overlayLeft + 8, overlayTop + EQUIPMENT_SLOT_OFFSET_Y, mouseX, mouseY, tooltipToDisplay);
		drawSlot(slot2, overlayLeft + 8, overlayTop + EQUIPMENT_SLOT_OFFSET_Y + 18, mouseX, mouseY, tooltipToDisplay);
		drawSlot(slot3, overlayLeft + 8, overlayTop + EQUIPMENT_SLOT_OFFSET_Y + 36, mouseX, mouseY, tooltipToDisplay);
		drawSlot(slot4, overlayLeft + 8, overlayTop + EQUIPMENT_SLOT_OFFSET_Y + 54, mouseX, mouseY, tooltipToDisplay);

		if (slot1 == null) {
			Utils.bindTexture(QUESTION_MARK);
			Utils.color(1, 1, 1, 1);
			for (int i = 0; i < 4; i++) {
				Utils.drawTexturedRect(overlayLeft + 8, overlayTop + EQUIPMENT_SLOT_OFFSET_Y + 18 * i, 16, 16, 0);
			}
			tooltipToDisplay = new ArrayList<>(Arrays.asList(
				"\u00a7cWarning",
				"\u00a7aYou need to open /equipment",
				"\u00a7ato cache your armour"
			));
		}

		if (!tooltipToDisplay.isEmpty() &&
			Utils.isWithinRect(mouseX, mouseY, overlayLeft, overlayTop, ARMOR_OVERLAY_OVERHAND_WIDTH, ARMOR_OVERLAY_HEIGHT)) {
			Utils.graphics().nextStratum();
			Utils.drawHoveringText(tooltipToDisplay, mouseX - calculateTooltipXOffset(tooltipToDisplay), mouseY);
		}
	}

	private void drawSlot(ItemStack stack, int x, int y, int mouseX, int mouseY, List<String> tooltip) {
		if (stack == null) return;
		Utils.drawItemStack(stack, x, y, true);
		if (Utils.isWithinRect(mouseX, mouseY, x, y, 16, 16)) {
			drawHoverOverlay(x, y);
			List<String> tt = SearchOverlayScreen.tooltipOf(stack);
			if (shouldShowEquipmentTooltip(tt)) tooltip.addAll(tt);
		}
	}

	private void renderPets(int overlayLeft, int overlayTop, int mouseX, int mouseY) {
		if (petStack == null) return;
		Utils.drawItemStack(petStack, overlayLeft + 8, overlayTop + 8, true);
		if (Utils.isWithinRect(mouseX, mouseY, overlayLeft + 8, overlayTop + 8, 16, 16)) {
			drawHoverOverlay(overlayLeft + 8, overlayTop + 8);
			if (!NotEnoughUpdates.INSTANCE.config.petOverlay.hidePetTooltip) {
				List<String> tooltipToDisplay = SearchOverlayScreen.tooltipOf(petStack);
				Utils.graphics().nextStratum();
				Utils.drawHoveringText(tooltipToDisplay, mouseX - calculateTooltipXOffset(tooltipToDisplay), mouseY);
			}
		}
	}

	private void drawHoverOverlay(int x, int y) {
		Utils.graphics().fill(x, y, x + 16, y + 16, 0x80FFFFFF);
	}

	/** Apercu dans l'editeur de boutons d'inventaire. */
	public void renderPreviewArmorHud(int guiLeft, int guiTop) {
		if (!NotEnoughUpdates.INSTANCE.config.customArmour.enableArmourHud) return;
		Utils.bindTexture(getCustomEquipmentTexture(shouldRenderPets));
		Utils.color(1, 1, 1, 1);
		Utils.drawTexturedRect(guiLeft - ARMOR_OVERLAY_OVERHAND_WIDTH, guiTop, ARMOR_OVERLAY_WIDTH, ARMOR_OVERLAY_HEIGHT, 0);
	}

	public void renderPreviewPetInvHud(int guiLeft, int guiTop) {
		if (!NotEnoughUpdates.INSTANCE.config.petOverlay.petInvDisplay) return;
		Utils.bindTexture(getCustomPetTexture(shouldRenderArmorHud));
		Utils.color(1, 1, 1, 1);
		Utils.drawTexturedRect(guiLeft - ARMOR_OVERLAY_OVERHAND_WIDTH, guiTop + PET_OVERLAY_OFFSET_Y, PET_OVERLAY_WIDTH, PET_OVERLAY_HEIGHT, 0);
	}

	// ------------------------------------------------------------------ donnees

	private ItemStack getRepoPetStack() {
		PetInfoOverlay.Pet currentPet = PetInfoOverlay.getCurrentPet();
		if (currentPet == null) return null;
		ItemStack item = NotEnoughUpdates.INSTANCE.manager.createItem(currentPet.getPetId(true));
		if (item == null) item = NotEnoughUpdates.INSTANCE.manager.createItem(currentPet.getPetId(false));
		return item;
	}

	private void updateGuiInfo(Screen screen) {
		if (getWardrobeSlot(10) != null) {
			slot1 = getWardrobeSlot(10);
			slot2 = getWardrobeSlot(19);
			slot3 = getWardrobeSlot(28);
			slot4 = getWardrobeSlot(37);
		}

		if ((screen instanceof ContainerScreen || screen instanceof InventoryScreen) &&
			NotEnoughUpdates.INSTANCE.config.petOverlay.petInvDisplay) {
			petStack = getRepoPetStack();
		}

		if (!(screen instanceof InventoryScreen)
			|| !NotEnoughUpdates.INSTANCE.config.misc.hidePotionEffect
			|| !NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
			shouldRenderPets = shouldRenderArmorHud = false;
			return;
		}
		shouldRenderPets = NotEnoughUpdates.INSTANCE.config.petOverlay.petInvDisplay && petStack != null;
		// Panneau d equipement desactive a la demande de l utilisateur (le familier reste affiche).
		shouldRenderArmorHud = false;
	}

	private ItemStack getWardrobeSlot(int armourSlot) {
		if (SBInfo.getInstance().currentProfile == null) return null;
		if (!Objects.equals(SBInfo.getInstance().currentProfile, lastProfile)) {
			lastProfile = SBInfo.getInstance().currentProfile;
			slot1 = null;
			slot2 = null;
			slot3 = null;
			slot4 = null;
		}
		NEUConfig.HiddenProfileSpecific profileSpecific = NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		if (profileSpecific == null) return null;

		profileCache.putIfAbsent(lastProfile, new HashMap<>());
		Map<Integer, ItemStack> cache = profileCache.get(lastProfile);

		if (isInNamedGui("Your Equipment")) {
			ItemStack itemStack = getChestSlotsAsItemStack(armourSlot);
			if (itemStack != null) {
				profileSpecific.savedEquipment.put(armourSlot, enrichItemStack(itemStack));
				cache.put(armourSlot, itemStack);
				return itemStack;
			}
		} else if (profileSpecific.savedEquipment.containsKey(armourSlot)) {
			if (cache.containsKey(armourSlot)) return cache.get(armourSlot);
			JsonObject jsonObject = profileSpecific.savedEquipment.get(armourSlot);
			if (jsonObject != null) {
				ItemStack result = NotEnoughUpdates.INSTANCE.manager.jsonToStack(jsonObject.getAsJsonObject(), false);
				cache.put(armourSlot, result);
				return result;
			}
		}
		return null;
	}

	private JsonObject enrichItemStack(ItemStack itemStack) {
		JsonObject itemToSave = NotEnoughUpdates.INSTANCE.manager.getJsonForItem(itemStack);
		if (!itemToSave.has("internalname")) itemToSave.add("internalname", new JsonPrimitive("_"));
		return itemToSave;
	}

	private boolean isInNamedGui(String guiName) {
		Screen screen = Minecraft.getInstance().gui.screen();
		if (screen instanceof ContainerScreen chest) {
			wardrobeOpen = chest.getTitle().getString().contains(guiName);
		}
		if (screen instanceof InventoryScreen) wardrobeOpen = false;
		return wardrobeOpen;
	}

	private ItemStack getChestSlotsAsItemStack(int slot) {
		if (Minecraft.getInstance().gui.screen() instanceof ContainerScreen chest) {
			ItemStack stack = chest.getMenu().getSlot(slot).getItem();
			return stack.isEmpty() ? null : stack;
		}
		return null;
	}

	private boolean shouldShowEquipmentTooltip(List<String> toolTip) {
		return !toolTip.isEmpty() && !Utils.cleanColour(toolTip.get(0)).contains("Empty Equipment Slot");
	}

	private int calculateTooltipXOffset(List<String> tooltipToDisplay) {
		int offset = 0;
		if (tooltipToDisplay != null) {
			for (String line : tooltipToDisplay) {
				int lineWidth = io.github.moulberry.notenoughupdates.compat.FontRenderer.INSTANCE.getStringWidth(line);
				if (lineWidth > offset) offset = lineWidth;
			}
		}
		return offset + 20;
	}
}
