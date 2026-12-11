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

package io.github.moulberry.notenoughupdates.miscgui.customtodos;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.SBInfo;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Editeur des todos personnalises (/neutodos). Version 26.x avec les widgets vanilla : liste des todos,
 * puis page d'edition de chaque todo (equivalent des ecrans XML MoulConfig de l'original).
 */
public class CustomTodoScreen extends Screen {
	private final List<CustomTodo> todos;
	private CustomTodo editing = null;
	private EditBox label, timer, showWhen, trigger, icon;

	public CustomTodoScreen() {
		super(Component.literal("NEU Custom Todos"));
		this.todos = new ArrayList<>(NotEnoughUpdates.INSTANCE.config.hidden.customTodos);
	}

	private static Component c(String legacy) {
		return Utils.legacy(legacy);
	}

	private static String col(boolean b) {
		return b ? "\u00a7a" : "\u00a7c";
	}

	private void save() {
		if (editing != null) applyFields();
		NotEnoughUpdates.INSTANCE.config.hidden.customTodos = new ArrayList<>(todos);
		NotEnoughUpdates.INSTANCE.saveConfig();
	}

	private void applyFields() {
		editing.setLabel(label.getValue());
		editing.setTimer(parse(timer.getValue()));
		editing.setShowWhen(parse(showWhen.getValue()));
		editing.setTrigger(trigger.getValue());
		editing.setIcon(icon.getValue());
	}

	private static int parse(String s) {
		try {
			return Math.max(0, Integer.parseInt(s.trim()));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	@Override
	protected void init() {
		clearWidgets();
		if (editing == null) initList();
		else initEdit();
	}

	private void initList() {
		int cx = width / 2;
		int y = Math.max(30, height / 2 - 20 - todos.size() * 12);
		for (int i = 0; i < todos.size(); i++) {
			CustomTodo t = todos.get(i);
			addRenderableWidget(Button.builder(Component.literal("Edit"), b -> {
				editing = t;
				init();
			}).bounds(cx + 60, y, 40, 20).build());
			addRenderableWidget(Button.builder(Component.literal("X"), b -> {
				todos.remove(t);
				save();
				init();
			}).bounds(cx + 104, y, 20, 20).build());
			y += 24;
		}
		addRenderableWidget(Button.builder(Component.literal("Add Todo"), b -> {
			todos.add(new CustomTodo("Custom Todo # " + (todos.size() + 1), 0, "", "", false, 0, false, CustomTodo.TriggerTarget.CHAT, CustomTodo.TriggerMatcher.CONTAINS, new java.util.HashMap<>(), new java.util.HashMap<>()));
			save();
			init();
		}).bounds(cx - 100, y + 6, 95, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Paste from Clipboard"), b -> {
			CustomTodo pasted = CustomTodo.Companion.fromTemplate(Utils.getClipboard() == null ? "" : Utils.getClipboard());
			if (pasted != null) {
				todos.add(pasted);
				save();
				init();
			}
		}).bounds(cx - 2, y + 6, 102, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(cx - 40, y + 32, 80, 20).build());
	}

	private EditBox box(int x, int y, int w, String value, String hint) {
		EditBox e = new EditBox(font, x, y, w, 18, Component.literal(hint));
		e.setMaxLength(256);
		e.setValue(value == null ? "" : value);
		e.setHint(Component.literal(hint));
		addRenderableWidget(e);
		return e;
	}

	private void initEdit() {
		CustomTodo t = editing;
		int cx = width / 2;
		int y = Math.max(8, height / 2 - 120);
		label = box(cx - 100, y, 200, t.getLabel(), "Label");
		y += 24;
		trigger = box(cx - 100, y, 200, t.getTrigger(), "Trigger text");
		y += 24;
		icon = box(cx - 100, y, 200, t.getIcon(), "Icon (item id, e.g. COOKIE)");
		y += 24;
		timer = box(cx - 100, y, 90, String.valueOf(t.getTimer()), "Timer (seconds)");
		showWhen = box(cx + 10, y, 90, String.valueOf(t.getShowWhen()), "Show when (s)");
		y += 22;
		int[] steps = {86400, 3600, 60};
		String[] names = {"d", "h", "m"};
		for (int i = 0; i < 3; i++) {
			final int s = steps[i];
			addRenderableWidget(Button.builder(Component.literal("-1" + names[i]), b -> timer.setValue(String.valueOf(Math.max(0, parse(timer.getValue()) - s))))
				.bounds(cx - 100 + i * 31, y, 30, 16).build());
			addRenderableWidget(Button.builder(Component.literal("+1" + names[i]), b -> timer.setValue(String.valueOf(parse(timer.getValue()) + s)))
				.bounds(cx - 100 + i * 31 + 93, y, 30, 16).build());
		}
		y += 20;
		addRenderableWidget(Button.builder(c(col(t.isEnabledOnCurrentProfile()) + "Enabled"), b -> {
			t.setEnabledOnCurrentProfile(!t.isEnabledOnCurrentProfile());
			applyFields();
			init();
		}).bounds(cx - 100, y, 98, 18).build());
		addRenderableWidget(Button.builder(c(col(t.isResetOffset()) + "Reset at 00:00 GMT"), b -> {
			t.setResetOffset(!t.isResetOffset());
			applyFields();
			init();
		}).bounds(cx + 2, y, 98, 18).build());
		y += 20;
		addRenderableWidget(Button.builder(c(col(t.getShowOnlyWhenReady()) + "Show only when ready"), b -> {
			t.setShowOnlyWhenReady(!t.getShowOnlyWhenReady());
			applyFields();
			init();
		}).bounds(cx - 100, y, 200, 18).build());
		y += 20;
		CustomTodo.TriggerTarget[] targets = CustomTodo.TriggerTarget.values();
		addRenderableWidget(Button.builder(Component.literal("Target: " + t.getTriggerTarget()), b -> {
			applyFields();
			t.setTriggerTarget(targets[(t.getTriggerTarget().ordinal() + 1) % targets.length]);
			init();
		}).bounds(cx - 100, y, 98, 18).build());
		CustomTodo.TriggerMatcher[] matchers = CustomTodo.TriggerMatcher.values();
		addRenderableWidget(Button.builder(Component.literal("Match: " + t.getTriggerMatcher()), b -> {
			applyFields();
			t.setTriggerMatcher(matchers[(t.getTriggerMatcher().ordinal() + 1) % matchers.length]);
			init();
		}).bounds(cx + 2, y, 98, 18).build());
		y += 22;
		addRenderableWidget(Button.builder(Component.literal("Mark ready"), b -> t.setReadyAtOnCurrentProfile(System.currentTimeMillis()))
			.bounds(cx - 100, y, 98, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Mark completed"), b -> t.setDoneNow())
			.bounds(cx + 2, y, 98, 18).build());
		y += 20;
		addRenderableWidget(Button.builder(Component.literal("Copy template"), b -> {
			applyFields();
			Minecraft.getInstance().keyboardHandler.setClipboard(t.toTemplate());
		}).bounds(cx - 100, y, 98, 18).build());
		addRenderableWidget(Button.builder(c("\u00a7cDelete"), b -> {
			todos.remove(t);
			editing = null;
			save();
			init();
		}).bounds(cx + 2, y, 98, 18).build());
		y += 22;
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> {
			applyFields();
			editing = null;
			save();
			init();
		}).bounds(cx - 40, y, 80, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		g.fill(0, 0, width, height, 0xC0101010);
		super.extractRenderState(g, mouseX, mouseY, partialTicks);
		int cx = width / 2;
		if (editing == null) {
			g.centeredText(font, c("\u00a75\u00a7lNEU Custom Todos"), cx, 12, 0xFFFFFFFF);
			int y = Math.max(30, height / 2 - 20 - todos.size() * 12);
			for (CustomTodo t : todos) {
				g.text(font, c((t.isEnabledOnCurrentProfile() ? "\u00a7f" : "\u00a77") + t.getLabel()), cx - 120, y + 6, 0xFFFFFFFF);
				y += 24;
			}
			if (SBInfo.getInstance().currentProfile == null) {
				g.centeredText(font, c("\u00a7cNo SkyBlock profile detected: timers need one"), cx, height - 20, 0xFFFFFFFF);
			}
		} else {
			g.centeredText(font, c("\u00a75\u00a7lEditing " + editing.getLabel()), cx, 2, 0xFFFFFFFF);
		}
	}

	@Override
	public void removed() {
		save();
	}
}
