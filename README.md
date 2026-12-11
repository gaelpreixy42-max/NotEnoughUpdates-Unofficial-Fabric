# NEU-Unofficial-Fabric

An unofficial port of [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates) (NEU) from
Minecraft 1.8.9 Forge to **Minecraft 26.2 and 26.3 on Fabric**. The goal is to keep the same layout, features,
settings and menus as the original.

> **Not affiliated with Moulberry or the NotEnoughUpdates team.** Please do not report issues of this port to them.

## Status

Version 2.7.0. Most modules are ported and compile on both targets, but a large part of the port has only been
tested briefly in game. Expect bugs. Not ported (yet): see `wip/` and the issues list.

- The Hypixel SkyBlock **official resource pack** is supported for the item list (not bundled: it is under Hypixel's own licence).
- The automatic updater of the original is **disabled**; no original signing key is used.
- Item/price data comes from the public [NEU-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT) and the Hypixel API.
- If `moulberry.codes` is unreachable, lowest-BIN prices are computed from the public Hypixel auctions API.

## Build

Requires Java 25.

```
./gradlew build -Pmc=26.3
./gradlew build -Pmc=26.2
```

Jars are written to `build/libs/`.

## Licence

NotEnoughUpdates is licensed under the **GNU LGPL v3 or later** (see `COPYING` and `COPYING.LESSER`); this port keeps
the same licence and the original copyright notices. The integrated SBBS code is MIT. Third-party libraries keep
their own licences.
## Legal

- **Unofficial, modified port**: not affiliated with or endorsed by Moulberry, the NotEnoughUpdates team, Hypixel, Mojang or Microsoft. Do not ask them for support.
- Code: **LGPL-3.0-or-later** (`COPYING`, `COPYING.LESSER`); SBBS part (`dev/sbbs`): **MIT** (`licenses/`). See [NOTICE.md](NOTICE.md) for the full list of third-party components, modifications and assets.
- Credits: NotEnoughUpdates (Moulberry and contributors), Critter Mod (MrCloudy2), SkyHanni-REPO (hannibal2), MoulConfig, nealisp.
- What the mod contacts and sends: [PRIVACY.md](PRIVACY.md). Feature list: [FEATURES.md](FEATURES.md).
- The official Hypixel resource pack is not bundled.
