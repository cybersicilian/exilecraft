# Design calls: Haunts (MC Endgame lifted), Draconic Evolution and Re:Avaritia (11 Dec 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Ian, 2026-12-11: "let's add this
[MC Endgame] in both to help with content pacing and to wire in as well and lift into our core systems", and "add these
two mods as well [Draconic Evolution, Re:Avaritia], somewhere in the progression, and of course, respecting our
coherence, integration and cohesiveness guidelines." Every call below is a default by the content rules unless it is
marked as Ian's, and each can be reversed by the ledger row that names it. Family: `endgame`
([families/endgame.md](families/endgame.md), [ledger/endgame.csv](ledger/endgame.csv)).

## Where the three land

| What | Acts | Its one job in the pack |
| --- | --- | --- |
| **Haunts** (MC Endgame's loop, rebuilt in Exile Legends) | 2 to 10, then post-game | The repeatable run between boss rungs: a cleared delve, rekindled, deeper each time, with omens you choose. It paces the acts (rule 12): an act's materials and gear rolls come from it at a steady drip while the group works toward the next boss. |
| **Draconic Evolution** | 8 to 10 | What the Dragon leaves: draconium from the End, fusion crafting around a core, the Energy Core, the Chaos Guardian on its island and the chaos-fed reactor. |
| **Re:Avaritia** | 8 to post-game | The Neutronium Compressor is the singularity machine of #1114; the Infinity Catalyst is the Starseed; Infinity is the Recurrence's reward. |

None of the three adds a vanilla-style gear set (rule 6), a second crafting grid (rule 1), XP or coins (rule 8), or an
ending of its own: the Hollow Star stays the end, the Recurrence stays the post-game, and both now draw on these mods
instead of competing with them.

## 1. MC Endgame → Haunts

**Ian's call (2026-12-11, card):** MC Endgame is Fabric only (1.21.11 and 26.x, no NeoForge 1.21.1), so its loop is
rebuilt in our mods with its LGPL-3.0 source (github.com/maucon/MCEndgame) as the reference, not ported. Its gear
system and crystal forge stay out.

### What MC Endgame does, and where each piece goes

| MC Endgame | Verb | In the pack |
| --- | --- | --- |
| Dungeon Device opens a portal into a generated dungeon | Re-enter a dungeon on demand | **Haunt Lantern**, set at a cleared delve's threshold. Delves already lay out rooms from a plan in their own dimension (`exile_legends:delves`, [emergent-dungeons.md](../emergent-dungeons.md)); a Haunt re-lays the same plan at a new depth. No second dungeon generator, no second dimension. |
| Dungeon level, infinite scaling | Each clear goes one deeper | **Depth**: each clear of a Haunt adds one. Depth raises the delve's act band by one every two depths, capped one act past the group's own (soft gate, rule 12), and lays the Resonance mode's scaling (`boss/Resonance.java`) on its dead. No number past the cap: deeper than that, the run gets stranger (more omens at once), not tougher. |
| Aspects socketed into the device | Choose the risk before you go | **Omens**, set into the lantern's frame (seen on it, rule 4). Each omen changes what the Haunt *does*, never only a percentage (rule 2): table below. |
| Elites that drop aspects | Hard named foes | The delve's own **lord** (`DelveLord`) and his household, risen. Lords drop omens. |
| Loot goblins, guaranteed equipment | Chase the runner | **Magpies**: a grave-robber carrying the hoard, who runs for the threshold through the walls. Caught, it drops act-band gear with Apotheosis affixes; escaped, the hoard is gone for that run. |
| Bandits: player-like foes with loadouts | Fight someone like you | **Former Selves**: your past Iterations (the cryopod counter), standing in the rooms in the gear you last died in (a copy that drops nothing of itself). The Iteration lore pays off: you fight who you were. |
| Bosses with patterns | Learn a fight | The delve's own beast or lord at the den (#1694), and at depth a beast from another site moving in (omen of the Den). No new bosses: the boss ladder owns those. |
| Totem slots, dungeon-only power | Power only inside | **Cut**: stat-only (rule 2). The Ledger's skills and the Resonance mode are the power that scales. |
| Crystal forge: reroll, upgrade, corrupt gear | Gamble on an item | **Cut**, except one verb: **Hollowing** (MC Endgame's corruption), an irreversible gamble on an Apotheosis-affixed item done at a Haunt's heart. Rerolls and upgrades are Apotheosis' reforging and gems already (rule 1). Hook to the gear family. |
| `/killer`: see what killed you | Learn from a death | **The last Iteration**: the cryopod's panel shows the thing that killed you, what it wore and the effects it had on you as you wake (diegetic, rule 4), and the Ledger's Bestiary keeps it on that creature's page. No command for players. |
| `/dungeonfilter` | Don't pick up junk | Cut: Sophisticated Backpacks' filters do it (rule 1). |
| Unique items, horns, armor sets | Fixed designs | Cut (rule 6). A Haunt's hoard rolls **legendaries** (rule 6's rolled prefabs) from the delve goods tables. |

### Omens (the aspects, as verbs)

Each omen is one item, carved stone, found on lords and in hoards. A lantern holds up to three; every omen set in
widens the hoard by one roll (the reward rides on how many risks you took, not on a per-omen percentage).

| Omen | What the Haunt does | Answered by (examples, never the list) |
| --- | --- | --- |
| of Lords | The lord walks the halls with his household instead of waiting in the den | fight, stealth, summons as a screen |
| of the Unburied | Every grave rises at once on the first footstep past the threshold | holy fire, a held chokepoint, alchemy splash |
| of the Magpie | Two magpies; one carries the hoard key | speed, traps, a hound or a bow |
| of Former Selves | Your past Iterations walk the rooms, in pairs | gear you have since improved; Defense |
| of the Den | A beast from another delve has moved into the den | the Bestiary page of that beast |
| of Mist | No light but what you carry; the dead show only by their lanterns | dynamic light, night-vision draught, Exploration |
| of the Flood | Every room below the threshold is half under water | Diving, breath, a pump |
| of Ash | The delve is burning, as when it fell | fire resistance, buckets, Construction |
| of Depth | Skip one depth | |
| of the Pact | At the threshold, a bargain: one of your skills sleeps for the run, and the hoard doubles | anything that does without that skill |

### Pacing

- The Haunt Lantern is made at **Act 2** (the Silver Age: silver against the dead; Exploration 10 at the survey desk).
  Delves are on the map from Act 0, so the loop is there as soon as a first delve is cleared, and stays useful to the
  end: a deeper Haunt is where an act's gear rolls and materials come from between rungs.
- Loot is the delve goods tables (`exile_legends:delve/goods/<kind>/act_<n>`, `tools/progression/delve_goods.py`) at
  the Haunt's band, plus the hoard's extra rolls. No coins beyond what the tables already pay, no XP (rule 8). Drops
  of a band past the group's act are rarer (rule 12's "later content further out").
- Post-game: past Act 10, the Haunt's cap lifts and depth keeps climbing, so a finished group has a repeatable run
  beside the Recurrence.

### Set pieces: Dungeon Crawl Stone Soup's vaults as the model (Ian, 2026-12-11)

Ian: "can we use DCSS vaults as inspiration for the dungeon system as well?" DCSS lays most of a level by code and
splices in hand-drawn **vaults**: small ASCII maps with a glyph legend, tagged with the depths and branches they may
appear in, a weight, an orientation (float in a room, hug a wall, encompass the level) and random substitutions, so one
drawing gives many rooms. That is the missing half of our delves: `Layouts` lays rooms as boxes, which is sound but
plain. The mechanism comes over; no DCSS map, name or text does (its content is GPL-2.0 and not ours, and the pack is
original content only). In the pack they are **set pieces** (the word "vault" is already a delve shell kind).

| DCSS | Set pieces |
| --- | --- |
| `.des` file: `NAME`, `MAP`…`ENDMAP` | `data/exile_legends/exile/set_pieces/<name>.txt`: a header, then the plan as rows of glyphs; several layers for a piece more than one block high |
| Glyph legend (`x` wall, `.` floor, `+` door, `@` entry, `0`-`9` monsters, `*` `|` items) | Glyphs read through the delve's palette: wall, floor, door and stair take the shell's and builders' blocks (`DelvePalette`), so one piece fits a keep, a crypt or a barrow. Contents glyphs name **roles** from the plan, never ids: `g` a grave of this room, `h` the hoard, `l` the lord, `b` the beast, `r` risen dead, `t` the telling (lectern), `?` a puzzle gate (#3158) |
| `DEPTH`, `PLACE`, branch tags | Tags: shell kinds, room roles (threshold, story, burial, hoard, den), act band, decay, culture, and the Haunt omens it suits (a flooded piece for the omen of the Flood) |
| `ORIENT: float / north / encompass` | `fit: room` (inside one planned room's box), `edge` (on a wall, opening one way), `whole` (the whole delve for small sites) |
| `WEIGHT`, `CHANCE` | `weight`; a piece may also be `once` per world |
| `SUBST`, `NSUBST`, `SHUFFLE` | `vary:` lines: a glyph becomes one of several (`w = wall 3, rubble 1` for decay), the n-of glyph rule, and mirrored or rotated copies |
| `KMONS`, `KITEM`, `KFEAT` | Roles only: what stands there comes from the plan (its dead, its hoard, its beast), so a piece can't put anything in a delve that the history did not (lore-generation rule 4) |
| Minivaults | Most pieces: one room's worth, 5 to 15 blocks across |
| Portal vaults (timed side branches) | A Haunt's omen may open one: a side room that seals after a time (later, not in the first pass) |

How it lays: `Layouts.lay` keeps the tree of rooms and its corridors; for each room it tries the pieces whose tags
match (shell, role, band, decay, omens), weighted and seeded by world seed, site and depth, and lays the first that fits
the room's box with its doors on the room's passages; a room no piece fits stays a plain box. A Haunt re-seeds by depth,
so the same delve shows different pieces each run while its plan (who lies where, what was lost) never changes. Pure
code in `libs/exile-rules` `story/delve` (`SetPieces`, `SetPiece`, a parser with the tests beside `StoryLayoutTest`),
the block laying in Exile Legends' `DelveBuilder`. First drawings: a dozen pieces across the nine shells, drawn by us.

### Code (Exile Legends, `haunt` package; not built: #3240, #3241, #3242, #3243)

`HauntLantern` (block + block entity, keeps its omens and depth on the item, the KeepsState rule), `Haunts` (re-lays a
delve's plan through `DelveBuilder` into a fresh cell, re-seeded by depth), `Omens` (data:
`data/exile_legends/exile/omens/*.json`), `Magpie` and `FormerSelf` (entities on existing rigs), `LastIteration`
(Exile Core, cryopod panel + Ledger). Issues are linked from [families/endgame.md](families/endgame.md).

## 2. Draconic Evolution (Acts 8-10)

`draconicevolution` 1.21.1-3.1.4.633 (beta), with Brandon's Core and CodeChicken Lib. Licence: custom (brandon3055),
redistribution in packs allowed.

| Piece | Call | Why |
| --- | --- | --- |
| Draconium ore | **End only, Act 8.** The overworld and Nether features are off (biome modifiers overridden with `neoforge:none`). The Ender Dragon's draconium dust drop stays. | Act 8's materials are "End and asteroid ores". |
| Draconium (ingot, dust, nugget, block) | **Keep, Act 8**, `#c:ingots/draconium` etc. Role: **holds and throws charge**: the energy core, the crystals, the fusion injectors. | Rule 11; platinum keeps catalysts, osmium contacts. |
| Fusion crafting (core + injectors) | **Keep, Act 8**, Engineering 55. In-world: items on injectors around a core, charged and fused. Injector tiers open their own tier of recipe only (wyvern 8, draconic 9, chaotic 10). | Skeuomorphic (rule 4); a tier is a gate, not a number. |
| Cores (draconium, wyvern, draconic, chaotic) and energy controllers | Keep, intermediates | |
| Dragon Heart, awakened draconium | **Keep, Act 8/9**: the Dragon's heart wakes draconium at a fusion core. Awakened draconium is the draconic tier's ingredient only. | Boss drop opens the next act (Acts table). |
| Energy Core, pylons, stabilizers | **Keep, Act 8**: the grid's big store, a multiblock you grow tier by tier by building it larger; the orb shows its charge. | Late "battery" node of the Act 8 tab. |
| Energy crystals (relay, I/O, wireless) and the crystal binder | **Keep, Act 8**: linked charge without wire or line of sight. A road beside wires (Act 3) and laser beams (Act 7), not a copy: no mirrors, range-limited, each link bound by hand. | Rule 13 (many roads). |
| Flux gate, fluid gate, energy transfuser | Keep, Act 8 | |
| Chaos Island, Chaos Guardian, chaos crystal and shards | **Keep, Act 9, optional hunt** in the outer End, like the dragons family's elders: never an act's required boss. Its shards open the chaotic tier. Ladder entry beside the Act 9 bosses (Fight pillar). | The boss ladder owns required rungs; this is a side front. |
| Draconic Reactor (core, stabilizers, injector, rotor parts) | **Keep, Act 10** (chaos-fed): a live balance of temperature and field, which can go up in a crater. Explosion left at full size: the risk is the verb. | Distinct from Oritech fission and HBM's RBMK (rule 13); Act 10 is "fuel-free firing", and this is its dangerous neighbour. |
| Tools, bows, staffs, chestpieces (wyvern, draconic, chaotic) and every module | **Cut** (rule 6). Three module verbs pass on as Tinkers modifiers (hook, gear family): **Shielded** (a charge-fed shield that soaks hits until drained), **Undying** (a rechargeable last stand), **Linked** (gear that draws charge from an Energy Core over its crystals). Flight is the Gale Orrery's wings, night vision and breath are draughts, auto-feed is the backpack's. | Rule 6, rule 1. |
| Capacitors (wyvern, draconic, chaotic) | Keep, Act 8: carried charge for FE gear and implants | |
| Dislocators (all), pedestal, receptacle, inhibitor, portal | **Cut**: teleport items; the pack's travel is Recall, Outpost Deeds and the Exile Portals windows. | Rule 1 (Waystones went for the same reason). |
| Item dislocators (magnets) | Cut: the magnet draught (alchemy) | Rule 1 |
| Mob Grinder | Gate, Act 8 (a kill room in a box is allowed from Act 7, rule 5) | |
| Stabilized Spawner, mob soul | Cut: spawners are cut pack-wide (#49) | |
| Disenchanter | Cut: no vanilla XP or enchanting table (rule 8) | |
| Celestial Manipulator | Cut: time and weather belong to the calendar and seasons | |
| Generator | Cut: fuel generators are the earlier grids' (the one fuel table) | Rule 1 |
| Draconium Chest | Cut: AE2 and drawers (storage ladder) | Rule 1 |
| Rain sensor, potentiometer | Cut: Exile wiring | |
| Entity detectors | Keep, Act 8 | |
| Particle generator, placed items | Keep (decor) | |
| Information Tablet | Hide (rule 4: the Ledger) | |
| Creative items | Hide | |

## 3. Re:Avaritia (Act 8 to post-game)

`avaritia` (Re:Avaritia, NeoForge 1.21.1). Licence MIT (code), assets all rights reserved.

**Ian's earlier call (2026-11-30, #1114):** Avaritia stayed out and its singularity idea came in. **Ian, 2026-12-11:**
the mod comes in. The calls of #1114 stand (every pack metal has a singularity, 4,096 ingots' worth, pure feed only,
the Starseed opens the Recurrence); the mod now supplies their machine and items instead of new Exile Core code.

| Piece | Call | Why |
| --- | --- | --- |
| Neutronium Compressor | **Keep, Act 8: the singularity machine.** It replaces #1114's planned AE2 Condenser mixin. One compressor recipe per pack metal (generated from the metal list of #1114 call 3), 4,096 ingots' worth each; a stray item spoils the batch (pure feed, the Act 7 purity signature applied at volume). AE2's condenser keeps its plain singularity. | Less of our code; same calls. |
| Singularities | **Keep**, one item with its metal as a component (Re:Avaritia's own data-driven singularities); its own metal list cut down to the pack's | #1114 calls 3 and 5 |
| Infinity Catalyst | **Keep, renamed the Starseed**: built in the Starseed Cradle (#1114 call 8), one singularity of each metal, loaded into the Stellar Cannon to start the Recurrence. Its Extreme Table recipe is removed. | One item, not two |
| Infinity ingot | **Keep, post-game**: the Recurrence's reward, one per win. It becomes a Tinkers material (hook, gear family) with one trait: **Endless**, a part that cannot break and never needs repair. | Rule 6, rule 11 |
| Sculk, Nether, End and Extreme Crafting Tables | **Keep, Act 9** (Ian, 2026-12-11: "We can have those things, we just need to properly make them Tier 9+"). The chain starts at a fusion craft at an awakened core (echo shards, a sculk shrieker, awakened draconium), since the pack has no crafting table; each table is then made on the one before. Two unobtainable vanilla blocks are swapped: the End table takes infused obsidian for portal frames, the Extreme table awakened draconium blocks for reinforced deepslate. Engineering 65, hard. The compressed crafting tables stay cut (made from the vanilla crafting table). | Act 9 by material and skill |
| Neutron Collectors (four tiers) and the denser compressors, neutronium (pile, nugget, ingot, block, gear), crystal matrix, diamond lattice, blaze cube, refined coal, matter clusters, side config card | **Keep, Act 9**, at the tables. Late infinite matter is fine at Act 9. Blaze Cube, Crystal Matrix and Neutronium are also Tinkers materials (below). | Tier 9+ |
| Extreme Smithing Table, Extreme Anvil, enhancement core, upgrade templates, star fuel; Infinity Bucket, Clock and Umbrella; Cosmic Meatballs, Ultimate Stew, Endless Cake | **Keep, Act 10**: all need Infinity or the Starseed. Engineering 75, hard. The smithing table's retired vanilla block is swapped for awakened cores. | Gadgets are verbs, not gear |
| Infinity, Blaze and Crystal gear, Infinity armour, elytra, totem and rings, neutron horse and wolf armour | **Cut** (rule 6: all gear is Tinkers + Apotheosis); the materials come back as Tinkers materials | Rule 6 |
| Endest Pearl | **Keep, Act 9**: a thrown black hole | |
| Compressed and Infinity Chests | Cut: built on the vanilla chest, which the pack cuts; AE2 cells and drawers store | Rule 1 |
| Creative items for other mods, the 63 `minecraft:` recipes, debris, bedrock, netherite and record-fragment recipes, the Eternal Singularity | Cut: creative items and free rarities; the Eternal Singularity's only use is the Starseed recipe the pack does by fusion | Rules 2, 5 |

### Avaritia Integration (Ian, 2026-12-11: "let's of course make sure avaritia is cohered with other mods")

`avaritia_integration` 1.1.1 (cnlimiter, MIT, NeoForge 1.21.1): one jar of sixteen add-ons, each switched on when its
target mod loads and off in `config/avaritia/integration/load_rules.json`. Coherence here means the same thing as for
every material: Infinity exists in every family a metal belongs to (ingot, nugget, block, molten, Tinkers material),
and nothing the pack cut comes back through another mod's door.

| Add-on | Call | Why |
| --- | --- | --- |
| Tinkers | **On.** Infinity (Act 10) keeps our stats and its one trait **Endless** (`exile_tinkers:endless`: no wear, no repair). Blaze Cube, Crystal Matrix and Neutronium (Act 9) are visible again with the jar's stats and traits, at netherite tier below Infinity. Only Crystaluix and Superheat are removed: they read 1.20 `forge:` tags and could never be made. | Rule 2, rule 11; #3246 |
| Core parts (plates, rods, gears, wires... of four materials) | **Keep**, Act 9 (Infinity's Act 10): parts for the Create and AE2 add-ons | |
| Mystical Agriculture (Crystal Matrix and Infinity crops, cruxes, essence) | **On, Act 9**: you grow a material once you have it; Infinity essence needs the Infinity crux (Act 10). Agradditions' Creative Essence stays removed | Tier 9+ (Ian, 2026-12-11) |
| Botania (Asgard Dandelion, Infinity Mana Pool, Alpha Spark) | **On, Act 10** (the dandelion needs the Starseed, the soarleander Infinity) | Tier 9+ |
| Create (Extreme basin, burner, depot, fan, crushing wheels, mechanisms) | **On, Act 9**, built from neutronium and crystal matrix; the creative mechanism needs Infinity (Act 10) | Tier 9+ |
| AE2 (Infinity cells) | **On, Act 10** | Tier 9+ |
| Ender IO, GregTech, Industrial Foregoing, Mekanism, PneumaticCraft, Refined Storage, SlashBlade, Thermal | Off (not in the pack) | |

Infinity's storage forms come back to Re:Avaritia's own recipes (`minecraft:infinity_block_from_infinity_ingot`,
`minecraft:infinity_nugget`, `minecraft:infinity_ingot_from_infinity_nugget`), so Infinity is whole like every metal.

## 4. What changes where

- `pack/mods`: the three jars (Draconic Evolution, Brandon's Core, CodeChicken Lib) and Re:Avaritia, by packwiz.
- `datapacks/exile-progression/data/draconicevolution/neoforge/biome_modifier/{overworld,nether}_draconium_ore.json`:
  `neoforge:none`.
- `datapacks/exile-progression/data/exile_core/exile/recipe_rules/{draconicevolution,avaritia}.json`: the cuts, by
  output and id.
- `docs/progression/ledger/endgame.csv`: every row above; `families/endgame.md`; `material-roles.md` (draconium,
  Infinity).
- Advancements: Act 8 tab (draconium, fusion, the Energy Core, the compressor), Act 9 (the Chaos Guardian), Act 10
  (the reactor), Act 2 (the Haunt Lantern, once it registers).
- Hooks (issues): Haunts (Exile Legends), the last Iteration (Exile Core), Hollowing and the three Draconic modifiers
  and the Infinity material (gear family), the compressor recipes generator and the Starseed rename (#1114).

## 5. Into the pack's diegetics and systems (Ian, 2026-12-11)

Ian: "I of course want you to take avaritia and draconic evolution and move them ito our diegetics", then "I also
mean the existing systems". Each piece of the two mods meets the system the pack already has for that job; nothing new
is invented where a system exists.

| Pack system | Draconic Evolution | Re:Avaritia | Where |
| --- | --- | --- | --- |
| Hand first, screen a sneak away (rule 4) | Fusion core: an item lays the catalyst, an empty hand starts, glances, takes the product. Energy Core: an empty hand lights it or glances. Sneak opens DE's screen for injector modes, colours, energy target | Compressor and collectors: empty-hand glances; sneak opens the side config and recipe lock. The tables stay grids (the grid is for general crafting) | `compat/EndgameMachines`, `mixin/compat/{draconicevolution,avaritia}` |
| Cue kit (no expository text) | DE's fusion status line ("No Valid Recipe", "Injector tier too low", "Output Obstructed") becomes the knock's reason; a broken core frame knocks and raises DE's own build guide (ghost blocks) | An empty compressor knocks; the dials carry the metal | same |
| Reactor console | Stays DE's screen: a reactor's controls are a console by nature, as HBM's RBMK console | | rule 4 "with a reason" |
| First-run pay (Engineering) | Each fusion recipe, the core's first lighting, the reactor's first run | The first singularity, the first pile | `MachineRuns` |
| Machine hum (sculk) | Fusing core, lit Energy Core, running reactor | Working collectors | `MachineHum` |
| Clean rooms | The Starseed and the chaotic core fuse only in a clean room (`#exile_core:clean_room_products`), as AE2's processors are pressed | | `CleanRooms` |
| Process cards and the Diary | Fusion core, injectors, Energy Core, pylon, crystals, reactor | Compressor, collectors, the tables | `exile_core/exile/hints/endgame.json`, Exile Compat lang |
| Skills and acts | `recipe_skills` gates (Engineering), the ledger's acts | `recipe_skills/avaritia*.json` (65 and 75, hard) | § 3 |
| Advancements | Our tabs only; DE's HUD elements belong to its cut modular gear and never show | Avaritia's own tab is dropped by `AdvancementFilter` like every foreign tab | `tools/advancements/tabs` |
| Panels and plates | Brass plate on the fusion core (catalyst in, product out, energy, injectors), Energy Core (stored, tier, flow) and reactor (temperature, saturation, shield, fuel); an empty hand on the plate opens the Dusk panel | Plates on the compressor (metal, fill) and collectors (progress, pile to take) | `compat/EndgamePanels` (`MachinePanels.addHost`) |
| Bestiary | The Chaos Guardian (boss, Act 9) and its guardian withers; the Guardian is the Act 9 rung of the boss ladder (`boss/chaos_guardian`) | | `data/draconicevolution/exile/bestiary`, `boss_ladder/frontier.json` |
| Landmarks | Chaos islands are found by walking within 150 blocks of one in the End: a Starwatch name ("Shattered Isle of ..."), the Ledger's Places, discovery credit | | Exile Wilderness `ChaosIslands` |
| Sprite style | 18 kept DE icons redrawn whole as one sheet set (`endgame_01`) | 29 kept icons (`endgame_02`, `endgame_03`); the halo loader is taken off the kept items' models | `tools/textures/endgame_icons.py`, `item_drafts/draft.sh` |

Not built or booted; checks listed on #3247.
