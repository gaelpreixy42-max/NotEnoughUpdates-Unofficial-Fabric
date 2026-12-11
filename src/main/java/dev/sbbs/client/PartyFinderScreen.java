// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import dev.sbbs.compat.Mc;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * The party finder: the Safari parties the mod's players list, and the adverts they have
 * seen at the entrance, with a way to list a party of your own.
 *
 * <p>Asking to join a listed party only tells its leader, who invites you in the game
 * themselves. An advert's button invites its author, as the chat line's does.
 */
final class PartyFinderScreen extends Screen {

	private static final int WIDTH = 340;
	private static final int HEADER = 26;
	private static final int ROW = 24;
	private static final int LINE = 10;

	private record Spot(String label, int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final Screen parent;
	private final List<Spot> spots = new ArrayList<>();
	private boolean creating;
	private int scroll;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;
	private EditBox noteBox;
	private int goal;

	PartyFinderScreen(Screen parent) {
		super(Component.literal("SBBS Party finder"));
		this.parent = parent;
	}

	static void open() {
		Mc.setScreen(new PartyFinderScreen(Mc.screen()));
	}

	@Override
	protected void init() {
		panelWidth = Math.min(WIDTH, width - 16);
		panelHeight = Math.min(280, height - 16);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		ChatClient.screenOpened(true);
		clearWidgets();
		noteBox = null;
		for (int i = 0; i < PartyBoard.GOALS.length; i++) {
			if (PartyBoard.GOALS[i].equals(PartyBoard.goal())) goal = i;
		}
		if (creating && usable()) {
			noteBox = new EditBox(font, left + 12, top + HEADER + 62, panelWidth - 24, 16, Component.literal("Note"));
			noteBox.setMaxLength(60);
			noteBox.setValue(PartyBoard.note());
			noteBox.setHint(Component.literal("A short note, such as \"Macaw run, 2 left\""));
			addRenderableWidget(noteBox);
		}
		if (usable()) PartyBoard.refresh();
	}

	@Override
	public void removed() {
		ChatClient.screenOpened(false);
		super.removed();
	}

	private static boolean usable() {
		return ChatClient.joined() && ConfigManager.get().party.partyFinder;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		spots.clear();
		Theme theme = Theme.current();
		Draw.round(g, left - 1, top - 1, panelWidth + 2, panelHeight + 2, 5, 0xFF3A4254);
		Draw.round(g, left, top, panelWidth, panelHeight, 4, 0xF2161A22);
		g.text(font, Component.literal("§lSBBS §rParty finder"), left + 10, top + 9, theme.accentAt(0));
		Draw.line(g, left + 8, top + HEADER - 3, panelWidth - 16, 1);

		if (!usable()) {
			drawSetup(g, theme, mouseX, mouseY);
			super.extractRenderState(g, mouseX, mouseY, partialTick);
			return;
		}
		int right = left + panelWidth - 10;
		String toggle = creating ? "< Back to the list" : "Refresh";
		int toggleWidth = font.width(toggle) + 14;
		Spot create = new Spot(toggle, right - toggleWidth, top + 4, toggleWidth, 18, () -> {
			if (creating) {
				creating = false;
				scroll = 0;
				init();
			} else {
				PartyBoard.refresh();
			}
		});
		spots.add(create);
		Draw.round(g, create.x(), create.y(), create.w(), create.h(), 4, create.contains(mouseX, mouseY) ? 0xFF4A5670 : 0xFF343D52);
		g.centeredText(font, Component.literal(toggle), create.x() + create.w() / 2, create.y() + 5, 0xFFFFFFFF);
		String state = ChatClient.connected() ? "§a● §r" + ChatClient.online() + " online" : ChatClient.status();
		g.text(font, Component.literal(state), right - toggleWidth - 10 - font.width(state), top + 9, 0xFFFFFFFF);
		if (creating) drawCreate(g, theme, mouseX, mouseY);
		else drawLists(g, theme, mouseX, mouseY);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	private void drawSetup(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY) {
		String[] paragraphs = {
			"The party finder shares Safari parties between the players of this mod.",
			ChatClient.joined()
				? "Turn it on to see the parties others list, and the adverts they see at the entrance. "
					+ "Adverts only appear in Torrhus Canyon."
				: "It uses the SBBS chat's connection, so you have to join the chat first. Joining shares your "
					+ "name and your account identifier with the mod's server; see PRIVACY.md.",
			"Nothing invites anyone for you: asking only tells the leader, and they invite you themselves.",
		};
		int y = top + HEADER + 6;
		for (String paragraph : paragraphs) {
			for (FormattedCharSequence row : font.split(Component.literal(paragraph), panelWidth - 24)) {
				g.text(font, row, left + 12, y, 0xFFC8CCD6);
				y += LINE;
			}
			y += 5;
		}
		int by = top + panelHeight - 30;
		if (!ChatClient.joined()) {
			spot(g, theme, mouseX, mouseY, new Spot("Open the chat", left + 12, by, 90, 18, ChatScreen::open));
		} else {
			spot(g, theme, mouseX, mouseY, new Spot("Turn it on", left + 12, by, 90, 18, () -> {
				ConfigManager.get().party.partyFinder = true;
				ConfigManager.save();
				init();
			}));
		}
	}

	private void drawLists(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY) {
		int areaTop = top + HEADER + 2;
		int areaBottom = top + panelHeight - 40;
		int x = left + 10;
		int w = panelWidth - 20;
		long moved = PartyBoard.sinceReceived();
		List<PartyBoard.Party> parties = new java.util.ArrayList<>(PartyBoard.parties());
		// A player who uses the mod and has listed a party is shown once, as that party.
		List<PartyBoard.Advert> adverts = PartyBoard.adverts().stream()
			.filter((a) -> parties.stream().noneMatch((p) -> p.name().equalsIgnoreCase(a.name()))).toList();
		String self = ChatClient.myUuid();
		// Your own listing is always shown, even before the server has sent the list back.
		if (PartyBoard.listed() && parties.stream().noneMatch((p) -> p.uuid().equals(self))) {
			parties.add(0, new PartyBoard.Party(self, net.minecraft.client.Minecraft.getInstance().getUser().getName(),
				PartyBoard.goal(), PartyBoard.note(), PartyRoster.free(), 0));
		}
		String problem = !ChatClient.connected() ? "Not connected: " + ChatClient.status()
			: !PartyBoard.received() ? "Waiting for the server... (if this stays, the server needs updating)" : null;

		int total = 28 + 16 + Math.max(parties.size(), 1) * ROW + 16 + Math.max(adverts.size(), 1) * ROW;
		scroll = Math.clamp(scroll, 0, Math.max(0, total - (areaBottom - areaTop)));
		g.enableScissor(left + 4, areaTop, left + panelWidth - 4, areaBottom);
		int y = areaTop - scroll;
		g.text(font, Component.literal(problem != null ? "§c" + problem
			: "Click Ask to join a party, or the green button below to list yours."), x, y + 3, 0xFFC8CCD6);
		y += 16;
		g.text(font, Component.literal("Listed by the mod's players"), x, y + 3, theme.accentAt(0));
		y += 16;
		if (parties.isEmpty()) {
			g.text(font, Component.literal("No party is listed yet."), x, y + 6, 0xFFC8CCD6);
			y += ROW;
		}
		for (PartyBoard.Party party : parties) {
			boolean mine = party.uuid().equals(self);
			String info = (party.uuid().equals(self) && PartyRoster.free() == 0 ? "FULL, hidden until a seat opens - " : "")
				+ PartyBoard.goalLabel(party.goal()) + (party.note().isEmpty() ? "" : " - " + party.note());
			row(g, theme, x, y, w, party.name(), seats(party.seats()), info, age(party.age() + moved));
			if (!mine && inside(y, areaTop, areaBottom)) {
				spot(g, theme, mouseX, mouseY, new Spot("Ask", x + w - 36, y + 3, 36, 16, () -> PartyBoard.ask(party)));
			}
			y += ROW;
		}
		y += 0;
		g.text(font, Component.literal("Players without the mod (seen in the lobby chat)"), x, y + 3, theme.accentAt(0));
		y += 16;
		if (adverts.isEmpty()) {
			g.text(font, Component.literal("None lately. Players of the mod in Torrhus Canyon share the adverts they see."), x, y + 6, 0xFFC8CCD6);
		}
		for (PartyBoard.Advert advert : adverts) {
			row(g, theme, x, y, w, advert.name(), seats(advert.seats()),
				"No mod - " + PartyBoard.goalLabel(advert.goal()) + " - sends them an invite, they accept", age(advert.age() + moved));
			if (inside(y, areaTop, areaBottom)) {
				spot(g, theme, mouseX, mouseY, new Spot("Request", x + w - 50, y + 3, 50, 16, () -> {
					if (PartyFinder.join(advert.name())) PartyBoard.claim(advert.name());
				}));
			}
			y += ROW;
		}
		g.disableScissor();

		// The one button that matters, large and at the bottom.
		String label = PartyBoard.listed() ? "Edit or remove my party" : "+ CREATE MY PARTY";
		Spot big = new Spot(label, left + 12, top + panelHeight - 34, panelWidth - 24, 26, () -> {
			creating = true;
			scroll = 0;
			init();
		});
		spots.add(big);
		Draw.round(g, big.x(), big.y(), big.w(), big.h(), 5, big.contains(mouseX, mouseY) ? 0xFF4CB86A : 0xFF3A9A56);
		g.centeredText(font, Component.literal("§l" + label), big.x() + big.w() / 2, big.y() + 9, 0xFFFFFFFF);
	}

	private static boolean inside(int y, int areaTop, int areaBottom) {
		return y >= areaTop - 2 && y + ROW <= areaBottom + 2;
	}

	private void row(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, String name, String dots, String info, String age) {
		Draw.round(g, x, y, w - 2, ROW - 3, 3, 0xFF262C3A);
		g.text(font, Component.literal("§b" + name), x + 5, y + 3, 0xFFFFFFFF);
		g.text(font, Component.literal(dots), x + 5 + font.width(name) + 8, y + 3, 0xFFFFFFFF);
		String shown = font.plainSubstrByWidth(info + "  " + age, w - 64);
		g.text(font, Component.literal(shown), x + 5, y + 13, 0xFFC8CCD6);
	}

	/** Filled dots for who is in, hollow for the seats left. */
	private static String seats(int free) {
		return "§e" + "●".repeat(4 - free) + "§a" + "○".repeat(free);
	}

	private static String age(long millis) {
		long minutes = millis / 60_000;
		return minutes < 1 ? "just now" : minutes + " min ago";
	}

	private void drawCreate(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY) {
		int x = left + 12;
		int y = top + HEADER + 6;
		g.text(font, Component.literal(PartyBoard.listed() ? "Your party is listed. Change it and click Update."
			: "1. Pick your goal  2. Write a note  3. Click List my party"), x, y, 0xFFFFFFFF);
		Draw.round(g, x - 1, top + HEADER + 61, panelWidth - 22, 18, 3, 0xFF3C8DDE);
		Draw.round(g, x, top + HEADER + 62, panelWidth - 24, 16, 3, 0xFF2A3142);
		spot(g, theme, mouseX, mouseY, new Spot("For: " + PartyBoard.GOAL_LABELS[goal], x, y + 14, 120, 18, () -> {
			goal = (goal + 1) % PartyBoard.GOALS.length;
		}));
		g.text(font, Component.literal("Seats left: " + PartyBoard.seats() + " (follows your party)"), x + 128, y + 19, 0xFFC8CCD6);
		SbbsConfig.PartyConfig options = ConfigManager.get().party;
		spot(g, theme, mouseX, mouseY, new Spot("Auto-invite: " + (options.autoInvite ? "ON" : "OFF"),
			x + 168, top + HEADER + 36, 90, 18, () -> {
				options.autoInvite = !options.autoInvite;
				ConfigManager.save();
			}));
		int by = top + HEADER + 90;
		Spot list = new Spot(PartyBoard.listed() ? "Update my party" : "LIST MY PARTY", x, by, 150, 24, () -> {
			PartyBoard.list(PartyBoard.GOALS[goal], noteBox == null ? "" : noteBox.getValue());
			creating = false;
			scroll = 0;
			init();
		});
		spots.add(list);
		Draw.round(g, list.x(), list.y(), list.w(), list.h(), 5, list.contains(mouseX, mouseY) ? 0xFF4CB86A : 0xFF3A9A56);
		g.centeredText(font, Component.literal("§l" + list.label()), list.x() + list.w() / 2, list.y() + 8, 0xFFFFFFFF);
		if (PartyBoard.listed()) {
			spot(g, theme, mouseX, mouseY, new Spot("Remove my party", x + 158, by + 3, 100, 18, () -> {
				PartyBoard.unlist();
				creating = false;
				init();
			}));
		}
		String help = "When a player clicks \"Ask\" on your party, they are invited with /p "
			+ (ConfigManager.get().party.autoInvite ? "automatically" : "once you click [Invite] in the chat")
			+ ", and they accept for themselves. Only players who clicked can trigger it. The seats left follow your "
			+ "party as the game announces it (use /p list if it was already on). The listing goes away when you "
			+ "leave the chat or the game.";
		int hy = by + 34;
		for (FormattedCharSequence row : font.split(Component.literal(help), panelWidth - 24)) {
			g.text(font, row, x, hy, 0xFFC8CCD6);
			hy += LINE;
		}
	}

	private void spot(GuiGraphicsExtractor g, Theme theme, int mouseX, int mouseY, Spot spot) {
		spots.add(spot);
		boolean over = spot.contains(mouseX, mouseY);
		Draw.round(g, spot.x(), spot.y(), spot.w(), spot.h(), 4, over ? 0xFF4A5670 : 0xFF343D52);
		g.centeredText(font, Component.literal(spot.label()), spot.x() + spot.w() / 2,
			spot.y() + (spot.h() - 8) / 2, 0xFFFFFFFF);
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
		scroll = Math.max(0, scroll - (int) (scrollY * 12));
		return true;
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
