# Features

Status legend: **Ported** = code ported from NEU 2.6.x (1.8.9) to Minecraft 26.x; **Partial** = ported with limits;
**Not ported** = not available. Only compile-checked unless noted; in-game checks so far: item panel, search, prices,
recipes, keybinds, tooltips, storage overlay, SBBS integration, options menu.

## NotEnoughUpdates (unofficial port)

### Item list and overlay (Ported)
- Item panel with search (name/lore/ids, operators), sort by alphabetical / rarity / value, category filters (weapon, armor, accessory, pet, mob, all)
- Item tooltips with BIN / bazaar / auction-average prices (BIN falls back to the public Hypixel auctions API if the NEU price server is down)
- Tooltip extras: NPC sell price, price info on auction items, pet XP, gemstone and reforge stone stats, missing enchants, essence shop prices, RNG meter details, tooltip scrolling (not checked in game)
- Recipe viewer: crafting, forge, trade, mob drops (3D mob + panorama background), NPC shop, kat, essence, wiki links, usage/recipe browsing
- Resource-pack item models in the list (official Hypixel SkyBlock pack not bundled; installed packs are used in pack order)
- Toolbar, quick commands, quick-command buttons, navigation Prev/Next
- Inventory buttons with editor
- Slot locking and slot binding, tooltip tweaks, item overlays (stack sizes, enchant colours, pet colours)

### Menus and overlays (Ported / Partial)
- Storage GUI overlay (Ender Chest and backpacks, persisted between sessions)
- Custom Enchantment Table GUI (search, sorting, level picker), custom Hex GUI (modifiers, enchantments, gemstones, overpay warning), enchanting solvers (Chronomatron, Ultrasequencer, Superpairs), improved SB menus, calendar overlay, trade menu
- Custom Wither Cloak shields
- Improved SkyBlock menus (redrawn chest background, buttons and toggles)
- Skill, todo and slayer overlays; pet overlay; minion helper (not checked in game) and minion overlay
- Wardrobe keybinds, price graph (needs the external server), bazaar/auction-house tweaks, recipe tweaks
- Mining (Dwarven overlay, HotM layout via nealisp), fishing helper, garden, dungeons (chest worth, win screen, solvers), world renderer
- Fairy soul finder and waypoint tracking
- 3D mob previews with riders, charged creepers, wither states and horse variants (not checked in game)
- Missing tab-list widget helper: notification and arrows in the Tablist Widgets menu (not checked in game)
- Etherwarp zoom (not checked in game)
- Dwarven Mines emissary waypoints, hiding the far-away name tags they replace (not checked in game)
- "Edit Gui Scale": overlay size, also shown in the position editor (not checked in game)
- Inventory backpacks (10th hotbar slot): peeking, mouse wheel, hotkey and arrow keys (not checked in game)
- Ctrl+F search in the Auction House and Bazaar, Bazaar overpay warning (not checked in game)
- Dungeon block overlay (coloured boxes instead of recoloured textures) and reward chest profit (not checked in game)
- Glowing mushroom, Ender Node, frozen treasure and Crystal Hollows chest highlights, mineshaft exit waypoint, powder TODOs (not checked in game)
- Rod line colours, trophy fish exchange overlay and tooltip (not checked in game)
- `/recipe` and `/neurename` keybinds, Hyperion particle hiding, missing repo warning toggle, hearts bounce, GUI click sounds, old SkyBlock menu, essence star costs, Kat pet level, pet tooltip hiding (not checked in game)
- Mithril, titanium and gemstone mining sounds (not checked in game)
- Tooltip scale setting; `/join`, `/neuzeesphere`, `/neuhelp`, `/neulinks`, `/neufeatures`, `/neufolder`, `/neuenablestorage` and the repository reload commands (not checked in game)
- With Roughly Enough Items installed, its item list is hidden while NEU's is shown (not checked in game)
- Booster Cookie warning in chat (not checked in game)
- Cooldowns on items: pickaxe ability, Bonzo and Spirit masks, Sprayonator, grappling hook (not checked in game)
- Scythe cutting area preview (not checked in game)
- Tilling hoe area preview (not checked in game)
- Streamer mode: lobby number hidden in chat and scoreboard (scoreboard not checked in game)
- InfiniDirt Wand placement preview (not checked in game)
- Builder's Wand / Builder's Ruler placement preview and block count (outlines instead of ghost blocks; not checked in game)
- Profile viewer (`/pv`) with basic, dungeons, extra, inventories, collections, pets, mining, bestiary, museum, rift, trophy fish, bingo, sacks pages
- Full options screen with the same categories as the original (About, Misc, GUI Locations, Notifications, Item List, Toolbar, Inventory Buttons, Slot Locking, Tooltip Tweaks, Item Overlays, Skill/Todo/Slayer Overlays, Storage GUI, Dungeons, Enchanting, Mining, Fishing, Garden, Improved SB Menus, Calendar, Trade Menu, Pet Overlay, World Renderer, AH Tweaks, Bazaar Tweaks, Recipe Tweaks, Price Graph, Wardrobe Keybinds, Accessory Bag, Museum, Profile Viewer, Minion Helper, APIs) and HUD position editor
- Whole configuration saved on exit, every 2 minutes, and backed up at startup

### Not ported / removed
Museum helper, custom 1.8-style tooltip rendering, tooltip GUI scale, dungeon map, cosmetic capes (removed on purpose, person-specific content), Equipment HUD (option removed), 
IQTest, wkhtmltoimage wiki renderer, developer panes,
the original auto-updater, 
pronouns in the profile viewer, Prismapump water overlay.

### Settings with no effect yet
The options screen shows these settings, but changing them does nothing for now:
- Left out on purpose: Wither Cloak transparency and incompatible enchants (they did nothing in the original either), RAM and OldAnimations warnings and text field tweaks (only made sense on 1.8.9)
- Dropped: profile viewer and `/peek`, repository editing, Wishing Compass Skytils waypoint options, NEU capes and pronouns, dynamic lights editor, the Custom tooltips switch (tooltips are already drawn by the game), developer commands (including `/neustats`)
- Also left out: Dwarven Mines and Crystal Hollows textures, skull and NPC retexturing and Steve skull fix (hooks for 1.8 OptiFine resource packs; NEU ships no textures of its own for them)

## SkyBlock Better Safari (SBBS, built in; MIT)
SBBS is a fork of Critter Mod (MrCloudy2, MIT).
- Safari navigation (**H**), routes to Hideyho's hiding places, bells, floor drops, biomes, Birdfeeder, ritual, gem podiums; **J** skips a spot
- Safari map (**M**) with click-to-navigate; Hideyho finder; nearest-critter tracker (line of sight only); hideonwall perch waypoints; biome names
- Field-guide HUD, targets panel, five themes, own options screen, run screen (**K**), log, species totals, bests, CSV export
- Party finder (on by default; `/sbbs pf`) with shared adverts through the SBBS chat
- SBBS chat (opt-in), `[SBBS]` tag for other users, missing-players warning, "Show my armor" cosmetic, optional armor sharing with party
- Session profit panel (shards, Safari Essence, Rainbow Feathers at bazaar prices), HUD selection tab, objectives per biome
- Online counter (on by default, can be turned off), update notice, Critter Mod history import
- Details and privacy: `PRIVACY.md`, `PRIVACY_SBBS.md`
