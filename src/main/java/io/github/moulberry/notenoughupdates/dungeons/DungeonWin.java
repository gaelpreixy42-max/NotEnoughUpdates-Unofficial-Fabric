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

package io.github.moulberry.notenoughupdates.dungeons;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.GlStateManager;
import io.github.moulberry.notenoughupdates.util.GuiScale;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.neu.unofficial.util.LegacyText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ecran de fin de donjon (note de l'equipe + statistiques + confettis).
 * Port 26.x : le panneau 3D qui tourne est reproduit en 2D (rotation Z reelle, rotations X/Y rendues par une
 * compression de l'image) et l'epaisseur du panneau n'est pas dessinee.
 */
public class DungeonWin {
	private static class Confetti {
		private float x;
		private float y;
		private float xLast;
		private float yLast;
		private int life;
		private float xVel;
		private float yVel;
		private final int id;

		public Confetti(float x, float y, float xVel, float yVel) {
			this.x = x;
			this.xLast = x;
			this.y = y;
			this.yLast = y;
			this.xVel = xVel;
			this.yVel = yVel;
			this.id = rand.nextInt(16);
			this.life = 20 + rand.nextInt(10);
		}
	}

	private static Identifier id(String n) { return Identifier.parse("notenoughupdates:dungeon_win/" + n); }

	public static Identifier CONFETTI = id("confetti.png");
	public static Identifier SPLUS = id("splus.png");
	public static Identifier S = id("s.png");
	public static Identifier A = id("a.png");
	public static Identifier B = id("b.png");
	public static Identifier C = id("c.png");
	public static Identifier D = id("d.png");
	public static Identifier TEAM_SCORE = SPLUS;

	private static final int SCALE_FACTOR = 3;
	private static final int WIDTH = 32 * SCALE_FACTOR;
	private static final int HEIGHT = 16 * SCALE_FACTOR;

	private static boolean hideChat = false;
	private static long lastDungeonFinish = 0;
	private static final Pattern TEAM_SCORE_REGEX = Pattern.compile("Team Score: [0-9]+ \\((S\\+|S|A|B|C|D)\\)");

	private static final ScheduledExecutorService SES = Executors.newScheduledThreadPool(1, r -> {
		Thread t = new Thread(r, "NEU-DungeonWin");
		t.setDaemon(true);
		return t;
	});

	public static Random rand = new Random();
	public static final List<Confetti> confetti = new ArrayList<>();
	public static final List<String> text = new ArrayList<>();
	public static long startTime = 0;

	private static boolean seenDungeonWinOverlayThisRun = false;

	static {
		for (int i = 0; i < 10; i++) {
			text.add("{PLACEHOLDER DUNGEON STAT #" + i + "}");
		}
	}

	private static boolean disabled() {
		return NotEnoughUpdates.INSTANCE.config.dungeons.dungeonWinMillis < 100 ||
			!NotEnoughUpdates.INSTANCE.config.dungeons.enableDungeonWin;
	}

	public static void displayWin() {
		if (disabled()) return;
		startTime = System.currentTimeMillis();
		synchronized (confetti) {
			confetti.clear();
		}
	}

	/** Appele a chaque tick client. */
	public static void tick() {
		if (disabled()) return;
		if (System.currentTimeMillis() - startTime > 5000) return;
		int deltaTime = (int) (System.currentTimeMillis() - startTime);

		synchronized (confetti) {
			if (deltaTime < 1000) {
				var win = net.minecraft.client.Minecraft.getInstance().getWindow();
				GuiScale sr = new GuiScale(2, (int) Math.ceil(win.getWidth() / 2.0), (int) Math.ceil(win.getHeight() / 2.0));
				int cap = 0;
				if (TEAM_SCORE == SPLUS) cap = 200;
				else if (TEAM_SCORE == S) cap = 100;
				else if (TEAM_SCORE == A) cap = 50;
				int maxConfetti = Math.min(cap, deltaTime / 5);
				while (confetti.size() < maxConfetti) {
					int y;
					if (deltaTime < 500) {
						y = sr.getScaledHeight() / 2 - (int) (Math.sin(deltaTime / 1000f * Math.PI) * sr.getScaledHeight() / 9);
					} else {
						y = sr.getScaledHeight() / 6 + (int) (Math.sin(deltaTime / 1000f * Math.PI) * sr.getScaledHeight() * 4 / 18);
					}
					int xOffset = -WIDTH / 2 + rand.nextInt(WIDTH);
					int x = sr.getScaledWidth() / 2 + xOffset;

					int xVel = xOffset / 2;
					int yVel = -25 - rand.nextInt(10) + Math.abs(xVel) / 2;

					confetti.add(new Confetti(x, y, xVel, yVel));
				}
			} else {
				confetti.removeIf(c -> c.life <= 0);
			}

			for (Confetti c : confetti) {
				c.yVel += 1;
				c.xVel /= 1.1f;
				c.yVel /= 1.1f;
				c.xLast = c.x;
				c.yLast = c.y;
				c.x += c.xVel;
				c.y += c.yVel;
				c.life--;
			}
		}
	}

	/** Renvoie false pour masquer le message (les statistiques sont affichees par l'ecran de fin a la place). */
	public static boolean allowMessage(Component message) {
		if (disabled()) return true;

		long currentTime = System.currentTimeMillis();
		String unformatted = Utils.cleanColour(message.getString());

		if (unformatted.trim().startsWith("Team Score:")) {
			if (currentTime - lastDungeonFinish > 30000) {
				Matcher matcher = TEAM_SCORE_REGEX.matcher(unformatted);
				if (matcher.find()) {
					lastDungeonFinish = currentTime;
					String score = matcher.group(1);
					switch (score.toUpperCase(Locale.ROOT)) {
						case "S+" -> TEAM_SCORE = SPLUS;
						case "S" -> TEAM_SCORE = S;
						case "A" -> TEAM_SCORE = A;
						case "B" -> TEAM_SCORE = B;
						case "C" -> TEAM_SCORE = C;
						default -> TEAM_SCORE = D;
					}

					SES.schedule(() -> net.minecraft.client.Minecraft.getInstance().execute(
						() -> NotEnoughUpdates.INSTANCE.sendChatMessage("/showextrastats")), 100L, TimeUnit.MILLISECONDS);
					seenDungeonWinOverlayThisRun = false;
				}
			}
		}
		if (currentTime - lastDungeonFinish > 100 && currentTime - lastDungeonFinish < 10000) {
			if (hideChat) {
				synchronized (text) {
					if (text.size() > 50) text.clear();

					if (unformatted.contains("▬")) {
						hideChat = false;
						displayWin();
						seenDungeonWinOverlayThisRun = true;
						return false;
					} else {
						if (unformatted.trim().length() > 0 && !seenDungeonWinOverlayThisRun) {
							if (unformatted.contains("The Catacombs") || unformatted.contains("Master Mode The Catacombs") ||
								unformatted.contains("Team Score") || unformatted.contains("Defeated") ||
								unformatted.contains("Total Damage") || unformatted.contains("Ally Healing") ||
								unformatted.contains("Enemies Killed") || unformatted.contains("Deaths") ||
								unformatted.contains("Secrets Found")) {
								String formatted = LegacyText.toLegacy(message);
								text.add(formatted.length() > 6 ? formatted.substring(6).trim() : formatted.trim());
							}
						}
						return false;
					}
				}
			} else {
				if (unformatted.contains("▬") && !seenDungeonWinOverlayThisRun) {
					hideChat = true;
					synchronized (text) {
						text.clear();
					}
					return false;
				}
			}
		}
		return true;
	}

	private static void drawConfetti(Confetti c, float partialTicks) {
		Utils.bindTexture(CONFETTI);
		Utils.color(1, 1, 1, Math.min(1, c.life / 4f));
		Utils.drawTexturedRect(
			c.xLast + (c.x - c.xLast) * partialTicks - 4,
			c.yLast + (c.y - c.yLast) * partialTicks - 4,
			8, 8,
			(c.id % 4) / 4f, (c.id % 4 + 1) / 4f,
			(c.id / 4) / 4f, (c.id / 4 + 1) / 4f,
			0
		);
	}

	/** Appele a chaque image de HUD. */
	public static void render(float partialTicks) {
		if (disabled()) return;
		int maxTime = Math.min(30000, NotEnoughUpdates.INSTANCE.config.dungeons.dungeonWinMillis);
		if (System.currentTimeMillis() - startTime > maxTime) return;
		if (Utils.graphics() == null) return;
		int deltaTime = (int) (System.currentTimeMillis() - startTime);

		float alpha = Math.max(0, Math.min(1, 1 - (deltaTime - maxTime + 150) / 150f));

		GuiScale sr = Utils.pushGuiScale(2);
		try {
			if (deltaTime > 600) {
				float bottom;
				if (deltaTime < 1000) {
					bottom = sr.getScaledHeight() / 6f +
						(float) Math.sin(deltaTime / 1000f * Math.PI) * sr.getScaledHeight() * 4 / 18 + HEIGHT / 2;
				} else {
					bottom = sr.getScaledHeight() / 6f + HEIGHT / 2;
				}
				List<String> lines;
				synchronized (text) {
					lines = new ArrayList<>(text);
				}
				for (int i = 0; i < lines.size(); i++) {
					String line = lines.get(i);
					float textCenterY = sr.getScaledHeight() / 6f + HEIGHT / 2 + 7 + i * 10;
					if (textCenterY > bottom) {
						int textAlpha = (int) (alpha * (deltaTime > 1000 ? 255 : Math.min(255, (textCenterY - bottom) / 30f * 255)));
						if (textAlpha > 150) {
							for (int xOff = -2; xOff <= 2; xOff++) {
								for (int yOff = -2; yOff <= 2; yOff++) {
									if (Math.abs(xOff) != Math.abs(yOff)) {
										Utils.drawStringCentered(
											Utils.cleanColourNotModifiers(line),
											sr.getScaledWidth() / 2 + xOff / 2f,
											textCenterY + yOff / 2f,
											false,
											((textAlpha / Math.max(Math.abs(xOff), Math.abs(yOff))) << 24)
										);
									}
								}
							}
						}
						if (textAlpha > 3) {
							Utils.drawStringCentered(line, sr.getScaledWidth() / 2f, textCenterY, false, (textAlpha << 24) | 0x00FFFFFF);
						}
					}
				}
			}

			List<Confetti> snapshot;
			synchronized (confetti) {
				snapshot = new ArrayList<>(confetti);
			}
			for (Confetti c : snapshot) {
				if (c.life >= 15) drawConfetti(c, partialTicks);
			}

			Utils.bindTexture(TEAM_SCORE);
			Utils.color(1, 1, 1, alpha);

			GlStateManager.pushMatrix();
			float sx = 1; // compression horizontale (rotation autour de Y)
			float sy = 1; // compression verticale (rotation autour de X)
			if (deltaTime < 1600) {
				GlStateManager.translate(sr.getScaledWidth() / 2f, 0, 0);
				if (deltaTime < 500) {
					GlStateManager.translate(0,
						sr.getScaledHeight() / 2f - (float) Math.sin(deltaTime / 1000f * Math.PI) * sr.getScaledHeight() / 9, 0);
				} else if (deltaTime < 1000) {
					GlStateManager.translate(0,
						sr.getScaledHeight() / 6f + (float) Math.sin(deltaTime / 1000f * Math.PI) * sr.getScaledHeight() * 4 / 18, 0);
				} else {
					GlStateManager.translate(0, sr.getScaledHeight() / 6f, 0);
				}
				if (deltaTime < 200) {
					float scale = deltaTime / 200f;
					GlStateManager.scale(scale, scale, 1);
				} else if (deltaTime < 1000) {
					float scale = 1 + (float) Math.sin((deltaTime - 200) / 800f * Math.PI) * 0.8f;
					GlStateManager.scale(scale, scale, 1);
				} else if (deltaTime < 1100) {
					float scale = 1 + (float) Math.sin((deltaTime - 1000) / 100f * Math.PI) * 0.15f;
					GlStateManager.scale(scale, scale, 1);
				}

				if (deltaTime < 600) {
					sx = (float) Math.cos(Math.toRadians(180 + deltaTime / 600f * 180));
					sy = (float) Math.cos(Math.toRadians(180 - deltaTime / 600f * 180));
					GlStateManager.rotate(-180 - deltaTime / 600f * 165, 0, 0, 1);
				} else if (deltaTime < 1000) {
					GlStateManager.rotate(15 - (deltaTime - 600) / 400f * 11, 0, 0, 1);
				} else {
					float logFac = 1 - (float) Math.log((deltaTime - 1000) / 600f * 1.7f + 1);
					logFac = logFac * logFac;
					GlStateManager.rotate(4f * logFac, 0, 0, 1);
					float x = (deltaTime - 1000) / 300f;
					sx = (float) Math.cos(Math.toRadians(40 * (1 - Math.log(x * 0.85f + 1)) * Math.sin(10 * x * x)));
				}
			} else {
				GlStateManager.translate(sr.getScaledWidth() / 2f, sr.getScaledHeight() / 6f, 0);
			}

			if (Math.abs(sx) > 0.01f && Math.abs(sy) > 0.01f) {
				GlStateManager.scale(sx, sy, 1);
				Utils.drawTexturedRect(-WIDTH / 2f, -HEIGHT / 2f, WIDTH, HEIGHT, 0);
			}
			GlStateManager.popMatrix();

			for (Confetti c : snapshot) {
				if (c.life > 0 && c.life < 15) drawConfetti(c, partialTicks);
			}
		} finally {
			Utils.pushGuiScale(-1);
			Utils.color(1, 1, 1, 1);
		}
	}
}
