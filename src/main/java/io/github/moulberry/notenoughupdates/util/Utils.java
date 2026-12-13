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

package io.github.moulberry.notenoughupdates.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Port 26.x de Utils. L'original dessine en OpenGL immediat (GlStateManager, GL11) ; ici le dessin passe par
 * le GuiGraphicsExtractor courant, fourni a chaque frame via {@link #beginFrame}. Les methodes gardent les
 * memes noms et signatures pour que le code appelant (NEUOverlay...) reste le plus proche possible de l'original.
 */
public class Utils {
	// ---------------------------------------------------------------- etat de rendu

	private static GuiGraphicsExtractor graphics;
	private static Identifier boundTexture;
	private static int tint = 0xFFFFFFFF;

	private static final Map<Identifier, int[]> TEXTURE_SIZES = new HashMap<>();

	/** A appeler au debut de chaque frame de rendu, avant tout dessin. */
	public static void beginFrame(GuiGraphicsExtractor g) {
		graphics = g;
		boundTexture = null;
		tint = 0xFFFFFFFF;
		appliedFactor = 1f;
		resetGuiScale();
	}

	public static GuiGraphicsExtractor graphics() { return graphics; }

	/** Equivalent de TextureManager.bindTexture : la texture est utilisee par les drawTexturedRect suivants. */
	public static void bindTexture(Identifier texture) { boundTexture = texture; }

	public static Identifier getBoundTexture() { return boundTexture; }

	/** Equivalent de GlStateManager.color(r, g, b, a). */
	public static void color(float r, float g, float b, float a) {
		tint = (clamp255(a) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
	}

	private static int clamp255(float v) { return Math.max(0, Math.min(255, Math.round(v * 255f))); }

	// ---------------------------------------------------------------- echelle GUI

	private static final LinkedList<Integer> guiScales = new LinkedList<>();
	private static float appliedFactor = 1f;

	private static int windowScale() { return Minecraft.getInstance().getWindow().getGuiScale(); }

	private static GuiScale scaleFor(int scale) {
		var w = Minecraft.getInstance().getWindow();
		int s = Math.max(1, scale);
		return new GuiScale(s, (int) Math.ceil(w.getWidth() / (double) s), (int) Math.ceil(w.getHeight() / (double) s));
	}

	public static void resetGuiScale() {
		guiScales.clear();
		applyScale(windowScale());
	}

	public static GuiScale peekGuiScale() {
		return scaleFor(guiScales.isEmpty() ? windowScale() : guiScales.peek());
	}

	/**
	 * Echelle des overlays choisie par « Edit Gui Scale », pour pushGuiScale (0 = celle du jeu). Comme en 1.8.9, elle
	 * est limitee a ce que la fenetre permet ; « Auto » prend la plus grande possible.
	 */
	public static int hudScale() {
		int setting = io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.config.locationedit.guiScale;
		return setting == 0 ? 0 : Minecraft.getInstance().getWindow().calculateScale(setting == 4 ? 0 : setting, false);
	}

	/** Dimensions de l'ecran a l'echelle des overlays. */
	public static GuiScale hudGuiScale() {
		int scale = hudScale();
		return scaleFor(scale == 0 ? windowScale() : scale);
	}

	public static GuiScale pushGuiScale(int scale) {
		if (scale < 0) {
			if (!guiScales.isEmpty()) guiScales.pop();
		} else {
			guiScales.push(scale == 0 ? windowScale() : scale);
		}
		int newScale = guiScales.isEmpty() ? windowScale() : Math.max(0, guiScales.peek());
		if (newScale == 0) newScale = windowScale();
		applyScale(newScale);
		return scaleFor(newScale);
	}

	/** Reproduit le changement de facteur d'echelle en modifiant la matrice 2D courante. */
	private static void applyScale(int scale) {
		if (graphics == null) return;
		float factor = windowScale() / (float) Math.max(1, scale);
		if (factor != appliedFactor) {
			graphics.pose().scale(factor / appliedFactor, factor / appliedFactor);
			appliedFactor = factor;
		}
	}

	/** Convertit une coordonnee souris (echelle de la fenetre) vers l'echelle GUI courante (peekGuiScale). */
	public static int scaleMouse(double coord) {
		return (int) (coord * windowScale() / (double) peekGuiScale().getScaleFactor());
	}

	// ---------------------------------------------------------------- dessin de textures

	public static void drawTexturedRect(float x, float y, float width, float height) {
		drawTexturedRect(x, y, width, height, 0, 1, 0, 1, 0);
	}

	/** Le parametre filter (GL_NEAREST / GL_LINEAR) est ignore : le filtrage est fixe par la texture. */
	public static void drawTexturedRect(float x, float y, float width, float height, int filter) {
		drawTexturedRect(x, y, width, height, 0, 1, 0, 1, filter);
	}

	public static void drawTexturedRect(
		float x, float y, float width, float height, float uMin, float uMax, float vMin, float vMax
	) {
		drawTexturedRect(x, y, width, height, uMin, uMax, vMin, vMax, 0);
	}

	public static void drawTexturedRect(
		float x, float y, float width, float height, float uMin, float uMax, float vMin, float vMax, int filter
	) {
		if (graphics == null || boundTexture == null || width <= 0 || height <= 0) return;
		Identifier texture = org.neu.unofficial.util.PackTheme.auto(boundTexture);
		int[] size = textureSize(texture);
		int tw = size[0], th = size[1];
		int regionW = Math.max(1, Math.round((uMax - uMin) * tw));
		int regionH = Math.max(1, Math.round((vMax - vMin) * th));
		// On dessine a la taille de la region puis on met a l'echelle : gere les coordonnees flottantes.
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(width / regionW, height / regionH);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0,
			uMin * tw, vMin * th, regionW, regionH, regionW, regionH, tw, th, tint
		);
		graphics.pose().popMatrix();
	}

	public static int[] textureSize(Identifier id) {
		return TEXTURE_SIZES.computeIfAbsent(id, k -> {
			var tex = Minecraft.getInstance().getTextureManager().getTexture(k).getTexture();
			return new int[]{tex.getWidth(0), tex.getHeight(0)};
		});
	}

	public static void drawRect(int left, int top, int right, int bottom, int argb) {
		if (graphics == null) return;
		graphics.fill(Math.min(left, right), Math.min(top, bottom), Math.max(left, right), Math.max(top, bottom), argb);
	}

	// ---------------------------------------------------------------- texte

	private static Font font() { return Minecraft.getInstance().font; }

	public static boolean isWithinRect(int x, int y, int topLeftX, int topLeftY, int width, int height) {
		return topLeftX <= x && x < topLeftX + width && topLeftY <= y && y < topLeftY + height;
	}

	public static int getStringWidth(String s) { return font().width(s); }

	public static void drawStringScaled(String str, float x, float y, boolean shadow, int colour, float factor) {
		if (graphics == null) return;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(factor, factor);
		graphics.text(font(), LegacyTextAdapter.of(str), 0, 0, (colour >>> 24) == 0 ? colour | 0xFF000000 : colour, shadow);
		graphics.pose().popMatrix();
	}

	public static void drawStringCenteredScaledMaxWidth(String str, float x, float y, boolean shadow, int len, int colour) {
		int strLen = font().width(str);
		float factor = Math.min(1, len / (float) strLen);
		int newLen = Math.min(strLen, len);
		float fontHeight = 8 * factor;
		drawStringScaled(str, x - newLen / 2f, y - fontHeight / 2, shadow, colour, factor);
	}

	public static void drawStringCenteredScaled(String str, float x, float y, boolean shadow, int len, int colour) {
		drawStringCenteredScaledMaxWidth(str, x, y, shadow, len, colour);
	}

	public static void drawStringScaledMaxWidth(String str, float x, float y, boolean shadow, int len, int colour) {
		float factor = Math.min(1, len / (float) Math.max(1, font().width(str)));
		drawStringScaled(str, x, y, shadow, colour, factor);
	}

	private static final char[] SUFFIXES = {'k', 'm', 'b', 't'};
	private static final java.text.DecimalFormat SIMPLE_DOUBLE = new java.text.DecimalFormat("0.0");

	public static String shortNumberFormat(double n, int iteration) {
		if (n < 3 && n > 0) return SIMPLE_DOUBLE.format(n);
		if (n < 1000 && iteration == 0) return String.valueOf((int) n);
		double d = ((long) n / 100) / 10.0;
		boolean isRound = (d * 10) % 10 == 0;
		return d < 1000 ?
			(isRound || d > 9.99 ? (int) d * 10 / 10 : String.valueOf(d)) + String.valueOf(SUFFIXES[iteration])
			: shortNumberFormat(d, iteration + 1);
	}

	// ---------------------------------------------------------------- items / infobulles

	public static void drawItemStack(ItemStack stack, int x, int y) {
		if (graphics == null || stack == null) return;
		graphics.item(stack, x, y);
		graphics.itemDecorations(font(), stack, x, y);
	}

	public static void drawItemStack(ItemStack stack, int x, int y, boolean overlay) {
		if (overlay) drawItemStack(stack, x, y);
		else if (graphics != null && stack != null) graphics.item(stack, x, y);
	}

	public static void drawItemStackWithoutGlint(ItemStack stack, int x, int y) {
		drawItemStack(stack, x, y);
	}

	public static Component legacy(String s) { return LegacyTextAdapter.of(s); }

	public static int displayWidth() { return Minecraft.getInstance().getWindow().getWidth(); }

	public static int displayHeight() { return Minecraft.getInstance().getWindow().getHeight(); }

	public static void drawHoveringText(List<String> lines, int mouseX, int mouseY, int screenWidth, int screenHeight, int maxWidth) {
		drawHoveringText(lines, mouseX, mouseY);
	}

	/** Dessine le texte (decoupe sur la largeur) et retourne la hauteur utilisee. */
	public static int renderStringTrimWidth(String str, boolean shadow, int x, int y, int width, int colour, int maxLines) {
		var lines = font().split(LegacyTextAdapter.of(str), Math.max(10, width));
		int i = 0;
		for (var l : lines) {
			if (maxLines > 0 && i >= maxLines) break;
			graphics.text(font(), l, x, y + i * 9, (colour >>> 24) == 0 ? colour | 0xFF000000 : colour, shadow);
			i++;
		}
		return Math.max(1, i) * 9;
	}

	public static void drawHoveringText(List<String> lines, int mouseX, int mouseY) {
		if (graphics == null || lines == null || lines.isEmpty()) return;
		List<Component> comps = new ArrayList<>(lines.size());
		for (String l : lines) comps.add(LegacyTextAdapter.of(l));
		// Dessin immediat : la file « tooltip pour la frame suivante » est deja videe quand NEU dessine apres l'ecran.
		net.minecraft.resources.Identifier style = org.neu.unofficial.util.NeuItemStacks.rarityTooltipStyle(lines);
		try {
			List<net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent> parts = new ArrayList<>();
			for (Component c : comps) parts.add(net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent.create(c.getVisualOrderText()));
			if (tooltipMethod == null) {
				for (var m : net.minecraft.client.gui.GuiGraphicsExtractor.class.getMethods()) {
					if (m.getName().equals("tooltip") && m.getParameterCount() >= 6 && m.getParameterTypes()[1] == List.class) tooltipMethod = m;
				}
			}
			Object[] args = tooltipMethod.getParameterCount() == 7
				? new Object[]{font(), parts, mouseX, mouseY, net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner.INSTANCE, style, false}
				: new Object[]{font(), parts, mouseX, mouseY, net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner.INSTANCE, style};
			tooltipMethod.invoke(graphics, args);
		} catch (ReflectiveOperationException | RuntimeException e) {
			graphics.setComponentTooltipForNextFrame(font(), comps, mouseX, mouseY, style);
		}
	}

	private static java.lang.reflect.Method tooltipMethod;

	// ---------------------------------------------------------------- divers

	public static List<String> createList(String... values) {
		List<String> list = new ArrayList<>();
		Collections.addAll(list, values);
		return list;
	}

	public static String cleanColour(String in) {
		return in.replaceAll("(?i)\\u00A7.", "");
	}

	public static String cleanColourNotModifiers(String in) {
		return in.replaceAll("(?i)\\u00A7[0-9a-f]", "");
	}

	public static String prettyCase(String str) {
		return str.substring(0, 1).toUpperCase(Locale.ROOT) + str.substring(1).toLowerCase(Locale.ROOT);
	}

	public static String[] rarityArr = new String[]{
		"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "SPECIAL", "VERY SPECIAL", "SUPREME",
		"^^ THAT ONE IS DIVINE ^^"
	};
	public static String[] rarityArrC = new String[]{
		"\u00a7f\u00a7lCOMMON", "\u00a7a\u00a7lUNCOMMON", "\u00a79\u00a7lRARE", "\u00a75\u00a7lEPIC",
		"\u00a76\u00a7lLEGENDARY", "\u00a7d\u00a7lMYTHIC", "\u00a7c\u00a7lSPECIAL", "\u00a7c\u00a7lVERY SPECIAL",
		"\u00a7b\u00a7lDIVINE",
	};

	public static int getRarityFromLore(JsonArray lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = lore.get(i).getAsString();
			for (int j = 0; j < rarityArrC.length; j++) {
				if (line.startsWith(rarityArrC[j])) return j;
			}
		}
		return -1;
	}

	public static String getDiscordInvite() {
		return "github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric/issues"; // support de ce port non officiel (pas celui de l'equipe NEU)
	}

	public static void recursiveDelete(java.io.File file) {
		if (file.isDirectory() && !java.nio.file.Files.isSymbolicLink(file.toPath())) {
			java.io.File[] children = file.listFiles();
			if (children != null) for (java.io.File child : children) recursiveDelete(child);
		}
		file.delete();
	}

	public static void playPressSound() {
		var neu = io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE;
		if (neu != null && neu.config != null && !neu.config.misc.guiButtonClicks) return;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	public static void addChatMessage(@NotNull String message) {
		var player = Minecraft.getInstance().player;
		if (player != null) player.sendSystemMessage(LegacyTextAdapter.of(message));
	}

	// Util.OS.openUri existe en 26.2 mais a disparu en 26.3 : on utilise une methode identique pour les deux versions.
	public static void openUrl(String url) {
		try {
			String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
			String[] cmd = os.contains("win") ? new String[]{"rundll32", "url.dll,FileProtocolHandler", url}
				: os.contains("mac") ? new String[]{"open", url} : new String[]{"xdg-open", url};
			new ProcessBuilder(cmd).start();
		} catch (java.io.IOException e) {
			e.printStackTrace();
		}
	}

	public static net.minecraft.world.item.ItemStack createItemStack(io.github.moulberry.notenoughupdates.compat.LegacyItem item, String displayName, String... lore) {
		return createItemStack(item, displayName, item.damage(), 1, lore);
	}

	public static net.minecraft.world.item.ItemStack createItemStack(io.github.moulberry.notenoughupdates.compat.LegacyItem item, String displayName, int damage, String... lore) {
		return createItemStack(item, displayName, damage, 1, lore);
	}

	public static net.minecraft.world.item.ItemStack createItemStackArray(io.github.moulberry.notenoughupdates.compat.LegacyItem item, String displayName, String[] lore) {
		return createItemStack(item, displayName, item.damage(), 1, lore);
	}

	public static net.minecraft.world.item.ItemStack createItemStack(io.github.moulberry.notenoughupdates.compat.LegacyItem item, String displayName, int damage, int amount, String... lore) {
		var stack = new net.minecraft.world.item.ItemStack(item.resolve(damage), amount);
		stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, legacy(displayName));
		java.util.List<net.minecraft.network.chat.Component> l = new java.util.ArrayList<>();
		for (String s : lore) l.add(legacy(s));
		stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(l));
		return stack;
	}

	public static net.minecraft.world.item.ItemStack createSkull(String displayName, String uuid, String value) {
		return createSkull(displayName, uuid, value, null);
	}

	public static net.minecraft.world.item.ItemStack createSkull(String displayName, String uuid, String value, String[] lore) {
		var stack = org.neu.unofficial.util.NeuItemStacks.headFromTexture(value);
		stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, legacy(displayName));
		if (lore != null) {
			java.util.List<net.minecraft.network.chat.Component> l = new java.util.ArrayList<>();
			for (String s : lore) l.add(legacy(s));
			stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(l));
		}
		return stack;
	}

	public static String getClipboard() {
		return Minecraft.getInstance().keyboardHandler.getClipboard();
	}

	public static boolean isShiftKeyDown() {
		return io.github.moulberry.notenoughupdates.compat.Keyboard.isKeyDown(io.github.moulberry.notenoughupdates.compat.Keyboard.KEY_LSHIFT) ||
			io.github.moulberry.notenoughupdates.compat.Keyboard.isKeyDown(io.github.moulberry.notenoughupdates.compat.Keyboard.KEY_RSHIFT);
	}

	/** Les codes chroma (\u00a7z) ne sont pas encore geres : retourne le texte tel quel. */
	public static String chromaStringByColourCode(String str) {
		return str;
	}

	public static void copyToClipboard(String str) {
		Minecraft.getInstance().keyboardHandler.setClipboard(str);
	}

	public static Slot getSlotUnderMouse(AbstractContainerScreen<?> container) {
		return container.hoveredSlot;
	}

	/** Petit adaptateur pour ne pas dupliquer la conversion des codes de couleur. */
	private static final class LegacyTextAdapter {
		static Component of(String s) { return org.neu.unofficial.util.LegacyText.toComponent(s); }
	}

	public static final com.google.common.base.Splitter PATH_SPLITTER = com.google.common.base.Splitter.on(".").omitEmptyStrings().limit(2);

	// --- Aides JSON (portees de l'original) ---
	public static float getElementAsFloat(JsonElement element, float def) {
		if (element == null) return def;
		if (!element.isJsonPrimitive()) return def;
		JsonPrimitive prim = element.getAsJsonPrimitive();
		if (!prim.isNumber()) return def;
		return prim.getAsFloat();
	}

	public static int getElementAsInt(JsonElement element, int def) {
		if (element == null) return def;
		if (!element.isJsonPrimitive()) return def;
		JsonPrimitive prim = element.getAsJsonPrimitive();
		if (!prim.isNumber()) return def;
		return prim.getAsInt();
	}

	public static long getElementAsLong(JsonElement element, long def) {
		if (element == null) return def;
		if (!element.isJsonPrimitive()) return def;
		JsonPrimitive prim = element.getAsJsonPrimitive();
		if (!prim.isNumber()) return def;
		return prim.getAsLong();
	}

	public static String getElementAsString(JsonElement element, String def) {
		if (element == null) return def;
		if (!element.isJsonPrimitive()) return def;
		JsonPrimitive prim = element.getAsJsonPrimitive();
		if (!prim.isString()) return def;
		return prim.getAsString();
	}

	public static boolean getElementAsBool(JsonElement element, boolean def) {
		if (element == null) return def;
		if (!element.isJsonPrimitive()) return def;
		JsonPrimitive prim = element.getAsJsonPrimitive();
		if (!prim.isBoolean()) return def;
		return prim.getAsBoolean();
	}

	public static JsonElement getElement(JsonElement element, String path) {
		List<String> path_split = PATH_SPLITTER.splitToList(path);
		if (element instanceof JsonObject) {
			JsonElement e = element.getAsJsonObject().get(path_split.get(0));
			if (path_split.size() > 1) {
				return getElement(e, path_split.get(1));
			} else {
				return e;
			}
		} else {
			return element;
		}
	}

	public static JsonElement getElementOrDefault(JsonElement element, String path, JsonElement def) {
		JsonElement result = getElement(element, path);
		return result != null ? result : def;
	}

	public static void showOutdatedRepoNotification(String missingFile) {
		showOutdatedRepoNotification(missingFile, null);
	}

	private static long lastOutdatedRepoMessage = 0;

	public static void showOutdatedRepoNotification(String missingFile, Throwable exception) {
		if (System.currentTimeMillis() - lastOutdatedRepoMessage < 10000) return;
		lastOutdatedRepoMessage = System.currentTimeMillis();
		var neu = io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE;
		if (neu != null && neu.config != null && !neu.config.notifications.outdatedRepo) {
			System.err.println("[NEU] Repo issue: " + missingFile);
			if (exception != null) exception.printStackTrace();
			return;
		}
		addChatMessage("\u00a7c[NEU] Repo data is missing or out of date: " + missingFile +
			". Try /neuresetrepo, then restart your game.");
		if (exception != null) exception.printStackTrace();
	}

	public static int checkItemType(JsonArray lore, boolean contains, String... typeMatches) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			int returnType = checkItemTypeLine(lore.get(i).getAsString(), contains, typeMatches);
			if (returnType != -1) return returnType;
		}
		return -1;
	}

	public static int checkItemType(String[] lore, boolean contains, String... typeMatches) {
		for (int i = lore.length - 1; i >= 0; i--) {
			int returnType = checkItemTypeLine(lore[i], contains, typeMatches);
			if (returnType != -1) return returnType;
		}
		return -1;
	}

	public static int checkItemType(List<String> lore, boolean contains, String... typeMatches) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			int returnType = checkItemTypeLine(lore.get(i), contains, typeMatches);
			if (returnType != -1) return returnType;
		}
		return -1;
	}

	private static int checkItemTypeLine(String line, boolean contains, String... typeMatches) {
		for (String rarity : rarityArr) {
			for (int j = 0; j < typeMatches.length; j++) {
				String a = rarity + " " + typeMatches[j];
				String b = rarity + " DUNGEON " + typeMatches[j];
				if (contains ? (line.trim().contains(a) || line.trim().contains(b))
					: (line.trim().endsWith(a) || line.trim().endsWith(b))) {
					return j;
				}
			}
		}
		return -1;
	}

	public static int parseRomanNumeral(String input) {
		int prevVal = 0;
		int total = 0;
		for (int i = input.length() - 1; i >= 0; i--) {
			int val;
			char ch = input.charAt(i);
			switch (ch) {
				case 'I': val = 1; break;
				case 'V': val = 5; break;
				case 'X': val = 10; break;
				case 'L': val = 50; break;
				case 'C': val = 100; break;
				case 'D': val = 500; break;
				case 'M': val = 1000; break;
				default: throw new IllegalArgumentException("Invalid Roman Numeral Character: " + ch);
			}
			if (val < prevVal) val = -val;
			total += val;
			prevVal = val;
		}
		return total;
	}

	public static int parseIntOrRomanNumeral(String input) {
		if (input.charAt(0) < 'A') return Integer.parseInt(input);
		return parseRomanNumeral(input);
	}

	public static java.util.UUID parseDashlessUUID(String dashlessUuid) {
		java.math.BigInteger most = new java.math.BigInteger(dashlessUuid.substring(0, 16), 16);
		java.math.BigInteger least = new java.math.BigInteger(dashlessUuid.substring(16, 32), 16);
		return new java.util.UUID(most.longValue(), least.longValue());
	}

	public static void drawStringCentered(String str, float x, float y, boolean shadow, int colour) {
		if (graphics == null) return;
		float x2 = x - font().width(str) / 2f;
		float y2 = y - 8 / 2f;
		drawStringScaled(str, x2, y2, shadow, colour, 1f);
	}

	public static void drawItemStackLinear(ItemStack stack, int x, int y) {
		drawItemStack(stack, x, y, false);
	}

	/** Nom a gauche, valeur alignee a droite sur la largeur donnee (version simplifiee de l'original). */
	public static void renderAlignedString(String first, String second, float x, float y, int length) {
		int w = font().width(first + " " + second);
		if (w >= length) {
			drawStringScaled(first + " " + second, x, y, true, 0xFFFFFFFF, length / (float) w);
		} else {
			drawStringScaled(first, x, y, true, 0xFFFFFFFF, 1f);
			drawStringScaled(second, x + length - font().width(second), y, true, 0xFFFFFFFF, 1f);
		}
	}

	public static int roundToNearestInt(double value) {
		return (int) Math.round(value);
	}

	public static boolean isWithinRect(int x, int y, Rectangle r) {
		return r.contains(x, y);
	}

	public static void drawFloatingRectWithAlpha(int x, int y, int width, int height, int alpha, boolean shadow) {
		var g = graphics;
		if (g == null) return;
		int main = (alpha << 24) | 0xc0c0c0;
		int light = (alpha << 24) | 0xf0f0f0;
		int dark = (alpha << 24) | 0x909090;
		g.fill(x, y, x + 1, y + height, light);
		g.fill(x + 1, y, x + width, y + 1, light);
		g.fill(x + width - 1, y + 1, x + width, y + height, dark);
		g.fill(x + 1, y + height - 1, x + width - 1, y + height, dark);
		g.fill(x + 1, y + 1, x + width - 1, y + height - 1, main);
		if (shadow) {
			g.fill(x + width, y + 2, x + width + 2, y + height + 2, (alpha * 3 / 5) << 24);
			g.fill(x + 2, y + height, x + width, y + height + 2, (alpha * 3 / 5) << 24);
		}
	}

	public static void drawStringCenteredScaled(String str, float x, float y, boolean shadow, float factor) {
		float w = font().width(str) * factor;
		drawStringScaled(str, x - w / 2f, y - 8 * factor / 2f, shadow, 0xFFFFFFFF, factor);
	}

	public static void renderShadowedString(String str, float x, float y, int maxLength) {
		int strLen = Math.max(1, font().width(str));
		float factor = maxLength < 0 ? 1 : Math.min(1, maxLength / (float) strLen);
		drawStringScaled(str, x - strLen * factor / 2f, y, true, 0xFFFFFFFF, factor);
	}

	public static void renderShadowedString(String str, int x, int y, int maxLength) {
		renderShadowedString(str, (float) x, (float) y, maxLength);
	}

	public static void drawGradientRect(int left, int top, int right, int bottom, int startColor, int endColor) {
		if (graphics != null) graphics.fillGradient(left, top, right, bottom, startColor, endColor);
	}

	public static void drawTexturedRectNoBlend(float x, float y, float width, float height, float uMin, float uMax, float vMin, float vMax, int filter) {
		drawTexturedRect(x, y, width, height, uMin, uMax, vMin, vMax, filter);
	}

	public static void drawStringScaledFillWidth(String str, int x, int y, boolean shadow, int colour, int len) {
		int w = Math.max(1, font().width(str));
		float factor = len / (float) w;
		drawStringScaled(str, x - w * factor / 2f, y, shadow, colour, factor);
	}

	public static String prettyTime(java.time.Duration time) {
		return prettyTime(time.toMillis());
	}

	public static String prettyTime(long millis) {
		long seconds = millis / 1000 % 60;
		long minutes = (millis / 1000 / 60) % 60;
		long hours = (millis / 1000 / 60 / 60) % 24;
		long days = (millis / 1000 / 60 / 60 / 24);
		if (millis < 0) return "Ended!";
		if (minutes == 0 && hours == 0 && days == 0) return seconds + "s";
		if (hours == 0 && days == 0) return minutes + "m" + seconds + "s";
		if (days == 0) return hours <= 6 ? hours + "h" + minutes + "m" + seconds + "s" : hours + "h";
		return days + "d" + hours + "h";
	}

	public static String trimWhitespaceAndFormatCodes(String str) {
		int start = -1, end = -1;
		for (int i = 0; i < str.length(); i++) {
			char ch = str.charAt(i);
			if (ch == '§' && i + 1 < str.length()) { i++; continue; }
			if (!Character.isWhitespace(ch)) { if (start == -1) start = i; end = i; }
		}
		if (start == -1) return "";
		// Garde les codes de couleur internes, retire seulement ceux de tete et de queue.
		int e = end;
		return str.substring(start, e + 1);
	}

	public static String floatToString(float f, int decimals) {
		if (decimals <= 0) return String.valueOf(Math.round(f));
		return String.format("%." + decimals + "f", f + 0.00001f);
	}

	public static String getRarityFromInt(int rarity) {
		if (rarity < 0 || rarity >= rarityArr.length) return rarityArr[0];
		return rarityArr[rarity];
	}

	public static char getPrimaryColourCode(String displayName) {
		int lastColourCode = -99;
		int currentColour = 0;
		int[] mostCommon = new int[16];
		for (int i = 0; i < displayName.length(); i++) {
			char c = displayName.charAt(i);
			if (c == '\u00A7') {
				lastColourCode = i;
			} else if (lastColourCode == i - 1) {
				int idx = "0123456789abcdef".indexOf(c);
				if (idx != -1) currentColour = idx;
			} else if (Character.isLetter(c) && c < 128) {
				if (currentColour > 0) mostCommon[currentColour]++;
			}
		}
		int best = 0;
		for (int index = 0; index < mostCommon.length; index++) {
			if (mostCommon[index] > best) {
				best = mostCommon[index];
				currentColour = index;
			}
		}
		return "0123456789abcdef".charAt(currentColour);
	}

	public static int getCharVertLen(char c) {
		return "acegmnopqrsuvwxyz".indexOf(c) >= 0 ? 5 : 7;
	}

	public static float getVerticalHeight(String str) {
		str = cleanColour(str);
		float height = 0;
		for (int i = 0; i < str.length(); i++) height += getCharVertLen(str.charAt(i)) + 1.5f;
		return height;
	}

	private static String formatPrefix(String str) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i + 1 < str.length(); i++) {
			if (str.charAt(i) == '\u00a7') {
				char code = Character.toLowerCase(str.charAt(i + 1));
				if (code == 'r') out.setLength(0);
				else out.append('\u00a7').append(code);
				i++;
			}
		}
		return out.toString();
	}

	public static void drawStringVertical(String str, float x, float y, boolean shadow, int colour) {
		String format = formatPrefix(str);
		str = cleanColour(str);
		var fr = io.github.moulberry.notenoughupdates.compat.FontRenderer.INSTANCE;
		for (int i = 0; i < str.length(); i++) {
			char c = str.charAt(i);
			int charHeight = getCharVertLen(c);
			int charWidth = fr.getCharWidth(c);
			fr.drawString(format + c, x + (5 - charWidth) / 2f, y - 7 + charHeight, colour, shadow);
			y += charHeight + 1.5f;
		}
	}

	public static void drawItemStackWithText(ItemStack stack, int x, int y, String text) {
		if (graphics == null || stack == null) return;
		graphics.item(stack, x, y);
		graphics.itemDecorations(font(), stack, x, y, text);
	}

	public static String lastOpenChestName = "";

	/** Titre du coffre actuellement ouvert, sans codes de couleur ("" si aucun). */
	public static String getOpenChestName() {
		return Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen cs
			? cs.getTitle().getString() : "";
	}

	/** Titre du dernier coffre ouvert. */
	public static String getLastOpenChestName() {
		return lastOpenChestName;
	}

	/** Retire les espaces en debut et fin de chaine sans toucher aux codes de couleur. */
	public static String trimIgnoreColour(String str) {
		return str.replaceAll("^(?:\\s|\u00a7.)*?(?=\\S)", "").replaceAll("\\s+$", "");
	}

	public static void drawStringF(String str, float x, float y, boolean shadow, int colour) {
		drawStringScaled(str, x, y, shadow, colour, 1f);
	}

	public static void drawStringScaledMax(String str, float x, float y, boolean shadow, int colour, float factor, int len) {
		int strLen = Math.max(1, font().width(str));
		drawStringScaled(str, x, y, shadow, colour, Math.min(factor, len / (float) strLen));
	}

	/** Trait epais (en pixels GUI) dessine par petits carres ; remplace GL_LINES. */
	public static void drawLine(float sx, float sy, float ex, float ey, int width, int color) {
		drawSegment(sx, sy, ex, ey, width, color, 0);
	}

	/** Trait pointille : dash de longueur factor puis vide de longueur factor (stipple 0xAAAA). */
	public static void drawDottedLine(float sx, float sy, float ex, float ey, int width, int factor, int color) {
		drawSegment(sx, sy, ex, ey, width, color, Math.max(1, factor));
	}

	private static void drawSegment(float sx, float sy, float ex, float ey, int width, int color, int dash) {
		if (graphics == null) return;
		if ((color >>> 24) == 0) color |= 0xFF000000;
		float dx = ex - sx, dy = ey - sy;
		int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)));
		if (steps == 0) steps = 1;
		int half = width / 2;
		for (int i = 0; i <= steps; i++) {
			if (dash > 0 && (i / dash) % 2 == 1) continue;
			int px = Math.round(sx + dx * i / steps) - half;
			int py = Math.round(sy + dy * i / steps) - half;
			graphics.fill(px, py, px + width, py + width, color);
		}
	}

	// ------------------------------------------------------------------ aides ajoutees pour le profile viewer

	/** Equivalent de new ItemStack(Items.x, amount, damage) en 1.8.9. */
	public static net.minecraft.world.item.ItemStack legacyStack(io.github.moulberry.notenoughupdates.compat.LegacyItem item, int amount, int damage) {
		return new net.minecraft.world.item.ItemStack(item.resolve(damage), amount);
	}

	public static net.minecraft.world.item.ItemStack legacyStack(io.github.moulberry.notenoughupdates.compat.LegacyItem item) {
		return legacyStack(item, 1, item.damage());
	}

	/** Nom (avec codes de couleur) et lore d'un objet, comme editItemStackInfo de l'original. */
	public static net.minecraft.world.item.ItemStack editItemStackInfo(
		net.minecraft.world.item.ItemStack stack, String displayName, boolean disableNeuToolTips, String... lore
	) {
		stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, org.neu.unofficial.util.LegacyText.toComponent(displayName));
		java.util.List<Component> lines = new java.util.ArrayList<>();
		for (String line : lore) lines.add(org.neu.unofficial.util.LegacyText.toComponent(line));
		stack.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(lines));
		return stack;
	}

	/** Bulle d'objet identique a celle de Minecraft (autres mods et cadre du pack compris), dessinee tout de suite. */
	public static void drawStackTooltip(net.minecraft.world.item.ItemStack stack, java.util.List<String> lines, int mouseX, int mouseY) {
		if (graphics == null) return;
		if (stack.get(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE) == null) {
			var style = org.neu.unofficial.util.NeuItemStacks.rarityTooltipStyle(lines);
			if (style != null) {
				stack = stack.copy();
				stack.set(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE, style);
			}
		}
		graphics.setTooltipForNextFrame(font(), stack, mouseX, mouseY);
		graphics.extractDeferredElements(mouseX, mouseY, 0f);
	}

	/** Lignes d'infobulle d'un objet, avec codes de couleur. */
	public static java.util.List<String> getTooltip(net.minecraft.world.item.ItemStack stack) {
		java.util.List<String> out = new java.util.ArrayList<>();
		for (var c : stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY, Minecraft.getInstance().player,
			net.minecraft.world.item.TooltipFlag.NORMAL)) out.add(org.neu.unofficial.util.LegacyText.toLegacy(c));
		return out;
	}

	/** Nom d'affichage d'un objet avec codes de couleur (getDisplayName en 1.8.9). */
	public static String getDisplayName(net.minecraft.world.item.ItemStack stack) {
		return org.neu.unofficial.util.LegacyText.toLegacy(stack.getHoverName());
	}

	public static void drawItemStackWithText(net.minecraft.world.item.ItemStack stack, int x, int y, String text, boolean ignored) {
		drawItemStackWithText(stack, x, y, text);
	}

	public static int getMouseX() {
		return (int) io.github.moulberry.notenoughupdates.compat.Mouse.getScaledX();
	}

	public static int getMouseY() {
		return (int) io.github.moulberry.notenoughupdates.compat.Mouse.getScaledY();
	}

	public static String timeSinceMillisecond(long time) {
		java.time.Instant lastSave = java.time.Instant.ofEpochMilli(time);
		java.time.LocalDateTime lastSaveTime = java.time.LocalDateTime.ofInstant(lastSave, java.util.TimeZone.getDefault().toZoneId());
		long timeDiff = System.currentTimeMillis() - lastSave.toEpochMilli();
		java.time.LocalDateTime sinceOnline = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(timeDiff), java.time.ZoneId.of("UTC"));
		if (timeDiff < 60000L) return sinceOnline.getSecond() + " seconds ago";
		if (timeDiff < 3600000L) return sinceOnline.getMinute() + " minutes ago";
		if (timeDiff < 86400000L) return sinceOnline.getHour() + " hours ago";
		if (timeDiff < 31556952000L) return sinceOnline.getDayOfYear() + " days ago";
		return lastSaveTime.format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"));
	}

	public static boolean canPetBeTierBoosted(
		io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay.Pet pet,
		io.github.moulberry.notenoughupdates.miscfeatures.PetInfoOverlay.Rarity rarityToBeBoostedTo
	) {
		if (rarityToBeBoostedTo == null) return false;
		return NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery()
			.withKnownInternalName(pet.petType + ";" + rarityToBeBoostedTo.petId)
			.resolveToItemStack(false) != null;
	}

	public static void drawStringCentered(String str, int x, int y, boolean shadow, int colour) {
		drawStringCentered(str, (float) x, (float) y, shadow, colour);
	}

	// ------------------------------------------------------------------ chroma (arc-en-ciel anime)

	private static final String[] RAINBOW = {"\u00a7c", "\u00a76", "\u00a7e", "\u00a7a", "\u00a7b", "\u00a7d", "\u00a75"};
	private static long chromaStartTime = 0;

	public static String chromaString(String str) {
		return chromaString(str, 0, false);
	}

	public static String chromaString(String str, float offset, boolean bold) {
		return chromaString(str, offset, bold ? "\u00a7l" : "");
	}

	public static String chromaString(String str, float offset, String extraFormatting) {
		str = cleanColour(str);
		boolean bold = extraFormatting.contains("\u00a7l");
		long now = System.currentTimeMillis();
		if (chromaStartTime == 0) chromaStartTime = now;
		int chromaSpeed = Math.max(10, Math.min(5000, NotEnoughUpdates.INSTANCE.config.misc.chromaSpeed));
		StringBuilder out = new StringBuilder();
		int len = 0;
		for (int i = 0; i < str.length(); i++) {
			char c = str.charAt(i);
			int index = ((int) (offset + len / 12f - (now - chromaStartTime) / chromaSpeed)) % RAINBOW.length;
			len += io.github.moulberry.notenoughupdates.compat.FontRenderer.INSTANCE.getCharWidth(c);
			if (bold) len++;
			if (index < 0) index += RAINBOW.length;
			out.append(RAINBOW[index]).append(extraFormatting).append(c);
		}
		return out.toString();
	}

	public static String getStarsString(int stars) {
		String colorCode = "";
		String defaultColorCode = "\u00a76";
		int amount = 0;
		if (stars > 5 && stars < 11) {
			colorCode = "\u00a7d";
			amount = stars - 5;
			stars = 5;
		}
		if (stars > 10) {
			colorCode = "\u00a7b";
			defaultColorCode = "\u00a7d";
			amount = stars - 10;
			stars = 5;
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < stars; i++) {
			sb.append(i < amount ? colorCode : defaultColorCode).append('\u272A');
		}
		return sb.toString();
	}
}
