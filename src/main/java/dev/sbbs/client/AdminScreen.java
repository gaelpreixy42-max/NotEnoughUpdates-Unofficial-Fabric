// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sbbs.SBBS;
import dev.sbbs.client.ui.Draw;
import dev.sbbs.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * {@code /sbbs admin}: the players online with the mod, for its creator, one line each
 * with the version they run and nothing else.
 *
 * <p>The server is what keeps this to the creator: it answers only to a sign-in proven
 * by Mojang's certificate for that one account. It knows nothing of who the players are,
 * so there are no names to give.
 */
final class AdminScreen extends Screen {

	/** GaelPreixy. */
	private static final UUID CREATOR = UUID.fromString("c2f28a5f-e8ea-45f2-8403-74606644d190");

	private static final int WIDTH = 220;
	private static final int ROW = 14;
	private static final int HEADER = 26;

	/** The version of each player online. */
	private List<String> versions = new ArrayList<>();
	/** Whether the first line is this game. */
	private boolean you;
	private String status = "";
	private boolean asking;
	private double scroll;
	private int left;
	private int top;
	private int height_;

	AdminScreen() {
		super(Component.literal("SBBS admin"));
		ask();
	}

	static boolean isCreator() {
		return CREATOR.equals(Minecraft.getInstance().getUser().getProfileId());
	}

	private void ask() {
		if (asking) return;
		asking = true;
		status = "Asking the server...";
		Minecraft client = Minecraft.getInstance();
		ModServer.run(() -> {
			try {
				List<String> answer = read(ModServer.signedPost(client, "/admin", ""));
				client.execute(() -> {
					// Lines say nothing but the version, so any one of ours will do as us.
					String mine = OnlineCount.version();
					you = OnlineCount.countsMe() && answer.remove(mine);
					if (you) answer.add(0, mine);
					versions = answer;
					status = answer.isEmpty() ? "Nobody is online." : "";
					asking = false;
				});
			} catch (Exception failed) {
				SBBS.LOGGER.warn("Admin list failed: {}", failed.getMessage());
				client.execute(() -> {
					versions = new ArrayList<>();
					status = "Failed: " + failed.getMessage();
					asking = false;
				});
			}
		});
	}

	private static List<String> read(String answer) {
		List<String> versions = new ArrayList<>();
		for (JsonElement element : JsonParser.parseString(answer).getAsJsonObject().getAsJsonArray("versions")) {
			JsonObject row = element.getAsJsonObject();
			// The counter of 1.2.1 sends no version.
			String version = row.get("version").isJsonNull() ? "1.2.1" : row.get("version").getAsString();
			for (int i = row.get("count").getAsInt(); i > 0 && versions.size() < 2000; i--) {
				versions.add(version);
			}
		}
		return versions;
	}

	@Override
	protected void init() {
		height_ = Math.min(240, height - 16);
		left = (width - WIDTH) / 2;
		top = (height - height_) / 2;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme theme = Theme.current();
		Draw.card(g, left, top, WIDTH, height_, 0.96f);
		if (!theme.panels()) Draw.round(g, left, top, WIDTH, height_, 4, 0xE0101010);

		String title = "§lOnline players" + (versions.isEmpty() ? "" : " §r(" + versions.size() + ")");
		g.text(font, Component.literal(title), left + 10, top + 9, theme.accentAt(0));
		boolean over = overRefresh(mouseX, mouseY);
		Draw.round(g, left + WIDTH - 58, top + 5, 50, 16, 4, Draw.alpha(theme.surface(), over ? 1f : 0.6f));
		g.centeredText(font, Component.literal("Refresh"), left + WIDTH - 33, top + 9, theme.text());
		Draw.line(g, left + 8, top + HEADER - 2, WIDTH - 16, 1);

		int listTop = top + HEADER + 2;
		int listBottom = top + height_ - 6;
		if (!status.isEmpty()) {
			int y = listTop + 4;
			for (var line : font.split(Component.literal(status), WIDTH - 20)) {
				g.text(font, line, left + 10, y, theme.muted());
				y += 10;
			}
			return;
		}

		scroll = Math.max(0, Math.min(scroll, versions.size() * ROW - (listBottom - listTop)));
		g.enableScissor(left, listTop, left + WIDTH, listBottom);
		for (int i = 0; i < versions.size(); i++) {
			int y = listTop + i * ROW - (int) scroll;
			if (y + ROW < listTop || y > listBottom) continue;
			boolean mine = you && i == 0;
			String who = mine ? "You" : "Player " + (you ? i : i + 1);
			g.text(font, Component.literal(who), left + 12, y + 3, mine ? theme.accent() : theme.text());
			String version = versions.get(i);
			g.text(font, Component.literal(version), left + WIDTH - 12 - font.width(version), y + 3, theme.muted());
		}
		g.disableScissor();
	}

	private boolean overRefresh(double mouseX, double mouseY) {
		return mouseX >= left + WIDTH - 58 && mouseX < left + WIDTH - 8 && mouseY >= top + 5 && mouseY < top + 21;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (overRefresh(event.x(), event.y())) {
			ask();
			return true;
		}
		return super.mouseClicked(event, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll -= scrollY * ROW * 2;
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
