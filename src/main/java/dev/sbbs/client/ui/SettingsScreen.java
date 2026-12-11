// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client.ui;

import dev.sbbs.compat.Mc;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.client.Colours;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.OnlineCount;
import dev.sbbs.client.SbbsConfig;
import io.github.notenoughupdates.moulconfig.ChromaColour;
import io.github.notenoughupdates.moulconfig.annotations.Category;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorAccordion;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorBoolean;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorButton;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorColour;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorDropdown;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import io.github.notenoughupdates.moulconfig.annotations.ConfigOption;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;

/**
 * The options, as cards beside a sidebar.
 *
 * <p>Built from the annotations on {@link SbbsConfig}, so adding a setting there is
 * enough for it to appear here. MoulConfig still reads and writes the file.
 */
public final class SettingsScreen extends Screen {

	private static final int SIDEBAR = 88;
	private static final int HEADER = 26;
	private static final int[] SWATCHES = {
		0xFF5555, 0xFF8A3D, 0xFFCC22, 0x55FF55, 0x40E0A0, 0x55FFFF, 0x55AAFF, 0xAA55FF, 0xFF4FD8, 0xFFFFFF,
	};

	/** One thing under the cursor that reacts to a click. */
	private record Hit(int x, int y, int w, int h, DoubleConsumer action, boolean drag) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record Section(String name, String description, List<Entry> entries) {
	}

	/** One setting, and the object it lives in. */
	private record Entry(Object holder, Field field) {
	}

	private static int selected;

	private final Screen parent;
	private final List<Section> sections = new ArrayList<>();
	private final List<Hit> hits = new ArrayList<>();
	private Hit dragging;
	private double scroll;
	private int maxScroll;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;

	public SettingsScreen(Screen parent) {
		super(Component.literal("SkyBlock Better Safari"));
		this.parent = parent;
		OnlineCount.refresh();
		SbbsConfig config = ConfigManager.get();
		for (Field field : SbbsConfig.class.getFields()) {
			Category category = field.getAnnotation(Category.class);
			if (category == null) continue;
			Object holder = read(field, config);
			List<Entry> entries = new ArrayList<>();
			for (Field setting : holder.getClass().getFields()) {
				if (setting.getAnnotation(ConfigOption.class) != null) entries.add(new Entry(holder, setting));
			}
			sections.add(new Section(category.name(), category.desc(), entries));
		}
		gatherHuds(config);
	}

	/**
	 * Moves every panel's switch into one tab. The settings stay where they are saved; only
	 * where they are listed changes.
	 */
	private void gatherHuds(SbbsConfig config) {
		List<Entry> huds = new ArrayList<>();
		add(huds, config.display, "hudEnabled");
		add(huds, config.display, "showProgress");
		add(huds, config.display, "showMissing");
		add(huds, config.display, "showTrades");
		add(huds, config.profit, "showPanel");
		add(huds, config.profit, "showTotal");
		add(huds, config.objectives, "panel");
		add(huds, config.display, "editPositions");
		for (Section section : sections) {
			section.entries().removeIf(entry -> huds.stream().anyMatch(
				hud -> hud.holder() == entry.holder() && hud.field().equals(entry.field())));
		}
		sections.add(0, new Section("HUDs", "Which panels are on screen", huds));
	}

	private static void add(List<Entry> into, Object holder, String name) {
		try {
			into.add(new Entry(holder, holder.getClass().getField(name)));
		} catch (NoSuchFieldException renamed) {
			throw new IllegalStateException(renamed);
		}
	}

	@Override
	protected void init() {
		panelWidth = Math.min(440, width - 16);
		panelHeight = Math.min(300, height - 16);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		hits.clear();
		Theme theme = Theme.current();
		Draw.card(g, left, top, panelWidth, panelHeight, 0.96f);
		if (!theme.panels()) Draw.round(g, left, top, panelWidth, panelHeight, 4, 0xE0101010);

		g.text(font, Component.literal("§lSBBS §rOptions"), left + 10, top + 9, theme.accentAt(0));
		Section section = sections.get(Math.min(selected, sections.size() - 1));
		g.text(font, Component.literal(section.description()), left + SIDEBAR + 8, top + 9, theme.muted());
		int online = OnlineCount.online();
		if (online > 0) {
			String text = "§a● §r" + online + " online";
			g.text(font, Component.literal(text), left + panelWidth - 10 - font.width(text), top + 9, theme.text());
		}
		Draw.line(g, left + 8, top + HEADER - 3, panelWidth - 16, 1);

		int y = top + HEADER + 4;
		for (int i = 0; i < sections.size(); i++) {
			int index = i;
			boolean active = i == selected;
			boolean over = mouseX >= left + 6 && mouseX < left + SIDEBAR && mouseY >= y && mouseY < y + 18;
			if (active || over) {
				Draw.round(g, left + 6, y, SIDEBAR - 6, 18, 4, Draw.alpha(theme.surface(), active ? 1f : 0.5f));
			}
			if (active) Draw.round(g, left + 8, y + 4, 2, 10, 1, theme.accent());
			g.text(font, Component.literal(sections.get(i).name()), left + 14, y + 5,
				active ? theme.text() : theme.muted());
			hits.add(new Hit(left + 6, y, SIDEBAR - 6, 18, mx -> {
				selected = index;
				scroll = 0;
			}, false));
			y += 20;
		}

		int listLeft = left + SIDEBAR + 6;
		int listTop = top + HEADER + 2;
		int listWidth = panelWidth - SIDEBAR - 14;
		int listBottom = top + panelHeight - 6;
		g.enableScissor(listLeft, listTop, listLeft + listWidth, listBottom);
		int rowY = listTop + 2 - (int) scroll;
		for (Entry entry : section.entries()) {
			ConfigOption option = entry.field().getAnnotation(ConfigOption.class);
			rowY = option(g, entry.holder(), entry.field(), option, listLeft, rowY, listWidth, mouseX, mouseY);
		}
		g.disableScissor();
		maxScroll = Math.max(0, rowY + (int) scroll - listBottom);
		scroll = Math.min(scroll, maxScroll);
		if (maxScroll > 0) {
			int track = listBottom - listTop;
			int thumb = Math.max(16, track * track / (track + maxScroll));
			int at = listTop + (int) ((track - thumb) * (scroll / maxScroll));
			Draw.round(g, listLeft + listWidth + 2, at, 3, thumb, 1, theme.accent());
		}
	}

	/** Draws one setting's card and returns where the next one starts. */
	private int option(GuiGraphicsExtractor g, Object holder, Field field, ConfigOption option,
					   int x, int y, int w, int mouseX, int mouseY) {
		Theme theme = Theme.current();
		String key = holder.getClass().getSimpleName() + field.getName();
		if (field.getAnnotation(ConfigEditorAccordion.class) != null) {
			g.text(font, Component.literal(option.name()), x + 2, y + 5, theme.accent());
			return y + 19;
		}

		boolean toggle = field.getAnnotation(ConfigEditorBoolean.class) != null;
		ConfigEditorDropdown dropdown = field.getAnnotation(ConfigEditorDropdown.class);
		ConfigEditorSlider slider = field.getAnnotation(ConfigEditorSlider.class);
		boolean colour = field.getAnnotation(ConfigEditorColour.class) != null;
		ConfigEditorButton button = field.getAnnotation(ConfigEditorButton.class);

		int control = toggle ? 24 : colour ? 0 : 100;
		List<FormattedCharSequence> lines = option.desc().isEmpty() ? List.of()
			: font.split(Component.literal(option.desc().replace("\n", " ")), w - 20 - control);
		int height = Math.max(22, 21 + lines.size() * 9) + (colour ? 16 : 0);

		boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + height;
		Draw.round(g, x, y, w, height, 4, Draw.alpha(theme.surface(), over ? 0.75f : 0.45f));
		g.text(font, Component.literal(option.name()), x + 8, y + 6, theme.text());
		for (int i = 0; i < lines.size(); i++) {
			g.text(font, lines.get(i), x + 8, y + 17 + i * 9, theme.muted());
		}

		int right = x + w - 8;
		if (toggle) {
			boolean on = (Boolean) read(field, holder);
			Draw.toggle(g, key, right - 24, y + (height - 12) / 2, on);
			hit(x, y, w, height, mx -> write(field, holder, !on), false);
		} else if (dropdown != null) {
			String[] values = dropdown.values();
			int index = Math.clamp((Integer) read(field, holder), 0, values.length - 1);
			int by = y + (height - 14) / 2;
			Draw.round(g, right - 96, by, 96, 14, 7, Draw.alpha(theme.bottom(), 0.95f));
			g.text(font, Component.literal("<"), right - 91, by + 3, theme.accent());
			g.text(font, Component.literal(">"), right - 10, by + 3, theme.accent());
			g.enableScissor(right - 84, by, right - 12, by + 14);
			g.centeredText(font, Component.literal(values[index]), right - 48, by + 3, theme.text());
			g.disableScissor();
			// The left half steps back, the right half forwards.
			hit(right - 96, by, 96, 14, mx -> write(field, holder,
				Math.floorMod(index + (mx < right - 48 ? -1 : 1), values.length)), false);
		} else if (slider != null) {
			float value = (Float) read(field, holder);
			float min = slider.minValue();
			float max = slider.maxValue();
			float t = Math.clamp((value - min) / (max - min), 0f, 1f);
			int by = y + (height - 4) / 2 + 4;
			String shown = value == Math.rint(value) ? String.valueOf((int) value)
				: String.format(Locale.ENGLISH, "%.2f", value);
			g.text(font, Component.literal(shown), right - font.width(shown), by - 12, theme.text());
			Draw.round(g, right - 96, by, 96, 4, 2, Draw.alpha(theme.bottom(), 0.95f));
			Draw.round(g, right - 96, by, Math.round(96 * t), 4, 2, theme.accent());
			Draw.round(g, right - 99 + Math.round(96 * t), by - 2, 7, 8, 3, 0xFFFFFFFF);
			hit(right - 100, by - 6, 104, 16, mx -> {
				float at = (float) Math.clamp((mx - (right - 96)) / 96.0, 0, 1);
				float step = slider.minStep();
				float next = min + Math.round(at * (max - min) / step) * step;
				write(field, holder, Math.clamp(next, min, max));
			}, true);
		} else if (colour) {
			swatches(g, holder, field, x + 8, y + height - 16);
		} else if (button != null) {
			int by = y + (height - 16) / 2;
			Draw.round(g, right - 60, by, 60, 16, 8, theme.accent());
			g.centeredText(font, Component.literal(button.buttonText()), right - 30, by + 4, 0xFF101018);
			hit(right - 60, by, 60, 16, mx -> ConfigManager.get().executeRunnable(button.runnableId()), false);
		}
		return y + height + 4;
	}

	/** A row of preset colours, and a last one that cycles. */
	private void swatches(GuiGraphicsExtractor g, Object holder, Field field, int x, int y) {
		String stored = (String) read(field, holder);
		int current = Colours.argb(stored, 0xFFFFFFFF) & 0xFFFFFF;
		boolean chroma = !stored.startsWith("0:");
		for (int i = 0; i <= SWATCHES.length; i++) {
			boolean cycling = i == SWATCHES.length;
			int rgb = cycling
				? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.8f, 1f) & 0xFFFFFF
				: SWATCHES[i];
			int sx = x + i * 15;
			if (cycling ? chroma : !chroma && current == rgb) Draw.round(g, sx - 2, y - 2, 14, 14, 4, 0xFFFFFFFF);
			Draw.round(g, sx, y, 10, 10, 3, 0xFF000000 | rgb);
			hit(sx - 2, y - 2, 14, 14, mx -> write(field, holder, ChromaColour.Companion.special(
				cycling ? 8 : 0, 255, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF)), false);
		}
	}

	/** Registers something clickable inside the scrolling list, clipped to what shows. */
	private void hit(int x, int y, int w, int h, DoubleConsumer action, boolean drag) {
		int from = Math.max(y, top + HEADER + 2);
		int to = Math.min(y + h, top + panelHeight - 6);
		if (to > from) hits.add(new Hit(x, from, w, to - from, action, drag));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		// Later entries are drawn over earlier ones.
		for (Hit hit : hits.reversed()) {
			if (!hit.contains(event.x(), event.y())) continue;
			if (hit.drag()) dragging = hit;
			hit.action().accept(event.x());
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(event, dx, dy);
		dragging.action().accept(event.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll = Math.clamp(scroll - scrollY * 24, 0, maxScroll);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Mc.setScreen(parent);
	}

	/** Also runs when another screen replaces this one, such as the HUD editor. */
	@Override
	public void removed() {
		ConfigManager.save();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static Object read(Field field, Object holder) {
		try {
			return field.get(holder);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void write(Field field, Object holder, Object value) {
		try {
			field.set(holder, value);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}
}
