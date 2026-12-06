[← Friendsgiving 2027 design bible (index)](../01-design.md)

## How to use this bible

This is the one design document for the pack. This **Design** tab says how it fits together: the order you meet things in, the numbers every mod follows, what the pack takes out of vanilla, and how things look, read and sound. The What's in the pack tab (formerly the pack plan) says what is in the pack and why: the mods, our own mods and the glue between them. Wherever this tab says "the plan", it means that tab. When the two disagree, this tab wins on order, numbers and style, and that one wins on contents. Concept art and models live in the [Art Gallery](https://claude.ai/artifact/AeDEpHVCRMw4ndtsvEsoJ7), which the art thread keeps.

Three rules hold for everything:

1. **Every piece has a place on the map.** A mod, item, boss, biome or machine gets an act before it goes in. If it has no act, it waits.
2. **Every piece has an input and an output.** It takes something from an earlier act and gives something a later act needs. A dead end gets cut or wired up.
3. **Every piece follows the style guide.** It needs a name, a look and a line of item text in the pack's voice. Third-party content gets renamed and retextured through resource packs, or through our forks.

Who owns what: the boss and biome roster, the four Reaches and town folk belong to the [Terraria-track thread](#cmsg_01AZSPaERnumVnx9knty95JWEzYhVgV6kPzL6nDYwNonRo). Villages, the economy and coins belong to the villages thread. This bible holds the map they hang on, the numbers and the style. The code lives in the pack repo, cybersicilian/exilecraft, on branch `user/Ian`.

## The one-mod rule

The pack should feel like one mod (Ian, 28 Nov 2026). Aesthetics, cohesion and no redundancy come first, before features. This rule is checked, not hoped for:

1. **One system per job.** If two mods do the same job, one goes, or they merge behind one face. Players should never see two ways to do the same thing at the same act.
2. **One look and one voice.** Every screen, texture, name, tooltip and sound follows the style guide. Third-party content is retextured, renamed and re-skinned until it doesn't stand out.
3. **Everything has a place.** Every item, block, machine and mob has an act, an input and an output. Orphans are cut.

**4. Verbs, not numbers** (Ian, 28 Nov 2026). Content shouldn't be stat porn. Progression gives new verbs, mechanics, places and automation: something you can now do, build, see or reach. A new tier of anything (a material, a perk, a brew, a dish, a focus) brings a new trait or verb, never only bigger numbers. Numbers grow in exactly three places: each skill level's flat bonus, the Skyrim-style attribute pick at each character level (Vitality, Stamina or Focus), and the act scaling of monsters and on-band gear in the content spec. Perks, feats, flask and draught properties, table effects and magic accessories are all verbs, as the Skills and perks, Alchemy, Food and Magic tabs show.

**5. Logical completion** (Ian, 28 Nov 2026). A variant we add exists in every family it belongs to. A new wood such as redwood gets every wood block (planks, stairs, slabs, fences, gates, doors, trapdoors, signs, hanging signs, buttons, plates, boats) and every other mod's wood set too: furniture, cabinets, windows and chisel variants. A metal gets every form, a stone its full set, and a food every dish form its family has. A variant we can't complete isn't added. The families are listed under Logical completion, below, and a pack test checks them.

**6. Decor is welcome** (Ian, 28 Nov 2026). Decorative variety is a feature, not clutter. Each material gets a full decorative family (cut, polished, bricks, tiles, pillars, chiseled, mossy and cracked where they fit), because decor feeds room scoring and towns. The redundancy rule is about systems and jobs, not about looks: many ways to make a wall look different is good, two machines that do the same job is not.

**Before any mod enters the pack**, it passes a cohesion check: it has an act; it doesn't overlap a row of the audit table below (or it replaces that row's choice); there's a plan to retexture and rename it; and its screens fit the UI kit. Pack tests enforce the parts a machine can check: no item without an act, no recipe without a station, no two items sharing a unified tag, no mob without a bestiary entry, no furniture without a value row, no screen left on vanilla's default look, and no variant missing a member of its family.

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
| Block variety | Rechiseled, Chipped, Chisels and Bits | Chipped for variants, at its workbenches; Chisels and Bits for bits | Rechiseled is not added |
| Stone building blocks | Vanilla, Create's palettes, Quark's stone variants, Stoneworks, Bits 'n' Bobs and Supplementaries tiles, Chipped | Stoneworks fills each vanilla stone's missing members (cobbled, cracked and mossy bricks, tiles, shingles, pavers, plates), all from the stonecutter; when two blocks share a name, the one already in the pack stays (#320) | Stoneworks' same-named copies are hidden with their recipes off; Chipped's copies of Stoneworks blocks leave their bench groups and Stoneworks' take their place |
| Roofs | Stairs and slabs, Macaw's Roofs, Quark thatch, Quark terracotta shingles, Stoneworks stone shingles | Macaw's Roofs for roof shapes (every wood through Every Compat, stones, terracotta, concrete, thatch); thatch, terracotta shingles and stone shingles stay as roofing blocks, one per material (#320) | Macaw's thatch roofs are made from `#c:thatch` (Quark's), so there is one thatch |
| Food | Farmer's Delight, Create food addons, food mods | One food table; duplicates unified | Duplicate foods are merged by tag |
| Seasons and climate | Serene Seasons, other season or temperature mods | Serene Seasons plus Exile Core's climate | No second season mod |
| Health | First Aid, other body or health mods | First Aid New | No second health mod |
| Movement | Parkour mods, Smart Moving | One Agility fork | No second movement mod |
| Recipe viewer | JEI, REI, EMI | EMI | JEI and REI are not added |
| Maps | Minimaps, JourneyMap, Xaero's | The drawn map in the Ledger | No minimap mods |
| Quests and guides | FTB Quests, Patchouli books, mod wikis in game | The Ledger | Mod guide books are folded into the Ledger |
| Chunk loading | Mekanism, FTB Chunks, Create addons | Towns and Outpost Deeds | All other chunk loaders are cut |
| Money | Emeralds, Numismatics' coins | Four coins | Others are cut; Numismatics' machines run on the four coins (#507) |
| Signals | Redstone, Create links, logic mods | Terraria-style wiring on a redstone carrier; Create links as wireless wiring | Redstone dust and its parts are removed |
| Vehicles | Create contraptions and trains, vehicle mods | One vehicle family (below) | No second vehicle mod |
| Client rendering and its settings | Sodium, Embeddium, Rubidium, OptiFine; Sodium Extra, Embeddium Extra; Reese's Sodium Options, Sodium Options API; More Culling, Entity Culling | Sodium with Sodium Extra's switches on Reese's one settings screen; More Culling for block faces (leaves, frames), Entity Culling for entities and block entities (#324) | Embeddium, Rubidium, OptiFine and Sodium Options API are not added |
| Dynamic light | LambDynamicLights, Sodium Dynamic Lights | Sodium Dynamic Lights (pulled in by Immersive Lanterns) | LambDynamicLights is not added |
| Server-side speed-ups | Lithium, FastSuite, Noisium, C2ME | Lithium for ticking, FastSuite for recipe lookups, Noisium (on trial) for terrain noise: three different jobs (#324) | C2ME stays out (threaded world generation with the ore data pack) |
| Sound | AmbientSounds, Ambient Environment, Dynamic Surroundings; Sound Physics Remastered; Presence Footsteps | AmbientSounds for background by biome, Sound Physics Remastered for acoustics, Presence Footsteps for steps: one mod per layer (#323) | Ambient Environment and Dynamic Surroundings are not added |
| Title and loading screens | FancyMenu with Drippy Loading Screen, Custom Main Menu, YUNG's Menu Tweaks | FancyMenu and Drippy, laid out in the UI kit (#323) | YUNG's Menu Tweaks only if it adds world-screen tidying FancyMenu can't, and then without its own look |
| Weather visuals | Particle Rain, Sodium Extra's weather switches, cloud mods | Particle Rain for rain, snow, sand and fog; Sodium Extra's switches are its off switches, not a second system (#323) | Better Clouds is held as the one cloud mod, untested |

The audit is redone whenever a mod is added. If a new mod overlaps a row, it either replaces that row's choice or stays out.

### Logical completion: the families

Every variant belongs to one or more families, and gets every member of each (rule 5). Decorative members are part of the family (rule 6).

| Family | Every variant gets | Variants today |
| --- | --- | --- |
| Wood | Log, stripped log, wood, stripped wood, planks, stairs, slab, fence, gate, door, trapdoor, sign, hanging sign, button, pressure plate, boat, chest boat, leaves, sapling; Handcrafted and Macaw's furniture, Macaw's roofs, a Farmer's Delight cabinet, Create windows, Chipped variants; a Tinkers handle material and a Dynamic Trees species | Vanilla woods; our rubber, date palm and mango; any new wood |
| Stone | Raw, cobbled, polished, bricks, cracked and mossy bricks, tiles, pillar, shingles, chiseled, each with stairs, slab and wall; Chipped variants; Create's cut forms | Andesite, granite, diorite, tuff, calcite, deepslate, basalt, blackstone, Create's palette stones, any new stone |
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
- Create's palette stones, basalt and blackstone need Chipped and furniture counterparts.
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
| Trading | Frontier residents' merchant offers; Commons' market and prices | Commons' market, sold over shop counters in the world. The vanilla merchant screen goes | Commons |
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
| Recipe viewers | EMI; Oritech's built-in JEI and REI support | EMI only; JEI and REI never ship | Pack (#4) |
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

