/*
 * Copyright (C) 2022-2026 NotEnoughUpdates contributors and NotEnoughUpdates-Unofficial-Fabric contributors
 *
 * This file is part of NotEnoughUpdates-Unofficial-Fabric, an unofficial and modified port of NotEnoughUpdates
 * to Minecraft 26.x on Fabric. It is not affiliated with Moulberry or the NotEnoughUpdates team.
 *
 * NotEnoughUpdates-Unofficial-Fabric is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates-Unofficial-Fabric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates-Unofficial-Fabric. If not, see <https://www.gnu.org/licenses/>.
 */

package org.neu.unofficial;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import org.neu.unofficial.gui.NeuItemScreen;
import org.neu.unofficial.repo.NeuRepo;
import org.neu.unofficial.util.NeuItemStacks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NeuUnofficialClient implements ClientModInitializer {
	public static final String MOD_ID = "neuunofficial";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static KeyMapping openKey;
	private static int sbTick = 0;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = io.github.moulberry.notenoughupdates.compat.KeyBinding.CATEGORY;
		openKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.neuunofficial.open", com.mojang.blaze3d.platform.InputConstants.KEY_N, category));

		// Toute la configuration (options, affichages, positions, stockage...) est ecrite a la fermeture du jeu.
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(c ->
			NotEnoughUpdates.INSTANCE.saveConfig());

		// La config doit etre chargee avant la creation des overlays.
		NotEnoughUpdates.INSTANCE.init();
		io.github.moulberry.notenoughupdates.util.hypixelapi.HypixelItemAPI.INSTANCE.loadItemData();
		io.github.moulberry.notenoughupdates.overlays.OverlayManager.init();
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard())
				io.github.moulberry.notenoughupdates.overlays.EquipmentOverlay.INSTANCE.onUseItem(player.getItemInHand(hand));
			return net.minecraft.world.InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementBefore(
			net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CHAT,
			net.minecraft.resources.Identifier.fromNamespaceAndPath("neuunofficial", "text_overlays"),
			(graphics, tickCounter) -> {
				if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;
				var utils = io.github.moulberry.notenoughupdates.util.Utils.class;
				io.github.moulberry.notenoughupdates.util.Utils.beginFrame(graphics);
				io.github.moulberry.notenoughupdates.util.Utils.pushGuiScale(io.github.moulberry.notenoughupdates.util.Utils.hudScale());
				for (var overlay : io.github.moulberry.notenoughupdates.overlays.OverlayManager.textOverlays) {
					final Class<?> c = overlay.getClass();
					if (io.github.moulberry.notenoughupdates.overlays.OverlayManager.dontRenderOverlay.stream().anyMatch(d -> d != null && d.isAssignableFrom(c))) continue;
					overlay.render();
				}
				io.github.moulberry.notenoughupdates.overlays.FuelBar.INSTANCE.render();
				io.github.moulberry.notenoughupdates.util.Utils.pushGuiScale(0);
				io.github.moulberry.notenoughupdates.util.Utils.beginFrame(graphics);
				io.github.moulberry.notenoughupdates.miscgui.InventoryStorageSelector.getInstance().render();
				io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance().renderHud();
				io.github.moulberry.notenoughupdates.dungeons.DungeonWin.render(net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
				io.github.moulberry.notenoughupdates.miscfeatures.MiningStuff.renderHud(graphics);
				io.github.moulberry.notenoughupdates.util.TitleUtil.getInstance().render(graphics);
				io.github.moulberry.notenoughupdates.miscfeatures.CustomItemEffects.INSTANCE.renderHud(graphics);
				io.github.moulberry.notenoughupdates.overlays.OverlayManager.dontRenderOverlay = new java.util.ArrayList<>();
			});

		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) io.github.moulberry.notenoughupdates.util.XPInformation.getInstance().onActionBar(org.neu.unofficial.util.LegacyText.toLegacy(message));
			if (overlay) io.github.moulberry.notenoughupdates.miscfeatures.CrystalMetalDetectorSolver.process(message.getString());
			io.github.moulberry.notenoughupdates.miscgui.customtodos.CustomTodoHud.onMessage(message.getString(), overlay);
			if (!overlay) io.github.moulberry.notenoughupdates.miscfeatures.FairySouls.getInstance().onChat(message.getString());
			if (!overlay) io.github.moulberry.notenoughupdates.miscfeatures.MiningStuff.onChat(message.getString());
			if (!overlay) io.github.moulberry.notenoughupdates.miscfeatures.CrystalMetalDetectorSolver.onChat(message.getString());
			if (!overlay && message.getString().equals("ENDER NODE! You found Endermite Nest!")) io.github.moulberry.notenoughupdates.miscfeatures.EnderNodes.displayEndermiteNotif();
			if (!overlay) NotEnoughUpdates.INSTANCE.navigation.onChatMessage(message.getString());
			if (!overlay) io.github.moulberry.notenoughupdates.listener.ChatListener.onChatMessage(org.neu.unofficial.util.LegacyText.toLegacy(message));
			if (!overlay) io.github.moulberry.notenoughupdates.overlays.EquipmentOverlay.INSTANCE.onChat(message.getString());
			if (!overlay) io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionData.onChat(message.getString());
		});

		io.github.moulberry.notenoughupdates.miscfeatures.ItemCooldowns.init();
		io.github.moulberry.notenoughupdates.miscgui.InventoryStorageSelector.init();

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			NotEnoughUpdates.INSTANCE.autoSaveTick();
			if (mc.player != null) io.github.moulberry.notenoughupdates.miscfeatures.CookieWarning.tick();
			if (mc.player != null) io.github.moulberry.notenoughupdates.miscfeatures.ItemCooldowns.tick();
			io.github.moulberry.notenoughupdates.dungeons.DungeonWin.tick();
			if (mc.player != null && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) io.github.moulberry.notenoughupdates.miscfeatures.FairySouls.getInstance().tick();
			io.github.moulberry.notenoughupdates.miscfeatures.FishingHelper.getInstance().tick();
			io.github.moulberry.notenoughupdates.miscfeatures.EnchantingSolvers.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.PowerStoneStatsDisplay.tick();
			io.github.moulberry.notenoughupdates.miscgui.minionhelper.MinionData.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.MiningStuff.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.CrystalMetalDetectorSolver.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.CrystalOverlay.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.WorldHighlighters.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.OldSkyBlockMenu.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.HotmDesires.tick();
			io.github.moulberry.notenoughupdates.miscfeatures.CrystalWishingCompassSolver.getInstance().tick();
			NotEnoughUpdates.INSTANCE.navigation.tick();
			if (mc.player != null && mc.level != null) io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.getInstance().tick();
			if (mc.player != null && io.github.moulberry.notenoughupdates.overlays.OverlayManager.petInfoOverlay != null && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard())
				io.github.moulberry.notenoughupdates.overlays.OverlayManager.petInfoOverlay.onTick();
			if (mc.player != null && io.github.moulberry.notenoughupdates.overlays.OverlayManager.timersOverlay != null && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard())
				io.github.moulberry.notenoughupdates.overlays.OverlayManager.timersOverlay.onMatriarchTick();
			if (mc.player != null && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
				io.github.moulberry.notenoughupdates.overlays.FuelBar.INSTANCE.onTick();
				io.github.moulberry.notenoughupdates.miscfeatures.DwarvenMinesWaypoints.INSTANCE.onTick();
				io.github.moulberry.notenoughupdates.util.kotlin.Coroutines.INSTANCE.onTick();
				io.github.moulberry.notenoughupdates.miscgui.customtodos.CustomTodoHud.onTick();
				io.github.moulberry.notenoughupdates.overlays.EquipmentOverlay.INSTANCE.tick();
			}
			if (mc.player != null && NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) {
				for (var overlay : io.github.moulberry.notenoughupdates.overlays.OverlayManager.textOverlays) overlay.tick();
			}
			if (mc.player != null) NotEnoughUpdates.INSTANCE.manager.auctionManager.tick();
			if (mc.player != null) io.github.moulberry.notenoughupdates.miscfeatures.StorageManager.getInstance().tick();
			if (mc.player != null) {
				if (++sbTick % 20 == 0) NotEnoughUpdates.INSTANCE.updateSkyblockScoreboard();
				io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().tick();
			}
			while (openKey.consumeClick()) {
				if (mc.gui.screen() == null) mc.setScreenAndShow(new NeuItemScreen());
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			for (String n : new String[]{"pv", "neuprofile", "profileviewer"}) {
				dispatcher.register(ClientCommands.literal(n)
					.executes(c -> { io.github.moulberry.notenoughupdates.profileviewer.ProfileViewerCommand.open(""); return 1; })
					.then(ClientCommands.argument("player", com.mojang.brigadier.arguments.StringArgumentType.word())
						.executes(c -> { io.github.moulberry.notenoughupdates.profileviewer.ProfileViewerCommand.open(
							com.mojang.brigadier.arguments.StringArgumentType.getString(c, "player")); return 1; })));
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			for (String n : new String[]{"neucalc", "neucalculator"}) {
				dispatcher.register(ClientCommands.literal(n)
					.executes(c -> {
						io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("\u00a75It's a calculator.\n\u00a7eFor Example \u00a7b/neucalc 3m*7k\u00a7e.\n\u00a7eYou can also use suffixes (k, m, b, t, s)\u00a7e.\n\u00a7eThe \"s\" suffix acts as 64.\n\u00a7eTurn on Sign Calculator in /neu misc to also support this in sign popups and the neu search bar.");
						return 1;
					})
					.then(ClientCommands.argument("calculation", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
						.executes(c -> {
							io.github.moulberry.notenoughupdates.listener.ChatListener.calculate(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "calculation"));
							return 1;
						})));
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
			dispatcher.register(ClientCommands.literal("neucalendar").executes(c -> {
				io.github.moulberry.notenoughupdates.miscgui.CalendarOverlay.openCalendar();
				return 1;
			})));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			var neu = NotEnoughUpdates.INSTANCE;
			String[][] searchCmds = {{"bzs", "bz"}, {"ahs", "ahs"}, {"recipe", "recipe"}};
			for (String[] cmd : searchCmds) {
				dispatcher.register(ClientCommands.literal(cmd[0])
					.executes(c -> {
						io.github.moulberry.notenoughupdates.overlays.SearchOverlayScreen overlay = cmd[0].equals("bzs")
							? new io.github.moulberry.notenoughupdates.overlays.BazaarSearchOverlay()
							: cmd[0].equals("ahs")
							? new io.github.moulberry.notenoughupdates.overlays.AuctionSearchOverlay()
							: new io.github.moulberry.notenoughupdates.overlays.RecipeSearchOverlay();
						neu.openGui(new org.neu.unofficial.gui.SearchHostScreen(overlay));
						return 1;
					})
					.then(ClientCommands.argument("search", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
						.executes(c -> {
							neu.sendToServer(cmd[1] + " " + com.mojang.brigadier.arguments.StringArgumentType.getString(c, "search"));
							return 1;
						})));
			}
			dispatcher.register(ClientCommands.literal("ah")
				.executes(c -> {
					neu.sendToServer("ah");
					return 1;
				})
				.then(ClientCommands.argument("search", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
					.executes(c -> {
						String search = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "search");
						if (neu.config.ahTweaks.convertSearchCommand && search.split(" ").length > 1) neu.sendToServer("ahs " + search);
						else neu.sendToServer("ah " + search);
						return 1;
					})));
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
			dispatcher.register(ClientCommands.literal("neuec").executes(c -> {
				io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.openGui(
					new io.github.moulberry.notenoughupdates.miscgui.GuiEnchantColour());
				return 1;
			})));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			for (String name : new String[]{"neucustomize", "neurename"}) {
				dispatcher.register(ClientCommands.literal(name).executes(c -> {
					var mc = net.minecraft.client.Minecraft.getInstance();
					var held = mc.player == null ? null : mc.player.getMainHandItem();
					if (held == null || held.isEmpty()) {
						mc.player.sendSystemMessage(io.github.moulberry.notenoughupdates.util.Utils.legacy("\u00a7cYou can't customize your hand..."));
						return 1;
					}
					String uuid = io.github.moulberry.notenoughupdates.NEUManager.getUUIDForItem(held);
					if (uuid == null) {
						mc.player.sendSystemMessage(io.github.moulberry.notenoughupdates.util.Utils.legacy("\u00a7cThis item does not have an UUID, so it cannot be customized."));
						return 1;
					}
					io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.openGui(
						new io.github.moulberry.notenoughupdates.miscgui.itemcustomization.GuiItemCustomize(held, uuid));
					return 1;
				}));
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			for (String name : new String[]{"neutodos", "neucustomtodos"}) {
				dispatcher.register(ClientCommands.literal(name).executes(c -> {
					io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.openGui(
						new io.github.moulberry.notenoughupdates.miscgui.customtodos.CustomTodoScreen());
					return 1;
				}));
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			dispatcher.register(ClientCommands.literal("neuoverlay").executes(c -> {
				io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.openGui(new io.github.moulberry.notenoughupdates.miscgui.NEUOverlayPlacements());
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("neugui").executes(c -> {
				io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.openGui(io.github.moulberry.notenoughupdates.options.NEUConfig.editOverlayForCommand());
				return 1;
			}));
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			var fs = io.github.moulberry.notenoughupdates.miscfeatures.FairySouls.getInstance();
			for (String name : new String[]{"neusouls", "fairysouls"}) {
				var root = ClientCommands.literal(name);
				for (String on : new String[]{"enable", "on"}) {
					root.then(ClientCommands.literal(on).executes(c -> {
						if (!fs.isTrackSouls()) {
							io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("\u00a7cFairy soul tracking is off, enable it using /neu before using this command");
							return 1;
						}
						io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("\u00a75Enabled fairy soul waypoints");
						fs.setShowFairySouls(true);
						return 1;
					}));
				}
				for (String off : new String[]{"disable", "off"}) {
					root.then(ClientCommands.literal(off).executes(c -> {
						fs.setShowFairySouls(false);
						io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("\u00a75Disabled fairy soul waypoints");
						return 1;
					}));
				}
				for (String clear : new String[]{"clear", "markfound"}) {
					root.then(ClientCommands.literal(clear).executes(c -> {
						fs.markAllAsFound();
						return 1;
					}));
				}
				for (String unclear : new String[]{"unclear", "marknotfound"}) {
					root.then(ClientCommands.literal(unclear).executes(c -> {
						fs.markAllAsMissing();
						return 1;
					}));
				}
				dispatcher.register(root);
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			dispatcher.register(ClientCommands.literal("dh").executes(c -> {
				net.minecraft.client.Minecraft.getInstance().player.connection.sendCommand("warp dungeon_hub");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("dn").executes(c -> {
				net.minecraft.client.Minecraft.getInstance().player.connection.sendCommand("warp dungeon_hub");
				io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("Warping to...");
				io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("Deez nuts lmao");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("neuresetslotlocking").executes(c -> {
				io.github.moulberry.notenoughupdates.miscfeatures.SlotLocking.getInstance().resetSlotLocking();
				io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("Reset NEU slot locking");
				return 1;
			}));
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
			dispatcher.register(ClientCommands.literal("neuclearwarps").executes(c -> {
				NotEnoughUpdates.INSTANCE.navigation.clearWarps();
				io.github.moulberry.notenoughupdates.util.Utils.addChatMessage("Reset all blocked warps.");
				return 1;
			})));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
			dispatcher.register(ClientCommands.literal("neubuttons").executes(c -> {
				io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.openGui(
					new io.github.moulberry.notenoughupdates.miscgui.GuiInvButtonEditor());
				return 1;
			})));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			for (String name : new String[]{"neu", "neusettings"}) {
				dispatcher.register(ClientCommands.literal(name)
					.executes(c -> { io.github.moulberry.notenoughupdates.commands.help.SettingsCommand.open(""); return 1; })
					.then(ClientCommands.argument("search", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
						.executes(c -> { io.github.moulberry.notenoughupdates.commands.help.SettingsCommand.open(
							com.mojang.brigadier.arguments.StringArgumentType.getString(c, "search")); return 1; })));
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
			dispatcher.register(ClientCommands.literal("neuu")
				.executes(c -> { openScreenLater(); return 1; })
				.then(ClientCommands.literal("reload").executes(c -> {
					NeuItemStacks.clearCache();
					NotEnoughUpdates.INSTANCE.manager.resetRepo();
					NotEnoughUpdates.INSTANCE.manager.loadItemInformation();
					c.getSource().sendFeedback(Component.literal("NEU-REPO : mise a jour en cours..."));
					return 1;
				}))));

		io.github.moulberry.notenoughupdates.miscfeatures.DwarvenMinesWaypoints.register();
		io.github.moulberry.notenoughupdates.miscfeatures.FairySouls.register();
		io.github.moulberry.notenoughupdates.miscfeatures.FishingHelper.register();
		io.github.moulberry.notenoughupdates.miscfeatures.WitherCloakChanger.register();
		io.github.moulberry.notenoughupdates.miscfeatures.MiningStuff.register();
		io.github.moulberry.notenoughupdates.miscfeatures.CrystalMetalDetectorSolver.register();
		io.github.moulberry.notenoughupdates.miscfeatures.CrystalOverlay.register();
		io.github.moulberry.notenoughupdates.miscfeatures.WorldHighlighters.register();
		io.github.moulberry.notenoughupdates.miscfeatures.DungeonBlockOverlay.register();
		io.github.moulberry.notenoughupdates.miscfeatures.CustomItemEffects.register();
		io.github.moulberry.notenoughupdates.miscfeatures.CrystalWishingCompassSolver.register();
		io.github.moulberry.notenoughupdates.miscgui.Navigation.register();
		io.github.moulberry.notenoughupdates.miscfeatures.GlaciteTunnelWaypoints.register();
		NeuTooltipEvents.register();
		NeuExtraCommands.register();
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, mc) ->
			io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().onWorldLoad());
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) ->
			{ NotEnoughUpdates.INSTANCE.saveConfig(); io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().onWorldUnload(); });
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) ->
			overlay || io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().onChatMessage(msg));
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) ->
			overlay || io.github.moulberry.notenoughupdates.listener.ChatListener.allowMessage(msg));
		net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.ALLOW_COMMAND.register(
			io.github.moulberry.notenoughupdates.miscfeatures.AntiCoopAdd::allowCommand);
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.MODIFY_GAME.register((msg, overlay) ->
			io.github.moulberry.notenoughupdates.listener.ChatListener.modifyMessage(msg, overlay));
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_CHAT.register((msg, signed, sender, params, ts) ->
			io.github.moulberry.notenoughupdates.util.SBInfo.getInstance().onChatMessage(msg));
		org.neu.unofficial.NeuOverlayEvents.register();
		LOGGER.info("NEU Unofficial (Fabric) charge");
	}

	private static void openScreenLater() {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> mc.setScreenAndShow(new NeuItemScreen()));
	}
}
