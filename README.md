# NotEnoughUpdates-Unofficial-Fabric

An **unofficial, modified port** of [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates) (NEU)
from Minecraft 1.8.9 Forge to **Minecraft 26.2 and 26.3 on Fabric**, with
**SkyBlock Better Safari (SBBS)** built in. It aims to keep the layout, features, settings and menus of the original.

> **Not affiliated with, endorsed by or supported by** Moulberry, the NotEnoughUpdates team, Hypixel, Mojang or
> Microsoft. Please do not report issues of this port to them; use this repository's issues instead.
> Use it at your own risk and check the rules of the servers you play on.

## What it includes

- **NEU**: item list and search, recipes (with 3D mob drops), prices, storage overlay, inventory buttons, slot locking,
  profile viewer (`/pv`), overlays, solvers, mining/fishing/garden/dungeon helpers, full options screen.
- **SBBS** (a fork of [Critter Mod](https://github.com/MrCloudy2/critterMod)): Critter Safari navigation, map,
  tracker, HUDs, run statistics, party finder and optional chat.

Full list, with what is ported, partial or missing: **[FEATURES.md](FEATURES.md)**.

## Status

Version 2.7.0. Most modules compile on both targets, but a large part has only been tested briefly in game.
Expect bugs.

- The Hypixel SkyBlock **official resource pack** is supported in the item list, but not bundled (Hypixel's licence).
- The original auto-updater is **disabled**; no original signing key is used.
- Item and recipe data comes from the public [NEU-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT).
- If `moulberry.codes` is unreachable, lowest-BIN prices are computed from the public Hypixel auctions API.

## Install

Fabric Loader 0.20.1+, Fabric API and Fabric Language Kotlin, Java 25, Minecraft 26.2 or 26.3.
Put the jar matching your Minecraft version in `mods/`. Do not run it together with Critter Mod (SBBS replaces it).

## Build

Requires Java 25.

```
./gradlew build -Pmc=26.3
./gradlew build -Pmc=26.2
```

Jars are written to `build/libs/`.

## Licence and credits

- NEU code and this port: **LGPL-3.0-or-later** (`COPYING`, `COPYING.LESSER`). SBBS code (`dev/sbbs`): **MIT** (`licenses/`).
- Credits: NotEnoughUpdates (Moulberry and contributors), Critter Mod (MrCloudy2), SkyHanni-REPO (hannibal2),
  MoulConfig, nealisp. Details, modifications made and assets: **[NOTICE.md](NOTICE.md)**.
- What the mod contacts and sends: **[PRIVACY.md](PRIVACY.md)** (SBBS: [PRIVACY_SBBS.md](PRIVACY_SBBS.md)).
