# Privacy

What NotEnoughUpdates-Unofficial-Fabric contacts, what it sends, and why. The mod is client-side; it has no account system of its
own. Nothing below is sent unless the matching feature is used, except where marked **at startup / automatic**.
Turn a feature off in its settings to stop its requests.

## A. NotEnoughUpdates part (services run by third parties, as in the original NEU)

| Service | When | What is sent | Why |
| --- | --- | --- | --- |
| `github.com` / `api.github.com` (NEU-REPO) | **at startup**, then on `/neuu reload` | Nothing about you (a public download; GitHub sees your IP) | Items, recipes, mobs, constants |
| `moulberry.codes` | **automatic**, every few minutes | Nothing about you (your IP is seen by the server) | Lowest BIN and auction averages |
| `api.hypixel.net` (public endpoints) | **automatic** | Nothing about you (bazaar; auctions as BIN fallback) | Prices |
| `ursa.notenoughupdates.org` | Profile viewer (`/pv`), a few overlays | Your Minecraft UUID and name, the name you look up, and a one-time server id. To prove who you are, the mod does the standard Mojang "join server" handshake with your session; **your access token goes only to Mojang's session server, never to Ursa** | Hypixel profile data without an API key |
| `pricehistory.notenoughupdates.org` | Price graph | The item id | Price history |
| `sessionserver.mojang.com`, `api.minecraftservices.com`, `textures.minecraft.net` | Profile viewer, heads/skins | Name or UUID lookups; the handshake above | Skins, UUID lookup |
| `api.soopy.dev`, `api.elitebot.dev`, `sky.shiiyu.moe` | Profile viewer pages that use them | The looked-up player's UUID/name | Networth, weights, external link |

The mod also keeps on your computer, in `config/notenoughupdates/`: the options, storage contents, slot locks, item
customisation, fairy souls found, and cached prices. None of it is uploaded.

The original NEU auto-updater and its telemetry are **not** part of this mod.

## B. SkyBlock Better Safari part (service run by GaelPreixy)

The mod's own server is run by **GaelPreixy** at `sbbs-online.gaelpreixy.workers.dev`, hosted by Cloudflare.

| Feature | Default | What is sent | Kept |
| --- | --- | --- | --- |
| Online counter | **on** (Display tab) | A random number kept in `config/sbbs-id.txt` and the mod version. No name, no account id | until you leave; ~5 min after a crash |
| Share armor with party | off | Your UUID and the look of your armor, proven with the certificate Mojang gives your game | 15 min; sign-in 6 h |
| SBBS chat | off until you join | UUID, Minecraft name and every line you write in that chat | last 200 lines / 6 h; names 30 days |
| Party finder (shared part) | on, but needs the chat joined | Safari adverts seen at the entrance (advertiser name, seats); your own listed party | 2–10 min |
| Update notice | on (Alerts tab) | A request to `api.github.com` once per launch, nothing about you | — |

Details, retention and your rights are in the SBBS privacy policy (`PRIVACY_SBBS.md`). Your IP reaches those servers like on
any website; Cloudflare processes it to deliver the service.

## C. Your rights
You can ask what is held about you, ask for erasure or object by
[opening an issue](https://github.com/gaelpreixy42-max/NotEnoughUpdates-Unofficial-Fabric/issues) (issues are public: do not
post personal data). For services run by others (GitHub, Mojang, the NEU services, Cloudflare), contact them
directly. If you are in the EU you may also complain to your data protection authority.
