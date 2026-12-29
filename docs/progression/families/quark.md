# Family: quark (Quark with Zeta, Supplementaries, Amendments)

Audited 29 Nov 2026 against Quark 4.1-489, Zeta 1.1-41, Supplementaries 1.21.1-4.1.4 and Amendments 1.21-2.3.1.
Ledger: `ledger/quark.csv`, 414 rows; coverage 1052/1052 Quark, 392/392 Supplementaries, 52/52 Amendments ids.

## What was checked

- **Quark**, `quark-common.toml` module by module: all 11 automation, 34 building, 7 management, 15 tools, 42 tweaks,
  16 world, 7 mobs and 7 oddities modules, plus the sub-options that place ore, stone, spawners, trades or XP. Client
  and experimental modules are left as shipped (cosmetic or already off).
- **Supplementaries**, every `supplementaries-common.toml` feature; **Amendments**, every `amendments-common.toml` key.
- Every recipe of the cut items is gated by its own module or feature flag (`zeta:flag`, `supplementaries:flag`), so
  the configs remove them; the data pack only rewrites the three recipes that stay and change.
- All 789 + 234 + 2 loot tables: block drops are fine. The non-block tables carrying gear, diamonds, emeralds or cut
  items are rewritten (below). Supplementaries' inject tables for bombs, globes and the cut enchantments sit behind
  the same feature flags, so the configs drop them.
- Worldgen: Quark's stone blobs, stone clusters, corundum, permafrost and fairy rings; Supplementaries' galleons, road
  signs, urns, wild flax, barnacles and basalt ash.

## Act ladder

| Act | What arrives |
| --- | --- |
| 0 | Wood decor across every wood (posts, ladders, bookshelves, hedges, leaf carpets, hollow logs, vertical planks and slabs), stone variants (bricks, pillars, chiseled, polished, mud, sturdy stone, midori, shingles, thatch), Japanese palette, stools, crop crates, charcoal block, raw copper bricks, azalea and blossom woods; rope, flax, jars, pedestals, blackboards, way signs, flags, awnings, buntings, daub and timber frames, lamps, presents; crabs, shibas |
| 1 | Iron decor (plates, grate, iron gate, candle holders, goblet, wind vane), raw iron bricks, ancient wood, abacus, trowel, the depth meter, quiver, cage; soap (lye); the Glimmering Weald, stonelings, the Forgotten, monster boxes |
| 2 | Gold decor (Quark gold bars, gold doors, hourglass, clock block), raw gold bricks, lead doors; corundum (hook) |
| 3 | Lapis bricks, prismarine variants (vanilla's act for prismarine) |
| 4 | Nether stone and wood variants, soul sandstone, blaze lantern, crystal lamps (glowstone), soul lights; foxhounds, wraiths |
| 5 | Netherite doors |
| 8 | Myalite, duskbound, purpur and end stone variants, chorus blocks, ender lights, Spiral Spires |

## What changes

**Configs** (`pack/config/`, only changed keys, each with its reason):

- `quark-common.toml`: 64 keys. Off: chute, pipes, magnets, iron rod, dispensers placing blocks, pistons moving
  containers, feeding trough, variant chests, Quark rope, celebratory lamps, backpack, crate, matrix enchanting, ancient
  tomes, color runes, pathfinder maps, pickarang, seed pouch, totem of holding, toretoise, parrot eggs, simple harvest,
  utility recipes (and raw-ore-block smelting), automatic tool restock and recipe unlock, elytra and vanilla-gear tweaks,
  compass and map tweaks, more villagers and emerald following, pig litters, fairy rings, big stone clusters, Quark
  limestone. Stone and corundum generation set to nothing; no spawners in the Nether spikes; no XP from ancient fruit;
  no mason or fisherman trades; the q config button off.
- `supplementaries-common.toml`: 49 keys. Sacks, safes, cannon (and boats, balls, plunderers, galleons, naval raids), bombs,
  slingshot, globe, slice map, wrench, lunch basket, fodder, trapped presents, lumisene bottle, the three enchantments,
  every redstone block except the clock and wind vane, the lever sconce, Supplementaries' gold bars, road-sign worldgen,
  quills and adventurer maps, the red merchant, pistons pushing containers; pedestal end-crystal enchanting to 0.
- `amendments-common.toml`: cauldron potion mixing off; thrown fire charges and dragon charges off.

**Data pack** (`datapacks/exile-progression/data/{quark,supplementaries}/`):

- Recipes: `supplementaries:soap` (water, two lye `#c:dusts/potassium_hydroxide`, pork fat `#c:foods/raw_pork`, makes
  4); `supplementaries:blackboard` (cobbled deepslate for blackstone, so the chalk-on-slate surface is Act 0);
  `quark:building/crafting/paper_lantern` (a torch for glowstone dust, so the lantern is Act 0).
- Loot: `quark:entities/forgotten` (no hat), `quark:entities/stoneling` (no quill), `quark:misc/monster_box` (no
  diamonds, gear, horse armor, golden apples, raw gold or enchanted books), `quark:misc/stoneling_carry` (copper coins for
  emeralds; no diamonds, lapis, gold, golden apples or horse armor), `supplementaries:loot/urn_loot/{uncommon,rare,epic}`
  (copper coins for emeralds; no gear, diamonds, lapis, raw gold, bundles or bombs).

**Exile Core data**: `furniture/quark.json` (bookshelves, stools, lamps, frames, potted plants, tiny potato),
`furniture/amendments.json` (skull piles and candles, tool hook, hanging pots, ceiling banners), `furniture/supplementaries.json`
extended (flags, buntings, awnings, presents, lamps, sconces, candle holders, wind vane, fire pit, urn) and corrected
(clock and hourglass to Act 2 for gold; blackboard and statue to Act 0; `candelabra_silver` removed, not a
block in 4.1.4); `foods/quark.json` (crab legs, ancient fruit) and `foods/supplementaries.json` (candy, pancake, sugar cube).

## Cuts (full list in the ledger and cuts.md)

Variant chests, trapped and Lootr variants (vanilla chest / Lootr chest); Quark rope (Supplementaries rope); Quark stone
lamps (Supplementaries stone lamp); Quark limestone family (Create limestone); backpack and ravager hide (Sophisticated
Backpacks); crate (chest); magnets (Create pistons); matrix enchanter and ancient tomes (Apothic Enchanting); pipes and
chute (Create chute); feeding trough and fodder (hand feeding, Core livestock); iron rod (Create drill); pickarang,
flamerang, slingshot, bombs, cannon, forgotten hat, blast trim (Tinkers, TNT, Create Big Cannons); seed pouch, sack,
lunch basket (Sophisticated Backpacks); safe and key (chest); pathfinder quill, biome map, globe, slice map,
cartographer's quill, map tweaks (the Ledger map); wrench (Create wrench); dragon scales (Exile Tinkers wings); parrot
eggs; color runes (cosmetic, no job); toretoise (the ore table); red merchant and plunderer (Commons traders, Frontier
raiders); galleons; Supplementaries' redstone blocks (Create equivalents or wiring); lumisene bottle and Amendments'
potion mixing (alchemy); Simple Harvest (RightClickHarvest).

## Hooks (each ready to become an issue)

1. **Quark redstone blocks: cut or rebuild when wiring lands**
   - What: ender watcher, redstone randomizer, obsidian plate, iron and gold buttons, gravisand, weather sensor stay enabled.
   - Why: wiring replaces redstone, but it isn't built (#22).
   - Where: `pack/config/quark-common.toml [automation]`; ledger hook rows in `ledger/quark.csv`.
   - Done when: wiring lands and each is cut by config or rebuilt as a wiring part (the randomizer is a good model for a random gate).
2. **World generation: place Quark's stones, corundum and Create limestone**
   - What: jasper (arid ring), shale (cold ring, fits slate villages), permafrost (cold peaks), corundum (crystal caves, if
     anywhere) and `create:limestone` (Act 1 quicklime source).
   - Why: Quark's own generation is off, so these blocks exist but nothing places them; Create's striated layers (which held
     `create:limestone`) are off in exile-ores.
   - Where: `datapacks/exile-world` or `datapacks/exile-ores`, the act rings (#106).
   - Done when: each is placed (or explicitly cut) and the Exile Lens tour shows it.
   - Landed (#949): `datapacks/tools/gen_ores.py` STONES places limestone (overworld), jasper (badlands), shale
     (taiga) and permafrost (snowy), and corundum as small crystal pockets, one colour per climate (red badlands,
     orange savanna, yellow desert, green jungle, blue ocean, indigo forest, violet mountains, white snowy, black
     swamp; y 0-48). `check_datapacks.py` counts each block placed once. The Exile Lens tour is still to look.

(The first pass's third hook, bookshelf tags, is closed: materials put `quark:*_bookshelf` in `#c:bookshelves`, which
reaches `#minecraft:enchantment_power_provider` through Quark's own tag.)

## Wave 2

- Holes: `check_holes.py --family quark` is at zero. Disabled `quark:tweaks/crafting/utility/misc/dispenser_bow` (vanilla
  bow), `quark:oddities/crafting/tiny_potato_no_heart` (diamond or emerald; the heart recipe stays),
  `supplementaries:speaker_block` (emerald; block cut), both blast-trim recipes, and Quark's potato, carrot and beetroot
  crate recipes (compress and uncompress).
- Food: Quark's potato, carrot and beetroot crates are off by config (`[building.compressed_blocks]`); Farmer's Delight's
  are the ones. Quark keeps the apple, golden apple, golden carrot crates and the sacks FD lacks.
- Food's "keep FD's rope": declined per ruling R4. Supplementaries' rope stays the one rope; food merges FD's.
- Twilight: one iron ladder, Twilight's (iron bars and nuggets, Act 1). Quark's is off (`Enable Iron Ladder` false).
- Materials: lye from wood ash is now `supplementaries:lye_from_ash` (four `#c:dusts/ash` and water give two
  `chemlib:potassium_hydroxide_dust`, alchemy bench, Act 1). It is one-way and feeds the soap recipe.
- Gear: Tinkers' Throwing ability carries the pickarang; arrows and the quiver stay as ammo and carry, as I'd assumed.
- Generator: `tools/progression/generators/quark/` (`ledger.py`, `datapack.py`, `core.py`, and the id lists they read).

## Wave 3

Consolidation against `docs/progression/consolidate/quark.md` (65 lookalikes, 1 dead end, 1 chain at the start; 25
lookalikes left after the re-run, each explained below) and past it. Merges: 66 ids. Cuts: 2 groups (item shelf,
speedometer and its 9 model ids). Hides: 4 placed-item blocks. Folds: 0.

- **Tuff duplicates (vanilla request, 11 merges).** `quark:tuff_slab/stairs/wall`, `polished_tuff(_slab/_stairs)`,
  `tuff_bricks(_slab/_stairs/_wall)` and `chiseled_tuff_bricks` merge into vanilla's 1.21 ids. Quark ships no recipe
  for them. Its two vertical-slab stonecutting recipes now take `minecraft:polished_tuff`. The tuff vertical slabs stay.
- **Pillars and mud pieces (create-core request, 8 merges).** The andesite, calcite, diorite, granite, dripstone and tuff pillars merge
  into `create:*_pillar`, whose palette is the fuller family. The mud pillar and carved mud bricks merge into Chipped's.
  The Quark recipes are off (crafting and stonecutting). Vanilla asked to keep the tuff pillar, but only because vanilla
  has none; Create has one, so it merges like the rest. Jasper, shale, myalite, permafrost, iron and midori pillars stay
  (no other mod has them).
- **Vertical planks (11 merges).** The vanilla-wood ones merge into `chipped:vertical_<wood>_planks` (Chipped owns
  chisel variants). Recipe and revert are off. Ancient, azalea and blossom stay until Chipped covers those woods (#91).
- **Framed glass (create-core request, 34 merges).** The "Framed Glass" module is off. Plain glass and pane go to
  `create:framed_glass(_pane)`, and the 16 colours to `createframed:<colour>_stained_framed_glass(_pane)`. New worlds
  only, and no structure places them, so no conversion recipe is needed.
- **Spider head (gear request, 2 merges).** `[building.spider_head]` is off, both heads go to `tconstruct:spider_head`,
  and the furniture entry is gone.
- **Item shelf (cut).** `[building.item_shelf]` is off. Handcrafted owns furniture and its shelves hold items
  (replaced_by `handcrafted:oak_shelf`). Furniture entry removed.
- **Speedometer (cut, create-core review).** `supplementaries:speedometer*` goes, replaced by `create:speedometer`. It
  had no recipe in 4.1.4; hidden.
- **Placed stick, blaze rod, breeze rod, gunpowder:** hidden, kept. They are the placed forms of the vanilla items, not
  second items.
- **Gold bars:** kept. Tinkers merged into Quark's (gear), and Supplementaries' was already cut into it.
- **Stone tiles:** kept. Cataclysm merged into Supplementaries' (bosses).
- **Pedestal:** kept. Iron's merged into it (magic).
- **Prismarine variants:** Act 2 to Act 3, to match vanilla's prismarine.
- **Kept: different job.**
  - Quark bookshelves (13) against Macaw's: Quark's are the vanilla bookshelf in each wood (`#c:bookshelves`, enchanting
    power); Macaw's are a furniture cabinet. `chipped:oak_bookshelf` is decor's.
  - Quark bricks (andesite, calcite, diorite, granite, cobblestone, mossy cobblestone, dirt, netherrack, sandstone, red
    sandstone) and polished calcite against Chipped: Quark's are full families (slab, stairs, wall, vertical slab), so
    they win on logical completion. Request to decor below.
  - `create:rope` is the rope pulley's segment, not a rope item (R4 holds).
  - `supplementaries:ashen_basalt` is its own worldgen stone, not basalt.
  - Banner patterns and music discs: distinct content.
  - Quark stools against Macaw's stool chairs: Handcrafted has no stool, and Quark's are seats on any wood.
  - `quark:iron_plate` against `createdeco:iron_sheet_metal`: Quark's has rusty weathering and a full family.
- **Dead end and chain:** the glass item frame and its glowing form are both placed display pieces (end products, not
  intermediates). Kept.
- Checks: `build.py --check --coverage quark` 0 errors, coverage 1052/392/52 complete; `check_holes.py --family quark`
  zero; `check_datapacks.py` OK.

### Wave 3b (frameworks)

- Colour framework items 1 and 2 are done. Supplementaries' `[functional.soap] block_cleaning_enabled = false`: soap clears colour in the grid
  only. Amendments' `[misc] dye_blocks = false` is now written out (it was already the default).
- Item 3 is done: there are 80 `garnished:<colour>_dye_blowing` recipes, one for each of the 16 colours in each of five sets (awning, bunting, candle holder, flag,
  present). They are filed under `data/supplementaries/recipe/dye_blowing/<colour>/` and take any colour of the set. There are also five
  `create:splashing` recipes back to the base (the undyed awning, candle holder and present; white for buntings and flags). Each recipe is gated by the set's
  Supplementaries flag. The candle holder input is the base plus its 16 dyed holders; the soul, ender and cupric holders are left out.

### Wave 3 requests to other families

- **decor**: hide Chipped's single-block copies of Quark's brick families with the Quark id as replaced_by. These are
  `chipped:{andesite,calcite,diorite,granite,cobblestone,mossy_cobblestone,dirt,netherrack,sandstone,red_sandstone}_bricks`
  and `chipped:polished_calcite`, plus `chipped:polished_tuff` and `chipped:tuff_bricks` to vanilla (as vanilla asked).
  Keep `chipped:mud_pillar`, `chipped:carved_mud_bricks` and the 11 `chipped:vertical_*_planks`: Quark's merged into them.
- **food (Garnished)**: disable `garnished:dye_blowing/quark/*` (12 recipes). They make Quark framed glass, which is now
  merged into Create: Framed. If wanted, point them at `createframed:*_stained_framed_glass`.
- **gear**: Supplementaries' spider head is merged into `tconstruct:spider_head`. Spiders no longer drop a second head.
- **vanilla**: tuff done. The tuff pillar went to Create's, not kept (see above).
- **create-core**: pillars, framed glass and speedometer done as asked.

## Consistency pass (#1403, phase 2, 2026-12-01)

- **Two cut families had come back for some woods.** The wooden posts (#1360) and the leaf carpets were cut by a glob
  near the top of `ledger.py`, and each wood's own glob lower down (`crimson*`, `warped*`, `azalea_*`, `*_blossom_*`,
  `ancient_*`) won over it, so the ledger offered posts for five woods and leaf carpets for Quark's own leaves (18
  ids). The three cut rows now sit below the wood sets. Both modules were already off, so nothing changes in play;
  the ids are hidden from EMI at the next regeneration.
- **Coverage** is in the hedge and vertical planks rows: hedges, bookshelves, ladders, hollow logs and vertical slabs
  are whole for the 11 vanilla woods and Quark's three, and Every Compat copies them onto 42 to 50 modded woods
  (hedges onto 98 modded leaves). Vertical planks are Chipped's for vanilla woods and Quark's elsewhere.
- **For the twilight family:** Every Compat still makes Twilight's three hollow-log forms for 43 modded woods (129
  blocks, about 1,000 states) though Twilight's own are hidden for Quark's hollow log; blacklisting those entry sets
  would save the states and leave one hollow log per wood. Twilight's banisters stand beside Macaw's railings for
  every wood (rule 1).
  - What switches it off (#1591; read from Every Compat 2.11.62's `TwilightForestModule`, not applied, not booted):
    four entries in `pack/config/everycomp-hazardous.toml`, `[entryset]` `blacklist`:
    `"twilightforest:hollow_log_horizontal"`, `"twilightforest:hollow_log_vertical"`,
    `"twilightforest:hollow_log_climbable"` and the item's set, `"twilightforest:hollow_log"`. All four together: the
    item is built from the three blocks with no null check, and the climbable block from the vertical one.
  - Why `unload.py` does not write them itself: an entry set is out when every vanilla-wood original is cut or hidden
    for a replacement, and Twilight's own mangrove hollow logs are `merge` rows (into Quark's), which it does not
    count. Seven of the eight originals are out. It also reads blocks only, so the item's set is by hand either way.
- **Permafrost twice (#1591).** Quark's Permafrost is a stone (`#c:stones`, a brick set, a stone tool material);
  Immersive Weathering's Permafrost is a soil (`#minecraft:dirt`, with a grassy form). Same name, different thing: no
  merge. A rename is proposed to the coordinator; nothing was renamed.

## Requests to other families

- **materials**: (wave 2) lye from ash is done here (`supplementaries:lye_from_ash`); `create:limestone` in `#c:stones` and the
  bookshelf tags are done by materials. Open: corundum (Al2O3) as a gem row if wanted.
- **vanilla**: Quark bookshelves into `#minecraft:enchantment_power_provider`; the variant furnaces follow the vanilla
  furnace's gate; vanilla elytra and horse armor cut (Quark's elytra tweaks are off already).
- **food**: one rope: hide `farmersdelight:rope` in favour of `supplementaries:rope` (both are `#c:ropes`; tomato vines
  already climb Supplementaries' rope); crab legs and candy into the dish table; whether Quark's crop crates age like
  their crop (#84).
- **gear**: a throwing modifier carries the pickarang's idea; confirm torch arrows, rope arrows and the quiver stay as
  ammo and carry, outside the gear rule.
- **twilight**: one hollow log per vanilla wood (Quark's and Twilight's overlap).
- **bosses**: Mowzie's `thatch_block` is a second thatch beside Quark's.
- **alchemy**: crab shell and soul bead as ingredients; tipped bamboo spikes take vanilla potions.
- **nature**: dtquark places blossom and ancient trees and glow shrooms; the Glimmering Weald stays on.
- **storage**: a small Quark-style crate could be the Act 0 "wooden crate" (design call 2).
- **Pack manifest**: `pack/config/` is new; `packwiz refresh` must pick up the three config files.

## Better in-world surfaces for pack systems

- **Town requests** appear on the Legends notice board (#1365). Existing Supplementaries boards retain their furniture value.
- **Blackboard**. One chalk stick, three wooden slabs and three cobbled deepslate make two boards. Draw with the stick or selected box colour. Black erases. Use an empty hand for connected boards.
- **Pedestal, glass item frame, jar**: Commons' price displays (#26); the jar shows liquids, items and creatures in the world and in the carried tooltip. The old tinted jar has no item in 4.1.4.
  The shop-counter wall shelf is now Handcrafted's shelf (wave 3 cut Supplementaries' item shelf).
- **Way sign**: player-placed signposts pointing to a named place: the surface for Commons' road links (#29).
- **Hourglass, clock block, wind vane, depth meter**: time, wind and depth read in the world; the wind vane could show
  Core's climate wind.
- **Tool hook** (Amendments): tools on the wall, the workshop rack for stations' tools.
- **Lectern screen** (Amendments): the Ledger's lectern surface.
- **Abacus**: measuring for the factory planner and multiblock outlines.

## Design calls

1. **Quark's new stones without Quark's generation.** Options: (a) let Quark keep placing jasper, shale, permafrost and
   corundum as now; (b) switch it off and let world generation place them in the rings; (c) cut them. Recommend (b):
   world generation owns where stone goes and can put jasper in the arid ring and shale under cold villages. Default
   applied: (b), with hook rows; until world generation acts they are unobtainable in survival.
2. **Quark's crate as the Act 0 wooden crate.** Options: (a) cut it (Act 0 items in chests, the stockpile for blocks);
   (b) keep it with a small capacity (say 54 items) as the Act 0 crate and a later bigger one. Recommend (a) until the
   storage ladder's crate exists. Default applied: (a).
3. **Supplementaries' clock and wind vane** sit in its redstone section. Options: cut with the rest, or keep as decor.
   Default applied: keep as decor (they show time and wind; their redstone output is harmless until wiring).

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

- **One tiny potato, Botania's (rule 1).** Quark's is the same pet block, and Quark says so itself: its
  `TinyPotatoModule` names `botania` as anti-overlap (read from the 4.1-489 jar; the pack leaves anti-overlap on), so
  beside Botania the module is off and neither of its recipes loaded. The ledger had it as an Act 1 trophy all the
  same, and the stoneling's heart of diamond as its ingredient. `quark:tiny_potato` is now a `merge` row;
  `data/quark/recipe/oddities/crafting/tiny_potato_heart.json` makes Botania's from a potato and the heart (no Zeta
  flag, which is what kept it off), so the heart has its job; a placed Quark potato drops Botania's. Owed by Exile
  Core's furniture table: `furniture/quark.json`'s trophy entry should name `botania:tiny_potato`.
- **Supplementaries' gold trapdoor and Amendments' candle on a skull** are the pack's one of each: Goety's gold
  trapdoor and Hexalia's two candle skulls merge into them (goety.md, magic.md). Amendments' skull pile and Goety's
  are different things.
