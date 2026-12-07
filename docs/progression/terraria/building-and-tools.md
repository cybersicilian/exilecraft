# Terraria audit, wave 2: tools, building and materials

Owners: **Core** (Exile Core: paint, wires and facades, rooms, workshops, station ladders, Construction and Mining
passives), **Tinkers** (Exile Tinkers: heads, harvest tiers, prefabs), **Commons** (townsfolk shops), **Frontier**
(Starfall, Reaches), **Wilderness** (pockets, landmarks), **decor** (the decor family's ledger and generators),
**pack** (roster, configs, data packs). Written 2026-12-04 (wave 2).

**Summary: 108 rows: covered 67, partial 18, gap 2, skip 21** (counted by script over the tables below; rows that only
point at the first wave's town slice count under the status they carry here).

This is the item-level follow-up to the category audit of 2026-11-30 ([README.md](README.md)). It takes Terraria
1.4.4's tools, building materials, furniture, crafting stations, ores, bars and decor item by item, groups items that
share one verb into one row, and maps each row onto the pack. Sources: terraria.wiki.gg's crafting stations, grappling
hooks and pickaxe power pages (read 2026-12-04; the wiki now documents 1.4.5/1.4.6, which adds nothing to these
lists that changes a row), plus the item lists known from 1.4.4. As everywhere, **we take verbs and shapes, never
Terraria's names, characters, art or exact designs**: Terraria names appear only in the Source and Thing columns.

Rows already in [town-and-collecting.md](town-and-collecting.md) § Building and § Exploration loot (walls, biome
furniture sets, wires, actuators, teleporters, plates and traps, statues, banners, trophies, paintings, music boxes,
mannequins, chest tiers, pots, keys, mimics, sword shrine, extractinator, shimmer, gemcorns, Torch God, graveyards,
kites and golf, mirror) are referenced, not repeated. Two of its rows are now stale and are corrected here: **paint
and coatings** (marked skip; Exile Core's paint is built, #1555) and **hammer slopes** (marked skip; slopes are
covered several ways). Its open check, "does Create's washing do the extractinator's job", is answered: no, washed
gravel gives no iron nugget (`docs/progression/families/create-core.md` line 41), so sifting is no ore road (rule 5).

## 1. Inventory and mapping

### Tools: digging, cutting and the pickaxe-power ladder

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Pickaxes by ore (copper through platinum, the evil picks, molten, the Hardmode picks, luminite picks) | Dig; a better pick digs more kinds of block | covered | Tinkers pickaxe and pickadze from Act 0 on every Tinkers material (`ledger/gear.csv`); vanilla gear cut (rule 6) | none | - |
| Terraria | Pickaxe power gating (meteorite 50, obsidian and evil ores 55, hellstone and dungeon brick 65 to 100, each Hardmode ore pair 100/110/150, chlorophyte 200, temple brick 210) | A hard tier per ore, opened by the last ore's pick | partial | Vanilla's four harvest tiers on Tinkers heads, plus the Act 8 tier (`exile_tinkers:needs_tier_8_tool`, Enderite heads, `DESIGN-CALLS.md` § gear 13, #929); Cinderite's Slagcutter cuts Foundry stone past the breaker line (`material-roles.md` line 103); the rest is soft, by ring and act (README rule 12) | none: rule 12 prefers soft gates, and the two hard tiers sit on boss rungs as it allows | - |
| Terraria | Drills and the laser drill (pick power on a held machine) | Dig faster from a powered tool | skip | Powered tools cut ("Gear rule (audit 2026-11-28: powered gear cut)", `cuts.md`); Create SA's portable drill cut for the sledge hammer (`ledger/gear.csv`) | Rule 2: a drill is a faster pick. Create's mechanical drill on a contraption is the machine road | - |
| Terraria | Area digging (none in vanilla; the mods' hammers and Fargo's veinminers) | Break a whole vein or a face at once | covered | FTB Ultimine, range from the Mining level, 3 to 64 blocks (`DESIGN-CALLS.md` § gear 11, #932); Tinkers excavator and sledge 3x3; vein hammer cut as the duplicate (`ledger/gear.csv`) | none | - |
| Terraria | Axes and chainsaws (copper axe through the Hardmode chainsaws) | Fell trees | covered | Tinkers hand axe and broad axe (`ledger/gear.csv`); Dynamic Trees fell the whole tree (`pack/ROSTER.md`); chainsaws are powered gear, cut | none | - |
| Terraria | Hammers (break walls) and hamaxes, pickaxe axes, drax (several jobs in one tool) | One tool, several jobs | covered | Tinkers mattock (axe and adze), pickadze, kama (hoe and shears) (`ledger/gear.csv`); the sledge hammer | none | - |
| Terraria | Hammer slopes and half blocks | Shape a placed block's top | covered | Stairs and slabs for every family; FramedBlocks slopes, corners and prisms at the carpentry bench; Chisels & Bits at Act 1; Macaw's roofs (`families/decor.md` act ladder, design call 1) | Correct the first wave's "skip" row | decor |
| Terraria | Staff of Regrowth, Acorn-planting tools | Grow grass on bare ground; harvest herbs whole | partial | Bone meal; swet balls spread grass at Act 5 (`ladder.md` Build 5); RightClickHarvest replants (`pack/ROSTER.md`) | none: no verb missing worth an item | - |
| Terraria | Bug net, golden bug net, lavaproof net | Catch critters (incl. in lava) | covered | Bok's Butterflies net (`pack/ROSTER.md`); critters are the town slice's | none | - |

### Tools: wiring, measuring and painting

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Wrench in four colours, wire cutter, multicolor wrench | Lay, cut and choose signal wires | partial | Energy wires in four colours, laid and cut with any `#c:tools/wrench` (`docs/wiring-conduits.md`); signal wiring is #22, which reuses `WireColour` | Ride #22: signal wire takes the same four colours and the same wrench (sneak cuts), so no second tool | Core |
| Terraria | Mechanical lens, Wire Kite | See wires anywhere | covered | Holding a wrench or wearing goggles reveals strands behind facades (`WireReveal`, `WornReveal`, `docs/wiring-conduits.md`) | #22's signal wires use the same reveal | Core |
| Terraria | Actuators, actuation rod | Make a block passable on a signal or by hand | gap | #22 names an actuated frame (town slice thin spot 5); the Ghost Coat hides a block but you still bump into it (`docs/dyes.md` § Paint) | Already #22's first slice; the Ghost Coat plus an actuated frame make the hidden door. Act 3, build | Core |
| Terraria | Logic gates and lamps, timers, sensors (player, NPC, liquid, day/night), pressure plate kinds | Wire a condition to an effect | partial | Levers, target, tripwire, daylight detector kept as triggers (`ledger/vanilla.csv`); #22 | town slice row; #22 | Core |
| Terraria | Ruler, mechanical ruler, grid guides | Measure a build in place | partial | Create's schematic and quill copies; Effortless Building (pinned, fit pending: "reach and block caps by config, gated by Construction", `pack/ROSTER.md`) | Fit Effortless Building (thin spot 4): its guides are the ruler | pack |
| Terraria | Paint brush, paint roller, paint scraper, paint sprayer; 31 paints | Recolour a placed block; one, a face, or as you place | covered | Exile Core paint: 16 colours, use one block, sneak-use a face of nine (roller), a pot in the off hand paints what you place (sprayer), soap scrapes (`docs/dyes.md` § Paint; `exile_core/paint`, #1555) | Correct the first wave's "skip" row | Core |
| Terraria | Illuminant coating, echo coating | Make a block glow; make it invisible | covered | Glow Coat (drawn full-bright, no light) and Ghost Coat (unseen without a wrench or goggles) (`paint/Paint.java`, `docs/dyes.md`) | none | - |
| Terraria | Dye Vat as the paint station | Mix paints at a station | partial | Paint is made in the crafting grid "until the dye vat (#1188)" (`docs/dyes.md`) | #1188 as planned; the Dyer sells paints (#1537) | Core |

### Tools: liquids, rope, platforms, hooks and light

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Empty bucket; water, lava, honey buckets | Carry and pour a liquid | covered | Meadow's wooden bucket Act 0 (water and milk, nothing hot), iron bucket Act 1, every kind measured (`exile_core/measure/BucketKinds.java`); sources finite (`ledger/vanilla.csv` water and lava buckets) | none | - |
| Terraria | Bottomless water, lava, honey and shimmer buckets | Pour forever | skip | Finite water and lava (`ledger/vanilla.csv`) | Rule 5: infinite fluids wait for Act 7 | - |
| Terraria | Super absorbant sponge, lava and honey absorbant sponges | Soak up a liquid without filling | partial | Sponge and wet sponge at Act 3 from ocean monuments (`ledger/vanilla.csv`); Create's hose pulley drains a body of liquid (`create:fluids`, `ladder.md` Store 1) | none: water by sponge, any liquid by pulley; no lava sponge needed | - |
| Terraria | Shimmer liquid | Transmute what you drop in it | skip | town slice row (teardown and alchemy own it) | - | - |
| Terraria | Rope, silk, vine and web rope; rope coils; chains | Climb up and down a hung line | covered | Supplementaries' rope is the one rope, Act 0 (`families/quark.md` act ladder, ruling R4); chains Act 1 (`ledger/vanilla.csv`); ParCool chain climbing (`pack/ROSTER.md`) | none | - |
| Terraria | Platforms (one per material) | A floor you stand on and drop through | covered | Scaffolding, Act 1, climbed and sneaked down (`ledger/vanilla.csv`); slabs; Macaw's bridges and stairs (`pack/ROSTER.md`) | none | - |
| Terraria | Grappling hook (single) | Hook terrain and pull yourself | covered | ParCool's grappling hook at Agility 60, reach by Agility (`player-power.md` grappling row; `cuts.md`) | Call 2 asks if it should come earlier | Core |
| Terraria | Multi-hooks (web slinger, slime, ivy whip, the six themed hooks, lunar) and gem hooks by gem | More hooks, more reach, faster pull | skip | Reach already grows with Agility | Rule 2: hook counts and speeds are numbers | - |
| Terraria | Static hook, anti-gravity hook | Hang at a chosen length; orbit a point | skip | ParCool climbing and wall-run (`families/gear.md` hook 10) | Rule 2 and lean: a hang mode is a tuning of the one hook | - |
| Terraria | Hook of Dissonance | Hook and teleport to the point | skip | No teleport (#29) | - | - |
| Terraria | Squirrel hook | Grapple trees | skip | Climbing covers trees | Lean | - |
| Terraria | Torches (plain, the biome and gem torches, bone, cursed, ichor, rainbow, ultrabright) and the Torch God's favour | Light a place; a place's own torch lights better | partial | Plain torch Act 0, soul torch Act 4; ambrosium torches are the only light that burns in the Aether, which puts other flames out (`ladder.md` Build 5; Aether Enhanced Extinguishing, `pack/ROSTER.md`) | Call 3: a lean "what burns where" rule, starting under water and in the Deep | Core |
| Terraria | Coral and cursed torches (burn under water) | Light under water | partial | Sea lanterns at Act 3, glowstone and shroomlight at Act 4 (`ledger/vanilla.csv`); The Deep asks you to bring light down (#1170) | Call 3 | Core |
| Terraria | Mining helmet, shine potion, light pets | Light with both hands free | partial | Toni's Immersive Lanterns ruled in (belt lantern, `docs/inspiration/2026-11-29-games-and-mods.md` line 168) and Sodium Dynamic Lights named as "the one dynamic light" (`DESIGN-CALLS.md` line 2272), but neither jar is in `pack/mods/` (only its `accessories` dependency); fed fairy is #1176 | Thin spot 2: restore the belt lantern or record its cut | pack |
| Terraria | Glowsticks, flares, the flare gun | Throw or shoot a light into the dark | partial | Torch arrows (`families/quark.md` line 218, gear's to confirm); Glow Coat marks without lighting | none: torch arrows are the road | - |
| Terraria | Candles, lanterns, lamps, chandeliers, candelabras (one per furniture set) | Light a room | covered | Candle Act 0, lantern Act 1 (`ledger/vanilla.csv`); Macaw's Lights and Lamps, Supplementaries sconces and candle holders, Fairy Lighting (`pack/ROSTER.md`, `families/quark.md`); a room needs light (`docs/houses.md`, `no_light`) | none | - |
| Terraria | Campfires (biome campfires), heart lantern, star in a bottle | A light that also buffs those near it | partial | Fires warm and answer the climate (`ladder.md` Survive 0); Farmer's Delight Comfort cut (`pack/ROSTER.md`) | none: the warmth is the verb; regen numbers are rule 2 | - |
| Terraria | Peace candle, water candle, battle candle | Lower or raise spawns nearby | covered | Hunt trophies ward a species, the ward torch every monster at Act 9 (`DESIGN-CALLS.md` § Magnum Torch); the Long Toll calls a night on purpose (#1171) | none | - |
| Terraria | Magic mirror, wormhole, teleporters, pylons | Travel | skip | town slice rows (#29; Via Romana roads) | - | - |

### Builder accessories and quality of life

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Toolbelt, extendo grip, Architect gizmo pack (reach) | Reach further | covered | Construction's passive: +2 blocks of reach (`docs/progression/passives.md` line 144) | none | - |
| Terraria | Brick layer, portable cement mixer, Treasure magnet's builder kin (place and wall speed) | Place faster | skip | Stat only | Rule 2 | - |
| Terraria | Presserator, paint sprayer (auto-actuate, auto-paint on place) | Place and finish in one action | covered | The off-hand paint pot paints what you place (`docs/dyes.md`); auto-actuating waits on #22's actuator | none | - |
| Terraria | Block swap | Place a block over another without breaking it first | gap | Not found among the kept mods; Effortless Building's replace mode is pinned but not fitted (`pack/ROSTER.md`) | Thin spot 4: fit Effortless Building with replace mode on, block cap by Construction | pack |
| Terraria | Smart cursor | Aim at the right block for the tool | skip | A 3D crosshair already aims at one block | - | - |
| Terraria | Auto-select, quick stack, restock | The right tool in hand; items go home | covered | Backpack tool swapper and restock, Act 1 (`families/storage.md` act ladder); Stack Refill; nearby storage reach (`DESIGN-CALLS.md` § storage 7) | none | - |
| Terraria | Encumbering stone, treasure magnet, void bag (auto-collect into a bag) | Choose what you pick up; pull items in | covered | Backpack pickup and filter (Act 1), magnet (Act 3), void upgrade (Act 4) (`families/storage.md`) | none | - |
| Terraria | Artisan Loaf (craft from further), crafting from nearby chests | Craft without carrying | covered | `player-power.md` row; workshop storage kind lends its items (`docs/workshops.md`) | none | - |

### Building blocks, walls and shapes

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Brick and block families (stone, ore, gem, biome, sand, cloud, slime, bone, glass, ~300 blocks) | Build in a material's look | covered | Act 0 hand bricks, timber and glass; Chipped benches, Stoneworks, Quark and Create palettes; each act's own palette (`ladder.md` Build 0 to 9; `families/decor.md` act ladder) | none | - |
| Terraria | Gemstone blocks and gem-spark blocks | Build in a gem's colour; a glowing block | covered | Amethyst and corundum blocks (Quark), sea lantern, glowstone, crystal lamps (`families/quark.md` act ladder) | none | - |
| Terraria | Living blocks (living wood, leaf, mahogany) and plant blocks | Build with growing material | covered | Every wood's full block set (Every Compat, #88), Quark hedges and leaf carpets (`families/quark.md`) | none | - |
| Terraria | Liquid-fall and cloud blocks (waterfall, lavafall, rain cloud, snow cloud) | A block that shows a falling liquid | skip | Real fluids fall in a 3D world | - | - |
| Terraria | Background walls | Fill a room's back | skip | town slice row | - | - |
| Terraria | Asphalt (the Blend-O-Matic) | A fast road | covered | Asphalt bound with heavy oil, Act 7 (`ladder.md` Build 7); Block Runner road speeds by job (`pack/ROSTER.md`) | none | - |
| Terraria | Team blocks, bouncy and sticky blocks, conveyor belts | Blocks with a physical trick | covered | Slime blocks, Create belts, Create: Framed blocks; D&D's full-block belt is a look (`families/decor.md` wave 3) | none | - |
| Terraria | Obsidian and hardened blocks | A wall that stands through blasts | covered | Obsidian facades and plates, Act 4 (`ladder.md` Build 4; `material-roles.md` obsidian) | none | - |
| Terraria | Lihzahrd bricks, dungeon bricks (hard to break) | A place you can't dig into early | covered | Foundry stone and the breaker line; Cinderite cuts it (`material-roles.md` line 103) | none | - |
| Terraria | Silt, slush, desert fossil (sift for loot) | Sift waste | skip | Washed gravel gives no nugget (`families/create-core.md` line 41) | Rule 5 | - |

### Furniture, doors, display and decor

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | ~40 furniture sets (wood, ebonwood, shadewood, pearlwood, mahogany, boreal, palm, living, dynasty, glass, bone, slime, honey, frozen, cactus, pumpkin, spooky, mushroom, flesh, lihzahrd, steampunk, crystal, meteorite, granite, marble, martian, sandstone, obsidian, the lunar sets...) | Furnish in a material's style | partial | Every wood gets every Handcrafted and Macaw's piece (Every Compat); Chipped wood looks for vanilla woods only, a recorded exception (`families/decor.md` consistency pass, Ian's card #1591); metal pieces from Create Deco and D&D | Call 1 on non-wood themed sets; no new blocks by default (8 GB heap) | decor |
| Terraria | Piece kinds per set: bed, chair, table, sofa, bench, work bench, bookcase, dresser, chest, door, platform, clock, lamp, lantern, candle, candelabra, chandelier, piano, sink, bathtub, toilet | A room's furniture | covered | Handcrafted (chairs, tables, desks, drawers, counters, cupboards, couches, benches, shelves), Macaw's (wardrobes, bookshelves, sink), Let's Do Furniture, lights (`families/decor.md` What changes; `pack/ROSTER.md`); categories score rooms (`docs/houses.md`) | none | - |
| Terraria | Housing rule: walls, light, a door, a table, a chair | A room counts as a home | covered | Room rule (`HomeScore.problems`: enclosed, size, light, door) and scored categories (`docs/houses.md`) | none | - |
| Terraria | Sink (counts as water for crafting) | A water source in the house | partial | Macaw's kitchen sink kept as furniture; workshops read `@water` only from real water or a filled water cauldron (`docs/workshops.md` § The rule) | Thin spot 6: tag the sinks as `@water` sources | Core |
| Terraria | Doors, trapdoors, tall gate | Close a doorway; a wide gate | covered | Vanilla, Macaw's doors and trapdoors, Create sliding doors, Double Doors, door animations (`pack/ROSTER.md`); Macaw's portcullis on the alarm bell (`DESIGN-CALLS.md` line 960) | none | - |
| Terraria | Item frame, weapon rack, mannequin, womannequin, hat rack, display doll | Show gear | covered | town slice row; armor stand and item frames (`ledger/vanilla.csv`); Mannequins on trial (#886); gear rack | none | - |
| Terraria | Paintings, banners, trophies, relics, music boxes, statues (decor and wired), kites, golf | Decorate; collect | covered | town slice rows; music boxes become biome music disks (#1181); statues stay decor (call 3 there, ruled) | none | - |
| Terraria | Tombstones (and the gilded kinds) | Mark a death; make ground haunted | covered | GraveStone holds your inventory and half your purse (`pack/ROSTER.md`); unburied dead and graves (town slice graveyard row) | none | - |
| Terraria | Fountains by biome | Show a biome's water | skip | Cosmetic, and water colour follows the real biome | Rule 2 | - |
| Terraria | Clocks, grandfather clocks | Tell the time | covered | Clock Act 2, Supplementaries clock block and hourglass Act 2 (`ledger/vanilla.csv`; `families/quark.md`) | none | - |
| Terraria | Sundial, moondial | Fast-forward to day or night once in a while | skip | Sleep is the one skip; the sun is local to each place on the globe (local sky, `docs/sky.md`), so a world-wide jump fights it in multiplayer | - | - |
| Terraria | Aquariums, terrariums, cages, jars | Keep a critter as decor | partial | town slice thin spot 6 (#1181, terrarium room) | none here | - |
| Terraria | Planter boxes, pots | Grow herbs in the house | covered | Flower pots, decorated pots (`ledger/vanilla.csv`); farming is its own family | none | - |
| Terraria | Festive decor (string lights, banners, holiday sets) | Dress for a feast | covered | Fairy Lighting, Macaw's Holidays, Banner Flags (`pack/ROSTER.md`) | none | - |
| Terraria | Signs, tombstone text, chalk marks | Leave a note in the world | covered | Signs; Chalk (Act 0, glows with glow ink); Supplementaries notice boards and blackboards (`pack/ROSTER.md`, `families/quark.md`) | none | - |

### Crafting stations

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | By hand; work bench | Make the first things | covered | The crafting stump (Act 0 grid), then the workbench (`docs/crafting-stations.md` joinery ladder) | none | - |
| Terraria | Furnace, glass kiln, hellforge, the two Hardmode forges (each also counts as the one below) | Smelt; a hotter furnace does more | covered | Kilns, built kiln and blast furnace climb by heat (`heat/Heat`) as multiblocks (`docs/crafting-stations.md` § Not in a ladder) | none | - |
| Terraria | Iron or lead anvil, mythril or orichalcum anvil | Forge metal gear; a better anvil does more | covered | Smithy ladder: stone anvil at a fire, steel anvil, quench trough, trip-hammer forge (#2132) | none | - |
| Terraria | Station inheritance (a higher station also counts as the lower) | Upgrade without losing the old recipes | covered | "A higher tier is the same station, upgraded in place", keeping what lay on it (`docs/crafting-stations.md` rule 3) | none | - |
| Terraria | Sawmill, heavy work bench, loom, living loom | Wood furniture; cloth | covered | Carpentry bench and masonry table (`ledger/vanilla.csv` station column); loom table and textile ladder (#2135) | none | - |
| Terraria | Placed bottle, alchemy table (saves ingredients), imbuing station | Brew; coat a weapon | covered | Alchemy bench and cauldron ladder (#2134); weapon oils (`exile_core/alchemy/OilVerbs.java`) | none | - |
| Terraria | Cooking pot, cauldron, keg, teapot, blend-o-matic, meat grinder | Cook, ferment, brew tea, grind | covered | Kitchen ladder and the Cook's Table room (#2129); Brewin' keg; HerbalBrews; Farm and Charm mincer (`pack/ROSTER.md`) | none | - |
| Terraria | Tinkerer's workshop | Fuse two accessories | covered | `exile_core:accessory_combo` on the stump (`docs/accessories.md` § Combinations) | none | - |
| Terraria | Dye vat | Make dyes and paints | partial | #1188 planned (`docs/dyes.md`) | #1188 | Core |
| Terraria | Themed furniture stations (bone welder, glass kiln, honey dispenser, ice machine, sky mill, solidifier, flesh cloning vat, steampunk boiler, lihzahrd furnace, decay chamber, living loom) | Make one material's furniture set | covered | Chipped's benches (carpenter, mason, loom, botanist, glassblower, tinkering, alchemy) turn a crafted piece into its looks (`families/decor.md` hooks 1 and 2) | none: looks, not stations, carry themes | - |
| Terraria | Heavy assembler, autohammer | Heavy work; press bars into a new alloy | covered | Engineering bench and the grand assembly table with a Create press (`docs/crafting-stations.md` joinery tiers 3 and 4); Create mixer alloys | none | - |
| Terraria | Crystal ball, bookcase (spell tomes) | Magical crafting | covered | Arcana bench to the observatory (#2130) | none | - |
| Terraria | Demon and crimson altars (summons; smashed in Hardmode for ore) | A world station you can't carry | covered | Boss summons on their rungs (bosses slice); world-placed crafting such as the struck lightning rod and the beacon's pyramid (`ledger/vanilla.csv`) | none | - |
| Terraria | Ancient manipulator | The final station | covered | The Starforge, Act 10 (`player-power.md` Zenith row) | none | - |
| Terraria | Liquids as stations (near water, lava, honey), campfires counting as stations | The place supplies an ingredient | covered | Workshop conditions `@water` and `@heat/<rung>`; heat as a kind (`docs/workshops.md` § The rule) | Thin spot 6 widens `@water` to sinks | Core |
| Terraria | Graveyard and Ecto Mist (a biome counts as a station) | Craft only in a place | covered | The observatory needs open sky and a moon phase (#2130); the Aether's and the Nether's palettes made where they are | none | - |
| Terraria | Several stations side by side counting at once (the crafting corner) | One spot does every recipe | skip | Ian's ruling: every artisan process has its own dedicated workroom from tier 2 (`docs/crafting-stations.md` rule 5) | By design, the opposite shape | - |

### Storage

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Chests (one per furniture set, ~40), trapped chests | Store items | covered | Chest, barrel, trapped chest; Quark's variant chests cut for one chest; Lootr per player (`ledger/vanilla.csv`; `families/quark.md`) | none | - |
| Terraria | Locked and biome chests, golden keys | Open with a key | skip | town slice row (vaults not kept, #1179) | - | - |
| Terraria | Piggy bank, money trough | A personal store you can open wherever one stands | covered | Ender chest: one personal store everywhere, Act 8 (`ladder.md` Store 8) | none: Act 8 is its rung | - |
| Terraria | Safe | A second personal store others can't touch | covered | The bound chest: thieves pass it by, Act 4 (`DESIGN-CALLS.md` lines 967 and 975, #1907); Supplementaries' safe cut | none | - |
| Terraria | Defender's forge, void vault | A third and fourth personal store | skip | Ender chest and backpacks | Rule 1 | - |
| Terraria | Storage mods (Magic Storage's heart and units) | One searchable store for the base | covered | Drawer wall controller Act 3, AE2 Act 7 (`ladder.md` Store 3 and 7) | none | - |
| Terraria | Dressers, bookcases, barrels as storage | Furniture that also stores | covered | Storage furniture category; drawers score as storage (`families/storage.md` Core data) | none | - |

### Ores, bars and gems

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Pre-Hardmode ores (copper, tin, iron, lead, silver, tungsten, gold, platinum) | Mine the next ore for the next gear | covered | Act 0 copper to Act 2 silver, gold and lead, each with its role (`ladder.md` § Materials by act; `material-roles.md`) | none | - |
| Terraria | Alternate ore pairs, one of each pair per world (copper or tin, ... adamantite or titanium) | Each world has a different metal | skip | Rule 11: every material has one role, so no metal can stand in for its twin; places differ instead (gems one per climate, `docs/gemstones.md` families) | - | - |
| Terraria | The evil ores (demonite, crimtane) and their bars | The world-evil's metal | covered | Shardglass, the Dissonance's crystal, Act 2 (`material-roles.md` line 78) | none | - |
| Terraria | Meteorite (falls after an evil heart breaks) | Race to a fallen star for its ore | covered | Starfall craters (#952; [README.md](README.md) build list 24); Starglass, Act 1 (`material-roles.md` line 70) | none | - |
| Terraria | Obsidian, hellstone (dug in lava; hellforge bars) | Ore from a hot place, worked hot | covered | Obsidian Act 4; Scorchsteel Act 4 and Cinderite Act 5, the Slag Regent's metal (`material-roles.md` lines 90 and 103) | none | - |
| Terraria | Hardmode ores appear when altars are smashed (three pairs) | The world changes and pays out | covered | The Seal breaks at Act 8; ore around the Second Starfall's meteors (README arc table) | none | - |
| Terraria | Chlorophyte (grows slowly through jungle mud) | Ore that grows if you farm the ground for it | partial | Grown stones from Act 7 (`docs/gemstones.md` § Grown stones, #1527); limpet ore shells a renewable ore at their act (`DESIGN-CALLS.md` line 224) | none: rule 5 holds growth to Act 7 | - |
| Terraria | Hallowed, spectre, shroomite bars (made from boss souls or crossed with another material) | A bar from a boss drop or a blend | covered | Alloys (bronze, steel, hepatizon, manyullyn); Resonant motes from the war engines (README arc table) | none | - |
| Terraria | Luminite and the four lunar fragments | The final metal; one fragment per pillar | covered | Nullium and the four Reach exotics, Act 10 (`material-roles.md` line 165) | none | - |
| Terraria | Gems by tier (amethyst to diamond, amber); gem staves and gem hooks by gem | A gem's rank sets a tool's rank | covered | 79 gems, each its own verb and home; gem staves (`docs/gemstones.md`, #1517) | none | - |
| Terraria | Gem caves, gem critters | Find a cave of one gem; a critter carrying it | partial | Designed: gem pockets with crystal nests (#1513), gem critters (#1514) (`docs/gemstones.md`) | Thin spot 5 | Wilderness, Core |
| Terraria | Large gems (carry to win a capture game) | Carry a prize that drops on death | skip | PvP mode only | - | - |
| Terraria | Ore detection (metal detector, spelunker glowsticks and potion) | See ore through rock | covered | Rockhounding by place, Heartstone at Rockhound 90 (`docs/gemstones.md` § Finds); survey tools (`player-power.md` info row) | none | - |
| Terraria | Bars by furnace, by hand-held crafting from ore | Smelt ore into bars | covered | Forge, smeltery, blast furnace; Create crush-wash-smelt (`families/materials.md`; `families/decor.md` cuts) | none | - |
| Terraria | Extractinator | Sift waste for ore | skip | Answered: washed gravel gives no nugget (`families/create-core.md` line 41) | Rule 5 | - |

## 2. Thin spots, ranked

| # | What | Act | Verb | Size | Owner | What done looks like |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | **Actuated frame and the signal wire's tools** (#22's first slice). Signal wire in the four `WireColour`s, laid and cut with the same wrench, seen through the same reveal; one actuated frame that a signal makes passable; with the Ghost Coat it is the hidden door | 3 | Make a block passable on a signal | L | Core | A lever on red signal wire opens a ghost-coated actuated wall that is solid when off; the wrench cuts the wire; goggles show it (#22) |
| 2 | **Hands-free light.** Toni's Immersive Lanterns and Sodium Dynamic Lights were ruled in, but neither jar is in `pack/mods/`, while the `accessories` dependency kept "for Immersive Lanterns" is | 0 | Light with both hands free | S | pack | Either the two jars are back and a belt lantern lights the cave you walk through, or the ROSTER and DESIGN-CALLS rows record the cut and `accessories` is checked for other dependants |
| 3 | **Correct the first wave's stale rows.** Paint (built, #1555) and hammer slopes (FramedBlocks, Chisels & Bits) are "skip" in `town-and-collecting.md`; its extractinator check is answered | - | (record) | S | audit lane | The two rows say covered with their files; the extractinator row cites create-core line 41 |
| 4 | **Block swap and the ruler.** Fit the pinned Effortless Building: replace mode (place over a block without breaking it), its guides, mirror and array, block cap and reach by Construction as Ultimine's by Mining | 0 | Swap and lay out blocks fast | S-M | pack, Core | A ledger row and config; at Construction 0 a three-block line, rising with level; replacing returns the old block to the inventory |
| 5 | **Gem pockets and gem critters** (Terraria's gem caves and gem critters) | 1 to 6 | Find a cave of one gem; catch the critter that grows it | M | Wilderness, Core | #1513 and #1514 land: a crystal-nest vug in a gem's home rock; a critter that drops or keeps its gem |
| 6 | **Sinks count as water.** Tag the kept sinks (Macaw's kitchen sink, Handcrafted's) as `@water` sources for workshop conditions, as Terraria's sink counts as water | 0 | Work water into a recipe indoors | S | Core | A workshop appliance beside a sink reads `@water`; one tag file, one line in `docs/workshops.md` |
| 7 | **What burns where** (call 3). A tag of lights that burn under water and in the Deep, and plain torches that drown there, beside the Aether's rule already in the pack | 3 to 5 | Bring the right light | S | Core | A torch placed under water goes out; a sea lantern or a Glow-free underwater light works; the Deep's light problem (#1170) names this road |
| 8 | **Dye vat as the paint station** | 1 | Mix paints at a station | S | Core | #1188: paints move off the grid onto the vat; the grid recipes go |
| 9 | **The signal wire's sensors** after the first slice: a timer, a day/night sensor, a player plate, one AND/OR gate, as #22 plans | 3 to 4 | Wire a condition to an effect | M | Core | Each source drives the actuated frame from thin spot 1 |

## 3. Calls for Ian (ruled 2026-12-04: [README.md](README.md) § Wave 2)

1. **Themed furniture beyond wood.** Terraria gives about twenty non-wood sets (bone, glass, slime, ice, flesh,
   crystal, the temple's) from their own stations. Options: (a) none new: a material's style comes from Chipped looks
   of existing pieces, Create Deco's metal pieces and every wood's sets, which costs no block states under the 8 GB
   heap; (b) one Exile Core furniture set per dimension material (Foundry stone, sculk, skyroot, end stone), whole
   for its piece kinds (rule 3), at a few hundred states each. **Recommend (a)**: the heap is hard, and Chipped looks
   already carry a theme.
2. **When the first grappling hook comes.** Terraria hands one out before the first boss; ours is ParCool's at
   Agility 60. Options: (a) keep 60: rope, climbing and the glider cover early vertical; (b) open the hook at Agility
   20 with short reach, growing with Agility as now. **Recommend (a)**: the early game already has three vertical
   roads, and the hook reads as a mid-game reward.
3. **What burns where (the Torch God's verb as a place rule).** The first wave skipped biome torches as a matrix of
   items. Options: (a) keep the skip; (b) a lean place rule, no new torches: plain flames drown under water and gutter
   in the Deep, and the lights that already exist (sea lanterns, glowstone, ambrosium in the Aether) are the answers,
   so bringing light down is part of #1170. **Recommend (b)**: it is one tag and one rule, and it gives the Deep its
   light problem.
