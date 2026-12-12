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

package io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.NotificationHandler;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quand un widget du tab necessaire au mod manque, il est mis en file ; dans le menu « Tablist Widgets »,
 * des fleches montrent ou cliquer. Aucun clic ni commande n'est envoye par le mod.
 */
public final class TablistTutorial {
	private TablistTutorial() {}

	private static final Identifier ARROW = Identifier.fromNamespaceAndPath("notenoughupdates", "textures/gui/tablisttutorial/arrow.png");
	private static final String CURRENT_REGION = "CURRENT_REGION";
	private static final Pattern EDIT_AREA = Pattern.compile("Click to edit (?<area>[\\w\\s]+) settings!");

	private static final class Task {
		String region = CURRENT_REGION;
		final TablistAPI.WidgetNames widget;

		Task(TablistAPI.WidgetNames widget) {
			this.widget = widget;
		}
	}

	private static final List<Task> QUEUE = new ArrayList<>();
	private static Task active = null;
	private static TablistAPI.WidgetNames lastEnabled = null;
	private static Object lastLevel = null;
	private static long lastWorldSwitch = 0;

	/** Appele quand un widget voulu est introuvable dans un tab deja rempli. */
	static void missing(TablistAPI.WidgetNames widget, boolean showNotification) {
		// le tab met quelques secondes a arriver apres un changement de monde
		if (System.currentTimeMillis() - lastWorldSwitch < 10_000 || widget == lastEnabled
			|| !NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;
		if (active != null && active.widget == widget || QUEUE.stream().anyMatch(t -> t.widget == widget)) return;
		String mode = SBInfo.getInstance().getLocation();
		if (showNotification && QUEUE.isEmpty() && !"dungeon".equals(mode) && !"kuudra".equals(mode)) {
			NotificationHandler.displayNotification(Arrays.asList(
				"§l§4Widget missing",
				"§cOne or more tab list widgets, which are required for NEU to function properly, are missing",
				"§cOpen the Tablist Widgets settings using",
				"§b/tab",
				"§cto get some assistance in fixing this problem."
			), false, false);
		}
		QUEUE.add(new Task(widget));
	}

	static void checkWorld() {
		Object level = Minecraft.getInstance().level;
		if (level != lastLevel) {
			lastLevel = level;
			lastWorldSwitch = System.currentTimeMillis();
		}
	}

	private static Task next() {
		return QUEUE.isEmpty() ? null : QUEUE.remove(QUEUE.size() - 1);
	}

	private static List<String> lore(ItemStack stack) {
		var lore = stack.get(DataComponents.LORE);
		if (lore == null) return List.of();
		return lore.lines().stream().map(line -> Utils.cleanColour(line.getString())).toList();
	}

	private static String name(Slot slot) {
		return slot.getItem().isEmpty() ? "" : Utils.cleanColour(slot.getItem().getHoverName().getString());
	}

	private static String regionName(String label) {
		if (!label.startsWith("Widgets")) return null;
		if (label.equals("Private Islands")) return "Private Island";
		for (String prefix : new String[]{"Widgets ", "in ", "on ", "the "}) {
			if (label.startsWith(prefix)) label = label.substring(prefix.length());
		}
		return label;
	}

	public static void render(AbstractContainerScreen<?> gui, GuiGraphicsExtractor g) {
		if (active == null) active = next();
		if (active == null || !(gui.getMenu() instanceof ChestMenu menu)) return;
		String title = gui.getTitle().getString();
		if (title.equals("Tablist Widgets")) drawSelectArea(gui, g, menu);
		String region = regionName(title);
		if (active.region.equals(CURRENT_REGION)) {
			if (region == null) return;
			active.region = region;
		}
		if (active.region.equals(region)) {
			drawEnable(gui, g, menu);
		} else if (region != null && menu.slots.size() > 48) {
			arrow(gui, g, menu.getSlot(48), "Go back!");
		}
	}

	private static void drawSelectArea(AbstractContainerScreen<?> gui, GuiGraphicsExtractor g, ChestMenu menu) {
		if (active.region.equals(CURRENT_REGION)) {
			List<String> info = lore(menu.getSlot(4).getItem());
			if (info.isEmpty()) return;
			Matcher matcher = EDIT_AREA.matcher(info.get(info.size() - 1));
			if (!matcher.matches()) return;
			active.region = matcher.group("area");
		}
		for (Slot slot : menu.slots) {
			if (active.region.equals(regionName(name(slot)))) {
				arrow(gui, g, slot, "§cClick here!");
				return;
			}
		}
	}

	private static void drawEnable(AbstractContainerScreen<?> gui, GuiGraphicsExtractor g, ChestMenu menu) {
		String wanted = active.widget.toString();
		for (Slot slot : menu.slots) {
			String name = name(slot);
			if (!name.endsWith(" Widget") || !(name.startsWith("✔") || name.startsWith("✖"))) continue;
			if (!name.substring(1, name.length() - " Widget".length()).trim().equals(wanted)) continue;
			if (name.startsWith("✔")) drawPriority(gui, g, menu, wanted);
			else arrow(gui, g, slot, "Click here!");
			return;
		}
	}

	/** Widget active mais absent de l'apercu : il faut monter sa priorite (slot 13). */
	private static void drawPriority(AbstractContainerScreen<?> gui, GuiGraphicsExtractor g, ChestMenu menu, String wanted) {
		if (menu.slots.size() <= 13) return;
		Pattern regex = active.widget.regex != null ? active.widget.regex : Pattern.compile(Pattern.quote(wanted + ":"));
		for (int i = 3; i <= 5; i++) {
			for (String line : lore(menu.getSlot(i).getItem())) {
				if (regex.matcher(line.replace("⬛", "")).matches()) {
					lastEnabled = active.widget;
					active = next();
					return;
				}
			}
		}
		List<String> priorities = lore(menu.getSlot(13).getItem());
		int editing = -1, widget = -1;
		for (int i = 0; i < priorities.size(); i++) {
			if (editing < 0 && priorities.get(i).contains("EDITING")) editing = i;
			if (widget < 0 && priorities.get(i).contains(wanted + " Widget")) widget = i;
		}
		if (editing < 0 || widget < 0) return;
		arrow(gui, g, menu.getSlot(13), editing == widget ? "Shift Right Click" : editing < widget ? "Left Click" : "Right Click");
	}

	private static void arrow(AbstractContainerScreen<?> gui, GuiGraphicsExtractor g, Slot slot, String label) {
		int x = gui.leftPos + slot.x + 9 - 16, y = gui.topPos + slot.y - 64;
		Utils.beginFrame(g);
		Utils.bindTexture(ARROW);
		Utils.drawTexturedRect(x, y, 64, 64);
		var font = Minecraft.getInstance().font;
		g.pose().pushMatrix();
		g.pose().translate(x + 58, y + 19);
		g.pose().scale(2, 2);
		g.text(font, label, 0, -font.lineHeight / 2, 0xFFFFFFFF, false);
		g.pose().popMatrix();
	}
}
