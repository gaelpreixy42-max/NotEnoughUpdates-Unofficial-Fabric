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

package org.neu.unofficial.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.neu.unofficial.repo.NeuItem;
import org.neu.unofficial.repo.NeuRepo;
import org.neu.unofficial.util.NeuItemStacks;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Liste/recherche d'items du NEU-REPO, avec visionneuse de recette (grille 3x3). */
public class NeuItemScreen extends Screen {
	private static final int CELL = 18;
	private static final int RECIPE_W = 130;

	private EditBox search;
	private List<NeuItem> results = List.of();
	private String lastQuery = null;
	private int scrollRow = 0;
	private int gridX, gridY, cols, rows;

	private NeuItem selected;
	private final Deque<NeuItem> history = new ArrayDeque<>();

	public NeuItemScreen() {
		super(Component.literal("NEU Unofficial"));
	}

	@Override
	protected void init() {
		search = new EditBox(font, width / 2 - 100, 8, 200, 18, Component.literal("Recherche"));
		search.setMaxLength(64);
		search.setHint(Component.literal("Rechercher un item..."));
		addRenderableWidget(search);
		setInitialFocus(search);
		layoutGrid();
		lastQuery = null;
	}

	private void layoutGrid() {
		gridX = 8;
		gridY = 34;
		int availW = width - 16 - RECIPE_W - 8;
		cols = Math.max(1, availW / CELL);
		rows = Math.max(1, (height - gridY - 8) / CELL);
	}

	private void refreshResults() {
		String q = search.getValue();
		if (q.equals(lastQuery)) return;
		lastQuery = q;
		results = NeuRepo.INSTANCE.search(q);
		scrollRow = 0;
	}

	private int maxScroll() {
		int totalRows = (results.size() + cols - 1) / cols;
		return Math.max(0, totalRows - rows);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		super.extractRenderState(g, mx, my, partial);
		refreshResults();

		if (!NeuRepo.INSTANCE.isLoaded()) {
			g.centeredText(font, NeuRepo.INSTANCE.status(), width / 2, height / 2, 0xFFFFFFFF);
			return;
		}

		g.text(font, results.size() + " items", 8, 13, 0xFFAAAAAA, true);

		ItemStack hovered = null;
		int first = scrollRow * cols;
		for (int i = 0; i < rows * cols; i++) {
			int idx = first + i;
			if (idx >= results.size()) break;
			int x = gridX + (i % cols) * CELL;
			int y = gridY + (i / cols) * CELL;
			boolean over = mx >= x && mx < x + CELL && my >= y && my < y + CELL;
			if (over) g.fill(x, y, x + CELL, y + CELL, 0x80FFFFFF);
			ItemStack stack = NeuItemStacks.of(results.get(idx));
			g.item(stack, x + 1, y + 1);
			if (over) hovered = stack;
		}

		hovered = renderRecipe(g, mx, my, hovered);
		if (hovered != null) g.setTooltipForNextFrame(font, hovered, mx, my);
	}

	private ItemStack renderRecipe(GuiGraphicsExtractor g, int mx, int my, ItemStack hovered) {
		int px = width - RECIPE_W - 8;
		int py = gridY;
		g.fill(px - 4, py - 4, px + RECIPE_W + 4, py + 100, 0x90000000);
		if (selected == null) {
			g.text(font, "Clique un item pour", px, py, 0xFFAAAAAA, true);
			g.text(font, "voir sa recette.", px, py + 10, 0xFFAAAAAA, true);
			return hovered;
		}
		g.text(font, NeuItemStacks.of(selected).getHoverName(), px, py, 0xFFFFFFFF, true);
		if (selected.recipe().isEmpty()) {
			g.text(font, "Pas de recette craftable.", px, py + 16, 0xFFAAAAAA, true);
			g.item(NeuItemStacks.of(selected), px, py + 30);
			return hovered;
		}
		int gx = px, gy = py + 16;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int x = gx + col * CELL, y = gy + row * CELL;
				g.fill(x, y, x + CELL - 1, y + CELL - 1, 0x60FFFFFF);
				String key = "" + (char) ('A' + row) + (col + 1);
				NeuItem.Ingredient ing = NeuItem.parseIngredient(selected.recipe().get(key));
				if (ing == null) continue;
				NeuItem it = NeuRepo.INSTANCE.get(ing.internalName());
				ItemStack st = it != null ? NeuItemStacks.of(it) : null;
				if (st == null) continue;
				g.item(st, x + 1, y + 1);
				if (ing.count() > 1) g.itemDecorations(font, st, x + 1, y + 1, String.valueOf(ing.count()));
				if (mx >= x && mx < x + CELL && my >= y && my < y + CELL) hovered = st;
			}
		}
		g.text(font, "\u2192", gx + 3 * CELL + 6, gy + CELL + 5, 0xFFFFFFFF, true);
		int ox = gx + 3 * CELL + 22, oy = gy + CELL;
		g.item(NeuItemStacks.of(selected), ox, oy);
		return hovered;
	}

	private NeuItem itemAt(double mx, double my) {
		if (mx < gridX || my < gridY) return null;
		int c = (int) ((mx - gridX) / CELL), r = (int) ((my - gridY) / CELL);
		if (c >= cols || r >= rows) return null;
		int idx = (scrollRow + r) * cols + c;
		return idx < results.size() ? results.get(idx) : null;
	}

	private void select(NeuItem it) {
		if (it == null || it == selected) return;
		if (selected != null) history.push(selected);
		selected = it;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (super.mouseClicked(e, doubleClick)) return true;
		if (e.button() == 0) {
			NeuItem it = itemAt(e.x(), e.y());
			if (it != null) { select(it); return true; }
			// Clic sur un ingredient de la recette : on navigue vers lui.
			if (selected != null) {
				int px = width - RECIPE_W - 8, gy = gridY + 16;
				int c = (int) Math.floor((e.x() - px) / (double) CELL), r = (int) Math.floor((e.y() - gy) / (double) CELL);
				if (c >= 0 && c < 3 && r >= 0 && r < 3) {
					NeuItem.Ingredient ing = NeuItem.parseIngredient(selected.recipe().get("" + (char) ('A' + r) + (c + 1)));
					if (ing != null) { select(NeuRepo.INSTANCE.get(ing.internalName())); return true; }
				}
			}
		} else if (e.button() == 1 && !history.isEmpty()) {
			selected = history.pop();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY != 0) {
			scrollRow = Math.max(0, Math.min(maxScroll(), scrollRow - (int) Math.signum(scrollY) * 2));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		return super.keyPressed(e);
	}

	@Override
	public boolean isPauseScreen() { return false; }
}
