# Exilecraft design bible

Nov 28, 2026 · @Ian

## How to use this bible

This is the one design document for the pack. This **Design** tab says how it fits together: the order you meet things in, the numbers every mod follows, what the pack takes out of vanilla, and how things look, read and sound. The What's in the pack tab (formerly the pack plan) says what is in the pack and why: the mods, our own mods and the glue between them. Wherever this tab says "the plan", it means that tab. When the two disagree, this tab wins on order, numbers and style, and that one wins on contents. Concept art and models live in the [Art Gallery](https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7), which the art thread keeps.

Three rules hold for everything:

1. **Every piece has a place on the map.** A mod, item, boss, biome or machine gets an act before it goes in. If it has no act, it waits.
2. **Every piece has an input and an output.** It takes something from an earlier act and gives something a later act needs. A dead end gets cut or wired up.
3. **Every piece follows the style guide.** It needs a name, a look and a line of item text in the pack's voice. Third-party content gets renamed and retextured through resource packs, or through our forks.

Who owns what: the boss and biome roster, the four Reaches and town folk belong to the [Terraria-track thread](#cmsg_01AZSPaERnumVnx9knty95JWEzYhVgV6kPzL6nDYwNonRo). Villages, the economy and coins belong to the villages thread. This bible holds the map they hang on, the numbers and the style. The code lives in the pack repo, cybersicilian/exilecraft, on branch `user/Ian`.

## The one-mod rule

The pack should feel like one mod (Ian, 28 Nov 2026). Aesthetics, cohesion and no redundancy come first, before features. This rule is checked, not hoped for:

1. **One system per job.** If two mods do the same job, one goes, or they merge behind one face (rule 7: their content reworked into one system). Players should never see two ways to do the same thing at the same act.
2. **One look and one voice.** Every screen, texture, name, tooltip and sound follows the style guide. Third-party content is retextured, renamed and re-skinned until it doesn't stand out.
3. **Everything has a place.** Every item, block, machine and mob has an act, an input and an output. Orphans are cut.

**4. Verbs, not numbers** (Ian, 28 Nov 2026). Content shouldn't be stat porn. Progression gives new verbs, mechanics, places and automation: something you can now do, build, see or reach. A new tier of anything (a material, a perk, a brew, a dish, a focus) brings a new trait or verb, never only bigger numbers. Numbers grow in exactly two places: each skill level's flat bonus, and the act scaling of monsters and on-band gear in the content spec. Perks, feats, flask and draught properties, table effects and magic accessories are all verbs, as the Skills and perks, Alchemy, Food and Magic tabs show.

**5. Logical completion** (Ian, 28 Nov 2026). A variant we add exists in every family it belongs to. A new wood such as redwood gets every wood block (planks, stairs, slabs, fences, gates, doors, trapdoors, signs, hanging signs, buttons, plates, boats) and every other mod's wood set too: furniture, cabinets, windows and chisel variants. A metal gets every form, a stone its full set, and a food every dish form its family has. A variant we can't complete isn't added. The families are listed under Logical completion, below, and a pack test checks them.

**6. Decor is welcome** (Ian, 28 Nov 2026). Decorative variety is a feature, not clutter. Each material gets a full decorative family (cut, polished, bricks, tiles, pillars, chiseled, mossy and cracked where they fit), because decor feeds room scoring and towns. The redundancy rule is about systems and jobs, not about looks: many ways to make a wall look different is good, two machines that do the same job is not.

**7. Many mods, one system** (Ian, 29 Nov 2026). Overlapping mods are allowed, as long as their systems aren't replicated. Where two mods' content overlaps, that content is reworked into one cohesive system. We are free to use the content of many mods, reworked into one standard system. Rule 1 forbids two systems for one job, not two mods feeding one: a mod that overlaps a row of the audit table can enter when its content is folded into that row's system instead of running beside it.

**Before any mod enters the pack**, it passes a cohesion check: it has an act; it doesn't overlap a row of the audit table below (or it replaces that row's choice, or its content is reworked into that row's system under rule 7); there's a plan to retexture and rename it; and its screens fit the UI kit. Pack tests enforce the parts a machine can check: no item without an act, no recipe without a station, no two items sharing a unified tag, no mob without a bestiary entry, no furniture without a value row, no screen left on vanilla's default look, and no variant missing a member of its family.

### Redundancy audit

The pack today, one job per row, with the single choice that stays:

| Job | Candidates that overlap | One choice | What happens to the rest |
| --- | --- | --- | --- |
| Power | Create rotation, Crafts and Additions, Mekanism, Oritech energy, CelesTech power | Create rotation for Acts 0 to 3, then one FE network on the Oritech fork's cables | Crafts and Additions becomes the rotation-to-FE bridge only; Mekanism is cut (kept only as CelesTech's fallback); CelesTech uses the same FE |
| Ore processing | Create crushing and washing, Oritech chains, Mekanism's ore multiplication | One chain: Create's steps first, Oritech's later steps extend it | Mekanism's processing is cut |
| Item transport | Create belts, chutes and funnels; Oritech and Mekanism pipes; AE2 | Create belts, chutes and trains, then AE2 at Act 7 | Item pipes are cut |
| Fluid transport | Create pipes, Oritech and Mekanism pipes | Create pipes and tanks | Other fluid pipes are cut |
| Storage | Chests, barrels, vaults, backpacks, drawers, AE2 | Stockpiles and storehouses for blocks; crates and chests, then vaults, then AE2 for items | Storage Drawers stays as a kind of stockpile, made with Resonium, with compacting drawers and the conversion and void upgrades; other drawer mods and backpack mods are cut; Sophisticated Backpacks is the one backpack, worn on the back, and is how your inventory grows (Inventory, below) |
| Crafting | The vanilla grid, crafting-table mods, stations | Skill stations | The grid and crafting-table mods are gone |
| Automation | Mechanical crafters, Oritech assemblers, AE2 molecular assemblers | One pattern system that all three use | None are cut, but they share patterns and research |
| Enchanting | Vanilla, Apothic Enchanting, Ars, Create: Enchantment Industry | Apothic Enchanting through the Tinkers bridge, automated by Enchantment Industry | Vanilla enchanting screens are replaced |
| Magic | Ars Nouveau, Apotheosis, CelesTech, Oritech augments | One magic system: Iron's Spells as the spell engine, cast through Tinkers-built foci (the Magic tab); Resonance worked by machines; one implant system | Overlapping spell mods are not added |
| Gear | Vanilla, Tinkers, Apotheosis, Oritech and Mekanism tools | Tinkers with Apotheosis | All other gear is removed |
| Furniture | Handcrafted, Macaw's, Create: Interiors and decor addons | Handcrafted first; Macaw's and Create decor only for pieces Handcrafted lacks | Duplicate pieces are hidden; every piece left has one value row |
| Block variety | Rechiseled, Chipped, Chisels and Bits | Rechiseled for variants, Chisels and Bits for bits | Chipped is not added |
| Fishing | Vanilla fishing, Tide, Aquaculture 2, the Tinkers rod, Create: Integrated Farming's net | Tide (our fork) as the one engine, with Frontier's fish data; the Tinkers rod casts its hook (#349); Fishing opens waters by level (#322) | Aquaculture is not added; Tide's own rods, angling table, journal (a screen; the Ledger instead, #350) and satchel go, the rods once the Tinkers rod casts Tide's hook; the trawler net catches river fish only (#352) |
| Food | Farmer's Delight, Create food addons, food mods | One food table; duplicates unified | Duplicate foods are merged by tag |
| Seasons and climate | Serene Seasons, other season or temperature mods | Serene Seasons plus Exile Core's climate | No second season mod |
| Health | First Aid, other body or health mods | First Aid New | No second health mod |
| Movement | Parkour mods, Smart Moving | One Agility fork | No second movement mod |
| Recipe viewer | JEI, REI, EMI | The Ledger | JEI is only read for other mods' recipes; EMI and REI are not added |
| Maps | Minimaps, JourneyMap, Xaero's | The drawn map in the Ledger | No minimap mods |
| Quests and guides | FTB Quests, Patchouli books, mod wikis in game | The Ledger | Mod guide books are folded into the Ledger |
| Chunk loading | Mekanism, FTB Chunks, Create addons | Towns and Outpost Deeds | All other chunk loaders are cut |
| Money | Emerald trades, Numismatics | Four coins | Others are cut; the emerald stays as a gem |
| Signals | Redstone, Create links, logic mods | Terraria-style wiring on a redstone carrier; Create links as wireless wiring | Redstone dust and its parts are removed |
| Vehicles | Create contraptions and trains, vehicle mods | One vehicle family (below) | No second vehicle mod |

The audit is redone whenever a mod is added. If a new mod overlaps a row, it replaces that row's choice, has its content reworked into that row's system (rule 7), or stays out.

### Logical completion: the families

Every variant belongs to one or more families, and gets every member of each (rule 5). Decorative members are part of the family (rule 6).

| Family | Every variant gets | Variants today |
| --- | --- | --- |
| Wood | Log, stripped log, wood, stripped wood, planks, stairs, slab, fence, gate, door, trapdoor, sign, hanging sign, button, pressure plate, boat, chest boat, leaves, sapling; Handcrafted and Macaw's furniture, a Farmer's Delight cabinet, Create windows, Rechiseled variants; a Tinkers handle material and a Dynamic Trees species | Vanilla woods; our rubber, date palm and mango; any new wood |
| Stone | Raw, cobbled, polished, bricks, cracked and mossy bricks, tiles, pillar, chiseled, each with stairs, slab and wall; Rechiseled variants; Create's cut forms | Andesite, granite, diorite, tuff, calcite, deepslate, basalt, blackstone, Create's palette stones, any new stone |
| Metal | Ore in stone and deepslate, raw, raw block, crushed ore, dust, nugget, ingot, block, sheet, rod, wire, gear, molten fluid, Tinkers material and casts; decor: cut, bricks, tiles, pillar, grate, bars, chain, door, trapdoor, lantern | Copper, tin, zinc, lead, silver, gold, iron, bronze, brass, steel, cast iron, every act alloy |
| Gem and crystal | Ore, raw gem, cut gem (an Apotheosis socket gem), shard, block, crystal growth where it fits; decor | Quartz, amethyst, Resonium, the echo-bearing gems |
| Glass and dye | Block and pane in all 16 colours; leaded and framed glass; wool, carpet, concrete, terracotta, candles, beds, banners and cloth in every colour | Every glass, every colourable block, any new dye |
| Fruit | Raw, dried, jam, juice, pie filling, tart; sapling or bush; a gene line | Every fruit |
| Meat and fish | Raw, cooked, cured, smoked, jerky or salted, stock; a bestiary drop | Every edible animal |
| Grain | Grain, flour, dough, bread, porridge, straw | Wheat, rye, barley, rice, ash wheat, starbarley |
| Milk | Milk, butter, cream, cheese | Cow, goat, sheep, buffalo |
| Brew | Every finish (Sealed, Splash, Lingering and the rest) | Every flask and draught |
| Magic school | A wand, a staff, a construct, a sentry and a set of pages | Each Iron's Spells school |
| Fluid | Bucket, tank display, a finite source rule, an AE2 cell | Every fluid |

**How it is checked.** Exile Core keeps one family manifest (`exile/families`) listing each family's members and every variant. A pack test fails on any variant that lacks a member. Where a third-party mod's set doesn't cover a variant (a Macaw's chair in rubber wood, say), Exile Core's data generation and the art pipeline fill the gap.

**Gaps this audit found (28 Nov 2026):**

- Our new woods (rubber, date palm, mango) have no wood sets yet, in any mod. Each needs art for every member and the furniture, cabinet and window sets.
- Tin, zinc, lead and silver need the decorative metal family; most mods give only the ingot, nugget and block.
- Create's palette stones, basalt and blackstone need Rechiseled and furniture counterparts.
- Each act alloy needs the whole metal family before it is added.
- Goat, sheep and buffalo milk need butter, cream and cheese.
- Banana, mango and dates need dried, jam, juice and pie forms.
- The holy and blood schools have no construct or sentry yet (Magic tab).

### Ideas from Abiotic Factor, 2026-11-28

Eight ideas from Abiotic Factor, each fitted to the acts, the skills, the crafting grid, the Ledger and one owner mod, and checked against the redundancy rule. Take means as described, change means reshaped to fit a system we already have, drop means not built.

| Idea | Verdict | Where it lands | Act | Owner | Clash and how it is settled |
| --- | --- | --- | --- | --- | --- |
| Starting backgrounds, each with a good and a bad trait | Take | Starting talent nodes on the talent tree; the flaw can be bought off later with talent points | 0 | Exile Core | Would be a second stat system; settled by making traits talent nodes |
| Research by study and teardown | Change | One tech tree in the Ledger, merged with Factorio-style research (#22). Study an item or tear it down at a bench: teardown gives research points and salvage, the same salvage as broken items (#37) | 0+ | Exile Core | Clashed with recipe cards and #22 research; now one tree, and recipe cards are its rewards |
| Bench attachments (vise, lamp, racks) | Take | Physical blocks placed beside a station. Grid cells set a recipe's size; an attachment unlocks a recipe family on that station | 0+ | Exile Core (#20) | Overlaps grid size; settled by giving each a separate job (size vs family) |
| Portal expeditions | Change | Hand-authored themed maps run on the existing map device; each map is an echo of another world | 3+ | Exile Core maps, Frontier content | A second dungeon system; folded into maps |
| Base-life needs | Take two, drop one | Sleep and fatigue fold into the home multiplier; hygiene (soap, a sickness risk, townsfolk refuse service) joins sickness. Continence is dropped | 0 | Exile Core (#16, #21), Commons | Fatigue overlapped the home score; folded in |
| Hazards | Take | Radiation from fission (Act 8), cold and heat from the one climate and body-temperature system, toxins from Hg and As pollution. Protection is Tinkers armor modifiers: lead lining, fur lining, respirator | 1+ | Exile Core, Exile Tinkers | Clashed with climate; settled by using the one climate system as the source |
| Weapon mods | Already done | Tinkers modifiers cover this | n/a | Exile Tinkers | None |
| Base defense | Change | Raids are drawn by pollution, as in Factorio. Breaches are telegraphed and repairable: broken, never gone | 3+ | Frontier spawns raiders; Core supplies the pollution trigger; Commons covers towns | Would be a second threat system; tied to pollution |
| Terminals and logs | Fold in | Lore books (#45), restyled as brass phonograph and recorder logs in artificer ruins (#43) | 0+ | Frontier, world generation | Duplicate of lore books; folded in |

### Audit, 2026-11-28: nothing done two ways

Ian asked for an audit to make sure no mechanic or component is done in two similar but different ways. It covered this bible, the plan, the mod lists, our four mods (Exile Core, Commons, Frontier, Tinkers), the Oritech fork, and every open pull request. Each row has one owner, and the other copies go (#49). The rule that came out of it: **a second machine may run the same recipe faster, but nothing may make the same output by a different recipe, or the same job by a different system.**

| Done twice | Where | Resolution | Owner |
| --- | --- | --- | --- |
| Room scanning and room rules | Core's scanner; Frontier's `room/*` (its own flood fill and room rules) | Merge. One scanner, one rule (`HomeScore.problems`, plus `bedroomProblems` for anyone who lives there), one `RoomSummary` | Core (done) |
| Room summary | Core's `api.RoomSummary`; Commons' `room.RoomSummary` | Merge. Commons' richer record moved into `exile-rules`, and Core builds it from a scan | Core (done); Commons deletes its copy |
| The judge (Jev) | Core's `api.JudgeService`; Commons' `room.JudgeService` | Merge. One interface in `exile-rules`, one live instance in `ExileServices` | Core (done); Commons deletes its copy |
| Stockpile access | Core's `api.StockpileAccess`; Commons' `compat.StockpileAccess` | Merge. One box-based interface in Core; Commons maps a settlement to its bounds | Core (done); Commons deletes its copy |
| Townsfolk and residents | Frontier's `ResidentEntity`; Commons' `Townsperson` | One entity and one system. Frontier's specialists become data (definitions, skins and needs) on Commons' townsperson | Commons |
| Town state | Frontier's `TownData` (rooms, residents, returns); Commons' `SettlementData` | Commons keeps all town state. Frontier keeps only its world flags (bosses fallen, where the Foundry and the Descent are) | Commons; Frontier trims |
| Arrival | Frontier's `ArrivalScheduler`; Commons' arrival and migration | One dawn check in Commons. Frontier's arrival conditions become data | Commons |
| Trading | Frontier residents' merchant offers; Commons' market and prices | Commons' market, sold over shop counters (no menus). The vanilla merchant screen goes | Commons |
| The Ledger | Frontier's `HousingLedgerItem`; Core's Ledger | One Ledger, held open in first person. Housing is one of its pages | Core; Frontier drops the item |
| Overworld travel | Commons' `Transport` links; coach stops (borrowed from Waystones); vehicles; Create trains | Coach stops are Commons' road and rail links that players can ride. Vehicles are what you drive yourself. Nothing teleports | Commons and Core |
| The ore table | The plan's ore table; `docs/worldgen.md`'s ore table | The world generation spec and its data pack are the one source, and the plan links to it | World generation |
| Finite fluids | Gamerules noted on #4; world generation's settings; Create's infinite-pump setting | One owner, who sets all three | World generation |
| Tree felling | Core's Eco-style felling; Dynamic Trees | Dynamic Trees fells trees. Core only adds the XP and the calories | Core |
| Alloying and ore processing | Tinkers' smeltery; Create's mixing; Oritech's foundry and ore chain | One recipe for each alloy and each ore step. The machines are tiers of the same recipe (hand, then Create, then Oritech) | Core recipe file; Oritech fork |
| Powered gear | Oritech's tools, exosuit armor and jetpack | Cut. All gear is Tinkers; flight is Exile Tinkers' wings | Oritech fork |
| Implants | Oritech's augments (where present); CelesTech implants | Cut Oritech's. Implants are CelesTech's | Oritech fork |
| Enchanting | Oritech's enchanting machines; Apotheosis; the Arcana bench | One path: Apotheosis through the Arcana bench and Tinkers modifiers. Oritech's go | Oritech fork |
| Infinite ore | Oritech's deep drill | Gated to Act 7, with the rest of infinite production | Oritech fork |
| Item and fluid transport | Oritech's pipes; Create's pipes, chutes and belts | Create carries items and fluids. Oritech keeps only energy cables | Oritech fork |
| Long-range delivery | Oritech's drones; vehicles and trains | Cut drones | Oritech fork |
| Flasks | Apotheosis potion charms; Exile Tinkers flasks | Cut charms | Config (#39) |
| Mob spawners | Apotheosis' spawner module | Cut; fauna rules own spawning | Config |
| Food effects | Farmer's Delight's Comfort and Nourishment; Core's home multiplier and calories | Cut both effects. Farmer's Delight keeps its stations and dishes | Config |
| Storage, small | Supplementaries' sacks and safes; chests and backpacks | Cut sacks and safes | Config |
| Weapons and maps, small | Supplementaries' cannon, slingshot and globe | Cut. Create Big Cannons, Tinkers and the Core map cover them | Config |
| Redstone | Supplementaries' redstone blocks; wiring | Cut; wiring replaces redstone | Config |
| Soap | Supplementaries' soap; chemistry's lye and soap | One soap, made from lye | Config and recipe |
| Recipe viewers | EMI; Oritech's built-in JEI and REI support | The Ledger only; JEI is read unseen, EMI and REI never ship | Pack (#4, #1758) |
| Money | Coins; PoE-style orbs | Kept: different jobs. Coins buy things; orbs are consumed in crafting. Neither turns into the other | Commons; Core |
| Bestiary | Frontier's bestiary entries; Core's bestiary | One bestiary, in Core's format; Frontier ships the data | Core |

When a later change adds a system, it is checked against this table and the audit table above before it lands.

### The UI kit

One kit for every screen, ours and every mod's, shipped in the pack resource pack:

- **Panels:** dark parchment with brass trim and rivets; the same slot, button, tab and scrollbar art everywhere.
- **Type and colour:** one font, sentence case, the Resonance blue-white for highlights, rarity colours from Apotheosis.
- **HUD:** one layout for calories, limbs, stamina, the skill you're training and Curios, in the same corner every time. Vanilla's hearts, hunger and XP bars are hidden.
- **Tooltips:** Exile Core draws every tooltip in the style guide's order, for every mod's items.
- **Sound:** one set of UI sounds (paper, brass clicks), and machines sound like what they are.

Mod screens that can't take the kit through textures alone get a patch in our forks or a small mixin in Exile Core. The style guide holds the details.

**Drawn for GUI scale 3.** The pack ships with GUI scale 3. Exile Core sets it once, on a player's first launch, and never again, so a player's own choice stands. Every panel, the HUD and every texture in the resource pack are designed and checked at scale 3 first, and then at 2 and 4.

### No menus: surfaces in the world

Ian's rule: no menus. Every interface is a surface in the world: a screen, dial, board, book or tray that is part of the thing you're using, drawn on it and used by looking and clicking. The reference is the Foundry-style machine panel: a lit screen set into the machine, showing its tanks, its reaction (2H₂O → 2H₂ + O₂), its power and its buttons. When you walk away, the screen keeps running for anyone who looks.

**One framework.** Exile Core provides surfaces: a panel drawn on a block face, or on an item held in first person, with hotspots you aim at and click. The server checks every action. Every machine, station, board and book is built from the same widgets (gauges, tanks, slots, buttons, dials and text) in the UI kit's style, so the Oritech fork, our stations and the reskinned third-party blocks all look like one mod. Panels are drawn at a fixed size in the world, so GUI scale only affects the HUD and the few screens that are left.

**The panel.** Every surface sits in a brass bezel, which is the one frame that marks something as an interface in any act. What fills the bezel changes with the act: slate or parchment early, dial glass in the mechanical acts, and smoked, lit glass from the electric acts on. Inside it, a panel shows a live process diagram, quantities in SI units (see Units), and its chemistry written out. You click in place. The art thread's batch 06 draws these.

**The look follows the act:**

| Act | How a surface looks |
| --- | --- |
| 0 to 2 | Chalk on slate, parchment pinned to boards, carved tallies, brass pointers |
| 3 to 5 | Mechanical: dials, gauges, split-flap counters, sight glasses on tanks |
| 6 to 9 | Electric: lit amber screens like the reference, with scan lines and labelled panes |
| Reaches and Dark Realm | Each Reach has its own; the Dark Realm's surfaces flicker and invert |

**Every system, in the world:**

| System | Before | In the world |
| --- | --- | --- |
| Crafting grids | A grid screen | The grid is inlaid on the station's work surface. You place items on cells with a click, then strike with the station's tool. Owned cells are fitted tiles, and buying one means fitting a tile with a mallet |
| What you can make (the Terraria-style list) | A recipe menu | A rack of recipe cards beside the station. Cards you can afford light up. Look at one and its ghost fills the grid; click it to pull the items from nearby storage. The same cards drive automation |
| Machines (Oritech, Exile Core) | Machine screens | A screen on the machine, like the reference |
| Create | Already in the world | Unchanged; goggles stay a HUD overlay |
| Smelting, the smeltery, the forge | Furnace screens | Click items in and out like a campfire; progress shows as glow, gauges and a sight glass |
| Trading and markets | The villager screen | Shop counters: goods on shelves with price tags. Take what you want and pay coins into the till. Town folk talk in speech bubbles with answers you can click |
| Town management | Menus | A notice board with pinned jobs, deeds and requests |
| Stockpiles | Already in the world | A tally board at each stockpile shows its counts |
| Chests (non-placeables) | The chest screen | The lid opens and the contents fan out on a tray above it; click to take, and sneak-click to put everything in |
| Accessories and implants | Curios slots | Worn items show on your body and are equipped by using them. A mirror block shows your slots to take things off |
| The Ledger, skill book and bestiary | Book screens | Books held open in first person: turn pages with the scroll wheel, and point at an entry to open it. A lectern shows any of them to the room |
| The map | Already an item | A paper map held in both hands, drawn more finely as Exploration rises |
| The Chemist's Chart | ChemLib's screen | A round star chart, acts as rings and families as sectors, that fills in as you isolate elements; look at a square for its card |
| Factory planner | A planning screen | A drafting table with blueprint sheets |
| Enchanting and modifiers (Apotheosis, Tinkers) | Large screens | Items laid on the Arcana bench's focus, with Resonium poured in; parts assembled on the anvil and struck |
| AE2 terminals | Large screens | A big wall screen in the electric style, with a scrolling grid |

**The four menus that stay** (Ian, 2026-11-28). All of them are restyled in the parchment-and-brass UI kit at GUI scale 3:

1. The player's own inventory. With a backpack worn, the backpack's own screen hosts it: your body on top, the backpack's rows and upgrades under it.
2. Typing: signs, names and search boxes.
3. The Ledger's Catalogue, Recipes and Plan, as the recipe reference.
4. The deeper AE2, Tinkers and Apotheosis screens. In-world surfaces still replace them where one gets built.

Game settings, the pause screen and server lists are outside the world and stay menus.

## Progression map

The pack is played in eleven acts, 0 to 10. Each act ends with a boss, and each boss drops a core that the next act's tech needs. Act 8, the Ender Dragon, starts Hardmode (the Second Starfall). Act 10, the final act, is the four Reaches, pillar-style dimensions as large as the Nether or the End, played in any order. Each Reach ends in a boss that drops a key. The Stellar Cannon fires the four keys to open the Dark Realm, still Act 10, where the Hollow Star is fought.

&#91;embedded content: progression map · 11 acts, 4 Reaches, 1 finale\]

What each act gives you. Level bands are Exile Core monster levels (and the item level of their drops). No coin belongs to an act: money is one amount, and the coins it is paid in fall out of how much it is (Ian, 2026-12-01).

| Act | Gate | Tech that opens | World that opens | Materials | Level band |
| --- | --- | --- | --- | --- | --- |
| 0 Landfall | none | Hand tools from the Tinkers part builder, Eco logging, campfire cooking, Create andesite | Overworld surface | Stone, flint, wood, copper | 1–5 |
| 1 The Tolling Ring | Cracked Tuning Fork, at night | Create brass tier, the smeltery's first casts | Starfall craters | Iron, zinc, tin, Starglass | 5–12 |
| 2 Splinter Matriarch | Three Discord Hearts broken | The Harmonizer (purifier), Shardglass parts | The Dissonance, purified | Shardglass, lead | 12–20 |
| 3 Mossback Engine | The shrine's heart repaired with Create parts | First electricity (Crafts and Additions), first multiblocks | Verdigris Wilds shrines | Verdigris, bronze | 20–28 |
| 4 Foundry Keeper | The bound Archivist, in the Sunken Foundry | Tinkers foundry and alloying, the forging step's quench | The Descent, the way down to the Undergarden and the Nether under it; below the deep mine, the Undergarden (its portal of deepslate bricks lit with a steel Catalyst; its catacombs and the Forgotten Guardian, whose forgotten ingot is its core, are Act 5) | Nether metals | 28–36 |
| 5 Overworld bosses | Their own structures | Mid-tier Tinkers materials from their cores | The reworked Nether | Cobalt, Nether alloys | 36–45 |
| 6 The Warden | A Sculk Tuning Bell, in an Ancient City | Echo resonators: Apotheosis enchanting tiers, Ars Nouveau | The deep Deep Dark, and past the Warden the Otherside (Deeper and Darker: its portal in the Ancient City opens with the Heart of the Deep, the Warden's drop) | Echo-bearing ores | 45–55 |
| 7 The Wither | The Nether fortress altar | AE2, Oritech power, the first infinite sources | Nether fortresses, wide open | Nether Star alloys | 55–65 |
| 8 The Ender Dragon | The End | Hardmode recipes, CelesTech rockets | The outer End | End and asteroid ores | 65–75 |
| 9 Second wave | Woken by the Second Starfall | The CelesTech space tier, the Stellar Cannon's frame | Orbit and the Moon | Space metals | 75–85 |
| 10 The final act: the four Reaches, then the Dark Realm | Each Reach's own tech gate (below); then the four keys, fired from the Stellar Cannon | Each key's tech: motion, heat, current, light; past the Dark Realm none, this is the end | The Gearward, the Kiln, the Stormwire, the Prism; then the Dark Realm | Tensium, Pyrrhium, Fulgurium, Prismium (one per Reach), then Nullium | 85–100 |

**The four Reaches.** Each is gated by the tech it's named for, so you need your whole factory to reach all four: the Gearward needs a Create kinetic gate, the Kiln a Tinkers foundry gate, the Stormwire an FE gate (AE2 or Mekanism power), and the Prism a CelesTech optics gate. The Terraria-track thread designs the Reaches themselves; their ores get rows in the ore data pack.

**The Prism Array (design, #464).** A ring of mirrors surrounds a central focus, framed in CelesTech stellar materials; its precision lenses are made in the clean room. The focus takes nebula gas through a fluid-input port. A radar-selected star can be held day or night: a larger complete ring reaches more distant stars. The proposed monument is about 15 blocks across, subject to the block-entity memory budget and performance tests. Its mirrors and casing should be ordinary blocks, with state concentrated at the focus and necessary ports. Range bands and the exact ring geometry remain to be settled against the radar's actual star data.

A focus needs 1,024 FE/t-equivalent of light for 6,000 uninterrupted ticks to open the Prism through the Reach entry (#434); it must still hold a focus when the Stellar Cannon fires the four keys. Lasers and sunlight are alternative light roads as specified in `docs/progression/reach-gates.md`; the star road also needs its selected star and nebula gas. The Array outputs no FE: CelesTech's star generators remain the source of star power. The gate, entry, and firing interlock are not yet built.


**Where infinite starts.** Nothing is infinite before Act 7. Ores deplete, fluids are finite and farms take real work. The first infinite sources arrive with the Wither's Nether Star (see "What the pack removes"), and the strongest ones (Create: Ore Excavation's endless veins, AE2 matter condensing) wait for Hardmode. This keeps the early world's limits meaningful while the late game becomes about scale.

**Skills are not capped by act.** Skills level from 1 to 99 at their own pace. Perks at a skill level also need that act's materials, so a level-60 Smith still can't forge Nether alloys before Act 4.

### Combat skills, the bestiary and the map

As in Abiotic Factor, each kind of weapon has its own skill, so how you fight is something you train, not only something you equip. These join the skills table in the plan.

| Skill | Trained by | What its levels give |
| --- | --- | --- |
| Blades | Swords, daggers, axes in combat | Attack speed, crit chance, parries |
| Blunt | Hammers and maces, including the fall-scaled smash | Stagger, armor break, smash radius |
| Polearms | Spears and the thrown spear | Reach, throw range, loyalty return speed |
| Archery | Bows and crossbows | Draw speed, accuracy, multishot |
| Defense | Taking hits in armor and blocking | Block strength, armor efficiency, knockback resistance |

Gear asks for skill: a weapon above your skill level for its class works but swings slower and misses its special effects, so a new Tinkers part is also a reason to train. Spells train Arcana, and flasks and draughts train Alchemy (Skills and perks and Alchemy tabs). Every combat skill feeds the character level like the rest.

**The bestiary.** A physical book you carry, the Artificer's Bestiary. Its pages fill as you kill and study creatures (a sketching kit from Act 1 lets you study without killing). Each entry reveals more in stages: first the name and a sketch, then habitat and level, then drops, then weaknesses and resistances, then a lore line. How fast entries fill rises with your Exploration level. Every mob from every mod, and every boss from the Terraria-track thread, gets an entry; its data lives in one JSON file per mob, so new mobs only need an entry to join.

**The map.** Also physical: a map you draw by walking, with survey tools you build. Exploration level and tools decide how much it shows:

| Exploration | Tool | The map shows |
| --- | --- | --- |
| 1 | Charcoal and paper | Coastlines, rivers, your path |
| 15 | A brass compass and survey chain (Act 1) | Terrain shading, biomes |
| 30 | A sextant (Act 3) | Structures and dungeons you've seen, with a level badge |
| 50 | A Resonance theodolite (Act 6) | Ore regions in surveyed land, area monster levels |
| 70 | A star chart (Act 8) | The Starfall craters, the Reaches' entrances once found |

Maps are items you can copy and trade. Town Scribes copy them for coin, and the Ledger's map screen shows kept chunks and upkeep due, from the villages thread's Outpost Deeds.

### Body, movement and implants

**Movement: an Agility skill.** Parkour is trained like any other skill, as RuneScape's Agility is. The lead candidate is [Parkour Movement](https://www.curseforge.com/minecraft/mc-mods/parkour-wall-jump-roll-and-more) (NeoForge 1.21.1, no dependencies): dash, wall runs, wall jumps, wall grabs, ledge climbs, rolls and slides, paced by a stamina bar and a skill tree you earn by moving well. It's All Rights Reserved, so we fork it privately and swap its own points and tree for Exile Core's Agility skill: moves unlock at Agility levels and its stamina joins Exile Core's stats. The fallback is [Simple Parkour](https://www.curseforge.com/minecraft/mc-mods/simple-parkour) (GPL-3, every move configurable). Agility starts at Act 0 with rolls and ledge climbs; wall runs come around level 20, and chained wall jumps and air dashes in the 40s. Gear and injuries change it: heavy armor costs stamina, and a hurt leg cuts it.

**The body: limbs that matter.** Health is split by body part: head, torso, two arms, two legs. The lead candidate is [First Aid New](https://www.curseforge.com/minecraft/mc-mods/first-aid-new) (NeoForge 1.21.1), which tracks damage per limb, gives limb-specific penalties, paces medicine and has a public API for our own treatments. What each part does:

| Part | When it's hurt | Treated with |
| --- | --- | --- |
| Head | Blurred vision, slower map and bestiary study | Bandages, flasks, rest |
| Torso | Less stamina, slower natural healing; fatal at zero | Bandages, flasks, a bed in a good home |
| Arms | Weaker swings, slower mining and crafting; a broken arm drops the off-hand | Splints, bandages |
| Legs | Slower movement, no parkour moves; a broken leg can't sprint | Splints, then rest |

Armor protects only the part it covers, so each Tinkers armor piece matters. Flasks become the main field medicine, and the better treatments come from Arcana and Cooking. The Mender (town folk) treats what you can't, for coin.

**Sickness.** Exile Core adds a few sicknesses, each tied to a system the pack already has: food poisoning from raw or spoiled food (meals), lung sickness from long stays in polluted air (pollution), infection from wounds left untreated (the body), and Resonance sickness from working Arcana machines without shielding. Each has a cure from a different system, so the pack's pieces keep leaning on each other.

**Implants.** CelesTech's implant system stays, in our fork, and Oritech's augments join it, so there's one implant system, not two. Implants sit in body parts: optics in the head, a core in the torso, servos in the arms and legs. Each part holds one implant at first; an implant frame at Act 9 adds a second slot per part (and opens Curios slots, as the plan says). Implants write Exile Core stats and can carry talent-like effects. A hurt limb weakens its implant until it heals, which ties implants to the body system.

**Where they sit on the map:** Agility and the body from Act 0, the sketching kit and splints at Act 1, first implants at Act 7 (Oritech's Augment Station), CelesTech implants at Act 8, and implant frames at Act 9.

### Calories and cuisine

The hunger bar goes, and an Eco-style calorie system replaces it, built from Ian's MCEco work (its nutrition, hunger and learning designs, adapted from Eco's food values).

**Calories are your work budget.** You carry a reserve of up to 3,000 calories, as in Eco. Work spends it: mining, chopping, building, sprinting and parkour, and the time a station spends on your craft (MCEco's calorie-funded crafting). Low calories slow you down. At zero you can't gain skill XP or craft, and starving hurts the torso. Eating refills the reserve.

**Your stomach decides the meals multiplier.** The stomach remembers your recent meals, weighted by calories. Each food has calories and four nutrients: carbs, protein, fat and vitamins. Three things set the meals half of the XP multiplier:

- **Density.** Nutrients per calorie. Cooked, rich dishes beat raw food.
- **Balance.** How evenly the four nutrients are spread, measured like MCEco's calorie-weighted balance, worth up to 1.5× as in Eco.
- **Variety and taste.** Distinct dishes in your recent meals add a bonus, and eating the same thing again counts for less. Each player has a few favourite and disliked foods, and an occasional craving that pays a bonus when you eat it.

Together these give the 0.5× to 2.0× meals range in the content spec.

**Cuisine climbs with the acts.** Each act brings better ingredients and kitchens, so diet quality is something you build, like a home. Food comes in four tiers (raw, campfire, cooked, complex), and the kitchen is a set of appliances you build in the world around a Cook's Table; the Flora, fauna and food tab has the detail and wins on food:

| Act | Kitchen | Typical dishes |
| --- | --- | --- |
| 0 | Campfire, drying rack | Roasted meat and fish, foraged berries, flatbread |
| 1 | Stove, oven, cutting board (Farmer's Delight) | Stews, bread, pies, simple soups |
| 3 | Create kitchen: mixers, presses, belts (Garnished, Confectionery and the other food addons) | Sauces, preserves, pastries, factory bread |
| 5 | Spice rack and smokehouse; Nether ingredients | Spiced and smoked dishes, hot peppers, fungus broths |
| 7 | Resonance cookery (Arcana and Cooking together) | Dishes with lasting buffs, flask ingredients |
| 9 | Space-tier rations and greenhouses | Compact, dense rations for the Reaches |

**Cooking is a skill.** Cooking levels unlock recipes, raise a dish's quality (more nutrients from the same ingredients), cut waste and cooking time, and grant perks like longer-lasting meals. Every dish trains Cooking, multiplied by meals × home like everything else.

**Food spoils, and still stacks.** Fresh food loses quality over days, as in Eco. A food stack carries one number, its batch day, rather than a timer on each item:

- **Batches stack.** Food made or harvested on the same day stacks as usual.
- **Merging never fails.** Stacking two batches keeps the older batch day. A merge costs a little freshness, never a slot.
- **Stages, not timers.** The tooltip shows a stage: Fresh, Good, Stale, Spoiling or Rotten. A meal gives 100%, 85%, 60% or 30% of its nutrients at the first four stages. Spoiling food can also cause food poisoning (see sickness).
- **Rotten food changes item.** It becomes rot, which compost turns back into nitrogen for the soil. Rot that is thrown away becomes garbage.

Where food is kept sets how fast it ages:

| Where | Ages at | When |
| --- | --- | --- |
| A hot room or a hot biome | 150% | Always |
| A warm room | 100% | Always |
| A root cellar (a room the scanner finds underground) | 50% | Act 0 |
| An ice box | 25% | Act 1 |
| A cold room, cooled by Create and rated in kW | 10% | Act 3 |
| A sealed can | 0% | Act 4, from tin plate |

Storage moves a stack's batch day later in whole days when the stack leaves. Stacks that went in together therefore come out together. Preserving makes food last longer: salting (NaCl) makes it last 3 times as long, smoking or drying 4 times, and pickling (vinegar from fermentation) 6 times. Canning stops spoilage until the can is opened. Grain, salt and canned goods never spoil, so they are what you carry on expeditions.

**It ties into everything else.**

- **Farming and flora:** every crop, animal, fish and wild plant gives ingredients with their own nutrients, so a varied diet needs a varied farm and the wilds.
- **Body:** some dishes heal limbs over time or cure a sickness; heavy meals slow parkour for a minute.
- **Economy:** Cook town folk and taverns sell meals, and a town with a good tavern keeps its people happier. Prices come from the villages thread.
- **Crafting:** kitchens are stations, and the larger ones are multiblocks like any other.

Exile Core owns calories, the stomach, spoilage and the multiplier; the mods supply dishes and kitchens, and one JSON table gives every food its calories, nutrients and spoil time.

## Content design spec

The numbers every mod, config and data pack follows. Exile Core reads most of them from one config file, so they are tuned in one place. These are first drafts to tune in playtests, not final balance.

**Levels.** Monsters, items and areas share one level from 1 to 100, and each act owns a band (the progression map's Level band column). A monster's level comes from where it spawns: its act's biome or dimension, its depth, and map tier. Drops take the level of what dropped them. Crafted gear takes the top of the band of its best material, so a material sets how far a weapon can go.

**Scaling.** Monster health and damage are the vanilla base times 1.045^(level − 1): about 7× at level 45, and about 78× at level 100. On-band gear scales by the same curve, so a player in the right act with gear from that act stays even with the monsters, and a player who skips ahead falls behind fast.

**Materials and mining.** Each act's materials are one Tinkers tier and one mining tier. A tool mines its own tier and below, so the act order holds without extra gating. Every Tinkers material gets a row in one table, on the Materials tab: its act, its tier, its trait, and the forging profile it takes.

**Rarity.** Apotheosis rolls rarity on gear, accessories and gems. Each rarity starts at a level: common at 1, uncommon at 5, rare at 20, epic at 36, mythic at 55 and ancient at 75. Higher rarity means more affixes, as Apotheosis already does.

**Bosses.** A boss's health is set so that four players with on-band gear win in the target time. More players means more health: ×(1 + 0.75 × (players − 1)), so a solo player can still win.

| Bosses | Target fight | Phases |
| --- | --- | --- |
| Acts 1 to 4 | 2 to 3 minutes | 1 to 2 |
| Acts 5 to 9, including the Warden, Wither and Dragon | 3 to 5 minutes | 2 |
| The four Reach bosses | 5 to 8 minutes | 3 |
| The Hollow Star | 12 to 15 minutes | 3 or more |

**Character level and perks.** Your character level (from 1, with no cap; Ian, 29 Nov 2026) rises from every skill, as in Skyrim: each skill level-up gives character XP equal to the new skill level (Ian, 28 Nov 2026). Each character level gives one perk point for any skill's constellation and every tenth level gives a feat, a verb that belongs to no one skill. Skill levels also give flat bonuses to their own work. The Skills and perks tab has the detail and wins on skills.

**Skill XP.** Skills use the RuneScape curve: level 99 takes 13,034,431 XP, and level 92 is about halfway there. Every action's base XP is multiplied by meals × home. Meals range from 0.5 (one food, raw, over and over) to 2.0 (a varied, cooked, balanced diet), and home ranges from 1.0 (no valid room) to 3.0 (a large, varied, well-lit home with top-tier furniture). The whole multiplier runs from 0.5× to 6×. Base XP is set so a focused player at about 3× reaches level 60 in a main skill around Act 6 and level 99 near the finale.

**Coins.** Four coins, as in Terraria: 100 copper is 1 silver, 100 silver is 1 gold, 100 gold is 1 platinum. The progression map gives each act's top coin. The villages thread sets prices, sources and sinks; this spec only fixes that an act's goods are priced in its own coin, so prices rise with the ladder rather than inflating.

**Depletion.** Ore veins, fluid sources, soil fertility and wild populations are all finite before Act 7. See the next section for what replaces infinite sources and when they return.

## What the pack removes, and what replaces it

Each removal has a replacement that fits the rest of the pack, so nothing leaves a hole. Exile Core does most of the replacing, with config and data packs for the rest.

| Removed | Replaced by | Notes |
| --- | --- | --- |
| Vanilla XP: orbs, levels, the XP bar | Exile Core skill XP and player level | Nothing drops orbs. The bar shows the skill you last trained. |
| XP costs (enchanting, anvils, Apotheosis) | Resonance, a fuel made by Arcana machines | The bridge turns Apothic Enchanting's level cost into Resonance. Anvils lose XP costs; repair is Tinkers repair. |
| Mending, Bottle o' Enchanting, the grindstone's XP | Tinkers repair and Smithing perks | Mending leaves the enchantment pool. |
| Create: Enchantment Industry's liquid XP | Liquid Resonance | Same machines; the fluid comes from Resonance machines, not from mobs. |
| Vanilla tools, weapons and armor | Tinkers gear with Apotheosis on top | As the plan's gear rule says. |
| Emerald trading (the emerald stays as a gem) | Copper, silver and gold coins and diamond chips | The villages thread owns prices. Create: Numismatics leaves the roster. |
| Chests holding blocks | Stockpiles and storehouses for blocks; chests for everything else | See "Storage" below. |
| Infinite water and lava sources | Finite fluids, wells and pumps | See "Finite world" below. |
| Free automated farms | Farms that need soil, feed, space and upkeep | See "Finite world" below. |
| A full inventory from the start | An inventory that grows with the acts | See "Inventory" below. |
| Nether portals | The Descent under the Sunken Foundry, through the Undergarden | As the plan says; the Descent lands in the Undergarden (`docs/globe.md`). |
| Chunk loaders (Mekanism's anchor upgrade, FTB Chunks force-loading, any Create chunk-loading addon) | Towns and Outpost Deeds, paid for by the economy | The villages thread owns it. A town keeps its area loaded by tier; a Scribe's Outpost Deed binds a remote chunk for daily coin upkeep. Unlocks once a town reaches village tier with a Scribe (about Act 2). |

### Storage

Placeable blocks take real space, as in Eco. Chests, barrels, shulker boxes, placed backpacks, Create vaults and AE2 cells hold only items you can't place. A worn backpack is carried inventory and carries blocks, like your own rows. Blocks go in two places:

- **Stockpiles.** A marked floor area where blocks stack as real blocks, a few high. Small stockpiles come at Act 0, and bigger and taller ones come with Construction levels.
- **Storehouses.** Multiblock warehouses from Act 3 that hold blocks densely, but still take up floor space in proportion to what they hold.

AE2 and Create reach blocks only through a stockpile or storehouse: an AE2 storage bus or a Create funnel on one. AE2 still indexes and autocrafts blocks, but they always sit somewhere in the world. This is the villages thread's proposal, and we keep it, with two additions from Ian (28 Nov 2026). Drawers count as stockpiles: Storage Drawers holds blocks densely, and every drawer needs Resonium to make, which gates the space it saves, so drawers arrive at Act 3 with refined Resonium. Compacting drawers, the conversion upgrade and the void upgrade are allowed. And from Act 7, Resonium-tuned AE2 cells can hold blocks too.

**Storage grows with the acts.** Each step lets you hold more and reach it from further away. Blocks are always in the world somewhere.

| Act | Blocks | Items | Craft from nearby |
| --- | --- | --- | --- |
| 0 | Small stockpiles, 2 high | Baskets and wooden crates | Storage within 4 blocks of the station |
| 1 | Bigger stockpiles, 3 high (Construction) | Iron-bound chests | 6 blocks |
| 3 | Storehouse multiblocks; Create funnels and belts on stockpiles | Create vaults | 10 blocks, and anything on the same storehouse |
| 4 to 5 | Create logistics (packagers, frogports) between storehouses | Create logistics | Any storehouse linked to the station |
| 7 | AE2 storage buses on stockpiles and storehouses | AE2 drives and cells; Resonium cells hold blocks | The whole AE2 network, from a linked station |
| 9 | Dimensional storehouses (space tier), still holding real blocks | AE2 quantum links | Across dimensions |

### Crafting

Crafting happens at physical stations, as in Eco, and each station belongs to a skill. The vanilla crafting grid stays, but each station has its own grid, inlaid on its work surface, and that grid is a progression of its own (see The grid, below). Beside the station hangs a rack of recipe cards. Cards you can make right now, from your inventory and the storage in reach, light up; cards you're one ingredient short of show dimmed. Look at a card and its ghost fills the grid; click it to pull the items in, and sneak-click to fill as many as you can afford. There are no menus here (see No menus, under the one-mod rule).

| Station | Skill | Makes |
| --- | --- | --- |
| Workbench (Act 0) | Construction | Basic tools' handles, baskets, the first stations |
| Carpentry bench | Construction | Wood parts, furniture, frames |
| Masonry table | Construction | Cut stone, bricks, chiseled blocks |
| Loom and tailoring table | Farming | Cloth, rope, bandages, backpacks and their upgrades |
| Kitchen stations (Farmer's Delight) | Cooking | Meals |
| Forge, anvil and Tinkers stations | Smithing | Gear, through the forging step |
| Engineering bench | Engineering | Create parts, machine parts, multiblock controllers |
| Arcana bench | Arcana | Resonance parts, flasks, enchanting materials |
| Survey desk | Exploration | Maps, bestiary pages, survey tools |

How skills shape it:

- **Levels unlock recipes.** A recipe needs its station, its act's materials, and a skill level.
- **Levels make crafting better.** Higher levels cut craft time and material cost, as Eco's do, and give a chance of better quality where quality exists (Tinkers parts, furniture value, meal nutrients).
- **Stations improve too.** Upgrade modules from later acts speed stations up and cut costs, and a station in a good room works faster, so the home score matters here too.
- **Every craft trains its skill.** Crafting is a main source of skill XP, multiplied by meals × home like everything else.

**Other mods' recipes.** Every shaped and shapeless recipe in the pack is assigned to a station, by mod and output tag, in one data file; a test fails if any recipe has no station. Create's own machines (presses, mixers, mechanical crafters) still work, since they are physical stations already.

**Automation versus hand crafting.** Create's mechanical crafters and Oritech's assemblers work recipes at their base cost, with no skill bonus. Early on, crafting by hand with a good skill level beats automation; later, upgraded machines catch up and win on volume. Automation stays possible but never trivial, as the finite-world rules want.

Exile Core builds the station menu and craft-from-nearby, since no existing mod does both with stations and skills. The Ledger is the recipe viewer, and it shows each recipe's station and skill level.

**Crafting in the world, not in menus.** The menu is for choosing what to make. Making it should happen in the world, with Minecraft's own tricks wherever they fit:

- **Stations are built, not crafted.** The bigger stations are multiblocks you assemble from blocks and parts: a carpentry bench is a sawhorse, a bench and a tool rack placed together; the forge is a stone hearth, a bellows and an anvil in reach; the Arcana bench is a lectern, a Resonance coil and a glass focus. A station that's missing a piece still works, but slower and with fewer recipes, so building it out is an upgrade path you can see.
- **Things happen on the block.** Items placed on a station show on it, and the work is animated: the saw cuts, the hammer falls, the loom shuttles. Tinkers casting, Create's deployers and the forging step already work this way, and our stations follow suit.
- **In-world recipes.** Some recipes are actions, not menu picks: dropping items into a cauldron of liquid Resonance, quenching a hot blade in a water trough, a lightning rod striking a prepared copper frame, beacon-style pyramids that tune what stands on them, and boss summons built as small altars from placed blocks.
- **Structures as recipes.** Rituals and multiblocks check their shape in the world, as Ars Nouveau's rituals and Immersive Engineering's multiblocks do, and the Ledger shows a ghost outline of what to build.

This also makes crafting part of building: a good workshop is a room full of real, working stations, and that room's quality speeds them up.

#### The grid

Every crafting grid starts small and grows one cell at a time, so the cells you own decide which recipe shapes you can make.

- **Your own grid is one cell.** The 2x2 grid in your inventory becomes 1x1. It handles one-ingredient recipes. The first of those turns a log into a crafting stump.
- **Every station's grid starts at 2x2 and can grow to 6x6.** It grows in rings: ring 3 completes the 3x3, ring 4 the 4x4, and so on up to 6. Ring n holds 2n − 1 cells, so the full 6x6 is 36 cells.
- **You buy cells one at a time.** A new cell must touch one you already own. A recipe fits when its shape, slid anywhere on the grid or mirrored, lands only on owned cells. Buying three cells across the top lets you make wide recipes such as beams and rails. Buying three down the side lets you make tall ones such as tools and poles. You choose which comes first, and you get both in the end.
- **The station sets the cap.** The bigger the grid, the more sophisticated the multiblock it needs.

| Grid | Largest | Built as | From |
| --- | --- | --- | --- |
| Your inventory | 1x1 | Always there | Act 0 |
| Crafting stump | 3x3 | A log, crafted in your own grid | Act 0 |
| Workbench | 4x4 | A multiblock: bench, sawhorse and tool rack | Act 1 |
| Skill stations (carpentry, masonry, loom, forge, Arcana bench, survey desk) | 4x4, or 5x5 when fully built | Their multiblocks, above | Acts 1 to 5 |
| Engineering bench | 5x5 | A multiblock with a Create-driven vice and press | Act 4 |
| Grand assembly table | 6x6 | A large multiblock with powered parts, rated in kW | Act 7 |

**What a cell costs.** Each cell costs coins, and the cells of higher rings also need the station's skill level and a part from that station's act:

| Ring | Coins | Skill level | Part |
| --- | --- | --- | --- |
| 3 | A few copper | None | None |
| 4 | Silver | 20 | One part from the station's act |
| 5 | Gold | 45 | One part from the station's act |
| 6 | Platinum | 70 | One part from the station's act |

Ring 3 is within reach on the first day. Rings 4 to 6 come with technology and progression. A station keeps its cells when it is broken and moved, because they are stored on its controller.

**Recipes grow with the rings.** A recipe's size marks its tier:

- Act 0 to 1 basics fit in 2x2 or 3x3.
- Act 2 to 4 machines need ring 4.
- Act 5 to 7 work needs ring 5.
- Gear from the Reaches and the Stellar Cannon need ring 6.

Bigger recipes also ask for more distinct parts, and each act's recipes are designed so that two or three cell layouts are worth building. Most third-party recipes keep their own 3x3 shapes. Their key items (machines, multiblock controllers, gear parts) are rewritten into larger patterns in one recipe file per mod. Exile Core's `exile_core:shaped` recipe type allows up to 6x6, and EMI shows each recipe's shape and whether your grid fits it.

**Automation follows the same shapes.** Create's mechanical crafters already build any shape physically, so every large recipe is also registered as mechanical crafting, at base cost. A Factorio-style assembler takes a pattern, and its grid must be at least the recipe's ring. The rules live in `CraftGrid` in `libs/exile-rules`, with tests.

#### Broken, not gone

Nothing breaks into nothing. When an item's durability runs out, it stays in your inventory, marked broken, and does nothing until it is repaired. Tinkers' tools already work this way, and Exile Core extends it to everything else that wears out: accessories, implants, armor, shields, shears, fishing rods, vehicle parts and flasks (a broken flask is cracked and empty). A vehicle that is wrecked stays in the world as a wreck, which you can repair or salvage.

Repair happens at the station of the item's skill:

- Metal goes to the forge and anvil (Smithing).
- Cloth and leather go to the loom (Farming).
- Implants, machines and vehicle parts go to the engineering bench (Engineering).
- Resonant items go to the Arcana bench (Arcana).

Repair uses the item's own materials, so chemistry decides what each fix needs, and it trains the skill. Repairing a broken item, rather than a worn one, takes a little off its maximum durability. A high skill level reduces the loss and, at the top, removes it.

### Production lines and research (Factorio on top of Create)

Automation and progression after the first acts work like Factorio, built on Create's physical machines: you design production lines, ratios and throughput matter, and research is fed by what your factory makes.

1. **Learn by hand first.** Crafting an item by hand at its station enough times (fewer with a higher skill) writes its pattern into your Ledger. Without a pattern, a machine can't make it. Hand-forging and skill stations always come first, so automation is earned.
2. **Assemble with machines.** Patterns go into assemblers: Create's mechanical crafters and deployers, our Assembler multiblock, and later Oritech's assemblers. Inserters are Create's mechanical arms, belts and chutes, and long-haul logistics are Create's trains, as in Factorio. Machines work at base cost, as the crafting section says.
3. **Research with science.** The Artificer's Lab, a multiblock, consumes research kits that your lines produce, one kind per act: brass kits (Act 1), Shardglass kits (2), gearwork kits (3), foundry kits (4), echo kits (6), star kits (7), seal kits (8) and orbit kits (9). Research unlocks machine upgrades, faster assemblers, productivity and speed modules (Eco's upgrade modules), and automated versions of each act's recipes.
4. **Bosses gate tiers; research fills them in.** A boss core opens an act, and research inside that act turns its hand recipes into lines. Research never skips a boss.
5. **Ratios are visible.** Every machine shows its rate, and the Ledger has a factory planner that totals inputs, outputs, stress and pollution for a selected area, so you can balance a line the Factorio way.
6. **Pollution comes with scale.** Lines pollute in proportion to throughput, and depletion limits raw input, so a bigger factory needs scrubbers, recycling and new ground. As in Factorio, heavy pollution draws attacks: hostile raids from the region's monsters, tuned with the Terraria-track thread.
7. **AE2 comes late.** AE2 autocrafting arrives at Act 7 and uses the same patterns, so it organizes a factory you've already built rather than replacing it.

### Wiring instead of redstone

Most vanilla redstone content goes, and a Terraria-style wiring system replaces it.

- **Wires live inside blocks.** You lay wires with a wrench through any block, in four colours (red, blue, green and yellow), and they're hidden unless you hold the wrench or wear a wiring lens. Colours don't mix, so four circuits can share a wall.
- **Triggers, actuators and logic.** Triggers are levers, buttons, pressure plates, timers, sensors and Create's readers. Actuators toggle a block between solid and passable, and any wired machine, door, piston or lamp responds. Logic gates and gate lamps work as in Terraria.
- **Redstone is the hidden carrier.** Under the hood a wire carries a redstone signal, so vanilla doors and pistons and Create's redstone-reading blocks respond without changes, and Minecraft's own tricks still work where they fit.
- **Removed:** redstone dust, repeaters, comparators and observers, plus hoppers in favour of Create's funnels and chutes. Redstone ore stays as an ore, and the dust is a crafting material for wire and electronics.
- **On the map:** the wrench, red wire and switches at Act 1; all four colours, timers and actuators at Act 3; logic gates and Create's redstone links as wireless wiring at Act 4; and compact circuit boards later, with [Create: Circuit Board](https://github.com/cubypig/Create-Circuit-Board) (NeoForge 1.21.1) as a candidate.

**Signals run on electricity (Ian, 2026-11-29; #405).** A trigger passes on only the power it is given: a lever,
button, plate or sensor emits nothing unless a charged cell or a block holding FE touches it, and the wires and dust
carry that signal on unchanged. The Block of Redstone is the first cell, a single-use battery whose charge decays
with a half-life and makes you mildly sick close by. Pistons, dispensers, droppers, observers and redstone lamps are
cut for Create's machines and Advanced Electricity's lamps. A closed switch draws nothing from its source, and the
traps in vanilla structures stay dead (`docs/progression/DESIGN-CALLS.md`, redstone on electricity). How it is built:
`docs/progression/families/vanilla.md`, "Redstone runs on electricity".

No 1.21.1 mod does Terraria's in-block wiring, so Exile Core builds it. Power stays separate: FE runs on the energy wires, and rotation runs on Create's shafts.

**Energy wires.** FE has one carrier: energy wires on Ender IO's conduits, in the same four colours (red, blue, green and yellow). All four share one block and never join, so four power networks can run through one wall, hidden behind facades and shown by the wrench like signal wires. They arrive at Act 3 with Crafts & Additions' first electricity, carry 10,000 FE/t each, and replace Oritech's and CelesTech's cables; the rest of Ender IO (its machines and its item, fluid and redstone conduits) is cut. Signal wiring stays Exile Core's own, above.

### Vehicles

Vehicles carry goods and do work, as in Eco, and you build them yourself. There's one vehicle family: animal-drawn carts from [AstikorCarts Redux](https://modrinth.com/mod/astikorcarts-redux) (MIT, NeoForge 1.21.1, 1.2.4) early on, then vehicles built block by block on [Create Aeronautics](https://modrinth.com/mod/create-aeronautics) (NeoForge 1.21.1, 1.3.3), which builds cars, trucks, planes and airships as physical contraptions. [Create: Vehicle Surplus](https://github.com/PhlompfDev/CreateVehicleSurplus) (MIT) adds fuel tanks, a differential and a gearshift transmission. Create Aeronautics uses its own Simulated Project License, which we check before it goes in.

| Act | Vehicle | Does |
| --- | --- | --- |
| 0 | AstikorCarts hand cart | Carries a small stockpile of blocks; costs calories to push |
| 1 | AstikorCarts supply and animal carts, plow and seed drill | Larger loads, pulled by livestock that needs feed; the plow tills behind a draft animal |
| 1 | Mounts and pack animals | A plain saddle anyone crafts (leather over cordage, a copper nugget); tamed, chested donkeys, mules and llamas count as nearby storage; [Horseman](https://modrinth.com/mod/horseman) keeps a horse where you leave it; a horse walking a [Create Horse Power](https://modrinth.com/mod/create-horse-power) mill turns a shaft before water wheels |
| 3 | Steam tractor (built on Aeronautics) | Pulls work heads: plow, seeder, harvester |
| 4 | Skid steer | Loader bucket on a Sable frame: scoops loose blocks (dirt, gravel, sand, ore) and drops them into a stockpile or a truck bed; levels ground. Trains Construction |
| 4 | Excavator | Digging bucket on an arm: digs a few blocks per swing into its bucket, through the block-break path with Mining XP, and depletes the ground like hands do |
| 5 | Create trains | Bulk haulage between storehouses and towns |
| 5 | Dump truck | Carries a block stockpile (the moving stockpile) and tips it out |
| 6 | Garbage truck | Empties garbage bins along a route, compacts them, unloads at a landfill or recycler |
| 7 | Long-haul trucks and cranes on diesel or FE | Fast long-haul, lifting heavy loads |
| 8 | Airships | Cross the map and reach the Starfall craters |
| 9 | CelesTech rockets | Orbit and the Moon |

**Skills, not a new skill.** Engineering sets a vehicle's top speed, fuel use and how much its frame can carry. Each work head uses the skill of its job: a plow trains and scales with Farming, an excavator bucket with Mining, a crane with Construction. Body and attributes matter too: a hurt arm slows a crane operator, and a heavy load drains stamina on a hand cart.

**Vehicles follow the rules.** Cargo beds hold blocks as a moving stockpile, and cargo boxes hold items. Engines burn fuel and pollute in proportion to work. Work heads deplete the soil and the ground like your own hands do. Vehicles show on the factory planner and count as stations for craft-from-nearby when parked.

### Inventory

Your inventory grows with the acts, so carrying more is something you earn. The growth is the backpack (Ian, 28 Nov 2026: "Backpacks can be accessories, we do like Sophisticated Backpacks"): one Sophisticated backpack, worn in the Curios back slot, is the one system that grows what you carry. It takes the back, not the chest, so Tinkers armour still goes on the chest; the back holds a backpack or wings, not both. Pocket perks open more of your own rows too.

| When | Slots | From |
| --- | --- | --- |
| Act 0 | Hotbar plus one row (18) | Your start |
| Act 1 | A second row (27) | The Backpack (9 slots): leather, string, iron and the Tuned Core, sewn at the loom |
| Act 4 | A third row (36, vanilla's full inventory) | The Iron Backpack (18 slots, 2 upgrade slots), made with the Keeper's Crucible |
| Act 7 | A fourth row (45) | The Diamond Backpack (27 slots, 4 upgrade slots): brass and a Nether Star |
| Act 9 | A fifth row (54) | The Netherite Backpack (36 slots, 6 upgrade slots): Prometheum and dimensional pockets |

The copper and gold backpacks fold into the next tier, and stack upgrades are cut: a bigger stack is a number, not a verb. A backpack is crafted only; none come in chest loot or on mobs. Only the worn backpack runs its upgrades. With it on, the inventory key opens the backpack's own screen, with your body (armour, offhand, your own grid, accessories) above its rows.

**Upgrades** (Ian's rulings, #95 and #1369). Each is a verb, and its advanced version is folded into the base one. Kept: pickup, filter, deposit, restock, refill, magnet (Act 3), tank and pump (finite fluids), jukebox, tool swapper, void (Act 4) and compacting (Act 3, paid in Resonium as drawers are). The crafting upgrade is your own grid, 2x2 as made and 4x4 upgraded, sized by the same CraftGrid rules as the stations. The feeding upgrade picks the most varied food, so it respects calories and meal variety. The smoking upgrade burns fuel from the one fuels table in MJ. Cut: smelting, auto-smelting and blasting (the hearth is the one smelter), anvil, smithing and stonecutter (stations stay physical), alchemy, battery (Oritech stores power), experience pump, mob catcher, everlasting (the gravestone keeps your things), inception and infinity.

Curios slots (accessories) grow separately, from 3 to 6, as the plan says. Exploration and Construction perks add a few slots that hold only one kind of thing, like a block slot or an ore slot, so skills matter too. A worn backpack is carried inventory, so it carries blocks. A placed backpack follows the chest rule: it holds only items you can't place.

### Finite world

The early world runs out, so where you settle, what you mine and how you farm all matter. Nothing becomes infinite before Act 7.

- **Ore depletes.** Veins are finite. The endless veins from Create: Ore Excavation and AE2 matter condensing come in Hardmode (Act 8).
- **Fluids are finite.** The water and lava source game rules are off, and Create's pumps don't treat large bodies of water as infinite. Water comes from rain collectors, wells dug down to an aquifer, and rivers that do drain. An endless well, powered by a Nether Star, arrives at Act 7.
- **Soil wears out.** Each farmland block has fertility that crops use up. Fertilizer, compost and crop rotation bring it back, and Create can automate that chain, but only once you've built it.
- **Farms take upkeep.** Animals need feed, space and room to breed. Mobs that die without a player nearby drop only their basic loot (no coins and no gear), so a mob farm gives materials, not progress. Create harvesters and deployers work, but they run into the soil and feed limits like you do.
- **Pollution.** Burning fuel, smelting and ore processing add air pollution to the region, and ore processing leaves tailings. Air pollution slows crops and lowers village mood, and tailings left on the ground pollute the soil around them. Scrubbers and filters come at Act 3, with better ones later, and tailings can be reprocessed or buried in a lined landfill.
- **Garbage.** Meals, packaging and broken parts leave garbage, as in Eco. Garbage needs a place to go: a landfill, a compost heap or a recycler (Create crushing wheels, later Oritech machines). Garbage left in a home lowers its home score.

Exile Core owns pollution and garbage as world systems, and the villages thread reads them for village mood and needs.

### Climate, soil and living things

Crops, wild plants and animals are driven by a climate system and by the soil, as in Eco, so where and when you farm matters.

**Climate.** Every place has a temperature and a rainfall, read from four things: its biome, its altitude, the season, and local pollution. Seasons come from [Serene Seasons](https://www.curseforge.com/minecraft/mc-mods/serene-seasons) (NeoForge 1.21.1, 10.1.0.3), which already shifts temperature, snow, foliage colour and seasonal crops. Exile Core adds a climate layer on top: rainfall by biome and season, altitude cooling, and air pollution that slowly warms and dries a region (Eco's greenhouse effect, kept local). The Ledger shows the climate where you stand, and the survey map shows it for land you've surveyed.

**Crops have climate ranges.** Each crop has a temperature and rainfall range and growing seasons, in one JSON table. Inside its range it grows at full speed; outside, it grows slowly or not at all. Greenhouses (glass rooms the room scanner recognizes, with heating from Create or Oritech) stretch the season, and the space tier's sealed greenhouses ignore climate entirely.

**Pace.** The world runs on slower clocks than vanilla (Ian, 29 Nov 2026: "a more casual pace"): crops keep a third of their growth ticks, Dynamic Trees grows at a third of its default, a sub-season lasts 14 days and seasons wait while the server is empty, and to match, calories burn at half rate and food keeps three times longer. Bone meal and the work you do yourself keep their price; only time is slowed. Factors and where they live: `docs/pacing.md`.

**Soil.** Each farmland block holds three nutrients, as in Eco: nitrogen, phosphorus and potassium. Each crop uses its own mix, so planting the same crop again drains the same nutrient, and rotating crops keeps a field healthy. Nutrients come back from:

- compost, from garbage, scraps and spoiled food (nitrogen);
- bone meal and fish meal (phosphorus);
- ash from burnt fuel and wood (potassium);
- manure from fed livestock, and fallow seasons, which restore a little of everything;
- Create-made and later Oritech-made fertilizers, which restore the most but add tailings and runoff (soil pollution) if overused.

Polluted soil grows slower, so the garbage and pollution systems feed straight into farming. Farming skill levels let you read a field's nutrients at a glance, and perks raise yields and slow depletion.

**Wild flora.** Wild plants grow where the climate suits them, spread slowly, and run out if you over-harvest an area. They come back with time and the right season. Every wild plant feeds a system (meals, flasks, dyes, Tinkers materials), as the plan says.

**Fauna.** Animals live in regional populations, as in Eco. Hunting thins a region and a population regrows over time, faster in good climate and slower near pollution. Livestock needs feed, water, space and shelter, and gives manure for the soil. Fish follow water temperature and season, so the Fishing skill reads the climate too.

**Mods.** Serene Seasons for the seasons, with the Seasonal Integration data pack (GPL-3) as a starting point for crop tags. [Real Farming](https://www.curseforge.com/minecraft/mc-mods/real-farming) (NeoForge 1.21.1, ARR) is a candidate for wild crops, compost and manure bins, and pasture; it would be a private fork wired to Exile Core's soil. Exile Core owns climate, soil nutrients and wild populations, and every crop, plant and animal gets a row in their tables.

### Bees and genetics

Bees and breeding come in (Ian, 28 Nov 2026), with one rule from him: they must not be miserable. Forestry-style genetics is deep but opaque. You can't see the odds, mutations hide behind analyzers and tables you look up outside the game, a bad roll can wipe out a line you spent hours on, and progress is a grind. We keep the depth and remove the misery.

**One genome for every living thing you breed.** Bees, crops, trees and livestock share one genetics model, so there is one system to learn. Each organism carries two alleles per gene: one shows (dominant or recessive, as in Mendel), and the other is carried. The model lives in `libs/exile-rules` and is pure, tested code. Bees use it first. Crops, trees and animals follow on the same model, not three separate breeding systems.

| Organism | Genes | What they feed |
| --- | --- | --- |
| Bees | Species, productivity, lifespan, fertility, temperature and humidity range, flower, works underground, temper | Honey, wax, propolis, royal jelly, venom, pollination |
| Crops | Yield, growth speed, hardiness (climate range), soil need (their N-P-K mix), nutrition (the meal nutrients), flavor | Meals, flask reagents, trade goods |
| Trees | Growth, wood density, fruit, sap | Tinkers handle traits (density sets the trait), fruit, resin |
| Livestock | Yield (meat, milk, wool, hide), temper, hardiness, fertility, coat | Meals, leather, wool, trade |

**What makes it not miserable:**

1. **You can see the genes.** A Breeder's Loupe (Act 1, from the sketching kit) shows an organism's showing traits on its tooltip, with no analyzer and no honey cost. At Farming 30 the loupe also shows the carried alleles, and at Farming 60 it shows whether the organism breeds true. A bee or seed whose two alleles match carries a "true-bred" mark.
2. **You see the odds before you commit.** Pick two parents and the Ledger's Breeding page shows the chances for every gene in the offspring (a Punnett square, drawn), and any mutation the pair can make. For a mutation it lists each condition and whether it's met: climate, flower, soil, Resonance. Nothing is hidden or random beyond the odds on that page.
3. **Mutations are learned, not looked up.** Once you've seen both parent species, the Breeding page shows that they can mutate and what conditions they need. It shows the result as a silhouette until you breed it. You never need a wiki.
4. **Bad luck has a floor.** Each failed mutation attempt raises the next one's chance, so a mutation shown at 10% always arrives within a bounded number of tries.
5. **Lines don't die out.** A queen never leaves zero heirs, and stock doesn't decay with each generation (there's no "ignoble" drift). Losing a line takes neglect, not a single bad roll.
6. **Sensible times.** A bee generation takes minutes, not an hour. A crop generation is one growing cycle. Apiaries and fields catch up when their chunk loads (the same hourly catch-up as Exile Commons), so you don't need to keep chunks loaded to breed.
7. **Late game replaces grind.** At Act 7 a gene lab (in the Oritech fork, as one machine line) samples an allele and writes it into another organism. Once you've earned a trait, you never breed for it twice.

**How it ties in.**

- **Climate and soil:** each species' temperature and humidity range comes from Exile Core's climate. Crops' soil need draws on the field's N-P-K. Bees pollinate crops within range, which raises yield and speeds growth.
- **Chemistry:** honey is sugar, so it ferments into mead and ethanol (a fuel and a solvent). Beeswax seals jars and casks, so sealed food doesn't spoil, which is the SEALED storage rate in the spoilage rules. Royal jelly is a restorative reagent, venom a toxic one, and propolis a resin. Products go on the Materials tab's reagent list.
- **Create:** combs are pressed and spun into honey and wax on Create, then on Oritech's centrifuge at Act 7. It's the same recipe at each tier, so there is no separate bee centrifuge.
- **Skills:** Farming covers breeding, and there is no new skill. Farming XP comes from first breeds, true-bred lines and pollinated harvests.
- **Economy:** honey, mead, wax, candles and pedigree stock are trade goods in Exile Commons. Towns pay more for true-bred animals.
- **Surfaces:** apiaries are in-world surfaces. You see the frames, the comb filling and the queen through glass, and you work them by hand, not in a menu.
- **Finite world:** bees don't make ore. No bee produces metals or gems before Act 7. After that, at most a few Resonant bees gather trace Resonium, as one of the act table's paced infinite sources.

**Where it sits on the map.**

| Act | What opens |
| --- | --- |
| 0 | Wild hives and nests, smoked and robbed for honey; seed saving |
| 1 | Skeps, the Breeder's Loupe, crossing crops by planting them side by side |
| 2 | The wooden apiary with frames, opened by the Royal Comb from the Thrummother, the queen of the Waxen Hollow (Exile Frontier); breeding pens for livestock |
| 3 | The alveary, a climate-controlled multiblock (the first multiblocks) |
| 7 | The gene lab: sample and imprint alleles |

**Mods.** [Complicated Bees](https://www.curseforge.com/minecraft/mc-mods/complicated-bees) (NeoForge 1.21.1, v3.6.2, MIT, almost fully data-driven, with real diploid genetics) is the base. We take it as a private fork, move its genome into `exile-rules`, and reshape it to these rules. Its ore-producing species, its own tools and armor, and its Patchouli guide all go: gear is Tinkers-only, and the guide becomes the Ledger. Vanilla bees become the common wild species.

Turned down:

- Productive Bees (1.21.1, All Rights Reserved): bees that make ore break the finite world, and it brings its own centrifuge.
- Forestry: Community Edition: on 1.21.1 it's still an alpha (3.0.0-alpha7, LGPL-3.0). It brings backpacks, mail, power and farms that duplicate ours, and its genetics are the miserable kind.
- Gendustry and Binnie's Mods (ports): both need Forestry, and the gene lab covers Gendustry's job.

### Chemistry and alchemy

Alchemy is applied chemistry. Every material in the pack is made of elements on one periodic table, and every process that changes a material is a reaction you can read. That covers ore, metal, flask, fertilizer and smoke. There is no separate magic substance, no second ore list and no potion system beside it.

**The table.** [ChemLib](https://www.curseforge.com/minecraft/mc-mods/chemlib) (1.21.1-2.1.4 on NeoForge; its code is LGPL-2.1) supplies the elements, compounds, metals, gases and fluids as shared items, plus a periodic table screen. The UI kit reskins that screen as the Chemist's Chart. The pack shows only the elements its world uses: every element some item's makeup holds (below), about 40 real ones. The rest are hidden in EMI and cannot be obtained, so the chart never shows a dead square. Alchemistry's machines are cut. Its dissolver turns anything into elements, which breaks the finite world and duplicates Create's processing.

**Fantasy elements.** Six elements that the real table lacks, the Starfall elements, sit at the chart's centre. Each comes from one place in the story and has one job.

| Element | Symbol | Where it comes from | What it does |
| --- | --- | --- | --- |
| Resonium | Rs | Starfall shards, from Act 3 | The root of Arcana. Resonance is stored Resonium charge, so enchanting, Tinkers modifiers and spell devices spend it |
| Tensium | Tn | The Gearward Reach | Spring steel's alloying agent, and it stores kinetic energy in Create springs and flywheels |
| Pyrrhium | Py | The Kiln Reach | Kiln glass, and heat without fuel (superheating without blazes) |
| Fulgurium | Fg | The Stormwire Reach | Charged copper, and the wiring's top tier: lossless signal and power |
| Prismium | Px | The Prism Reach | Starlit crystal, which turns light into power; the Stellar Cannon's lens |
| Nullium | Nl | The Dark Realm | The last element. It unmakes other matter, and the Hollow Star is made of it |

The ore table's Reach materials (spring steel, kiln glass, charged copper, starlit crystal) become the alloys and compounds of these elements.

**The chart is a star chart** (Ian, 29 Nov 2026). The fallen star sits at the centre. Rings going outward are acts, the act in which you can first isolate an element. Sectors are families: life (C H N O P S), earth and salts (the light metals, metalloids and halogens), working metals, precious and heavy metals, and the Starfall elements. Reading outward is progress, and the act you are in is the edge of what you know.

**Every item has a makeup** (Ian, 29 Nov 2026). Every item in the pack, from a stick to a reactor, is made of elements on the chart, and its tooltip lists them. Raw materials get theirs from what they are (the ore table's minerals, wood, stone, flesh), and everything made gets the elements of what it is made from, following its recipe. Minecraft's own fantasy substances fold into the six Starfall elements, by each element's job, so no seventh element is needed:

| Substance | Its makeup | Why |
| --- | --- | --- |
| Redstone | Cinnabar HgS carrying Fulgurium | Fulgurium is signal |
| Glowstone, glow ink, glow berries, glow lichen | Phosphor (Ca, P) with Prismium | Prismium is light |
| Prismarine, sea lanterns, the heart of the sea | Silica with Prismium | Light under water |
| Blaze rods and powder, magma cream, fire charges | Sulfur with Pyrrhium | Pyrrhium is heat |
| Ancient debris, netherite scrap | Tungsten with Pyrrhium; netherite adds gold | Fire-proof, as tungsten is heat-proof |
| Soul sand and soil, sculk, echo shards, the Wither and its star | Resonium | Echo ore is already Resonium in sculk |
| Enchanting, spells, scrolls, ghast tears, phantom membranes | Resonium | Resonium is the root of Arcana |
| Slime and gels | Protein with Tensium | Tensium is elasticity |
| Ender pearls, chorus, purpur, shulkers, end stone, the dragon | Nullium | The void; teleport draughts already take a Nullium trace |
| Nether wart and fungi | Organic matter with sulfur | Real chemistry |

An item can hold a trace of an element long before you can isolate it, as Starglass holds Resonium from Act 1 and only gives it up at Act 3. Redstone carries Fulgurium from Act 1, and an ender pearl carries Nullium from Act 8; refining them out waits for the element's act. The new squares this adds to the chart are real elements only (beryllium from emerald, magnesium and manganese from rock, chromium, titanium, tungsten, osmium and others that makeups need).

**Ores are minerals.** Each ore block is a mineral, and its tooltip shows the formula. Examples are hematite Fe₂O₃, chalcopyrite CuFeS₂, cassiterite SnO₂, galena PbS, sphalerite ZnS and bauxite. The ore data pack places them. Processing is chemistry done on Create: crush, wash, roast, reduce and refine. Each step frees elements and byproducts:

- Roasting sulfides gives off sulfur dioxide.
- Reducing with coke gives off carbon dioxide and leaves slag.
- Refining galena yields silver.

Better processing recovers more of each element. That is the pack's rule that tech improves outputs, put in chemical terms.

**Metals and alloys.** Tinkers' smeltery melts elements and alloys them by ratio. Bronze is Cu₃Sn, brass is Cu₂Zn, electrum is gold with silver, and steel is iron with carbon. Each material's traits follow from its elements: lead is heavy and soft, and tin resists corrosion. The trait list then reads as chemistry, not as arbitrary.

**Soil.** The N-P-K of soil is literal nitrogen, phosphorus and potassium. Fertilizers are compounds:

- Saltpeter (KNO₃).
- Bone ash (calcium phosphate).
- Potash (K₂CO₃), made from wood ash.
- Ammonia from a Haber line, at Act 7.

Farming XP rewards keeping all three in balance.

**Pollution.** Pollution is made of compounds. CO₂ and SO₂ go into the air, where they drive climate and acid rain. Slag and heavy metals (lead, mercury and arsenic) go into soil and water. Scrubbers and slag processing turn them back into useful elements, so cleaning up is part of production, not a tax.

**Alchemy and flasks.** A flask (PoE-style, owned by Exile Core, its body cast in the smeltery) is a solvent plus reagents. Each compound carries properties: restorative, stimulant, toxic, volatile, catalytic or resonant. A flask's effect, strength and side effects come from those properties. Brewing is therefore designing a formula, and the formula is written on a recipe card, like a production pattern. Vanilla brewing is removed. Explosives are chemistry too. Black powder is KNO₃ with sulfur and carbon, and later propellants use Pyrrhium and Fulgurium.

**Food.** Nutrients stay carbs, protein, fat and vitamins. Chemistry enters the kitchen in three places:

- Salt (NaCl) slows spoilage.
- Lye is used in curing and soap.
- Fermentation turns yeast and sugar into ethanol, which is also a fuel and a solvent.

**Skills.** There is no new skill:

- Smithing covers metallurgy.
- Arcana covers alchemy and the fantasy elements.
- Farming covers fertilizer.
- Engineering covers the large processing lines.

The Chemist's Chart fills in as you first isolate each element, like the bestiary. A higher Arcana level reveals more detail about each reaction.

**One sulfur.** Some mods bring their own sulfur, saltpeter, lead or silver: Create addons, Oritech and Tinkers among them. Those items are unified to ChemLib's through `c:` tags and Almost Unified, and the duplicates are hidden. Elements unlock in the order of the act table's materials column.

### Units: energy, power and fluids

As in Factorio, the pack measures energy in one set of units, and every fuel, machine, wire and engine speaks it. Energy is in joules (kJ, MJ, GJ) and power is in watts (kW, MW). Fluids are in millibuckets, where 1,000 mB is one bucket and one cubic metre. Temperature is in °C. No mod's own unit appears in front of the player.

**The conversions.** These are fixed and written down once, in Exile Core:

| What | Inside the mod | What the player sees |
| --- | --- | --- |
| Burnable fuel | vanilla burn ticks | 1 burn tick is 2.5 kJ, so a burner at full fire draws 50 kW. Coal is 4 MJ |
| Electricity | FE (Forge Energy, used by Oritech and the rest) | 1 FE is 100 J, so 1 FE per tick is 2 kW |
| Rotation | Create's stress units (su, already scaled by speed) | 1 su is 10 W, so one steam engine at 16,384 su makes about 164 kW |
| Heat | Create's heat levels, boiler and Pyrrhium heat | kW of heat into a boiler; steam carries a temperature |
| Fluid fuel | mB | MJ per bucket |
| Food | calories | kcal, shown as Cal; 1 Cal is 4.184 kJ, so food is energy in the same ledger |

**Fuel values come from one table.** The `exile/fuels` data table gives every burnable item its value in MJ. Exile Core sets furnace burn times from it, so vanilla furnaces, Create's blaze burners, Tinkers' smeltery and Oritech's generators all agree. Fuel values follow chemistry: wood, then charcoal, then coal, then coke, then refined fuels, then Pyrrhium. A fuel that is not in the table burns at its vanilla time and shows the converted value.

**Conversion costs something.** Each step between rotation, electricity and heat goes through a machine with an efficiency below one (alternators, electric motors, boilers). Better tiers convert with less loss. That is the Eco rule again, and it means no loop makes free power. The power column of the redundancy audit stays: Create's rotation comes first, electricity starts at the Oritech tier, and both are measured in watts.

**Where it shows.** Every tooltip, the factory planner, Create's goggles, the Oritech fork's screens and the Ledger's recipes all show the same units, through the UI kit. Machines show what they use and what they make (“Uses 90 kW”, “Makes 1.6 MW”). Fuels show their value (“Fuel value 4 MJ”). Vehicles show their engine power and their fuel per kilometre. Multiblocks show their rated power. The style guide sets the number format.

### Shaders and performance

The pack should look warm and lamplit and run well on a friend's laptop. There is one renderer, one shader pipeline and one set of optimizations, chosen to work with Create's Flywheel.

| Job | Mod | Why this one |
| --- | --- | --- |
| Renderer | Sodium (official NeoForge build) | The fastest chunk renderer on 1.21.1. It replaces Embeddium, Rubidium and OptiFine, none of which ship |
| Shaders | Iris, with Iris & Oculus Flywheel Compat | Shader packs on Sodium; the compat mod keeps Create's moving contraptions visible with shaders on |
| Culling and batching | Entity Culling, ImmediatelyFast | They skip hidden entities and block entities and batch HUD and text drawing. That matters with many machines and the parchment UI |
| Memory and startup | ModernFix, FerriteCore | Faster launch and much less memory with a large mod list |
| Server ticks | Lithium (NeoForge build) | Cheaper ticking for mobs, hoppers and chunks, without changing game rules |
| Profiling | spark | A profiler for finding the slow machine or mod. The pack tests use it too |

C2ME is left out for now, because its threaded world generation is risky with the ore data pack and the Frontier biomes. It can be tried later behind a test.

**The shader pack.** Exile Lantern, written for this pack (Ian, 29 Nov 2026: "bespoke and custom to this, not a pre-determined shader pack, but handcrafted and artisanal"); no stock pack ships. Warm lamplight and parchment-warm sun, soft shadows, blacks that rest on soot, a page-edge vignette and paper grain. Six rings round the Sunken Foundry each have their own air and grade (Wake gold, Settling mist, Frontier's amber redwood haze and sunbeams, Hardlands' clear cold, Outlands ash), and the Foundry itself turns soot-red inside. The sky tells the story: the broken starfield and the fixed Hollow Star. Resonance glows breathe together; Foundry stone keeps a banked ember. The Nether is soot over molten glow with heat haze; each Reach and the Dark Realm has its own folder and grade. Blocks get specular, normals and parallax depth from LabPBR maps, which the art pipeline draws for our textures, with a generated fallback for everything else. Four tiers: Candle (no shadows), Lantern (default), Hearth and Starglass. Shaders ship switched on; F8 turns them off. Source and notes in `shaders/README.md`.

**The budget.** With shaders on, the target is 60 fps at 12 chunks on a mid-range laptop in a busy Act 6 base. With shaders off, it is 90 fps. The pack tests measure both with spark in a saved benchmark world, and a mod that blows the budget gets fixed, configured or cut. This is part of the one-mod rule.

## Multiblocks

Ian loves Oritech as a concept: big, animated multiblock machines, with upgrades as addon blocks you attach. It has a NeoForge 1.21.1 build (1.2.14, 28 Nov 2026; the 1.21.1 branch now gets bug fixes only). Its source is public under CC0 on GitHub (Modrinth lists CC-BY-4.0), and some models and textures are adapted from Techarium under CC BY-NC.

**Decision: fork Oritech privately and fit it to the pack**, rather than take it as is or write our own from scratch. It already has the hard part (animated multiblocks and addon-block upgrades), and the fork lets us change it at the source. The fork stays private, like the others.

What the fork changes:

1. **Look.** Retexture to the pack's brass, copper, iron and glass look (see the style guide). Machines stay animated: you should see the gears turn, the hammers fall and the furnace glow.
2. **Power.** Early Oritech machines run on Create rotation through a gearbox input. FE machines come later, matching the ladder: Crafts and Additions at Act 3, then Mekanism and AE2 power at Act 7.
3. **Ores and outputs.** Oritech's ores and worldgen are switched off. Its processing chains join the one ore chain, and each step it adds gives more output per ore than Create alone, so tech improves output, as the design principle says.
4. **Gear.** Its electric tools and armor are removed under the gear rule. Its tools come back as Tinkers modifiers where they fit (a drill head, a jetpack module).
5. **Augments.** Oritech's player augments become Exile Core stat sources and talent nodes, made at the Augment Station and gated by act.
6. **Pollution and garbage.** Its generators and processors feed the pollution and garbage systems, and its filters and recyclers become the cleaner tier.
7. **Infinite sources.** Its quarries, lasers and pumps respect depletion, and nothing infinite comes before Act 7.

**Native multiblocks of our own.** Exile Core adds a small multiblock framework (a structure defined in data, a controller block, and addon blocks for upgrades), and our own machines use it: the storehouse, the forging step's bloomery and power hammer, the Harmonizer, and the Stellar Cannon. They share Oritech's look and upgrade style, so the two read as one family.

**Where multiblocks sit on the map:**

| Act | Multiblocks |
| --- | --- |
| 1 | Bloomery and the first forge (ours) |
| 3 | Storehouse (ours), scrubbers; ore processing stays Create's |
| 4 | Power hammer and quench tank (ours); Immersive Engineering's multiblocks fill Acts 4 to 6 (#329) |
| 7 | Oritech opens, gated on nickel: its pulverizer, foundry, centrifuge and assembler, large reactors and generators, laser drills, the endless well |
| 8 | Oritech's particle accelerator, Hardmode processing |
| 9 | The Stellar Cannon (ours) |

This is tracked in issue #8 in the pack repo.

## Style guide

Every piece of content, ours or a third party's, should look, read and sound like one world. Third-party content is brought in line with a pack resource pack (textures, models, names, item text) and, for forks, at the source.

### The world in one paragraph

Long ago the stars fell: the Starfall. Their power, Resonance, sank into the ground, and the old artificer order learned to draw it out with machines. Their works ruined and their order scattered, you arrive as an exile with nothing. Every power in this world, from a spell to an enchantment to a jetpack, is Resonance worked by a machine you built. One star never fell. The Hollow Star has hoarded the Resonance the others gave up, and everything you build points at it.

### Look

- **Physical and made by hand.** Machines show how they work: gears, belts, pistons, glass windows onto moving parts, glowing heat. Nothing is a featureless box with a GUI.
- **Materials tell the act.** Each act has a signature material and colour, so you can tell an item's act at a glance.

| Acts | Signature look |
| --- | --- |
| 0 to 1 | Wood, stone, rope, raw copper; warm browns |
| 1 to 3 | Brass, copper, riveted iron, leaded glass; Starglass's pale gold glow |
| 4 to 5 | Blackened iron, cobalt blue, molten orange; foundry soot |
| 6 | Sculk teal, echo crystal, bone white |
| 7 | Nether Star white-gold, obsidian, polished steel |
| 8 to 9 | Enamel white, chrome, deep-space violet, CelesTech's optics |
| 10 | One look per Reach: brass clockwork, kiln red, storm blue, prismatic white |
| 11 | Void black with the Hollow Star's cold, hungry light |

- **Resonance has one colour.** A soft blue-white glow, the same everywhere it appears: in an enchanted tool, a magic machine, a flask, a spell. If something glows that colour, it's Resonance.
- **Textures are 16×16,** vanilla-plus in shading, with no high-contrast outlines. Mods whose art clashes get retextured in the pack resource pack.

**The sky tells the story.** Act 0 has a sparse starfield, with dark gaps where stars fell. The Hollow Star is always visible, and it looks hungrier with each act. After the Tolling Ring falls, Starfall nights begin and shards come down. Those shards stay a curiosity until Act 3, when processing and Arcana can refine them into Resonium (see Chemistry). Later, the old artificers' constellations appear, shaped like machine signs. Each Reach and the Dark Realm has its own sky. The art thread's batch 10 draws these.

**Motion and depth.** Blocks and items may use animated textures, glow layers (emissive, so they read in the dark and under shaders) and 3D models where a flat sprite would undersell them. Entities use keyframe animation. All of it follows the look-by-act table and is checked at GUI scale 3 and under the default shader. The art thread's batch 11 draws these.

### Naming

- **Plain, physical words.** Name things for what they are or do: Tuned Core, Gearwork Heart, Keeper's Crucible, power hammer. No sci-fi jargon (no "quantum", "nano" or "omni"), no fantasy filler (no "mystic" or "arcane essence").
- **Bosses** take "The" plus a noun phrase that says what they are: The Tolling Ring, The Escapement, The Arc Tyrant.
- **Places** take "the" plus a plain noun: the Dissonance, the Kiln, the Descent.
- **Mods we write** are named "Exile" plus one word (Exile Core, Exile Tinkers, Exile Frontier, Exile Commons). Mod ids use underscores (exile\_core).
- **Renames.** Third-party items whose names break the voice are renamed in the pack's language files, and the old name goes in the tooltip's second line so wikis still help.
- **Sentence case** for every item and block name in lists and UI, except proper names.

### Lore voice

- The Artificer's Ledger is written by the old artificers to whoever comes after: practical, a little weary, proud of their work. Think of an engineer's notebook with marginal notes, not a prophecy.
- Short sentences. Concrete detail over adjectives. Humor is dry and rare.
- Lore never contradicts mechanics. If the Ledger says the Splinter Core hums, it hums in game.
- Town folk speak plainly and about their own lives and trades.

### Storytelling and lore books

The world tells the story by where things stand. Relay pylons point toward the Foundry. Survey posts, tuning towers, workshop ruins and sealed vaults mark the old artificers' work, act by act. The world generation thread places them (spec in the repo, `docs/worldgen.md`, #46), and every worldgen change is judged by eye first, with a screenshot tour.

Lore books are found in the world, in three kinds: journals, field notes and treatises. Each is written in the lore voice above.

- **The Library.** Reading a book for the first time logs it in the Ledger's Library, with a mark on the map where you found it. The Ledger is a book held in first person, so there is no menu.
- **Treatises teach.** A treatise raises its skill by one level the first time each player reads it. There are five per skill, spread across the acts. The level is given directly, so it bypasses the meals × home multiplier and needs no calories.
- **Who does what.** Exile Core owns the book item (driven by book JSON), the Library and the treatise effect (#45). The world generation thread places the books and writes the first set.

### Item text

Every item has the same tooltip order:

1. Name, coloured by rarity (Apotheosis's colours).
2. Act and level: "Act 4 · item level 34".
3. What it does, in one line of plain words.
4. Stats and affixes (generated).
5. One line of lore in grey italics, at most twelve words, and only on items that earn it (cores, keys, boss drops, uniques).

The act line is the most important part: it tells players at a glance where an item belongs on the map.

**Units.** Every quantity uses SI units with a prefix, so a number shows at most three significant figures: 4 MJ, 90 kW, 1.6 MW, 250 mB, 165 °C, 600 Cal. There is a space between the number and the unit, and plurals are never used. Rates are per second, never per tick. No mod's own unit (FE, RF, su, burn ticks) appears on screen; see Units under What the pack removes.

### UI

- One pack theme across screens: dark parchment panels, brass trim, the Resonance blue-white for highlights.
- The Ledger (Exile Core's book and screen) holds every progression surface: skills, meals, home score, talents, the progression map, and objectives. There is no separate quest book.
- Numbers players need to plan with (multipliers, home score, pollution where you stand) are always one key away in the Ledger, never hidden in a debug screen.
- The Ledger is the one recipe viewer, and every recipe shows its act.

## Integration pass

Every system takes something from another and gives something back. This table is the check: a system with an empty column is a dead end.

| System | Takes | Gives | Owner |
| --- | --- | --- | --- |
| Skills and player level | XP from every action; the meals × home multiplier | Perks, talent points, perk-gated recipes | Exile Core |
| Meals | Crops, fish, animals; Create food machines | The meals half of the multiplier; garbage | Exile Core, food mods |
| Room scanner | Furniture value table, light, size, garbage in the home | The home half of the multiplier; town folk housing | Exile Core |
| Gear | Smeltery metals, boss cores, the forging step | Every tool, weapon and armor piece; tier gates | Exile Tinkers, Neo Tinkers' |
| Enchanting and affixes | Resonance from Arcana machines; gems | Tinkers modifiers through the bridge; accessory affixes | Exile Tinkers, Apotheosis |
| Create and addons | Ore, rotation | Processing, food, decor, the Gearward's gate | Create |
| Multiblocks | Rotation, then FE; ore | More output per ore; pollution; the Stellar Cannon | Oritech fork, Exile Core |
| Storage | Blocks in stockpiles and storehouses; items in chests and AE2 | Autocrafting, logistics | AE2, Exile Core |
| Villages and economy | Coins, stockpiles, your relationships and objectives | Trades, services (or refusal), town folk | Exile Commons |
| Bosses, biomes, Reaches | Each act's tech | Cores, keys, exotic materials | Exile Frontier |
| Ore and worldgen | Nothing: it is the start | Every ore, by act | Ore data pack |
| Pollution and garbage | Machines, fuel, meals, broken parts | Pressure on crops, homes and village mood; recycling outputs | Exile Core |

**The weave: each tier's signature parts go into the next tier's.** A new tech tier is built from the one before it, never beside it: Oritech's first machine core is a ring of Create casing, AE2's inscriber starts on a Create press, CelesTech's structure assembler runs on an Oritech motor and an AE2 processor. Each tier still starts its ore chain from raw ore, so no step is done two ways (Create's crushed ore does not feed Oritech's fragment forge). The hand-off list is `docs/progression/weave.md`, written and checked by `tools/progression/check_weave.py` from `docs/progression/weave.json`.

### Gaps this pass found

Each gap has an owner and, where it's code, an issue in the pack repo.

1. **Second-wave keys.** The boss roster's row 9 says the three war engines each have "their own key". Keys now belong to the four Reaches, so the war engines should drop cores instead. Owner: the Terraria-track thread.
2. **Numismatics.** The plan's Create addon table kept Create: Numismatics as trade money. Coins replace it, so it leaves the roster. Fixed in the plan.
3. **XP costs.** Apothic Enchanting, anvils and Create: Enchantment Industry all assume vanilla XP. The bridge in Exile Tinkers converts them to Resonance (pack issue #6).
4. **Stockpiles.** Both Exile Core and Exile Commons need them. Exile Core owns stockpiles and storehouses so they work without a village, and Exile Commons reads them.
5. **Pollution, garbage, inventory growth, farm limits and the mob-drop rule.** All are new Exile Core systems, filed as one pack issue.
6. **Fluids.** The water and lava source game rules and Create's infinite-fluid threshold are pack config, filed with the first wave of mods (pack issue #4).
7. **Ores for the Reaches and the second wave.** The ore table has no rows for them yet. Owner: this bible's ore table, once the Terraria-track thread names the materials.
8. **Coin minting.** Where coins first enter the world (boss and map drops, town folk wages, sales) isn't settled. Owner: the villages thread.

### Later: dynamic content hooks

Ian wants a hook system so AI-generated content (bosses, items, town folk, Ledger objectives) can be added later. It isn't built now. To keep the door open, everything we write is data-driven: registries load from data packs, value tables (furniture, materials, prices) are JSON, and Ledger objectives are data, not code. When the hook comes, it adds content through those same files, validated against this bible's numbers and style. Filed as a later milestone in the pack repo.

**One judge service in Exile Core.** Towns are freeform, so the villages thread asks a model (Jev, sparingly) to name a room's type from the room scanner's compact summary: size, furniture by category, top materials, work blocks, light, windows and doors. Exile Core hosts that as one shared service: a question type, the summary and an answer schema go in, and a cached, validated answer (or nothing) comes out. It runs on the server only, reads its key from the server's environment (set by the host's launch script from Ian's Secret Manager, never in the pack or the repo), shares one daily call cap across the pack, and always falls back to the rules. The dynamic content hooks will use the same service and the same budget. To feed it, the furniture table gains a room-type hint per piece, and room types grow to the twelve in the villages section.
