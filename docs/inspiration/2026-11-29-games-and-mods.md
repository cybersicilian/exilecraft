# Inspiration wave, 2026-11-29: games and mods

Proposals for Ian's verdict, tracked on one issue (see HANDOFF.md triage, human lane). Nothing here is in the pack until it has a verdict.
Once a row is accepted, it moves into the design document (the Design tab for rules, What's in the pack for mods), the mod gets a row in
`pack/ROSTER.md` and the redundancy audit, and the work gets an issue of its own.

Every row was checked against the pack's rules before it went here:

- **One system per job.** Each row names the job it does and the system it hooks into. If it overlaps a row of the redundancy audit, it says how that is settled.
- **Verbs, not numbers.** Each idea gives something to do, build, read or reach. None adds only a bigger number.
- **A place on the map.** Each row has an act, an owner mod, an input and an output.
- **Skeuomorphic first, server first.** Things live in the world, not in menus. Nothing ticks per block or per entity every tick.
- **Our own content.** We take mechanics, never names, characters, art or music. Every mod is renamed and retextured to the style guide.

Earlier waves already took ideas from Abiotic Factor, Dwarf Fortress (Living world), Vintage Story (By hand), Terraria with Calamity and Thorium,
TerraFirmaCraft, Valheim, RimWorld, Stardew Valley, Satisfactory and Factorio. This wave leaves those alone and uses new sources.

## Status (2026-11-29)

- **In the pack**, on branch `claude/inspiration-mods` (worktree `.claude/worktrees/inspiration-mods`): Carry On, Diagonal Fences, Walls and Windows, Just Mob Heads, Toni's Immersive Lanterns, Dynamic FPS and Controlling, with their libraries. The libraries are Puzzles Lib, Collective, Accessories, the Accessories Compatibility Layer, owo-lib, TxniLib, Sodium Dynamic Lights and Searchables. The rows are in `pack/ROSTER.md` and boot runs 14 to 17 are in `pack/BOOT-TEST.md`.
- **Roofing and stone pass (#320)**, on branch `claude/roofing-stone-pass-9ee407`: Macaw's Roofs and Stoneworks are in, with Quark's thatch (on by default) as the one thatch. Ledger, Chipped groups, the stone family and the one-block-per-job settlement are in `docs/progression/families/decor.md`. In-game checks: #355.
- **Configs shipped:**
  - Just Mob Heads' random drop chance is 0, because #299 drops heads by kill count instead.
  - Carry On picks up no entities (its entity whitelist is empty) and can't lift Lootr containers. The Construction gate is #298.
- **Immersive Lanterns and the slot systems.** The lantern needs Accessories, and the pack uses Curios. The Accessories Compatibility Layer runs every Curios item on Accessories, so there is one slot screen for everything, as the one-mod rule asks. With it, every mod loads on a dedicated server with no Accessories or Curios errors. Two things are still unchecked and need a client:
  - The belt lantern renders and lights the area.
  - The Curios users still work through the layer: Iron's Spells, Apotheosis, ParCool, AE2 wireless terminals, Create Big Cannons and the Ornithopter Glider. The layer doesn't yet implement Curios' active states or `ICurioSlotExtension`.
- **Not yet booted to a world.** `main` itself no longer reaches `Done`: Create's sequenced-assembly parser fails at datapack load (#308). A control boot without the new mods fails the same way.

## Settled by agents (2026-11-29, #274)

Ian handed the rows still open to agents under the design rules (lean over elaborate). The reasons are in
`docs/progression/DESIGN-CALLS.md` § "games-and-mods wave, the rows left open"; each In and Try row gets an issue.

| Part | In | Try | Out |
| --- | --- | --- | --- |
| 1 (ideas) | 9 thermals and lightning; 5 goes to the Reaches (#434); 3, 7 and 11 were already in (#321, #365, Chalk) | | 1, 2, 4, 6, 8, 10 |
| 2 | Chalk, Create: Train Perspective | | Comforts, Create: Sound of Steam, Mutant Monsters, Shoulder Surfing Reloaded, LambDynamicLights, Snow! Real Magic!, Camera Overhaul, Simple Clouds |
| 4 | Fairy Lighting, Snow Under Trees, Mouse Tweaks, Simple Backups (Bedspreads is pinned) | Mannequins | Spawn Animations |
| 5 | Banner Flags, Fast Item Frames, Better Clouds | Nyf's Spiders | Dark Paintings, YUNG's Menu Tweaks |

## Shortlist: most value for the work

1. **Tide 2 as the fishing engine.** It answers the Fishing tab's open question, and Frontier ships data instead of building fishing from scratch.
2. **Exposure cameras** as the bestiary's second study tier. Photos feed the map, museums and memorials, and the film gives silver a job.
3. **A town museum**, a Commons room type the whole group fills together.
4. **Deep-mine hazards:** firedamp, the canary cage, the Davy lamp and telegraphed cave-ins.
5. **One building rule per Reach**, so each Reach teaches a new way to build.
6. **Macaw's Roofs, Paths, Bridges and Windows.** They close #168's roof-shingle gap and feed room scoring.
7. **Create: Integrated Farming's net** as the Fishing tab's trawler.
8. **Enhanced Celestials' Harvest Moon** to open an autumn Friendsgiving feast (Part 3).

## Part 1: ideas from games

Take means as described, change means reshaped to fit a system we already have, fold in means it becomes part of an existing feature.

| # | Idea | From | Verdict | Where it lands | Act | Owner | Clash and how it is settled |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Constellations** | Grim Dawn's devotion | Change | Each Starfall crater holds a cold shard shrine. Restoring it with that act's parts lights a star on the star chart. A complete set of stars adds a node to the Ledger's perk constellations (the Settle, Make and Fight pages already draw perks that way), and each node's effect is a proc verb ("a critical hit calls down a falling shard", "standing in rain charges your next blow") | 1+ (the Act 8 star chart shows them all) | Core (talent tree), world generation (craters) | Would be a second tree with its own currency. Settled: no new points. The new nodes are perks that a shrine unlocks, bought with the same points as any other perk |
| 2 | **Rumor map** | Outer Wilds' ship log | Take | Lore books, recorder logs, townsfolk gossip and Chronicle events add rumor cards to a Ledger map page, drawn as threads between places. A rumor resolves when you stand where it points. Some doors open on knowledge alone: a tuning sequence copied from a log opens an artificer vault, with no key item | 0+ | Core (Ledger), Legends (Chronicle), world generation (lore books, #45) | Overlaps Legends' Chronicle. Settled: the Chronicle records what happened and the rumor page points ahead. One data set, two pages |
| 3 | **Deep-mine hazards** | Deep Rock Galactic, and real coal mining | Take | Firedamp collects below a depth line and in coal and sulfur seams, in tunnels with no airflow, and a naked flame near it explodes. A tunnel is sampled when a block is mined, as the room scanner samples rooms, so nothing ticks. The counters are physical: a caged canary that goes quiet, a Davy lamp whose flame lengthens and turns blue, and Create fans for ventilation. A wide unsupported span may drop gravel in a cave-in that is telegraphed first by falling dust, and timber props stop it | 1 to 3 | Core (hazards, the Abiotic Factor row) | Hazards already come from climate and pollution. Settled: firedamp is one more pollution species, not a new meter |
| 4 | **Crater digs** | Path of Exile's Expedition | Change | Buried artificer caches in a Starfall crater show as Resonance pings. You lay a line of blasting charges (Create Big Cannons powder) and choose which pings it reaches. Each ping you reach adds loot and wakes a guardian | 2+ | Frontier (crater event) | Would be a second dungeon system. Settled: the map device stays the instanced dungeon. Digs happen in the overworld and are finite: a crater's caches run out |
| 5 | **One building rule per Reach** | Factorio: Space Age's planets | Take | Each Reach changes one rule, so each teaches a new way to build. **Gearward:** FE does nothing there, only rotation works, and a stalled machine seizes until it is freed. **Kiln:** heat is free everywhere and cooling is the bottleneck; goods cooled too fast crack. **Stormwire:** no ore generates, so everything comes from salvaging wrecks through teardown (#37). **Prism:** power is carried by light along mirrors, and a shadow cuts it | 10 | Frontier (Reaches), Core (rules) | None. Each rule applies only inside its own dimension |
| 6 | **Town laws and winter heat** | Frostpunk | Change | Each settlement keeps a Book of Laws on the town hall lectern, held open like the Ledger. Each law trades mood for output: long shifts, a soup kitchen, a cemetery (Legends' graves), a curfew. In winter (Serene Seasons) residents need a heated home, and a town boiler heats a radius through steam pipes | 2+ | Commons | Mood already exists. Settled: each law is a `MoodModifiers` source, not a second mood system |
| 7 | **The museum** | Animal Crossing and Stardew Valley's museums | Take | A MUSEUM room type. Display cases, plinths and wall frames each hold one bestiary trophy, fish, fossil, Starfall shard or photograph. Each new donation raises the town's prestige (an arrival condition for some residents) and adds a Chronicle line. A complete wing gives a decor reward. The whole group fills one museum together | 1+ | Commons (room type), Core (bestiary), Legends (Chronicle) | Overlaps Legends' plaques. Settled: the museum is a room type that uses the same display blocks as memorials |
| 8 | **Treasure trails** | RuneScape's clue scrolls | Take | Torn survey slips drop from fishing crates, mob loot and ruins, in three tiers. Each slip is a chain of 3 to 8 steps: a sketch of a landmark, a bearing and pace count walked with the compass and survey chain, a sextant fix (Act 3), a riddle that points to a townsperson. The casket at the end holds cosmetics, decor and furniture with value rows, never stats | 1+ | Core (map, Exploration) | None. The rewards feed room scoring |
| 9 | **Thermals and lightning** | Breath of the Wild | Take | Campfires, forges and lava throw up thermals that lift Ornithopter gliders and Exile Tinkers wings. Thunderstorms strike players who carry exposed metal gear, and a copper rod modifier draws the strike on purpose, which ties in with the Gale Orrery's summon and the Stormwire | 0 to 5 | Core (climate), Exile Tinkers | None |
| 10 | **Prosthetics before implants** | Kenshi | Change | A First Aid limb held at zero long enough breaks (broken, never gone). You can splint it to heal, or fit a prosthetic that brings its own verb: a peg leg and hook (Acts 0 to 1; the hook climbs ropes), then a brass servo limb (Act 3; it carries heavy blocks). Prosthetics sit in the body-part slot that implants use later, so the Act 7 implants upgrade what is already there | 0 to 7 | Core (body), CelesTech fork | Would be a second implant system. Settled: prosthetics are the implant system's early tier |
| 11 | **Notes for friends** | Dark Souls' messages | Fold in | The Chalk mod (Part 2): marks and arrows on any block face, made from the soft chalk stone that By hand already breaks. Friends mark mines, routes and warnings for each other | 0 | Pack (Chalk) | None. It extends the chalk-on-slate surfaces of Acts 0 to 2 |

**Dropped by Ian (2026-11-29).** Part breaks and spoor (Monster Hunter), the twelve sleepers (Return of the Obra Dinn) and PlayerRevive: too elaborate for what they add. Simple Radio (Part 3) is dropped too.

**Considered and dropped.** Hypixel Skyblock's collections: research by study and teardown already covers it. Thirst, from Don't Starve and others: the body has one meter, calories. Seasonal giants: every boss needs a rung with a core, and seasonal events belong to the Stardew-style festivals. Sanity: the Resonance modes already bring the dread.

## Part 2: mods

Every mod was checked on Modrinth on 2026-11-29 for a NeoForge 1.21.1 build. The version column shows the newest build and its date.
Licenses marked custom or ARR need a reading before we ship, as with Macaw's Furniture.

### Fills a job that is already planned

| Mod | Checked | License | Verdict | How it fits | Act | Clash and how it is settled |
| --- | --- | --- | --- | --- | --- | --- |
| [Tide 2](https://modrinth.com/mod/tide) | 2.1.1, 2026-08-03 | MPL-2.0 | Fork the engine | Catch tables by biome, depth, weather, time of day and moon, plus lava and void fishing, a catching minigame, 100+ fish and a fishing journal: what the Fishing tab asks for. Its rod upgrades (hooks, lines, bobbers) become Exile Tinkers rod parts, its journal becomes a Ledger page, and its fish are renamed and joined by Frontier's per-biome fish as data | 0+ | Frontier owns fishing. Settled: Tide is the engine and Frontier ships the data, as Iron's Spells runs under the foci. Its vanilla-rod path goes |
| [Create: Integrated Farming](https://modrinth.com/mod/create-integrated-farming) | 1.4.4, 2026-11-18 | LGPL-3.0 | Try | Its Create fishing net is the Fishing tab's trawler net, and its roosts and harvesters automate animals | 3 | Overlaps RightClickHarvest and Create's harvester. Settled: keep the net and roosts, hide the rest |
| [Macaw's Roofs](https://modrinth.com/mod/macaws-roofs) | 2.3.2, 2025-05-04 | ARR | In | Roofs in every wood and many stones. This closes #168's roof-shingle gap, and the room scanner can read a roof material | 0+ | None: building blocks fall under the decor rule (rule 6). Every Compat already completes Macaw's sets for every wood |
| [Macaw's Paths and Pavings](https://modrinth.com/mod/macaws-paths-and-pavings) | 1.1.1, 2025-09-24 | MIT | In | Roads and paths for Commons' road links and town plans | 0+ | None |
| [Macaw's Bridges](https://modrinth.com/mod/macaws-bridges) | 3.1.2, 2026-02-15 | ARR | In | Rope and timber bridges for the finite-world terrain Tectonic makes | 1+ | Supplementaries rope stays for climbing; bridges are decor |
| [Macaw's Windows](https://modrinth.com/mod/macaws-windows) | 2.4.2, 2025-12-10 | ARR | In | Shutters, curtains, blinds and parapets. Room scoring already counts windows | 0+ | Create's windows stay as the glass; Macaw's adds the furnishings around them |
| [Macaw's Fences and Walls](https://modrinth.com/mod/macaws-fences-and-walls), [Doors](https://modrinth.com/mod/macaws-doors) | 1.2.1 and 1.1.5 | MIT | Try | More styles. Each style multiplies the art for our three woods, so take them only if Every Compat and the art pipeline cover them | 0+ | Logical completion (rule 5) |
| [Comforts](https://modrinth.com/mod/comforts) | 9.0.5, 2026-01-24 | LGPL-3.0 | In | A sleeping bag (Act 0, hide and straw) and a hammock (Act 1, cordage): you rest without setting your spawn and without the home bonus. It is an outpost's bed until a room is built there | 0 to 1 | Fatigue (#21) is folded into the home multiplier. Settled: away from home you get rest but no bonus |
| [Exposure](https://modrinth.com/mod/exposure) | 1.9.21, 2026-11-09 | MIT | In | Cameras, film rolls and a darkroom, with photos you print and hang. Act 3: a brass body, a glass lens, film coated with silver salts (a ChemLib compound, which gives silver a job) and chemistry for the developer. A photo studies a mob (the faster tier of the sketching kit's verb), pins a landmark on the map, and hangs in museums and memorials | 3 | The sketching kit already studies mobs. Settled: hand tier, then machine tier, of the same verb. Its darkroom screen must take the UI kit |
| [Chalk](https://modrinth.com/mod/chalk-mod) | 2.0.4, 2026-11-27 | MIT | In | Marks and arrows on any block face (idea 11). Chalk comes from soft chalk stone or calcite | 0 | None |
| [Naturalist](https://modrinth.com/mod/naturalist) | 2.0.7, 2026-10-21 | Custom | Confirm | Already the lead pick for passive animals, and now confirmed on NeoForge 1.21.1. Each species needs a bestiary page | 0+ | Read its license before we redistribute |
| [Deeper and Darker](https://modrinth.com/mod/deeperdarker) | 1.4.1, 2026-06-05 | AGPL-3.0 | Try | The Otherside, through a portal in an Ancient City, gives rung 6 (the Warden and its Echo Heart) a place of its own. Its sculk materials become Tinkers materials, and its gear is cut or converted under the gear rule | 6 | Our big dimensions are the Reaches. Settled: the Otherside is small and stays at Act 6; it is not a pillar |
| [Mutant Monsters](https://modrinth.com/mod/mutant-monsters) | v21.1.1, 2025-11-17 | AGPL-3.0 | Try | Dissonance elites: sour Resonance mutates vanilla mobs. Each is renamed and retextured, with a bestiary page and a Dissonant drop | 2+ | Its last release is a year old, which is a risk |
| [Immersive Melodies](https://modrinth.com/mod/immersive-melodies) | 0.8.5, 2026-11-28 | GPL-3.0 | Borrow (fork) | Playable instruments that everyone nearby hears, with MIDI songs. Its playback engine runs under the bard's Tinkers horn, drum and lute, and our Inspiration rule scores the rhythm | 2+ | The bard class owns instruments. Settled: we use its engine, not its items |
| [Create: Sound of Steam](https://modrinth.com/mod/create-sound-of-steam) | 0.9.2.1, 2026-10-21 | MIT | Check | Steam pipe organs for town halls and the Tolling Ring's chapel | 2+ | Was weighed against Create: Harmonics; Harmonics was cut 2026-11-30 (DESIGN-CALLS) |

### Feel and sound (client only)

These mods add no system, so they need no audit row. Each must pass the fps budget (#36) before it goes in.

| Mod | Checked | License | Verdict | Why |
| --- | --- | --- | --- | --- |
| [Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered) | neoforge-1.21.1-1.5.2, 2026-10-21 | GPL-3.0 | In | Reverb and muffling make caves, halls and the Foundry sound like what they are |
| [AmbientSounds](https://modrinth.com/mod/ambientsounds) | 6.3.11, 2026-10-19 | LGPL-3.0 | In, retuned | Background sound by biome and time of day. Frontier's biomes get their own entries |
| [Particle Rain](https://modrinth.com/mod/particle-rain) | v4.0.4, 2026-11-19 | MIT | In | Rain, snow, sand and fog particles, so the season reads at a glance |
| [Entity Model Features](https://modrinth.com/mod/entity-model-features) and [Entity Texture Features](https://modrinth.com/mod/entitytexturefeatures) | 3.3.14 and 7.2.8, 2026-11-29 | LGPL-3.0 | In | The art pipeline can retexture and remodel any mod's mob from the resource pack, with random, emissive and per-biome variants, without forking the mod. This makes the style guide's retexture rule cheaper |
| [Not Enough Animations](https://modrinth.com/mod/not-enough-animations) | 1.12.7, 2026-11-01 | tr7zw license | In | Friends can see you holding the Ledger or a map in third person |
| [Create: Train Perspective](https://modrinth.com/mod/create-train-perspective) | 1.1.1, 2026-06-07 | MIT | In | The camera leans with the train |
| [Shoulder Surfing Reloaded](https://modrinth.com/mod/shoulder-surfing-reloaded) | 5.3.1, 2026-11-10 | MIT | Try | An over-the-shoulder camera for Better Combat and spells. It must switch to first person while the Ledger is held |
| [LambDynamicLights](https://modrinth.com/mod/lambdynamiclights) | 4.8.11, 2026-08-31 | Lambda license | Try | A held torch or Davy lamp lights the tunnel (idea 3). Measure its cost with Sodium and Iris |
| [Snow! Real Magic!](https://modrinth.com/mod/snow-real-magic) | 12.2.8, 2026-11-27 | MIT | Try | Serene Seasons' snow also settles on slabs, stairs and plants. It changes blocks on the server, so it needs a performance test |
| [Camera Overhaul](https://modrinth.com/mod/cameraoverhaul) | 2.1.2, 2026-09-26 | GPL-3.0 | Optional | Camera roll and sway, each player's choice |
| [Simple Clouds](https://modrinth.com/mod/simple-clouds) | 0.7.3, 2025-08-26 | PolyForm Perimeter | Try last | Storms you can see coming (the Gale Orrery's summon). Iris compatibility is unproven, and its license needs a reading |

### Considered and left out

| Mod | Why |
| --- | --- |
| Aquaculture 2 (ARR) | Tide does the job, and Aquaculture brings its own rods |
| Genshin Instruments | Its names come from another game; Immersive Melodies does the job |
| Hostile Neural Networks (ARR) | Infinite mob drops through a menu. Borrow the idea instead: bestiary data cores at Act 7+, when infinite production starts |
| Iron's Gems 'n Jewelry, Jewelry (RPG Series) | Gems belong to Apotheosis. Borrow building accessories from parts at a jeweller's bench |
| Relics (ARR) | Accessories are Frontier's. Borrow accessories that level by use and gain a verb |
| Alshanex's Familiars (ARR) | Overlaps the magic schools' constructs. Revisit if Summoning wants a companion |
| Bountiful | Living world's notice board does the job, and Bountiful's board is a menu |
| Goety, Spectrum, Forbidden and Arcanus | A second magic system |
| Thirst Was Taken | The body has one meter, calories |
| Serene Seasons Plus | Core's climate owns crop seasons |
| Spelunkery, Galosphere | Their caves overlap the ore table and By hand. Borrow rope ladders and glowsticks |
| YUNG's Cave Biomes | On hold until Frontier's underground biome list is set |
| Create: Hypertubes (Apache-2.0) | On hold for Ian: player tubes are travel, and the audit's vehicle row allows one family |
| Create: Steam Powered | Create's own steam engine already does the job (the power row) |
| Create: Central Kitchen, Create Slice & Dice | Our own kitchen does the job; the ledger already hides Slice & Dice |
| Immersive Paintings | Exposure's prints fill frames, and Immersive Paintings would let anyone upload any image |
| Born in Chaos | Its look doesn't fit the style guide |
| No NeoForge 1.21.1 build | Falling Leaves, Map Atlases, Presence Footsteps, Realistic Torches, Create: Vintage Improvements, Alex's Caves, Visuality, Wares, Tinkers' Levelling Addon, Beautify. Fresh Animations is a resource pack, so check its modpack terms separately |

## Part 3: ideas from Minecraft mods

This part is lean on purpose (Ian, 2026-11-29: the first draft was "a bit too extra"). Each row reuses something the pack already has, or adds one small mod that needs no new system.

### Reuse what the pack already keeps

The progression ledger (`docs/progression/ledger/quark.csv`) already keeps these Supplementaries and Quark blocks. Each can serve a planned feature, so the feature needs no new block.

| Kept block | Act | Job it can take | Owner |
| --- | --- | --- | --- |
| Supplementaries notice board | 0 | Living world's town notice board | Legends, Commons |
| Supplementaries pedestal and statue | 0 | Museum displays (idea 7) | Commons |
| Supplementaries cage | 1 | The canary cage for deep-mine hazards (idea 3) | Core |
| Supplementaries wind vane | 1 | Reads Core's climate wind, so a coming storm (the Gale Orrery's summon) can be read in the world. The ledger already flags this | Core |
| Supplementaries presents | 0 | Festival gifts: wrapped gifts to townsfolk | Commons |
| Quark abacus | 1 | Counts paces between two blocks, for treasure-trail bearings (idea 8) | Core |

### Small mods

Each was checked on Modrinth on 2026-11-29 for a NeoForge 1.21.1 build.

| Mod | Checked | License | Verdict | Idea, and where it lands | Act |
| --- | --- | --- | --- | --- | --- |
| [Enhanced Celestials](https://modrinth.com/mod/enhanced-celestials) | 6.0.2.6, 2026-08-07 | LGPL-3.0 | Try | Lunar events as data. An autumn **Harvest Moon** (with Serene Seasons) speeds crops and opens the towns' Friendsgiving feast. A **Blood Moon** becomes a Dissonance surge. Clash: Frontier owns what spawns at night. Settled: the moon sets the calendar, and Frontier decides what comes | 0+ |
| [Carry On](https://modrinth.com/mod/carry-on) | 2.2.6, 2026-07-26 | LGPL-3.0 | **In (Ian)** | Pick up a block, a chest with its contents included, and carry it in both hands, slowly. Your Construction level sets how heavy a block you can lift (design below). Blocks only, because the Supplementaries cage carries animals | 0 |
| [Diagonal Fences](https://modrinth.com/mod/diagonal-fences), [Walls](https://modrinth.com/mod/diagonal-walls), [Windows](https://modrinth.com/mod/diagonal-windows) | v21.1.x, 2024-11 | MPL-2.0 | **In (Ian)** | Fences, walls and panes connect diagonally. Decor (rule 6) with no new blocks, so logical completion costs nothing | 0 |
| [Just Mob Heads](https://modrinth.com/mod/just-mob-heads) | 1.21.1-9.7, 2026-11-08 | ARR | **In (Ian)** | Hunt trophies in place of Terraria's banners: every 50 kills of a species drops its head, and a mounted head wards a town against that species (design below). Its random drop chance is set to 0 | 1+ |
| [Toni's Immersive Lanterns](https://modrinth.com/mod/immersive-lanterns) | 1.0.6, 2025-01-04 | Custom | **In (Ian)** | Hang a lantern or the Davy lamp on your belt, for light with both hands free. It needs Accessories, Sodium Dynamic Lights and TxniLib; the Accessories Compatibility Layer puts Curios items on the same screen (see Status) | 1 |
| [Dynamic FPS](https://modrinth.com/mod/dynamic-fps), [Controlling](https://modrinth.com/mod/controlling) (with [Searchables](https://modrinth.com/mod/searchables)) | 3.11.4; 19.0.7 | MIT | **In (Ian)** | Client conveniences: less load when the game is in the background, and a search box for key bindings | n/a |

**Borrowed without the mod.** Voice Chat Interaction has no NeoForge 1.21.1 build. Its idea is that your voice sets off sculk sensors and wakes the Warden. That suits rung 6, and it is one event hook in Core on Simple Voice Chat's server API: in an Ancient City, talking is a risk. (Off the table since 2 Dec 2026: Ian dropped Simple Voice Chat.)

**Left out.** Gateways to Eternity is a second encounter system beside Frontier's bosses and raids. Ping Wheel's radial menu breaks the no-menus rule, and Chalk does the lasting marks. Easy Anvils: anvils belong to Tinkers and Apotheosis. Vertical Slabs has no NeoForge 1.21.1 build. (Immersive Weathering was listed here too; a community port, Immersive Weathering: Renewed, went in on 2026-11-29 at Ian's request.) AppleSkin: the HUD is ours.

### Designs for the accepted rows

**Carry On, gated by Construction** (Ian, 2026-11-29; #298). Moving furniture and storage is builder's work, so Construction owns it.

- **Weight classes.** Data tags in Core: `exile:carry/light`, `exile:carry/medium` and `exile:carry/heavy`. A block with no tag takes its class from its hardness, and from the number of stacks it holds if it is a container.

  | Class | Examples | Construction level |
  | --- | --- | --- |
  | Light | An empty crate, barrel, pot, chair or lantern | 1 |
  | Medium | A chest or crate with its contents, a skill station | 20 |
  | Heavy | A Create machine or a vault | 40 |

- **The gate.** Core handles the sneak and right-click with an empty hand before Carry On does. If the block is too heavy, the lift is cancelled and the action bar names the level it needs ("Too heavy: Construction 20"). Core adds no new screen and no new meter.
- **XP.** Setting a block down at least 8 blocks from where you lifted it gives Construction XP by its class, once per move. Setting it down closer gives nothing, so it can't be farmed. That keeps "every action trains exactly one skill".
- **Never carried.** Lootr containers (each player's loot is their own), multiblock parts (Oritech, the storehouse and stockpile posts), Commons' charter and town hall fixtures, Frontier's altars and summon blocks, AE2 drives, and any block a Create contraption holds. Carry On's blacklist lists them all, so the list is the only place to change.
- **Feel.** Carry On's own heavy-block slowness stays on. You can't sprint or climb a ladder while carrying.

**Hunt trophies, Terraria's banner reshaped** (Ian, 2026-11-29: the ward version; #299).

- **The drop.** The bestiary already counts each player's kills of each species. On every 50th kill, that species' trophy drops to the killer. Just Mob Heads supplies heads for vanilla mobs, and its random drop chance is set to 0. Just Mob Heads only has vanilla heads, so every other species (Mowzie's, Twilight Forest, Naturalist, Frontier) gets a **hunt banner**: a banner generated from data, named for the species and coloured from its spawn egg. The ward treats heads and banners the same. Bosses are excluded, since their trophies are their own.
- **The ward.** A trophy mounted inside a settlement's bounds (Commons) stops that species spawning naturally within those bounds. Players within 16 blocks of it see that mob's bestiary weaknesses stage, even if they haven't studied it. Frontier's raids are unaffected: raiders are sent, and they don't spawn naturally.
- **Cost on the server.** Each settlement keeps a small set of warded species, and the spawn check looks a species up in that set. Nothing ticks.
- **Elsewhere.** A trophy is decor with a value row (room score) and counts as a museum exhibit (idea 7).
- **As built (#299).** Kills are their own tally (Core `hunt/HuntTrophies`), because a sketch is a study but not a kill. A hunt banner is a vanilla banner: its field is the dye nearest the spawn egg's background, and it carries our hunt trophy pattern (a horned skull over crossed spears, `tools/textures/hunt_trophy_pattern.py`) in the dye nearest the egg's spots. That way it hangs on walls, flies from Banner Flags and goes on Bedspreads with no code of ours. Every trophy carries the `exile_core:trophy` component. The placed block keeps the component, so the ward never maps head textures back to mobs. The spawn check runs on `SpawnPlacementCheck` (natural and chunk-generation spawns only), as one lookup in a species index rebuilt only when a trophy goes up or comes down. Still to do: the bestiary reveal (#364, once #19's book lands), the museum (#365), and trophies on stands or hung before a town is founded (#367).

## Part 4: a further lean wave (2026-11-29)

Built on what Ian liked in Part 3: small decor, physical feel and invisible conveniences, with no new systems. Each was checked on Modrinth on 2026-11-29 for a NeoForge 1.21.1 build.

| Mod | Checked | License | Proposed | Why, and where it lands |
| --- | --- | --- | --- | --- |
| [Stoneworks](https://modrinth.com/mod/stoneworks) (Fuzss, like the Diagonal mods) | v21.1.0, 2024-09-17 | MPL-2.0 | In | Cobbled, bricks, tiles, pillars and **shingles** for every vanilla stone, with stairs, slabs and walls, all from the stonecutter. It fills the stone family's members (rule 5), and stone shingles join Macaw's Roofs for roofing |
| [Fairy Lighting](https://modrinth.com/mod/fairy-lighting) | 8.0.16, 2026-08-26 | MIT | In | Light strings, pennants and garlands, for festival halls and the Harvest Moon feast. Check the fps cost of long strings |
| [Bedspreads](https://modrinth.com/mod/bedspreads) | 7.0.0, 2025-04-10 | LGPL-3.0 | In | Banner patterns on beds. Decor only, and it pairs with the hunt banners |
| [Mannequins](https://modrinth.com/mod/mannequins) | 3.0.0-rc.1, 2025-11-19 | GPL-3.0 | Try | Poseable mannequins and statues to show off Tinkers armour at home and in the museum. The mannequin is also a training dummy you can hit to test a weapon. It gives no XP, so it can't be farmed |
| [Snow Under Trees](https://modrinth.com/mod/snow-under-trees) | v1.7, 2026-11-15 | MIT | In | Snow settles under trees as well, and it supports Serene Seasons and Terralith. Server side only |
| [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite) | 1.6.13, 2026-09-25 | LGPL-2.1 | In | Dropped items lie flat on the ground instead of spinning in the air |
| [3D Skin Layers](https://modrinth.com/mod/3dskinlayers) | 1.11.4, 2026-10-18 | tr7zw license | In | Friends' skins render in 3D. Client only |
| [Presence Footsteps (NeoForge port)](https://modrinth.com/mod/presence-footsteps-forge) | 1.1.0, 2026-01-13 | MIT | Try | Footsteps sound like the material underfoot, which fits the sound kit. It's an unofficial port, so it needs a fps check |
| [Spawn Animations](https://modrinth.com/mod/spawn-animations) | 1.11.6, 2026-09-29 | Custom | Try | Hostile mobs dig out of the ground instead of popping in. It's a server-side data pack. Read its license |
| [Mouse Tweaks](https://modrinth.com/mod/mouse-tweaks) | 2.26.1, 2024-08-17 | BSD-3-Clause | In | Drag and scroll to move items in the screens we keep. Client only |
| [FancyMenu](https://modrinth.com/mod/fancymenu) and [Drippy Loading Screen](https://modrinth.com/mod/drippy-loading-screen) | 3.11.0 and 3.1.5 | DSMSL | In | Puts the title and loading screens in the UI kit (brass and parchment), so no screen keeps vanilla's look. Read its license (DSMSL) for modpack use |
| [Simple Backups](https://modrinth.com/mod/simple-backups) | 4.0.30, 2026-04-22 | Apache-2.0 | In | Scheduled world backups for the friends' server. Server only |

**Left out of Part 4.** Another Furniture: Handcrafted owns furniture. Visual Workbench: the vanilla crafting table is on its way out (#170). Illager Invasion: Frontier owns raiders. Ambient Environment: AmbientSounds already does it. No NeoForge 1.21.1 build: Better Lanterns, Eating Animation, Loot Beams, ClearDespawn, Puddles, Leaf Piles, Wakes, Better Campfires, Clear Skies.

## Part 5: more mods (2026-11-29)

Ian approved six bundles: hunt trophies, the roofing and stone pass, the deep mine, Tide 2 as the fishing engine, the look pass and moving house. They were sent to the main thread to become issues. The mods below are a further lean sweep, each checked on Modrinth for a NeoForge 1.21.1 build.

| Mod | Checked | License | Proposed | Why, and where it lands |
| --- | --- | --- | --- | --- |
| [Banner Flags](https://modrinth.com/mod/banner-flags) | 3.1, 2026-06-11 | ARR | In | Banners hang as flags on fences and posts. Hunt banners can fly over a town, and it suits the roofing and stone pass |
| [Fast Item Frames](https://modrinth.com/mod/fast-item-frames) (Fuzss) | v21.1.6, 2025-09-04 | MPL-2.0 | In | Item frames are cheaper to render and can be coloured or made invisible: museum labels and shop counters |
| [Dark Paintings](https://modrinth.com/mod/dark-paintings) | 21.1.7, 2025-10-16 | LGPL-2.1 | Try | More paintings, for decor and room score. Check that they fit the style guide's look |
| [Better Clouds](https://modrinth.com/mod/better-clouds) | 1.13.11, 2026-09-29 | MPL-2.0 | In (in place of Simple Clouds) | Vanilla-style volumetric clouds with a clear license. Check that it works with Iris |
| [More Culling](https://modrinth.com/mod/moreculling), [Sodium Extra](https://modrinth.com/mod/sodium-extra), [Reese's Sodium Options](https://modrinth.com/mod/reeses-sodium-options) | 1.0.11; 0.9.6-beta.2; 2.2.7-beta.1 | GPL-3.0 / LGPL-3.0 / MIT | In (fps budget, #36) | Client performance and Sodium's settings. Leaves and item frames are the cost in a forested pack |
| [FastSuite](https://modrinth.com/mod/fastsuite) | 6.0.7, 2026-06-19 | ARR | In | Faster recipe lookups. With this many recipes and Create automation it pays off on the server |
| [Noisium](https://modrinth.com/mod/noisium) | 2.3.0, 2024-08-21 | LGPL-3.0 | Try | Faster world generation for Chunky pre-generation. Test it with Tectonic, Lithostitched and Distant Horizons |
| [Better Beds](https://modrinth.com/mod/better-beds) | 1.4.0, 2024-06-17 | MIT | Try | Beds render as models instead of block entities, which helps a town full of homes. Check it with Bedspreads |
| [Nyf's Spiders](https://modrinth.com/mod/nyfs-spiders) | 3.0.2, 2026-09-29 | LGPL-2.1 | Try | Spiders climb walls and ceilings as real spiders do. It's a behaviour change only, and suits the Splinter Matriarch's brood |
| [YUNG's Menu Tweaks](https://modrinth.com/mod/yungs-menu-tweaks) | 2.1.2, 2025-02-04 | LGPL-3.0 | Try | Tidier world-creation and selection screens, alongside FancyMenu |

**Left out of Part 5.** More Banner Features: banners as capes and hats are cosmetics we don't need. Nyf's Quivers: quivers belong to Frontier's accessories. Inventory Profiles Next: it clashes with the 1x1 inventory and pack frames. Xaero's World Map: the Ledger map does the job. Create: Enchantable Machinery: enchanting has one path. Realistic Bees: Complicated Bees owns bees. Exposure is already proposed in Part 2.

**Ian's calls on Part 5 (2026-11-29).** The client performance suite is approved: More Culling, Sodium Extra, Reese's Sodium Options, FastSuite, Noisium (on trial) and Better Beds (on trial). Immersive Armor HUD is inspiration only: borrow its idea of showing durability beside the hotbar, in our HUD's style, on Core's HUD plate. Combat Roll comes in as a feature built on ParCool's roll, not as a mod. The Agility skill gates the roll, it costs stamina, and its invulnerability frames are the dodge. That makes it Agility's combat verb, with no second movement system.

## Part 6: bigger content mods (2026-11-29)

These are larger mods, each checked on Modrinth for a NeoForge 1.21.1 build. A big mod brings its own systems, so each proposal says what we keep and what we cut. "Borrow" means we take the idea and not the mod.

| Mod | Checked | License | Proposed | What we'd keep, and where it lands |
| --- | --- | --- | --- | --- |
| [Aquamirae](https://modrinth.com/mod/aquamirae) | 7.2.13, 2026-10-17 | Obscuria license | Try | An icy-ocean ship graveyard with deep-sea creatures and a captain boss. It gives the oceans a place at Acts 3 to 5. The boss gets a rung and a core, or becomes a mid-boss. Its gear is cut or turned into Tinkers materials. Read its license |
| [Deeper and Darker](https://modrinth.com/mod/deeperdarker) | 1.4.1, 2026-06-05 | AGPL-3.0 | Try (already in Part 2) | The Otherside, as the Warden's own realm at Act 6 |
| [The Undergarden](https://modrinth.com/mod/the-undergarden) | 0.9.6, 2026-04-02 | ARR | Borrow | A whole underground dimension: too big beside the Reaches. Borrow its idea of a deep-cave layer for the deep mine |
| [The Aether](https://modrinth.com/mod/aether) | 1.5.10, 2025-09-28 | Custom | **In** (Ian, 2026-11-29) | Was out (Twilight Forest took its slot, the Gearward is the sky world); Ian asked for it. Acts 5-7, opened by the Gale Orrery, with Integrated Aether: [the proposal](2026-11-29-the-aether.md), `docs/progression/families/aether.md` |
| [Immersive Engineering](https://modrinth.com/mod/immersiveengineering) | 12.4.2, 2025-07-05 | Custom | Borrow | Its multiblocks overlap Oritech. Borrow its core-sample drill for prospecting, and the look of its wire coils for wiring |
| [Occultism](https://modrinth.com/mod/occultism) | 1.227.0, 2026-11-11 | MIT | Borrow | Spirits you summon to do jobs (miners, sorters) are a second magic and automation system. Borrow the idea as Summoning constructs that work in a stockpile |
| [Wizards](https://modrinth.com/mod/wizards) and [Archers](https://modrinth.com/mod/archers) (RPG Series) | 3.1.3, 2026-09-26 | ARR | Borrow | Class kits with spell and skill trees: a second class system and their own gear. Borrow how they lay out their skill trees for the Channeling and Archery constellations |
| [Ice and Fire CE](https://modrinth.com/mod/iceandfire-ce) | 2.1-beta.1, 2026-07-18 | LGPL-3.0 | Out | Dragons with their own gear and progression, still in beta. Its look clashes with the Starfall |
| [Biomes O' Plenty](https://modrinth.com/mod/biomes-o-plenty), [Oh The Biomes We've Gone](https://modrinth.com/mod/oh-the-biomes-weve-gone) | 21.1.0.14; 2.6.4 | ARR | Hold | They overlap Terralith. Hold for the worldgen thread (#7), which may want their plant blocks only |
| [Let's Do Farm & Charm](https://modrinth.com/mod/lets-do-farm-charm) | 1.1.30, 2026-11-22 | Custom | Borrow | Farm animals and their feeding, plus farmhouse cooking. Cooking duplicates Farmer's Delight. Borrow its feeding troughs and mincer for livestock (#21) |
| [CC: Tweaked](https://modrinth.com/mod/cc-tweaked) | 1.122.0, 2026-11-19 | CCPL | In (#534) | Programmable computers. Ian asked for it later the same day: Act 3 computers, Act 4 turtles (`families/computers.md`) |
| [Mystical Agriculture](https://modrinth.com/mod/mystical-agriculture), Ars Nouveau, Sophisticated Storage, Functional Storage, Ad Astra, Cobblemon | | | Out | Infinite resources, a second magic system, a second storage system, a second space spine, another game |

**No NeoForge 1.21.1 build:** Blue Skies, Bosses of Mass Destruction, The Graveyard, Valkyrien Skies, Enigmatic Legacy.

**The takeaway.** Few big mods fit this pack as they are, because the pack's own mods already fill most of their jobs. The ones worth trying are content in a place we don't fill yet: Aquamirae for the oceans, and Deeper and Darker for the Warden's realm.

## Part 7: husbandry, rockhounding and bug collecting (Ian, 2026-11-29)

Ian wants all three (accepted 2026-11-29: bug collecting #314, rockhounding #315, husbandry #316), and he loves Terraria's critter terrariums, where a critter you catch with a bug net goes into a cage or jar as furniture and stays alive in it. Each row plugs into a system the pack already has. Mods were checked on Modrinth for a NeoForge 1.21.1 build.

| Want | What already covers it | The lean addition | Owner |
| --- | --- | --- | --- |
| **Bug collecting** | Supplementaries is in the pack, and its jar holds a live, animated mob from the `supplementaries:jar_catchable` entity tag (checked in its source, `ModTags.JAR_CATCHABLE`). The jar is already decor 1 in Core's furniture table | [Bok's Banging Butterflies](https://modrinth.com/mod/boks-butterflies) (7.10.12, 2026-11-04, MIT on Modrinth, though its jar's metadata says All Rights Reserved; pinned 2026-11-29): butterflies and moths per biome, a butterfly net, bottled butterflies as decor, pinned specimens on paper, eggs, caterpillars and chrysalises on leaves, breeding by favourite flower, and a Lepidopterist's Book filled in through a microscope. Moth silk feeds Tailoring. Add its critters to `jar_catchable` so the one jar is the terrarium for every bug, and give the bottles furniture rows | Pack config; Core furniture data |
| **Rockhounding** | Every ore is a mineral with its formula; Prospector's Heartstone and Mining 70 already break gems out whole | **Specimens**: one data table (`data/<ns>/exile/specimens/*.json`: block tag, depth band, biome, chance) drops a specimen item when stone or ore is broken by hand, rarer by depth (pyrite cube, quartz point, malachite, geode nodule, fossil). Each specimen is a small display block that counts as decor, and a first find gives Mining XP. Textures are recoloured from vanilla shards and raw ores | Core (one loot modifier, items, furniture rows) |
| **Animal husbandry** | Designed, not built: livestock on the shared genome after bees (#54), breeding pens at Farming 20, the Herder perks, feed, water, space and manure (#21). The Supplementaries cage already carries baby animals and small mobs | Bring livestock forward on #54 rather than after crops and trees. Take [Naturalist](https://modrinth.com/mod/naturalist) (2.0.7, NeoForge 1.21.1) for wild species; its code is MIT and its assets ARR, which is fine for a packwiz export, since players download it from Modrinth. Small Naturalist critters (snails, if its 1.21.1 build still has them) join `jar_catchable` too | Core genome; pack config |

**The Bug Collector's Bible** (Ian, 2026-11-29). A written book crafted from a book and any small flower: how to net, bottle, pin, jar and cage; the life cycle and breeding; every butterfly and moth by habitat with when it flies and the flower it eats; every jar and cage critter in the pack and where it lives. It is generated with the capture tags from one critter table (`tools/guides/gen_bug_bible.py`), so the book and what a jar accepts can't disagree.

**One collection, no new page.** Bugs, specimens and trophies share the museum room (Part 1, idea 7) and the home score's decor. That needs no new Ledger page: Bok's book is the bug log, and the bestiary already counts species.

**Checked and left out.** Cosy Critters (client-only ambient birds, spiders and moths; nothing to catch). Collector's Caravan (ARR collectibles with no purpose). This Rocks! (its last 1.21.1 build is from 2024-06; surface pebbles duplicate Act 0's loose stones).

**Ian's calls on Part 6 (2026-11-29).**

- **Aquamirae and Deeper and Darker: in.** Aquamirae is the oceans' content at Acts 3 to 5, and Deeper and Darker's Otherside is the Warden's realm at Act 6.
- **Immersive Engineering: in, as a seam of content.** It sits between Create and Oritech, around Acts 4 to 6: its coke oven, blast furnace, excavator and core samples, and wire coils. The redundancy audit must settle which of its jobs stay with IE and which go to Oritech: power, ore processing and multiblocks overlap.
- **Let's Do Farm & Charm: in, for animal husbandry.** Feeding troughs, livestock care and the mincer (#21). Its cooking is unified with Farmer's Delight's.
- **The Undergarden: in.** A deep layer below the deep mine. It needs a rung or act, a gate and a core.
- **Mystical Agriculture: in, late.** Resource crops from Act 7, when infinite production starts, as the top tier of agriculture and botany.
- **Ad Astra: explore.** Compare it with CelesTech and Creating Space: there is one space spine, so one of them leads.
- **Biome mods: inspiration.** Biomes O' Plenty and Oh The Biomes We've Gone are a catalogue for our own biome framework (Frontier's TerraBlender regions and Terralith). Use their biome ideas, plants and palettes to design biomes of our own, rather than shipping the mods.

## Part 8: ideas from Terraria mods (2026-11-29)

Calamity and Thorium were mined in an earlier wave, so this part looks at the other tModLoader mods: Aequus, Spirit, Fargo's, Census, Wikithis, Starlight River, Exxo Avalon, Mod of Redemption, Secrets of the Shadows and Terraria Overhaul. These are ideas only, since a Terraria mod can't be shipped. As everywhere else, we take mechanics, never names. Each row plugs into a system the pack already has.

**Ian's call (2026-11-29): all five are in.** Issues: survey photos #459, quiet nights #458, gilded critters #457, who's waiting #455, look it up #456.

| # | Idea | From | Proposed | Where it lands | Act | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | **Survey photos and commissions** | Aequus's Carpenter bounties: build to a brief, photograph it, hand in the photo | **In** #459 | When an Exposure print is made of a room the photographer stands in, the room scanner stamps its `RoomSummary` (room type, score, features) on the print. A builder resident posts commissions on the town notice board, such as "a kitchen with a window, scoring at least N" or "a room behind a wired door". Hand in a print that meets the brief and you get a decor piece you can't get any other way, which that resident then sells. Each commission can be done once. There's no new page: commissions are notices, and the scanner already exists | 3+ | Commons, with Core for the stamp |
| 2 | **Quiet nights** | Spirit's ambient events (Aurora, Algae Bloom, Calm Night) | **In** #458 | Lunar events in Enhanced Celestials, each changing only spawn lists and the sky's colour, with no new mobs. **Moth Night:** moths and fireflies swarm light sources and are jar-catchable, and hostile spawns are cut. **Glow Tide:** the coasts glow and Naturalist's jellyfish come inshore. **Aurora:** snow biomes in winter, with Serene Seasons. Together they make a calm night a time for catching bugs. Check that Enhanced Celestials events can edit spawn lists | 0+ | Pack config and Core |
| 3 | **Gilded critters** | Terraria's gold critters, which Spirit and Thorium extend | **In** #457 | About 1 in 400 natural critter spawns gets an `exile:gilded` tag. Entity Texture Features (already in) draws a gilded texture from that tag, and a Supplementaries jar keeps the mob's NBT, so a gilded critter stays gilded on the shelf (check this). A gilded critter is a museum piece, sells for gold and marks its bestiary page. The critter table already lists every jar and cage critter, so the art is one texture per row | 0+ | Core, with the resource pack |
| 4 | **Who's waiting, on the Census Board** | Census (the town NPC checklist) | **In** #455 | The town hall's Census Board already lists the residents. Add the specialists who haven't moved in, each with its arrival condition and a tick or a cross. The text comes from a `condition_text` field in Frontier's resident data, so the board and the rule can't disagree | 1+ | Commons, with Frontier's data |
| 5 | **Look it up** | Wikithis | **In** #456 | With a tooltip open, one key opens that item's page on the pack wiki, which is generated from the ledger CSVs, so every id has a page (check). It's a screen-context key in `exile_keys`. The Ledger stays the in-game reference | 0+ | Core (client) |

**What landed (2026-11-29, branch `claude/terraria-mod-ideas`).** Everything compiles; the tests named below pass. None of it has been seen in a client yet (#487).

- **Census (#455).** Commons `resident/SpecialistArrivals` holds each specialist's needs: time away, an arrival flag or a held item, a work block near the centre, and a room. The daily step uses it to decide who arrives, and the Census Board (Legends `folk/CensusWaiting`) prints the same needs with ✔ or ✘. The text is generated from the rule, so no `condition_text` field was needed.
- **Look it up (#456).** Core `client/wiki/WikiLookup`: press W over an item in any container screen to open `…/#/id/<namespace:path>` on the wiki, after the usual link prompt. The wiki's router takes ids (items, then any id the build knows, then a name search).
- **Gilded critters (#457).** Core `critters/Gilding`: 1 in 400 natural spawns of `#exile_core:gildable` (44 critters and every butterfly, from `tools/guides/critters.json`) is named "Gilded <species>", made persistent and marked. Test with `/exile gild`. `tools/textures/gild_critters.py` maps each critter's own texture onto vanilla's gold ramp for ETF: 216 textures. In the Systema it is the variety *aurum* (`Taxon.GILDED`), and the Bug Bible has a page on it.
- **Gilt (#488, Ian's call: the gilt reagent).** Brush a living gilded critter, as you would an armadillo, for one `exile_core:gilt`, once a Minecraft day per critter. This costs the brush 16 durability (Core `critters/GiltBrushing`). A jarred critter can't be brushed, so you keep it alive for gilt or jar it as a trophy. At the Alchemy bench gilt adds the new **Gilded** finish (draughts only, Act 1): whoever drinks it gives its effects to every player within 6 blocks, without counting against their tolerance, and everyone's dose lasts half as long. It can't be splash or lingering. No other finish shares, so gilt has its own verb. Rules: `AlchemyFinish.GILDED` (`AlchemyRulesTest`). Game tests: `GiltGameTest` (brushing once a day; a friend 3 blocks away gets the draught, a stranger 20 away doesn't). The texture is three gold-leaf flakes on vanilla's nugget shades, drawn by `tools/textures/gild_critters.py`.
- **Survey photos and commissions (#459).** Commons `commission/`: Exposure stamps a `Survey` (room type, score, windows, light, doors, furniture, work blocks) on a photo taken inside an enclosed room. Frontier's new Builder (arrives when someone in town holds a camera, wants a workshop) posts six briefs. Hand it a photo that meets one and it pays a rare banner pattern or pottery sherd, once per town. The check is `libs/exile-rules` `commission/Brief` (`BriefTest`), and `BuilderCommissionsGameTest` loads the Builder and its six briefs. Still to do (#486): the Builder selling rewards, since townspeople have no shop yet, and its skin.
- **Quiet nights (#458).** Enhanced Celestials is pinned. Exile Core adds `enhancedcelestials/lunar/event/` Moth Night (monsters ×0.35; fireflies and the 16 moths), Glow Tide (monsters ×0.5; jellyfish) and Aurora (monsters ×0.5; sky only). Limits: an event's spawns can't be held to a biome, so the Aurora and Glow Tide happen anywhere; and Bok's moths spawn in their own sparse category. Enhanced Celestials' own blood and harvest moons are left as they ship until the boot test.
- Pinned with packwiz: Enhanced Celestials (with CorgiLib and Data Anchor), Exposure, ETF (client). Rows are in `pack/ROSTER.md` under "Terraria wave".

**Left out.**

- Magic Storage: stockpiles and AE2 already do storage, and crafting from nearby storage is #20.
- Recipe Browser and Boss Checklist: the recipe-card rack, the bestiary and the boss ladder already do these jobs.
- Fargo's summon shop: summons are crafted from parts you can make again, so refights are already open, and the Recurrence is the boss rush.
- Fargo's Souls (accessories merged into one): this is a question for Frontier's accessories, if Ian wants combining at all.
- Starlight River's ability shrines: movement belongs to ParCool, the accessories and wings.
- Exxo Avalon's Herbology bench: it pays in herb tokens, a second currency.
- Aequus's Demon Siege (offer an item at an altar, survive the waves, and it upgrades): a new fight-and-upgrade system beside Tinkers modifiers and the invasions.
- Mod of Redemption's alignment: Commons relationships are the reputation.
- Secrets of the Shadows' void meter: the body has one meter.
- Spirit's glyphs: socketed effects belong to Apotheosis gems.
- Terraria Overhaul's seasons and spreading fire: Serene Seasons and Core's climate own these.
- Critters as bait: already in, because bait is made from bugs in Create mixers.

## Where each piece lands

| Owner | Ideas (Part 1) | Mods (Part 2) |
| --- | --- | --- |
| Exile Frontier | 4, 5 | Tide 2, Deeper and Darker, Mutant Monsters |
| Exile Core | 1, 2, 3, 8, 9, 10 | Exposure, Comforts; the wind vane hook and the voice-wakes-sculk hook (Part 3) |
| Exile Commons | 6, 7 | Macaw's Paths and Pavings; the Harvest Moon feast and festival presents (Part 3) |
| Exile Legends | 2, 7 (Chronicle lines) | Exposure prints on memorials |
| Exile Tinkers | 9 | Tide's rod parts, Immersive Melodies under the instruments |
| Pack config and resource pack | 11 | Macaw's set, Chalk, Integrated Farming, the client mods; Part 3's Enhanced Celestials, Carry On, Diagonal blocks, Just Mob Heads, Immersive Lanterns, Dynamic FPS and Controlling |

After the verdicts, each accepted row gets its own issue and an act in the progression ledger (`docs/progression/ledger/`). Each mod gets a
`pack/mods/<slug>.pw.toml`, a roster row and a boot test (`pack/tools/boot-test.sh`).
