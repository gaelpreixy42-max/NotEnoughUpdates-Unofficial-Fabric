// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sbbs.SBBS;
import dev.sbbs.compat.Mc;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Tells you in chat, once per launch, when a newer version has been released.
 *
 * <p>Asks GitHub for the latest release of {@link #REPOSITORY} and nothing else: the
 * request carries no information about you beyond the address any request does. The
 * message has a button that opens the release page, where the jar for each game version
 * is attached. Does nothing while no repository is set.
 */
public final class UpdateChecker {

	/** {@code owner/repository} on GitHub; empty until the mod is published there. */
	private static final String REPOSITORY = "gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric";

	private static final long DELAY_MILLIS = 8000;

	private static boolean started;
	private static long startAt;
	private static volatile String latest;
	private static volatile URI page;
	private static boolean shown;

	private UpdateChecker() {
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		if (shown || REPOSITORY.isBlank() || client.player == null) return;
		if (!ConfigManager.get().alerts.updateNotice) return;

		long now = System.currentTimeMillis();
		if (!started) {
			// Left to the world to settle, so the line is not lost among the join messages.
			if (startAt == 0) startAt = now;
			if (now - startAt < DELAY_MILLIS) return;
			started = true;
			Thread thread = new Thread(UpdateChecker::fetch, "sbbs-update-check");
			thread.setDaemon(true);
			thread.start();
			return;
		}

		String found = latest;
		URI link = page;
		if (found == null || link == null) return;
		shown = true;
		Mc.chat(Chat.prefix()
			.append(Component.literal("Update available: ").withStyle(ChatFormatting.YELLOW))
			.append(Component.literal(found).withStyle(ChatFormatting.WHITE))
			.append(Component.literal(" (you have " + current() + ") ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal("[Click to download]").withStyle(style -> style
				.withColor(ChatFormatting.GREEN)
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.OpenUrl(link))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(link.toString()))))));
	}

	private static void fetch() {
		try {
			HttpRequest request = HttpRequest.newBuilder(
					URI.create("https://api.github.com/repos/" + REPOSITORY + "/releases/latest"))
				.timeout(Duration.ofSeconds(15))
				.header("User-Agent", SBBS.MOD_ID)
				.header("Accept", "application/vnd.github+json")
				.GET().build();
			HttpResponse<String> response = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(10))
				.followRedirects(HttpClient.Redirect.NORMAL)
				.build().send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() != 200) return;

			JsonObject release = JsonParser.parseString(response.body()).getAsJsonObject();
			String tag = release.get("tag_name").getAsString();
			URI url = URI.create(release.get("html_url").getAsString());
			// Only ever sent to GitHub's own pages, whatever the response says.
			if (!"github.com".equals(url.getHost()) || !"https".equals(url.getScheme())) return;
			if (compare(tag, current()) > 0) {
				page = url;
				latest = clean(tag);
			}
		} catch (Exception failed) {
			// An update check is not worth a message when it cannot be made.
			SBBS.LOGGER.debug("Update check failed: {}", failed.toString());
		}
	}

	/** The installed version without the game version after the {@code +}. */
	private static String current() {
		return clean(FabricLoader.getInstance().getModContainer("neuunofficial")
			.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("0"));
	}

	private static String clean(String version) {
		String text = version.trim();
		if (text.startsWith("v") || text.startsWith("V")) text = text.substring(1);
		int plus = text.indexOf('+');
		return plus < 0 ? text : text.substring(0, plus);
	}

	/** Positive when {@code a} is the newer of two dotted version numbers. */
	static int compare(String a, String b) {
		String[] left = clean(a).split("[.-]");
		String[] right = clean(b).split("[.-]");
		for (int i = 0; i < Math.max(left.length, right.length); i++) {
			int x = i < left.length ? number(left[i]) : 0;
			int y = i < right.length ? number(right[i]) : 0;
			if (x != y) return Integer.compare(x, y);
		}
		return 0;
	}

	private static int number(String part) {
		try {
			return Integer.parseInt(part);
		} catch (NumberFormatException notNumeric) {
			return 0;
		}
	}
}
