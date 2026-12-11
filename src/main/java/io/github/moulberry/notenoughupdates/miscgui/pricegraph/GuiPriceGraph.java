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
package io.github.moulberry.notenoughupdates.miscgui.pricegraph;

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import io.github.moulberry.notenoughupdates.util.SpecialColour;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/** Graphique de l'historique des prix d'un objet (port de GuiPriceGraph). */
public class GuiPriceGraph extends Screen {
	private static final int X_SIZE = 364;
	private static final int Y_SIZE = 215;
	private static final SimpleDateFormat dateFormat = new SimpleDateFormat("'\u00a7b'd MMMMM yyyy '\u00a7eat\u00a7b' HH:mm");

	private final Identifier texture;
	private final GraphDataProvider dataProvider;
	private final CompletableFuture<Map<Instant, PriceObject>> rawData;
	private TreeMap<Instant, PriceObject> data = new TreeMap<>();
	private boolean processedData = false;
	private boolean hasSellData = false;
	private Instant firstTime = Instant.now();
	private Instant lastTime = Instant.now();
	private double lowestPrice = 0.0;
	private double highestPrice = 1.0;
	private int guiLeft = 0;
	private int guiTop = 0;

	/** 0 = heure, 1 = jour, 2 = semaine, 3 = tout, 4 = personnalise. */
	private int mode = NotEnoughUpdates.INSTANCE.config.ahGraph.defaultMode;

	private String itemName = null;
	private ItemStack itemStack = null;

	private boolean customSelecting = false;
	private int customSelectionStart = 0;
	private int customSelectionEnd = 0;

	private final Map<Double, double[]> buyPoints = new HashMap<>();
	private final Map<Double, double[]> sellPoints = new HashMap<>();
	private final Map<Double, Double> buyMovingAverage = new HashMap<>();
	private final Map<Double, double[]> buyMovingAveragePoints = new HashMap<>();
	private final Map<Double, Double> sellMovingAverage = new HashMap<>();
	private final Map<Double, double[]> sellMovingAveragePoints = new HashMap<>();

	public GuiPriceGraph(String itemId) {
		super(Component.literal("Price Graph"));
		var config = NotEnoughUpdates.INSTANCE.config.ahGraph;
		switch (config.graphStyle) {
			case 1: texture = Identifier.parse("notenoughupdates:price_graph_gui/price_information_gui_dark.png"); break;
			case 2: texture = Identifier.parse("notenoughupdates:price_graph_gui/price_information_gui_phqdark.png"); break;
			case 3: texture = Identifier.parse("notenoughupdates:price_graph_gui/price_information_gui_fsr.png"); break;
			default: texture = Identifier.parse("notenoughupdates:price_graph_gui/price_information_gui.png");
		}
		dataProvider = config.dataSource == 0 ? ServerGraphDataProvider.INSTANCE : LocalGraphDataProvider.INSTANCE;
		rawData = dataProvider.loadData(itemId);

		var info = NotEnoughUpdates.INSTANCE.manager.getItemInformation();
		if (info.containsKey(itemId)) {
			JsonObject itemInfo = info.get(itemId);
			itemName = itemInfo.get("displayname").getAsString();
			itemStack = NotEnoughUpdates.INSTANCE.manager.jsonToStack(itemInfo);
		}
	}

	private Map<Instant, PriceObject> raw() {
		try {
			return rawData.get();
		} catch (Exception e) {
			return null;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		var config = NotEnoughUpdates.INSTANCE.config.ahGraph;
		Utils.beginFrame(g);
		Utils.drawGradientRect(0, 0, width, height, -1072689136, -804253680);

		guiLeft = (width - X_SIZE) / 2;
		guiTop = (height - Y_SIZE) / 2;

		if (customSelecting) {
			customSelectionEnd = mouseX < guiLeft + 17 ? guiLeft + 17 : Math.min(mouseX, guiLeft + 315);
		}

		Utils.bindTexture(texture);
		Utils.color(1, 1, 1, 1);
		Utils.drawTexturedRect(guiLeft, guiTop, X_SIZE, Y_SIZE, 0f, X_SIZE / 512f, 0f, Y_SIZE / 512f, 0);
		for (int i = 0; i < 4; i++) {
			Utils.drawTexturedRect(
				guiLeft + 245 + 18 * i, guiTop + 17, 16, 16,
				(16f * i) / 512f, (16 + 16f * i) / 512f,
				(mode == i ? 215 : 231) / 512f, (mode == i ? 231 : 247) / 512f, 0
			);
		}

		if (itemName != null && itemStack != null) {
			Utils.drawItemStack(itemStack, guiLeft + 16, guiTop + 11);
			Utils.drawStringScaledMax(itemName, guiLeft + 35, guiTop + 13, false, 0xffffff, 1.77f, 208);
		}

		Map<Instant, PriceObject> raw = rawData.isDone() ? raw() : null;
		if (!rawData.isDone()) {
			Utils.drawStringCentered("Loading...", guiLeft + 166, guiTop + 116, false, -0x100);
		} else if (raw == null || raw.size() < 2 || (data.isEmpty() && processedData)) {
			Utils.drawStringCentered("No data found.", guiLeft + 166, guiTop + 116, false, -0x10000);
		} else if (data.isEmpty()) {
			processData(raw);
		} else {
			renderGraph(mouseX, mouseY);
		}

		if (mouseY >= guiTop + 17 && mouseY <= guiTop + 35 && mouseX >= guiLeft + 244 && mouseX <= guiLeft + 316) {
			int index = (mouseX - guiLeft - 245) / 18;
			g.fill(guiLeft + 245 + 18 * index, guiTop + 17, guiLeft + 261 + 18 * index, guiTop + 33, -0x7f000001);
			String tip;
			switch (index) {
				case 0: tip = "Show 1 Hour"; break;
				case 1: tip = "Show 1 Day"; break;
				case 2: tip = "Show 1 Week"; break;
				default: tip = dataProvider instanceof LocalGraphDataProvider ? "Show All" : "Show 1 Month";
			}
			g.nextStratum();
			Utils.drawHoveringText(List.of(tip), mouseX, mouseY);
		}
	}

	private void renderGraph(int mouseX, int mouseY) {
		var config = NotEnoughUpdates.INSTANCE.config.ahGraph;
		int buyColor = SpecialColour.specialToChromaRGB(config.graphColor);
		int sellColor = SpecialColour.specialToChromaRGB(config.graphColor2);
		int buyMovingAverageColor = SpecialColour.specialToChromaRGB(config.movingAverageColor);
		int sellMovingAverageColor = SpecialColour.specialToChromaRGB(config.movingAverageColor2);
		Double prevX = null;
		Double prevY = null;

		if (hasSellData) {
			drawGradient(sellColor);
			for (var point : data.entrySet()) {
				if (point.getValue().sellPrice == null) continue;
				double x = getX(point.getKey());
				double y = getY(point.getValue().sellPrice);
				if (prevX != null) drawCoveringQuad(x, y, prevX, prevY);
				prevX = x;
				prevY = y;
			}
		}

		prevX = null;
		prevY = null;
		Map.Entry<Instant, PriceObject> closestPoint = data.firstEntry();
		double closestDistance = Double.MAX_VALUE;

		drawGradient(buyColor);
		for (var point : data.entrySet()) {
			double x = getX(point.getKey());
			double y = getY(point.getValue().buyPrice);
			if (prevX != null) drawCoveringQuad(x, y, prevX, prevY);
			double distance = Math.abs(mouseX - x);
			if (closestDistance > distance) {
				closestPoint = point;
				closestDistance = distance;
			}
			prevX = x;
			prevY = y;
		}
		prevX = null;

		for (var point : data.entrySet()) {
			double x = getX(point.getKey());
			if (prevX != null) {
				if (config.movingAverages) {
					drawLine(x, prevX, buyMovingAveragePoints.get(x), sellMovingAveragePoints.get(x),
						buyMovingAverageColor, sellMovingAverageColor);
				}
				drawLine(x, prevX, buyPoints.get(x), sellPoints.get(x), buyColor, sellColor);
			}
			prevX = x;
		}

		// Axe Y : prix
		for (int i = 0; i <= 6; i++) {
			long price = (long) map(i, 0.0, 6.0, highestPrice, lowestPrice);
			Utils.drawStringF(formatPrice(price), guiLeft + 320f,
				(float) map(i, 0.0, 6.0, guiTop + 35.0, guiTop + 198.0) - 9 / 2f, false, 0x8b8b8b);
		}
		// Axe X : heures ou jours
		boolean showDays = lastTime.getEpochSecond() - firstTime.getEpochSecond() > 86400;
		double amountOfTime = (lastTime.getEpochSecond() - firstTime.getEpochSecond()) / (showDays ? 86400.0 : 3600.0);
		double pixelsPerTime = 298.0 / amountOfTime;
		Date firstDate = Date.from(firstTime);
		Instant time = firstTime.plusSeconds(showDays ? (24 - firstDate.getHours()) * 3600L : (60 - firstDate.getMinutes()) * 60L);
		double xPos = getX(time);
		double lastX = -100.0;
		while (xPos < guiLeft + 315) {
			if (Math.abs(xPos - lastX) > 30) {
				Date d = Date.from(time);
				Utils.drawStringCentered(String.valueOf(showDays ? d.getDate() : d.getHours()), (float) xPos, guiTop + 206, false, 0x8b8b8b);
				lastX = xPos;
			}
			time = time.plusSeconds(showDays ? 86400L : 3600L);
			xPos += pixelsPerTime;
		}

		if (mouseX >= guiLeft + 17 && mouseX <= guiLeft + 315 && mouseY >= guiTop + 35 && mouseY <= guiTop + 198 && !customSelecting) {
			List<String> text = new ArrayList<>();
			PriceObject v = closestPoint.getValue();
			double x = getX(closestPoint.getKey());
			double y = getY(v.buyPrice);
			text.add(dateFormat.format(Date.from(closestPoint.getKey())));
			String Y = "\u00a7e\u00a7l";
			String G = "\u00a76\u00a7l";
			if (v.sellPrice == null) {
				text.add(Y + "Lowest BIN: " + G + StringUtils.formatNumber(v.buyPrice));
				if (config.movingAverages && buyMovingAverage.get(x) != null) {
					text.add(Y + "Lowest BIN Moving Average: " + G + StringUtils.formatNumber(buyMovingAverage.get(x)));
				}
			} else {
				text.add(Y + "Bazaar Insta-Buy: " + G + StringUtils.formatNumber(v.buyPrice));
				text.add(Y + "Bazaar Insta-Sell: " + G + StringUtils.formatNumber(v.sellPrice));
				if (config.movingAverages) {
					if (buyMovingAverage.get(x) != null) {
						text.add(Y + "Bazaar Insta-Buy Moving Average: " + G + StringUtils.formatNumber(buyMovingAverage.get(x)));
					}
					if (sellMovingAverage.get(x) != null) {
						text.add(Y + "Bazaar Insta-Sell Moving Average: " + G + StringUtils.formatNumber(sellMovingAverage.get(x)));
					}
				}
			}
			Utils.drawLine((float) x, guiTop + 35, (float) x, guiTop + 198, 2, 0x4D8b8b8b);
			Utils.bindTexture(texture);
			Utils.color(1, 1, 1, 1);
			dot(x, y);
			if (v.sellPrice != null) dot(x, getY(v.sellPrice));
			if (config.movingAverages) {
				double[] b = buyMovingAveragePoints.get(x);
				if (b != null) dot(x, b[1]);
				double[] s = sellMovingAveragePoints.get(x);
				if (s != null) dot(x, s[1]);
			}
			Utils.graphics().nextStratum();
			Utils.drawHoveringText(text, (int) x, (int) y);
		}

		if (customSelecting) {
			int c = -0x39393a;
			Utils.drawDottedLine(customSelectionStart, guiTop + 36f, customSelectionStart, guiTop + 197f, 2, 10, c);
			Utils.drawDottedLine(customSelectionEnd, guiTop + 36f, customSelectionEnd, guiTop + 197f, 2, 10, c);
			Utils.drawDottedLine(customSelectionStart, guiTop + 36f, customSelectionEnd, guiTop + 36f, 2, 10, c);
			Utils.drawDottedLine(customSelectionStart, guiTop + 197f, customSelectionEnd, guiTop + 197f, 2, 10, c);
		}
	}

	private void dot(double x, double y) {
		Utils.bindTexture(texture);
		Utils.color(1, 1, 1, 1);
		Utils.drawTexturedRect((float) x - 2.5f, (float) y - 2.5f, 5f, 5f, 0f, 5 / 512f, 247 / 512f, 252 / 512f, 0);
	}

	private double getX(Instant time) {
		return map(time.getEpochSecond(), firstTime.getEpochSecond(), lastTime.getEpochSecond(), guiLeft + 17.0, guiLeft + 315.0);
	}

	private double getY(double price) {
		return map(price, highestPrice + 1, lowestPrice - 1, guiTop + 45.0, guiTop + 188.0);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int mouseX = (int) event.x();
		int mouseY = (int) event.y();
		if (mouseY >= guiTop + 17 && mouseY <= guiTop + 35 && mouseX >= guiLeft + 244 && mouseX <= guiLeft + 316) {
			selectMode((mouseX - guiLeft - 245) / 18);
			Utils.playPressSound();
		} else if (mouseY >= guiTop + 35 && mouseY <= guiTop + 198 && mouseX >= guiLeft + 17 && mouseX <= guiLeft + 315) {
			customSelecting = true;
			customSelectionStart = mouseX;
			customSelectionEnd = mouseX;
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		int mouseX = (int) event.x();
		if (customSelecting) {
			customSelecting = false;
			customSelectionEnd = mouseX < guiLeft + 17 ? guiLeft + 17 : Math.min(mouseX, guiLeft + 315);
			if (customSelectionStart > customSelectionEnd) {
				int temp = customSelectionStart;
				customSelectionStart = customSelectionEnd;
				customSelectionEnd = temp;
			}
			if (customSelectionStart - customSelectionEnd == 0) return true;
			selectMode(4);
		}
		return true;
	}

	private void processData(Map<Instant, PriceObject> raw) {
		var config = NotEnoughUpdates.INSTANCE.config.ahGraph;
		processedData = true;
		Instant now = Instant.now();
		Instant startTime;
		switch (mode) {
			case 0: startTime = now.minus(Duration.ofHours(1)); break;
			case 1: startTime = now.minus(Duration.ofDays(1)); break;
			case 2: startTime = now.minus(Duration.ofDays(7)); break;
			case 3: startTime = dataProvider instanceof ServerGraphDataProvider ? now.minus(Duration.ofDays(30)) : null; break;
			case 4:
				startTime = Instant.ofEpochSecond((long) map(customSelectionStart, guiLeft + 17.0, guiLeft + 315.0,
					firstTime.getEpochSecond(), lastTime.getEpochSecond()));
				break;
			default: throw new IllegalStateException(mode + " is not a valid mode!");
		}
		Instant endTime = mode == 4
			? Instant.ofEpochSecond((long) map(customSelectionEnd, guiLeft + 17.0, guiLeft + 315.0,
			firstTime.getEpochSecond(), lastTime.getEpochSecond()))
			: null;

		TreeMap<Instant, PriceObject> cutData = new TreeMap<>();
		for (var e : raw.entrySet()) {
			if ((startTime == null || e.getKey().compareTo(startTime) >= 0) && (endTime == null || e.getKey().compareTo(endTime) <= 0)) {
				cutData.put(e.getKey(), e.getValue());
			}
		}
		if (cutData.isEmpty()) return;

		int zones = config.graphZones;
		Instant first = cutData.firstKey();
		Instant last = cutData.lastKey();
		TreeMap<Instant, PriceObject> trimmed = new TreeMap<>();
		for (int i = 0; i <= zones; i++) {
			Instant zoneStart = Instant.ofEpochSecond((long) map(i, 0.0, zones, first.getEpochSecond(), last.getEpochSecond()));
			Instant zoneEnd = Instant.ofEpochSecond((long) map(i + 1.0, 0.0, zones, first.getEpochSecond(), last.getEpochSecond()));
			var inZone = cutData.subMap(zoneStart, true, zoneEnd, false);
			if (inZone.isEmpty()) continue;
			long timeSum = 0;
			double buySum = 0;
			double sellSum = 0;
			int sellCount = 0;
			for (var e : inZone.entrySet()) {
				timeSum += e.getKey().getEpochSecond();
				buySum += e.getValue().buyPrice;
				if (e.getValue().sellPrice != null) {
					sellSum += e.getValue().sellPrice;
					sellCount++;
				}
			}
			Instant averageTime = Instant.ofEpochSecond(timeSum / inZone.size());
			double avgBuy = round1(buySum / inZone.size());
			Double avgSell = sellCount == 0 ? null : round1(sellSum / sellCount);
			trimmed.put(averageTime, new PriceObject(avgBuy, avgSell));
		}
		data = trimmed;
		if (data.isEmpty()) return;

		firstTime = data.firstKey();
		lastTime = data.lastKey();
		lowestPrice = Double.MAX_VALUE;
		highestPrice = -Double.MAX_VALUE;
		for (var v : data.values()) {
			double lo = v.sellPrice != null ? Math.min(v.buyPrice, v.sellPrice) : v.buyPrice;
			double hi = v.sellPrice != null ? Math.max(v.buyPrice, v.sellPrice) : v.buyPrice;
			lowestPrice = Math.min(lowestPrice, lo);
			highestPrice = Math.max(highestPrice, hi);
		}

		buyPoints.clear();
		sellPoints.clear();
		buyMovingAverage.clear();
		sellMovingAverage.clear();
		buyMovingAveragePoints.clear();
		sellMovingAveragePoints.clear();
		double movingAveragePeriod = (lastTime.getEpochSecond() - firstTime.getEpochSecond()) * config.movingAveragePercent;
		Double prevBuyY = null, prevSellY = null, prevBuyAverageY = null, prevSellAverageY = null;
		for (var point : data.entrySet()) {
			double x = getX(point.getKey());
			double buyY = getY(point.getValue().buyPrice);
			if (prevBuyY != null) buyPoints.put(x, new double[]{prevBuyY, buyY});
			prevBuyY = buyY;
			if (point.getValue().sellPrice != null) {
				double sellY = getY(point.getValue().sellPrice);
				if (prevSellY != null) sellPoints.put(x, new double[]{prevSellY, sellY});
				prevSellY = sellY;
			}
			if (!config.movingAverages) continue;
			Instant from = point.getKey().minusSeconds((long) movingAveragePeriod);
			var period = new TreeMap<>(raw).subMap(from, true, point.getKey(), true);
			if (period.isEmpty()) continue;
			double buySum = 0;
			for (var v : period.values()) buySum += v.buyPrice;
			double buyAverage = buySum / period.size();
			buyMovingAverage.put(x, round1(buyAverage));
			double buyAverageY = getY(Math.min(Math.max(buyAverage, lowestPrice), highestPrice));
			if (prevBuyAverageY != null) buyMovingAveragePoints.put(x, new double[]{prevBuyAverageY, buyAverageY});
			prevBuyAverageY = buyAverageY;
			double sellSum = 0;
			int sellCount = 0;
			for (var v : period.values()) {
				if (v.sellPrice != null) {
					sellSum += v.sellPrice;
					sellCount++;
				}
			}
			if (sellCount == 0) continue;
			double sellAverage = sellSum / sellCount;
			sellMovingAverage.put(x, round1(sellAverage));
			double sellAverageY = getY(Math.min(Math.max(sellAverage, lowestPrice), highestPrice));
			if (prevSellAverageY != null) sellMovingAveragePoints.put(x, new double[]{prevSellAverageY, sellAverageY});
			prevSellAverageY = sellAverageY;
		}
		hasSellData = !sellPoints.isEmpty();
	}

	private static double round1(double v) {
		return Math.round(v * 10.0) / 10.0;
	}

	private void selectMode(int mode) {
		this.mode = mode;
		data = new TreeMap<>();
		processedData = false;
	}

	private void drawGradient(int color) {
		Utils.drawGradientRect(guiLeft + 17, guiTop + 35, guiLeft + 315, guiTop + 198, changeAlpha(color, 120), changeAlpha(color, 10));
	}

	/** Masque la zone au-dessus de la courbe avec la couleur de fond (un texel du fond) pour ne laisser que le degrade en dessous. */
	private void drawCoveringQuad(double x, double y, double prevX, double prevY) {
		Utils.bindTexture(texture);
		Utils.color(1, 1, 1, 1);
		float top = guiTop + 35f;
		int from = (int) Math.ceil(prevX);
		int to = (int) Math.floor(x);
		if (to < from) {
			to = from;
		}
		for (int cx = from; cx <= to; cx++) {
			double t = x == prevX ? 1 : (cx - prevX) / (x - prevX);
			double lineY = prevY + (y - prevY) * Math.max(0, Math.min(1, t));
			float h = (float) (lineY - top);
			if (h <= 0) continue;
			Utils.drawTexturedRect(cx, top, 1, h, 18 / 512f, 19 / 512f, 36 / 512f, 37 / 512f, 0);
		}
	}

	private void drawLine(double x, double prevX, double[] buyLine, double[] sellLine, int buyColor, int sellColor) {
		if (buyLine != null) {
			Utils.drawLine((float) prevX, (float) buyLine[0] + 0.5f, (float) x, (float) buyLine[1] + 0.5f, 2, buyColor);
		}
		if (sellLine != null) {
			Utils.drawLine((float) prevX, (float) sellLine[0] + 0.5f, (float) x, (float) sellLine[1] + 0.5f, 2, sellColor);
		}
	}

	private String formatPrice(long price) {
		DecimalFormat df = new DecimalFormat("#.00");
		if (price >= 1000000000) return df.format(price / 1000000000f) + "B";
		if (price >= 1000000) return df.format(price / 1000000f) + "M";
		if (price >= 1000) return df.format(price / 1000f) + "K";
		return String.valueOf(price);
	}

	private static int changeAlpha(int origColor, int alpha) {
		return (alpha << 24) | (origColor & 0x00ffffff);
	}

	private static double map(double x, double inMin, double inMax, double outMin, double outMax) {
		return (x - inMin) * (outMax - outMin) / (inMax - inMin) + outMin;
	}
}
