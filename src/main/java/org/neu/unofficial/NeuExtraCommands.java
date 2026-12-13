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

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.miscfeatures.NullzeeSphere;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.file.Path;
import java.util.Locale;

/** Petites commandes de NEU : aide, liens, dossiers, depot, stockage et Nullzee sphere. */
public class NeuExtraCommands {
	private static final String SITE = "https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric";

	private static final String[] HELP = {
		"\u00a75\u00a7lNotEnoughUpdates commands",
		"\u00a76/neu \u00a77- Opens the main NEU GUI.",
		"\u00a76/neusouls {on/off/clear/unclear} \u00a77- Shows waypoints to fairy souls.",
		"\u00a76/neubuttons \u00a77- Customize inventory buttons.",
		"\u00a76/neuec \u00a77- Enchant colour GUI.",
		"\u00a76/neurename \u00a77- Item customizer.",
		"\u00a76/neuoverlay \u00a77- GUI editor for quickcommands and searchbar.",
		"\u00a76/neucalendar \u00a77- Custom calendar GUI.",
		"\u00a76/neucalc \u00a77- Run calculations.",
		"\u00a76/neutodos \u00a77- Custom to-do list.",
		"\u00a76/join \u00a77- Join an instance like k1/f1/m7/kuudra inf.",
		"\u00a76/neuzeesphere {on/off/setcenter/radius} \u00a77- Draws a sphere.",
		"\u00a76/neufolder {config/mods/logs/crash} \u00a77- Opens a game folder.",
		"\u00a76/neuenablestorage {disable} \u00a77- Storage overlay on or off.",
		"\u00a76/neulinks \u00a77- Links to this port and to the original NEU.",
		"\u00a76/neufeatures \u00a77- What is ported.",
		"\u00a76/neureloadrepo \u00a77- Reloads the item repository from disk.",
		"\u00a76/neuresetrepo \u00a77- Downloads the item repository again.",
	};

	private static void say(String message) {
		Utils.addChatMessage(message);
	}

	private static void open(String url) {
		Utils.openUrl(url);
		say("\u00a76Opening " + url);
	}

	private static void folder(String name) {
		Path path = FabricLoader.getInstance().getGameDir();
		if (!name.isEmpty()) path = path.resolve(name);
		Utils.openUrl(path.toAbsolutePath().toString());
		say("Opened " + (name.isEmpty() ? "the game folder" : name));
	}

	private static void storage(boolean on) {
		var neu = NotEnoughUpdates.INSTANCE;
		neu.config.storageGUI.enableStorageGUI3 = on;
		neu.saveConfig();
		say(on ? "Enabled the NEU storage overlay. /neuenablestorage disable to turn it off."
			: "Disabled the NEU storage overlay. /neuenablestorage to turn it on again.");
	}

	private static final String[] KUUDRA = {"NORMAL", "HOT", "BURNING", "FIERY", "INFERNAL"};
	private static final String[] FLOORS = {"ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN"};

	/** Ce qui suit le debut de prefix au commencement de text (« f7 » pour « floor » donne « 7 »), sinon null. */
	private static String after(String text, String prefix) {
		String rest = null;
		for (int i = 1; i <= prefix.length(); i++) {
			if (text.startsWith(prefix.substring(0, i))) rest = text.substring(i);
		}
		return rest;
	}

	/** Position d'un numero (1, 2...) ou d'un debut de nom dans names, -1 sinon. */
	private static int level(String text, String[] names) {
		if (text.matches("\\d{1,2}")) {
			int number = Integer.parseInt(text) - 1;
			return number < names.length ? number : -1;
		}
		for (int i = 0; i < names.length; i++) {
			if (names[i].regionMatches(true, 0, text, 0, text.length())) return i;
		}
		return -1;
	}

	/** Nom d'instance de /joininstance pour k1, f7, m3..., null si inconnu. */
	private static String instance(String what) {
		String kuudra = after(what, "kuudratier");
		if (kuudra == null) kuudra = after(what, "tier");
		if (kuudra != null) {
			int l = level(kuudra, KUUDRA);
			return l < 0 ? null : "KUUDRA_" + KUUDRA[l];
		}
		String master = after(what, "master");
		String floor = master;
		if (floor == null) floor = after(what, "floor");
		if (floor == null) floor = after(what, "catacombs");
		if (floor == null) floor = after(what, "dungeons");
		if (floor == null) return null;
		int l = level(floor, FLOORS);
		if (master == null && (l < 0 || after(what, "entrance") != null)) return "CATACOMBS_ENTRANCE";
		return l < 0 ? null : (master != null ? "MASTER_" : "") + "CATACOMBS_FLOOR_" + FLOORS[l];
	}

	private static void join(String what) {
		var neu = NotEnoughUpdates.INSTANCE;
		if (!neu.isOnSkyblock()) {
			neu.sendToServer("join " + what);
			return;
		}
		String name = instance(what.replace(" ", "").toLowerCase(Locale.ROOT));
		if (name == null) {
			say("Could not find instance kind for " + what);
		} else {
			say("Running /joininstance " + name);
			neu.sendToServer("joininstance " + name);
		}
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
			dispatcher.register(ClientCommands.literal("neuhelp").executes(c -> {
				for (String line : HELP) say(line);
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("join")
	.then(ClientCommands.argument("what", StringArgumentType.greedyString()).executes(c -> {
		join(StringArgumentType.getString(c, "what"));
		return 1;
	})));
dispatcher.register(ClientCommands.literal("neulinks").executes(c -> {
				say("\u00a76This unofficial port: \u00a7b" + SITE);
				say("\u00a76Original NEU: \u00a7bhttps://github.com/NotEnoughUpdates/NotEnoughUpdates");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("neufeatures").executes(c -> {
				open(SITE + "/blob/main/FEATURES.md");
				return 1;
			}));

			var folders = ClientCommands.literal("neufolder").executes(c -> {
				folder("");
				return 1;
			});
			for (String[] name : new String[][]{{"config", "config"}, {"mods", "mods"}, {"logs", "logs"},
				{"crash", "crash-reports"}, {"minecraft", ""}}) {
				folders.then(ClientCommands.literal(name[0]).executes(c -> {
					folder(name[1]);
					return 1;
				}));
			}
			dispatcher.register(folders);

			dispatcher.register(ClientCommands.literal("neureloadrepo").executes(c -> {
				NotEnoughUpdates.INSTANCE.manager.reloadRepository();
				say("Reloading repository.");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("neureloadrepoconstants").executes(c -> {
				Constants.reload();
				say("Reloaded repository constants.");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("neuresetrepo").executes(c -> {
				NotEnoughUpdates.INSTANCE.manager.userFacingRepositoryReload().thenAccept(lines ->
					Minecraft.getInstance().execute(() -> lines.forEach(NeuExtraCommands::say)));
				return 1;
			}));

			dispatcher.register(ClientCommands.literal("neuenablestorage")
				.executes(c -> {
					storage(true);
					return 1;
				})
				.then(ClientCommands.literal("disable").executes(c -> {
					storage(false);
					return 1;
				})));

			dispatcher.register(ClientCommands.literal("neuzeesphere")
				.then(ClientCommands.literal("on").executes(c -> {
					NullzeeSphere.enabled = true;
					say("Enabled nullzee sphere");
					return 1;
				}))
				.then(ClientCommands.literal("off").executes(c -> {
					NullzeeSphere.enabled = false;
					say("Disabled nullzee sphere");
					return 1;
				}))
				.then(ClientCommands.literal("setcenter").executes(c -> {
					NullzeeSphere.center = c.getSource().getPlayer().blockPosition();
					say("Set center to " + NullzeeSphere.center.toShortString());
					return 1;
				}))
				.then(ClientCommands.argument("radius", FloatArgumentType.floatArg(0)).executes(c -> {
					NullzeeSphere.setRadius(FloatArgumentType.getFloat(c, "radius"));
					say("Set size to " + NullzeeSphere.getRadius());
					return 1;
				})));
		});
		NullzeeSphere.register();
	}
}
