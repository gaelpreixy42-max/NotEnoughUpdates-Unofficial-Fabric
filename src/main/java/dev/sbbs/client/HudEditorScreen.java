// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.compat.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Drag-to-place editor for the on-screen boxes, reached from the Edit button in the
 * settings.
 *
 * <p>Every box is shown with its real contents where it has any, and a labelled
 * placeholder where it does not, so positions can be set outside a run. Drag to move,
 * scroll over a box to resize it. "Panels" opens the list of which ones are shown.
 */
public final class HudEditorScreen extends Screen {

	private static final int HINT = 0xFFFFFFFF;
	private static final int DIM = 0xFFAAAAAA;
	private static final int OUTLINE = 0xFFFFAA00;
	private static final int OUTLINE_IDLE = 0x60FFFFFF;
	private static final int BACKDROP = 0x80000000;
	private static final float SCALE_STEP = 0.1f;

	/** Where each box was drawn last frame, so clicks and scrolls can be hit-tested. */
	private final Map<HudBox, Rect> bounds = new EnumMap<>(HudBox.class);

	private HudBox dragging;
	private int grabOffsetX;
	private int grabOffsetY;
	private HudBox hovered;
	/** Whether the list of panels to show is open; kept between visits. */
	private static boolean choosing;

	private static final int LIST_WIDTH = 180;
	private static final int ROW = 17;
	private static final int LIST_TOP = 24;

	/** One line of the list: a panel, whether it is on, and how to change that. */
	private record Choice(String name, BooleanSupplier on, Consumer<Boolean> set) {
	}

	private final List<Choice> choices = choices();

	public HudEditorScreen() {
		super(Component.literal("Edit HUD positions"));
	}

	/** Opens the editor on the next tick, from wherever the settings screen was. */
	public static void open() {
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> Mc.setScreen(new HudEditorScreen()));
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("Reset positions"), b -> resetAll())
			.bounds(width / 2 - 155, height - 28, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Panels"), b -> choosing = !choosing)
			.bounds(width / 2 - 50, height - 28, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(width / 2 + 55, height - 28, 100, 20).build());
	}

	private static List<Choice> choices() {
		SbbsConfig config = ConfigManager.get();
		return List.of(
			new Choice("All HUD panels", () -> config.display.hudEnabled, on -> config.display.hudEnabled = on),
			new Choice("Progress HUD", () -> config.display.showProgress, on -> config.display.showProgress = on),
			new Choice("Targets panel", () -> config.display.showMissing, on -> config.display.showMissing = on),
			new Choice("Hunter trades", () -> config.display.showTrades, on -> config.display.showTrades = on),
			// These two belong to features with a switch of their own, turned on with them.
			new Choice("Session profit", () -> config.profit.enabled && config.profit.showPanel, on -> {
				config.profit.showPanel = on;
				if (on) config.profit.enabled = true;
			}),
			new Choice("All-runs total", () -> config.profit.showTotal, on -> config.profit.showTotal = on),
			new Choice("Objective", () -> config.objectives.enabled && config.objectives.panel, on -> {
				config.objectives.panel = on;
				if (on) config.objectives.enabled = true;
			}));
	}

	private int listLeft() {
		return (width - LIST_WIDTH) / 2;
	}

	private boolean overList(double x, double y) {
		return choosing && x >= listLeft() && x < listLeft() + LIST_WIDTH
			&& y >= LIST_TOP && y < LIST_TOP + choices.size() * ROW + 8;
	}

	private void drawList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (!choosing) return;
		Theme theme = Theme.current();
		int x = listLeft();
		Draw.card(graphics, x, LIST_TOP, LIST_WIDTH, choices.size() * ROW + 8, 0.96f);
		for (int i = 0; i < choices.size(); i++) {
			Choice choice = choices.get(i);
			int y = LIST_TOP + 4 + i * ROW;
			if (mouseX >= x && mouseX < x + LIST_WIDTH && mouseY >= y && mouseY < y + ROW) {
				Draw.round(graphics, x + 3, y, LIST_WIDTH - 6, ROW, 4, Draw.alpha(theme.surface(), 0.8f));
			}
			graphics.text(font, Component.literal(choice.name()), x + 10, y + 5, theme.text());
			Draw.toggle(graphics, "hud-editor-" + i, x + LIST_WIDTH - 34, y + 3, choice.on().getAsBoolean());
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fill(0, 0, width, height, BACKDROP);

		Font font = this.font;
		bounds.clear();
		hovered = null;

		for (HudBox box : HudBox.values()) {
			if (!box.enabled()) continue;

			HudPanel panel = box.panel();
			if (panel == null || panel.isEmpty()) panel = box.placeholderPanel();

			float scale = box.scale();
			int x = box.pixelX(width, panel, font);
			int y = box.pixelY(height, panel, font);
			int w = Math.round(panel.width(font) * scale);
			int h = Math.round(panel.height() * scale);

			// Dragging keeps its own box under the cursor rather than snapping to it.
			if (dragging == box) {
				x = clamp(mouseX - grabOffsetX, 0, width - w);
				y = clamp(mouseY - grabOffsetY, 0, height - h);
				box.setPosition(x / (float) width, y / (float) height);
			}

			bounds.put(box, new Rect(x, y, w, h));
			panel.render(graphics, font, x, y, scale);

			boolean over = dragging == box
				|| (dragging == null && !overList(mouseX, mouseY) && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h);
			if (over) hovered = box;
			outline(graphics, x, y, w, h, over ? OUTLINE : OUTLINE_IDLE);

			if (over) {
				String tag = "%s  ·  %.0f%%".formatted(box.label(), scale * 100);
				graphics.text(font, Component.literal(tag), x, Math.max(0, y - 10), OUTLINE);
			}
		}

		String hint = "Drag a box to move it  ·  scroll over a box to resize";
		graphics.text(font, Component.literal(hint), (width - font.width(hint)) / 2, height - 52, HINT);
		String hint2 = "Boxes with nothing to show appear as placeholders";
		graphics.text(font, Component.literal(hint2), (width - font.width(hint2)) / 2, height - 40, DIM);

		drawList(graphics, mouseX, mouseY);
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void outline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int colour) {
		graphics.fill(x - 1, y - 1, x + w + 1, y, colour);
		graphics.fill(x - 1, y + h, x + w + 1, y + h + 1, colour);
		graphics.fill(x - 1, y, x, y + h, colour);
		graphics.fill(x + w, y, x + w + 1, y + h, colour);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (super.mouseClicked(event, doubled)) return true;

		int mouseX = (int) event.x();
		int mouseY = (int) event.y();
		// The list lies over the boxes, so it takes the click first.
		if (overList(mouseX, mouseY)) {
			int row = (mouseY - LIST_TOP - 4) / ROW;
			if (row >= 0 && row < choices.size()) {
				Choice choice = choices.get(row);
				boolean on = !choice.on().getAsBoolean();
				choice.set().accept(on);
				// Asking for a panel means wanting to see it.
				if (on) ConfigManager.get().display.hudEnabled = true;
				ConfigManager.save();
			}
			return true;
		}
		for (Map.Entry<HudBox, Rect> hit : bounds.entrySet()) {
			Rect rect = hit.getValue();
			if (mouseX < rect.x() || mouseX >= rect.x() + rect.w()) continue;
			if (mouseY < rect.y() || mouseY >= rect.y() + rect.h()) continue;
			dragging = hit.getKey();
			grabOffsetX = mouseX - rect.x();
			grabOffsetY = mouseY - rect.y();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			ConfigManager.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		HudBox target = hovered;
		if (target == null) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);

		float scale = target.scale() + (float) Math.signum(scrollY) * SCALE_STEP;
		scale = Math.round(scale * 100) / 100f;
		target.setScale(Math.clamp(scale, HudBox.MIN_SCALE, HudBox.MAX_SCALE));
		ConfigManager.save();
		return true;
	}

	private void resetAll() {
		for (HudBox box : HudBox.values()) {
			box.setScale(HudBox.DEFAULT_SCALE);
		}
		HudBox.PROGRESS.setPosition(0.004f, 0.006f);
		HudBox.MISSING.setPosition(0.78f, 0.006f);
		HudBox.TRADES.setPosition(0.006f, 0.62f);
		HudBox.PROFIT.setPosition(0.994f, 0.38f);
		HudBox.OBJECTIVE.setPosition(0.994f, 0.62f);
		ConfigManager.save();
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private record Rect(int x, int y, int w, int h) {
	}
}
