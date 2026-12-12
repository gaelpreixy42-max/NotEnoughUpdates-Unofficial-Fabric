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

package io.github.moulberry.notenoughupdates.miscgui.hex;

import com.google.common.collect.Lists;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.*;
import io.github.moulberry.notenoughupdates.core.GlScissorStack;
import io.github.moulberry.notenoughupdates.core.GuiElementTextField;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import io.github.moulberry.notenoughupdates.core.util.lerp.LerpingFloat;
import io.github.moulberry.notenoughupdates.core.util.lerp.LerpingInteger;
import io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking;
import io.github.moulberry.notenoughupdates.miscgui.util.OrbDisplay;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.apache.commons.lang3.text.WordUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GuiCustomHex {
	private static final GuiCustomHex INSTANCE = new GuiCustomHex();
	private static final Identifier TEXTURE = Identifier.parse("notenoughupdates:custom_enchant_gui.png");
	private static final Identifier ENCHANTMENT_TABLE_BOOK_TEXTURE =
		Identifier.parse("minecraft:textures/entity/enchantment/enchanting_table_book.png");

	private BookModel bookModel;
	private AbstractContainerScreen<?> screen;
	private int pendingPriceSlot = -1;
	private long pendingPriceTime = 0;

	private static final Pattern XP_COST_PATTERN = Pattern.compile("(\\d+) Exp Levels");
	private static final Pattern ENCHANT_LEVEL_PATTERN = Pattern.compile("(.*)_(.*)");
	private static final Pattern ENCHANT_NAME_PATTERN = Pattern.compile("([^IVX]*) ([IVX]*)");

	public class Enchantment {
		public int slotIndex;
		public String enchantName;
		public String enchId;
		public List<String> displayLore;
		public int level;
		public int xpCost = -1;
		public boolean overMaxLevel = false;
		public boolean conflicts = false;
		public int price = -1;

		public Enchantment(
			int slotIndex, String enchantName, String enchId, List<String> displayLore, int level,
			boolean useMaxLevelForCost, boolean checkConflicts
		) {
			this.slotIndex = slotIndex;
			this.enchantName = enchantName;
			this.enchId = enchId;
			this.displayLore = displayLore;
			this.level = level;
			boolean isUlt = false;
			for (String lore : displayLore) {
				if (lore.contains("§l")) {
					isUlt = true;
					break;
				}
			}
			JsonObject bazaarInfo = NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(
				(isUlt ? "ULTIMATE_" : "") + enchId.toUpperCase(Locale.ROOT) + ";" + level);
			if (bazaarInfo != null && bazaarInfo.get("curr_buy") != null) {
				this.price = bazaarInfo.get("curr_buy").getAsInt();
			}
			this.enchId = ItemUtils.fixEnchantId(this.enchId, true);

			if (Constants.ENCHANTS != null) {
				if (checkConflicts && Constants.ENCHANTS.has("enchant_pools")) {
					JsonArray pools = Constants.ENCHANTS.getAsJsonArray("enchant_pools");
					out:
					for (int i = 0; i < pools.size(); i++) {
						JsonArray pool = pools.get(i).getAsJsonArray();

						boolean hasThis = false;
						boolean hasApplied = false;

						for (int j = 0; j < pool.size(); j++) {
							String enchIdPoolElement = pool.get(j).getAsString();
							if (this.enchId.equalsIgnoreCase(enchIdPoolElement)) {
								hasThis = true;
							} else if (playerEnchantIds.containsKey(enchIdPoolElement)) {
								hasApplied = true;
							}
							if (hasThis && hasApplied) {
								this.conflicts = true;
								break out;
							}
						}
					}
				}

				if (level >= 1 && Constants.ENCHANTS.has("enchants_xp_cost")) {
					JsonObject allCosts = Constants.ENCHANTS.getAsJsonObject("enchants_xp_cost");
					JsonObject maxLevel = null;
					if (NotEnoughUpdates.INSTANCE.config.enchantingSolvers.maxEnchLevel && Constants.ENCHANTS.has(
						"max_xp_table_levels")) {
						maxLevel = Constants.ENCHANTS.getAsJsonObject("max_xp_table_levels");
					}

					if (allCosts.has(this.enchId)) {
						JsonArray costs = allCosts.getAsJsonArray(this.enchId);

						if (costs.size() >= 1) {
							if (useMaxLevelForCost) {
								int cost =
									(maxLevel != null && maxLevel.has(this.enchId) ? maxLevel.get(this.enchId).getAsInt() : costs.size());
								this.xpCost = costs.get(cost - 1).getAsInt();
							} else if (level - 1 < costs.size()) {
								this.xpCost = costs.get(level - 1).getAsInt();
							} else {
								overMaxLevel = true;
							}
						}
					}

				}
			}
			for (String line : this.displayLore) {
				Matcher matcher = XP_COST_PATTERN.matcher(Utils.cleanColour(line));
				if (matcher.find()) {
					this.xpCost = Integer.parseInt(matcher.group(1));
				}
			}
		}
	}

	public OrbDisplay orbDisplay = new OrbDisplay();

	private int guiLeft;
	private int guiTop;
	private boolean shouldOverrideFast = false;
	private boolean shouldOverrideET = false;
	private boolean shouldOverrideGemstones = false;
	private boolean shouldOverrideXp = false;
	public float pageOpen;
	public float pageOpenLast;
	public float pageOpenRandom;
	public float pageOpenVelocity;
	public float bookOpen;
	public float bookOpenLast;

	private int currentPage;
	private int expectedMaxPage;

	private boolean isScrollingLeft = true;

	private HexStack enchantingItem = null;

	private int removingEnchantPlayerLevel = -1;

	private final GuiElementTextField searchField = new GuiElementTextField("", GuiElementTextField.SCISSOR_TEXT);

	private final HashMap<String, Integer> playerEnchantIds = new HashMap<>();

	private boolean searchRemovedFromApplicable = false;
	private boolean searchRemovedFromRemovable = false;
	private final List<Enchantment> applicable = new ArrayList<>();
	private final List<Enchantment> removable = new ArrayList<>();

	private final List<HexItem> applicableItem = new ArrayList<>();
	private final List<HexItem> removableItem = new ArrayList<>();
	private final HashMap<Integer, Enchantment> enchanterEnchLevels = new HashMap<>();
	private final HashMap<Integer, HexItem> enchanterItemLevels = new HashMap<>();
	private Enchantment enchanterCurrentEnch = null;
	private HexItem enchanterCurrentItem = null;

	public Random random = new Random();

	private EnchantState currentState = EnchantState.NO_ITEM;
	private EnchantState lastState = EnchantState.NO_ITEM;

	private final LerpingInteger leftScroll = new LerpingInteger(0, 150);
	private final LerpingInteger rightScroll = new LerpingInteger(0, 150);

	private final LerpingFloat arrowAmount = new LerpingFloat(0, 100);

	private static final int X_SIZE = 364;
	private static final int Y_SIZE = 215;

	private int clickedScrollOffset = -1;
	private boolean isClickedScrollLeft = true;

	private boolean isChangingEnchLevel = false;

	private long cancelButtonAnimTime = 0;
	private long confirmButtonAnimTime = 0;

	public static GuiCustomHex getInstance() {
		return INSTANCE;
	}

	public boolean shouldOverride(AbstractContainerScreen<?> container) {
		String containerName = container instanceof ContainerScreen
			? Utils.cleanColour(container.getTitle().getString()) : null;
		if (containerName != null) screen = container;
		if (containerName == null) {
			shouldOverrideET = false;
			shouldOverrideFast = false;
			shouldOverrideGemstones = false;
			shouldOverrideXp = false;
			searchField.setText("");
			return false;
		}
		boolean config = NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enableHexGUI;
		final List<String> gemList = new ArrayList<>(Arrays.asList(
			"\u2764",
			"\u2748",
			"\u270e",
			"\u2618",
			"\u2e15",
			"\u2727",
			"\u2741",
			"\u2742"
		));
		shouldOverrideFast = config &&
			(containerName.length() >= 7 && Objects.equals("The Hex", containerName.substring(0, "The Hex".length()))) &&
			NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard();

		shouldOverrideET = config &&
			(containerName.length() >= 12 && Objects.equals(
				"Enchant Item",
				containerName.substring(0, "Enchant Item".length())
			)) && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard();

		shouldOverrideGemstones = config &&
			(containerName.length() >= 12 && Objects.equals(
				"Gemstones ➜",
				containerName.substring(0, "Gemstones ➜".length())
			)) && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard();
		if (shouldOverrideGemstones) {
			for (String string : gemList) {
				if (containerName.contains(string)) {
					shouldOverrideGemstones = false;
					break;
				}
			}
		}

		shouldOverrideXp = config &&
			(containerName.length() >= 21 && Objects.equals(
				"Bottles of Enchanting",
				containerName.substring(0, "Bottles of Enchanting".length())
			)) &&
			NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard();
		HexChest cc = new HexChest();
		HexStack hexStack = cc.stack(50);
		HexStack bookStack = cc.stack(32);
		if (bookStack != null && bookStack.is("book")) {
			shouldOverrideGemstones = false;
		}
		if (hexStack != null && hexStack.is("experience_bottle"))
			return (shouldOverrideET || shouldOverrideFast);
		if (!shouldOverrideFast && !shouldOverrideET && !shouldOverrideGemstones && !shouldOverrideXp) {
			currentState = EnchantState.NO_ITEM;
			applicable.clear();
			removable.clear();
			applicableItem.clear();
			removableItem.clear();
			expectedMaxPage = 1;
			enchanterCurrentItem = null;
			searchField.setText("");
		}
		return (shouldOverrideFast || shouldOverrideGemstones || shouldOverrideXp);
	}

	private int tickCounter = 0;

	public void tick(String containerName) {
		if (containerName.equals("The Hex")) {
			currentState = EnchantState.HAS_ITEM_IN_HEX;
			tickHex();
		} else if (containerName.contains("Enchant Item")) {
			tickEnchants();
		} else if (containerName.contains("Books") || containerName.contains("Modifiers") || containerName.contains(
			"Reforges") || containerName.contains("Item Upgrades") || containerName.equals("Bottles of Enchanting")) {
			tickBooks();
		} else if (containerName.contains("Gemstones")) {
			tickGemstones();
		} else {
			tickBooks();
		}
	}

	private void tickEnchants() {
		HexChest cc = new HexChest();

		//HexStack hexStack = cc.stack(12);
		HexStack enchantingItemStack = cc.stack(19);
		//HexStack stack = cc.stack(23);
		HexStack hopperStack = cc.stack(51);

		int lastPage = currentPage;

		this.lastState = currentState;

		if (hopperStack != null && !hopperStack.is("hopper") &&
			enchantingItem != null) {
			currentState = EnchantState.ADDING_ENCHANT;
		} else if (enchantingItemStack == null) {
			if (currentState == EnchantState.SWITCHING_DONT_UPDATE || currentState == EnchantState.NO_ITEM) {
				currentState = EnchantState.NO_ITEM;
			} else {
				currentState = EnchantState.SWITCHING_DONT_UPDATE;
			}
		} else {
			HexStack sanityCheckStack = cc.stack(12);
			if (sanityCheckStack == null || sanityCheckStack.is("enchanted_book")) {
				currentState = EnchantState.HAS_ITEM;
				enchantingItem = enchantingItemStack;
			} else {
				currentState = EnchantState.SWITCHING_DONT_UPDATE;
			}
		}

		if (currentState == EnchantState.HAS_ITEM) {
			HexStack pageUpStack = cc.stack(17);
			HexStack pageDownStack = cc.stack(35);
			if (pageUpStack != null && pageDownStack != null) {
				currentPage = 0;
				boolean upIsGlass = pageUpStack.is("stained_glass_pane");
				boolean downIsGlass = pageDownStack.is("stained_glass_pane");
				int page = -1;

				expectedMaxPage = 1;
				if (!downIsGlass) {
					try {
						page = pageDownStack.pageNumber() - 1;
						expectedMaxPage = page + 1;
					} catch (Exception ignored) {
					}
				}
				if (page == -1 && !upIsGlass) {
					try {
						page = pageUpStack.pageNumber() + 1;
						expectedMaxPage = page;
					} catch (Exception ignored) {
					}
				}
				if (page == -1) {
					currentPage = 1;
				} else {
					currentPage = page;
				}
			}
		}

		orbDisplay.physicsTickOrbs();

		if (++tickCounter >= 20) {
			tickCounter = 0;
		}

		boolean updateItems = tickCounter == 0;

		if (currentState == EnchantState.ADDING_ENCHANT) {
			if (arrowAmount.getTarget() != 1) {
				arrowAmount.setTarget(1);
				arrowAmount.resetTimer();
			}
		} else {
			if (arrowAmount.getTarget() != 0) {
				arrowAmount.setTarget(0);
				arrowAmount.resetTimer();
			}
		}

		// Set<EnchantState> allowedSwitchStates = Sets.newHashSet(EnchantState.ADDING_ENCHANT, EnchantState.HAS_ITEM, EnchantState.SWITCHING_DONT_UPDATE);
		if (lastState != currentState || lastPage != currentPage) {
			// if (!allowedSwitchStates.contains(lastState) || !allowedSwitchStates.contains(currentState)) {
			leftScroll.setValue(0);
			rightScroll.setValue(0);
			// }
			updateItems = true;
		}

		if (updateItems && currentState != EnchantState.SWITCHING_DONT_UPDATE) {
			enchanterEnchLevels.clear();

			if (enchantingItem != null) {
				playerEnchantIds.clear();
				NBTTagCompound tag = enchantingItem.getTagCompound();
				if (tag != null) {
					NBTTagCompound ea = tag.getCompoundTag("ExtraAttributes");
					if (ea != null) {
						NBTTagCompound enchantments = ea.getCompoundTag("enchantments");
						if (enchantments != null) {
							for (String enchId : enchantments.getKeySet()) {
								playerEnchantIds.put(enchId, enchantments.getInteger(enchId));
							}
						}
					}
				}
			}

			if (currentState == EnchantState.ADDING_ENCHANT) {
				removingEnchantPlayerLevel = -1;
				boolean updateLevel = enchanterCurrentEnch == null;
				boolean hasXpBottle = false;
				for (int i = 0; i < 27; i++) {
					int slotIndex = 9 + i;
					HexStack book = cc.stack(slotIndex);
					HexStack xpBottle = cc.stack(50);
					if (!hasXpBottle && xpBottle != null &&
						xpBottle.is("experience_bottle")) {
						String name = "Buy Xp Bottles";
						String id = "XP_BOTTLE";
						Enchantment xpBottleEnch = new Enchantment(50, name, id,
							xpBottle.raw(), 1, true, false
						);
						boolean hasHasXpBottle = false;
						for (Enchantment ench : applicable) {
							if (ench.enchId.equals("XP_BOTTLE")) {
								hasHasXpBottle = true;
								break;
							}
						}
						if (!hasHasXpBottle) applicable.add(xpBottleEnch);
						hasXpBottle = true;
					}
					if (book != null && book.is("enchanted_book")) {
						NBTTagCompound tagBook = book.getTagCompound();
						if (tagBook != null) {
							NBTTagCompound ea = tagBook.getCompoundTag("ExtraAttributes");
							if (ea != null) {
								NBTTagCompound enchantments = ea.getCompoundTag("enchantments");
								if (enchantments != null) {
									String enchId = Utils
										.cleanColour(book.getDisplayName())
										.toLowerCase(Locale.ROOT)
										.replace(" ", "_")
										.replace("-", "_")
										.replaceAll("[^a-z_]", "");
									String name = Utils.cleanColour(book.getDisplayName());
									int enchLevel = -1;
									if (name.equalsIgnoreCase("Bane of Arthropods")) {
										name = "Bane of Arth.";
									} else if (name.equalsIgnoreCase("Projectile Protection")) {
										name = "Projectile Prot";
									} else if (name.equalsIgnoreCase("Blast Protection")) {
										name = "Blast Prot";
									} else if (name.equalsIgnoreCase("Turbo-Mushrooms")) {
										name = "Turbo-Mush";
									}
									Matcher levelMatcher = ENCHANT_LEVEL_PATTERN.matcher(enchId);
									if (levelMatcher.matches()) {
										enchLevel = Utils.parseRomanNumeral(levelMatcher.group(2).toUpperCase(Locale.ROOT));
										enchId = levelMatcher.group(1);
									}
									Enchantment enchantment = new Enchantment(slotIndex, name, enchId,
										book.raw(), enchLevel, false, true
									);
									int index = 0;
									for (String lore : enchantment.displayLore) {
										if (lore.contains("N/A") && enchantment.price > 0) {
											String price = StringUtils.formatNumber(enchantment.price);
											enchantment.displayLore.set(index, "\u00a76" + price + ".0 Coins");
										}
										if (lore.contains("Loading...")) {
											if (enchantment.price > 0) {
												enchantment.displayLore.set(index, "\u00a7eClick to buy on the Bazaar!");
											} else {
												enchantment.displayLore.set(index, "\u00a7cNot enough supply on the Bazaar!");
											}
										}
										index++;
									}
									enchantment.displayLore.remove(0);

									if (removingEnchantPlayerLevel == -1 && playerEnchantIds.containsKey(enchId)) {
										removingEnchantPlayerLevel = playerEnchantIds.get(enchId);
									}

									if (removingEnchantPlayerLevel >= 0 && enchantment.level < removingEnchantPlayerLevel) {
										continue;
									}

									boolean aboveMaxLevelFromEt = false;
									if (NotEnoughUpdates.INSTANCE.config.enchantingSolvers.maxEnchLevel && Constants.ENCHANTS != null) {
										JsonObject maxLevel = null;
										if (Constants.ENCHANTS.has("max_xp_table_levels")) {
											maxLevel = Constants.ENCHANTS.getAsJsonObject("max_xp_table_levels");
										}
										if (maxLevel != null && maxLevel.has(enchId)) {
											if (enchantment.level > maxLevel.get(enchId).getAsInt()) {
												aboveMaxLevelFromEt = true;
											}
										}
									}

									if (enchanterCurrentEnch == null) {
										enchanterCurrentEnch = enchantment;
									} else if (updateLevel) {
										if (removingEnchantPlayerLevel < 0 && enchantment.level > enchanterCurrentEnch.level &&
											!aboveMaxLevelFromEt) {
											enchanterCurrentEnch = enchantment;
										} else if (removingEnchantPlayerLevel >= 0 && enchantment.level < enchanterCurrentEnch.level) {
											enchanterCurrentEnch = enchantment;
										}
									}

									enchanterEnchLevels.put(enchantment.level, enchantment);
								}
							}
						}
					}
				}
				if (enchanterCurrentEnch != null && removingEnchantPlayerLevel >= 0) {
					for (String line : enchanterCurrentEnch.displayLore) {
						Matcher matcher = XP_COST_PATTERN.matcher(Utils.cleanColour(line));
						if (matcher.find()) {
							enchanterCurrentEnch.xpCost = Integer.parseInt(matcher.group(1));
						}
					}
				}
			} else {
				isChangingEnchLevel = false;
				enchanterCurrentEnch = null;

				searchRemovedFromRemovable = false;
				searchRemovedFromApplicable = false;
				applicable.clear();
				removable.clear();
				boolean hasXpBottle = false;
				if (currentState == EnchantState.HAS_ITEM) {
					for (int i = 0; i < 15; i++) {
						int slotIndex = 12 + (i % 5) + (i / 5) * 9;
						HexStack book = cc.stack(slotIndex);
						HexStack xpBottle = cc.stack(50);
						if (!hasXpBottle && xpBottle != null &&
							xpBottle.is("experience_bottle")) {
							String name = "Buy Xp Bottles";
							String id = "XP_BOTTLE";
							Enchantment xpBottleEnch = new Enchantment(50, name, id,
								xpBottle.raw(), 1, true, false
							);
							applicable.add(xpBottleEnch);
							hasXpBottle = true;
						}
						if (book != null) {
							NBTTagCompound tagBook = book.getTagCompound();
							if (tagBook != null) {
								NBTTagCompound ea = tagBook.getCompoundTag("ExtraAttributes");
								if (ea != null) {
									NBTTagCompound enchantments = ea.getCompoundTag("enchantments");
									if (enchantments != null) {
										String enchId = Utils
											.cleanColour(book.getDisplayName())
											.toLowerCase(Locale.ROOT)
											.replace(" ", "_")
											.replace("-", "_")
											.replaceAll("[^a-z_]", "");
										if (enchId.equalsIgnoreCase("_")) continue;
										enchId = ItemUtils.fixEnchantId(enchId, true);
										String name = Utils.cleanColour(book.getDisplayName());

										if (searchField.getText().trim().isEmpty() ||
											name.toLowerCase(Locale.ROOT).contains(searchField.getText().trim().toLowerCase(Locale.ROOT))) {
											if (name.equalsIgnoreCase("Bane of Arthropods")) {
												name = "Bane of Arth.";
											} else if (name.equalsIgnoreCase("Projectile Protection")) {
												name = "Projectile Prot";
											} else if (name.equalsIgnoreCase("Blast Protection")) {
												name = "Blast Prot";
											} else if (name.equalsIgnoreCase("Turbo-Mushrooms")) {
												name = "Turbo-Mush";
											}
											Matcher nameMatcher = ENCHANT_NAME_PATTERN.matcher(name);
											if (nameMatcher.matches()) {
												name = nameMatcher.group(1);
											}

											if (playerEnchantIds.containsKey(enchId)) {
												Enchantment enchantment = new Enchantment(slotIndex, name, enchId,
													book.raw(), playerEnchantIds.get(enchId), false, false
												);
												if (!enchantment.overMaxLevel) {
													removable.add(enchantment);
												}
											} else {
												Enchantment enchantment = new Enchantment(slotIndex, name, enchId,
													book.raw(), 1, true, true
												);
												applicable.add(enchantment);
											}
										} else {
											if (playerEnchantIds.containsKey(enchId)) {
												searchRemovedFromRemovable = true;
											} else {
												searchRemovedFromApplicable = true;
											}
										}

									}
								}
							}
						}
					}
					NEUConfig cfg = NotEnoughUpdates.INSTANCE.config;
					int mult = cfg.enchantingSolvers.enchantOrdering == 0 ? 1 : -1;
					Comparator<Enchantment> comparator = cfg.enchantingSolvers.enchantSorting == 0 ?
						Comparator.comparingInt(e -> mult * e.xpCost) :
						(c1, c2) -> mult *
							c1.enchId.toLowerCase(Locale.ROOT).compareTo(c2.enchId.toLowerCase(Locale.ROOT));
					removable.sort(comparator);
					applicable.sort(comparator);
				}
			}
		}

		//Update book model state
		if (lastState != currentState) {
			do {
				this.pageOpenRandom += (float) (this.random.nextInt(4) - this.random.nextInt(4));

			} while (!(this.pageOpen > this.pageOpenRandom + 1.0F) && !(this.pageOpen < this.pageOpenRandom - 1.0F));
		}

		this.pageOpenLast = this.pageOpen;
		this.bookOpenLast = this.bookOpen;

		if (currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT) {
			this.bookOpen += 0.2F;
		} else {
			this.bookOpen -= 0.2F;
		}

		this.bookOpen = MathHelper.clamp_float(this.bookOpen, 0.0F, 1.0F);
		float f1 = (this.pageOpenRandom - this.pageOpen) * 0.4F;
		f1 = MathHelper.clamp_float(f1, -0.2F, 0.2F);
		this.pageOpenVelocity += (f1 - this.pageOpenVelocity) * 0.9F;
		this.pageOpen += this.pageOpenVelocity;
	}

	private void tickBooks() {
		HexChest cc = new HexChest();

		HexStack enchantingItemStack = cc.stack(19);
		HexStack anvilStack = cc.stack(28);

		this.lastState = currentState;

		if (anvilStack != null && anvilStack.is("anvil") &&
			currentState != EnchantState.ADDING_BOOK) {
			currentState = EnchantState.HAS_ITEM_IN_BOOKS;
			enchantingItem = enchantingItemStack;
		} else if (currentState == EnchantState.HAS_ITEM_IN_BOOKS && enchantingItem == null &&
			enchantingItemStack != null) {
			enchantingItem = enchantingItemStack;
		} else if (anvilStack != null && anvilStack.is("enchanting_table") &&
			currentState != EnchantState.ADDING_BOOK) {
			currentState = EnchantState.HAS_ITEM_IN_BOOKS;
			enchantingItem = enchantingItemStack;
		}

		orbDisplay.physicsTickOrbs();

		if (++tickCounter >= 20) {
			tickCounter = 0;
		}

		if (currentState == EnchantState.ADDING_BOOK) {
			if (arrowAmount.getTarget() != 1) {
				arrowAmount.setTarget(1);
				arrowAmount.resetTimer();
			}
		} else {
			if (arrowAmount.getTarget() != 0) {
				arrowAmount.setTarget(0);
				arrowAmount.resetTimer();
			}
		}

		if (currentState == EnchantState.HAS_ITEM_IN_BOOKS) {
			HexStack pageUpStack = cc.stack(17);
			HexStack pageDownStack = cc.stack(35);
			if (pageUpStack != null && pageDownStack != null) {
				currentPage = 0;
				boolean upIsGlass = pageUpStack.is("stained_glass_pane");
				boolean downIsGlass = pageDownStack.is("stained_glass_pane");
				int page = -1;

				expectedMaxPage = 1;
				if (!downIsGlass) {
					try {
						page = pageDownStack.pageNumber() - 1;
						expectedMaxPage = page + 1;
					} catch (Exception ignored) {
					}
				}
				if (page == -1 && !upIsGlass) {
					try {
						page = pageUpStack.pageNumber() + 1;
						expectedMaxPage = page;
					} catch (Exception ignored) {
					}
				}
				if (page == -1) {
					currentPage = 1;
				} else {
					currentPage = page;
				}
			}
		}

		isChangingEnchLevel = false;

		searchRemovedFromRemovable = false;
		searchRemovedFromApplicable = false;
		if (applicableItem.size() < 6) leftScroll.setValue(0);
		applicableItem.clear();
		removableItem.clear();
		if (currentState == EnchantState.HAS_ITEM_IN_BOOKS || currentState == EnchantState.ADDING_BOOK) {
			boolean hasRandomReforge = false;
			for (int i = 0; i < 15; i++) {
				int slotIndex = 12 + (i % 5) + (i / 5) * 9;
				HexStack book = cc.stack(slotIndex);
				HexStack randomReforge = cc.stack(48);
				if (!hasRandomReforge && randomReforge != null &&
					randomReforge.is("anvil")) {
					String name = Utils.cleanColour(randomReforge.getDisplayName());
					String id = Utils.cleanColour(randomReforge.getDisplayName());
					if (name.equals("Convert to Dungeon Item")) {
						name = "Dungeonize Item";
						id = "CONVERT_TO_DUNGEON";
					} else if (name.equals("Random Basic Reforge")) {
						name = "Basic Reforge";
						id = "RANDOM_REFORGE";
					}
					HexItem reforgeItem = new HexItem(48, name, id,
						randomReforge.raw(), true, true
					);
					boolean hasAdded = false;
					for (String lore : reforgeItem.displayLore) {
						if (lore.contains("This item is already a Dungeon")) {
							removableItem.add(reforgeItem);
							hasAdded = true;
							break;
						}
					}
					if (!hasAdded) applicableItem.add(reforgeItem);
					hasRandomReforge = true;
				}
				if (book != null) {
					NBTTagCompound tagBook = book.getTagCompound();
					if (tagBook != null) {
						NBTTagCompound ea = tagBook.getCompoundTag("ExtraAttributes");
						if (ea != null) {
							NBTTagCompound enchantments = ea.getCompoundTag("enchantments");
							if (enchantments != null) {
								String itemId = Utils.cleanColour(book.getDisplayName()).toUpperCase(Locale.ROOT).replace(" ", "_").replace(
									"-",
									"_"
								);
								String name = Utils.cleanColour(book.getDisplayName());
								if (itemId.equalsIgnoreCase("_")) continue;
								if (itemId.equalsIgnoreCase("Item_Maxed_Out")) continue;
								if (searchField.getText().trim().isEmpty() ||
									name.toLowerCase(Locale.ROOT).contains(searchField.getText().trim().toLowerCase(Locale.ROOT))) {
									name = fixName(name);
									/*if (playerEnchantIds.containsKey(itemId)) {
										HexItem item = new HexItem(slotIndex, name, itemId,
											book.raw(), false, false
										);
										if (!item.overMaxLevel) {
											removableItem.add(item);
										}
										enchanterItemLevels.put(item.level, item);
									} else */
									{
										HexItem item = new HexItem(slotIndex, name, itemId,
											book.raw(), true, true
										);
										enchanterItemLevels.put(item.level, item);
										if (item.itemType != ItemType.UNKNOWN) {
											int potatoCount = 0;
											int killCount = 0;
											int warCount = 0;
											int ffdCount = 0;
											int recombCount = 0;
											int effLevel = 0;
											int starCount = 0;
											int singularityCount = 0;
											int tunerCount = 0;
											int peaceCount = 0;
											int manaDisintegratorCount = 0;
											boolean shadowWarp = false;
											boolean witherShield = false;
											boolean implosion = false;
											String reforge = "";
											if (enchantingItem != null) {
												NBTTagCompound tagItem = enchantingItem.getTagCompound();
												if (tagItem != null) {
													NBTTagCompound extra = tagItem.getCompoundTag("ExtraAttributes");
													if (extra != null) {
														potatoCount = extra.getInteger("hot_potato_count");
														killCount = extra.getInteger("stats_book");
														warCount = extra.getInteger("art_of_war_count");
														ffdCount = extra.getInteger("farming_for_dummies_count");
														recombCount = extra.getInteger("rarity_upgrades");
														starCount = extra.getInteger("upgrade_level");
														singularityCount = extra.getInteger("wood_singularity_count");
														tunerCount = extra.getInteger("tuned_transmission");
														peaceCount = extra.getInteger("art_of_peace_count");
														manaDisintegratorCount = extra.getInteger("mana_disintegrator_count");
														reforge = extra.getString("modifier");
														NBTTagCompound enchs = extra.getCompoundTag("enchantments");
														NBTTagList scrolls = extra.getTagList("ability_scroll", 8);
														if (enchs != null) {
															effLevel = enchs.getInteger("efficiency");
														}
														if (scrolls != null) {
															for (int index = 0; index < scrolls.tagCount(); index++) {
																if (scrolls.getStringTagAt(index).equals("IMPLOSION_SCROLL")) {
																	implosion = true;
																} else if (scrolls.getStringTagAt(index).equals("SHADOW_WARP_SCROLL")) {
																	shadowWarp = true;
																} else if (scrolls.getStringTagAt(index).equals("WITHER_SHIELD_SCROLL")) {
																	witherShield = true;
																}
															}
														}
													}
												}
											}
											if (item.itemName.length() > 14) item.itemName = item.itemName.substring(0, 14);

											if (item.itemType == ItemType.HOT_POTATO) {
												if (potatoCount < 10) applicableItem.add(item);
												else removableItem.add(item);

											} else if (item.itemType == ItemType.FUMING_POTATO) {
												if (potatoCount >= 10 && potatoCount < 15) applicableItem.add(item);
												else if (potatoCount >= 15) removableItem.add(item);

											} else if (item.itemType == ItemType.BOOK_OF_STATS) {
												if (killCount > 0) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.ART_OF_WAR) {
												if (warCount > 0) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.FARMING_DUMMY) {
												if (ffdCount < 5) applicableItem.add(item);
												else removableItem.add(item);

											} else if (item.itemType == ItemType.RECOMB) {
												if (recombCount > 0) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.SILEX) {
												if (effLevel >= 5 && effLevel < 10) applicableItem.add(item);
												else if (effLevel == 10) removableItem.add(item);

											} else if (item.isPowerScroll()) {
												applicableItem.add(item);

											} else if (item.isMasterStar()) {
												applicableItem.add(item);

											} else if (item.isDungeonStar()) {
												if (starCount >= item.itemType.getStarLevel()) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.WOOD_SINGULARITY) {
												if (singularityCount > 0) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.isHypeScroll()) {
												if (shadowWarp) removableItem.add(item);
												else if (implosion) removableItem.add(item);
												else if (witherShield) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.TUNER) {
												if (tunerCount >= 4) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.REFORGE) {
												if (item.getReforge().equalsIgnoreCase(reforge) && !reforge.equals("")) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.ART_OF_PEACE) {
												if (peaceCount > 0) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.itemType == ItemType.MANA_DISINTEGRATOR) {
												if (manaDisintegratorCount >= 10) removableItem.add(item);
												else applicableItem.add(item);

											} else if (item.isEnrichment()) {
												applicableItem.add(item);

											} else {
												applicableItem.add(item);
											}
										} else {
											applicableItem.add(item);
										}
									}
								} else {
									if (playerEnchantIds.containsKey(itemId)) {
										searchRemovedFromRemovable = true;
									} else {
										searchRemovedFromApplicable = true;
									}
								}
							}
						}
					}
				}
			}
			NEUConfig cfg = NotEnoughUpdates.INSTANCE.config;
			int mult = cfg.enchantingSolvers.enchantOrdering == 0 ? 1 : -1;
			Comparator<HexItem> comparator = cfg.enchantingSolvers.enchantSorting == 0 ?
				Comparator.comparingInt(e -> (int) (mult * e.price)) :
				(c1, c2) -> mult *
					c1.itemId.toLowerCase(Locale.ROOT).compareTo(c2.itemId.toLowerCase(Locale.ROOT));
			removableItem.sort(comparator);
			applicableItem.sort(comparator);
		}
	}

	private void tickHex() {
		HexChest cc = new HexChest();

		HexStack enchantingItemStack = cc.stack(22);
		HexStack glassStack = cc.stack(12);
		//HexStack anvilStack = cc.stack(28);

		this.lastState = currentState;

		if (enchantingItemStack != null) {
			if (glassStack != null && glassStack.is("stained_glass_pane")) {
				if (glassStack.getItemDamage() == 14) {
					currentState = EnchantState.INVALID_ITEM_HEX;
				} else if (glassStack.getItemDamage() == 10) {
					currentState = EnchantState.HAS_ITEM_IN_HEX;
				} else {
					currentState = EnchantState.NO_ITEM_IN_HEX;
				}
				enchantingItem = enchantingItemStack;
			}
		} else {
			currentState = EnchantState.NO_ITEM_IN_HEX;
		}

		orbDisplay.physicsTickOrbs();

		if (++tickCounter >= 20) {
			tickCounter = 0;
		}

		if (currentState == EnchantState.ADDING_BOOK) {
			if (arrowAmount.getTarget() != 1) {
				arrowAmount.setTarget(1);
				arrowAmount.resetTimer();
			}
		} else {
			if (arrowAmount.getTarget() != 0) {
				arrowAmount.setTarget(0);
				arrowAmount.resetTimer();
			}
		}

		isChangingEnchLevel = false;

		searchRemovedFromRemovable = false;
		searchRemovedFromApplicable = false;
		applicableItem.clear();
		removableItem.clear();
		boolean hasHexItem = false;
		if (currentState == EnchantState.HAS_ITEM_IN_HEX) {
			for (int i = 0; i < 9; i++) {
				int slotIndex = 15 + (i % 3) + (i / 3) * 9;
				HexStack book = cc.stack(slotIndex);
				if (!hasHexItem && glassStack != null) {
					HexItem item = new HexItem(slotIndex, "Total Upgrades", "TOTAL_UPGRADES",
						glassStack.raw(), true, true
					);
					removableItem.add(item);
					hasHexItem = true;
				}
				if (book != null) {
					NBTTagCompound tagBook = book.getTagCompound();
					if (tagBook != null) {
						NBTTagCompound ea = tagBook.getCompoundTag("ExtraAttributes");
						if (ea != null) {
							NBTTagCompound enchantments = ea.getCompoundTag("enchantments");
							if (enchantments != null) {
								String itemId = Utils.cleanColour(book.getDisplayName()).toUpperCase(Locale.ROOT).replace(" ", "_").replace(
									"-",
									"_"
								);
								String name = Utils.cleanColour(book.getDisplayName());
								if (itemId.equalsIgnoreCase("_")) continue;
								if (itemId.equalsIgnoreCase("Item_Maxed_Out")) continue;
								if (searchField.getText().trim().isEmpty() ||
									name.toLowerCase(Locale.ROOT).contains(searchField.getText().trim().toLowerCase(Locale.ROOT))) {
									if (name.equalsIgnoreCase("Ultimate Enchantments")) {
										name = "Ult Enchants";
									}
									/*if (playerEnchantIds.containsKey(itemId)) {
										HexItem item = new HexItem(slotIndex, name, itemId,
											book.raw(), false, false
										);
										if (!item.overMaxLevel) {
											removableItem.add(item);
										}
										enchanterItemLevels.put(item.level, item);
									} else */
									{
										HexItem item = new HexItem(slotIndex, name, "HEX_ITEM" + i,
											book.raw(), true, true
										);
										enchanterItemLevels.put(item.level, item);
										applicableItem.add(item);
									}
								} else {
									if (playerEnchantIds.containsKey(itemId)) {
										searchRemovedFromRemovable = true;
									} else {
										searchRemovedFromApplicable = true;
									}
								}
							}
						}
					}
				}
			}
			NEUConfig cfg = NotEnoughUpdates.INSTANCE.config;
			int mult = cfg.enchantingSolvers.enchantOrdering == 0 ? 1 : -1;
			Comparator<HexItem> comparator = cfg.enchantingSolvers.enchantSorting == 0 ?
				Comparator.comparingInt(e -> (int) (mult * e.price)) :
				(c1, c2) -> mult *
					c1.itemId.toLowerCase(Locale.ROOT).compareTo(c2.itemId.toLowerCase(Locale.ROOT));
			removableItem.sort(comparator);
			applicableItem.sort(comparator);
		}
	}

	private void tickGemstones() {
		HexChest cc = new HexChest();

		HexStack enchantingItemStack = cc.stack(19);
		HexStack portalStack = cc.stack(28);

		int lastPage = currentPage;
		this.lastState = currentState;
		if (portalStack != null && portalStack.is("end_portal_frame") &&
			currentState != EnchantState.ADDING_GEMSTONE && !shouldOverrideGemstones &&
			currentState != EnchantState.APPLYING_GEMSTONE) {
			currentState = EnchantState.HAS_ITEM_IN_GEMSTONE;
			enchantingItem = enchantingItemStack;
		} else if (portalStack != null && portalStack.is("end_portal_frame") &&
			shouldOverrideGemstones && currentState != EnchantState.APPLYING_GEMSTONE) {
			currentState = EnchantState.ADDING_GEMSTONE;
		} else if (currentState == EnchantState.HAS_ITEM_IN_GEMSTONE && enchantingItem == null &&
			enchantingItemStack != null) {
			enchantingItem = enchantingItemStack;
		} else if (currentState != EnchantState.APPLYING_GEMSTONE) {
			currentState = EnchantState.HAS_ITEM_IN_GEMSTONE;
		}

		if (currentState == EnchantState.APPLYING_GEMSTONE || currentState == EnchantState.ADDING_GEMSTONE) {
			HexStack pageUpStack = cc.stack(17);
			HexStack pageDownStack = cc.stack(35);
			if (pageUpStack != null && pageDownStack != null) {
				currentPage = 0;
				boolean upIsGlass = pageUpStack.is("stained_glass_pane");
				boolean downIsGlass = pageDownStack.is("stained_glass_pane");
				int page = -1;

				expectedMaxPage = 1;
				if (!downIsGlass) {
					try {
						page = pageDownStack.pageNumber() - 1;
						expectedMaxPage = page + 1;
					} catch (Exception ignored) {
					}
				}
				if (page == -1 && !upIsGlass) {
					try {
						page = pageUpStack.pageNumber() + 1;
						expectedMaxPage = page;
					} catch (Exception ignored) {
					}
				}
				if (page == -1) {
					currentPage = 1;
				} else {
					currentPage = page;
				}
			}
		}

		orbDisplay.physicsTickOrbs();

		if (++tickCounter >= 20) {
			tickCounter = 0;
		}

		if (lastState != currentState || lastPage != currentPage) {
			leftScroll.setValue(0);
			rightScroll.setValue(0);
		}

		if (currentState == EnchantState.APPLYING_GEMSTONE) {
			if (arrowAmount.getTarget() != 1) {
				arrowAmount.setTarget(1);
				arrowAmount.resetTimer();
			}
		} else {
			if (arrowAmount.getTarget() != 0) {
				arrowAmount.setTarget(0);
				arrowAmount.resetTimer();
			}
		}

		isChangingEnchLevel = false;

		searchRemovedFromRemovable = false;
		searchRemovedFromApplicable = false;
		applicableItem.clear();
		removableItem.clear();
		if (isInGemstones()) {
			for (int i = 0; i < 15; i++) {
				int slotIndex = 12 + (i % 5) + (i / 5) * 9;
				HexStack book = cc.stack(slotIndex);
				if (book != null) {
					NBTTagCompound tagBook = book.getTagCompound();
					if (tagBook != null) {
						NBTTagCompound ea = tagBook.getCompoundTag("ExtraAttributes");
						if (ea != null) {
							NBTTagCompound enchantments = ea.getCompoundTag("enchantments");
							if (enchantments != null) {
								String itemId = Utils.cleanColour(book.getDisplayName()).toUpperCase(Locale.ROOT).replace(" ", "_").replace(
									"-",
									"_"
								);
								String name = Utils.cleanColour(book.getDisplayName());
								if (itemId.equalsIgnoreCase("_")) continue;
								if (itemId.equalsIgnoreCase("Item_Maxed_Out")) continue;
								if (searchField.getText().trim().isEmpty() ||
									name.toLowerCase(Locale.ROOT).contains(searchField.getText().trim().toLowerCase(Locale.ROOT))) {
									/*if (playerEnchantIds.containsKey(itemId)) {
										HexItem item = new HexItem(slotIndex, name, itemId,
											book.raw(), false, false
										);
										if (!item.overMaxLevel) {
											removableItem.add(item);
										}
										enchanterItemLevels.put(item.level, item);
									} else */
									{
										HexItem item = new HexItem(slotIndex, name, itemId,
											book.raw(), true, true
										);
										enchanterItemLevels.put(item.level, item);
										if (item.isGemstone()) {
											if (book.is("dye")) {
												item.conflicts = true;
											}
											boolean removed = false;
											for (String lore : item.displayLore) {
												if (lore.contains("Click to remove!")) {
													removableItem.add(item);
													removed = true;
													break;
												}
											}
											if (!removed) {
												applicableItem.add(item);
											}
											if (item.itemName.length() > 14) item.itemName = item.itemName.substring(0, 14);
										} else {
											applicableItem.add(item);
										}
									}
								} else {
									if (playerEnchantIds.containsKey(itemId)) {
										searchRemovedFromRemovable = true;
									} else {
										searchRemovedFromApplicable = true;
									}
								}
							}
						}
					}
				}
			}
			NEUConfig cfg = NotEnoughUpdates.INSTANCE.config;
			int mult = cfg.enchantingSolvers.enchantOrdering == 0 ? 1 : -1;
			Comparator<HexItem> comparator = cfg.enchantingSolvers.enchantSorting == 0 ?
				Comparator.comparingInt(e -> (int) (mult * e.price)) :
				(c1, c2) -> mult *
					c1.itemId.toLowerCase(Locale.ROOT).compareTo(c2.itemId.toLowerCase(Locale.ROOT));
			removableItem.sort(comparator);
			applicableItem.sort(comparator);
		}
		this.pageOpenLast = this.pageOpen;
	}

	private List<String> createTooltip(String title, int selectedOption, String... options) {
		String selPrefix = EnumChatFormatting.DARK_AQUA + " \u25b6 ";
		String unselPrefix = String.valueOf(EnumChatFormatting.GRAY);

		for (int i = 0; i < options.length; i++) {
			if (i == selectedOption) {
				options[i] = selPrefix + options[i];
			} else {
				options[i] = unselPrefix + options[i];
			}
		}

		List<String> list = Lists.newArrayList(options);
		list.add(0, "");
		list.add(0, EnumChatFormatting.GREEN + title);
		return list;
	}

	public void render(float partialTicks, String containerName) {
		if (containerName == null || screen == null || mc().player == null) return;
		if (clickedScrollOffset != -1) {
			Mouse.setButtonEvent(-1, false);
			ScaledResolution sr = new ScaledResolution(mc());
			mouseInput(Mouse.getX() * sr.getScaledWidth() / mc().getWindow().getWidth(),
				sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / mc().getWindow().getHeight() - 1);
		}
		if (containerName.equals("The Hex")) {
			renderHex(partialTicks);
		} else if (containerName.contains("Enchant Item")) {
			renderEnchantment(partialTicks);
		} else if (containerName.contains("Books") || containerName.contains("Modifiers") || containerName.contains(
			"Bottles of Enchanting")) {
			renderBooks(partialTicks);
		} else if (containerName.contains("Gemstones")) {
			renderGemstones(partialTicks);
		} else {
			renderBooks(partialTicks);
		}
	}

	private void renderEnchantment(float partialTicks) {
		if (screen == null) return;

		int playerXpLevel = mc().player.experienceLevel;

		HexChest cc = new HexChest();

		leftScroll.tick();
		rightScroll.tick();
		arrowAmount.tick();

		ScaledResolution scaledResolution = new ScaledResolution(mc());
		int width = scaledResolution.getScaledWidth();
		int height = scaledResolution.getScaledHeight();
		int mouseX = Mouse.getX() * width / mc().getWindow().getWidth();
		int mouseY = height - Mouse.getY() * height / mc().getWindow().getHeight() - 1;

		guiLeft = (width - X_SIZE) / 2;
		guiTop = (height - Y_SIZE) / 2;

		List<String> tooltipToDisplay = null;
		boolean disallowClick = false;
		HexStack stackOnMouse = HexStack.of(mc().player.containerMenu.getCarried());
		int itemHoverX = -1;
		int itemHoverY = -1;
		boolean hoverLocked = false;

		Utils.drawGradientRect(0, 0, width, height, 0xc0101010, 0xd0101010);

		renderBaseTexture();

		FontRenderer fr = FontRenderer.INSTANCE;
		fr.drawString("Applicable", guiLeft + 7, guiTop + 7, 0x404040, false);
		fr.drawString("Removable", guiLeft + 247, guiTop + 7, 0x404040, false);

		//Page Text
		if (currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT) {
			String pageStr = "Page: " + currentPage + "/" + expectedMaxPage;
			int pageStrLen = fr.getStringWidth(pageStr);
			Utils.drawStringCentered(pageStr,
				guiLeft + X_SIZE / 2, guiTop + 14, false, 0x404040
			);

			//Page Arrows
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - pageStrLen / 2 - 2 - 15, guiTop + 6, 15, 15,
				0, 15 / 512f, 372 / 512f, 387 / 512f, GL11.GL_NEAREST
			);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + pageStrLen / 2 + 2, guiTop + 6, 15, 15,
				15 / 512f, 30 / 512f, 372 / 512f, 387 / 512f, GL11.GL_NEAREST
			);
		}

		tooltipToDisplay = renderSettings(mouseX, mouseY, tooltipToDisplay);

		renderScrollBars(applicable, removable, mouseY);

		//Enchant book model
		renderEnchantBook(scaledResolution, partialTicks);

		//Can't be enchanted text
		if (currentState == EnchantState.INVALID_ITEM) {
			GlStateManager.disableDepth();
			Utils.drawStringCentered("This item can't",
				guiLeft + X_SIZE / 2, guiTop + 88, true, 0xffff5555
			);
			Utils.drawStringCentered("be enchanted",
				guiLeft + X_SIZE / 2, guiTop + 98, true, 0xffff5555
			);
			GlStateManager.enableDepth();
		}

		renderArrow();

		//Text if no enchants appear
		if (currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT) {
			if (applicable.isEmpty() && removable.isEmpty() && searchRemovedFromApplicable) {
				Utils.drawStringCentered("Can't find that", guiLeft + 8 + 48, guiTop + 28, true, 0xffff5555);
				Utils.drawStringCentered("enchant, perhaps", guiLeft + 8 + 48, guiTop + 38, true, 0xffff5555);
				Utils.drawStringCentered("it is on", guiLeft + 8 + 48, guiTop + 48, true, 0xffff5555);
				Utils.drawStringCentered("another page?", guiLeft + 8 + 48, guiTop + 58, true, 0xffff5555);
			} else if (applicable.isEmpty() && !searchRemovedFromApplicable) {
				Utils.drawStringCentered("No applicable", guiLeft + 8 + 48, guiTop + 28, true, 0xffff5555);
				Utils.drawStringCentered("enchants on", guiLeft + 8 + 48, guiTop + 38, true, 0xffff5555);
				Utils.drawStringCentered("this page...", guiLeft + 8 + 48, guiTop + 48, true, 0xffff5555);
			}
			if (applicable.isEmpty() && removable.isEmpty() && searchRemovedFromRemovable) {
				Utils.drawStringCentered("Can't find that", guiLeft + 248 + 48, guiTop + 28, true, 0xffff5555);
				Utils.drawStringCentered("enchant, perhaps", guiLeft + 248 + 48, guiTop + 38, true, 0xffff5555);
				Utils.drawStringCentered("it is on", guiLeft + 248 + 48, guiTop + 48, true, 0xffff5555);
				Utils.drawStringCentered("another page?", guiLeft + 248 + 48, guiTop + 58, true, 0xffff5555);
			} else if (removable.isEmpty() && !searchRemovedFromRemovable) {
				Utils.drawStringCentered("No removable", guiLeft + 248 + 48, guiTop + 28, true, 0xffff5555);
				Utils.drawStringCentered("enchants on", guiLeft + 248 + 48, guiTop + 38, true, 0xffff5555);
				Utils.drawStringCentered("this page...", guiLeft + 248 + 48, guiTop + 48, true, 0xffff5555);
			}
		}
		//Available enchants (left)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + leftScroll.getValue() / 16;

			if (applicable.size() <= index) break;
			Enchantment ench = applicable.get(index);

			int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentEnch != null && enchanterCurrentEnch.enchId.equals(ench.enchId) ? 16 : 0;
			int uOffset = ench.conflicts ? 112 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 8, top, 96, 16,
				uOffset / 512f, (96 + uOffset) / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (ench.displayLore != null) {
					tooltipToDisplay = ench.displayLore;
				}
			}

			String levelStr = "" + ench.xpCost;
			int colour = 0xc8ff8f;
			if (ench.xpCost > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(ench.enchantName, guiLeft + 8 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Removable enchants (right)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + rightScroll.getValue() / 16;

			if (removable.size() <= index) break;
			Enchantment ench = removable.get(index);

			int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentEnch != null && enchanterCurrentEnch.enchId.equals(ench.enchId) ? 16 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 248, top, 96, 16,
				0, 96 / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (ench.displayLore != null) {
					tooltipToDisplay = ench.displayLore;
				}
			}

			String levelStr = "" + ench.xpCost;
			if (ench.xpCost < 0) levelStr = "?";
			int colour = 0xc8ff8f;
			if (ench.xpCost > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(ench.enchantName, guiLeft + 248 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Player Inventory Items
		fr.drawString(mc().player.getInventory().getDisplayName().getString(),
			guiLeft + 102, guiTop + Y_SIZE - 96 + 2, 0x404040
		);
		int inventoryStartIndex = cc.size();
		GlStateManager.enableDepth();
		for (int i = 0; i < 36; i++) {
			int itemX = guiLeft + 102 + 18 * (i % 9);
			int itemY = guiTop + 133 + 18 * (i / 9);

			if (i >= 27) {
				itemY += 4;
			}

			Slot slot = cc.getSlot(inventoryStartIndex + i);
			Utils.drawItemStack(slot.getItem(), itemX, itemY);

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;
				hoverLocked = SlotLocking.getInstance().isSlotLocked(slot);

				if (slot.hasItem()) {
					tooltipToDisplay = new HexStack(slot.getItem()).tooltip();
				}
			}
		}

		//Search bar
		if (currentState == EnchantState.HAS_ITEM) {
			if (searchField.getText().isEmpty() && !searchField.getFocus()) {
				searchField.setSize(90, 14);
				searchField.setPrependText("\u00a77Search...");
			} else {
				if (searchField.getFocus()) {
					int len = fr.getStringWidth(searchField.getTextDisplay()) + 10;
					searchField.setSize(Math.max(90, len), 14);
				} else {
					searchField.setSize(90, 14);
				}
				searchField.setPrependText("");
			}
			searchField.render(guiLeft + X_SIZE / 2 - searchField.getWidth() / 2, guiTop + 83);
		} else if (currentState == EnchantState.ADDING_ENCHANT &&
			enchanterCurrentEnch != null && !enchanterEnchLevels.isEmpty()) {
			int left = guiLeft + X_SIZE / 2 - 56;
			int top = guiTop + 83;

			int uOffset = enchanterCurrentEnch.conflicts ? 112 : 0;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(left, top, 112, 16,
				uOffset / 512f, (112 + uOffset) / 512f, 249 / 512f, (249 + 16) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > left + 16 && mouseX <= left + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (enchanterCurrentEnch.displayLore != null) {
					tooltipToDisplay = enchanterCurrentEnch.displayLore;
				}
			}

			//Enchant cost
			String levelStr = "" + enchanterCurrentEnch.xpCost;
			if (enchanterCurrentEnch.xpCost < 0) levelStr = "?";

			int colour = 0xc8ff8f;
			if (enchanterCurrentEnch.xpCost > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, left + 8 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2, top + 4, colour, false);

			String priceStr = StringUtils.formatNumber(enchanterCurrentEnch.price) + " Coins";
			if (enchanterCurrentEnch.price < 0) priceStr = "";
			int priceWidth = fr.getStringWidth(priceStr);
			int priceTop = guiTop + 16;
			int x = 180;
			int color = 0x2d2102;
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2 - 1, priceTop + 4, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2 + 1, priceTop + 4, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2, priceTop + 4 - 1, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2, priceTop + 4 + 1, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2, priceTop + 4, 0xfcba03, false);

			//Enchant name
			String name = WordUtils.capitalizeFully(ItemUtils
				.fixEnchantId(enchanterCurrentEnch.enchId, false)
				.replace("_", " "));
			if (name.equalsIgnoreCase("Bane of Arthropods")) {
				name = "Bane of Arth.";
			} else if (name.equalsIgnoreCase("Projectile Protection")) {
				name = "Projectile Prot";
			} else if (name.equalsIgnoreCase("Blast Protection")) {
				name = "Blast Prot";
			} else if (name.equalsIgnoreCase("Luck of the Sea")) {
				name = "Luck of Sea";
			} else if (name.equalsIgnoreCase("Turbo Mushrooms")) {
				name = "Turbo-Mush";
			}
			Utils.drawStringCentered(name, guiLeft + X_SIZE / 2, top + 8, true, 0xffffffdd);

			if (isChangingEnchLevel) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(left + 96, top, 16, 16,
					96 / 512f, 112 / 512f, 265 / 512f, (265 + 16) / 512f, GL11.GL_NEAREST
				);
			}

			//Enchant level
			levelStr = "" + enchanterCurrentEnch.level;
			if (enchanterCurrentEnch.xpCost < 0) levelStr = "?";
			levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 4, 0xea82ff, false);

			//Confirm button

			String confirmText = "Apply";
			if (removingEnchantPlayerLevel >= 0) {
				if (removingEnchantPlayerLevel == enchanterCurrentEnch.level) {
					confirmText = "Remove";
				} else if (enchanterCurrentEnch.level > removingEnchantPlayerLevel) {
					confirmText = "Upgrade";
				} else {
					confirmText = "Bad Level";
				}
			}
			if (System.currentTimeMillis() - confirmButtonAnimTime < 500 && !(playerXpLevel < enchanterCurrentEnch.xpCost)) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered(confirmText,
					guiLeft + X_SIZE / 2 - 1 - 23, top + 18 + 9, false, 0x408040
				);
			} else {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered(confirmText,
					guiLeft + X_SIZE / 2 - 1 - 24, top + 18 + 8, false, 0x408040
				);

				if (playerXpLevel < enchanterCurrentEnch.xpCost) {
					Gui.drawRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, guiLeft + X_SIZE / 2 - 1, top + 18 + 14, 0x80000000);
				}
			}

			//Cancel button
			if (System.currentTimeMillis() - cancelButtonAnimTime < 500) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered("Cancel",
					guiLeft + X_SIZE / 2 + 1 + 25, top + 18 + 9, false, 0xa04040
				);
			} else {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered("Cancel",
					guiLeft + X_SIZE / 2 + 1 + 24, top + 18 + 8, false, 0xa04040
				);
			}

			if (mouseY > top + 18 && mouseY <= top + 18 + 16) {
				if (mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1) {
					disallowClick = true;
					if (enchanterCurrentEnch.displayLore != null) {
						tooltipToDisplay = enchanterCurrentEnch.displayLore;
					}
				} else if (mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48) {
					disallowClick = true;
					tooltipToDisplay = Lists.newArrayList("\u00a7cCancel");
				}
			}

			//Enchant level switcher
			if (isChangingEnchLevel) {
				tooltipToDisplay = null;

				List<Enchantment> before = new ArrayList<>();
				List<Enchantment> after = new ArrayList<>();

				for (Enchantment ench : enchanterEnchLevels.values()) {
					if (ench.level < enchanterCurrentEnch.level) {
						before.add(ench);
					} else if (ench.level > enchanterCurrentEnch.level) {
						after.add(ench);
					}
				}

				before.sort(Comparator.comparingInt(o -> -o.level));
				after.sort(Comparator.comparingInt(o -> o.level));

				int bSize = before.size();
				int aSize = after.size();
				Utils.graphics().nextStratum();
				for (int i = 0; i < bSize + aSize; i++) {
					Enchantment ench;
					int yIndex;
					if (i < bSize) {
						ench = before.get(i);
						yIndex = -i - 1;
					} else {
						ench = after.get(i - bSize);
						yIndex = i - bSize + 1;
					}

					Utils.bindTexture(TEXTURE);
					GlStateManager.color(1, 1, 1, 1);

					int type = 0;
					if (i == bSize) {
						type = 2;
					} else if (i == 0) {
						type = 1;
					}

					if (mouseX > left + 96 && mouseX <= left + 96 + 16 &&
						mouseY > top + 16 * yIndex && mouseY <= top + 16 * yIndex + 16) {
						tooltipToDisplay = new ArrayList<>(ench.displayLore);
						if (tooltipToDisplay.size() > 2) {
							tooltipToDisplay.remove(tooltipToDisplay.size() - 1);
							tooltipToDisplay.remove(tooltipToDisplay.size() - 1);
						}
						itemHoverX = -1;
						itemHoverY = -1;
					}

					Utils.drawTexturedRect(left + 96, top + 16 * yIndex, 16, 16,
						16 * type / 512f, (16 + 16 * type) / 512f, 356 / 512f, (356 + 16) / 512f, GL11.GL_NEAREST
					);

					levelStr = "" + ench.level;
					levelWidth = fr.getStringWidth(levelStr);
					fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2 - 1, top + 16 * yIndex + 4, 0x2d2102, false);
					fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2 + 1, top + 16 * yIndex + 4, 0x2d2102, false);
					fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 16 * yIndex + 4 - 1, 0x2d2102, false);
					fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 16 * yIndex + 4 + 1, 0x2d2102, false);
					fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 16 * yIndex + 4, 0xea82ff, false);
				}
				GlStateManager.enableDepth();
			}

			if (mouseX > left + 96 && mouseX <= left + 96 + 16 &&
				mouseY > top && mouseY <= top + 16) {
				if (isChangingEnchLevel) {
					tooltipToDisplay = Lists.newArrayList("\u00a7cCancel level change");
				} else {
					tooltipToDisplay = Lists.newArrayList("\u00a7aChange enchant level");
				}
			}
		}

		if (currentState == EnchantState.HAS_ITEM) {
			renderCancel();
		}

		//Item enchant input
		HexStack itemEnchantInput;
		if (currentState == EnchantState.HAS_ITEM_IN_HEX) {
			itemEnchantInput = cc.stack(22);
		} else {
			itemEnchantInput = cc.stack(19);
		}
		if (itemEnchantInput != null && itemEnchantInput.is("stained_glass_pane")) {
			itemEnchantInput = enchantingItem;
		}
		{
			int itemX = guiLeft + 174;
			int itemY = guiTop + 58;

			if (itemEnchantInput == null) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(itemX, itemY, 16, 16,
					0, 16 / 512f, 281 / 512f, (281 + 16) / 512f, GL11.GL_NEAREST
				);
			} else {
				Utils.drawItemStack(itemEnchantInput.real, itemX, itemY);
			}

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;

				if (itemEnchantInput != null) {
					tooltipToDisplay = itemEnchantInput.tooltip();
				}
			}
		}

		if (!isChangingEnchLevel && itemHoverX >= 0 && itemHoverY >= 0) {
			GlStateManager.disableDepth();
			Gui.drawRect(itemHoverX, itemHoverY, itemHoverX + 16, itemHoverY + 16,
				hoverLocked ? 0x80ff8080 : 0x80ffffff
			);
			GlStateManager.enableDepth();
		}

		Utils.graphics().nextStratum();

		renderOrbAnim(partialTicks);

		renderMouseStack(stackOnMouse, disallowClick, mouseX, mouseY,
			width, height, tooltipToDisplay
		);
		
	}

	private void renderBooks(float partialTicks) {
		if (screen == null) return;

		int playerXpLevel = mc().player.experienceLevel;

		HexChest cc = new HexChest();

		leftScroll.tick();
		rightScroll.tick();
		arrowAmount.tick();

		ScaledResolution scaledResolution = new ScaledResolution(mc());
		int width = scaledResolution.getScaledWidth();
		int height = scaledResolution.getScaledHeight();
		int mouseX = Mouse.getX() * width / mc().getWindow().getWidth();
		int mouseY = height - Mouse.getY() * height / mc().getWindow().getHeight() - 1;

		guiLeft = (width - X_SIZE) / 2;
		guiTop = (height - Y_SIZE) / 2;

		List<String> tooltipToDisplay = null;
		boolean disallowClick = false;
		HexStack stackOnMouse = HexStack.of(mc().player.containerMenu.getCarried());
		int itemHoverX = -1;
		int itemHoverY = -1;
		boolean hoverLocked = false;

		Utils.drawGradientRect(0, 0, width, height, 0xc0101010, 0xd0101010);

		renderBaseTexture();

		FontRenderer fr = FontRenderer.INSTANCE;
		fr.drawString("Applicable", guiLeft + 7, guiTop + 7, 0x404040, false);
		fr.drawString("Applied", guiLeft + 247, guiTop + 7, 0x404040, false);

		//Page Text
		if (currentState == EnchantState.HAS_ITEM_IN_BOOKS) {
			String pageStr = "Page: " + currentPage + "/" + expectedMaxPage;
			int pageStrLen = FontRenderer.INSTANCE.getStringWidth(pageStr);
			Utils.drawStringCentered(pageStr,
				guiLeft + X_SIZE / 2, guiTop + 14, false, 0x404040
			);

			//Page Arrows
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - pageStrLen / 2 - 2 - 15, guiTop + 6, 15, 15,
				0, 15 / 512f, 372 / 512f, 387 / 512f, GL11.GL_NEAREST
			);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + pageStrLen / 2 + 2, guiTop + 6, 15, 15,
				15 / 512f, 30 / 512f, 372 / 512f, 387 / 512f, GL11.GL_NEAREST
			);
		}

		tooltipToDisplay = renderSettings(mouseX, mouseY, tooltipToDisplay);

		renderScrollBars(applicableItem, applicableItem, mouseY);

		//Enchant book model
		renderEnchantBook(scaledResolution, partialTicks);

		//Can't be enchanted text
		/*if (currentState == EnchantState.INVALID_ITEM) {
			GlStateManager.disableDepth();
			Utils.drawStringCentered("This item can't",
				guiLeft + X_SIZE / 2, guiTop + 88, true, 0xffff5555
			);
			Utils.drawStringCentered("be enchanted",
				guiLeft + X_SIZE / 2, guiTop + 98, true, 0xffff5555
			);
			GlStateManager.enableDepth();
		}*/

		renderArrow();

		//Text if no enchants appear
		if (currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT ||
			currentState == EnchantState.HAS_ITEM_IN_BOOKS || currentState == EnchantState.ADDING_BOOK) {
			if (applicableItem.isEmpty() && removableItem.isEmpty() && searchRemovedFromApplicable) {
				Utils.drawStringCentered("Can't find that",
					guiLeft + 8 + 48, guiTop + 28, true, 0xffff5555
				);
				Utils.drawStringCentered("enchant, perhaps",
					guiLeft + 8 + 48, guiTop + 38, true, 0xffff5555
				);
				Utils.drawStringCentered("it is on",
					guiLeft + 8 + 48, guiTop + 48, true, 0xffff5555
				);
				Utils.drawStringCentered("another page?",
					guiLeft + 8 + 48, guiTop + 58, true, 0xffff5555
				);
			} else if (applicableItem.isEmpty() && !searchRemovedFromApplicable) {
				Utils.drawStringCentered("No applicable",
					guiLeft + 8 + 48, guiTop + 28, true, 0xffff5555
				);
				Utils.drawStringCentered("enchants on",
					guiLeft + 8 + 48, guiTop + 38, true, 0xffff5555
				);
				Utils.drawStringCentered("this page...",
					guiLeft + 8 + 48, guiTop + 48, true, 0xffff5555
				);
			}
			if (applicableItem.isEmpty() && removableItem.isEmpty() && searchRemovedFromRemovable) {
				Utils.drawStringCentered("Can't find that",
					guiLeft + 248 + 48, guiTop + 28, true, 0xffff5555
				);
				Utils.drawStringCentered("enchant, perhaps",
					guiLeft + 248 + 48, guiTop + 38, true, 0xffff5555
				);
				Utils.drawStringCentered("it is on",
					guiLeft + 248 + 48, guiTop + 48, true, 0xffff5555
				);
				Utils.drawStringCentered("another page?",
					guiLeft + 248 + 48, guiTop + 58, true, 0xffff5555
				);
			} else if (removableItem.isEmpty() && !searchRemovedFromRemovable) {
				Utils.drawStringCentered("No removable",
					guiLeft + 248 + 48, guiTop + 28, true, 0xffff5555
				);
				Utils.drawStringCentered("enchants on",
					guiLeft + 248 + 48, guiTop + 38, true, 0xffff5555
				);
				Utils.drawStringCentered("this page...",
					guiLeft + 248 + 48, guiTop + 48, true, 0xffff5555
				);
			}
		}
		//Available enchants (left)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + leftScroll.getValue() / 16;

			if (applicableItem.size() <= index) break;
			HexItem item = applicableItem.get(index);

			int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentItem != null && enchanterCurrentItem.itemId.equals(item.itemId) ? 16 : 0;
			int uOffset = item.conflicts ? 112 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 8, top, 96, 16,
				uOffset / 512f, (96 + uOffset) / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (item.displayLore != null) {
					tooltipToDisplay = item.displayLore;
				}
			}

			String levelStr = getIconStr(item);
			int colour = 0xc8ff8f;
			if (item.price > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(item.itemName, guiLeft + 8 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Removable enchants (right)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + rightScroll.getValue() / 16;

			if (removableItem.size() <= index) break;
			HexItem item = removableItem.get(index);

			int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentItem != null && enchanterCurrentItem.itemId.equals(item.itemId) ? 16 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 248, top, 96, 16,
				0, 96 / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (item.displayLore != null) {
					tooltipToDisplay = item.displayLore;
				}
			}

			String levelStr = getIconStr(item);
			int colour = 0xc8ff8f;
			/*if (item.price > playerXpLevel) {
				colour = 0xff5555;
			}*/

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(item.itemName, guiLeft + 248 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Player Inventory Items
		fr.drawString(mc().player.getInventory().getDisplayName().getString(),
			guiLeft + 102, guiTop + Y_SIZE - 96 + 2, 0x404040
		);
		int inventoryStartIndex = cc.size();
		GlStateManager.enableDepth();
		for (int i = 0; i < 36; i++) {
			int itemX = guiLeft + 102 + 18 * (i % 9);
			int itemY = guiTop + 133 + 18 * (i / 9);

			if (i >= 27) {
				itemY += 4;
			}

			Slot slot = cc.getSlot(inventoryStartIndex + i);
			Utils.drawItemStack(slot.getItem(), itemX, itemY);

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;
				hoverLocked = SlotLocking.getInstance().isSlotLocked(slot);

				if (slot.hasItem()) {
					tooltipToDisplay = new HexStack(slot.getItem()).tooltip();
				}
			}
		}

		//Search bar
		if (currentState == EnchantState.HAS_ITEM) {
			if (searchField.getText().isEmpty() && !searchField.getFocus()) {
				searchField.setSize(90, 14);
				searchField.setPrependText("\u00a77Search...");
			} else {
				if (searchField.getFocus()) {
					int len = fr.getStringWidth(searchField.getTextDisplay()) + 10;
					searchField.setSize(Math.max(90, len), 14);
				} else {
					searchField.setSize(90, 14);
				}
				searchField.setPrependText("");
			}
			searchField.render(guiLeft + X_SIZE / 2 - searchField.getWidth() / 2, guiTop + 83);
		} else if (currentState == EnchantState.ADDING_BOOK &&
			enchanterCurrentItem != null /*&& !enchanterItemLevels.isEmpty()*/) {
			int left = guiLeft + X_SIZE / 2 - 56;
			int top = guiTop + 83;

			int uOffset = enchanterCurrentItem.conflicts ? 112 : 0;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(left, top, 112, 16,
				uOffset / 512f, (112 + uOffset) / 512f, 249 / 512f, (249 + 16) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > left + 16 && mouseX <= left + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (enchanterCurrentItem.displayLore != null) {
					tooltipToDisplay = enchanterCurrentItem.displayLore;
				}
			}

			String priceStr = StringUtils.formatNumber(enchanterCurrentItem.getPrice()) + " Coins";
			if (enchanterCurrentItem.price < 0) priceStr = "";
			int priceWidth = fr.getStringWidth(priceStr);
			int priceTop = guiTop + 10;
			int x = 180;
			int color = 0x2d2102;
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2 - 1, priceTop + 4, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2 + 1, priceTop + 4, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2, priceTop + 4 - 1, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2, priceTop + 4 + 1, color, false);
			fr.drawString(priceStr, guiLeft + x - priceWidth / 2, priceTop + 4, 0xfcba03, false);

			//Enchant name
			String name = WordUtils.capitalizeFully(enchanterCurrentItem.itemId.replace("_", " "));
			name = fixName(name);
			Utils.drawStringCentered(name, guiLeft + X_SIZE / 2, top + 8, true, 0xffffffdd);

			//Confirm button
			String confirmText = "Apply";
			if (removingEnchantPlayerLevel >= 0) {
				if (removingEnchantPlayerLevel == enchanterCurrentItem.level) {
					confirmText = "Remove";
				} else if (enchanterCurrentItem.level > removingEnchantPlayerLevel) {
					confirmText = "Upgrade";
				} else {
					confirmText = "Bad Level";
				}
			}
			if (System.currentTimeMillis() - confirmButtonAnimTime < 500 && !(playerXpLevel < enchanterCurrentItem.price)) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered(confirmText,
					guiLeft + X_SIZE / 2 - 1 - 23, top + 18 + 9, false, 0x408040
				);
			} else {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered(confirmText,
					guiLeft + X_SIZE / 2 - 1 - 24, top + 18 + 8, false, 0x408040
				);

				/*if (playerXpLevel < enchanterCurrentItem.price) {
					Gui.drawRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, guiLeft + X_SIZE / 2 - 1, top + 18 + 14, 0x80000000);
				}*/
			}

			//Cancel button
			if (System.currentTimeMillis() - cancelButtonAnimTime < 500) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered("Cancel",
					guiLeft + X_SIZE / 2 + 1 + 25, top + 18 + 9, false, 0xa04040
				);
			} else {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered("Cancel",
					guiLeft + X_SIZE / 2 + 1 + 24, top + 18 + 8, false, 0xa04040
				);
			}

			if (mouseY > top + 18 && mouseY <= top + 18 + 16) {
				if (mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1) {
					disallowClick = true;
					if (enchanterCurrentItem.displayLore != null) {
						tooltipToDisplay = enchanterCurrentItem.displayLore;
					}
				} else if (mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48) {
					disallowClick = true;
					tooltipToDisplay = Lists.newArrayList("\u00a7cCancel");
				}
			}
		}

		if (currentState == EnchantState.HAS_ITEM_IN_BOOKS || currentState == EnchantState.ADDING_BOOK) {
			renderCancel();
		}

		//Item enchant input
		HexStack itemEnchantInput;
		if (currentState == EnchantState.HAS_ITEM_IN_HEX) {
			itemEnchantInput = cc.stack(22);
		} else {
			itemEnchantInput = cc.stack(19);
		}
		if (itemEnchantInput != null && itemEnchantInput.is("stained_glass_pane")) {
			itemEnchantInput = enchantingItem;
		}
		{
			int itemX = guiLeft + 174;
			int itemY = guiTop + 58;

			if (itemEnchantInput == null) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(itemX, itemY, 16, 16,
					0, 16 / 512f, 281 / 512f, (281 + 16) / 512f, GL11.GL_NEAREST
				);
			} else {
				Utils.drawItemStack(itemEnchantInput.real, itemX, itemY);
			}

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;

				if (itemEnchantInput != null) {
					tooltipToDisplay = itemEnchantInput.tooltip();
				}
			}
		}

		if (!isChangingEnchLevel && itemHoverX >= 0 && itemHoverY >= 0) {
			GlStateManager.disableDepth();
			Gui.drawRect(itemHoverX, itemHoverY, itemHoverX + 16, itemHoverY + 16,
				hoverLocked ? 0x80ff8080 : 0x80ffffff
			);
			GlStateManager.enableDepth();
		}

		Utils.graphics().nextStratum();

		renderOrbAnim(partialTicks);

		renderMouseStack(stackOnMouse, disallowClick, mouseX, mouseY,
			width, height, tooltipToDisplay
		);
		
	}

	private void renderHex(float partialTicks) {
		if (screen == null) return;

		int playerXpLevel = mc().player.experienceLevel;

		HexChest cc = new HexChest();

		leftScroll.tick();
		//rightScroll.tick();
		//arrowAmount.tick();

		ScaledResolution scaledResolution = new ScaledResolution(mc());
		int width = scaledResolution.getScaledWidth();
		int height = scaledResolution.getScaledHeight();
		int mouseX = Mouse.getX() * width / mc().getWindow().getWidth();
		int mouseY = height - Mouse.getY() * height / mc().getWindow().getHeight() - 1;

		guiLeft = (width - X_SIZE) / 2;
		guiTop = (height - Y_SIZE) / 2;

		List<String> tooltipToDisplay = null;
		boolean disallowClick = false;
		HexStack stackOnMouse = HexStack.of(mc().player.containerMenu.getCarried());
		int itemHoverX = -1;
		int itemHoverY = -1;
		boolean hoverLocked = false;

		Utils.drawGradientRect(0, 0, width, height, 0xc0101010, 0xd0101010);

		renderBaseTexture();

		FontRenderer fr = FontRenderer.INSTANCE;
		fr.drawString("The Hex", guiLeft + 7, guiTop + 7, 0x404040, false);
		//FontRenderer.INSTANCE.drawString("Applied", guiLeft + 247, guiTop + 7, 0x404040, false);

		tooltipToDisplay = renderSettings(mouseX, mouseY, tooltipToDisplay);

		renderScrollBars(applicableItem, applicableItem, mouseY);

		//Enchant book model
		renderEnchantBook(scaledResolution, partialTicks);

		//Can't be enchanted text
		if (currentState == EnchantState.INVALID_ITEM_HEX) {
			GlStateManager.disableDepth();
			Utils.drawStringCentered("This item can't",
				guiLeft + X_SIZE / 2, guiTop + 88, true, 0xffff5555
			);
			Utils.drawStringCentered("be enchanted",
				guiLeft + X_SIZE / 2, guiTop + 98, true, 0xffff5555
			);
			GlStateManager.enableDepth();
		}

		renderArrow();

		//Available enchants (left)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + leftScroll.getValue() / 16;

			if (applicableItem.size() <= index) break;
			HexItem item = applicableItem.get(index);

			int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentItem != null && enchanterCurrentItem.itemId.equals(item.itemId) ? 16 : 0;
			int uOffset = item.conflicts ? 112 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 8, top, 96, 16,
				uOffset / 512f, (96 + uOffset) / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (item.displayLore != null) {
					tooltipToDisplay = item.displayLore;
				}
			}

			String levelStr = getIconStr(item);
			int colour = 0xc8ff8f;
			if (item.price > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(item.itemName, guiLeft + 8 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Removable enchants (right)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + rightScroll.getValue() / 16;

			if (removableItem.size() <= index) break;
			HexItem item = removableItem.get(index);

			int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentItem != null && enchanterCurrentItem.itemId.equals(item.itemId) ? 16 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 248, top, 96, 16,
				0, 96 / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (item.displayLore != null) {
					tooltipToDisplay = item.displayLore;
				}
			}

			String levelStr = getIconStr(item);
			int colour = 0xc8ff8f;
			if (item.price > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(item.itemName, guiLeft + 248 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Player Inventory Items
		fr.drawString(
			mc().player.getInventory().getDisplayName().getString(),
			guiLeft + 102, guiTop + Y_SIZE - 96 + 2, 0x404040
		);
		int inventoryStartIndex = cc.size();
		GlStateManager.enableDepth();
		for (int i = 0; i < 36; i++) {
			int itemX = guiLeft + 102 + 18 * (i % 9);
			int itemY = guiTop + 133 + 18 * (i / 9);

			if (i >= 27) {
				itemY += 4;
			}

			Slot slot = cc.getSlot(inventoryStartIndex + i);
			Utils.drawItemStack(slot.getItem(), itemX, itemY);

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;
				hoverLocked = SlotLocking.getInstance().isSlotLocked(slot);

				if (slot.hasItem()) {
					tooltipToDisplay = new HexStack(slot.getItem()).tooltip();
				}
			}
		}

		if (currentState == EnchantState.ADDING_BOOK &&
			enchanterCurrentItem != null /*&& !enchanterItemLevels.isEmpty()*/) {
			int left = guiLeft + X_SIZE / 2 - 56;
			int top = guiTop + 83;

			int uOffset = enchanterCurrentItem.conflicts ? 112 : 0;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(left, top, 112, 16,
				uOffset / 512f, (112 + uOffset) / 512f, 249 / 512f, (249 + 16) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > left + 16 && mouseX <= left + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (enchanterCurrentItem.displayLore != null) {
					tooltipToDisplay = enchanterCurrentItem.displayLore;
				}
			}

			if (mouseY > top + 18 && mouseY <= top + 18 + 16) {
				if (mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1) {
					disallowClick = true;
					if (enchanterCurrentItem.displayLore != null) {
						tooltipToDisplay = enchanterCurrentItem.displayLore;
					}
				} else if (mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48) {
					disallowClick = true;
					tooltipToDisplay = Lists.newArrayList("\u00a7cCancel");
				}
			}
		}

		if (currentState == EnchantState.HAS_ITEM_IN_BOOKS || currentState == EnchantState.ADDING_BOOK) {
			renderCancel();
		}

		//Item enchant input
		HexStack itemEnchantInput;
		if (isInHex()) {
			itemEnchantInput = cc.stack(22);
		} else {
			itemEnchantInput = cc.stack(19);
		}
		if (itemEnchantInput != null && itemEnchantInput.is("stained_glass_pane")) {
			itemEnchantInput = enchantingItem;
		}
		{
			int itemX = guiLeft + 174;
			int itemY = guiTop + 58;

			if (itemEnchantInput == null) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(itemX, itemY, 16, 16,
					0, 16 / 512f, 281 / 512f, (281 + 16) / 512f, GL11.GL_NEAREST
				);
			} else {
				Utils.drawItemStack(itemEnchantInput.real, itemX, itemY);
			}

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;

				if (itemEnchantInput != null) {
					tooltipToDisplay = itemEnchantInput.tooltip();
				}
			}
		}

		if (!isChangingEnchLevel && itemHoverX >= 0 && itemHoverY >= 0) {
			GlStateManager.disableDepth();
			Gui.drawRect(itemHoverX, itemHoverY, itemHoverX + 16, itemHoverY + 16,
				hoverLocked ? 0x80ff8080 : 0x80ffffff
			);
			GlStateManager.enableDepth();
		}

		Utils.graphics().nextStratum();

		renderOrbAnim(partialTicks);

		renderMouseStack(stackOnMouse, disallowClick, mouseX, mouseY,
			width, height, tooltipToDisplay
		);
		
	}

	private void renderGemstones(float partialTicks) {
		if (screen == null) return;

		int playerXpLevel = mc().player.experienceLevel;

		HexChest cc = new HexChest();

		leftScroll.tick();
		rightScroll.tick();
		arrowAmount.tick();

		ScaledResolution scaledResolution = new ScaledResolution(mc());
		int width = scaledResolution.getScaledWidth();
		int height = scaledResolution.getScaledHeight();
		int mouseX = Mouse.getX() * width / mc().getWindow().getWidth();
		int mouseY = height - Mouse.getY() * height / mc().getWindow().getHeight() - 1;

		guiLeft = (width - X_SIZE) / 2;
		guiTop = (height - Y_SIZE) / 2;

		List<String> tooltipToDisplay = null;
		boolean disallowClick = false;
		HexStack stackOnMouse = HexStack.of(mc().player.containerMenu.getCarried());
		int itemHoverX = -1;
		int itemHoverY = -1;
		boolean hoverLocked = false;

		Utils.drawGradientRect(0, 0, width, height, 0xc0101010, 0xd0101010);

		renderBaseTexture();

		FontRenderer fr = FontRenderer.INSTANCE;
		fr.drawString("Applicable", guiLeft + 7, guiTop + 7, 0x404040, false);
		fr.drawString("Applied", guiLeft + 247, guiTop + 7, 0x404040, false);

		//Page Text
		if (currentState == EnchantState.ADDING_GEMSTONE || currentState == EnchantState.APPLYING_GEMSTONE) {
			String pageStr = "Page: " + currentPage + "/" + expectedMaxPage;
			int pageStrLen = fr.getStringWidth(pageStr);
			Utils.drawStringCentered(pageStr,
				guiLeft + X_SIZE / 2, guiTop + 14, false, 0x404040
			);

			//Page Arrows
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - pageStrLen / 2 - 2 - 15, guiTop + 6, 15, 15,
				0, 15 / 512f, 372 / 512f, 387 / 512f, GL11.GL_NEAREST
			);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + pageStrLen / 2 + 2, guiTop + 6, 15, 15,
				15 / 512f, 30 / 512f, 372 / 512f, 387 / 512f, GL11.GL_NEAREST
			);
		}

		//Confirm button
		{
			int top = guiTop + 83;
			if (currentState == EnchantState.APPLYING_GEMSTONE) {
				String confirmText = "Apply";
				if (removingEnchantPlayerLevel >= 0) {
					if (removingEnchantPlayerLevel == enchanterCurrentItem.level) {
						confirmText = "Remove";
					} else if (enchanterCurrentItem.level > removingEnchantPlayerLevel) {
						confirmText = "Upgrade";
					} else {
						confirmText = "Bad Level";
					}
				}
				if (System.currentTimeMillis() - confirmButtonAnimTime < 500) {
					Utils.bindTexture(TEXTURE);
					GlStateManager.color(1, 1, 1, 1);
					Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
						0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
					);
					Utils.drawStringCentered(confirmText,
						guiLeft + X_SIZE / 2 - 1 - 23, top + 18 + 9, false, 0x408040
					);
				} else {
					Utils.bindTexture(TEXTURE);
					GlStateManager.color(1, 1, 1, 1);
					Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
						0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
					);
					Utils.drawStringCentered(confirmText,
						guiLeft + X_SIZE / 2 - 1 - 24, top + 18 + 8, false, 0x408040
					);
				}
			}

			//Cancel button

			if (System.currentTimeMillis() - cancelButtonAnimTime < 500) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered("Cancel",
					guiLeft + X_SIZE / 2 + 1 + 25, top + 18 + 9, false, 0xa04040
				);
			} else {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawStringCentered("Cancel",
					guiLeft + X_SIZE / 2 + 1 + 24, top + 18 + 8, false, 0xa04040
				);
			}
		}

		tooltipToDisplay = renderSettings(mouseX, mouseY, tooltipToDisplay);

		renderScrollBars(applicableItem, applicableItem, mouseY);

		//Enchant book model
		renderEnchantBook(scaledResolution, partialTicks);

		renderArrow();

		//Available enchants (left)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + leftScroll.getValue() / 16;

			if (applicableItem.size() <= index) break;
			HexItem item = applicableItem.get(index);

			int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentItem != null && enchanterCurrentItem.itemId.equals(item.itemId) ? 16 : 0;
			int uOffset = item.conflicts ? 112 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 8, top, 96, 16,
				uOffset / 512f, (96 + uOffset) / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (item.displayLore != null) {
					tooltipToDisplay = item.displayLore;
				}
			}

			String levelStr = getIconStr(item);
			int colour = 0xc8ff8f;
			if (item.price > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 16 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(item.itemName, guiLeft + 8 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Removable enchants (right)
		GlScissorStack.push(0, guiTop + 18, width, guiTop + 18 + 96, scaledResolution);
		for (int i = 0; i < 7; i++) {
			int index = i + rightScroll.getValue() / 16;

			if (removableItem.size() <= index) break;
			HexItem item = removableItem.get(index);

			int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
			int vOffset = enchanterCurrentItem != null && enchanterCurrentItem.itemId.equals(item.itemId) ? 16 : 0;
			int textOffset = vOffset / 16;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 248, top, 96, 16,
				0, 96 / 512f, (249 + vOffset) / 512f, (249 + 16 + vOffset) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (item.displayLore != null) {
					tooltipToDisplay = item.displayLore;
				}
			}

			String levelStr = getIconStr(item);
			int colour = 0xc8ff8f;
			if (item.price > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, guiLeft + 256 - levelWidth / 2, top + 4, colour, false);

			fr.drawString(item.itemName, guiLeft + 248 + 16 + 2 + textOffset, top + 4 + textOffset, 0xffffffdd, true);
		}
		GlScissorStack.pop(scaledResolution);

		//Player Inventory Items
		fr.drawString(mc().player.getInventory().getDisplayName().getString(),
			guiLeft + 102, guiTop + Y_SIZE - 96 + 2, 0x404040
		);
		int inventoryStartIndex = cc.size();
		GlStateManager.enableDepth();
		for (int i = 0; i < 36; i++) {
			int itemX = guiLeft + 102 + 18 * (i % 9);
			int itemY = guiTop + 133 + 18 * (i / 9);

			if (i >= 27) {
				itemY += 4;
			}

			Slot slot = cc.getSlot(inventoryStartIndex + i);
			Utils.drawItemStack(slot.getItem(), itemX, itemY);

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;
				hoverLocked = SlotLocking.getInstance().isSlotLocked(slot);

				if (slot.hasItem()) {
					tooltipToDisplay = new HexStack(slot.getItem()).tooltip();
				}
			}
		}

		if (currentState == EnchantState.APPLYING_GEMSTONE &&
			enchanterCurrentItem != null /*&& !enchanterItemLevels.isEmpty()*/) {
			int left = guiLeft + X_SIZE / 2 - 56;
			int top = guiTop + 83;

			int uOffset = enchanterCurrentItem.conflicts ? 112 : 0;

			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(left, top, 112, 16,
				uOffset / 512f, (112 + uOffset) / 512f, 249 / 512f, (249 + 16) / 512f, GL11.GL_NEAREST
			);

			if (mouseX > left + 16 && mouseX <= left + 96 &&
				mouseY > top && mouseY <= top + 16) {
				disallowClick = true;
				if (enchanterCurrentItem.displayLore != null) {
					tooltipToDisplay = enchanterCurrentItem.displayLore;
				}
			}

			if (mouseY > top + 18 && mouseY <= top + 18 + 16) {
				if (mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1) {
					disallowClick = true;
					if (enchanterCurrentItem.displayLore != null) {
						tooltipToDisplay = enchanterCurrentItem.displayLore;
					}
				} else if (mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48) {
					disallowClick = true;
					tooltipToDisplay = Lists.newArrayList("\u00a7cCancel");
				}
			}
		}

		if (currentState == EnchantState.HAS_ITEM_IN_BOOKS || currentState == EnchantState.ADDING_BOOK) {
			renderCancel();
		}

		//Item enchant input
		HexStack itemEnchantInput;
		if (isInHex()) {
			itemEnchantInput = cc.stack(22);
		} else {
			itemEnchantInput = cc.stack(19);
		}
		if (itemEnchantInput != null && itemEnchantInput.is("stained_glass_pane")) {
			itemEnchantInput = enchantingItem;
		}
		{
			int itemX = guiLeft + 174;
			int itemY = guiTop + 58;

			if (itemEnchantInput == null) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(itemX, itemY, 16, 16,
					0, 16 / 512f, 281 / 512f, (281 + 16) / 512f, GL11.GL_NEAREST
				);
			} else {
				Utils.drawItemStack(itemEnchantInput.real, itemX, itemY);
			}

			if (mouseX >= itemX && mouseX < itemX + 18 &&
				mouseY >= itemY && mouseY < itemY + 18) {
				itemHoverX = itemX;
				itemHoverY = itemY;

				if (itemEnchantInput != null) {
					tooltipToDisplay = itemEnchantInput.tooltip();
				}
			}
		}

		if (currentState == EnchantState.APPLYING_GEMSTONE) {
			int left = guiLeft + X_SIZE / 2 - 56;
			int top = guiTop + 83;
			//Enchant cost
			String levelStr = getIconStr(enchanterCurrentItem);

			int colour = 0xc8ff8f;
			if (enchanterCurrentItem.price > playerXpLevel) {
				colour = 0xff5555;
			}

			int levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, left + 8 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 8 - levelWidth / 2, top + 4, colour, false);

			//Enchant name
			String name = WordUtils.capitalizeFully(enchanterCurrentItem.itemName);
			if (name.equalsIgnoreCase("Bane of Arthropods")) {
				name = "Bane of Arth.";
			} else if (name.equalsIgnoreCase("Projectile Protection")) {
				name = "Projectile Prot";
			} else if (name.equalsIgnoreCase("Blast Protection")) {
				name = "Blast Prot";
			} else if (name.equalsIgnoreCase("Luck of the Sea")) {
				name = "Luck of Sea";
			} else if (name.equalsIgnoreCase("Turbo Mushrooms")) {
				name = "Turbo-Mush";
			}
			Utils.drawStringCentered(name, guiLeft + X_SIZE / 2, top + 8, true, 0xffffffdd);

			if (isChangingEnchLevel) {
				Utils.bindTexture(TEXTURE);
				GlStateManager.color(1, 1, 1, 1);
				Utils.drawTexturedRect(left + 96, top, 16, 16,
					96 / 512f, 112 / 512f, 265 / 512f, (265 + 16) / 512f, GL11.GL_NEAREST
				);
			}

			//Enchant level
			levelStr = "";
			levelWidth = fr.getStringWidth(levelStr);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2 - 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2 + 1, top + 4, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 4 - 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 4 + 1, 0x2d2102, false);
			fr.drawString(levelStr, left + 96 + 8 - levelWidth / 2, top + 4, 0xea82ff, false);
		}

		if (!isChangingEnchLevel && itemHoverX >= 0 && itemHoverY >= 0) {
			GlStateManager.disableDepth();
			Gui.drawRect(itemHoverX, itemHoverY, itemHoverX + 16, itemHoverY + 16,
				hoverLocked ? 0x80ff8080 : 0x80ffffff
			);
			GlStateManager.enableDepth();
		}

		Utils.graphics().nextStratum();

		renderOrbAnim(partialTicks);

		renderMouseStack(stackOnMouse, disallowClick, mouseX, mouseY,
			width, height, tooltipToDisplay
		);
		
	}

	private String getIconStr(HexItem item) {
		String levelStr = "";
		if (item.itemType != ItemType.UNKNOWN) {
			int potatoCount = 0;
			int killCount = 0;
			int warCount = 0;
			int ffdCount = 0;
			int recombCount = 0;
			int effLevel = 0;
			int starCount = 0;
			int singularityCount = 0;
			int tunerCount = 0;
			int manaDisintegratorCount = 0;
			int peaceCount = 0;
			int dungeonItem = 0;
			boolean shadowWarp = false;
			boolean witherShield = false;
			boolean implosion = false;
			String reforge = "";
			if (enchantingItem != null) {
				NBTTagCompound tagItem = enchantingItem.getTagCompound();
				if (tagItem != null) {
					NBTTagCompound ea = tagItem.getCompoundTag("ExtraAttributes");
					if (ea != null) {
						potatoCount = ea.getInteger("hot_potato_count");
						killCount = ea.getInteger("stats_book");
						warCount = ea.getInteger("art_of_war_count");
						ffdCount = ea.getInteger("farming_for_dummies_count");
						recombCount = ea.getInteger("rarity_upgrades");
						starCount = ea.getInteger("upgrade_level");
						singularityCount = ea.getInteger("wood_singularity_count");
						tunerCount = ea.getInteger("tuned_transmission");
						peaceCount = ea.getInteger("art_of_peace_count");
						manaDisintegratorCount = ea.getInteger("mana_disintegrator_count");
						dungeonItem = ea.getInteger("dungeon_item");
						reforge = ea.getString("modifier");
						NBTTagCompound enchs = ea.getCompoundTag("enchantments");
						NBTTagList scrolls = ea.getTagList("ability_scroll", 8);
						if (enchs != null) {
							effLevel = enchs.getInteger("efficiency");
						}
						if (scrolls != null) {
							for (int index = 0; index < scrolls.tagCount(); index++) {
								if (scrolls.getStringTagAt(index).equals("IMPLOSION_SCROLL")) {
									implosion = true;
								} else if (scrolls.getStringTagAt(index).equals("SHADOW_WARP_SCROLL")) {
									shadowWarp = true;
								} else if (scrolls.getStringTagAt(index).equals("WITHER_SHIELD_SCROLL")) {
									witherShield = true;
								}
							}
						}
					}
				}
			}
			if (item.itemType == ItemType.HOT_POTATO) {
				if (potatoCount < 10) levelStr = "" + potatoCount;
				else levelStr = "✔";

			} else if (item.itemType == ItemType.FUMING_POTATO) {
				if (potatoCount <= 10) levelStr = "" + 0;
				else if (potatoCount < 15) levelStr = "" + (potatoCount - 10);
				else levelStr = "✔";

			} else if (item.itemType == ItemType.BOOK_OF_STATS) {
				if (killCount > 0) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.ART_OF_WAR) {
				if (warCount > 0) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.FARMING_DUMMY) {
				if (ffdCount < 5) levelStr = "" + ffdCount;
				else levelStr = "✔";

			} else if (item.itemType == ItemType.RECOMB) {
				if (recombCount > 0) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.SILEX) {
				if (effLevel < 10) levelStr = "✖";
				else levelStr = "✔";

			} else if (item.isPowerScroll()) {
				levelStr = "✖";

			} else if (item.isMasterStar()) {
				levelStr = "✖";

			} else if (item.isDungeonStar()) {
				if (starCount >= item.itemType.getStarLevel()) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.WOOD_SINGULARITY) {
				if (singularityCount > 0) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.isHypeScroll()) {
				if (shadowWarp) levelStr = "✔";
				else if (implosion) levelStr = "✔";
				else if (witherShield) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.TUNER) {
				if (tunerCount >= 4) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.REFORGE) {
				if (item.getReforge().equalsIgnoreCase(reforge)) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.RANDOM_REFORGE) {
				levelStr = "?";

			} else if (item.itemType == ItemType.ART_OF_PEACE) {
				if (peaceCount > 0) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.MANA_DISINTEGRATOR) {
				if (manaDisintegratorCount >= 10) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.CONVERT_TO_DUNGEON) {
				if (dungeonItem > 0) levelStr = "✔";
				else levelStr = "✖";

			} else if (item.itemType == ItemType.RUBY_GEMSTONE) {
				levelStr = "❤";

			} else if (item.itemType == ItemType.AMETHYST_GEMSTONE) {
				levelStr = "❈";

			} else if (item.itemType == ItemType.SAPPHIRE_GEMSTONE) {
				levelStr = "✎";

			} else if (item.itemType == ItemType.JADE_GEMSTONE) {
				levelStr = "☘";

			} else if (item.itemType == ItemType.AMBER_GEMSTONE) {
				levelStr = "⸕";

			} else if (item.itemType == ItemType.TOPAZ_GEMSTONE) {
				levelStr = "✧";

			} else if (item.itemType == ItemType.JASPER_GEMSTONE) {
				levelStr = "❁";

			} else if (item.itemType == ItemType.OPAL_GEMSTONE) {
				levelStr = "❂";
			} else if (item.itemType == ItemType.ONYX_GEMSTONE) {
				levelStr = "☠";
			} else if (item.itemType == ItemType.AQUAMARINE_GEMSTONE) {
				levelStr = "α";
			} else if (item.itemType == ItemType.CITRINE_GEMSTONE) {
				levelStr = "☘";
			} else if (item.itemType == ItemType.PERIDOT_GEMSTONE) {
				levelStr = "☘";
			}
		} else {
			levelStr = "?";
		}
		return levelStr;
	}

	private void renderBaseTexture() {
		//Base Texture
		Utils.bindTexture(TEXTURE);
		GlStateManager.color(1, 1, 1, 1);
		Utils.drawTexturedRect(guiLeft, guiTop, X_SIZE, Y_SIZE,
			0, X_SIZE / 512f, 0, Y_SIZE / 512f, GL11.GL_NEAREST
		);
	}

	private List<String> renderSettings(int mouseX, int mouseY, List<String> tooltipToDisplay) {
		//Settings Buttons
		Utils.bindTexture(TEXTURE);
		GlStateManager.color(1, 1, 1, 1);
		//On Settings Button
		Utils.drawTexturedRect(guiLeft + 295, guiTop + 147, 16, 16,
			0, 16 / 512f, 387 / 512f, (387 + 16) / 512f, GL11.GL_NEAREST
		);
		//Sorting Settings Button
		float sortingMinU = NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantSorting * 16 / 512f;
		Utils.drawTexturedRect(guiLeft + 295, guiTop + 147 + 18, 16, 16,
			sortingMinU, sortingMinU + 16 / 512f, 419 / 512f, (419 + 16) / 512f, GL11.GL_NEAREST
		);
		//Ordering Settings Button
		float orderingMinU = NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantOrdering * 16 / 512f;
		Utils.drawTexturedRect(guiLeft + 295 + 18, guiTop + 147 + 18, 16, 16,
			orderingMinU, orderingMinU + 16 / 512f, 435 / 512f, (435 + 16) / 512f, GL11.GL_NEAREST
		);

		if (mouseX >= guiLeft + 294 && mouseX < guiLeft + 294 + 36 &&
			mouseY >= guiTop + 146 && mouseY < guiTop + 146 + 36) {
			int index = (mouseX - (guiLeft + 295)) / 18 + (mouseY - (guiTop + 147)) / 18 * 2;
			switch (index) {
				case 0:
					Gui.drawRect(guiLeft + 295, guiTop + 147, guiLeft + 295 + 16, guiTop + 147 + 16, 0x80ffffff);
					tooltipToDisplay = createTooltip("Enable GUI", 0, "On", "Off");
					break;
				case 1:
					Gui.drawRect(guiLeft + 295 + 18, guiTop + 147, guiLeft + 295 + 16 + 18, guiTop + 147 + 16, 0x80ffffff);
					tooltipToDisplay = createTooltip("Max Level",
						(NotEnoughUpdates.INSTANCE.config.enchantingSolvers.maxEnchLevel ? 0 : 1),
						"Enabled", "Disabled"
					);
					tooltipToDisplay.add(1, EnumChatFormatting.GRAY + "Show max level of enchant");
					tooltipToDisplay.add(2, EnumChatFormatting.GRAY + "from either hex or enchantment table");
					tooltipToDisplay.add(3, EnumChatFormatting.GRAY + "max level");
					break;
				case 2:
					Gui.drawRect(guiLeft + 295, guiTop + 147 + 18, guiLeft + 295 + 16, guiTop + 147 + 16 + 18, 0x80ffffff);
					tooltipToDisplay = createTooltip("Sort enchants...",
						NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantSorting,
						"By Cost", "Alphabetically"
					);
					break;
				case 3:
					Gui.drawRect(
						guiLeft + 295 + 18,
						guiTop + 147 + 18,
						guiLeft + 295 + 16 + 18,
						guiTop + 147 + 16 + 18,
						0x80ffffff
					);
					tooltipToDisplay = createTooltip("Order enchants...",
						NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantOrdering,
						"Ascending", "Descending"
					);
					break;
			}
		}
		return tooltipToDisplay;
	}

	private void renderScrollBars(List applicable, List removable, int mouseY) {
		//Left scroll bar
		{
			int offset;
			if (applicable.size() <= 6) {
				offset = 0;
			} else if (isScrollingLeft && clickedScrollOffset >= 0) {
				offset = mouseY - clickedScrollOffset;
				if (offset < 0) offset = 0;
				if (offset > 96 - 15) offset = 96 - 15;
			} else {
				offset = Math.round((96 - 15) * (leftScroll.getValue() / (float) ((applicable.size() - 6) * 16)));
			}
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 104, guiTop + 18 + offset, 12, 15,
				0, 12 / 512f, 313 / 512f, (313 + 15) / 512f, GL11.GL_NEAREST
			);
		}
		//Right scroll bar
		{
			int offset;
			if (removable.size() <= 6) {
				offset = 0;
			} else if (!isScrollingLeft && clickedScrollOffset >= 0) {
				offset = mouseY - clickedScrollOffset;
				if (offset < 0) offset = 0;
				if (offset > 96 - 15) offset = 96 - 15;
			} else {
				offset = Math.round((96 - 15) * (rightScroll.getValue() / (float) ((removable.size() - 6) * 16)));
			}
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + 344, guiTop + 18 + offset, 12, 15,
				0, 12 / 512f, 313 / 512f, (313 + 15) / 512f, GL11.GL_NEAREST
			);
		}
	}

	private void renderArrow() {
		//Enchant arrow
		if (arrowAmount.getValue() > 0) {
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			float w = 22 * arrowAmount.getValue();
			if (removingEnchantPlayerLevel < 0) {
				Utils.drawTexturedRect(guiLeft + 134, guiTop + 58, w, 16,
					0, w / 512f, 297 / 512f, (297 + 16) / 512f, GL11.GL_NEAREST
				);
			} else {
				Utils.drawTexturedRect(guiLeft + 230 - w, guiTop + 58, w, 16,
					(44 - w) / 512f, 44 / 512f, 297 / 512f, (297 + 16) / 512f, GL11.GL_NEAREST
				);
			}
		}
	}

	private void renderCancel() {
		int top = guiTop + 83;
		//Cancel button
		if (System.currentTimeMillis() - cancelButtonAnimTime < 500) {
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
				0, 48 / 512f, 342 / 512f, (342 + 14) / 512f, GL11.GL_NEAREST
			);
			Utils.drawStringCentered("Cancel", guiLeft + X_SIZE / 2 + 1 + 25, top + 18 + 9, false, 0xa04040);
		} else {
			Utils.bindTexture(TEXTURE);
			GlStateManager.color(1, 1, 1, 1);
			Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
				0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
			);
			Utils.drawStringCentered("Cancel", guiLeft + X_SIZE / 2 + 1 + 24, top + 18 + 8, false, 0xa04040);
		}
	}

	private void renderOrbAnim(float partialTicks) {
		//Orb animation
		orbDisplay.renderOrbs(guiLeft, guiTop, partialTicks);
	}

	private void renderMouseStack(
		HexStack stackOnMouse, boolean disallowClick,
		int mouseX, int mouseY, int width, int height,
		List<String> tooltipToDisplay
	) {
		if (stackOnMouse != null) {
			if (disallowClick) {
				Utils.drawItemStack(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BARRIER), mouseX - 8, mouseY - 8);
			} else {
				Utils.drawItemStack(stackOnMouse.real, mouseX - 8, mouseY - 8);
			}
		} else if (tooltipToDisplay != null) {
			Utils.drawHoveringText(tooltipToDisplay, mouseX, mouseY, width, height, -1);
		}
	}

	private void renderEnchantBook(ScaledResolution scaledresolution, float partialTicks) {
		if (bookModel == null) bookModel = new BookModel(mc().getEntityModels().bakeLayer(ModelLayers.BOOK));
		float open = bookOpenLast + (bookOpen - bookOpenLast) * partialTicks;
		float page = pageOpenLast + (pageOpen - pageOpenLast) * partialTicks;
		int centre = guiLeft + X_SIZE / 2;
		Utils.graphics().book(bookModel, ENCHANTMENT_TABLE_BOOK_TEXTURE, 55, open, page, centre - 40, guiTop + 16, centre + 40, guiTop + 60);
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	private boolean isInEnchanting() {
		return currentState == EnchantState.ADDING_ENCHANT || currentState == EnchantState.HAS_ITEM ||
			currentState == EnchantState.SWITCHING_DONT_UPDATE;
	}

	private boolean isInHex() {
		return currentState == EnchantState.HAS_ITEM_IN_HEX || currentState == EnchantState.INVALID_ITEM_HEX ||
			currentState == EnchantState.NO_ITEM_IN_HEX;
	}

	private boolean isInGemstones() {
		return currentState == EnchantState.HAS_ITEM_IN_GEMSTONE || currentState == EnchantState.ADDING_GEMSTONE ||
			currentState == EnchantState.APPLYING_GEMSTONE;
	}

	public boolean mouseInput(int mouseX, int mouseY) {
		if (Mouse.getEventButtonState() &&
			(currentState == EnchantState.HAS_ITEM || currentState == EnchantState.ADDING_ENCHANT ||
				currentState == EnchantState.HAS_ITEM_IN_HEX || currentState == EnchantState.ADDING_BOOK ||
				currentState == EnchantState.ADDING_GEMSTONE || currentState == EnchantState.APPLYING_GEMSTONE ||
				currentState == EnchantState.HAS_ITEM_IN_BOOKS)) {
			if (mouseY > guiTop + 6 && mouseY < guiTop + 6 + 15) {
				String pageStr = "Page: " + currentPage + "/" + expectedMaxPage;
				int pageStrLen = FontRenderer.INSTANCE.getStringWidth(pageStr);

				int click = -1;
				if (mouseX > guiLeft + X_SIZE / 2 - pageStrLen / 2 - 2 - 15 &&
					mouseX <= guiLeft + X_SIZE / 2 - pageStrLen / 2 - 2) {
					click = 17;
				} else if (mouseX > guiLeft + X_SIZE / 2 + pageStrLen / 2 + 2 &&
					mouseX <= guiLeft + X_SIZE / 2 + pageStrLen / 2 + 2 + 15) {
					click = 35;
				}

				if (click >= 0) {
					if (currentState == EnchantState.ADDING_ENCHANT || currentState == EnchantState.ADDING_BOOK) {
						if (Mouse.getEventButtonState()) {
							if (screen == null) return true;
							onClick(45, 0, 0);

							cancelButtonAnimTime = System.currentTimeMillis();
						}
					} else {
						if (screen == null) return true;
						onClick(click, 0, 0);
					}
					return true;
				}
			}
		}

		// Cancel button
		if (currentState == EnchantState.HAS_ITEM ||
			currentState == EnchantState.HAS_ITEM_IN_BOOKS || currentState == EnchantState.HAS_ITEM_IN_GEMSTONE) {
			if (Mouse.getEventButtonState()) {
				int top = guiTop + 83;

				if (!isChangingEnchLevel && mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48 &&
					mouseY > top + 18 && mouseY <= top + 18 + 14) {
					if (screen == null) return true;
					leftScroll.setValue(0);
					rightScroll.setValue(0);
					if (currentState != EnchantState.ADDING_BOOK) {
						onClick(45, 0, 0);
						if (isInGemstones()) {
							currentState = EnchantState.HAS_ITEM_IN_GEMSTONE;
						}
					} else {
						currentState = EnchantState.HAS_ITEM_IN_BOOKS;
					}
					searchField.setText("");
					cancelButtonAnimTime = System.currentTimeMillis();
					enchanterCurrentItem = null;
				}

				if (mouseX > guiLeft + X_SIZE / 2 - searchField.getWidth() / 2 &&
					mouseX < guiLeft + X_SIZE / 2 + searchField.getWidth() / 2 &&
					mouseY > guiTop + 80 && mouseY < guiTop + 96) {
					searchField.mouseClicked(mouseX, mouseY, Mouse.getEventButton());
				} else {
					searchField.setFocus(false);
				}
			} else if (Mouse.getEventButton() < 0 && searchField.getFocus() && Mouse.isButtonDown(0)) {
				searchField.mouseClickMove(mouseX, mouseY, 0, 0);
			}
		} else if (currentState == EnchantState.ADDING_ENCHANT && !enchanterEnchLevels.isEmpty()) {
			if (Mouse.getEventButtonState()) {
				int left = guiLeft + X_SIZE / 2 - 56;
				int top = guiTop + 83;

				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);

				if (!isChangingEnchLevel && mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48 &&
					mouseY > top + 18 && mouseY <= top + 18 + 14) {
					if (screen == null) return true;
					onClick(45, 0, 0);

					cancelButtonAnimTime = System.currentTimeMillis();
				} else if (!isChangingEnchLevel && enchanterCurrentEnch != null &&
					(mouseX > left + 16 && mouseX <= left + 96 &&
						mouseY > top && mouseY <= top + 16) ||
					(mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1 &&
						mouseY > top + 18 && mouseY <= top + 18 + 14)) {
					if (screen == null) return true;
					onClick(enchanterCurrentEnch.slotIndex, 0, 0);

					int playerXpLevel = mc().player.experienceLevel;
					if (playerXpLevel >= enchanterCurrentEnch.xpCost) {
						if (removingEnchantPlayerLevel >= 0 && enchanterCurrentEnch.level == removingEnchantPlayerLevel) {
							orbDisplay.spawnExperienceOrbs(X_SIZE / 2, 66, X_SIZE / 2, 36, 3);
						} else {
							orbDisplay.spawnExperienceOrbs(mouseX - guiLeft, mouseY - guiTop, X_SIZE / 2, 66, 0);
						}
					}

					confirmButtonAnimTime = System.currentTimeMillis();
				} else if (mouseX > left + 96 && mouseX <= left + 96 + 16) {
					if (!isChangingEnchLevel) {
						if (mouseY > top && mouseY < top + 16) {
							isChangingEnchLevel = true;
							return true;
						}
					} else {
						List<Enchantment> before = new ArrayList<>();
						List<Enchantment> after = new ArrayList<>();

						for (Enchantment ench : enchanterEnchLevels.values()) {
							if (ench.level < enchanterCurrentEnch.level) {
								before.add(ench);
							} else if (ench.level > enchanterCurrentEnch.level) {
								after.add(ench);
							}
						}

						before.sort(Comparator.comparingInt(o -> -o.level));
						after.sort(Comparator.comparingInt(o -> o.level));

						int bSize = before.size();
						int aSize = after.size();
						for (int i = 0; i < bSize + aSize; i++) {
							Enchantment ench;
							int yIndex;
							if (i < bSize) {
								yIndex = -i - 1;
								ench = before.get(i);
							} else {
								yIndex = i - bSize + 1;
								ench = after.get(i - bSize);
							}

							if (mouseY > top + 16 * yIndex && mouseY <= top + 16 * yIndex + 16) {
								enchanterCurrentEnch = ench;
								isChangingEnchLevel = false;
								return true;
							}
						}
					}
				}

				if (isChangingEnchLevel) {
					isChangingEnchLevel = false;
					return true;
				}
			}
		} else if (currentState == EnchantState.ADDING_BOOK) {
			if (Mouse.getEventButtonState()) {
				int left = guiLeft + X_SIZE / 2 - 56;
				int top = guiTop + 83;

				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);

				if (!isChangingEnchLevel && mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48 &&
					mouseY > top + 18 && mouseY <= top + 18 + 14) {
					if (screen == null) return true;
					/*onClick(45, 0, 0);*/

					cancelButtonAnimTime = System.currentTimeMillis();
					currentState = EnchantState.HAS_ITEM_IN_BOOKS;
					enchanterCurrentItem = null;
				} else if (!isChangingEnchLevel && enchanterCurrentItem != null &&
					(mouseX > left + 16 && mouseX <= left + 96 &&
						mouseY > top && mouseY <= top + 16) ||
					(mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1 &&
						mouseY > top + 18 && mouseY <= top + 18 + 14)) {
					if (screen == null) return true;
					onClick(enchanterCurrentItem.slotIndex, 0, 0);

					if (removingEnchantPlayerLevel >= 0 && enchanterCurrentItem.level == removingEnchantPlayerLevel) {
						orbDisplay.spawnExperienceOrbs(X_SIZE / 2, 66, X_SIZE / 2, 36, 3);
					} else {
						orbDisplay.spawnExperienceOrbs(mouseX - guiLeft, mouseY - guiTop, X_SIZE / 2, 66, 0);
					}

					confirmButtonAnimTime = System.currentTimeMillis();
					enchanterCurrentItem = null;
					currentState = EnchantState.HAS_ITEM_IN_BOOKS;
				} else if (mouseX > left + 96 && mouseX <= left + 96 + 16) {
					if (!isChangingEnchLevel) {
						if (mouseY > top && mouseY < top + 16) {
							isChangingEnchLevel = true;
							return true;
						}
					} else {
						List<HexItem> before = new ArrayList<>();
						List<HexItem> after = new ArrayList<>();

						for (HexItem item : enchanterItemLevels.values()) {
							if (item.level < enchanterCurrentItem.level) {
								before.add(item);
							} else if (item.level > enchanterCurrentItem.level) {
								after.add(item);
							}
						}

						before.sort(Comparator.comparingInt(o -> -o.level));
						after.sort(Comparator.comparingInt(o -> o.level));

						int bSize = before.size();
						int aSize = after.size();
						for (int i = 0; i < bSize + aSize; i++) {
							HexItem item;
							int yIndex;
							if (i < bSize) {
								yIndex = -i - 1;
								item = before.get(i);
							} else {
								yIndex = i - bSize + 1;
								item = after.get(i - bSize);
							}

							if (mouseY > top + 16 * yIndex && mouseY <= top + 16 * yIndex + 16) {
								enchanterCurrentItem = item;
								isChangingEnchLevel = false;
								return true;
							}
						}
					}
				}

				if (isChangingEnchLevel) {
					isChangingEnchLevel = false;
					return true;
				}
			}
		} else if (currentState == EnchantState.HAS_ITEM_IN_HEX) {
			if (Mouse.getEventButtonState()) {
				int left = guiLeft + X_SIZE / 2 - 56;
				int top = guiTop + 83;

				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);

				if (!isChangingEnchLevel && mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48 &&
					mouseY > top + 18 && mouseY <= top + 18 + 14) {
					/*if (screen == null) return true;
					onClick(45, 0, 0);

					cancelButtonAnimTime = System.currentTimeMillis();
					currentState = EnchantState.HAS_ITEM_IN_BOOKS;
					enchanterCurrentItem = null;*/
				} else if (!isChangingEnchLevel && enchanterCurrentItem != null &&
					(mouseX > left + 16 && mouseX <= left + 96 &&
						mouseY > top && mouseY <= top + 16) ||
					(mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1 &&
						mouseY > top + 18 && mouseY <= top + 18 + 14)) {
					if (screen == null) return true;
					onClick(enchanterCurrentItem.slotIndex, 0, 0);
					enchantingItem = null;
					if (removingEnchantPlayerLevel >= 0 && enchanterCurrentItem.level == removingEnchantPlayerLevel) {
						orbDisplay.spawnExperienceOrbs(X_SIZE / 2, 66, X_SIZE / 2, 36, 3);
					} else {
						orbDisplay.spawnExperienceOrbs(mouseX - guiLeft, mouseY - guiTop, X_SIZE / 2, 66, 0);
					}

					confirmButtonAnimTime = System.currentTimeMillis();
					//enchanterCurrentItem = null;
					//currentState = EnchantState.HAS_ITEM_IN_BOOKS;
				} else if (mouseX > left + 96 && mouseX <= left + 96 + 16) {
					if (!isChangingEnchLevel) {
						if (mouseY > top && mouseY < top + 16) {
							isChangingEnchLevel = true;
							return true;
						}
					} else {
						List<HexItem> before = new ArrayList<>();
						List<HexItem> after = new ArrayList<>();

						for (HexItem item : enchanterItemLevels.values()) {
							if (item.level < enchanterCurrentItem.level) {
								before.add(item);
							} else if (item.level > enchanterCurrentItem.level) {
								after.add(item);
							}
						}

						before.sort(Comparator.comparingInt(o -> -o.level));
						after.sort(Comparator.comparingInt(o -> o.level));

						int bSize = before.size();
						int aSize = after.size();
						for (int i = 0; i < bSize + aSize; i++) {
							HexItem item;
							int yIndex;
							if (i < bSize) {
								yIndex = -i - 1;
								item = before.get(i);
							} else {
								yIndex = i - bSize + 1;
								item = after.get(i - bSize);
							}

							if (mouseY > top + 16 * yIndex && mouseY <= top + 16 * yIndex + 16) {
								enchanterCurrentItem = item;
								isChangingEnchLevel = false;
								return true;
							}
						}
					}
				}

				if (isChangingEnchLevel) {
					isChangingEnchLevel = false;
					return true;
				}
			}
		} else if (currentState == EnchantState.ADDING_GEMSTONE || currentState == EnchantState.APPLYING_GEMSTONE) {
			if (Mouse.getEventButtonState()) {
				int left = guiLeft + X_SIZE / 2 - 56;
				int top = guiTop + 83;

				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 - 1 - 48, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);
				Utils.drawTexturedRect(guiLeft + X_SIZE / 2 + 1, top + 18, 48, 14,
					0, 48 / 512f, 328 / 512f, (328 + 14) / 512f, GL11.GL_NEAREST
				);

				if (!isChangingEnchLevel && mouseX > guiLeft + X_SIZE / 2 + 1 && mouseX <= guiLeft + X_SIZE / 2 + 1 + 48 &&
					mouseY > top + 18 && mouseY <= top + 18 + 14) {
					if (screen == null) return true;
					if (currentState != EnchantState.APPLYING_GEMSTONE) {
						onClick(45, 0, 0);

						cancelButtonAnimTime = System.currentTimeMillis();
						currentState = EnchantState.HAS_ITEM_IN_GEMSTONE;
						enchanterCurrentItem = null;
					} else {
						currentState = EnchantState.ADDING_ENCHANT;
						enchanterCurrentItem = null;
					}
				} else if (!isChangingEnchLevel && enchanterCurrentItem != null &&
					(mouseX > left + 16 && mouseX <= left + 96 &&
						mouseY > top && mouseY <= top + 16) ||
					(mouseX > guiLeft + X_SIZE / 2 - 1 - 48 && mouseX <= guiLeft + X_SIZE / 2 - 1 &&
						mouseY > top + 18 && mouseY <= top + 18 + 14) && currentState == EnchantState.APPLYING_GEMSTONE) {
					if (screen == null) return true;
					onClick(enchanterCurrentItem.slotIndex, 0, 0);
					enchantingItem = null;
					if (removingEnchantPlayerLevel >= 0 && enchanterCurrentItem.level == removingEnchantPlayerLevel) {
						orbDisplay.spawnExperienceOrbs(X_SIZE / 2, 66, X_SIZE / 2, 36, 3);
					} else {
						orbDisplay.spawnExperienceOrbs(mouseX - guiLeft, mouseY - guiTop, X_SIZE / 2, 66, 0);
					}

					confirmButtonAnimTime = System.currentTimeMillis();
					enchanterCurrentItem = null;
					currentState = EnchantState.ADDING_GEMSTONE;
				} else if (mouseX > left + 96 && mouseX <= left + 96 + 16) {
					if (!isChangingEnchLevel) {
						if (mouseY > top && mouseY < top + 16) {
							isChangingEnchLevel = true;
							return true;
						}
					} else {
						List<HexItem> before = new ArrayList<>();
						List<HexItem> after = new ArrayList<>();

						for (HexItem item : enchanterItemLevels.values()) {
							if (item.level < enchanterCurrentItem.level) {
								before.add(item);
							} else if (item.level > enchanterCurrentItem.level) {
								after.add(item);
							}
						}

						before.sort(Comparator.comparingInt(o -> -o.level));
						after.sort(Comparator.comparingInt(o -> o.level));

						int bSize = before.size();
						int aSize = after.size();
						for (int i = 0; i < bSize + aSize; i++) {
							HexItem item;
							int yIndex;
							if (i < bSize) {
								yIndex = -i - 1;
								item = before.get(i);
							} else {
								yIndex = i - bSize + 1;
								item = after.get(i - bSize);
							}

							if (mouseY > top + 16 * yIndex && mouseY <= top + 16 * yIndex + 16) {
								enchanterCurrentItem = item;
								isChangingEnchLevel = false;
								return true;
							}
						}
					}
				}

				if (isChangingEnchLevel) {
					isChangingEnchLevel = false;
					return true;
				}
			}
		}

		if (!Mouse.getEventButtonState() && Mouse.getEventButton() < 0 && clickedScrollOffset != -1) {
			if (isInEnchanting()) {
				LerpingInteger lerpingInteger = isClickedScrollLeft ? leftScroll : rightScroll;
				List<Enchantment> enchantsList = isClickedScrollLeft ? applicable : removable;

				if (enchantsList.size() > 6) {
					int newOffset = mouseY - clickedScrollOffset;

					int newScroll = Math.round(newOffset * (float) ((enchantsList.size() - 6) * 16) / (96 - 15));
					int max = (enchantsList.size() - 6) * 16;

					if (newScroll > max) newScroll = max;
					if (newScroll < 0) newScroll = 0;

					lerpingInteger.setValue(newScroll);
				}
			} else {
				LerpingInteger lerpingInteger = isClickedScrollLeft ? leftScroll : rightScroll;
				List<HexItem> itemsList = isClickedScrollLeft ? applicableItem : removableItem;

				if (itemsList.size() > 6) {
					int newOffset = mouseY - clickedScrollOffset;

					int newScroll = Math.round(newOffset * (float) ((itemsList.size() - 6) * 16) / (96 - 15));
					int max = (itemsList.size() - 6) * 16;

					if (newScroll > max) newScroll = max;
					if (newScroll < 0) newScroll = 0;

					lerpingInteger.setValue(newScroll);
				}
			}
		}

		//Config options
		if (Mouse.getEventButtonState()) {
			if (mouseX >= guiLeft + 294 && mouseX < guiLeft + 294 + 36 &&
				mouseY >= guiTop + 146 && mouseY < guiTop + 146 + 36) {
				int index = (mouseX - (guiLeft + 295)) / 18 + (mouseY - (guiTop + 147)) / 18 * 2;

				int direction = Mouse.getEventButton() == 0 ? 1 : -1;

				switch (index) {
					case 0: {
						NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enableHexGUI = false;
						break;
					}
					case 1: {
						NotEnoughUpdates.INSTANCE.config.enchantingSolvers.maxEnchLevel =
							!NotEnoughUpdates.INSTANCE.config.enchantingSolvers.maxEnchLevel;
						break;
					}
					case 2: {
						int val = NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantSorting;
						val += direction;
						if (val < 0) val = 1;
						if (val > 1) val = 0;
						NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantSorting = val;
						break;
					}
					case 3: {
						int val = NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantOrdering;
						val += direction;
						if (val < 0) val = 1;
						if (val > 1) val = 0;
						NotEnoughUpdates.INSTANCE.config.enchantingSolvers.enchantOrdering = val;
						break;
					}
				}
			}
		}

		if (Mouse.getEventButton() == 0) {
			if (Mouse.getEventButtonState()) {
				if (isInEnchanting()) {
					if (mouseX > guiLeft + 104 && mouseX < guiLeft + 104 + 12) {
						int offset;
						if (applicable.size() <= 6) {
							offset = 0;
						} else {
							offset = Math.round((96 - 15) * (leftScroll.getValue() / (float) ((applicable.size() - 6) * 16)));
						}
						if (mouseY >= guiTop + 18 + offset && mouseY < guiTop + 18 + offset + 15) {
							isClickedScrollLeft = true;
							clickedScrollOffset = mouseY - offset;
						}
					} else if (mouseX > guiLeft + 344 && mouseX < guiLeft + 344 + 12) {
						int offset;
						if (removable.size() <= 6) {
							offset = 0;
						} else {
							offset = Math.round((96 - 15) * (rightScroll.getValue() / (float) ((removable.size() - 6) * 16)));
						}
						if (mouseY >= guiTop + 18 + offset && mouseY < guiTop + 18 + offset + 15) {
							isClickedScrollLeft = false;
							clickedScrollOffset = mouseY - offset;
						}
					}
				} else {
					if (mouseX > guiLeft + 104 && mouseX < guiLeft + 104 + 12) {
						int offset;
						if (applicableItem.size() <= 6) {
							offset = 0;
						} else {
							offset = Math.round((96 - 15) * (leftScroll.getValue() / (float) ((applicableItem.size() - 6) * 16)));
						}
						if (mouseY >= guiTop + 18 + offset && mouseY < guiTop + 18 + offset + 15) {
							isClickedScrollLeft = true;
							clickedScrollOffset = mouseY - offset;
						}
					} else if (mouseX > guiLeft + 344 && mouseX < guiLeft + 344 + 12) {
						int offset;
						if (removableItem.size() <= 6) {
							offset = 0;
						} else {
							offset = Math.round((96 - 15) * (rightScroll.getValue() / (float) ((removableItem.size() - 6) * 16)));
						}
						if (mouseY >= guiTop + 18 + offset && mouseY < guiTop + 18 + offset + 15) {
							isClickedScrollLeft = false;
							clickedScrollOffset = mouseY - offset;
						}
					}
				}
			} else {
				clickedScrollOffset = -1;
			}
		}

		if (mouseY > guiTop + 18 && mouseY < guiTop + 18 + 96) {
			if (mouseX > guiLeft + 8 && mouseX < guiLeft + 8 + 96) {
				if (Mouse.getEventButton() == 0 && Mouse.getEventButtonState() &&
					HexStack.of(mc().player.containerMenu.getCarried()) == null) {
					if (isInEnchanting()) {
						for (int i = 0; i < 7; i++) {
							int index = i + leftScroll.getValue() / 16;
							if (applicable.size() <= index) break;

							int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								Enchantment ench = applicable.get(index);

								if (screen == null) return true;
								if (currentState == EnchantState.HAS_ITEM) {
									onClick(ench.slotIndex, 0, 0);
								} else if (currentState == EnchantState.ADDING_ENCHANT) {
									onClick(45, 0, 0);

									cancelButtonAnimTime = System.currentTimeMillis();
								}

								return true;
							}
						}
					} else if (!isInHex() && !isInGemstones()) {
						for (int i = 0; i < 7; i++) {
							int index = i + leftScroll.getValue() / 16;
							if (applicableItem.size() <= index) break;

							int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								HexItem item = applicableItem.get(index);

								if (screen == null) return true;
								if (currentState == EnchantState.HAS_ITEM_IN_BOOKS) {
									currentState = EnchantState.ADDING_BOOK;
									enchanterCurrentItem = item;
								} else if (currentState == EnchantState.ADDING_BOOK && enchanterCurrentItem == item) {
									currentState = EnchantState.HAS_ITEM_IN_BOOKS;
									onClick(item.slotIndex, 0, 0);

									cancelButtonAnimTime = System.currentTimeMillis();
								} else {
									currentState = EnchantState.HAS_ITEM_IN_BOOKS;
									enchanterCurrentItem = null;
								}

								return true;
							}
						}
					} else if (isInHex() && !isInGemstones()) {
						for (int i = 0; i < 7; i++) {
							int index = i + leftScroll.getValue() / 16;
							if (applicableItem.size() <= index) break;

							int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								HexItem item = applicableItem.get(index);

								if (screen == null) return true;
								currentState = EnchantState.HAS_ITEM_IN_BOOKS;
								onClick(item.slotIndex, 0, 0);

								//cancelButtonAnimTime = System.currentTimeMillis();

								return true;
							}
						}
					} else if (currentState == EnchantState.ADDING_GEMSTONE || currentState == EnchantState.APPLYING_GEMSTONE) {
						for (int i = 0; i < 7; i++) {
							int index = i + leftScroll.getValue() / 16;
							if (applicableItem.size() <= index) break;

							int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								HexItem item = applicableItem.get(index);

								if (screen == null) return true;
								if (currentState == EnchantState.ADDING_GEMSTONE) {
									currentState = EnchantState.APPLYING_GEMSTONE;
									enchanterCurrentItem = item;
								} else if (currentState == EnchantState.APPLYING_GEMSTONE && enchanterCurrentItem == item) {
									currentState = EnchantState.ADDING_GEMSTONE;
									onClick(item.slotIndex, 0, 0);

									cancelButtonAnimTime = System.currentTimeMillis();
								} else {
									currentState = EnchantState.ADDING_GEMSTONE;
									enchanterCurrentItem = null;
								}

								//cancelButtonAnimTime = System.currentTimeMillis();

								return true;
							}
						}
					} else if (currentState == EnchantState.HAS_ITEM_IN_GEMSTONE) {
						for (int i = 0; i < 7; i++) {
							int index = i + leftScroll.getValue() / 16;
							if (applicableItem.size() <= index) break;

							int top = guiTop - (leftScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 8 && mouseX <= guiLeft + 8 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								HexItem item = applicableItem.get(index);

								if (screen == null) return true;
								onClick(item.slotIndex, 0, 0);

								cancelButtonAnimTime = System.currentTimeMillis();

								//cancelButtonAnimTime = System.currentTimeMillis();

								return true;
							}
						}
					}
				}

				isScrollingLeft = true;
			} else if (mouseX > guiLeft + 248 && mouseX < guiLeft + 248 + 96) {
				if (Mouse.getEventButton() == 0 && Mouse.getEventButtonState() &&
					HexStack.of(mc().player.containerMenu.getCarried()) == null) {
					if (isInEnchanting()) {
						for (int i = 0; i < 7; i++) {
							int index = i + rightScroll.getValue() / 16;
							if (removable.size() <= index) break;

							int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								Enchantment ench = removable.get(index);

								if (screen == null) return true;
								if (currentState == EnchantState.HAS_ITEM || currentState == EnchantState.HAS_ITEM_IN_HEX) {
									onClick(ench.slotIndex, 0, 0);
								} else if (currentState == EnchantState.ADDING_ENCHANT) {
									onClick(45, 0, 0);

									cancelButtonAnimTime = System.currentTimeMillis();
								}

								return true;
							}
						}
					} else if (currentState == EnchantState.ADDING_GEMSTONE) {
						for (int i = 0; i < 7; i++) {
							int index = i + rightScroll.getValue() / 16;
							if (removableItem.size() <= index) break;

							int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								HexItem item = removableItem.get(index);

								if (screen == null) return true;
								if (currentState == EnchantState.ADDING_GEMSTONE) {
									currentState = EnchantState.APPLYING_GEMSTONE;
									enchanterCurrentItem = item;
								} else if (currentState == EnchantState.APPLYING_GEMSTONE && enchanterCurrentItem == item) {
									currentState = EnchantState.ADDING_GEMSTONE;
									onClick(item.slotIndex, 0, 0);

									cancelButtonAnimTime = System.currentTimeMillis();
								} else {
									currentState = EnchantState.ADDING_GEMSTONE;
									enchanterCurrentItem = null;
								}

								return true;
							}
						}

					} else {
						for (int i = 0; i < 7; i++) {
							int index = i + rightScroll.getValue() / 16;
							if (removableItem.size() <= index) break;

							int top = guiTop - (rightScroll.getValue() % 16) + 18 + 16 * i;
							if (mouseX > guiLeft + 248 && mouseX <= guiLeft + 248 + 96 &&
								mouseY > top && mouseY <= top + 16) {
								HexItem item = removableItem.get(index);

								if (screen == null) return true;
								if (currentState == EnchantState.HAS_ITEM_IN_BOOKS) {
									currentState = EnchantState.ADDING_BOOK;
									enchanterCurrentItem = item;
								} else if (currentState == EnchantState.ADDING_BOOK && enchanterCurrentItem == item) {
									currentState = EnchantState.HAS_ITEM_IN_BOOKS;
									onClick(item.slotIndex, 0, 0);

									cancelButtonAnimTime = System.currentTimeMillis();
								} else {
									currentState = EnchantState.HAS_ITEM_IN_BOOKS;
									enchanterCurrentItem = null;
								}

								return true;
							}
						}
					}
				}
				isScrollingLeft = false;
			}
		}
		int scroll = Mouse.getEventDWheel();
		if (scroll != 0) {
			if (scroll > 0) {
				scroll = -16;
			} else {
				scroll = 16;
			}

			LerpingInteger lerpingInteger = isScrollingLeft ? leftScroll : rightScroll;
			int elementsCount;
			if (isInEnchanting()) {
				elementsCount = isScrollingLeft ? applicable.size() : removable.size();
			} else {
				elementsCount = isScrollingLeft ? applicableItem.size() : removableItem.size();
			}
			int max = (elementsCount - 6) * 16;

			int newTarget = lerpingInteger.getTarget() + scroll;
			if (newTarget > max) newTarget = max;
			if (newTarget < 0) newTarget = 0;

			if (newTarget != lerpingInteger.getTarget()) {
				lerpingInteger.resetTimer();
				lerpingInteger.setTarget(newTarget);
			}
		}

		if (mouseX > guiLeft + 102 && mouseX < guiLeft + 102 + 160) {
			if ((mouseY > guiTop + 133 && mouseY < guiTop + 133 + 54) ||
				(mouseY > guiTop + 133 + 54 + 4 && mouseY < guiTop + 133 + 54 + 4 + 18)) {
				if (currentState == EnchantState.ADDING_ENCHANT) {
					if (Mouse.getEventButtonState()) {
						if (screen == null) return true;
						onClick(45, 0, 0);

						cancelButtonAnimTime = System.currentTimeMillis();
					}
					return true;
				} else {
					return pickUp(mouseX, mouseY);
				}
			}
		}
		if (mouseX >= guiLeft + 173 && mouseX < guiLeft + 173 + 18 &&
			mouseY >= guiTop + 57 && mouseY < guiTop + 57 + 18) {
			if (currentState == EnchantState.ADDING_ENCHANT) {
				if (Mouse.getEventButtonState()) {
					if (screen == null) return true;
					onClick(45, 0, 0);

					cancelButtonAnimTime = System.currentTimeMillis();
				}
				return true;
			} else {
					return pickUp(mouseX, mouseY);
				}
		}
		return true;
	}

	/** Envoie le clic, sauf si l'achat depasse le seuil d'alerte et n'a pas ete confirme. */
	private void onClick(int slot, int button, int mode) {
		var mc = Minecraft.getInstance();
		if (mc.gameMode == null || mc.player == null || screen == null) return;
		if (!confirmPrice(slot)) return;
		boolean middle = mode == 3 || (mode == 0 && button == 0);
		mc.gameMode.handleContainerInput(screen.getMenu().containerId, slot, middle ? 2 : button,
			middle ? ContainerInput.CLONE : ContainerInput.PICKUP, mc.player);
	}

	/** Alerte de prix du Hex : un second clic sur la meme case dans les 5 secondes confirme. */
	private boolean confirmPrice(int slot) {
		double limit = NotEnoughUpdates.INSTANCE.config.enchantingSolvers.hexOverpayWarning;
		HexStack stack = HexStack.of(screen.getMenu().getSlot(slot).getItem());
		if (limit < 1 || stack == null) return true;
		List<String> lore = stack.raw();
		for (int i = 0; i + 1 < lore.size(); i++) {
			if (!Utils.cleanColour(lore.get(i)).equals("Bazaar Price")) continue;
			Matcher matcher = Pattern.compile("([,.0-9]+) Coins").matcher(Utils.cleanColour(lore.get(i + 1)));
			if (!matcher.matches()) return true;
			if (Double.parseDouble(matcher.group(1).replace(",", "")) < limit) return true;
			if (pendingPriceSlot == slot && System.currentTimeMillis() - pendingPriceTime < 5000) {
				pendingPriceSlot = -1;
				return true;
			}
			pendingPriceSlot = slot;
			pendingPriceTime = System.currentTimeMillis();
			Utils.addChatMessage("\u00a7c[NEU] " + stack.getDisplayName() + "\u00a7c will cost you \u00a76" + matcher.group(1)
				+ "\u00a7c coins. Click again to confirm.");
			return false;
		}
		return true;
	}

	/** Clic normal sur la case de l'inventaire (ou l'objet a ameliorer) sous la souris. */
	private boolean pickUp(int mouseX, int mouseY) {
		var mc = Minecraft.getInstance();
		if (!Mouse.getEventButtonState() || screen == null || mc.gameMode == null || mc.player == null) return true;
		var slots = screen.getMenu().slots;
		Slot target = null;
		for (int i = 0; i < 36; i++) {
			int x = guiLeft + 102 + 18 * (i % 9), y = guiTop + 133 + 18 * (i / 9) + (i >= 27 ? 4 : 0);
			if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) target = slots.get(slots.size() - 36 + i);
		}
		if (mouseX >= guiLeft + 173 && mouseX < guiLeft + 191 && mouseY >= guiTop + 57 && mouseY < guiTop + 75) {
			target = slots.get(isInHex() ? 22 : 19);
		}
		if (target != null && !SlotLocking.getInstance().isSlotLocked(target)) {
			mc.gameMode.handleContainerInput(screen.getMenu().containerId, target.index, Mouse.getEventButton() == 1 ? 1 : 0,
				mc.hasShiftDown() ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP, mc.player);
		}
		return true;
	}

	public boolean isTyping() {
		return currentState == EnchantState.HAS_ITEM && searchField.getFocus();
	}

	public void keyTyped(char c, int key) {
		if (!isTyping()) return;
		if (key == Keyboard.KEY_ESCAPE) {
			searchField.setFocus(false);
			return;
		}
		searchField.keyTyped(c, key);
		tickCounter = 19;
	}

	public void mouseReleased() {
		clickedScrollOffset = -1;
	}

	/** Menu du serveur, vu comme dans le code d'origine. */
	private final class HexChest {
		HexStack stack(int index) {
			var slots = screen.getMenu().slots;
			return index < slots.size() - 36 ? HexStack.of(slots.get(index).getItem()) : null;
		}

		int size() {
			return screen.getMenu().slots.size() - 36;
		}

		Slot getSlot(int index) {
			return screen.getMenu().slots.get(index);
		}
	}

	private String fixName(String name) {
		name = name.replace("Enrichment", "Enrich");
		if (name.equalsIgnoreCase("Hot Potato Book")) {
			name = "Hot Potato";
		} else if (name.equalsIgnoreCase("Fuming Potato Book")) {
			name = "Fuming Potato";
		} else if (name.equalsIgnoreCase("Recombobulator 3000")) {
			name = "Recombobulator";
		} else if (name.contains("Power Scroll")) {
			name = name.replace("Power ", "");
		} else if (name.contains("\u272a")) {
			name = name.replaceAll("[^✪]*", "");
		} else if (name.equalsIgnoreCase("First Master Star")) {
			name = "Master Star \u00a7c➊";
		} else if (name.equalsIgnoreCase("Second Master Star")) {
			name = "Master Star \u00a7c➋";
		} else if (name.equalsIgnoreCase("Third Master Star")) {
			name = "Master Star \u00a7c➌";
		} else if (name.equalsIgnoreCase("Fourth Master Star")) {
			name = "Master Star \u00a7c➍";
		} else if (name.equalsIgnoreCase("Fifth Master Star")) {
			name = "Master Star \u00a7c➎";
		} else if (name.equalsIgnoreCase("The Art Of Peace")) {
			name = "Art Of Peace";
		} else if (name.equalsIgnoreCase("Mana Disintegrator")) {
			name = "M Disintegrator";
		} else if (name.equalsIgnoreCase("Intelligence Enrich")) {
			name = "Int Enrich";
		} else if (name.equalsIgnoreCase("Critical Damage Enrich")) {
			name = "Cd Enrich";
		} else if (name.equalsIgnoreCase("Strength Enrich")) {
			name = "Str Enrich";
		} else if (name.equalsIgnoreCase("Magic Find Enrich")) {
			name = "Mf Enrich";
		} else if (name.equalsIgnoreCase("Ferocity Enrich")) {
			name = "Fero Enrich";
		} else if (name.equalsIgnoreCase("Sea Creature Chance Enrich")) {
			name = "SCC Enrich";
		} else if (name.equalsIgnoreCase("Attack Speed Enrich")) {
			name = "Atk Spd Enrich";
		}
		return name;
	}
}
