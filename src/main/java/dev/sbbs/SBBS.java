// SPDX-License-Identifier: MIT
// Copyright (c) 2026 MrCloudy2 (Critter Mod) and GaelPreixy (SkyBlock Better Safari).
// Part of SkyBlock Better Safari, included in NotEnoughUpdates-Unofficial-Fabric. See licenses/MIT-CritterMod-SBBS.txt.

package dev.sbbs;

import dev.sbbs.client.BallDiagnostic;
import dev.sbbs.client.BazaarPrices;
import dev.sbbs.client.BeeSpots;
import dev.sbbs.client.ChatClient;
import dev.sbbs.client.ChatQueue;
import dev.sbbs.client.MenuButtons;
import dev.sbbs.client.SbbsCommand;
import dev.sbbs.client.ProgressHud;
import dev.sbbs.client.ArmorCosmetic;
import dev.sbbs.client.ArmorShare;
import dev.sbbs.client.ObjectiveHud;
import dev.sbbs.client.OnlineCount;
import dev.sbbs.client.nav.Objectives;
import dev.sbbs.client.ModUsers;
import dev.sbbs.client.UpdateChecker;
import dev.sbbs.client.PlayerCountWarning;
import dev.sbbs.client.ProfitHud;
import dev.sbbs.client.ProfitTracker;
import dev.sbbs.client.ConfigManager;
import dev.sbbs.client.CritterEntities;
import dev.sbbs.client.CritterSpotter;
import dev.sbbs.client.DarknessFilter;
import dev.sbbs.client.FloorDrops;
import dev.sbbs.client.HideonwallSpots;
import dev.sbbs.client.HotspotWatch;
import dev.sbbs.client.Keys;
import dev.sbbs.client.BirdfeederWatch;
import dev.sbbs.client.ChatPopup;
import dev.sbbs.client.MissingHud;
import dev.sbbs.client.PartyBoard;
import dev.sbbs.client.PartyRoster;
import dev.sbbs.client.MoundSpotter;
import dev.sbbs.client.MoundTracker;
import dev.sbbs.client.PartyFinder;
import dev.sbbs.client.RecatchSpots;
import dev.sbbs.client.SafariLocation;
import dev.sbbs.client.FullScreenAlert;
import dev.sbbs.client.SparklingWatch;
import dev.sbbs.client.TradeHud;
import dev.sbbs.client.TraderWatch;
import dev.sbbs.client.WallTracker;
import dev.sbbs.client.WaypointRenderer;
import dev.sbbs.client.EncounterAlerts;
import dev.sbbs.client.nav.HideyhoSeeker;
import dev.sbbs.client.nav.MobTracker;
import dev.sbbs.client.nav.Navigator;
import dev.sbbs.parse.ChatParser;
import dev.sbbs.session.RunHistory;
import dev.sbbs.session.SessionManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * SkyBlock Better Safari: a client-side companion for Hypixel SkyBlock's Critter Safari,
 * based on Critter Mod by MrCloudy2.
 */
public class SBBS implements ClientModInitializer {

	private static boolean critterNoticeShown;

	public static final String MOD_ID = "sbbs";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Une seule initialisation par lancement : si le SBBS autonome est aussi installe, le second appel est ignore. */
	private static boolean started;

	@Override
	public void onInitializeClient() {
		if (started) {
			LOGGER.warn("SBBS est deja actif (integre a NEU Unofficial) : la copie autonome est desactivee. Tu peux retirer sbbs-*.jar du dossier mods.");
			return;
		}
		started = true;
		// Hypixel sends catch messages as system chat, which is what GAME covers.
		// This fires upstream of chat-compacting mods, so the duplicate counters
		// they append never reach the parser.
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			// Hypixel sends banners such as the "entered Critter Safari!" notice as a
			// single multi-line component, so each line has to be handled separately
			// or the interesting one never matches on its own.
			for (String part : message.getString().split("\\r?\\n|\\\\n")) {
				String line = ChatParser.clean(part);
				if (line.isEmpty()) continue;

				// Before the filter below: it listens to what players say.
				PartyFinder.onChatMessage(line);

				// Anything a player can type, a player can quote. Only the shared-trade
				// reader wants what people say — it is looking for this mod's own
				// announcement — so everything else sees the game's messages alone.
				ModUsers.onChatMessage(line);
				if (ChatParser.playerSaid(line)) {
					TraderWatch.onChatMessage(line);
					continue;
				}

				PartyRoster.onLine(line);
				PartyBoard.onChatLine(line);
				SafariLocation.onChatMessage(line);
				HideyhoSeeker.onChatMessage(line);
				SessionManager.onChatMessage(line);
				ProfitTracker.onChatMessage(line);
				EncounterAlerts.onChatMessage(line);
				TraderWatch.onChatMessage(line);
				MoundTracker.onChatMessage(line);
				RecatchSpots.onChatMessage(line);
				BirdfeederWatch.onChatMessage(line);
				HotspotWatch.onChatMessage(line);
				HideonwallSpots.onChatMessage(line);
			}
		});

		ClientTickEvents.START_CLIENT_TICK.register(client -> ArmorCosmetic.release());

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// First, and only here: everything below asks it where the player is.
			SafariLocation.tick();
			// One sweep of the world's critters, for everything below that wants them.
			CritterEntities.tick();
			SessionManager.tick();
			CritterSpotter.tick();
			MoundSpotter.tick();
			// Every tick, not on an interval: a capsule crosses a perch inside one.
			HideonwallSpots.tick();
			BeeSpots.tick();
			BallDiagnostic.tick();
			WallTracker.tick();
			BirdfeederWatch.tick();
			SparklingWatch.tick();
			FloorDrops.tick();
			RecatchSpots.tick();
			DarknessFilter.tick();
			TraderWatch.tick();
			// Off-thread, at most every two minutes, and only where a price is shown.
			BazaarPrices.tick();
			ProfitTracker.tick();
			PlayerCountWarning.tick();
			ModUsers.tick();
			// Verification de mise a jour desactivee : SBBS est integre a NEU Unofficial.
			OnlineCount.tick();
			ChatClient.tick();
			ArmorCosmetic.tick();
			ArmorShare.tick();
			ChatQueue.tick();
			HideyhoSeeker.tick();
			Navigator.tick();
			Objectives.tick();
			MobTracker.tick();
			WaypointRenderer.tick();
			Keys.tick();
		});

		// Nothing else writes the settings file on the way out, and the game can be quit
		// straight from the settings screen.
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			ConfigManager.save();
			ProfitTracker.stop();
			Objectives.save();
			OnlineCount.stop();
			ChatClient.stop();
		});

		// Hypixel never says you have left the Safari, but moving island reconnects, so
		// this is the one moment the chat-driven flag is known to be stale.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			SafariLocation.onWorldChange();
			SessionManager.onWorldChange();
			HideyhoSeeker.reset();
			Navigator.stop();
			MobTracker.reset();
			Objectives.reset();
			PlayerCountWarning.reset();
			ModUsers.reset();
			ArmorCosmetic.onWorldChange();
			if (!critterNoticeShown && FabricLoader.getInstance().isModLoaded("crittermod")) {
				critterNoticeShown = true;
				dev.sbbs.client.Chat.say("Critter Mod is installed too. SBBS has taken over and switched it off; you can remove Critter Mod.");
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			SafariLocation.onWorldChange();
			SessionManager.onWorldChange();
			HideyhoSeeker.reset();
			Navigator.stop();
			MobTracker.reset();
			Objectives.reset();
			PlayerCountWarning.reset();
			ModUsers.reset();
			ArmorCosmetic.onWorldChange();
		});

		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			// Only arms the spot; the bee that follows is what actually retires it.
			BeeSpots.onAttack(pos);
			// A drop being picked up would clear itself a few seconds later anyway;
			// dropping it on the interaction just makes the mark go when you expect.
			FloorDrops.onInteract(pos);
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			FloorDrops.onInteract(hit.getBlockPos());
			return InteractionResult.PASS;
		});

		ClientCommandRegistrationCallback.EVENT.register(
			(dispatcher, registryAccess) -> SbbsCommand.register(dispatcher));

		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "safari_progress"),
			new ProgressHud());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "chat_popup"),
			new ChatPopup());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "safari_missing"),
			new MissingHud());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "hunter_trades"),
			new TradeHud());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "session_profit"),
			new ProfitHud());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "objective"),
			new ObjectiveHud());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "encounter_alerts"),
			new EncounterAlerts());
		HudElementRegistry.attachElementBefore(
			VanillaHudElements.CHAT,
			Identifier.fromNamespaceAndPath(MOD_ID, "full_screen_alert"),
			new FullScreenAlert());

		WaypointRenderer.register();
		MenuButtons.register();
		Navigator.register();
		MobTracker.register();
		Objectives.register();
		Keys.register();

		// Past runs live next to the settings, as plain JSON, so they survive updates
		// and can be read or thrown away by hand.
		Path configDir = FabricLoader.getInstance().getConfigDir();
		Path runs = configDir.resolve("sbbs-runs.json");
		adoptCritterModRuns(configDir.resolve("crittermod-runs.json"), runs);
		RunHistory.load(runs);
		ProfitTracker.load(configDir.resolve("sbbs-profit.json"));
		Objectives.load(configDir.resolve("sbbs-spots.json"));

		LOGGER.info("Critter Safari tracker ready");
	}

	/** On the first launch, carries over the run history Critter Mod left behind. */
	private static void adoptCritterModRuns(Path old, Path ours) {
		if (Files.exists(ours) || !Files.isRegularFile(old)) return;
		try {
			Files.copy(old, ours);
			LOGGER.info("Imported the Critter Mod run history");
		} catch (IOException failed) {
			LOGGER.warn("Could not import the Critter Mod run history", failed);
		}
	}
}
