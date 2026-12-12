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
package io.github.moulberry.notenoughupdates.miscfeatures;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.util.PackTheme;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** Seule la table des textures connectees (CTM) est portee ; le reste de BetterContainers viendra avec les menus ameliores. */
public class BetterContainers {
	private static final Identifier TEXTURE_ID = Identifier.parse("notenoughupdates:dynamic_chest_inventory");

	/** Menu actuellement redessine (null : rendu vanilla). */
	private static Object overriding = null;
	private static String signature = "";
	private static boolean hasTexture = false;
	private static long lastRenderMillis = 0;
	private static int textColour = 0x404040;

	public static boolean isOverriding(Object screen) {
		return overriding == screen;
	}

	public static int getTextColour() {
		return 0xff000000 | textColour;
	}

	/** Texture a dessiner a la place du fond de coffre, ou null pour garder celle du jeu. */
	public static Identifier background(AbstractContainerScreen<?> screen) {
		overriding = null;
		var neu = NotEnoughUpdates.INSTANCE;
		var cfg = neu.config.improvedSBMenu;
		if (!cfg.enableSbMenus || !neu.hasSkyblockScoreboard() || !(screen.getMenu() instanceof ChestMenu menu)) return null;
		String title = Utils.cleanColour(screen.getTitle().getString());
		if (title.toLowerCase(Locale.ROOT).trim().startsWith("navigate the maze")) return null;

		int size = menu.getRowCount() * 9;
		boolean ultrasequencer = title.startsWith("Ultrasequencer") && !title.contains("Stakes");
		boolean superpairs = title.startsWith("Superpairs") && !title.contains("Stakes");
		char[] kinds = new char[size];
		boolean anyItem = false, anyBlank = false;
		for (int i = 0; i < size; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			anyItem |= !stack.isEmpty();
			boolean button = isButtonStack(stack);
			if (ultrasequencer && itemPath(stack).endsWith("_dye")) button = false;
			if (superpairs && i > 9 && i < size - 9) button = false;
			if (isBlankStack(stack)) {
				kinds[i] = 'n';
				anyBlank = true;
			} else if (isToggle(stack, "click to disable!")) kinds[i] = '1';
			else if (isToggle(stack, "click to enable!")) kinds[i] = '0';
			else kinds[i] = button ? 'b' : 's';
		}

		long now = System.currentTimeMillis();
		if (!anyItem) {
			// le contenu arrive juste apres l'ouverture : on garde un instant le dessin precedent
			if (!hasTexture || now - lastRenderMillis > 200) return null;
		} else {
			if (!anyBlank) return null;
			PackTheme.refresh();
			boolean pack = cfg.matchResourcePack && PackTheme.isCustom();
			// le style « Light 1 » est dessine avec les gris vanilla : c'est lui qu'on recolore
			int background = pack ? 3 : cfg.backgroundStyle, buttons = pack ? 3 : cfg.buttonStyle;
			String next = background + ":" + buttons + ":" + (pack ? java.util.Arrays.hashCode(PackTheme.palette()) : 0) + ":" + new String(kinds);
			if (!next.equals(signature) || !hasTexture) {
				signature = next;
				hasTexture = generate(kinds, background, buttons, pack);
				if (!hasTexture) return null;
			}
			lastRenderMillis = now;
		}
		overriding = screen;
		return TEXTURE_ID;
	}

	private static String itemPath(ItemStack stack) {
		return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	/** Vitre noire sans nom : le decor de fond des menus. */
	public static boolean isBlankStack(ItemStack stack) {
		return itemPath(stack).equals("black_stained_glass_pane")
			&& Utils.cleanColour(stack.getHoverName().getString()).trim().isEmpty();
	}

	private static boolean isToggle(ItemStack stack, String text) {
		var lore = stack.get(DataComponents.LORE);
		return lore != null && lore.lines().size() == 1
			&& Utils.cleanColour(lore.lines().get(0).getString()).equalsIgnoreCase(text);
	}

	/** Objets non dessines : ils font partie du fond genere. */
	public static boolean shouldRenderStack(ItemStack stack) {
		return !isBlankStack(stack) && !isToggle(stack, "click to disable!") && !isToggle(stack, "click to enable!");
	}

	private static boolean isButtonStack(ItemStack stack) {
		if (stack.isEmpty() || itemPath(stack).endsWith("stained_glass_pane")) return false;
		return NotEnoughUpdates.INSTANCE.manager.getInternalNameForItem(stack) == null
			&& !isToggle(stack, "click to disable!") && !isToggle(stack, "click to enable!");
	}

	private static NativeImage read(String path) throws IOException {
		var resource = Minecraft.getInstance().getResourceManager()
			.getResource(Identifier.parse("notenoughupdates:dynamic_54/" + path));
		if (resource.isEmpty()) throw new IOException(path);
		try (InputStream in = resource.get().open()) {
			return NativeImage.read(in);
		}
	}

	/** Image du style choisi, ou celle du style 1 si ce style ne la fournit pas. */
	private static NativeImage styled(int style, String file) throws IOException {
		try {
			return read("style" + Math.max(1, Math.min(10, style + 1)) + "/" + file);
		} catch (IOException e) {
			return read("style1/" + file);
		}
	}

	private static boolean generate(char[] kinds, int backgroundStyle, int buttonStyle, boolean pack) {
		textColour = 0x404040;
		var config = Minecraft.getInstance().getResourceManager().getResource(Identifier.parse(
			"notenoughupdates:dynamic_54/style" + Math.max(1, Math.min(10, backgroundStyle + 1)) + "/dynamic_config.json"));
		if (config.isPresent()) {
			try (var reader = config.get().openAsReader()) {
				textColour = (int) Long.parseLong(JsonParser.parseReader(reader).getAsJsonObject().get("text-colour").getAsString(), 16);
			} catch (Exception ignored) {
			}
		}
		try (NativeImage slotImage = styled(buttonStyle, "dynamic_54_slot_ctm.png");
			 NativeImage buttonImage = styled(buttonStyle, "dynamic_54_button_ctm.png");
			 NativeImage on = read("toggle_on.png");
			 NativeImage off = read("toggle_off.png")) {
			NativeImage base = styled(backgroundStyle, "dynamic_54.png");
			int mult = base.getWidth() / 256;
			if (pack) {
				PackTheme.recolour(base);
				PackTheme.recolour(slotImage);
				PackTheme.recolour(buttonImage);
				textColour = PackTheme.textColor(0x404040) & 0xFFFFFF;
			}
			boolean[][] slots = new boolean[9][kinds.length / 9];
			boolean[][] buttons = new boolean[9][kinds.length / 9];
			for (int i = 0; i < kinds.length; i++) {
				buttons[i % 9][i / 9] = kinds[i] == 'b';
				slots[i % 9][i / 9] = kinds[i] != 'b' && kinds[i] != 'n';
			}
			for (int i = 0; i < kinds.length; i++) {
				int xi = i % 9, yi = i / 9;
				if (kinds[i] == 'n') continue;
				int x = 7 * mult + xi * 18 * mult, y = 17 * mult + yi * 18 * mult;
				if (kinds[i] == '1' || kinds[i] == '0') {
					NativeImage toggle = kinds[i] == '1' ? on : off;
					for (int dx = 0; dx < 18 * mult; dx++) {
						for (int dy = 0; dy < 18 * mult; dy++) {
							int argb = toggle.getPixel(dx * toggle.getWidth() / (18 * mult), dy * toggle.getHeight() / (18 * mult));
							if ((argb >>> 24) >= 10) base.setPixel(x + dx, y + dy, argb);
						}
					}
					continue;
				}
				boolean[][] same = buttons[xi][yi] ? buttons : slots;
				NativeImage ctm = buttons[xi][yi] ? buttonImage : slotImage;
				int index = getCTMIndex(at(same, xi, yi - 1), at(same, xi + 1, yi), at(same, xi, yi + 1), at(same, xi - 1, yi),
					at(same, xi - 1, yi - 1), at(same, xi + 1, yi - 1), at(same, xi + 1, yi + 1), at(same, xi - 1, yi + 1));
				int u = (index % 12) * 19 * mult, v = (index / 12) * 19 * mult;
				for (int dx = 0; dx < 18 * mult; dx++) {
					for (int dy = 0; dy < 18 * mult; dy++) {
						if (u + dx < ctm.getWidth() && v + dy < ctm.getHeight()) base.setPixel(x + dx, y + dy, ctm.getPixel(u + dx, v + dy));
					}
				}
			}
			Minecraft.getInstance().getTextureManager().register(TEXTURE_ID, new DynamicTexture(() -> "neu chest menu", base));
			return true;
		} catch (Exception e) {
			NotEnoughUpdates.LOGGER.warn("[NEU] Fond de menu SkyBlock indisponible", e);
			return false;
		}
	}

	private static boolean at(boolean[][] grid, int x, int y) {
		return x >= 0 && x < grid.length && y >= 0 && y < grid[x].length && grid[x][y];
	}

	public static int getCTMIndex(
		boolean up,
		boolean right,
		boolean down,
		boolean left,
		boolean upleft,
		boolean upright,
		boolean downright,
		boolean downleft
	) {
		if (up && right && down && left) {
			if (upleft && upright && downright && downleft) {
				return 26;
			} else if (upleft && upright && downright && !downleft) {
				return 33;
			} else if (upleft && upright && !downright && downleft) {
				return 32;
			} else if (upleft && upright && !downright && !downleft) {
				return 11;
			} else if (upleft && !upright && downright && downleft) {
				return 44;
			} else if (upleft && !upright && downright && !downleft) {
				return 35;
			} else if (upleft && !upright && !downright && downleft) {
				return 10;
			} else if (upleft && !upright && !downright && !downleft) {
				return 20;
			} else if (!upleft && upright && downright && downleft) {
				return 45;
			} else if (!upleft && upright && downright && !downleft) {
				return 23;
			} else if (!upleft && upright && !downright && downleft) {
				return 34;
			} else if (!upleft && upright && !downright && !downleft) {
				return 8;
			} else if (!upleft && !upright && downright && downleft) {
				return 22;
			} else if (!upleft && !upright && downright && !downleft) {
				return 9;
			} else if (!upleft && !upright && !downright && downleft) {
				return 21;
			} else {
				return 46;
			}
		} else if (up && right && down && !left) {
			if (!upright && !downright) {
				return 6;
			} else if (!upright) {
				return 28;
			} else if (!downright) {
				return 30;
			} else {
				return 25;
			}
		} else if (up && right && !down && left) {
			if (!upleft && !upright) {
				return 18;
			} else if (!upleft) {
				return 40;
			} else if (!upright) {
				return 42;
			} else {
				return 38;
			}
		} else if (up && right && !down && !left) {
			if (!upright) {
				return 16;
			} else {
				return 37;
			}
		} else if (up && !right && down && left) {
			if (!upleft && !downleft) {
				return 19;
			} else if (!upleft) {
				return 43;
			} else if (!downleft) {
				return 41;
			} else {
				return 27;
			}
		} else if (up && !right && down && !left) {
			return 24;
		} else if (up && !right && !down && left) {
			if (!upleft) {
				return 17;
			} else {
				return 39;
			}
		} else if (up && !right && !down && !left) {
			return 36;
		} else if (!up && right && down && left) {
			if (!downleft && !downright) {
				return 7;
			} else if (!downleft) {
				return 31;
			} else if (!downright) {
				return 29;
			} else {
				return 14;
			}
		} else if (!up && right && down && !left) {
			if (!downright) {
				return 4;
			} else {
				return 13;
			}
		} else if (!up && right && !down && left) {
			return 2;
		} else if (!up && right && !down && !left) {
			return 1;
		} else if (!up && !right && down && left) {
			if (!downleft) {
				return 5;
			} else {
				return 15;
			}
		} else if (!up && !right && down && !left) {
			return 12;
		} else if (!up && !right && !down && left) {
			return 3;
		} else {
			return 0;
		}
	}
}
