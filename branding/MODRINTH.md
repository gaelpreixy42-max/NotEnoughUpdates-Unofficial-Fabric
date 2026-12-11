# NotEnoughUpdates Unofficial Fabric (NEUU)

An **unofficial, modified port** of [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates) (NEU) to
**Minecraft 26.2 and 26.3 on Fabric**, with **SkyBlock Better Safari (SBBS)** built in. It keeps the layout, menus
and settings of the original as closely as possible.

> **This is not the official NotEnoughUpdates.** It is not made, endorsed or supported by Moulberry, the NotEnoughUpdates team, Hypixel, Mojang or Microsoft.
> Please do not report problems of this port to them: use the [issue tracker](https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric/issues).
> Use it at your own risk and check the rules of the servers you play on (for Hypixel, its rules on modifications).

## Beta
Much of this port has only been tested briefly in game. Expect bugs, and please report them.

## NotEnoughUpdates features
- **Item list and search** with sorting (name, rarity, value) and category filters
- **Recipes**: crafting, forge, trades, NPC shops, mob drops (with a 3D mob and a background), usages and wiki links
- **Prices**: lowest BIN, bazaar and auction averages in tooltips (if the NEU price server is down, lowest BIN is computed from the public Hypixel auctions API)
- **Resource packs**: the item list shows models from installed SkyBlock packs, following the pack order (the official Hypixel pack is not bundled)
- **Storage overlay** (Ender Chest and backpacks, kept between sessions)
- **Inventory buttons** with an editor, **slot locking**, tooltip tweaks, item overlays
- **Profile viewer** (`/pv`) with many pages (dungeons, inventories, collections, pets, mining, museum, rift and more)
- Overlays and helpers: skills, to-dos, slayers, pets, accessory bag, museum, minions, mining, fishing, garden, dungeons, enchanting solvers, calendar, trade menu, wardrobe keybinds, price graph, AH and bazaar tweaks
- The **full NEU options screen**, with a HUD position editor. All your settings are saved on exit and every 2 minutes

## SkyBlock Better Safari (SBBS) features
SBBS is a fork of [Critter Mod](https://github.com/MrCloudy2/critterMod) by MrCloudy2.
- Critter Safari navigation, map, nearest-critter tracker, waypoints, HUDs and themes
- Run screen with statistics, log, totals, bests and CSV export; session profit panel
- Party finder (on by default) and an optional SBBS chat for players who use the mod
- Missing-players warning, `[SBBS]` tag, cosmetic "Show my armor" option

Full list with what is ported, partial or missing: [FEATURES.md](https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric/blob/main/FEATURES.md)

## Not included
Dungeon map, cosmetic capes, smooth AOTE/etherwarp zoom, Builder's Wand, the wiki renderer, and a few smaller features.
The original auto-updater is **disabled**.

## Requirements
- Minecraft **26.2** or **26.3** (pick the matching version), Java **25**
- [Fabric Loader](https://fabricmc.net/) 0.20.1+, [Fabric API](https://modrinth.com/mod/fabric-api), [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin)
- **Do not install it with Critter Mod**: SBBS already replaces it

## Network use and privacy
- Item, recipe and price data are downloaded from public sources (NEU-REPO on GitHub, the Hypixel API, NEU's own price and profile services).
- The **SBBS part** sends an **anonymous online counter** (a random number and the mod version) to the author's server by default; you can turn it off in the SBBS options (Display tab). The chat, party sharing and armor sharing only send data if you turn them on or join.
- Your Minecraft access token only goes to Mojang's own session server (the standard "join server" check used for the profile viewer), never to any other service.

Full details: [PRIVACY.md](https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric/blob/main/PRIVACY.md)

## Licence, source and credits
- NEU code and this port: **GNU LGPL v3 or later**. SBBS code: **MIT**. Full source code: [GitHub](https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric)
- Parts of this port's code were written with the help of an AI assistant (Claude); the changes are documented in the repository.
- Credits: NotEnoughUpdates (Moulberry and contributors), Critter Mod (MrCloudy2), SkyHanni-REPO (hannibal2), MoulConfig, nealisp.
  Details and modifications made: [NOTICE.md](https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric/blob/main/NOTICE.md)
- "Minecraft" is a trademark of Mojang AB; "Hypixel" and "SkyBlock" are trademarks of Hypixel Inc.
