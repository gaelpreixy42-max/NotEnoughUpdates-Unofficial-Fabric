# Legal notice and third-party credits

**NotEnoughUpdates-Unofficial-Fabric** (this project) is an **unofficial, modified port** of
[NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates) (NEU) to Minecraft 26.2 / 26.3 on Fabric,
with [SkyBlock Better Safari](https://github.com/gaelpreixy42-max/.SkyBlock-Better-Safari) (SBBS) built in.

- It is **not affiliated with, endorsed by or supported by** Moulberry, the NotEnoughUpdates team, Hypixel Inc.,
  Mojang AB or Microsoft. "Minecraft" is a trademark of Mojang AB; "Hypixel" and "SkyBlock" are trademarks of
  Hypixel Inc. Do not report problems of this port to the NEU team or to Hypixel.
- Use it at your own risk and check the rules of the servers you play on (for Hypixel, its rules on modifications).
- Copyright of the code written for this port: (C) 2026 GaelPreixy and the contributors of this repository.

## 1. Licence of this project

| Part | Licence | Files |
| --- | --- | --- |
| NotEnoughUpdates code and its port (everything outside `dev/sbbs`) | **GNU LGPL v3 or later** | `COPYING`, `COPYING.LESSER` |
| SkyBlock Better Safari (`dev/sbbs`, `assets/sbbs`) | **MIT** | `licenses/MIT-CritterMod-SBBS.txt` |
| The whole mod, as one combined work | **LGPL-3.0-or-later** (the MIT parts are compatible with it and keep their own notices) | |

### Notice of modification (LGPL v3, section 5)
This is **not** the original NotEnoughUpdates. It was modified, mainly:
- ported from Minecraft 1.8.9 / Forge / LWJGL 2 to Minecraft 26.x / Fabric (rendering, input, events, mixins,
  resource and texture handling rewritten through a compatibility layer in `io.github.moulberry.notenoughupdates.compat`);
- the original auto-updater (`libautoupdate`) and its signing keys are **not used**; the original update checker is disabled;
- features removed or not ported (see `FEATURES.md`): dungeon map, cosmetic capes, smooth AOTE/etherwarp zoom, builder's wand,
  the wiki renderer based on `wkhtmltoimage` (an external binary), the tab-list task queue, developer panes, and others;
- additions: SBBS integration, resource-pack item models in the item list, a BIN-price fallback from the public
  Hypixel auctions API, 3D mob previews, and the settings and menus kept as in the original wherever possible;
- links to Moulberry's personal pages (Twitch, Patreon, YouTube, Twitter) and to the NEU Discord were removed from
  the options screen; support is through this repository's issues.

Original copyright notices are kept in every file that came from NEU. Files written for this port carry a header
saying so. The complete source code of this version is in this repository
(https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric), as the LGPL requires.

## 2. Software included or used

| Component | Use | Licence | Where |
| --- | --- | --- | --- |
| **NotEnoughUpdates** by Moulberry and contributors | Original mod this is a port of | LGPL-3.0-or-later | `COPYING`, `COPYING.LESSER` |
| **Critter Mod** by MrCloudy2 | SBBS is a fork of it; tracking code included | MIT, (c) 2026 MrCloudy2 | `licenses/MIT-CritterMod-SBBS.txt` |
| **SkyBlock Better Safari** by GaelPreixy | Included as `dev.sbbs` | MIT, (c) 2026 MrCloudy2 and GaelPreixy | `licenses/MIT-CritterMod-SBBS.txt` |
| **SkyHanni-REPO** by hannibal2 | Safari route data (`assets/sbbs/safari_graph.json`) and the area map made from it | MIT, (c) 2022 hannibal2 | `licenses/MIT-SkyHanni-REPO.txt` |
| **MoulConfig** (NotEnoughUpdates team) | Options screen library, included as a jar inside the mod (`META-INF/jars`) | Source headers: LGPL-3.0-or-later; the released jar also carries a `LICENSE` file with the **MPL-2.0** text, copied in `licenses/MoulConfig-bundled-LICENSE-MPL-2.0.txt` (it also embeds LibNinePatch by Juuz, MPL-2.0). Both are honoured: source at https://github.com/NotEnoughUpdates/MoulConfig | |
| **nealisp** by nea89o | Small expression language used by the Heart of the Mountain layout, included as a jar (`META-INF/jars`) | Published without a licence file on its Maven page; used as the original NEU does. If its author asks, it will be removed | https://repo.nea.moe |
| **Fabric Loader, Fabric API, Fabric Language Kotlin** | Required dependencies (not included) | Apache-2.0 | installed separately |
| **NEU-REPO** (NotEnoughUpdates) | Item, recipe and mob data, **downloaded at run time** | MIT | https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO |
| **Minecraft** (Mojang AB) | Game this mod runs in; none of its assets are redistributed | Minecraft EULA | |

## 3. Assets (textures, sounds, panoramas)
The images and sounds in `assets/notenoughupdates` come from the NotEnoughUpdates repository and are distributed with it
under the same LGPL licence. NEU does not keep a per-file author list; some images (for example the panorama
backgrounds or item icons) may show content that belongs to Hypixel Inc. or to Mojang. They are kept here only for
the same limited, non-commercial, interoperability purpose as in the original. If you own any of them and want one
removed, open an issue and it will be removed promptly. Personal cosmetic capes made for individual people were
**not** carried over.

The **official Hypixel SkyBlock resource pack** is **not included**. The item list can show its models if you install
it yourself; its licence is Hypixel's own (all rights reserved by Hypixel Inc.).

## 4. External services the mod contacts
See `PRIVACY.md` for the complete list and what is sent.

## 5. No warranty
Both licences (LGPL-3.0-or-later and MIT) provide the software "as is", without warranty of any kind.
