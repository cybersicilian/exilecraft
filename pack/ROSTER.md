# Pack roster

Generated from the Modrinth resolution of 2026-11-28 (NeoForge 1.21.1). Every mod is pinned in `mods/<slug>.pw.toml`.
Dependencies pulled in automatically are listed under the mod that needs them. Pre-release builds are marked.

## Core: gear, affixes, storage, recipes

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Apotheosis | `apotheosis` | 1.21.1-8.9.0 | LicenseRef-All-Rights-Reserved | Enchanting module off; spawners and potion charms cut by config |
| Apothic Attributes | `apothic-attributes` | 1.21.1-2.11.0 | LicenseRef-All-Rights-Reserved |  |
| Apothic-Enchanting | `apothic-enchanting` | 1.21.1-1.6.4 | LicenseRef-All-Rights-Reserved |  |
| Applied Energistics 2 | `ae2` | 19.2.20 | LicenseRef-Multiple | Storage network; AE2 screens are an allowed menu (#38); strict channels and 4x power (config/ae2-common.toml), ring 5 recipes for cable, buses, terminals and cell housings (#2394) |
| Applied Energistics 2 Wireless Terminals | `applied-energistics-2-wireless-terminals` | 19.5.1 | MIT |  |
| Schematic Energistics | `schematic-energistics` | 1.5.6 | MIT | The Cannon Interface: Create's schematicannon prints from the ME network and autocrafts what it lacks. Act 8 (Engineering 55); late building on the one copy tool, no second builder (#866, DESIGN-CALLS "Mod verdicts, wave 3 mods-a") |
| MEGA Cells | `mega` | 4.11.0 | LGPL-3.0-only | Late tier, Acts 8-9 |
| Curios API | `curios` | 9.6.1+1.21.1 | LGPL-3.0-or-later | One generic accessory pool (3 to 6) and the back slot; every other mod's per-kind slots taken off the player (docs/accessories.md). Kept with Accessories on purpose (Ian, 2026-11-29, #516): our pool, combinations, HUD plate row and ammo slots are written against `CuriosApi`, and the Accessories Compatibility Layer runs every Curios slot on Accessories, so the player sees one slot system. Boot check: #632 |
| Artifacts | `artifacts` | 13.2.5 | MIT | About 45 Terraria-style accessories found in loot, worn in the pool; combinations join them (docs/accessories.md) |
| Almost Unified | `almostunified` | 1.21.1-1.4.2+neoforge | LicenseRef-All-Rights-Reserved |  |
| JEI | `jei` | 19.76.1.484 | MIT | Never seen: the Ledger turns its screens off and reads its plugins, so Create, its addons, Apotheosis, Iron's Spells, Chipped and ~30 more mods' recipes show in the Ledger (#1758). Both sides |
| Jade 🔍 | `jade` | 15.10.6+neoforge | CC-BY-NC-SA-4.0 |  |
| Storage Drawers | `storagedrawers` | 1.21.1-13.11.4 | MIT | Bulk storage for blocks and items; counts as a stockpile. Compacting drawers and the conversion and void upgrades stay; recipes need resonance crystals or another magical element; AE2 disks take over at higher tiers (Ian, 2026-11-28; #76) |
| Sophisticated Backpacks | `sophisticated-backpacks` | 1.21.1-3.26.23.2263 | ARR | Worn in a Curios slot; tiers and upgrades on the act ladder (#95) |
| Sophisticated Core | `sophisticated-core` | 1.21.1-1.5.43.2504 | ARR | Library for Sophisticated Backpacks |
| Polymorph | `polymorph` | 1.1.0+1.21.1 | LGPL-3.0-or-later |  |
| Crafting Tweaks | `crafting-tweaks` | 21.1.11+neoforge-1.21.1 | LicenseRef-All-Rights-Reserved | Both sides (Ian, 2026-11-29). Rotate, balance, clear and spread buttons and keys on crafting grids. Grids are bought cell by cell (#20), so check it never moves items into locked cells (#571). Needs Balm |
| Stack Refill | `stack-refill` | 1.21.1-6.2 | LicenseRef-All-Rights-Reserved | Both sides (Ian, 2026-11-29). Refills the hand from the inventory when its last item is used; Quark's Automatic Tool Restock is already off. Kept as shipped (#608, DESIGN-CALLS). Whether it pulls from backpacks or Curios slots is a playtest item (#632). Needs Collective |
| Universal Enchantment Info | `uei` | 1.6.0-neoforge+1.21.1 | MIT | Client. Enchantment pages (items, exclusions, levels); read through JEI into the Ledger |

## Magic (rooted in tech)

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Iron's Spells 'n Spellbooks | `irons-spells-n-spellbooks` | 1.21.1-3.16.4 | LicenseRef-All-Rights-Reserved |  |
| Farmer's Spell 'n Spell Book | `farmers-spell` | 1.0.7.1-1.21.1 | ARR | Ian, 2026-11-29: the School of Gluttony (food spells, its focus the Foodgeist's spice) and the Arcane Cooking Pot, whose dishes take Iron's essences and the schools you know. Act 3. Knives, blades, chef armour, orbs, rings and its stove cut (`docs/progression/design-calls-mod-wave-1129f.md`). Checks #895 |
| Ars Nouveau | `ars-nouveau` | 1.21.1-5.13.5 | LicenseRef-All-Rights-Reserved | Glyph spellcraft on Iron's schools and a Source workshop, from Act 3 (docs/progression/magic-roots.md, #382) |
| Ars Creo | `ars-creo` | 5.4.0 | ARR | Ars' turrets, Source jars and ritual braziers keep working on moving Create contraptions (Act 3, the first turret). Its Starbuncle Wheel is cut: Create makes rotation (#862) |
| Create Ars Nouveau | `create-ars-nouveau` | 1.20.6 | MIT | The Sorcerer Blaze Burner: Source from jars heats Create basins and boilers, Superheated with source tubes; Act 7 by certus in its source engine. Its Source-boosted machines, Source tank and second essence, pod and source-gem recipes are cut, and the Ars recipes it switches to brass are restored (#863) |
| Not Enough Glyphs | `not-enough-glyphs` | 4.6.4 | LGPL-3.0 | Glyphs only, in Ars' own books by tier: filters, propagators, Trail, Feed, Ride, and contingencies (a stored spell that fires on its condition) at Act 8 by dragon's breath. The Spell Binder, Plow and its armour threads are cut (#864) |
| Ars Additions | `ars-additions` | 21.3.0 | LGPL-3.0 | Three pieces: the Ender Source Jar (one Source pool everywhere, Act 8), the Retaliate glyph (Act 8) and the Wixie Enchanting Apparatus; plus the sourcestone wall, button, door and trapdoor Ars lacks. Mark/Recall, warp scrolls and index, the chunk-load ritual, charms, haversack, XP jar, its other decor and its three structures are cut. Its Minecraft range reads `[1.21,1.21.1)`: check it loads at #632 (#865) |
| Botania | `botania` (maven URL) | 1.21.1-457-SNAPSHOT | Botania License | **Pre-release**: upstream's 1.21.1 beta port, pinned to one snapshot. The working garden, from Act 3 (#382) |
| Neo Vitae | `neovitae` | 1.21.1-1.1.54 | MIT | Blood Magic's NeoForge 1.21.1 rewrite (Blood Magic itself has no 1.21.1 release). The blood school's deep end, from Act 5 (#382) |
| Modonomicon | `modonomicon` | 1.21.1-neoforge-1.123.1 | MIT AND CC-BY-4.0 | Library for Neo Vitae's guide book |
| Goety - The Dark Arts | `goety` | 3.2.3 | MIT | Necromancy for the Summoning class from Act 5, and magic's fourth cast mode (Ian, 2026-11-29: "Keep its spells too"). You bind the dead as servants with summon foci in the Dark Wand, convert living mobs at the dark altar, and cast its other 102 foci at their rituals' acts. The lich form is an Act 8 reward with no bodily needs (#669). Its gear, accessories, staffs, brewing, enchanting and locating rituals and broom are cut. Bosses sit beside rungs 5-8, structures in the Frontier and Hardlands rings. Its `forge:` recipe tags are rewritten to `#c:`. Soul energy to Resonance is #645, crafting rituals to Ars' apparatus #646, in-game checks #647 (`docs/progression/families/goety.md`). A 98 MB jar (#443) |
| Goety's Delight | `goetydelight` | 1.5.0 | LGPL-2.1 | The necromancer's kitchen for Farmer's Delight (Ian, 2026-11-29): dishes from Goety's larder (ectoplasm, corpse maggots, spider eggs, the ectoplasmic melon) at Act 5, ritual dishes and feasts at the dark altar (#646), and five farming foci for the Dark Wand. Its knives, sword, brushes, stoves, cursed pot, marble set, dolls, smithing shortcuts, echo shard and soul-enchant rituals are cut (`fit_goetydelight.py`). In-game checks #680 |
| Modular Golems | `modular-golems` | 3.2.1 | LGPL-2.1-only | Both sides (Ian, 2026-11-29). Summoning's constructs: metal, humanoid and dog golems built from parts at the Golem Workbench, each part's metal its own trait. They fight and never work; the worker golems are docs/automata.md. Materials are data (`modulargolems_config/materials`). Summoning XP, whip marks, act gates and the pack's own metals: #629. Needs L2 Library |
| Modular Golems | `modular-golems` | 3.2.1 | LGPL-2.1-only | Both sides (Ian, 2026-11-29). Summoning's constructs: metal, humanoid and dog golems built from parts at the Golem Workbench, each part's metal its own trait. They fight and never work; the worker golems are docs/automata.md. Materials are data (`modulargolems_config/materials`). Summoning XP, whip marks, act gates and the pack's own metals: #629. Needs L2 Library |
| Golem Magicka | `golem-magicka` | 1.1.2 (beta) | LGPL-2.1-only | Both sides (Ian, 2026-12-01, #1475). Summoning's constructs cast Iron's spells: a golem holding a spell book or scroll casts from its own mana, which only netherite, pyrium and sculk parts give (Act 5 on; DESIGN-CALLS automata 6). Its material data is trimmed in `data/golemmagicka/modulargolems_config/materials`. Needs Modular Golems, Iron's Spells, L2 Library |
| Goety - The Dark Arts | `goety` | 3.2.3 | MIT | Necromancy for the Summoning class from Act 5, and magic's fourth cast mode (Ian, 2026-11-29: "Keep its spells too"). You bind the dead as servants with summon foci in the Dark Wand, convert living mobs at the dark altar, and cast its other 102 foci at their rituals' acts. The lich form is an Act 8 reward with no bodily needs (#669). Its gear, accessories, staffs, brewing, enchanting and locating rituals and broom are cut. Bosses sit beside rungs 5-8, structures in the Frontier and Hardlands rings. Its `forge:` recipe tags are rewritten to `#c:`. Soul energy to Resonance is #645, crafting rituals to Ars' apparatus #646, in-game checks #647 (`docs/progression/families/goety.md`). A 98 MB jar (#443) |
| Goety's Delight | `goetydelight` | 1.5.0 | LGPL-2.1 | The necromancer's kitchen for Farmer's Delight (Ian, 2026-11-29): dishes from Goety's larder (ectoplasm, corpse maggots, spider eggs, the ectoplasmic melon) at Act 5, ritual dishes and feasts at the dark altar (#646), and five farming foci for the Dark Wand. Its knives, sword, brushes, stoves, cursed pot, marble set, dolls, smithing shortcuts, echo shard and soul-enchant rituals are cut (`fit_goetydelight.py`). In-game checks #680 |
| Hexalia | `hexalia` | 1.3.8.3+1.21.1 | MIT | Herbcraft (Ian, 2026-12-01, "extend, of course"): mortar, censer, ritual table. Small cauldron cut; its brews are Exile Core Alchemy brews (alchemy_hexalia.py, 11 brews, 13 herbs); element nodes take the Chemist's lab salts; lavender to Herbal Brews, silk moths to Butterflies; gear waits for Tinkers prefabs (#1497). Calls: design-calls-mod-wave-1201-c.md (#1496) |

## Bosses and dungeons

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Monster Expansion (our private port) | — (built from `mods/monster-expansion`) | 1.20.1-v0.7.6, ported to NeoForge 1.21.1 | All Rights Reserved (Saksolm): decompiled and ported for this pack only, never published (Ian, 2026-12-01) | Monster Hunter-style large monsters with hitzones, part breaks and tail severs, per-part weaknesses, ice and fire, stagger, a roll; Skrythe (2), Ignathos (3), Rakoth (4), Leivekilth (5), Rhyza (8), held to the rings; Kobeko companion and Arborix mount. Gear becomes Tinkers prefabs (#1470); hunt family, `docs/progression/families/hunt.md`; port notes `mods/monster-expansion/FORK.md`; boot #1469 |
| Terramity (our trimmed port) | — (built from `mods/terramity`) | 0.1.0 (upstream 0.9.8, Forge 1.20.1) | All Rights Reserved (Aurukel; gem tools art Zphen): rewritten and ported for this pack only with the author's permission, never published (Ian, 2026-11-29) | Building stones (stone tiles, fairystone, igneostone, moonstone, reinforced blackstone), lamps and one-way stones, fairies and their dust, the Scorched Caves and six structures, the Moondrill Cannon, and two optional side bosses off the main ladder: Gob, King of Gnomes (Act 3) and the Trial Guardian in the Trial Spire (Act 5). Gear, curios and music sheets are cut. Ledger `decor.csv` and `bosses.csv`; boss plans `docs/bosses/terramity-side-bosses.md`; port notes `mods/terramity/FORK.md` (#668) |
| Mowzie's Mobs | `mowzies-mobs` | 1.8.2 | LicenseRef-Mowzies-Mobs-License |  |
| Legendary Monsters | `legendary-monsters` | 2.2.4 | ARR | Sixteen side bosses in thirteen structures (Ian, 2026-11-29), placed on Acts 2 to 8 in their rings and found with locator eyes that need the previous act's metal; drops are the act's materials, coins and discs. All gear, the summoners, warpers and Enderitium are cut; projectile immunity off so archers can fight them. Bosses family (`docs/progression/families/bosses.md`); leftovers #642, #643 |
| YUNG's API | `yungs-api` | 1.21.1-NeoForge-5.1.9 | LGPL-3.0-only | yungs-better-end-island, yungs-extras, yungs-better-nether-fortresses |
| YUNG's Better Dungeons | `yungs-better-dungeons` | 1.21.1-NeoForge-5.1.4 | LGPL-3.0-only |  |
| YUNG's Better Mineshafts | `yungs-better-mineshafts` | 1.21.1-NeoForge-5.1.1 | LGPL-3.0-only |  |
| YUNG's Better Ocean Monuments | `yungs-better-ocean-monuments` | 1.21.1-NeoForge-4.1.2 | LGPL-3.0-only |  |
| YUNG's Better Jungle Temples | `yungs-better-jungle-temples` | 1.21.1-NeoForge-3.1.2 | LGPL-3.0-only |  |
| YUNG's Better Nether Fortresses | `yungs-better-nether-fortresses` | 1.21.1-NeoForge-3.1.5 | LGPL-3.0-only |  |
| YUNG's Better End Island | `yungs-better-end-island` | 1.21.1-NeoForge-3.1.2 | LGPL-3.0-only | Kept as the base of our Act 8 Ender Dragon rework (Ian, 2026-12-05, #2295) |
| Abridged | `abridged` | 2.0.2-neoforge-21.1 | MIT | Eleven bridges over creeks, rivers and canyons; replaced YUNG's Bridges (Ian, 2026-11-29). Needs Lithostitched. The pillager and badlands mining bridges keep chests, rewritten to Acts 1 and 3; its page warns of odd placement on Tectonic terrain (checked in the #632 boot) |
| YUNG's Extras | `yungs-extras` | 1.21.1-NeoForge-5.1.1 | LGPL-3.0-only |  |
| Aquamirae | `aquamirae` | 7.2.13 | LicenseRef-Obscuria-Modding-License (OML 1.3: modpacks, configs and data packs allowed; no re-hosting, no rebranding of the mod itself) | The oceans at Acts 3-5 (#327): the Ice Maze, Maze Mother (Act 4 mini), Captain Cornelia (Act 5, the Shell Horn); all its gear cut, materials kept for Tinkers (#347). Ledger: depths family |
| Alex's Caves Continued | `alexs-caves-continued` | 1.1.3+neoforge-1.21.1 | LGPL-3.0-only | Rare cave biomes (Ian, 2026-11-29). Same line as Alex's Mobs Continued. Placed like Aquamirae: not tied to rings, with act set by depth and payout. Its bosses join the bosses family, its uranium becomes the pack's one uranium, and nuke block damage is off (#574). Ledger: depths family |
| Lootr | `lootr` | 1.21.1-1.11.38.127 | LicenseRef-All-Rights-Reserved |  |
| Create: Let The Adventure Begin | `create-let-the-adventure-begin` | 4.1.1 | GPL-3.0-only | Castles, bunker, Juno's house and the Nether roof house off; the rest wait for the Exile Lens tour (docs/worldgen.md, #40) |
| Dungeons and Taverns | `dungeons-and-taverns` | v4.4.4 | LicenseRef-All-Rights-Reserved | Taverns, illager hideouts and small dungeons (Ian, 2026-11-29). ARR, kept as a download reference. **Owes its Exile Lens tour** and a check against YUNG's set and the Commons village pools before a real world is made (#569) |
| DnT Ancient City Overhaul | `dungeons-and-taverns-ancient-city-overhaul` | v2 | ARR | On trial: the ancient city rebuilt bigger (houses, alarm towers, archaeology rubble) beside Deeper and Darker; its loot rebuilt to Act 6. The Otherside portal frame's shape is a playtest check (#870, #672) |
| The Lost Castle | `the-lost-castle` | 2.1.0 | LGPL-3.0-only | Server only. A ruined castle (formerly End Remastered's) as the End's herald at Act 7 (Ian, 2026-11-29). Owes its ring placement, Lens tour and loot pass (#591) |
| Ribbits | `ribbits` | 4.1.6 | LGPL-3.0-only | Swamp villages of frog folk who trade and play music (Ian, 2026-11-29). Traders to coins or Commons townsfolk, Lens tour, Systema name (#591). Needs Geckolib and YUNG's API |
| Magnum Torch | `magnum-torch` | v21.1.1-1.21.1-NeoForge | MPL-2.0 | Both sides (Ian, 2026-11-29). One ward torch kept, very late tier (Act 9, Ian): it stops natural monster spawns in a large area; the emerald and amethyst torches are cut (#588). Needs Puzzles Lib |
| Trek | `trek` | B0.6.2+mod | MIT | **On trial** (Ian, 2026-11-29: "villages off"). 150+ vanilla-style structures from a datapack shipped as a jar. Its village replacement is overridden off, because villages are Commons'. Its structures go through the #158 adoption tour, then it is kept, trimmed or cut (#573) |
| Explorify | `explorify` | v1.6.6 | LicenseRef-All-Rights-Reserved | Small vanilla-style structures across the overworld (Ian, 2026-11-29). ARR, kept as a download reference. Owes the same Exile Lens tour and overlap check as Dungeons and Taverns (#569) |
| Eternal Nether | `eternal-nether` | v21.1.3-1.21.1-NeoForge | MIT | Ian asked for Bygone Nether (2026-11-29), which has no 1.21.1 build; this is its continuation. Nether mobs (Wither Skeleton Knights, Wex, Wraithers, Corpors, Piglin Hunters) and three structures at Act 4, spaced 28-32 chunks apart so they don't crowd Incendium and YUNG's fortresses. Cutlass and shield cut. Bygone's fortress intersects YUNG's (Ian): YUNG's layout, with the Knights and Wex in its spawn pool (`docs/progression/families/nether.md`, #647) |
| Wither: Reincarnated | `wither-reincarnated` | 1.0.5 | ARR | Kept as the base of our Act 7 Wither rework (Ian, 2026-12-05, #2293). Was on trial: the Act 7 Wither fight reworked (terrain-wrecking first phase, laser, a charge a shield stuns, deflectable skulls). Drops stay the Nether Star. The first phase against the arena and land claims is a playtest check (#869, #672) |
| MVS - Moog's Voyager Structures | `moogs-voyager-structures` | 5.1.3 | MIT | Large and small structures across the overworld (Ian, 2026-11-29). Needs Moog's Structure Lib. Owes the same Exile Lens tour and overlap check as Dungeons and Taverns (#569); its config pack can thin it |
| MES - Moog's End Structures | `mes-moogs-end-structures` | 2.1.1 | LGPL-3.0 | 25 vanilla-block End structures (Phantom Citadel, Ender Spire, crashed mega ships, Manuscript Shrine): Act 8's things to find, kept to the outer islands (its biome tag narrowed). Loot rebuilt to Act 8 by structure_loot.py; Lootr makes chests per player. Placement on Nullscape's islands is a playtest check (#867, #672) |

## Hostile and wild

Added 2026-11-29 from the hostile-mobs wave (`docs/inspiration/2026-11-29-hostile-mobs.md`). Every mob has a scientific name in the bestiary's Systema (`tools/bestiary/`); biome variants are subspecies of the mob they vary.

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Nyf's Spiders | `nyfs-spiders` | 3.0.2 | LGPL-2.1 (Modrinth; the jar's toml says ARR) | **On trial** (#887). Behaviour only: spiders and cave spiders (and any mob class extending vanilla's spider) climb walls and ceilings with a 3D path finder and leap at prey, and track from a little farther. No items, blocks or entities; bundles Advanced Wall Climber API (jar-in-jar). Defaults kept (`prevent_climbing_in_rain` off, debug preview off). Watch server tick cost near spider spawners and the Splinter Matriarch's brood (#672) |
| Variants&Ventures | `variants-and-ventures` | neoforge-1.0.30+mc1.21.1 | CC-BY-NC-ND-4.0 | Gelid, Thicket, Verdant, Murk: zombie and skeleton subspecies by biome |
| Creeper Overhaul | `creeper-overhaul` | 4.0.6 | ARR | 16 biome creepers; last release 2025-01 |
| Enderman Overhaul | `enderman-overhaul` | 2.0.3 | ARR | 18 biome endermen, the scarab and the spirit; 8 pearl variants to check against the Descent gate |
| Friends&Foes | `friends-and-foes-forge` | neoforge-5.0.5+mc1.21.1 | CC-BY-NC-ND-4.0 | Iceologer and Illusioner huts, the Wildfire (mid-boss, no core), and critters |
| Ender Zoology | `ender-zoology` | v21.1.4-1.21.1-NeoForge | CC0-1.0 | Fallen Knights, Wither Witches, Dire Wolves; Hunting Bow and its enchantments cut (fauna family) |
| Alex's Mobs Continued | `alexs-mobs-continued` | 2.3.0+1.21.1-neoforge | GPL-3.0-only | The unofficial 1.21.1 continuation of Alex's Mobs (89 mobs). The Void Worm is a mid-boss or switched off |
| Naturalist | `naturalist` | 2.0.7 (neoforge-1.21.1) | Custom (Starfish Studios) | 47 wild animals (Ian, 2026-11-29: take both it and Alex's). Ten duplicate spawns are removed and the capture net is cut (`docs/progression/families/fauna.md`) |
| Mobs of Mythology | `mobs-of-mythology` | 3.1.0 | ARR | Eight mythic mobs (Ian, 2026-11-29), wired in the fauna ledger with Systema names: Sporeling (Act 0), Chupacabra and Kobold (1), Kobold Warrior and Pegasus (2), Drake, Basilisk and the Automaton of its mountain ruins (3). The Automaton's bronze folds into the pack's bronze and its copper-and-iron bronze recipe is cut; the Kobold Spear is cut (gear rule) and Kobold Warriors drop copper coins for emeralds (#604). Each has a bestiary page with lore, behaviour and Systema weaknesses; the Sporeling fits a cage. Needs AzureLib and SmartBrainLib |
| Species | `species` | 4.1 | ARR | 20 fictional mobs (Ian, 2026-11-29): prehistoric hatchlings (Goober, Cruncher, Springling, Mammutilation), Wraptor, Birt, Limpet, Treeper, Flamingo, hangers, Ghoul, Wicked, Quake, Spectre. All named in the Systema. Fauna family, wave 3 (`docs/progression/families/fauna.md`): Crankbow, Harpoon, Ricoshield and Spectralibur cut by the gear rule, their verbs back as Tinkers' reflecting and grapple modifiers; Wicked Mask a worn disguise; Youth Potion at Act 3; limpet ores off. Chamber reward hook #644 |

## Terraria wave

Added 2026-11-29 from Part 8 of `docs/inspiration/2026-11-29-games-and-mods.md` (ideas from Terraria mods).

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Enhanced Celestials 2 (Core, Default Lunar Events, Shader Support) | `enhanced-celestials-2-core`, `enhanced-celestials-2-default-lunar-events`, `enhanced-celestials-2-shader-support` (client) | 2.0.3.4, 2.0.1.4, 2.0.0.4 | LGPL-3.0-only | Lunar events; replaced Enhanced Celestials 6.0.2.6 on 2026-11-30 (Ian: OK to update), which opened an "EC2 is now available" screen on every world join. Shader Support needs Iris and Sodium (both pinned). Exile Core adds three quiet nights (Moth Night, Glow Tide, Aurora: fewer monsters, more critters; #458). Its own blood and harvest moons stay until the boot test. The blue moon's chest luck (diamonds, enchanted gear at any act) is emptied; fit against invasions, crops and the action bar: #613 |
| Exposure | `exposure` | 1.9.21 | MIT | Cameras and photographs. A photo of a room carries its survey, which the Builder judges for commissions (#459) |
| Ding | `ding` | 1.5.0 | LGPL-3.0-only | Ian, 2026-11-29. A sound when the game reaches the main menu, joins a server or finishes reloading resources: a long modded load tells you it's done. Client only; needs iChunUtil |
| Effect Timer Plus | `effecttimerplus` | 2.2.7+1.21 | LGPL-3.0-only | Client only (Ian, 2026-11-29). Countdown and potency on status effect icons. Kept as shipped (#608, DESIGN-CALLS); its overlay against the UI kit is #592 |

## World generation

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Tectonic | `tectonic` | 3.0.28-neoforge-21.1 | MIT | Default preset (#40) |
| Lithostitched | `lithostitched` | 1.8.1-neoforge-21.1 | MIT |  |
| Terralith | `terralith` | 2.6.2 | LicenseRef-Stardust-Labs-License | Its structures, recipe changes and welcome message off (`pack/config/terralith.json`, #40) |
| TerraBlender | `terrablender` | 4.1.0.8 (beta) | LGPL-3.0-only |  |
| Incendium Legacy | `incendium` | 5.4.4 (alpha) | LicenseRef-Stardust-Labs-License | Alpha build. Brings its own weapons: convert or cut per the gear rule |
| Amplified Nether | `amplified-nether` | 1.2.16 | LicenseRef-Stardust-Labs-License |  |
| Nullscape | `nullscape` | 1.2.14 | LicenseRef-Stardust-Labs-License |  |
| Dynamic Trees | `dynamictrees` | 1.7.2 | MIT |  |
| Dynamic Trees Plus | `dynamictreesplus` | 1.3.2 | MIT |  |
| Dynamic Trees - Terralith | `dynamic-trees-terralith` | 1.3.0 | MIT |  |
| Dynamic Trees - Quark | `dynamic-trees-quark` | 2.6.1 | MIT |  |
| Serene Seasons | `serene-seasons` | 10.1.0.9 (beta) | LicenseRef-All-Rights-Reserved | Climate layer with Exile Core |
| Snow Under Trees | `snow-under-trees` | 1.7 | MIT | Server logic, pinned on both sides (#879). Snow settles under trees too: at world generation in snowy biomes, and on random ticks while it snows. With Serene Seasons it follows the season (snow in winter where Serene Seasons makes it cold, melting by its melt chance) and honours its biome blacklist; Dynamic Trees canopies are found by its own ground finder. Config checked, defaults kept (`snowundertrees` common config: biome feature on, snowing on, no filtered biomes). Its live half keys off vanilla's world-wide rain, which Weather, Storms & Tornadoes seldom sets (#510), so in play it is mostly the generated snow |
| Autumnity | `autumnity` | 1.21.1-6.0.1 | LicenseRef-Abnormals-License | Maple forests and pumpkin fields (Ian, 2026-11-29): biomes placed in the ring layout, maple as a full wood family, foods in Exile Core's food table, snails and turkeys in the bestiary. Needs Blueprint. Ledger family `nature` |
| Immersive Weathering: Renewed | `immersive-weather-renewed` | V1.0.4-NeoForge (beta) | LGPL-3.0-only | **Pre-release**, a community port of MehVahdJukaar's Immersive Weathering (the original has no NeoForge 1.21.1 build). Moss, cracks, rust, bark, leaf piles, frost and soot, extended to every fitting block family in the pack, not only vanilla's (Ian, 2026-11-29: "weave this through ALL the content"). Needs Moonlight. Ledger family `weathering` |
| Additional Structures | `additional-structures` | v.6.3.2 | LicenseRef-ARR-Expanded | Both sides (Ian, 2026-11-29). 200+ overworld structures. Owes the worldgen rule's Exile Lens tour, spacing against YUNG's, the Commons pools and Dungeons and Taverns, adopted names and remapped loot (#589) |
| Underground Bunkers | `underground-bunkers` | 1.0.4 | ARR | Both sides (Ian, 2026-12-01). One buried jigsaw dungeon at y -20, adopted as the Artificer **Buried Vault** (verb: a vault to break into: spawner rooms, TNT traps, lever doors). Act 3, held to the Frontier ring and out (`rings/structures.json`, #618), thinned to 48/24 chunks, black concrete out of its palette, loot rebuilt by structure_loot.py (Act 3, treasure Act 4; no gear, diamonds or emeralds; rerun once the jar is in pack-run). Its manifest declares Minecraft `[1.21,1.21.1)`: load, tour and loot checks #1466 (`docs/progression/design-calls-mod-wave-1201-a.md`) |
| Seamless Ores | `seamless-ores` | 6.1.0 | PolyForm-Shield-1.0.0 | Ian's "Universal Ores" (card, 2026-12-08): ore wears the stone it sits in. Look only (#2878): `config/seamlessores.json` turns off every key that moves ore (geology, lush and sulfur caves, cinnabar, basalt, blackstone) and the hosts and ores the pack cut; variants hidden, their smelting removed (ledger `seamless-ores.csv`). Variants miss the base ore's act gate and name until the alias hook: #3066 |
| The Roads More Travelled | `the-roads-more-travelled` | 0.6 | CC-BY-NC-4.0 | Both sides (Ian, 2026-12-08). Ground wears into paths where feet pass; worn ground counts as road for Via Romana charting (TRMT ships the tag itself) and `exile_core:roads`. Charted roads keep their wear (exile_compat `trmt.ChartedRoadHoldsMixin`), and peddlers, wayfarers and wanderers wear their routes (`config/trmt.json`; #2887) |

## Tech: late tier and space

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Oritech | `oritech` | 1.2.14 | CC-BY-4.0 | Upstream 1.2.15 for compat; our fork in mods/oritech replaces it (#8) |
| Nuclear Science | `nuclear-science` | 1.21.1-0.9.4 | LicenseRef-AURILISDEV-LICENSE-1.0.2 (pack use allowed with credit to Sebastian Siljuholtet Johansen and a link to https://modrinth.com/mod/nuclear-science) | Both sides (Ian, 2026-12-08: "one extension of the chemistry system"; by card the radiochemistry branch). Kept: heavy-water extractor, radioactive processor, iodine tablets, decontamination foam, fallout scrubber, irradiated ground, lead-lined blocks; reactors, accelerator, hazmat and its radiation cut or merged (HBM port, Oritech, Exile Core). docs/progression/nuclear-science.md, #2889 |
| Electrodynamics | `electrodynamics` | 1.21.1-1.1.1 | LicenseRef-AURILISDEV-LICENSE-1.0.2 (credit as above; https://modrinth.com/mod/electrodynamics) | Library for Nuclear Science, every item hidden and cut; its 19 ores off in `config/electrodynamics-common.toml` (the globe's ore table owns ore; #2889) |
| Voltaic | `voltaic` | 1.21.1-1.2.2 | LicenseRef-AURILISDEV-LICENSE-1.0.2 (credit as above; https://modrinth.com/mod/voltaic) | API under Electrodynamics and Nuclear Science |
| HBM's Nuclear Tech (our port) | — (built from `mods/hbm-ntm`) | 0.1.0 (upstream d45f587, Forge 1.7.10) | LGPL-3.0-only | Both sides. Ported to 1.21.1 and trimmed to the plan's keep list (docs/plans/hbm-port.md, #2492); its source is public in this repository, as the LGPL asks. Slice 1 (#2523): yellowcake, HF, UF6 by grade, enriched and depleted uranium; enrichment in Oritech's centrifuge; FORK.md |
| Create Cosmonautics | `create-cosmonatics` | 26.08.307 (beta) | GPL-3.0-or-later | Rockets on Sable; its titanium ore is the pack's titanium (Act 8). Back 2026-11-29 (Ian) |
| CC: Tweaked | `cc-tweaked` | 1.122.0 (beta) | CCPL / MPL-2.0 | Lua computers at Act 3, turtles and the colour tier at Act 4; reads and drives Create through Create's own peripherals; redstone output needs power (`computers` family, #534) |
| CC:C Bridge | `cccbridge` | 1.7.3 | Apache-2.0 | Ian, 2026-11-29: the Animatronic (Lua poses a puppet) and the Target block (Lua reads a Display Link). Source block (Create 6 does it), RedRouter (redstone without power, #534) and Scroller Pane cut. Act 3 |

## Create

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Create | `create` | 6.0.10+mc1.21.1 | LicenseRef-Create-Mod-License |  |

## Create addons: power

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Create Crafts & Additions | `createaddition` | neoforge-1.21.1-1.7.2 | MIT |  |
| Immersive Engineering | `immersiveengineering` | 12.4.2-194 | LicenseRef-Blus-License-of-Common-Sense | Acts 3 to 6 (Ian, 2026-11-29, #329): overhead wire (LV 3, MV 4, HV 9 with aluminum), treated wood, the coke oven and blast furnace (the one steel, Act 4), core samples and the excavator (finite veins, Act 6). Every other machine, its guns, tools, armour, logistics, hemp and fluids are cut; its metals merge into the pack's (ledger family `immersive-engineering`, #796). Recipe dedup is #797 |
| Create: Diesel Generators | `create-diesel-generators` | 1.21.1-1.3.16 | MIT |  |
| Create Horse Power | `create-horse-power` | mc1.21.1-1.1.0 | MIT | The Horse Crank, Act 1: a leashed draft animal walking a path turns a shaft (donkeys, mules and llamas too, `pack/config/createhorsepower-server.toml`). Modrinth lists JEI as required, but its `neoforge.mods.toml` (tag mc1.21.1-1.1.0) requires only Create and it has no JEI plugin; JEI is in the pack anyway, headless under the Ledger (#1758) |

## Create addons: processing and materials

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Create: TFMG Community Edition | `tfmg-community-edition` | 1.3.3a | LicenseRef-MIT-NON-AI | Replaces TFMG 1.2.0 (same mod id): Power Grid needs TFMG 1.3.x, Bits 'n' Bobs refuses TFMG <= 1.2.2 (BOOT-TEST.md) |
| Alloyed | `create-alloyed` | 3.0.7+1.21.1-neoforge | MIT |  |
| Create Mechanical Extruder | `create-mechanical-extruder` | 1.21.1-2.2.2-6.0.10 | LGPL-3.0-only |  |
| Create: Diamond & Factory | `create-diamond-factory` | 1.0.2 | LicenseRef-Academic-Free-License-v3.0 |  |
| Create: Biomass | `create-biomass` | 1.0.1 | LicenseRef-All-Rights-Reserved |  |
| Create: Dreams & Desires | `create-dreams-and-desires` | 2.3a-BETA | LicenseRef-MIT-Code-AND-ARR-Art |  |
| Create: Ultimate Factory | `create-ultimate-factory` | 2.2.4 | LicenseRef-All-Rights-Reserved |  |
| Create Cobblestone | `create-cobblestone` | 1.5.1+neoforge-1.21.1-160 | CC0-1.0 | Kept as is (Ian, 2026-11-28): the cobblestone generator is fine |
| Create: Enchantment Industry | `create-enchantment-industry` | 2.4.2 | LGPL-3.0-or-later |  |
| Create: Molten Metals - Neoforged | `create-molten-metals-neoforged` | 1.0.1 | GPL-3.0 | Ian, 2026-12-01: "compatible with all metals; tinkers". Create's melt and pour for 30 metals on Tinkers' fluids at 90 mB an ingot: a mixer melts ingots, nuggets and blocks (heated, superheated from Act 4); a spout fills the iron ingot mold; fan splashing quenches it. One filled mold for every metal (`exile_tinkers:filled_ingot_mold`). The port's 14 fluids, all its recipes, 28 per-metal molds, ceramic molds and slag are cut; no raw-ore melting, no fluid alloying. Calls: design-calls-mod-wave-1201-d.md; #1493, #1494 |

## Create addons: kinetics and logistics

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Create: Connected | `create-connected` | 1.3.4-mc1.21.1 | AGPL-3.0-or-later |  |
| Create: Gears n' Kinetics | `gears-n-kinetics` | 1.0m | LicenseRef-All-Rights-Reserved |  |
| Petrol's Parts | `petrols-parts` | 1.21.1-1.3.8 | LicenseRef-All-Rights-Reserved |  |
| Create Encased | `create-encased` | 1.21.1-1.10.1-fix1 | MIT |  |
| Create: Mobile Packages | `create-mobile-packages` | 1.21.1-0.7.8 | MIT |  |
| Create: Frogport Reworked | `create-frogport-reworked` | 1.0.1 | LicenseRef-All-Rights-Reserved |  |
| Create: Pattern Schematics | `create-pattern-schematics` | 2.0.10 | MIT |  |
| Create: SchematicChecker | `createschematicchecker` | 1.21.1-3.30.63-6.0-neoforge | GPL-3.0-only |  |
| Create Smart Bounds | `create-smart-bounds` | 1.0.0 | MIT |  |
| Create: Extended Wrenches | `extended-wrenches` | 2.0.2 | MIT |  |
| Create: Misc and Things | `create-misc-and-things` | 4.1.1 | CC-BY-ND-4.0 |  |

## Create addons: vehicles, flight and trains

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| AstikorCarts Redux | `astikorcarts-redux` | 1.2.4 | MIT | Act 1 animal-drawn supply and animal carts, plows and other farm vehicles (#335) |
| Via Romana | `via-romana` | 2.2.3 | LicenseRef-Responsive-Source-License (modpack use allowed from official sources) | The road system: charted roads, signpost fast travel; towns' roads are charted onto it and traders walk them (Ian, 1 Dec 2026) |
| Horseman | `horseman` | 1.5.13 (NeoForge 1.21.1) | MIT | Riding fixes: hitch to a fence with a lead, a saddled horse stays where you left it, swimming, boats. Its Copper Horn is the Herder's whistle: binding a horse needs the Training perk (Core `exile/perk_uses/horseman.json`); hotbar error text off (`pack/config/horseman-server.toml`, #337) |
| Create Aeronautics | `create-aeronautics` | 1.3.3+mc1.21.1 | LicenseRef-Simulated-Project-License | Ships, propellers and the Eco-style work vehicles (#381). Back 2026-11-29 (Ian) |
| Sable | `sable` | 2.0.6+mc1.21.1 | LicenseRef-PolyForm-Shield-License-1.0.0 | Aeronautics' physics. One substep per tick (`pack/config/sable-server.toml`); `exile_compat` skips the step in a dimension with nothing to simulate (#203) |
| Aeronautics Player Tilt | `aero-player-tilt` | 0.3.2 | CC-BY-ND-4.0 | Both sides (Ian's link, 2026-11-30). Players, mobs and items on a banking Sable ship lean with its deck, hitboxes too. Needs Camera Sync. Fall mode and comfort checked in #1055. Ledger: vehicles |
| Aeronautics Camera Sync | `aero_cam_sync` | 1.4.0 | CC-BY-ND-4.0 | Both sides; Player Tilt requires it. Your camera and aim turn with the deck you stand on, as Train Perspective does on a train. No content (matrix: excluded) |
| Create: Deep Seas | `create-deep-seas` | 3.4.8 (beta) | LicenseRef-All-Rights-Reserved | **On trial** (Ian's card, 2026-12-05, #2367). Submarines and sealed hulls on Aeronautics and Sable: sealed rooms (#1075) and underwater travel (#868) if a hull seals and holds air. Needs Aeronautics, Sable, Create and Sodium, all pinned. Kept or cut at the next boot with the reason here; Cosmonautics: Deep Air only with it |
| Create: Aeroworks | `create-aeroworks` | 1.5.0 | LicenseRef-Create-Aeroworks-License | Ian, 2026-11-29: the gyroscope (holds a ship level on rotation), servos, joystick and the control desk with lever, button, pedal, wheel, yoke and throttle modules on redstone links. Act 4, Engineering 22 |
| Create: Ballast | `create-ballast` | 0.1.1 | LicenseRef-All-Rights-Reserved |  |
| Create Jetpack | `create-jetpack` | 5.2.1 | LicenseRef-Custom |  |
| Steam 'n' Rails Neoforge | `create-steam-n-rails-1.21.1` | 0.2.1+neoforge-mc1.21.1 | LGPL-3.0-or-later | Unofficial 1.21.1 port; test first |
| Create: Hypertubes | `hypertube` | 0.6.1 | Apache-2.0 | Both sides (Ian's list, 2026-11-29). Ride a powered glass tube between entrances in a base, from Act 3 (brass, Engineering 15). Trains stay the long haul. In active development upstream (docs/progression/design-calls-mod-wave-1129d.md) |
| Create: Train Perspective | `create-train-perspective` | 1.1.1 | MIT | Client only (#883). The camera leans and turns with the train you ride, first and third person. No content; defaults kept. Expected fps cost in `BOOT-TEST.md` (fps budget table) |
| Create Train Parts | `create-train-parts` | 0.6.1 | MIT |  |
| Create: Bells & Whistles | `bellsandwhistles` | v0.4.7-1.21.1 | GPL-3.0-or-later |  |
| Create: Blocks & Bogies | `blocks-bogies` | 1.0.8-1.21.1 | LGPL-3.0-only |  |
| Create: Track Map (UNOFFICIAL FORK) | `create-track-map-unofficial-fork` | 2.1+1.21.1-neoforge | MIT |  |
| Create Railways Navigator | `create-railways-navigator` | 0.10.1-beta+1.21.1-neoforge (beta) | LGPL-3.0-or-later |  |
| Create: Pantographs & Wires | `create-pantographs-and-wires` | 1.21.1-beta-0.2.3-C6 (beta) | GPL-3.0-or-later |  |

## Create addons: weapons and gear (gear reshaped to Tinkers)

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Create Big Cannons | `create-big-cannons` | 5.11.7 | LicenseRef-Create-Big-Cannons-License |  |
| Create Guardian Beam Defense | `create-guardian-beam-defense` | 1.3.7.1b-1.21.1 (beta) | AGPL-3.0-only |  |
| Create Goggles | `create-goggles` | 6.1.1 (beta) | MIT | Goggles become a Tinkers helmet modifier |

## Guns (put together on the Tinkers assembly bench; docs/guns-and-brewing.md)

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Iron's Arms 'n Artifice | `irons-artifice` | 1.21.1-1.2.0 | LicenseRef-All-Rights-Reserved | Hand guns, black powder to clockwork (Acts 1-5). Guns come from the bench (Exile Tinkers gun plans), modifiers are seated at the gunsmith's vise; its G menu is refused server-side; hats cut (gear rule). Needs Geckolib and Iron's Lib |
| Create: Gunsmithing | `cgs` | 1.4.9 | GPL-2.0-or-later | Create-driven heavy guns: nailgun, gatling, blazegun, launcher (Acts 3-5); flintlock, revolver, shotgun and hammer cut; ores and worldgen off, materials merged; attachments at the vise (every gun's attachment screen off) |
| NTGL | `ntgl` | 1.21.1-3.2.0 | LGPL-2.1-or-later | Create: Gunsmithing's gun runtime; its workbench and example guns cut |

## Warfare (base defence; docs/warfare.md)

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Superb Warfare | `superb-warfare` | 0.8.9.2-hotfix | GPL-3.0-only | Barbed wire (1); sandbags, dragon teeth, claymore, C4 (3); mortar, rocket battery (4); TOW (5); CIWS (7, shoots down incoming fire); Wave-Force (9); every vehicle (9-10). Cut: hand guns, perks (become vise modifiers), naval guns, laser tower (Guardian Beam), EDD, radar, anti-tank mines, ores, motors (merged), gear. Needs Kotlin for Forge |

## Create addons: building, decor and food

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Create Deco | `create-deco` | 2.1.3 | MIT |  |
| Create: Design n' Decor | `create-design-n-decor` | 2.2b | LicenseRef-MIT-Code-AND-ARR-Art |  |
| Create: Copycats+ | `copycats` | 3.0.11+mc.1.21.1-neoforge | LicenseRef-All-Rights-Reserved |  |
| Create: Bits 'n' Bobs | `create-bits-n-bobs` | 2.3.5 | MIT |  |
| Create: Integrated Farming | `create-integrated-farming` | 1.4.4 | LGPL-3.0-only | The Fishing tab's trawler (#352, Act 3): keep the fishing net and the roosts, hide the lava net and vacuum harvester (rows in `docs/progression/ledger/fishing.csv`); the net should catch only river fish (no `exile_core:fishing/<water>` tag). A machine, so it trains nothing. Needs Create and Create: Dragons Plus |
| Create: Numismatics | `numismatics` | 1.1.0+neoforge-mc1.21.1 | LGPL-3.0 | Back 2026-11-29 for its machines on the four coins (#507): Exile Compat's bridge; its own coins hidden |
| Create: Interiors | `interiors` | 0.6.1 | GPL-3.0-or-later |  |
| Create: Framed | `create-framed` | 1.8.2+1.21.1 | MIT |  |
| Create: Garnished | `create-garnished` | 2.1.9.2+1.21.1-neoforged | MIT |  |
| Delightful Creators | `delightful-creators` | 1.2.1 | CC0-1.0 | Both sides (Ian's list, 2026-11-29). The Act 3 Create rung of Farmer's Delight: soups as mixer fluids, dishes by sequenced assembly, the mechanical cutter for the board's cuts. Its cider and hot cocoa fluids are cut for Garnished's and Confectionery's. It also adds mixer versions of pot recipes at load: EMI check at #632 (docs/progression/design-calls-mod-wave-1129d.md) |
| Create Confectionery | `create-confectionery` | 1.1.3.b | MIT |  |
| Create Cafe | `create-cafe` | 1.4.3 | GPL-2.0-only |  |

## Building and furniture

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Mannequins | `mannequins` | 3.0.0-rc.1 (release candidate) | GPL-3.0 | **On trial** (#886). A poseable mannequin (planks, sticks, smooth stone slab) and its stone look, the statue: Tinkers armour and held items on show at home and in the museum, posed in an editor screen, and a training dummy that sways when struck. A block entity: its `mannequins:dummy` entity is a client-side render stand-in, never spawned on the server, so striking it trains no skill and drops no XP. The armour stand stays until the trial ends. Ledger: decor |
| Banner Flags | `banner-flags` | 3.1 | ARR (Modrinth data pack, NeoForge jar) | Both sides (#880). A banner placed sneaking on a fence, wall, pane, bar, chain, lightning rod or bamboo flies as a waving flag (item displays and functions, no items): the hunt banners fly over a town (#299). The Gurkis tip advancements are hidden by `datapacks/exile-progression/data/gurkis/`; its trigger advancements stay. Its tick function scans item displays every 7 ticks: watch MSPT in a town full of flags (#672). Ledger: decor |
| Fairy Lighting | `fairy-lighting` | 8.0.16 | MIT | Both sides (#878). Festival decor: light strings, pennant and letter bunting, garlands and tinsel strung between two fasteners, for festival halls and the Harvest Moon feast. Act 1 (iron, gold nuggets, string; glowstone only makes a light twinkle). Its lanterns place as lamps too, looks beside Macaw's lamps; its creative-only ladder hidden. Check long strings' fps cost at #672. Ledger: decor |
| Chalk | `chalk-mod` | 2.0.4 | MIT | Both sides (#877). Marks, arrows and symbols on any block face, glowing with glow ink: notes friends leave each other (idea 11). Act 0: one stick from calcite or the Wake's chalk stone in the grid (our recipe), dyed by any dye; the chalk box carries eight. Create-cardboard box recipe off; coloured 1.x sticks hidden. Ledger: decor |
| Supplementaries | `supplementaries` | 1.21.1-4.1.4 | LicenseRef-Supplementaries-Team-License | Sacks, safes, cannon, slingshot, globe and redstone cut by config |
| Bedspreads | `bedspreads` | 7.0.0+1.21.1 | LGPL-3.0-or-later | Both sides (Ian's list, 2026-11-29). A banner's pattern laid over a bed in the grid, taken back by crafting the bed alone |
| Amendments | `amendments` | 1.21-2.3.1 | LicenseRef-Supplementaries-Team-License-1.1 |  |
| Quark | `quark` | 4.1-489 | CC-BY-NC-SA-3.0 | Most modules off; keep building blocks and small world touches |
| Every Compat (Wood Good) | `every-compat` | 1.21-2.11.62 | ? | Every wood gets every wood block in every mod (#88); needs Moonlight. 8 GB budget (#1047): no Chipped modules and no Quark posts for modded woods (`everycomp-hazardous.toml`), generated assets cached on disk (`CACHED`) |
| Chipped | `chipped` | 4.0.2 | ARR | Basis for chisel decoration; its bench screens are an allowed menu (Ian). Variants for our woods and stones (#91) |
| Handcrafted | `handcrafted` | 4.0.3 | LicenseRef-Terrarium-Licence | The pack's first furniture mod: every piece is gated in `exile/progression/decor.json` (carpentry bench, masonry table, loom) and scored in `exile/furniture/handcrafted.json`; trims score as plain blocks. Macaw's covers only the pieces it lacks. Furniture tiers are checked against unlock acts by `tools/progression/check_furniture.py` |
| Macaw's Furniture | `macaws-furniture` | 3.4.1 | LicenseRef-All-Rights-Reserved | ARR; private fork allowed if needed |
| FramedBlocks | `framedblocks` | 10.6.3 | LGPL-3.0-only |  |
| Macaw's Roofs | `macaws-roofs` | 2.3.2 | LicenseRef-All-Rights-Reserved | Roofs, gutters and awnings for every vanilla wood and many stones (#320); Every Compat adds roofs for modded woods. ARR: modpack use allowed with credit and a link to its Modrinth page. Thatch roofs take `#c:thatch` (Quark's) |
| Stoneworks | `stoneworks` | v21.1.0-1.21.1-NeoForge | MPL-2.0 | Cobbled, bricks, tiles, pillars, shingles, pavers and plates for every vanilla stone, from the stonecutter (#320). Where a block already in the pack shares a name (Quark's bricks, Create's pillars, Bits 'n' Bobs and Supplementaries tiles), Stoneworks' copy is hidden; its blocks join each stone's Chipped group; needs Puzzles Lib |
| Macaw's Windows | `macaws-windows` | 2.4.2 | LicenseRef-All-Rights-Reserved | Every Macaw's mod is in (Ian, 2026-11-29). Same ARR terms as Roofs: credit and a link. Not yet in the decor ledger (#570) |
| Macaw's Fences and Walls | `macaws-fences-and-walls` | 1.2.1 | LicenseRef-All-Rights-Reserved | Ledger and overlap with Diagonal Fences/Walls: #570 |
| Macaw's Bridges | `macaws-bridges` | 3.1.2 | LicenseRef-All-Rights-Reserved | Ledger: #570 |
| Macaw's Doors | `macaws-doors` | 1.1.5 | LicenseRef-All-Rights-Reserved | Ledger: #570 |
| Macaw's Trapdoors | `macaws-trapdoors` | 1.1.5 | LicenseRef-All-Rights-Reserved | Ledger: #570 |
| Macaw's Stairs | `macaws-stairs` | 1.0.2 | LicenseRef-All-Rights-Reserved | Stairs and balconies. Ledger: #570 |
| Macaw's Paths and Pavings | `macaws-paths-and-pavings` | 1.1.1 | LicenseRef-All-Rights-Reserved | Ledger and overlap with Stoneworks pavers: #570 |
| Macaw's Lights and Lamps | `macaws-lights-and-lamps` | 1.1.5 | LicenseRef-All-Rights-Reserved | Ledger and furniture scoring: #570 |
| Macaw's Paintings | `macaws-paintings` | 1.1.0 | LicenseRef-All-Rights-Reserved | Ledger: #570 |
| Macaw's Holidays | `macaws-holidays` | 1.1.2 | LicenseRef-All-Rights-Reserved | Seasonal decor. Ledger: #570 |
| Block Runner | `block-runner` | v21.1.2-1.21.1-NeoForge | MPL-2.0 | Both sides (Ian, 2026-11-29). Walking speed by block: roads are faster by job, never by look (paths quick, pavings and pavers slightly quick), in `datapacks/exile-progression/data/blockrunner/` from `looks.json` (#615) |
| Double Doors | `double-doors` | 7.5 | LicenseRef-All-Rights-Reserved | Both sides (Ian, 2026-11-29). A pair of doors, gates or trapdoors opens together. Needs Collective. Client check: #571 |
| Trading Post | `trading-post` | v21.1.1-1.21.1-NeoForge | MPL-2.0 | Both sides (Ian, 2026-11-29). One block that trades with every merchant within 24 blocks. In this pack those are Commons townspeople, who keep shop for their trade at their town market's prices in coins (`world/TownShop`), and Legends' road peddlers at the square. Paid from the purse like any trade window. Needs Puzzles Lib |
| Dusty Decorations | `dusty-decorations` | 2.3.2 | MIT | Port and market decor (Ian, 2026-11-29). Needs GeckoLib. Duplicate pieces are Chipped looks of a crafted base (`looks.json`); rope, books, pans, cutting boards and gold coin piles hidden or cut; seaglass and marine fossils generate. Furniture in `furniture/dustydecorations.json`; follow-ups #667 |
| Decocraft | `decocraft` | 3.0.11 | LicenseRef-All-Rights-Reserved | The ornament catalogue (Ian, 2026-11-29): 3,527 pieces from the Decobench, priced in Raw Material and dye; the Decomposer burns coal to break dirt, stone and wood into Raw Material. Act 1 (the bench's iron). Recipes on pack tags; furniture in `furniture/decocraft.json`; its bundled Essential button hidden by `config/essential-mod-partner/hide_buttons.txt`. ARR: config and data only. Follow-ups #758 |

## Body, movement, combat, food

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| FIrst Aid New | `first-aid-new` | 1.3.6+neoforge1.21.1 | GPL-3.0-only | Per-limb health |
| ParCool! | `parcool` | 1.21.1-4.0.2.0 | LGPL-3.0-only | Base for the Agility skill |
| ParcoolXSable | `parcoolxsable` | 1.21.1-1.2.0 | LGPL-3.0-only | Both sides (Ian's link, 2026-11-30). ParCool's moves on Sable ships: wall run, wall jump, ledge grab, vault, mast and chain climbing, on a banking hull. Without it ParCool sees a ship as air. Built for ParCool 4.0.0.2 (we run 4.0.2.0; unmatched hooks drop a move, not the game): boot check #1055. Ledger: gear |
| Paragliders | `paragliders` | 21.1.5 | GPL-3.0-or-later | The one glider from Act 0, made at the loom (Tailoring); rides updrafts from every heat source in the pack and Create fans (`data/paraglider/paraglider/wind_sources/`). One stamina wheel: Paraglider and ParCool both spend Exile Core's stamina meter (compat/movement), so Agility's discount covers them. Spirit Orbs from the pack's dungeons and bosses. Replaces the Create Ornithopter Glider (Ian, 2026-11-29) |
| Jump Over Fences | `jump-over-fences` | 1.6.1 | MIT | Both sides (Ian, 2026-11-29). Players hop fences and walls with a plain jump, earned at Agility 10 (Ian; Exile Core's `FENCE_HOP` move, #670). Animals, townsfolk and invaders still can't, so pens and walls hold. ParCool's vault is for sprinting over low cover; this is a standing hop (#647) |
| Better Combat | `better-combat` | 2.4.0+1.21.1-neoforge | LicenseRef-All-Rights-Reserved | Kept (#39): the one melee feel. Every Tinkers weapon gets a swing pattern from `datapacks/exile-progression/data/tconstruct/weapon_attributes/` (sword, dagger, cleaver, axes, hammer, kama, scythe, javelin, war pick, battlesign, swasher; vein hammer cut), and Blades, Blunt and Polearms train on its hits (`gear.csv`). Feel check rides #632 |
| GraveStone Mod | `gravestone-mod` | neoforge-1.21.1-1.0.40 | LicenseRef-All-Rights-Reserved | Kept (#39) over death costing calories and durability: the pack's one keep-your-stuff rule. Your full inventory and half your purse (rounded up) wait in a grave where you fell (docs/decisions.md, coins); Twilight's charms of keeping, Botania's Resolute Ivy and the Everlasting Upgrade are cut to it. The ghost stays off (its default, `spawn_ghost = false`) |
| RightClickHarvest | `rightclickharvest` | 4.7.2+1.21.1 | MIT | Right-click harvest and replant; Farming XP and soil rules; Quark's Simple Harvest off (#101) |
| Tide (our fork) | — (built from `mods/tide`) | 2.1.1 (upstream 876b95f) | MPL-2.0 | The one fishing engine (#322): catch tables by biome, depth, weather, time and moon, lava and void fishing, the minigame. Fork adds catch gates (Fishing opens waters by level, Exile Core) and crate catches; journal off by config (Ledger page #350); needs Cloth Config. Ledger `fishing.csv` |
| Better Fishtanks | `better-fishtanks` | 1.4.2 | ARR | On trial at Act 4: a living fish tank (water or lava, decor, fish that breed when fed and lay eggs), the jar's next size. Takes Tide's fish and the pack's small water critters (`betterfishtanks:catchable_fish`); egg drops held to sea things by config; the aquarist villager is a Commons fisher. Needs MINT Lib (#873) |
| MINT Lib | `mint-lib` | 0.5.2 | ARR | Library for Better Fishtanks (#873) |
| Farmer's Delight | `farmers-delight` | 1.21.1-1.3.4 | MIT | Comfort and Nourishment cut by config |
| Ocean's Delight | `oceans-delight` | 1.0.4 | MIT | Farmer's Delight dishes from squid, guardians and the sea (Ian, 2026-11-29). Not yet in the food ledger (#577) |
| Fruits Delight | `fruits-delight` | 1.2.14+2 | LGPL-2.1-only | The orchard (Ian, 2026-11-29: "fruit trees / grafting are a want"). Twelve fruit trees, three bushes, hamimelon and pineapple; trees flower and fruit in their Serene Seasons season and are picked by hand. Grafting is the way to a tree: leaves drop no sapling, a sapling is a scion (sheared leaves) on a Dynamic Trees seed of its wood, bound with straw, at the workbench, Farming 10. Its apple tree and durian helmet are cut. Ledger: food (`fit_fruits_delight.py`). Bundles the L2 libraries (jar-in-jar) |
| Pam's HarvestCraft 2 - Crops | `pams-harvestcraft-2-crops` | NEOFORGE-1.21.1-1.0.9 | LicenseRef-All-Rights-Reserved | Every crop, deduplicated (Ian, 2026-12-07: "take them all, deduplicate"; #2494): 42 crops the pack lacked kept, 36 merged into the kept one through `c:crops`/`c:seeds` tags, its six gardens hidden for our wild garden (exile_wilderness, Farming XP) and its world generation off (`fit_harvestcraft.py`). By Pam (MatrexsVigil). ARR: modpack use allowed with credit; configs and data may change; no redistributing, renaming or reusing its art. Credited here, never in game |
| Pam's HarvestCraft 2 - Trees | `pams-harvestcraft-2-trees` | NEOFORGE-1.21.1-1.0.9 | LicenseRef-All-Rights-Reserved | Fruit trees settled per fruit (#2494): 21 kept and becoming Dynamic Trees species on a stock (#2522), 26 merged into Fruits Delight's, Garnished's nuts and others, spiderweb and paperbark cut. Its own trees stay wild until the species exist. By Pam (MatrexsVigil). ARR: modpack use allowed with credit; configs and data may change; no redistributing, renaming or reusing its art. Credited here, never in game |
| Pam's HarvestCraft 2 - Food Core | `pams-harvestcraft-2-food-core` | NEOFORGE-1.21.1-1.0.4 | LicenseRef-All-Rights-Reserved | Its dishes at the prep table where no Delight has the dish; 96 duplicates across Core and Extended cut into the kept one. Nine utensils kept as grid tools. By Pam (MatrexsVigil). ARR: modpack use allowed with credit; configs and data may change; no redistributing, renaming or reusing its art. Credited here, never in game |
| Pam's HarvestCraft 2 - Food Extended | `pams-harvestcraft-2-food-extended` | NEOFORGE-1.21.1-1.0.0 | LicenseRef-All-Rights-Reserved | The long dish list at Act 2, Cooking 10, nutrition from Exile Core's food data. Fantasy has no 1.21.1 build (#2520). By Pam (MatrexsVigil). ARR: modpack use allowed with credit; configs and data may change; no redistributing, renaming or reusing its art. Credited here, never in game |
| Rustic Delight | `rustic-delight` | 1.7.1 | MIT | Bell peppers in eight colours, pancakes and cheesecakes (Ian, 2026-11-29). Coffee (Create Cafe's job), cotton, calamari, emerald trades and potions are off by config (DESIGN-CALLS, food and camp). Food ledger and food rows at Act 1 from `fit_rusticdelight.py`; the pot is the one way to make its stacks (#605) |
| Healing Campfire | `healing-campfire` | 1.21.1-7.1 | ARR | Server only (Ian, 2026-11-29). Regeneration I within 6 blocks of a *lit* campfire, for players and passive mobs. Exile Core's campfires burn out and go out in rain, so the fuel is the price (`config/serilum/healingcampfire.json`). Needs Collective |
| Crops Love Rain | `crops-love-rain` | 3.2.2 | MIT | Server only (Ian, 2026-11-29). Crops under open rain grow faster. Kept as shipped as the wet side of the rainfall bands (#21); revisit with them so it doesn't stack with irrigation (#475) |
| Expanded Delight | `expanded-delight` | 0.1.4-neoforge (beta) | MIT | Farmer's Delight crops and dishes (cinnamon, peanuts, sweet potatoes, chili, juices) (Ian, 2026-11-29). Not yet in the ledger (#590) |
| Barbeque's Delight | `barbeques-delight-forge` | 1.3.0 | MIT | Grill, skewers and seasonings for Farmer's Delight (Ian, 2026-11-29). The grill is the pack's one grill, an Act 1 kitchen station; seasonings hidden (no recipes, and Core strips their effects). Food ledger and `foods/barbequesdelight.json` |
| Crabber's Delight | `crabbers-delight` | 1.3.1 | MIT | Crab traps, palm trees and seafood dishes for Farmer's Delight (Ian, 2026-11-29). Quark owns the crab, so its crab, claw and crab items are cut and its dishes take Quark's crab legs; the trap catches only shellfish by bait (Tide is the one fishing engine); lures, worms, notes, conch, pearls and fish plaque cut; palm wood kept (`pack/config/crabbersdelight-common.toml`; follow-ups #667) |
| Ube's Delight | `ubes-delight` | neoforge-1.21.1-0.4.15 | MIT | Filipino crops and dishes (ube, garlic, ginger, lemongrass; halo-halo, lumpia, pandesal, sisig) for Farmer's Delight, with a kalan stove and rolling pins (Ian, 2026-11-29). Jar-in-jar MidnightLib. Not yet in the food ledger (#598) |
| Miner's Delight | `miners-delight` | 1.4.5 | LicenseRef-All-Rights-Reserved | Cave cooking for Farmer's Delight: cave carrots, arthropod, bat and squid dishes, soups in copper cups, its own copper pot (Ian, 2026-11-29). Needs Lodestone. Not yet in the food ledger (#598) |
| Incubation | `incubation` | 1.21.1-5.0.2 | LicenseRef-Abnormals-License | Hay and twig nests that chickens lay in, egg crates, fried and scrambled eggs, village coops (Ian, 2026-11-29). Ian wants every bird to nest, not only chickens (#599). Its fried egg doubles Farmer's Delight's (#598). Needs Blueprint |
| Kaleidoscope Cookery | `kaleidoscope-cookery` | 1.7.0-neoforge+mc1.21.1 | CC-BY-NC-SA-4.0 | Pot, stove and wok cooking with East Asian dishes (Ian, 2026-11-29). Its cookware must become a kitchen station or fold into ours, since there is one kitchen (#590) |
| Immersive Armors | `immersive-armors` | 1.7.7+1.21.1 | GPL-3.0-only | Its ten sets come in as Exile Tinkers prefabs (rule 6, #1007, Ian 2026-11-30: "have immersive armors natively fit in"): Tinkers armor born with the set's gimmick, built on the assembly bench and drawn with this mod's models. Its own pieces are hidden and their recipes removed (`recipe_rules/immersive_armors.json`); they stay registered for the models. Divine is the first set |
| Immersive Melodies | `immersive-melodies` | 0.8.5+1.21.1 | GPL-3.0-only | Playable instruments with songs and animations, for the Bard (Ian, 2026-11-29). How they become the Bard's instruments: #576 |
| [Let's Do] Vinery | `lets-do-vinery` | 1.5.6 | LicenseRef-custom | Winemaking (Ian, 2026-11-29, lean fit). The Brewin' and Chewin' keg stays the fermenter; Vinery's barrel only makes and ages wine. Apple press hidden (one cider), winemaker trader and its trees off. Food rows, Cooking XP, Serene Seasons tags and decor in the furniture catalogue (#572) |
| Alex's Mobs Continued Delight | `alexs-mobs-continued-delight` | 1.0.1+1.21.1-neoforge | CC-BY-NC-ND-4.0 | Farmer's Delight dishes from Alex's Mobs drops; dishes from cut items get cut (#575) |
| Alex's Caves Continued Delight | `alexs-caves-continued-delight` | 1.0.0+1.21.1-neoforge | CC-BY-NC-ND-4.0 | Farmer's Delight cuts and dishes from cave foods (#575) |
| Brewin' And Chewin' | `brewin-and-chewin` | 4.5.0+1.21.1-neoforge | LicenseRef-All-Rights-Reserved | The keg: fermenting drinks, cheese and preserves (needs Farmer's Delight; jar-in-jar Greenhouse Config). Ledger family `brewing`; drinks are fluids through Exile Core's beverage table |
| Cultural Delights | `cultural-delights` | 0.19.8-1.21.1 | LicenseRef-All-Rights-Reserved | Farmer's Delight dishes and crops from around the world (Ian, 2026-11-29). Crops another mod already grows are merged into one; foods in Exile Core's food table, Cooking and Farming XP, Serene Seasons tags. Incompatible with Cook's Collection (not in the pack). Ledger family `food` |
| Colorful Hearts | `colorful-hearts` | 10.5.9 | MIT |  |
| Complicated Bees | `complicated-bees` | 1.21.1-3.6.2 | MIT | Upstream for now; private fork planned (#54) |
| Mystical Agriculture | `mystical-agriculture` | 8.0.29 | MIT | Resource crops from Act 7 (#332): star grit from a Nether Star is the way in; grades of grist on Acts 7-8; gear, souls, mob crops, ores and stat-tier machines cut; retextured and renamed by Exile Core |
| Mystical Agradditions | `mystical-agradditions` | 8.0.15 | MIT | Ian, 2026-11-29: Insanium, a sixth grist at Act 9 (four pure grist around a Prometheum ingot), grows the boss seeds (Nether Star, Dragon Egg, Gaia Spirit). Paxels kept (Ian), made from their grist's blocks. Coals, apples, ores, ingots, molten fluids cut; Draconium, Neutronium and Nitro crops hidden (mods absent) |
| Bok's Banging Butterflies | `boks-butterflies` | 7.10.12 | MIT on Modrinth; its jar's mods.toml says All Rights Reserved | Bug collecting (#314): net, bottled critters as decor 2, jar_catchable for Supplementaries jars; peacemaker lair loose of gear and XP (nature ledger) |
| Carry On | `carry-on` | 2.2.6 | LGPL-3.0-only | Blocks only (entity whitelist empty), Lootr containers forbidden; Construction gates the weight (#298) |
| Just Mob Heads | `just-mob-heads` | 1.21.1-9.7 | ARR | Random drops off (chance 0); heads drop every 50 kills as hunt trophies that ward towns (#299) |
| Seed Delight | `seed-delight` | 1.0.1 | GPL-3.0-only | Both sides (Ian's list, 2026-11-29). Rosehips, cherries and pinecones cut on Farmer's Delight's board, and about 25 jams, teas, pies and nut dishes. Its acorn is Critters and Companions', its sunflower seeds Spawn's, its pine nuts Alex's Caves'; its two pot wines are cut (the keg ferments). Cherries come off cherry leaves on the board, since its own leaf drop sits at a 1.20 path (docs/progression/design-calls-mod-wave-1129d.md) |
| Distracting Trims | `distracting-trims` | 21.1.1 | ARR | Both sides (Ian's list, 2026-11-29). A gold trim inlaid on Tinkers armour keeps piglins neutral, as gold armour would: gold's piglin role on the pack's real armour (rule 6). Tag `distractingtrims:distracts_piglins` holds gold only. Needs Bookshelf and Prickle |
| Drop the Meat | `dropthemeat` | 1.7.2 | MIT code; its art All Rights Reserved | Every animal is meat (Ian, 2026-12-01, "extend, of course"): vanilla animals keep its own meats; squid, frog, polar bear and golem meat off (their owners), trades off (config). Extended: every pack animal with no meat drop gives Alex's Mobs Delight's cut for its Systema class and order (56 animals); meats break into Farmer's Delight cuts. Calls: design-calls-mod-wave-1201-c.md (#1495) |
| Vampirism | `vampirism` | 1.21-1.10.13 | LGPL-3.0-only | Added 2026-12-08 (Ian). An affliction on any species, caught in play, never picked at creation (card): #2881. Verdict (ledger `afflictions.csv`): the mod owns the bitten body (blood, sun, forms); our Vampire skill owns progress (its skill points, tasks, minions, lord levels, village capture and player hunters off in `config/vampirism-*.toml`); bridge into Exile Core's forms #3056, local sun #3057, factions #3058, looks #3059, rites/brews/prefabs #3060, the Mother #3061, worldgen #3062 |
| Werewolves | `werewolves` | 1.21-2.0.3.3 | LGPL-3.0-only | Vampirism addon; the same affliction rule (#2881, ledger `afflictions.csv`). Its silver ore off (the globe's silver), tooth infection off (caught only by a bite), players can't pass it by biting; full moon on the local sky: #3057 |
| Burnt | `burnt-basic` | 1.10.5.4 | All Rights Reserved (jar licence; installed from Modrinth by packwiz) | Added 2026-12-08 (Ian). Fire leaves charred land that greens again (#2880, ledger `burnt.csv`); Exile Wildfires still starts the fires. Soot, flags, extinguisher and fire barrel cut; one generic char set for every wood; Burnt fires are `#exile_core:heat/fire`; tick radius trimmed in `config/burnt_basic.json`. Town losses, Dynamic Trees and the smoke detector: #3068 |

## Let's Do (satisfyu), 2026-11-29

Ian: "Let's pull in all the Let's Do mods." Every first-party Let's Do mod with a NeoForge 1.21.1 build, added as
upstream ships them; Vinery's row stays under food. Each still needs its fit pass against the pack's rules (one
fermenter, one fishing engine, one animal per mod, the furniture catalogue, worldgen rings), tracked by area: kitchen #579, drinks #580,
worldgen #581, fauna #582, decor #583, gear #584. Bakery, Brewery and Candlelight are the "Farm & Charm compat" lines, the only 1.21.1 builds
(the plain ones are Legacy, 1.20.1). NetherVinery has no 1.21.1 build. The community addons (Ninjdai's and others)
are not part of this set.

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| [Let's Do] Foundation | `lets-do-foundation` | 1.1.0-neoforge | ARR | The shared library (HUD panels, seats, storage, food, tooltips); needed by most of the set |
| [Let's Do] Farm & Charm | `lets-do-farm-charm` | 1.1.30 | Custom | Husbandry: feeding troughs, mincer, grains and fruit (planned in `docs/inspiration/2026-11-29-games-and-mods.md`). Its cooking pot and dishes against Farmer's Delight (#579) |
| [Let's Do] Bakery | `lets-do-bakery-farmcharm-compat` | 2.1.12 | Custom | Breads, cupcakes, cakes; placeable food. Food ledger and Cooking XP (#579) |
| [Let's Do] Brewery | `lets-do-brewery-farmcharm-compat` | 2.1.14 | Custom | Beer and pub food. Its brewing against the one fermenter (Brewin' and Chewin's keg) (#580) |
| [Let's Do] Candlelight | `lets-do-candlelight-farmcharm-compat` | 2.1.16 | Custom | Fine dining, cooking and table decor (#579) |
| [Let's Do] HerbalBrews | `lets-do-herbalbrews` | 1.1.4 | Custom | Tea, coffee, flasks. Against the keg and the beverage table (#580) |
| [Let's Do] Smoker | `lets-do-smoker` | 1.0.3 | Custom | Smoking station: wood kinds add saturation or effects to food (#579) |
| [Let's Do] Wok & Bowl | `lets-do-wok-bowl` | 1.0.1 | Custom | East Asian cooking: woks, steamers, sticky rice (#579) |
| [Let's Do] Meadow | `lets-do-meadow` | 1.4.11 | Custom | Meadow sub-biomes, water buffalo and other stock, cheese making (the fauna wave's second wave). Cheese against Brewin' and Chewin's (#580, #581, #582) |
| [Let's Do] BloomingNature | `lets-do-bloomingnature` | 1.1.13 | Custom | Overworld sub-biomes and plants through Biolith. Worldgen against the rings (#581) |
| [Let's Do] Alpine Whispers | `lets-do-alpine-whispers` | 1.0.4 | Custom | Alpine biomes, wildlife, trees, flowers and stone. Worldgen against the rings (#581, #582) |
| [Let's Do] WilderNature | `lets-do-wildernature` | 1.1.9 (beta, the only 1.21.1 build) | Custom | Wildlife, hunting, bounties and trophies. One animal, one mod (Naturalist) and Just Mob Heads' trophies (#582) |
| [Let's Do] Beachparty | `lets-do-beachparty` | 2.1.5 | Custom | Beach decor and cocktails. Its wear and floaties are cut; its Curios slots are taken off the player like every mod's (docs/accessories.md) (#584, #583) |
| [Let's Do] Camping | `lets-do-camping` | 2.1.7 | ARR | Tents and sleeping bags: the outpost bed, which never sets your spawn. Tents ward no monsters, and monsters nearby keep you awake (`config/camping-common.toml`). Backpacks, grill and multitool cut (#584, #583) |
| [Let's Do] Lili's Lucky Lures | `lets-do-lilis-lucky-lures` | 1.1.6 | ARR | Fish dishes and the fish bag. Its rods, nets, trap, dynamite, pools, soaked bag, frames and tesla coil are cut for Tide and the warfare turrets; the pools never spawn (#584) |
| [Let's Do] Furniture | `lets-do-furniture` | 1.1.11 | Custom | Furniture in the Let's Do style. Into the furniture catalogue and its act tiers (#583) |
| [Let's Do] Hearth & Timber | `lets-do-hearth-timber` | 1.0.5 | Custom | Timber-frame building: beams, frames, wooden details (#583) |
| [Let's Do] Lili's Pottery | `lets-do-lilis-pottery` | 1.0.3 | Custom | Glazed ceramics from clay (#583) |
| Biolith | `biolith` | 3.0.14 | LGPL-3.0-only | Dependency: biome placement for BloomingNature |

## Dimensions and portals

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Deeper and Darker | `deeperdarker` | 1.4.1-neoforge-1.21.1 | AGPL-3.0-only | The Otherside, the Warden's realm at Act 6 (#328): its Ancient City portal opens with the Heart of the Deep, the Warden's drop (rung 6's Echo Heart). Resonarium and Warden gear, Sonorous Staff and Soul Elytra cut; sculk transmitters cut for Create's redstone link. Ledger: depths family |
| The Undergarden | `the-undergarden` | 0.9.6 (1.21.1) | LicenseRef-All-Rights-Reserved | The deep layer below the deep mine at Act 4, its catacombs at Act 5 (#331): a deepslate-brick portal lit with a steel Catalyst; the Forgotten Guardian (Act 5 mini) drops the forgotten ingot, its core. All gear cut, metals kept for Tinkers (#616); diamond ores off; Stoneborn trades #617. Ledger: undergarden family |
| The Aether | `aether` | 1.21.1-1.5.10-neoforge | LicenseRef-Custom | The sky world beside the ladder at Acts 5-7 (Ian, 2026-11-29), opened by the Gale Orrery: the glowstone portal lights only in the Welkin, above the clouds (`portal_return_dimension_ID`, docs/welkin.md, #1610), and carries only players with `aether:exile/orrery_slain` (Exile Core dimension lock, `exile/dimension_locks/aether.json`). Slider, Valkyrie Queen and Sun Spirit are side bosses beside rungs 5-7 (plans #635). All gear and accessories cut; zanite (Plunge) and gravitite (Uplift) become Tinkers materials (#633); Altar and Freezer cut, Altar conversions in Botania's mana pool. Embeds Accessories, Cumulus and Nitrogen; needs owo-lib. Newest NeoForge 1.21.1 build (The Aether II has none). Ledger: aether family; world checks #636 |
| Ascended Quark | `ascended-quark` | 1.21.1-1.1.7 | LGPL-3.0-only | Both sides (Ian's list, 2026-11-29). Quark's block families in Aether materials at Act 5: skyroot posts, hedges, ladders and vertical slabs, icestone and quicksoil bricks, holystone vertical slabs, the ambrosium lamp (rule 3). Every Compat leaves Quark pieces for Aether woods to it. Flamerang and pickarang (gear), skyroot chests and framed glass cut (docs/progression/design-calls-mod-wave-1129d.md) |
| Integrated Aether | `integrated-aether` | 1.0.2+1.21.1-neoforge | LicenseRef-All-Rights-Reserved | Reworks the three Aether dungeons, adds outposts (Act 5) and the Meridian Observatory with its four Keepers (Acts 6-7). Loot stripped of gear, emeralds to gold coins. Uses Create and Supplementaries in its builds (both in the pack) |
| Aether Addon: Enhanced Extinguishing | `aether-enhanced-extinguishing` | 1.21.1-1.0.0-neoforge | LicenseRef-Custom | Placed torches and lanterns go out in the Aether instead of being refused (asked for by the Module extension session, which extends it pack-wide) |
| Mielon's The Sift | `mielons-the-sift` | 2.0.6 | MIT | Added 2026-12-08 (Ian). A dimension of Ichor, sculk and ancient life; place on the ladder: #2879 |

## Multiplayer and server

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| e4mc | `e4mc` | 6.2.3-neoforge | MIT |  |
| Chunky | `chunky` | 1.4.23 | GPL-3.0-only | Server only: pre-generation is a server job (it once crashed singleplayer world creation through Distant Horizons, now cut, #151) |
| Simple Voice Chat | `simple-voice-chat` | neoforge-1.21.1-2.6.27 | LicenseRef-All-Rights-Reserved | Added (#39, second wave): proximity voice, both sides. Server needs UDP 24454 open. Not booted yet |
| Auth Me | `auth-me` | 9.0.1+1.21.1 | MIT | Client only. Re-logs into a Microsoft account from the "invalid session" disconnect screen, so nobody restarts the launcher mid-session (Ian, 2026-11-29) |
| TrashSlot | `trashslot` | 21.1.11+neoforge-1.21.1 | ARR | Both sides. A delete slot in the inventory screen (Ian, 2026-11-29); Trash Cans, the block, stays cut. UI kit check (#592). Needs Balm |
| Mouse Tweaks | `mouse-tweaks` | 2.26.1 | BSD-3-Clause | Client only (#882). Drag to spread or gather a stack, scroll to move items, in every screen we keep (inventory, chests, stations with slots). Defaults kept. Check it beside the 1x1 inventory and pack frames at #672 (Inventory Profiles Next was left out for clashing with them) |
| Fast Scrolling | `fast-scrolling` | 3.0.1 | Apache-2.0 | Client only. Smooth, fast scrolling in lists and recipe viewers (Ian, 2026-11-29). Needs Kiwi |
| Flerovium | `flerovium` | 1.2.0 (alpha) | LGPL-3.0-only | **On trial.** Client only (Ian, 2026-11-29). Faster item, particle and entity rendering (backface culling, fast math, LOD); needs Sodium, already in. Held at 1.2.0: 1.2.1 needs Sodium 0.8.14 (beta) and the pack pins the 0.8.13 release, so the game would not start (Ian's launch, 2026-11-29). Check it with Iris and Exile Lantern, Create's Flywheel contraptions and the Ledger's Catalogue (#588) |
| Immersive UI | `immersive-ui` | 0.3.3 | ARR | Client only. Cursor item trails and wiggle, smooth hotbar selector (Ian, 2026-11-29). UI kit check (#592). Needs OctoLib |
| Simple Hats | `simple-hats` | 1.21.1-Neo-0.4.1 | LicenseRef-Multiple | Cosmetic hats from hat bags (Ian, 2026-11-29). Slot vs the accessory pool, loot by act (#592). Needs owo-lib |
| Chat Heads | `chat-heads` | 0.15.7 | MPL-2.0 | Client only. The speaker's head beside each chat line (Ian, 2026-11-29) |
| Chat Notify | `chatnotify` | 2.6.9+1.21.1 | Apache-2.0 | Client only (Ian, 2026-11-29). Plays a ping when your name is said in chat, with custom alerts |
| AppleSkin | `appleskin` | 3.0.9+mc1.21 | Unlicense | Both sides (Ian, 2026-11-29, overriding the earlier "the HUD is ours"): saturation and exhaustion on the hunger bar and food tooltips. The flashing held-food preview on the hunger and health bars is off (Ian, 2026-12-01; `config/appleskin-client.toml`). Check it beside our HUD at #895 |
| What Are They Up To | `what-are-they-up-to` | 1.21.0-1.2.7 | LicenseRef-All-Rights-Reserved | Both sides. Shows what other players are doing (typing, in a menu, idle) with poses and icons above them. Needs CoroUtil, already in (Ian, 2026-11-29) |
| Simple Backups | `simple-backups` | 4.0.30 | Apache-2.0 | Server only (#885). The world backs itself up: a full backup every two hours, 12 kept (one day), capped at 40 GB, one more after the last player leaves, no chat message (`config/simplebackups-common.toml`). Backups land in the server's `simplebackups/`; copying them off the host is the host's job (server hosting is not chosen) |
| Let Me Despawn | `lmd` | 1.26.11.1 | LGPL-3.0-only | Server only. Mobs that picked up an item despawn as usual, dropping it, so they don't pile up and cost ticks (Ian, 2026-11-29). Needs Almanac |
| What Are They Up To | `what-are-they-up-to` | 1.21.0-1.2.7 | LicenseRef-All-Rights-Reserved | Both sides. Shows what other players are doing (typing, in a menu, idle) with poses and icons above them. Needs CoroUtil, already in (Ian, 2026-11-29) |
| Scholar | `scholar` | 1.2.11 | GPL-3.0-only | Both sides (Ian, 2026-11-29). Two-page book editing and reading, formatting, dyed books, mobs that sometimes carry a book. No items or recipes of its own; kept as shipped |
| FastServerPings (our port) | — (built from `mods/fast-server-pings`) | 1.1.5 (upstream a6b10ad) | MIT | Client only (Ian, 2026-12-01; the pack is played mostly multiplayer): server-list pings on their own Netty pipeline, every server at once instead of five at a time, entries fill in on the status before the pong, a refresh within 15 s shows the last result while it re-pings. Three upstream bugs fixed; ViaFabricPlus bridge and benchmark command dropped; FORK.md. In-game checks #1467 |

## Feel and animation (client only)

Subtle motion, added 2026-11-29 (Ian: "Door animations please and other subtle animations"). Doors, trapdoors and fence gates swing through Exile Core's own `client/motion` (no NeoForge 1.21.1 door mod exists: Animated Doors is Forge and Fabric only there). Each still owes the fps budget check (#36).

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Particular ✨ Reforged | `particular-reforged` | 1.21.1-NeoForge-1.6.1 | LGPL-3.0-only | Falling leaves with ripples, fireflies at dusk, pollen and spores, waterfall foam, cold breath, footstep dust, campfire embers. Taken over Falling Leaves and Subtle Effects: one mod, configurable per effect |
| Better Animations Collection | `better-animations-collection` | v21.1.1-1.21.1-NeoForge | MPL-2.0 | Vanilla mobs' parts move (ghast and squid tentacles, wolf tails, wings). Needs Puzzles Lib |
| Perception | `perception` | 0.2.1 | LicenseRef-All-Rights-Reserved | Client only (Ian, 2026-11-29). Trails behind projectiles and entities, directional screen shake from loud sounds. Kept for both (#608, DESIGN-CALLS), the shake at half strength and less with Bravery (`skills/Bravery`); its chromatic aberration is off in `pack/config/perception.yaml`, as it blacked out the screen on explosions. The shake off switch for motion-sick players is its own `enabledShakesModule` (trails have one too); the fps cost is #36 |
| Punchy! | `punchy-fpa` | 3.2c | ARR (modpack use allowed) | Client (Ian, 2026-12-08). First-person hands and held-item animation; our clips and rules season every system through Exile Core's `anim/Moves` (docs/animation.md, #2883) |
| Punchy! Moves | `punchymoves` | 1.1 | ARR (modpack use allowed) | Client (Ian, 2026-12-08). Third-person body animation, framing camera, emotes, faces; clips from resource packs. Lanes #2883-#2886; yields to ParCool and Paragliders on the body: #3067; Not Enough Animations cut for it (#2883, DESIGN-CALLS: same arms, one poser) |
| Fluid & Foolish | `fluid-foolish` (resource pack) | 1.0.1 | ARR | Client. Punchy! Moves' base clips, on by default below `mod_resources` (`config/defaultoptions/options.txt`) so our clips win |
| Dive in | `dive-in` | 0.1.14-1.21.1-neo | MIT | Both sides (Ian, 2026-12-09): a dive when falling from height into water or lava, seen by other players, through playerAnimator. It owns entries faster than its trigger (about a three-block drop); our `splash_in` clip plays only for slower ones (Exile Core `LivingMoves`, #2899) |

## Performance and shaders

The shader pack is our own, Exile Lantern (`shaders/`, shipped as `pack/shaderpacks/ExileLantern.zip`).

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Sodium | `sodium` | mc1.21.1-0.8.13-neoforge | LicenseRef-Polyform-Shield-1.0.0 |  |
| Iris Shaders | `iris` | 1.8.14-beta.1+1.21.1-neoforge | LGPL-3.0-only |  |
| Iris & Oculus Flywheel Compat | `iris-flw-compat` | 1.21.1+2.4.0-release | CC0-1.0 |  |
| Default Options | `default-options` | 21.1.8+neoforge-1.21.1 | LicenseRef-All-Rights-Reserved | Ships the pack's key defaults and first-launch Iris settings (#205); client only |
| Entity Culling | `entityculling` | 1.12.2 | LicenseRef-tr7zw-Protective-License |  |
| ImmediatelyFast | `immediatelyfast` | 1.6.15+1.21.1-neoforge | LGPL-3.0-or-later |  |
| ModernFix | `modernfix` | 5.28.0+mc1.21.1 | LGPL-3.0-only |  |
| FerriteCore | `ferrite-core` | 7.0.3-neoforge | MIT |  |
| Lithium | `lithium` | mc1.21.1-0.15.4-neoforge | LGPL-3.0-only |  |
| Async | `async` | 0.2.0+alpha-1.21.1 (alpha) | GPL-3.0-or-later | **On trial**, server only (Ian, 2026-11-29). Ticks entities in parallel. An alpha build, risky with Create, Sable and GeckoLib entities; measured, then kept or dropped, in #896 |
| spark | `spark` | 1.10.124-neoforge | GPL-3.0-only |  |
| Observable | `observable` | 5.4.4+neoforge | MPL-2.0 | Ian, 2026-11-29. Its one job beside spark: it shows in the world which entities and block entities cost the server tick (an overlay), where spark samples threads. Admin use only. Needs Kotlin for Forge and Architectury API (already in) |
| Dynamic FPS | `dynamic-fps` | 3.11.4 | MIT | Client only; less load in the background (Ian, 2026-11-29) |
| Controlling | `controlling` | 19.0.7 | MIT | Client only; search for key bindings (Ian, 2026-11-29) |
| More Culling | `moreculling` | 1.0.11 | GPL-3.0-only | Client only. Culls hidden faces of item frames, paintings, signs, rain and beacon beams. Its leaves mode stays at `DEFAULT` (vanilla), so Cull Leaves owns leaf culling. Entity Culling keeps entities and block entities, so the jobs differ (#324). Its manifest declares Minecraft `[1.21,1.21.1)`: check it loads (#571, boot deferred to #632) |
| Cull Leaves | `cull-leaves` | 4.1.1+1.21.1-neoforge | MIT | Client only (Ian, 2026-11-29). Draws leaves inside a canopy as solid, so forests cost less. The one leaf culler: More Culling keeps its leaves mode at vanilla (#571). Needs MidnightLib |
| Sodium Extra | `sodium-extra` | 0.9.5 | LGPL-3.0-only | Client only. More of Sodium's switches (animations, particles, fog, weather). Pinned to 0.9.5: 0.9.6 betas need Sodium 0.8.14 betas exactly, the pack keeps Sodium's 0.8.13 release (#324) |
| Reese's Sodium Options | `reeses-sodium-options` | 2.2.6 | MIT | Client only. The one video-settings screen, with search. Pinned to 2.2.6 for Sodium 0.8.13, as above (#324) |
| FastSuite | `fastsuite` | 1.21.1-6.0.7 | ARR | Both sides. Cached recipe lookups for crafters, furnaces and Create; pays off on the server's MSPT (#324). Needs Placebo, already in |
| Noisium | `noisium` | 2.3.0+mc1.21-1.21.1 | LGPL-3.0-only | **On trial.** Both sides (singleplayer generates terrain too). Faster noise generation for Chunky pre-generation. Its seed check against Tectonic and Lithostitched is #345; no real world is pre-generated until it passes (#324) |
| Better Beds | `better-beds` | 1.4.0 | MIT | **On trial.** Client only. Beds draw as baked models, not block entities, which helps towns full of homes. Bedspreads draws on the bed block entity, so check the two together if Bedspreads comes in (#324) |
| BetterF3 | `betterf3` | 11.0.3 | MIT | Client only. A sorted, coloured, configurable F3 screen. Needs Cloth Config, already in (Ian, 2026-11-29) |
| Distant Horizons | `distanthorizons` | 3.4.1-1.21.1 | LGPL-3.0-only | Back, client only (Ian, 2026-12-08: "budgeted client only but make it an option that can be configured"). `config/DistantHorizons.toml`: rough surface then `FEATURES` chunk LODs (`SURFACE_THEN_CHUNKS`), 2 threads at half duty; players change it in Video Settings. Heap check under 8 GB: #2877 |

## Look, sound and feel (client only)

The look pass (#323). None of these adds a system; each is held to the fps budget (#36), with its expected cost in
`BOOT-TEST.md` under "Fps budget: look pass and performance suite".

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| YDM's Weapon Master | `weaponmaster` | 1.21.1+neoforge+4.2.7 | CC0-1.0 | Both sides; the server syncs each player's layout (Ian, 2026-11-29). Hotbar weapons and tools show on the body: on the back and hip, shield on the back, banner and quiver. Its banner and back slots are checked against Sophisticated Backpacks and the vanity banner cloaks (#426, #647) |
| Explosive Enhancement: Reforged | `explosive-enhancement-forge` | 1.2.0 | GPL-3.0-only | Client only (Ian, 2026-11-29). Explosions get blast waves, sparks, fireballs and underwater bubbles. Defaults kept; check CBC shells and Alex's Caves nukes (#647). The unofficial NeoForge port (`explosive-enhancement-neoforge`) is the fallback |
| FancyMenu | `fancymenu` | 3.11.0 | DSMSL v3.1 | Title screen: `config/fancymenu/customization/exilecraft_title_screen.txt`: the Exilecraft logo (EXILECRAFT, the BC27 plaque and the motto IACTA TENEBRIS EST; it replaces the vanilla logo; on screen it is `exilecraft_logo.apng`, animated by `tools/title-logo-anim.py` through the tech ladder: stone, brass and rotation, copper and electricity, steel and laser, in an 8 s loop), a moonlit exile's-camp backdrop, and Exilecraft splash lines (`assets/exilecraft_splashes.txt`). The logo and backdrop were generated with ChatGPT (through `codex exec`); the raw images and prompts are in `tools/title-art/`, and `tools/title-art.py` turns them into the assets (2026-11-30; redrawn dark for the Exilecraft rebrand the same night). Buttons keep Exile Core's UI-kit widget sprites. The older night-sky art from `tools/ui-kit-screens.py` (`exile_title.png`, `exile_loading.png`) is no longer referenced; the emblem and bar textures remain only in Drippy's early-window keys, which NeoForge's startup window never read; the startup window is the pack's own, `mods/exile-earlywindow` (#2869). License read 2026-11-29: modpacks may reference it from Keksuccino's Modrinth or CurseForge pages but must never bundle the jar, so it stays a packwiz download and never goes in an export's overrides |
| Drippy Loading Screen | `drippy-loading-screen` | 3.1.5 | DSMSL v3 | Loading screens: `config/drippyloadingscreen/options.txt` (its early-window keys are read only by Drippy's editor screen; the real startup window is `mods/exile-earlywindow`, #2869) and `customization/exilecraft_loading_overlay.txt` (the same backdrop, with the Exilecraft logo in place of Mojang's). Same license terms as FancyMenu |
| Seamless Loading Screen | `seamless-loading-screen` | 2.2.1+1.21 | MIT | Client (Ian, 2026-11-29). Shows a screenshot of where you left while the world loads. `config/seamless_loading_screen.json`: on for servers too (its default is off, and the group plays on one), tinted the UI kit's leather brown, blurred, world icons updated. Drippy keeps the resource-load overlay; this one covers joining a world. Needs YACL, already in |
| Sound Physics Remastered | `sound-physics-remastered` | neoforge-1.21.1-1.5.2 (beta) | GPL-3.0-only | Reverb and muffling: caves, halls and the Foundry sound like what they are. Reverb rays cut from 32 x 4 to 24 x 3 for the budget (`config/sound_physics_remastered/`) |
| AmbientSounds | `ambientsounds` | 6.3.11 | LGPL-3.0-only | Background sound by biome and time of day. Frontier's biomes are covered by their tags (Verdigris Wilds is `#is_jungle`, Redwood Grove `#is_taiga`), so no engine override is needed; the Reaches get entries when their dimensions exist |
| Presence Footsteps (NeoForge port) | `presence-footsteps-forge` | 1.1.0 | MIT | Footsteps by the material underfoot. An unofficial port: watch its cost with many mobs |
| Particle Rain | `particle-rain` | 4.0.4 | MIT | Rain, snow, sand and fog particles. Capped at 1000 particles (default 1500) for the budget (`config/particlerain/config.json`) |
| ItemPhysic Lite | `itemphysic-lite` | 1.6.13 | LGPL-2.1-only | Dropped items lie flat |
| 3D Skin Layers | `3dskinlayers` | 1.11.4 | tr7zw Protective License | Friends' skins in 3D. Same author and terms as Entity Culling: fine as a download reference |
| [ETF] Entity Texture Features | `entitytexturefeatures` | 7.2.8 | LGPL-3.0-only | Draws gilded critters gold by their name (#457; `assets/<ns>/etf/random/entity/`, drawn by `tools/textures/gild_critters.py`), and is the route for retexturing outlier mobs |
| Cosy Critters & Creepy Crawlies | `cosy-critters` | 0.3.3+1.21.1-neoforge | MIT | Client only (Ian, 2026-12-01). Ambient particles, not mobs: bird flocks over forests that scatter when something moves near, moths at lights open to the sky, tiny spiders out of cobwebs. Each is a tell; nothing to catch or name (the collectable critters stay the fauna mods'). Birds capped at 32 (default 50), the Hat Man off (`config/cosycritters.json`). Calls `design-calls-mod-wave-1201-b.md`; checks #1460 |

## Fauna (passive and wild animals, 2026-11-29)

Ledger family `fauna` (`docs/progression/ledger/fauna.csv`, generated by `tools/progression/generators/fauna/gen.py`).
Where two mods add the same animal one keeps it: Duckling owns the duck (#614), Hybrid Birds the turkey, Critters and Companions owns the
dragonfly, Naturalist owns the snail, Quark owns the crab; the others' copies are switched off. Naturalist's row is
with the hostile and wild mobs above; where this wave and that fauna pass disagree, the pass's calls stand for now
(`docs/progression/families/fauna.md`).

| Mod | Slug | Version | License | Notes |
|---|---|---|---|---|
| Critters and Companions | `critters-and-companions` | 2.7.0 | LicenseRef-All-Rights-Reserved | Otter, ferret, koi, dragonfly, red panda, jumping spider (silk), bugs and tameable beetles. Its snail is off |
| More Mob Variants: Renewed | `more-mob-variants-renewed` | V1.0.0 | CC0-1.0 | Variants of the older vanilla mobs (NBT, data-driven) (Ian, 2026-11-29). A port: the original is Fabric/Forge only; taken over "Modernized" for its licence. Spawn rules vs the rings (#592). Its payload registration leaks a client class onto the dedicated server; Exile Compat registers them server-safe there (#631) |
| Hybrid Birds | `hybrid-birds` | mc1.21.1-1.3.4-neoforge | LicenseRef-All-Rights-Reserved | Poultry (goose, turkey, rooster, guinea fowl; its duck is off, #614) and coast and river birds (swan, puffin, seagull, pelican, albatross, peacock) |
| Spawn | `spawn-mod` | 4.0.8-1.21.1 | ARR | Sea and coast life (seal, sunfish, tuna, herring, octopus, sea cow, seahorse, clams, crabs), ants and anthills, snails, hamsters, dodos, iguanas (Ian, 2026-11-29), with ten coast and island biomes on the act rings (`docs/biomes.md`). Keeps the seal, angler fish, clam, ant and snail over Alex's and Naturalist's; its coastal crab is off (Friends&Foes keeps it); casting net and crab claw cut. Fauna family wave 3; leftovers #644. Its land biomes need Blueprint. Needs Teal Lib |
| Duckling | `duckling` | 5.0.1 (built for 1.21) | LicenseRef-All-Rights-Reserved | Ian, 2026-11-29. Owns the duck (Ian, #614): river ducks, Hybrid Birds' duck off and its items merged. The swamp quackling's emerald trades wait on the merchant hook (#640) |
| Animal Feeding Trough | `animal_feeding_trough` | 1.1.2+1.21(.1)-neoforge | MIT | The one trough (Ian, 2026-11-29): livestock feed themselves from it. Act 1, Farming 10 (Husbandry when it lands, #540); Farm & Charm's feeding trough is cut. Needs Architectury API (already in) |

## Libraries and dependencies

| Mod | Slug | Version | License | Needed by |
|---|---|---|---|---|
| Blueprint | `blueprint` | 1.21.1-8.2.0 | LicenseRef-Abnormals-License | Autumnity, Incubation, Spawn's land biomes (Team Abnormals' library; its `EggLayer` interface is the nest hook, #599) |
| Lodestone | `lodestonelib` | 1.21.1-1.8.2 | LGPL-3.0-only | miners-delight |
| Configurable | `configurable` | 3.5.3+1.21.1 | MIT | Asked for by Ian (2026-11-29); no mod in the pack needs it yet. A config library (decentralised settings) for a later mod or for ours |
| Integrated API | `integrated-api` | 1.21.1-1.10.0 | AGPL-3.0-only | integrated-aether |
| Kiwi | `kiwi` | 15.8.7 | MIT | For Fast Scrolling; client only |
| OctoLib (ShatterLib) | `shatterbyte-lib` | 0.6.3.3+1.21 | ARR | For Immersive UI; client only |
| Balm | `balm` | 21.0.67+neoforge-1.21.1 | LicenseRef-All-Rights-Reserved | For Default Options and Crafting Tweaks; both sides since Crafting Tweaks came in (2026-11-29) |
| Moog's Structure Lib | `moogs-structure-lib` | 3.4.2 | MIT | For Moog's Voyager Structures |
| MidnightLib | `midnightlib` | 1.10.0+1.21.1 | MIT | For Cull Leaves; client only |
| Almanac | `almanac` | 1.26.11.1 | LGPL-3.0-only | For Let Me Despawn; server only |
| L2 Library | `l2library` | 3.0.10 | LGPL-2.1-only | For Modular Golems |
| AzureLib | `azurelib` | 3.2.10 | MIT | For Mobs of Mythology |
| SmartBrainLib | `smartbrainlib` | 1.16.11 | MPL-2.0 | For Mobs of Mythology |
| MezzConfig | `mezzconfig` | 0.7.1 (1.21.1 NeoForge) | MIT | jei (required `>=0.6.10 <1.0.0`, #553) |
| CorgiLib | `corgilib` | 5.0.0.10 | LGPL-3.0-only | enhanced-celestials-2-* |
| Data Anchor | `data-anchor` | 2.0.0.18 | MPL-2.0 | enhanced-celestials-2-* |
| Apothic-Spawners | `apothic-spawners` | 1.21.1-1.4.0 | LicenseRef-All-Rights-Reserved | apotheosis; Pulled in by Apotheosis. Spawner module cut by config (#49) |
| Architectury API | `architectury-api` | 13.0.12+neoforge | LGPL-3.0-only | oritech, create-cobblestone, create-goggles, critters-and-companions, lets-do-vinery, observable |
| Athena | `athena-ctm` | 4.0.6 | MIT | oritech |
| Cucumber Library | `cucumber` | 8.0.16 | MIT | mystical-agriculture |
| Azimuth API | `azimuth-api` | 1.4.10 | MIT | create-bits-n-bobs |
| Cloth Config API | `cloth-config` | 15.0.140+neoforge | LGPL-3.0-only | tide |
| Create: Dragons Plus | `create-dragons-plus` | 1.11.9 | LGPL-3.0-or-later | create-enchantment-industry |
| DragonLib | `dragonlib` | 3.0.29+1.21.1-neoforge | GPL-3.0-or-later | create-pantographs-and-wires |
| Geckolib | `geckolib` | 4.9.5 | MIT | mowzies-mobs, oritech, create-pantographs-and-wires, aquamirae, critters-and-companions, hybrid-birds |
| Teal Lib | `teallib` | 1.3 | LicenseRef-Teal-License | spawn-mod (mob and block variants) |
| Fragmentum | `fragmentum` | 5.4.0+1.21.1-neoforge | LicenseRef-Obscuria-Ecosystem | aquamirae |
| Hybrid API | `hybrid-api` | 1.2.0 | MIT | hybrid-birds |
| YetAnotherConfigLib | `yacl` | 3.8.2+1.21.1-neoforge | LGPL-3.0-or-later | critters-and-companions |
| GlitchCore | `glitchcore` | 2.1.0.2 (beta) | LicenseRef-All-Rights-Reserved | serene-seasons |
| GuideME | `guideme` | 21.1.22 | LicenseRef-Multiple-OSS-Licenses | ae2 |
| JamLib | `jamlib` | 1.3.6+1.21.1 | MIT | rightclickharvest |
| Kotlin for Forge | `kotlin-for-forge` | 5.13.0 | LGPL-2.1-only | create-track-map-unofficial-fork, observable |
| iChunUtil | `ichunutil` | 1.0.3 | LGPL-3.0-only | ding |
| Iron's Lib | `irons-lib` | 1.21.1-2.4.0 | LicenseRef-All-Rights-Reserved | irons-spells-n-spellbooks (missing, added at boot test) |
| Mechanicals Lib | `mechanicals-lib` | 1.21.1-1.1.6 | LGPL-3.0-only | create-mechanical-extruder |
| Moonlight Lib | `moonlight` | 1.21.1-3.8.5 | LicenseRef-LGPL-with-additional-dependency-clause | supplementaries |
| Patchouli | `patchouli` | 1.21.1-93-neoforge | CC-BY-NC-SA-3.0 | apotheosis; Pulled in by Apotheosis. Its book is a screen; keep hidden per no-menus (#38) |
| Petrolpark's Library | `petrolpark` | 1.21.1-1.5.14 (beta) | LicenseRef-All-Rights-Reserved | petrols-parts (needs >= 1.5.13) |
| Placebo | `placebo` | 1.21.1-9.9.4 | MIT | apothic-attributes, apothic-enchanting, apothic-spawners |
| Puzzles Lib | `puzzles-lib` | v21.1.66-mc1.21.1+neoforge | MPL-2.0 | magnum-torch, better-animations-collection, stoneworks, trading-post |
| Collective | `collective` | 8.88 | ARR | just-mob-heads, double-doors |
| Toni's Immersive Lanterns (Unofficial Fix) | `immersive-lanterns` | 1.0.7 | ARR (Txni's MMC licence; fix by Marie) | Lanterns and the Davy lamp worn on the belt. Back for #567 as the unofficial patch: no hard dependency on Sodium Dynamic Lights or Accessories, so it loads beside Ars Nouveau's LambDynamicLights API. The belt lantern shows but does not yet cast dynamic light: no dynamic-light engine is in (every one ships `dev.lambdaurora.lambdynlights.api`, which Ars's jar-in-jar already provides; see HANDOFF #567) |
| Accessories | `accessories` | 1.1.0-beta.54 | MIT | immersive-lanterns. Kept with Curios on purpose (#516): Immersive Lanterns needs it, and with the compatibility layer it is the one slot system underneath both APIs |
| Accessories Compatibility Layer | `accessories-compat-layer` | 0.1.13 | MIT | Why Curios and Accessories can both stay (#516): it mixes into Curios (optional dependency, Curios >= 9.5.1; ours is 9.6.1) so Curios' slots, payloads and button run on Accessories, one slot system and one screen (one-mod rule). Known gaps upstream: Curios active states and `ICurioSlotExtension`; our code uses neither. Our code does use two Curios internals besides the API, `common.inventory.CurioSlot` (the inventory's accessory slots, `compat/CuriosAccessories`) and `CPacketToggleRender` (the hide toggle, `compat/client/CuriosCompat`), which the layer redirects; check both at the boot (#632) |
| oωo (owo-lib) | `owo-lib` | 0.12.15.6-beta.1 | MIT | accessories (Modrinth does not list it; boot run 15 found it); the Aether |
| Searchables | `searchables` | 1.0.2 | MIT | controlling; client only |
| CreativeCore | `creativecore` | 2.13.56 | LGPL-3.0-only | ambientsounds, itemphysic-lite; client only (its network channels are registered optional, so the server needn't carry it) |
| Konkrete | `konkrete` | 1.9.9 | Apache-2.0 | fancymenu, drippy-loading-screen; client only |
| Melody | `melody` | 1.0.10 | MIT | fancymenu; client only |
| playerAnimator | `playeranimator` | 2.0.4+1.21.1-forge (beta) | MIT | better-combat |
| Resourceful Lib | `resourceful-lib` | 3.0.12 | MIT | handcrafted, variants-and-ventures, friends-and-foes-forge, creeper-overhaul, enderman-overhaul |
| Resourceful Config | `resourceful-config` | 3.0.11 | MIT | creeper-overhaul, enderman-overhaul |
| CodxLib | `codxlib` | 1.6.1-neoforge+1.21.1 | CC-BY-NC-ND-4.0 | alexs-mobs-continued, alexs-caves-continued, both Alex's Delight bridges |
| Ritchie's Projectile Library | `rpl` | 2.1.2 | MIT | create-big-cannons |
| Strut Your Stuff (Struts) | `strut-your-stuff` | 1.3.1 | MIT | create-bits-n-bobs |
| Zeta | `zeta` | 1.1-41 | CC-BY-NC-SA-3.0 | quark |
| Bookshelf | `bookshelf-lib` | 21.1.81 | LGPL-2.1-only | distracting-trims |
| Prickle | `prickle` | 21.1.11 | LGPL-2.1-only | distracting-trims (Bookshelf's config library) |

## CurseForge only (added with `packwiz curseforge add` on the Mac, 2026-11-28)

These have no NeoForge 1.21.1 build on Modrinth. `tools/add-curseforge.sh` adds them by their confirmed slugs.

| Mod | CurseForge slug (project id) | Version | Notes |
|---|---|---|---|
| Neo Tinkers' | `neotinkers` (1809650, by vancevoj) | NeoTinkers-1.21.1-3.12.1-v1.33-dev | All gear (gear rule); newest file is a dev build |
| Neo Mantle | `neomantle` (1809664, by vancevoj) | NeoMantle-1.21.1-1.21.0-v1.28 | Library for Neo Tinkers' |
| The Twilight Forest | `the-twilight-forest` (227639) | 4.8.3345 | Ladder dimension beside the Act 5 bosses |
| ChemLib | `chemlib` (340666) | 2.1.5 | Periodic table under chemistry (#34) |
| ExtendedAE | `ex-pattern-provider` (892005) | 1.21-2.2.43-neoforge | Infinity and void cells cut by config; pulls Glodium |
| Glodium | `glodium` (957920) | 1.21-2.2-neoforge | Library for ExtendedAE |
| FTB Ultimine | `ftb-ultimine-forge` (386134) | 2101.1.15 | Block cap gated by Mining level |
| FTB Library | `ftb-library-forge` (404465) | 2101.1.40 | Library for FTB Ultimine |
| CelesTech | `celestech` (1797008) | 0.1.10-alpha | ARR alpha; upstream jar for compat only, private fork later, never published |
| Chisels & Bits | `chisels-bits` (231095) | 21.1.40 | |
| Create: Advanced Electricity | `create-advanced-electricity-addon` (1743391) | 1.0.10 | Author excludes it from the CurseForge API, so its `.pw.toml` downloads from the CurseForge CDN by URL (`mediafilez.forgecdn.net/files/9482/843/...`, sha1 checked by packwiz-installer) and no install needs a hand download (#108). `packwiz update` still reads the CurseForge project |
| MineTorio | `minetorio` (1771001, file 9862268) | 1.21.1-0.1.0-beta.112 | All Rights Reserved, closed source. Its author excludes it from the CurseForge API, so its `.pw.toml` downloads from the CurseForge CDN by URL (sha1 checked), as Advanced Electricity does; `mode = "metadata:curseforge"` made packwiz-installer cancel every install. Factorio in Minecraft; the pack takes what it lacks (factory-sim family, #1146): biters, spitters, worms, flyers and nests (Acts 3-8, waves through Exile Core's invasions), the biter dimension with its Queen and Overmind (7-8), numeric combinators (4), combat drone capsules (5-7), the spidertron (9), withered leaves and paving floors, and (2026-11-30, Ian) the base defence and the bot network: walls, gates, gun turret, magazines, land mines and repair packs (3), radar (4), flamethrower turret (5), roboport, robots, logistic chests and laser turret (6), artillery (7), on FE from the energy wires (`joulesPerFe=100`). Its pollution, research, tree-killing and machine-breaking are off by config; its belts, inserters, poles and generators, oil, trains, blueprints, armor, hand guns, modules and intermediates are cut or merged (`docs/progression/families/factory-sim.md`). Factorio art from an installed copy off |
| Ice and Fire: Dragons (Community Edition) | `iceandfire-ce` (IAFEnvoy) | 2.2.2-1.21.1-neoforge | Added 2026-12-06 (Ian: "let's also add this in"). The linked original is Forge 1.20.1 only; CE is its 1.21.1 NeoForge continuation. Libraries: Jupiter 2.3.7, Uranus 3.0-beta.1. Placed in `docs/progression/ledger/dragons.csv` (families/dragons.md): creatures by act (2 to 8), vanilla-material gear cut, verb gear hidden until prefabs land (#2496), config and growth by act (#2497) |
| Draconic Evolution | `draconic-evolution` (223565, brandon3055) | 1.21.1-3.1.4.633 (beta) | Added 2026-12-11 (Ian). Custom licence, pack use allowed. Acts 8-10: End draconium only (Overworld and Nether ores off), fusion crafting, the Energy Core and crystals, the Chaos Guardian (Act 9, optional hunt), the chaos-fed reactor (Act 10); its tools, armour, modules, dislocators, magnets, spawner, disenchanter, generator and chest cut (`ledger/endgame.csv`, `design-calls-endgame-1211.md`). Libraries: Brandon's Core 3.2.1.309, CodeChicken Lib 4.6.1.529 |
| Re:Avaritia | `re-avaritia` (623969, cnlimiter) | neoforge-1.21.1-1.4.5 | Added 2026-12-11 (Ian), MIT code, assets ARR. Its Neutronium Compressor makes every pack metal's singularity (4,096 ingots, #1114) and its Infinity Catalyst is the Starseed, fused at a Draconic chaotic core; its tables, collectors, neutronium, crystal matrix, gadgets and food are Act 9+ (Ian: "make them Tier 9+"), the table chain starting at a fusion craft; its gear, creative items and 63 `minecraft:` free-rarity recipes are removed; Infinity becomes a Tinkers material (#3246) |
| Avaritia Integration | `avaritia-integration` (1347675, cnlimiter) | neoforge-1.21.1-1.1.1 | Added 2026-12-11 (Ian: "make sure avaritia is cohered with other mods"), MIT. Its Tinkers, AE2, Botania, Create and Mystical Agriculture add-ons are on at Act 9+ (`config/avaritia/integration/load_rules.json`): Infinity as a Tinkers material with our stats and one trait, Endless, and Blaze Cube, Crystal Matrix and Neutronium beside it |

## No NeoForge 1.21.1 build found

| Mod | What we found | Verdict |
|---|---|---|
| Create: Protection Pixel | Modrinth has 1.20.1 only | Out unless a CurseForge 1.21.1 build turns up; its armor would be reshaped to Tinkers anyway |
| Create: Overdrive | Only modpacks by that name on Modrinth (no addon) | Out until the addon is identified |
| Destroy, Interactive, Steam 'n' Rails official, Dynamic Village | 1.20.1 only (design doc) | Out unless ported |
| Debugify | Modrinth's 1.21.1 builds are Fabric only (Forge builds stop before 1.21) | Out (asked for 2026-11-29). It patches vanilla bugs from Mojira; no NeoForge port exists to take its place |
| Euphonium | Its NeoForge build is a Fabric jar that needs Sinytra Connector and Forgified Fabric API | Out: Ian kept AmbientSounds (2026-12-11, [#612](https://github.com/cybersicilian/exilecraft/issues/612)), so there is no port; it had been chosen for a native port on 2026-11-29 |
| Exordium | Modrinth's 1.21.1 builds are Fabric only | Out (asked for 2026-11-29) until a NeoForge port appears |
| Grass Overhaul | Modrinth's 1.21.1 builds are Fabric only | Out (asked for 2026-11-29) until a NeoForge port appears |
| Hearth & Home | Builds stop at 1.20.1 | Out (asked for 2026-11-29); Let's Do Hearth & Timber is in the pack |
| Celestisynth | Forge 1.20.1 only (1.3.4, MIT as released; upstream relicensed all rights reserved on 2026-08-30) | Port it (Ian, 2026-12-01, [#1453](https://github.com/cybersicilian/exilecraft/issues/1453)): eight weapons as Tinkers prefabs at Acts 5-8, its animations reused as Better Combat finishers and Exile Core techniques. `docs/progression/families/celestial.md` |
| Biomancy | Forge 1.20.1 only (Modrinth), MIT | Out as a mod (Ian, 2026-11-29): its ideas (flesh machines, bio-mutation) fold into Exile: SCP instead of a port (#757) |
| Convenient Name Tags | Fabric only, stops at 1.20.1 (Apache-2.0) | Asked for 2026-11-29: renaming a name tag from the hand becomes an Exile Core feature (#897) |
| Morpheus | Forge 1.14-1.16.5 only, last release 2021, ARR | Out (asked for 2026-12-09). Vanilla's `playersSleepingPercentage` does its job; Exile Core starts new worlds at 50, Morpheus's default (`sky/SleepShare`) |
| Trackwork | Forge 1.18.2 and 1.20.1 only, and built on Valkyrien Skies 2, which the pack doesn't use | Out (asked for 2026-11-29): Create Aeronautics bundles Offroad (wheels and suspension on Sable), which does the job |
| MC Endgame | Fabric only: Minecraft 1.21.11 and 26.x (LGPL-3.0, github.com/maucon/MCEndgame) | Rebuilt, not ported (Ian, 2026-12-11, card): its repeatable scaling dungeon runs become Haunts in Exile Legends (#3240-#3243); its gear, totems and crystal forge are not carried (`design-calls-endgame-1211.md`) |

## Has a NeoForge 1.21.1 build now, not taken

Once listed as 1.20.1 only; the 5 Dec capability audit (`docs/plans/mod-capabilities-1205.md`, #2372) found NeoForge 1.21.1 builds. None is in the pack.

| Mod | Build | Verdict |
|---|---|---|
| Northstar Redux | NeoForge 1.21.1 | Skip: a second space spine beside Cosmonautics and CelesTech (rule 1) |
| Create: Vintage Improvements (unofficial port) | 1.6.5 | Consider only its helve hammer and lathe for the factory rungs; the port's contents are unverified |
| Create: Blazing Hot | NeoForge 1.21.1 | Not taken; would need a ledger pass against the heat sources the pack already has before it comes in |
| Drippy Early Loading Module | 3.2.0 (2026-12-06), DSMSL v3, needs Drippy | Skip (Ian, 2026-12-09): it is a second startup window; fml.toml runs one provider, and ours is `mods/exile-earlywindow` (#2869) |
| Bosses of Mass Destruction | 1.3.3 (Forge port) | Consider as side bosses by ring; its XP drops would be turned off (no XP rule) |

## Not added on purpose

Mekanism and Thermal (Oritech instead), Aquaculture 2 (Tide is the one fishing engine, #322), Cooking for Blockheads (our own kitchen),
Advent of Ascension, Trash Cans, AdvancedAE, Applied Flux, ME Requester, Applied Mekanistics, Waystones, Xaero's,
Tough As Nails, Cold Sweat, Railways Untold (freezes the server 40-140 s per route and breaks Dynamic Trees), Rechiseled (Chipped instead, #91), MineColonies, When Dungeons Arise, KubeJS (data packs instead).
- Tool Trims (asked for 2026-11-29): it trims only vanilla tools, which the pack cuts, and its five chest loot tables lose to `datapacks/exile-progression`. Tinkers armor already takes trims at the Tinker Station; Tinkers tools get the same in #628 (gear design call 9).
- Flowing Fluids (asked for 2026-12-09): finite volume water; it can only exempt whole fluids, so it fought our drainage streams, our bucket measure and the Welkin's falls, and multiplied waterloggable block states by eight. Cut the same day (Ian: "let's go ahead and ditch it"; #2894-#2896 closed).
- Goety: Awaken (asked for 2026-12-01): Forge 1.20.1 only, needs Goety 2.5.x. Cut, no port (Ian: "ditch Goety: Awaken"; #1461 closed).
- Brought back 2026-11-29 (Ian): Ars Nouveau, Botania and Modonomicon (with Neo Vitae), rooted in the one magic (docs/progression/magic-roots.md, #382).
- Removed 2026-12-12 (Ian: "the advancement view should be reconfigured to be in the journal completely"): Better Advancements. The Ledger's Advancements page draws the whole tree in the book, and the advancements key (L) and the pause menu's button open it (docs/progression/advancements.md).
- Removed 2026-11-29 (late-tech hook 11, #120): Creating Space. Design call 1 gives space to Cosmonautics (crewed rockets, orbit, the Moon) and CelesTech (the space tier's tech); its content was already cut, so the jar left the pack.
- Removed 2026-12-01 (Ian: "all bodies of water ultimately connect and flow out into the boundary sea"; "rework streams reflowing into this system"): Streams Reflowing. Exile Wilderness's drainage plan does its jobs from one plan of the whole disc: streams by catchment, lakes at their own heights, every outlet to the Boundary Seas (underground where the way out climbs), and currents. Written from its public description, not its code (the jar is closed: ARR and obfuscated). Its spring no-ops moved to Exile Wilderness; its ledger rows stay as cuts (docs/worldgen.md, Water).
- Removed 2026-11-30 (Ian: "Universally, I don't like the ore system in the vision of the mod I have"): Resource Nodes, our fork in `mods/resource-nodes` (depleting ore nodes, NodeStrain, the Act 7 node pressurizer, #1142). Satiscraftory stays: its miners read the real ore under them and rich deposits with surface tells form from the Frontier ring out (`datapacks/exile-ores` `deposit_*`, #1271). Its ledger rows stay as cuts.
- Removed 2026-11-29 (progression ledger, materials design call 3): Create: Broken Bad (both builds) and Create: Mad Lab, because drug synthesis has no place on the acts. Their reagents are ChemLib compounds and their effects are Exile Core flasks.
- Removed 2026-11-29 (Ian): Create: Ornithopter Glider. Paragliders is the one glider (rule 1: both rode updrafts and couldn't climb). Its ledger rows stay as cuts with `replaced_by` `paraglider:paraglider`; its recipe stubs are written by `tools/progression/generators/vehicles/gen_dp.py`.
- Woodworks (added and dropped 2026-11-29, Ian): after its duplicates were cut (sawmill, chests, ladders, beehives, leaf piles, bookshelves) only boards and wooden chiseled bookshelves were left, two looks not worth a mod (#608).
- Convenient Decor (asked for 2026-11-29, left out by Ian): Fabric 1.21.1 only, no NeoForge build, and All Rights Reserved, so no port (#601).
- Asked for 2026-11-29, left out as overlaps (docs/progression/design-calls-mod-wave-1129d.md): Create: Copper & Zinc (renewable copper and zinc from veridium and asurine, the exact route cut under rule 5), Copper Age Backport (Friends&Foes owns the copper golem; its shelves and copper chests repeat Handcrafted and storage; its copper gear is cut; a beta), Aquaculture 2 (Tide is the one fishing engine, as above) and Fishermen's Trap (a second way to catch fish beside Tide; Crabber's trap is the bait trap, for shellfish).
- Ceramics (#776, #856; left out 2026-11-30): its one kept verb, the clay bucket carrying water before iron, is Meadow's wooden bucket already (rule 1), and its required Mantle shares the mod id `mantle` with Neo Tinkers' Neo Mantle, which lacks the classes Ceramics calls, so the two cannot load together.
- Immersive Portals (the Sodium/Iris/DH compat fork; removed 2026-11-30, Ian, #1228): its portal-aware raycasts, entity-tracking overwrites and extra world renderers cost every player all the time for a handful of see-through doorways. Exile Core's `SeeThroughPortals` stays as the extension point and returns empty, so the Descent, the Twilight pool and factory doors take their plain-teleport fallbacks; Exile Compat's four Sable patches for it went too.
- Create: All the Soup as You Go (asked for 2026-11-30, merged): Delightful Creators already has a fluid for every soup and the spout that bowls it, so a second set of soup fluids would be one job done twice (rule 1). Its one new verb, draining a bowl of soup on an Item Drain, is now fourteen rows in Exile Core's beverage table (`exile/beverages/soups.json`) that drain into Delightful Creators' fluids. Its suspicious-stew fluid is not kept (docs/progression/design-calls-mod-links-1130.md).
- Create: Transcontinental (removed 2026-12-01, Ian: "get rid of the infinite railway"): world generation laid Create track between nodes about 512 blocks apart across the whole world. Roads are the world's travel network now (Via Romana, #1462), and town roads bend round the terrain; players build railways with Create at Act 5.
- Create: Infinite Railways (cut, #1322): its generated network and starting train conflict with Ian’s later #1463 decision to remove infinite railway generation; see DESIGN-CALLS. Desk review only, not play-tested.
- Grappling Hook Mod (asked for 2026-11-29, left out): ParCool's grappling hook owns grappling at Agility 60, and Create SA's whisk already merged into it (cuts.md). One mod per job (docs/progression/design-calls-mod-wave-1129f.md).
- Ender IO (#1230; cut 2026-11-30, Ian: "Rebuild wires, drop it"): only its conduit bundle was kept, as the four energy wire colours, and everything else was cut. Exile Core now has its own wires and facades (`exile_core:wire_bundle`, docs/wiring-conduits.md) with the same ids where Ender IO had them, so the jar and Ender Core left the pack.
- Fast Item Frames (#881; cut 2026-11-30): it turns a placed item frame into a block, which breaks Botania's item-frame filters (hopperhock, corporea funnels and the like) and Botania warns at every launch. Botania's mechanics outrank a cheaper-to-draw frame; More Culling already culls frames, and vanilla's frames stay.
- Krypton Reno (`krypton-fnp`; cut 2026-11-30): its server mixin redirects the same `getCipher` call in `ServerLoginPacketListenerImpl` that e4mc redirects. Krypton wins, e4mc's required redirect fails ("Critical injection failure"), and every singleplayer world disconnects with "failed to connect", leaving the world locked. Its config cannot turn that mixin off. e4mc is how the group hosts, so it stays; Krypton's bandwidth savings don't matter for four players.
- YUNG's Better Strongholds (`yungs-better-strongholds`; cut 2026-12-01): Ian, "Ditch strongholds". The world is a finite disc, and the Sealed Gate (Exile Wilderness landmark, three in the Hardlands) holds the End portal instead; eyes of ender fly to it. Vanilla's stronghold set is switched off in `datapacks/exile-world`.
- Create: Harmonics (`create-harmonics`; cut 2026-11-30, Ian): on first launch it stops at a "Some libraries are missing" screen to download yt-dlp and FFmpeg, outside binaries a player shouldn't have to fetch. Its one verb (the andesite jukebox playing the brass ethereal record) goes with it; vanilla jukeboxes stay, and Kotlin for Forge stays for its other users.
- Create Ore Excavation (#1043; cut 2026-11-30): its endless ore veins break finite early and repeat Immersive Engineering's excavator, the pack's one vein system (finite mineral veins, Act 6); zinc and lead come from exile-ores. Every recipe was off and every item hidden before the jar left.
- Unloaded for being outside progression (#1105; cut 2026-11-30, Ian: "remove from the loading and storage anything that is outside of the progression"): every item each of these brings was already cut in the ledger, and no kept mod needs them, so their blocks, states, models and worldgen no longer load. Create: Stats & Power (`create-graphs-power`; a third power network with RPM/su/FE readouts, 188 blocks and 78k block states), Create: Power Grid (`power-grid`; a second electricity simulation), Create: Better Motors (`create-better-motors`; stat tiers of the Crafts & Additions motor) with Better Library, its only user, Create: Wooden Sails (`create-wooden-sails`; Things and Misc's sails are the one set), Create: Power Loader (`create-power-loader`; chunk keeping is Exile Commons'), Create: Mixed Casing (`create-mixed-casing`; Create Encased covers every wood), Create Chromatic Return (`create-chromatic-return`; Create's own refined radiance and shadow steel) Create: Metallurgy (`create-metallurgy`; the Tinkers smeltery and foundry are the one melting and casting system) and Create: Better Material (`create-better-material`; tuff crushing is Create's own, and its lava-and-cobblestone tuff was an ore generator). `tools/progression/unload.py` finds the next ones.
- Create Stuff 'N Additions (#1106; cut 2026-11-30): its gadgets, tools and armor were cut for Tinkers; the brass cube merges into Create's brass block, and its nine kept recipes (coral revival, sponge filling and pressing, crying obsidian and name tags by haunting) use only Create's and vanilla's recipe types, so `datapacks/exile-progression/data/create_sa/recipe` serves them without the jar.
- Create: New Age (#1106; cut 2026-11-30, Ian: "given our work adding Satisfactory and Factorio, do we need anything from New Age?"): only its solar heating plate and heat pipe were left after waves 1 and 2 and Ian's fission ruling. The factory engine grid's generators (biomass burner Act 6, geothermal vents Act 7) and Oritech's big solar panel (Act 8) cover power without them, so the jar's 54 ids leave the heap.
- Better Clouds (`better-clouds`, #884; cut 2026-12-07, Ian, #2668): its cumulus band sat right under the Welkin's cloud layer at 256, and on a Mac (OpenGL 4.1) it ran on fallbacks that showed its cubes. The cloud layer's underside is the overworld's overcast and WS&T's storm fronts are the weather you see coming; Exile Wilderness stops vanilla's clouds in the overworld (`OwnCloudsMixin`) so no third layer comes back at 192

## Set aside

- Diagonal Fences (cut 2026-12-01, Ian, #1360): 433 hidden blocks and 225,280 block states, about 100 MB of the 8 GB heap. Diagonal Walls and Diagonal Windows went the same way on 30 Nov (#1047). In an existing world a fence joined diagonally is one of its blocks, so it is lost.
- None. Create Aeronautics, Sable and Create Cosmonautics were set aside on 2026-11-29 for tick lag and brought back the same day (Ian: "we like them"): Sable steps once per tick and `exile_compat`'s `SABLE_IDLE_PHYSICS` patch skips the physics step in a dimension with no sub-level (#203).

## mods asked for 2026-11-29 (evening wave): pinned, fits pending

Pinned by `packwiz modrinth add` on branch `claude/mod-wave-1129c`; ledger, gating and cuts not yet written (boot test deferred to #632).

| Name | Slug | Version | License | Role and pending fit |
| --- | --- | --- | --- | --- |
| ME Requester | `merequester` | 1.21.1-1.5.1 | LGPL-3.0 | Ian asked for it again, reversing the 28 Nov "out": one block keeps chosen items and fluids in stock (fewer clicks than a level emitter and crafting card per item). Act of AE2; late-tech ledger rows pending |
| Terra Curio | `terra-curio` | 1.1.1 | LGPL-3.0 | 150+ Terraria accessories into the accessory pool (docs/accessories.md), ledger `accessories.csv`. Standalone again since Confluence was dropped (Ian, 2026-12-09); Modrinth's newest for 1.21.1 is 1.1.1, which the ledger and the crafting-stump combos were written against. Pending: cut its duplicates of Artifacts, loot by act, recipes onto pack materials |
| Trail&Tales Delight | `trailtales-delight` | 2.40 | MIT | Farmer's Delight dishes from 1.20 content (cherry, pitcher, sniffer egg). Food family fit pending (fit_kitchen_mods pattern) |
| GravelMiner | `gravelminer` | 21.1.3 | ARR | Breaks falling gravel that drops into a mined gap. QoL, no items; needs Balm (in the pack) |
| Fish of Thieves | `fish-of-thieves` | 21.1.3.1 | MIT | Sea of Thieves fish as mobs. Pending: its catches into Tide's tables (Tide is the one fishing engine, #322), its 24 placed features, 3 structures and fishing loot against the rings and acts |
| Twilight's Flavor & Delight | `twilight-delight` | 3.2.10 | LGPL-2.1 | Twilight Forest food for Farmer's Delight, at Twilight's act. Food family fit pending |
| Display Delight | `display-delight` | 1.7.0 | LGPL-3.0 | Places Farmer's Delight foods in 3D (397 food blocks) and food plates. Ian: "should extend to everything": every food in the pack sets down, through Exile Core's set-down group (`storage/SetDown.java`) for foods Display Delight has no model for. Its wandering-trader emerald trades go (rule 8) |
| Effortless Building | `effortless-building` | 4.2 | LGPL-3.0 | Mirrors, arrays, build modes and replace mode (block swap), survival places from the inventory. Fitted (#2186): reach and block caps by Construction (rules `BuildingCaps`, Core `compat/effortless`), as FTB Ultimine by Mining; 3 blocks at Construction 0 |

- Players Drop Heads (asked for 2026-11-29): its 1.21.1 build is a data pack (the mod jar is Forge/Fabric only), and the pack ships no loader for third-party data packs (datapacks/README.md), so Exile Core does the same job: a player killed by another player drops their own head (`hunt/HuntEvents.onPlayerDrops`).
- Cyberspace (asked for 2026-11-29; Ian: "Gate at Act 7+"): pinned. Ian, 2026-12-05: the pack's one pocket world, made an extension of AE2; Iron's pocket dimension is cut (#2375). A per-player 4096x4096 pocket dimension with survival flight, ARR. Opens at Act 7 at the earliest: its dimensions go behind Exile Core's dimension lock as the Aether's do, and its Virtual Machine's parts at Act 7 in the late-tech ledger (fit pending).
- Minerally (asked for 2026-11-29, "add support for naturally all the ores"): Fabric 1.20/1.21 only and ARR, so no port. Its idea, ore piles mined several times, crystals, mineral rocks and geodes, is to be built in the pack for every ore in `datapacks/exile-ores`'s act table.
- More Mob Variants: Renewed (V1.0.0, set aside 2026-11-29, #631): its common code registers payload handlers that load a client class (`RenderLayerParent`, `MoreMobVariants.registerPayloads`), so the dedicated server cannot start. V1.0.0 is the only NeoForge build on Modrinth. It comes back when upstream fixes the dist leak (https://github.com/nyuppo/MobVariantsForge/issues) or an Exile Compat patch moves those handlers to the client.
- Create Aeronautics, Sable and Create Cosmonautics were set aside on 2026-11-29 for tick lag and brought back the same day (Ian: "we like them"): Sable steps once per tick and `exile_compat`'s `SABLE_IDLE_PHYSICS` patch skips the physics step in a dimension with no sub-level (#203).

## Credits: adapted work

Work from outside the roster that the pack adapts into its own code and data, with its author's permission.

| Work | Author | What the pack uses | Terms |
|---|---|---|---|
| Millénaire | Kinniken | Its building plans, village types and village-growth rules, converted into Exile Command town blueprints and layouts (`datapacks/exile-world/data/exile_command/`, by `tools/millenaire/convert.py`) and ported into town growth (`role/growth/`, `libs/exile-rules` `growth/VillageGrowth`) (#2495, #2508) | Adapted with Kinniken's permission; his own files (plans, lists, textures, docs) are not redistributed |
