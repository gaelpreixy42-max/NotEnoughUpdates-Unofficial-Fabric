// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.compat.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;

/**
 * The chat shared by the mod's players, see {@link ChatClient}.
 *
 * <p>A line reads {@code [USER] Name: text}: the brackets and the colon in dark grey, the tag
 * in light blue, and for the owner the tag flows from red to black like their badge does.
 * Before joining there is only a card that says what joining shares.
 */
final class ChatScreen extends Screen {

	private static final int WIDTH = 340;
	private static final int HEADER = 26;
	private static final int LINE = 10;
	private static final int INPUT = 16;
	private static final int SEND = 46;
	/** Fixed colours: the themes can be so dark or clear that the chat would not stand out. */
	private static final int PANEL = 0xF2161A22;
	private static final int PANEL_EDGE = 0xFF3A4254;
	private static final int FIELD = 0xFF2A3142;
	private static final int ACCENT = 0xFF3C8DDE;

	private static final int DARK_GREY = 0x555555;
	private static final int LIGHT_BLUE = 0x55AAFF;
	private static final int WHITE = 0xFFFFFF;
	private static final int GREY = 0xAAAAAA;

	private record Spot(String label, int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final Screen parent;
	private final List<Spot> spots = new ArrayList<>();
	/** How tall each line is when wrapped to the current width; the text itself never changes. */
	private final IdentityHashMap<ChatClient.Line, Integer> heights = new IdentityHashMap<>();
	private int heightsFor;
	private EditBox input;
	/** How far the list is scrolled up from the newest line, in pixels. */
	private int scroll;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;

	ChatScreen(Screen parent) {
		super(Component.literal("SBBS Chat"));
		this.parent = parent;
	}

	/** Opens the chat, going back to whatever is on screen now when it is closed. */
	static void open() {
		Mc.setScreen(new ChatScreen(Mc.screen()));
	}

	@Override
	protected void init() {
		panelWidth = Math.min(WIDTH, width - 16);
		panelHeight = Math.min(280, height - 16);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		ChatClient.screenOpened(true);
		heights.clear();
		clearWidgets();
		input = null;
		if (!ChatClient.joined()) return;

		input = new EditBox(font, left + 12, top + panelHeight - INPUT - 10, panelWidth - 24 - SEND - 6, INPUT,
			Component.literal("Message"));
		input.setMaxLength(200);
		input.setHint(Component.literal("Type here, then press Enter  (/ for a command)"));
		addRenderableWidget(input);
		setInitialFocus(input);
	}

	@Override
	public void removed() {
		ChatClient.screenOpened(false);
		super.removed();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		spots.clear();
		Theme theme = Theme.current();
		Draw.round(g, left - 1, top - 1, panelWidth + 2, panelHeight + 2, 5, PANEL_EDGE);
		Draw.round(g, left, top, panelWidth, panelHeight, 4, PANEL);

		g.text(font, Component.literal("§lSBBS §rChat"), left + 10, top + 9, theme.accentAt(0));
		Draw.line(g, left + 8, top + HEADER - 3, panelWidth - 16, 1);

		if (!ChatClient.joined()) {
			drawCard(g, theme, mouseX, mouseY);
			super.extractRenderState(g, mouseX, mouseY, partialTick);
			return;
		}

		int right = left + panelWidth - 10;
		spot(g, theme, mouseX, mouseY, new Spot("Leave", right - 40, top + 5, 40, 16, this::leave));
		String state = ChatClient.connected() ? "§a● §r" + ChatClient.online() + " in the chat" : ChatClient.status();
		g.text(font, Component.literal(state), right - 48 - font.width(state), top + 9,
			ChatClient.connected() ? theme.text() : theme.muted());

		drawLines(g, theme);

		if (!ChatClient.connected()) {
			g.text(font, Component.literal("§cNot connected: " + ChatClient.status() + ". Messages cannot be sent yet."),
				left + 12, top + panelHeight - INPUT - 24, 0xFFFF6B6B);
		}
		// The place to write: a lit frame behind the box, and a button to send.
		int fy = top + panelHeight - INPUT - 10;
		Draw.round(g, left + 9, fy - 3, panelWidth - 18, INPUT + 6, 4, ACCENT);
		Draw.round(g, left + 10, fy - 2, panelWidth - 20, INPUT + 4, 3, FIELD);
		Spot send = new Spot("Send", left + panelWidth - 12 - SEND, fy - 1, SEND, INPUT + 2, this::sendTyped);
		spots.add(send);
		Draw.round(g, send.x(), send.y(), send.w(), send.h(), 3, send.contains(mouseX, mouseY) ? 0xFF5AA8F0 : ACCENT);
		g.centeredText(font, Component.literal("Send"), send.x() + send.w() / 2, send.y() + (send.h() - 8) / 2, 0xFFFFFFFF);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	private void sendTyped() {
		if (input == null) return;
		ChatClient.submit(input.getValue());
		input.setValue("");
		scroll = 0;
		setFocused(input);
	}

	private void drawLines(GuiGraphicsExtractor g, Theme theme) {
		int areaLeft = left + 10;
		int areaWidth = panelWidth - 24;
		int areaTop = top + HEADER + 2;
		int areaBottom = top + panelHeight - INPUT - 18;
		List<ChatClient.Line> lines = ChatClient.visible();

		if (heightsFor != areaWidth) {
			heights.clear();
			heightsFor = areaWidth;
		}
		int total = 0;
		for (ChatClient.Line line : lines) total += heightOf(line, areaWidth);
		scroll = Math.clamp(scroll, 0, Math.max(0, total - (areaBottom - areaTop)));

		if (lines.isEmpty()) {
			String empty = ChatClient.connected()
				? "Nobody has said anything yet. Be the first: type below and press Enter."
				: ChatClient.status() + "...";
			g.text(font, Component.literal(empty), areaLeft, areaTop + 4, GREY);
			return;
		}

		g.enableScissor(areaLeft - 2, areaTop, areaLeft + areaWidth + 6, areaBottom);
		int y = areaBottom + scroll;
		for (int i = lines.size() - 1; i >= 0; i--) {
			ChatClient.Line line = lines.get(i);
			int height = heightOf(line, areaWidth);
			y -= height;
			if (y + height < areaTop) break;
			if (y > areaBottom) continue;
			List<FormattedCharSequence> parts = font.split(component(line), areaWidth);
			for (int row = 0; row < parts.size(); row++) {
				g.text(font, parts.get(row), areaLeft, y + row * LINE + 1, 0xFFFFFFFF);
			}
		}
		g.disableScissor();
	}

	private int heightOf(ChatClient.Line line, int areaWidth) {
		return heights.computeIfAbsent(line, l -> font.split(component(l), areaWidth).size() * LINE + 2);
	}

	/** What a line looks like. The tag's letters are coloured afresh on every frame. */
	static Component component(ChatClient.Line line) {
		return switch (line.kind()) {
			case NOTE -> Component.literal(line.text()).withStyle(Style.EMPTY.withColor(GREY).withItalic(true));
			case COMMAND -> Component.literal(line.text()).withStyle(Style.EMPTY.withColor(GREY));
			case SAID -> {
				MutableComponent out = Component.empty();
				out.append(part("[", DARK_GREY));
				if (line.tag().equals("OWNER")) {
					for (int i = 0; i < line.tag().length(); i++) {
						out.append(part(String.valueOf(line.tag().charAt(i)), CreatorBadge.ownerTagColour(i)));
					}
				} else {
					out.append(part(line.tag(), tagColour(line.tag())));
				}
				out.append(part("]", DARK_GREY));
				out.append(part(" ", WHITE));
				if (line.tag().equals("OWNER")) {
					for (int i = 0; i < line.name().length(); i++) {
						out.append(part(String.valueOf(line.name().charAt(i)), CreatorBadge.ownerNameColour(i)));
					}
				} else {
					out.append(part(line.name(), tagColour(line.tag())));
				}
				out.append(part(":", DARK_GREY));
				out.append(part(" " + line.text(), WHITE));
				yield out;
			}
		};
	}

	private static Component part(String text, int colour) {
		return Component.literal(text).withStyle(Style.EMPTY.withColor(colour).withBold(false));
	}

	/** Light blue unless the tag has a colour of its own. */
	private static int tagColour(String tag) {
		return switch (tag.toUpperCase(Locale.ROOT)) {
			case "MOD" -> 0x55FF55;
			case "DEV" -> 0xFF55FF;
			case "VIP" -> 0xFFAA00;
			default -> LIGHT_BLUE;
		};
	}

	private void drawCard(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY) {
		String[] paragraphs = {
			"§lJoin the SBBS chat?",
			"A chat for everyone who uses this mod, apart from Hypixel's own.",
			"Joining shares with the mod's server, and every player in the chat: your Minecraft name, your "
				+ "account identifier (proven with a certificate Mojang gives your game, never your token) and "
				+ "what you write. The last hours are kept so that newcomers can catch up.",
			"Commands you type here, such as /p or /msg, go to the game only. They are never sent to the others.",
			"You can leave at any time from here or from the options. Be kind: the owner reads the chat to moderate it, and can delete lines and ban.",
			"Details: PRIVACY.md in the mod's GitHub repository.",
		};
		int y = top + HEADER + 6;
		int wrap = panelWidth - 24;
		for (int i = 0; i < paragraphs.length; i++) {
			for (FormattedCharSequence row : font.split(Component.literal(paragraphs[i]), wrap)) {
				g.text(font, row, left + 12, y, i == 0 ? 0xFFFFFFFF : 0xFFC8CCD6);
				y += LINE;
			}
			y += 5;
		}
		int by = top + panelHeight - 30;
		spot(g, theme, mouseX, mouseY, new Spot("Join the chat", left + 12, by, 90, 18, () -> {
			ChatClient.join();
			init();
		}));
		spot(g, theme, mouseX, mouseY, new Spot("Not now", left + 108, by, 60, 18, this::onClose));
	}

	private void spot(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY, Spot spot) {
		spots.add(spot);
		boolean over = spot.contains(mouseX, mouseY);
		Draw.round(g, spot.x(), spot.y(), spot.w(), spot.h(), 4, over ? 0xFF4A5670 : 0xFF343D52);
		g.centeredText(font, Component.literal(spot.label()), spot.x() + spot.w() / 2,
			spot.y() + (spot.h() - 8) / 2, 0xFFFFFFFF);
	}

	private void leave() {
		ChatClient.leave();
		scroll = 0;
		init();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		for (Spot spot : spots) {
			if (spot.contains(event.x(), event.y())) {
				spot.action().run();
				return true;
			}
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		// Clamped to what there is when drawn.
		scroll = Math.max(0, scroll + (int) (scrollY * 3 * LINE));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (input != null && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
			sendTyped();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Mc.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
