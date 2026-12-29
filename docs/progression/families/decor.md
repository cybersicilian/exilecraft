# Decor family

Mods: Handcrafted, Macaw's Furniture, Macaw's Roofs, the ten newer Macaw's mods (#570, below), Stoneworks, Chipped, Chisels & Bits, FramedBlocks, Create: Copycats+, Every Compat, Create Deco,
Design n' Decor, Dreams & Desires, Create: Framed, Create: Interiors, Create: Wooden Sails, Bits 'n' Bobs.
Ledger: `docs/progression/ledger/decor.csv` (548 rows, every id of the 15 mods covered: 10,536 ids). Generator:
`tools/progression/generators/decor/gen_decor.py` (with its helpers `ix.py`, `ingr.py`) wrote the rows, data pack
files, furniture rows; it reads the content index. Treat it as a record; edit the outputs directly.

## What was checked

Every item and block of each jar (Chisels & Bits through its nested core jar), every recipe (for vanilla gear, emeralds,
another mod's material item, Dye Depot and Alex's Caves conditions, second recipes for an output), every loot table
(all are block drops; one wrong drop found), the one worldgen entry (Bits 'n' Bobs' flat world preset), the installed
configs, and Exile Core's furniture table against every kept furniture piece.

## Act ladder

| Act | What opens |
| --- | --- |
| 0 | Handcrafted furniture, trims, crockery, cushions; Chipped variants of wood, stone, wool, glass, terracotta, plants (carpenter's, mason, loom, botanist benches); FramedBlocks shapes (planks); Create Deco and D&D copper and andesite decor; cog cranks |
| 1 | Macaw's wardrobes, bookshelves, coffee and glass tables, sink; Create: Interiors chairs; Chipped glassblower and tinkering table (iron, redstone, lanterns); Chisels & Bits (iron chisel); iron, zinc, brass decor (Create Deco, D&D, Bits 'n' Bobs); Copycats+ working copycats (zinc); Create: Framed glass and cardboard; D&D gearboxes, multimeter, stirling engine, sanding sail; milkshakes |
| 2 | Chipped alchemy bench (amethyst, gold); gold decor and golden pots |
| 3 | Create Deco shipping containers and D&D containers (vault skins); D&D hydraulic press; lapis variants |
| 4 | Nether woods and stones in every set (crimson, warped, blackstone, basalt, quartz, glowstone, soul); obsidian; Create: Framed packages |
| 5 | Netherite, lodestone, ancient debris, prismarine, sponge, sea lantern variants; D&D gatling breaker |
| 6 | Diamond-block variants |
| 8 | End stone and purpur variants; D&D dragon-breathing sail |

## What changes

- **Data pack** (`datapacks/exile-progression/data/<ns>/`): 780 recipes removed, 98 rewritten, 2 loot tables fixed.
  - Macaw's: 452 recipes of the 452 pieces Handcrafted already makes (chairs, tables, desks, drawers, counters, kitchen
    cabinets, couches, chaises) removed; those ids hidden.
  - Chipped: the five benches rebuilt from pack materials (copper instead of an iron axe; amethyst and gold instead of
    a brewing stand and enchanting table); emerald blocks dropped from the alchemy bench; the hand-held bench tools
    and the cross-mod metal-block conversion removed. The bench recipe files are Chipped's own, under
    `data/minecraft/recipe/workbench/`.
  - FramedBlocks: the framing saw, powered saw and their 205 recipes, plus tank, hopper, axe and phantom paste removed.
  - Dreams & Desires: 62 recipes removed: all seething (crushed ore doubled into ingots, diamonds from coal, lapis
    from calcite, debris doubling), all freezing (each output has a vanilla recipe), the cobblestone, stone and basalt
    generators, the four sails that copy Create's own fan catalysts, the coal/diamond/lapis shards, the second
    recipes for the frogport, stock link and meters, handheld drill and saw, spud sentry, smart hopper.
  - Wave 2: the three D&D shard-to-whole recipes (coal, diamond, lapis) removed with the shards; all 11 Create Wooden
    Sails recipes removed (ruling R5).
  - Create Deco coins and coinstacks removed;
    Chisels & Bits' stone, gold, diamond and netherite chisels removed; the sealant remover no longer needs a sponge.
  - Rule 7 sweep: every kept recipe that named `create:zinc_ingot`, `brass_ingot`, a Create sheet or nugget now uses
    the `#c:` tag (83 files), and two Handcrafted trophies no longer eat a crossbow or an iron axe.
  - Loot: Macaw's light gray chaise and couch dropped the light blue one.
- **Configs** (`pack/config/`): `copycats-common.toml` (38 decorative copycat features off),
  `everycomp-entries.toml` (Every Compat stops generating the 42 hidden Macaw's pieces for modded woods; everything else
  stays on), `bits_n_bobs-common.toml` (chairs off).
- **What a room looks like** (2026-12-02): furniture rows use `plant`, `picture` and `banner` (hangings) for what they
  are, and `decor` for the remaining ornaments, so a room with a plant, a picture and a hanging scores each in full. All
  four count toward what a room's looks are judged by, not its quality (`docs/houses.md`, The Realtor). A new decorative row takes the category that
  fits it, not `decor` by default.
- **Exile Core furniture** (`exile/furniture/`): `mcwfurnitures.json` extended to all 200 kept Macaw's pieces
  (stripped variants, lower bookshelf drawer, kitchen sink; Nether wood at act 4); `handcrafted.json` Nether wood moved
  to act 4 and gold pots to act 2; both gain block-tag fallbacks so Every Compat's generated pieces score like their
  originals (ids still win). New: `chipped.json` (bookshelf, barrel, lantern and lamp variants score like their base),
  `framedblocks.json`, `createdeco.json` (lamps, shipping containers, placards), `dndecor.json` (lamps, frontlights,
  containers), `bits_n_bobs.json`, `chiselsandbits.json` (chiseled block, category
  `decoration`, value 0.5, capped per room with Chipped's `chipped:*` at 0.25; #921).

## Cuts (full list in the ledger and `cuts.md`)

| Cut | Replaced by |
| --- | --- |
| Copycats+ decorative shapes (38) | FramedBlocks' matching framed shape |
| Macaw's duplicate pieces (452, hidden) | Handcrafted chair, table, side table, desk, drawer, counter, cupboard, couch |
| Bits 'n' Bobs chairs, brass lamp | Interiors chairs; Create Deco brass lamps |
| Chipped saw, chisel, needles, multimeter, watering can, alchemy book | The placed Chipped bench |
| Chipped emerald-block variants | Amethyst-block variants (emeralds are gone) |
| FramedBlocks framing saws, tank, hopper, axe, phantom paste | Carpentry bench; Create tank; Create chute; Tinkers hatchet; copycat ghost block |
| Create Deco coins and coinstacks | Exile Commons coins |
| Chisels & Bits stone, gold, diamond, netherite chisels | The iron chisel |
| D&D freezing, seething, blasting, smoking, splashing, haunting sails; burner; shards; coal piece | Vanilla recipes; Create's crush-wash-smelt chain; Create's in-world fan catalysts; coal, diamond, lapis |
| D&D handheld drill and saw; spud sentry; smart hopper | Tinkers tools; Create Big Cannons; Create smart chute |
| Create Wooden Sails' 11 sails (ruling R5) | Create: Things and Misc's wooden sails |
| Create Deco industrial iron ingot, nugget, sheet (merged) | `#c:ingots/cast_iron` and its nugget and sheet (materials' Almost Unified rule) |
| Dye Depot colours (Design n' Decor, Create: Framed, the 80 `create:` ids it registers) and Alex's Caves radon lamps (hidden) | The 16 vanilla colours |

## Hooks (each can become an issue)

1. **Chipped benches as skill stations**
   What: the carpenter's and mason tables train Construction, the loom table Tailoring, the botanist bench Farming,
   the tinkering table Engineering, the alchemy bench Alchemy; the glassblower needs Hot heat. Why: #91's optional
   item; variants are crafting and should pay XP. Where: Core's station table (#20). Done when each bench is a
   station with a skill and making a variant pays that skill's XP.
2. **Chipped variants for our stones**
   What: Chipped variant data for Foundry stone, biome stones, Create's palette stones, D&D's breccia and Design n'
   Decor's gabbro and dolomite. Why: logical completion; Every Compat does woods only. Where: the stone family
   generator (#88, #91). Done when each stone has a Chipped set in a dev world.
3. **Every Compat sets in game**
   What: confirm redwood and every pack wood (Garnished nut and sepia included, food's request) get Chipped,
   Handcrafted, Macaw's, Create window, Farmer's Delight cabinet and Storage Drawers sets, and that the generated
   blocks carry Handcrafted's and Macaw's block tags. Why: logical completion; the furniture tag fallbacks depend on
   the tags. Where: a Mac dev run, `pack/config/everycomp-entries.toml`. Done when EMI shows the sets and
   `/exile scanroom` scores a twilight-oak chair.
4. **Every Compat drawers use the Resonium recipe**
   What: check whether Every Compat's generated Storage Drawers and trims copy storage's overridden oak recipe
   (Resonium, Act 3). Why: storage's request; otherwise modded-wood drawers skip the Act 3 gate. Where: storage's
   drawer recipes (#76, #88). Done when every wood's drawers need Resonium, by EC or by per-wood recipes.
5. **Wooden sails for modded woods**
   What: Things and Misc's sails (the one set, R5) exist only for vanilla woods and its own fruit woods; Every Compat
   has no module for them. Why: logical completion. Where: create-core with the logical-completion generator (#88,
   #90). Done when every pack wood has a sail.
6. **Chiseled decoration cap**
   What: the room scanner caps chiseled and bit blocks per room (plan: "Cosmetics and furniture", rule 4). Why: detail
   work counts but can't stand in for furniture. Where: Core's room scanner. **Done (#921):** furniture category
   `decoration` sums linearly up to a cap of 4 per room (`HomeScore.DECORATION_CAP`); Chipped variants count 0.25 each
   (`chipped:*`), chiseled blocks 0.5, and both read as wall, so a room's walls can be chiseled.

7. **Refuse hidden results**
   What: the 42 Macaw's oak and stripped-oak recipes for hidden pieces (chairs, tables, desks, drawers, counters,
   kitchen cabinets) stay live, because Every Compat copies them as templates for every other wood. So the oak pieces
   can still be crafted if a player knows the shape, though EMI hides them. Why: rule 1. Where: Core's crafting
   hook. It should refuse any result in `#c:hidden_from_recipe_viewers` unless a row allows it. Done when crafting
   `mcwfurnitures:oak_chair` gives nothing and Every Compat still boots without template errors. **Written (#615,
   uncompiled):** `StationAssignments.allows` refuses hidden results everywhere it is asked; exceptions go in
   `#exile_core:crafts_while_hidden`. Still to see in game.

## Macaw's pass (#570)

Ian asked for every Macaw's mod on 2026-11-29; Windows, Fences and Walls, Bridges, Doors, Stairs, Paths and Pavings,
Paintings, Trapdoors, Holidays and Lights and Lamps joined Furniture and Roofs (2,172 ids; Trapdoors' namespace is
`mcwtrpdoors`). Generator: `tools/progression/generators/decor/gen_macaws.py --index DIR`, re-runnable: it rewrites
the rows of these ten mods (notes start `#570`), `data/<ns>/recipe/` in the data pack, the `exile/furniture/mcwlights`
and `mcwholidays` tables, a marked block in Every Compat's configs, and merges their entries into `decor.json` and the
hidden tag (the local index is not the full content index, so it touches nothing else).

- **Acts come from inputs.** Each block unlocks at the latest act among its cheapest recipe's inputs, read from
  `exile/progression/*.json` and solved as a fixed point over the mods' own parts (window bases, door prints, small
  presents). So oak pieces are Act 0, acacia and bamboo 1 (their woods are), prismarine 3, crimson, warped, blackstone,
  quartz, glowstone and soul pieces 4, end stone 8. Blocks with no recipe (stripped windows, in-world toggles) take
  their material's act.
- **Stations by material.** Wood at the carpentry bench, stone at the masonry table (Construction), iron, copper,
  gold and metal at the forge (Smithing), curtains and cloth holiday pieces at the loom (Tailoring), glass, lamps and
  most seasonal decor at the workbench. Holidays is gated like the rest (most of it Act 0); nothing is seasonal-only.
- **Hidden (122 ids), one block per job by English name.** Chipped's beach, glass and paper doors and barred and
  classic trapdoors; Create's wood window panes (Macaw's "Pane Window"); Quark's leaf hedges; Supplementaries' seven
  presents; Chipped's hanging cobweb, red and orange oak leaves and carved faces (Macaw's carved and lit pumpkins);
  Create Confectionery's candy cane; the vanilla lantern for Macaw's Wall Lantern (Amendments hangs any lantern);
  the redstone-lamp slab (the lamp is cut); every pale oak piece (no pale oak in 1.21.1). Kept although the names
  match: Framed Torch (FramedBlocks' is a camo torch) and Andesite Pane Window (Create Deco's is andesite alloy).
- **Recipes.** 88 hidden results switched off; oak and stripped-oak templates stay live where Every Compat copies them
  (as for Macaw's Furniture, hook H7). 45 rewritten: Macaw's lamps and ceiling lights take glowstone for the cut
  redstone lamp, the witch cauldron takes `exile_core:cauldron`, and recipes that used a hidden piece take what
  replaces it (couple presents take Supplementaries' presents, candy cane blocks Create Confectionery's candy cane,
  so they open at Act 3).
- **Every Compat.** `everycomp-entries.toml` and `everycomp-hazardous.toml` switch off the hidden entries
  (`beach_door`, `glass_door`, `paper_door`, `barred_trapdoor`, `classic_trapdoor`, `pane_window`, leaves-type
  `hedge`) so modded woods do not get them either.
- **Furniture.** Lights score as lamps (value 2, chandeliers 3; not chains or light slabs), Holidays pieces as decor
  (value 1; not leaves, candy cane building blocks or snowy plants). The rest are building blocks, as Roofs are.
- **Paintings** registers painting variants only (no blocks or items): one mechanic row; they come with vanilla's
  painting (carpentry bench, Act 0).
- **Overlaps Ian ruled on (#594, 2026-11-29; `DESIGN-CALLS.md` decor 4 to 6):** Stoneworks' pavers are the paving,
  so Macaw's pavings of the stones Stoneworks paves are hidden for its pavers (`PAVING` in `gen_macaws.py`); pavings
  of other stones and every path form stay as looks. Macaw's wins the other three: Supplementaries' candle holders
  and rope chandeliers, FramedBlocks' framed one-way window, and the Light Bulb addon's street lamp and ceiling light
  are hidden for Macaw's pieces. Those are hand rows in `quark.csv`, `decor.csv` and `create-power.csv`; their
  recipes are in the folded rule files.
- **Recipe removals** go straight into `exile_core/exile/recipe_rules/progression/<namespace>.json` (#606): the
  script deletes its namespaces' rule files and data-pack folders before it reads the world, then writes both again.
  Run it on a full index (`tools/progression/index_pack.sh`): a partial one misses vanilla, so the looks groups built
  on vanilla doors, fences and stairs drop out and their removals with them. Then run `gen_looks.py` on the same
  index.
- **Name twins kept** (`TWINS_KEPT`): the framed torch, the andesite pane window, the oak swamp door and trapdoor (a
  swamp pattern, not Blooming Nature's swamp oak), and Holidays' witch hat and mistletoe (placed blocks; Simple Hats'
  are worn).

## Looks pass (#615)

Ian, 2026-11-29: "make sure they have the logical consistency I want as a design principle, and remove things that
they are making redundant or put behind Chipped". The rule is one job, one recipe. When several mods make the same job
in the same material (an oak door, an oak chair, a white curtain, andesite paving), one piece is crafted. That piece is
the base: vanilla's first, then the mod with the fullest family. The rest are its looks, converted 1:1 from it at any
Chipped bench, and their own crafting recipes are off. A piece with the same job and the same look as one the pack
already offers is a duplicate and is hidden. Redundancy is judged by job, not by look, so no look is lost.

- **Table, not code.** The groups are data in `tools/progression/generators/decor/looks.json`: `{w}` runs over the 11
  vanilla woods, `{c}` over the 16 colours and `{s}` over the stones. Each group names a bench, its base candidates (the
  first one offered wins) and member patterns. `looks.py` resolves the table against the ids, so every generator reads
  the same answer.
- **Generators.** `gen_looks.py --index DIR` is re-runnable: it removes what it wrote last time (`looks.out.json`)
  and writes again. It writes:
  - the Chipped tags. Chipped's own door and trapdoor groups are rewritten as Chipped's offered members plus ours; new
    groups go to `chipped:exile/<key>`, all of them in one bench recipe, `data/chipped/recipe/exile/looks.json`;
  - for the mods no other generator owns, the recipe switch-offs and ledger rows (notes start `#looks`). These mods are
    Let's Do Furniture, Candlelight, Hearth & Timber, Kaleidoscope Cookery, Dusty Decorations, Beachparty and Alpine
    Whispers;
  - furniture rows: a look scores as its base, in `exile/furniture/looks.json`;
  - the Block Runner speed tags.

  `gen_macaws.py` reads `looks.py` itself and turns its own members into looks.
- **Result.** 260 groups (238 new, 22 Chipped's own) hold 1,100 looks; 21 duplicates are hidden. Macaw's coloured
  lamps lose their glowstone rewrite (#570): their recipe is off, as for every look.
  - Wood groups: doors and trapdoors (Macaw's onto vanilla); fences, gates and stairs (Macaw's onto vanilla); railings
    (H&T onto Macaw's); windows and shutters (Macaw's variants, H&T and Let's Do onto Macaw's); and chair, table, bench,
    desk, drawer, counter, shelf, cupboard and wardrobe. Candlelight, Kaleidoscope Cookery and Let's Do Furniture go
    onto Handcrafted, and the wardrobe onto Macaw's. Stools are chairs.
  - Colour groups: curtains (Let's Do onto Macaw's), lamps (Macaw's coloured lamp and Let's Do's onto Macaw's
    torch-lit paper lamp, so lamps stay Act 0; Macaw's needed glowstone only because the redstone lamp is cut), Let's
    Do's fabric patterns onto the white curtain and lamp, and awnings (Dusty Decorations onto Supplementaries). A
    group's base is its cheapest piece, so no look opens later than its job does.
  - Stone groups: paving, its slab and stairs (Macaw's patterns onto the flagstone, for the stones Stoneworks does not
    pave; Ian ruled Stoneworks' pavers the paving, #594), and paths (onto Macaw's flagstone path).
- **Duplicates.** Thatch is Quark's: every Hearth & Timber stage (drying, aged, waxed) and Beachparty's thatch are
  hidden. Rope is Supplementaries', the jar boat is Supplementaries', and fairy lights are Dusty Decorations'.
- **Block Runner.** Speed goes by job, never by look, and every look of a group has its base's speed. Paths are quick
  (x1.35), and pavings, pavers and their slabs and stairs are slightly quick (x1.15), on top of the mod's own dirt path
  and stone bricks (`data/blockrunner/tags/block/`).
- **Left open (#615).** Every Compat's modded-wood copies and the Let's Do woods' furniture keep their recipes and sit in
  no group: their ids exist only once Every Compat runs, so they need an id dump from a dev run. Oak looks keep their
  recipes for Every Compat to copy, but hook 7 now refuses them at every station. The in-game bench check is also still
  to do.

## Roofing and stone pass (#320)

Macaw's Roofs and Stoneworks joined on 2026-11-29 (Ian approved the bundle; the Diagonal Fences, Walls and Windows came
in the same wave). Generator: `tools/progression/generators/decor/gen_roofing_stone.py --index DIR`, which rewrites its
own ledger rows (notes start `#320`), recipe switch-offs, Chipped groups and the stone family's members, then
`tools/progression/build.py`. Both mods are fully covered (607 and 572 ids).

- **Roofs.** Every Macaw's roof shape (roof, steep, lower, upper, top, attic) for the vanilla woods (carpentry bench,
  Act 0; crimson and warped Act 4), 15 stones and bricks (masonry table, by the stone's act), terracotta, concrete and
  sod; striped awnings from carpets; rain gutters from iron nuggets (Act 1); the roofing hammer (Act 1). Every Compat's
  Macaw's Roofs module registers 252 roofs (14 shapes for each of 18 modded woods, redwood included), so our woods are
  covered without new art. Thatch roofs take `#c:thatch` (a new tag holding Quark's thatch) instead of a hay bale: one
  thatch. Quark's thatch module is on (its default).
- **Stoneworks.** Cobbled, bricks, cracked and mossy bricks, tiles, pillars, shingles, pavers and plates, with stairs,
  slabs and walls, for 17 stones, all stonecut from the raw stone (acts: overworld stones 0, prismarine 3, Nether 4,
  End 8). The rule, as in wave 3, is one block per job, judged by English name:
  - a block already in the pack stays and Stoneworks' copy is hidden, its recipes off (71 ids): Quark's andesite,
    calcite, diorite, granite, netherrack, sandstone and red sandstone brick sets and polished calcite; Create's six
    pillars; Bits 'n' Bobs' andesite, calcite, diorite, granite and tuff tiles; Supplementaries' stone and blackstone
    tiles; vanilla prismarine bricks; Iron's nether brick pillar; Chipped's stone and blackstone pillars (D&D's merged
    into them);
  - Chipped's bench copy of a Stoneworks block is hidden (36 ids: cobbled stones, cracked bricks, some pillars and
    polished stones) and leaves its group; no block drops were redirected, because a hidden Chipped copy can only come
    from the bench;
  - every kept Stoneworks full block joins its stone's Chipped group (18 groups, four of them new overrides:
    dark prismarine, nether bricks, purpur and quartz).
- **Families.** The stone family gains a shingles member and the wood family a roof member. All eight stone variants
  are filled; what is left is Create's cut form for basalt and blackstone (Create makes none). Redwood's roof is left
  unlisted until the Every Compat id is confirmed in game (expected `everycomp:mcr/exile_wilderness/redwood_roof`).
- **Shelter (#168).** `CampWeather.openSky` adds vanilla's rain rule (no motion-blocking block overhead) to the sky
  check, so a campfire, drying rack, salt pan or bow drill under any roof, thatch or shingles is covered. The pit kiln
  already used `isRainingAt`, which has that rule.

## Consistency pass (#1403, phase 2, 2026-12-01)

Ian, 1 Dec: "Consistency and cohesion is a mandatory requirement": a piece family (one mod's chair, one mod's roof) is
whole for every material it covers, or the family goes. The 8 GB heap is hard, so nothing here adds a block state: no
Every Compat entry came back and no set was widened. Not booted.

- **Inventory.** 3,568 piece families across the decor, quark and weathering mods (a family is one id pattern over
  woods, stones, metals or colours). 3,230 are whole, 212 are gone for every material, 56 are whole across the pack (a
  member is another mod's same-named block: Stoneworks' andesite bricks are Quark's), 54 lack only what the pack does
  not have (pale oak, Dye Depot's colours). The last 16 were read by hand: 15 are Quark's limestone, cut as a material
  for Create's, and one is the classic trapdoor (Chipped's for ten woods, Macaw's for oak). Before the pass 39 were
  partial. What each mod covers is in its catch-all row's notes ("Coverage (#1403)").
- **Macaw's pavings are whole again.** The 138 paving blocks, slabs and stairs hidden for the eight stones Stoneworks
  paves (#594) are looks again, so a stone no longer has a flagstone path but no flagstone. Stoneworks' paver is still
  the one crafted paving (Ian's ruling): the full blocks join that stone's own Chipped group (`chipped:andesite`), where
  the paver already sits, and the slabs and stairs are groups on `stoneworks:<stone>_paver_slab` and `_stairs`. Their
  recipes stay off. Dark prismarine's 19 patterns, which were each crafted, are looks of its flagstone like every other
  stone's, and its pavings and paths have the road speeds. Cobblestone's and mossy cobblestone's six pavings stayed
  crafted in this pass ("neither has a flagstone or a paver to be a look of"); they are looks since #1591 (below).
- **Rows a later glob had undone.** Later rows win, so a glob placed after a specific row silently reverses it:
  Create Deco's industrial iron coin and coin stack were live again (the only coins left), and Create: Framed's rose
  quartz window and pane were hidden by the Dye Depot colour "rose". Both are moved below the glob. Quark had the same
  fault (its notes).
- **Chipped's bench reads one recipe per input.** `WorkbenchMenu.updateResults` asks `RecipeManager.getRecipeFor` for
  the first matching `chipped:workbench` recipe, and only tags inside that one recipe add up (read from the 4.0.2 jar).
  A base that sits in a Chipped-own group and in our looks recipe therefore shows one group or the other. Dusty
  Decorations' 17 cushions were looks of wool that way, so they may never have been offered: they now sit in Chipped's
  own wool groups (`chipped:<colour>_wool`, appended), and the 16 `exile/<colour>_cushion` groups are gone. Rule for new
  groups: if the base is in a Chipped group, add the looks to that group; otherwise a `chipped:exile/` group.
- **Duplicates merged (rule 1).**
  - Dusty Decorations' snowy cobblestone and snowy stone bricks (8 with slabs, stairs and walls) merge into Immersive
    Weathering's, which form in snowstorms and break back into the block and a snowball. Dusty's recipes now make
    IW's, one block and one snowball each (they made eight a snowball), and placed ones drop IW's.
  - Terramity's stone tiles, slab and stairs merge into Supplementaries', where Stoneworks' went in #320.
  - Stoneworks' cracked end stone bricks, cracked prismarine bricks and prismarine brick wall are hidden for Immersive
    Weathering's (#320's rule: the block already in the pack stays). IW's cracked bricks take their places in
    Chipped's end stone and prismarine groups, Chipped's own hidden copies point at them, and the mossy prismarine
    brick wall now grows on IW's wall.
  - Chipped's smooth stone bricks are hidden for Dusty's, which have the slab, stairs and wall; Dusty's block joins
    Chipped's smooth stone group and cracks into Chipped's cracked look.
  - Dusty's cod and salmon barrels were the bases of their display groups because "no crate holds" the fish, but
    Crabber's Delight's cod and salmon barrels are that crate (nine of the catch packed). They are the bases now, and
    Dusty's barrels are looks beside the wicker baskets, as its produce barrels are of the crop crates.
  - Dusty's life preserver merges into Crabber's Delight's (the same wool and rope; Crabber's can also be worn).
- **Answered by Ian, 1 Dec, by card (#1591).** Two families that only block states or his word could make whole;
  neither is open any more.
  1. **Chipped's wood looks stay for the 11 vanilla woods only**, a recorded exception to whole-or-cut. Every
     Compat's copies for modded woods have been off since #1047 and stay off: whole would cost 9,175 blocks, about
     229,000 states (the 30 Nov census before and after), roughly 90 to 115 MB of heap, and gone would cut Chipped's
     wood variants (planks, doors, trapdoors and the rest) for every wood. Beach, glass and paper doors and barred
     and classic trapdoors are part of this: Chipped's for vanilla woods, nobody's for modded ones
     (`mechanic:chipped_modded_woods`, `mechanic:everycomp_wood_sets`). The 54 modded woods get no Chipped looks.
  2. **Bits 'n' Bobs' two iron casings stay cut.** Its encased flanged cogwheels and piston poles are live in
     andesite and brass casing only (the 6 iron ids are cut rows, wave 3).
- **Open.**
  - Looks groups cover vanilla woods only: Every Compat's copies of Macaw's pieces for 54 modded woods keep their own
    recipes and sit in no group (#615's open item), so an oak Macaw's door is made at a bench and a redwood one in the
    grid. No states; about 17 groups for each of 54 woods and Every Compat's generated recipes to switch off.
  - `generators/decor/looks.json` and `gen_macaws.py`'s `PAVING` are records now and say the old thing (no dark
    prismarine in `stones`, the cushion groups, pavings hidden, cobblestone's pavings crafted).
  - The in-game bench check of #615 is still to do, now with a known thing to look for.

## Loose ends of the consistency pass (#1591, 2026-12-01)

Not booted. What the bench does was read from Chipped 4.0.2's classes and NeoForge 21.1.267's sources.

- **How the bench picks what to show.** `WorkbenchMenu.updateResults` calls
  `RecipeManager.getRecipeFor(chipped:workbench, the stack)`, which is `byType(type).stream().filter(matches)
  .findFirst()`: the first recipe with any ingredient holding the stack. `ChippedRecipe.getResults` then joins the
  items of every ingredient of that one recipe that holds the stack. So groups in one recipe add up for a shared
  item (Chipped does this itself: bricks sit in `bricks` and `borderless_bricks`), and groups in two recipes never
  do. The menu knows nothing about which bench was opened (`WorkbenchBlock` passes only its name), so every bench
  shows every recipe: Chipped's seven, the pack's `chipped:exile/looks`, the stove and kettle looks and Exile
  Frontier's two stone groups.
- **Recipe order cannot be set.** `byType` keeps the order in which `RecipeManager.apply` walks the `HashMap` of
  recipe files (`SimpleJsonResourceReloadListener.prepare`), so "first" follows the hash of the recipe ids and the
  number of recipe files in the pack; a mod update can flip it. The only sound layout is one recipe per input.
- **No input sits in two recipes today.** A check in the lane's scratch folder (`bench_overlaps.py`: every jar's
  tags and recipes, our mods' data, the data packs with `replace`, rule removals) finds 12 bench recipes and 0 items
  that are an input of two. Run on the data pack as it stood before the consistency pass it finds 16: each wool,
  in `chipped:<colour>_wool` and in `exile/<colour>_cushion`, which is the fault that pass fixed. Every Compat's
  Chipped modules are off (`everycomp-hazardous.toml`, `[module] blacklist = ["chipped"]`), so no bench recipe is
  made at run time. The layout stays as it is: Chipped's own recipes, plus the pack's for bases Chipped has no group
  for. Rule for new groups, as before: a base in a Chipped group takes its looks into that group; run the check.
- **Cobblestone's pavings are looks.** Macaw's makes ten paving patterns for a stone: four floors (flagstone,
  running bond, crystal floor, windmill weave) and six pavings (basket weave, clover, diamond, dumble, honeycomb,
  square). Eleven stones have all ten under one name. The stone family's are split by what they are cut from:
  the four floors from stone bricks ("Stone Flagstone") and the six pavings from cobblestone ("Cobblestone Basket
  Weave Paving"), and mossy stone bricks and mossy cobblestone split the same way (deepslate's are cut from two
  blocks as well, deepslate and deepslate tiles, but keep one name). So the six cobblestone pavings join
  `chipped:stone`, where Stoneworks' stone pavers and the four stone floors sit, and the six mossy ones join
  `chipped:exile/mossy_stone_paving` on Macaw's mossy stone flagstone. Every stone's paving group now offers all ten
  patterns, the twelve stonecutting recipes are off (`recipe_rules/loose_looks.json`), and the twelve have the
  paving speed (`blockrunner:slightly_quick_blocks`), which they lacked. Not put to Ian. The other default: looks of
  cobblestone itself in `chipped:cobblestone` and `chipped:mossy_cobblestone` (made from the material they are named
  for, but stone and mossy stone keep four patterns each, and a paving with no paver behind it).
- **Two Permafrosts are two things.** Immersive Weathering's is a soil (`#minecraft:dirt`, dug with a shovel, with
  a grassy form, Grassy Permafrost; its own feature places it); Quark's is a stone (`#c:stones`, bricks, slabs,
  stairs and walls, a stone tool material), placed in snowy biomes by exile-ores. No merge. One of them wants another name; nothing was renamed here (the
  pack's renames live in Exile Core's `resourcepacks/one_name`).
- **The merged life preserver no longer scores.** `exile/furniture/dustydecorations.json` scored
  `dustydecorations:life_preserver`; the row is Crabber's Delight's now, the pack's one life preserver.

## Wave 3

Consolidation (WAVE3.md). The rule is about jobs, not looks. Totals: 45 hides, 62 merges, 15 cuts and 1 fold. In
the data pack, 70 recipes are switched off and 12 are retargeted to the survivor. 61 block drops now give the
survivor, and 42 Chipped bench tags were rewritten so that hidden copies leave their groups. `consolidate.py` now
lists 17 lines, down from 147. Each remaining line is judged below.

**Boot fix (Every Compat, 43 errors).** Every Compat uses Macaw's oak and stripped-oak recipes as templates for
every other wood, and our data pack had switched them off.
- Those 42 recipes are whole again.
- The hidden Macaw's pieces are switched off for every wood twice: in `everycomp-entries.toml`, and in the new
  `pack/config/everycomp-hazardous.toml` (`entryset.blacklist`). The second copy covers a server whose entries file
  was generated before ours.
- What is left over: the oak pieces can be crafted blind (hook 7).
- The Twilight template (`twilightforest:stonecutting/birch_log/hollow_birch_log`) is twilight's file.
- Every Compat makes no Twilight-style chests for other woods: its Twilight module covers only drying racks, hollow
  logs and banisters.

Merged, hidden or cut (survivor in brackets):
- **Chipped exact copies, hidden (45):**
  - 13 of vanilla blocks: polished andesite, basalt, blackstone, deepslate, diorite, granite and tuff; crying
    obsidian; end stone, mud, prismarine and tuff bricks; muddy mangrove roots.
  - 12 of Create's palette blocks: six pillars and six small bricks.
  - 11 of Quark's brick families: ten bricks and polished calcite.
  - 3 of Cataclysm's: obsidian bricks, polished obsidian and polished end stone.
  - 5 of D&D's small bricks (D&D has their slabs, stairs and walls).
  - Chipped's mud pieces and vertical planks stay: they are the survivors that Quark merged into.
- **Catwalks and sheet metal (12):** D&D's andesite, brass, copper, iron, zinc and industrial catwalks and sheet
  metal merge into Create Deco's. D&D's gold, netherite and dyed versions stay (no twin). The light-bulb addon's
  catwalks are create-power's (already merged into Create Deco's).
- **Pillars (5):** D&D's basalt, blackstone, netherrack, packed mud and stone pillars merge into Chipped's, where
  Cataclysm's went. The andesite, calcite, diorite, granite, tuff and deepslate pillars all end at `create:*_pillar`,
  as Quark's do.
- **Create Deco (10):**
  - Andesite, brass and copper bars go to Create's. The overlays, zinc and industrial iron bars stay.
  - Andesite and brass doors go to Create's sliding doors. The locked doors now take Create's door.
  - The industrial iron window and pane go to Create's.
  - Netherite nugget goes to Tinkers'. Its ingot and nugget recipes are off.
  - Zinc sheet goes to ChemLib's plate (the `c:plates/zinc` survivor).
  - Iron ladder goes to Twilight's.
  - The andesite sheet stays: it is the survivor that Create Encased's merged into.
- **Create: Framed windows (8):** brass, copper, zinc and andesite alloy windows and panes merge into Create Deco's
  full metal-window set. Cardboard, rose quartz and framed glass stay.
- **Cushions (16):** Interiors' cushions merge into Handcrafted's. Interiors' chairs stay, because they are Create
  seats.
- **Bits 'n' Bobs:**
  - Industrial and weathered iron encased cogwheel, large cogwheel and shaft (6) merge into Create Encased's. Their
    flanged and piston-pole versions (6) are cut, with the config encasing flags off.
  - The 4 deepslate tile pieces merge into vanilla's. The tiles flag covers every stone, so those recipes are off by
    data.
  - The throttle lever merges into Simulated's: it only sets a redstone level.
  - The chain pulley and its magnet are cut for Create's rope pulley (config `chainPulley = false`).
- **Dreams & Desires:**
  - Cut: cog crank and large cog crank (to G&N Kinetics'), fluid hatch (to Dragons Plus'), multimeter (to Create's
    goggles), omni gearbox (to Create's gearbox), omni speed controller (to Create's speed controller).
  - Folded: the golden whisk is now part of the golden mixer recipe, with the same inputs.
- **Copycats+:** `copycats:copycat_base` is hidden for `create:copycat_base`.

Kept, different job:
- **Macaw's bookshelves against Quark's (10 lines):** Macaw's are furniture (room-scanner shelves). Quark's are
  enchanting-power bookshelves per wood. `chipped:oak_bookshelf` is a chisel variant of the vanilla bookshelf.
- **`dndecor:belt`:** a full-block belt for building, placed from four of Create's belt connectors. It does not move
  items.
- **Industrial lamp:** the light-bulb addon's runs on electricity. D&D's is a redstone lamp in its metal lamp set.
- **Magnifying glass:** Chisels & Bits' reads a chiseled block's bits. Things and Misc's is create-core's.
- **Chisels & Bits wrench:** rotates and mirrors bit patterns, which Create's wrench can't do. It stays.
- **`dndecor:text_plate` (deadend):** a placeable label plate. Being placed is its use.

## Wave 3b

This is the colour framework (frameworks.md, request decor 1). Every 16-colour set in decor's mods now gets bulk
dyeing and bulk washing on Create's encased fan:
- **Fan dyeing:** one Garnished `dye_blowing` recipe per colour, through a Dragons Plus dye fluid source. The input is
  any colour of the set, or its base.
- **Fan washing:** one `create:splashing` recipe per set, back to its base. The base is the undyed block where one
  exists (Create's cogwheel, flywheel, display board and placard; D&D's container, industrial cogwheels, fan, dark
  metal, girder, deepslate tiles and stone metal; D&D's asphalt; the Bits 'n' Bobs nixies). Otherwise the base is the
  white variant.

That makes 26 sets, 415 dye-blowing recipes and 26 splashing recipes, under `data/<ns>/recipe/dye_blowing/<colour>/`
and `splashing/undye/`. Interiors' cushions are left out because they merged into Handcrafted's. Create Deco has 15
placard colours. Chipped needs none, and FramedBlocks is unchanged (camo is look-copying, not colouring).

Unverified:
- Create: Framed's `*_package` has no recipe of its own, so it washes to white. If its undyed form is Create's
  logistics package, which holds items, it should stay out of splashing.
- The recipes put the item list inline as the ingredient instead of a tag. Check one in EMI.

## Wave 2

- Requests done: Every Compat's Create window module stays on (create-core); Create Wooden Sails cut for Things and
  Misc's (create-core, R5); Garnished nut and sepia sets come from Every Compat's defaults (food: hook 3 checks them);
  Every Compat drawers and the Resonium recipe (storage: hook 4); industrial iron rows are now merges (materials).
- Declined: create-core wrote "Copycats+ now owns every copycat"; ruling R6 settles it the other way (FramedBlocks for
  shapes, Create's step and panel hidden), so Copycats+ stays limited to its working copycats.
- Holes: `check_holes.py --family decor` is at zero.

## Requests to other families

- **Wave 3:**
  - **quark:** merge `quark:polished_tuff` and `quark:tuff_bricks` into vanilla's, if not done.
  - **twilight:** the Every Compat template `twilightforest:stonecutting/birch_log/hollow_birch_log` is switched off
    in your files. Leave it whole, or cut your Every Compat hollow-log entries by config.
  - **create-power:** confirm that the light-bulb addon's `industrial_lamp` is electric. If it is only a redstone
    lamp, merge it into `dndecor:industrial_lamp`.
  - **create-core:**
    - `bits_n_bobs:deepslate_tile_slab_recycling` is a Bits 'n' Bobs file in the `create` namespace that uses a
      merged slab. Switch it off if you like.
    - Things and Misc's magnifying glass is yours to judge.
    - Steel doors, Create Mixed Casing and Create Encased's pipes and gearboxes are yours (done).
- **create-core:** hide `create:copycat_step` and `create:copycat_panel` (FramedBlocks' panel and slab edge do it);
  test whether Create's wrench rotates framed blocks (then `framedblocks:framed_wrench` can go); Copycats+ and many
  decor recipes use the stonecutter, so whoever owns it decides whether the masonry table absorbs it.
- **materials:** (done in wave 1: sheet and nugget tags, industrial iron into cast iron.) Hydraulic
  compacting consumes 500 mB lava per batch of asurine, crimsite, ochrum, veridium or tuff. Calcite takes a bone
  block and diorite under heat. Keep the press for these distinct transformations.
- **food:** food-table rows and nutrients for D&D's five milkshakes (kept at Act 1, Create mixer).
- **create-power:** D&D's stirling engine is kept as an Act 1 small engine burning from the fuel table; cut it if it
  overlaps your power ladder.
- **vanilla:** FramedBlocks' and Chipped's redstone pieces (torches, lever, target, redstone block and lamp variants)
  follow your redstone ruling; framed chest and secret storage follow the chest ruling (with storage).
- **storage:** Create Deco shipping containers and Design n' Decor containers are item-vault skins, placed at Act 3.
- **gear:** cut here and needing nothing from you: FramedBlocks' axe, D&D's handheld drill and saw. A drill-style
  Tinkers modifier could carry the drill idea if you want it.

## Design calls

1. **One way to copy a block's look.** FramedBlocks, Copycats+ and Create's own copycat step and panel all do it
   (Create: Framed does not: it is coloured framed glass and cardboard). Options: (a) FramedBlocks for every
   decorative shape, made at the carpentry bench from planks (the design's "carpentry bench: frames"), and Copycats+
   kept only for what FramedBlocks can't do: copycat cogwheels, shaft and fluid pipes that still work as Create parts,
   and the walk-through ghost block; (b) Copycats+ only (Create's zinc look, Act 1), FramedBlocks cut, losing its
   slopes, corners and prisms; (c) Copycats+ first, FramedBlocks only for missing shapes (two items for one job in
   many shapes). Recommend and applied: (a).
2. **Dreams & Desires' superheated "seething" fan.** It turns crushed ore into 1.25 to 1.75 ingots: a second ore chain.
   Options: cut it (applied: one chain, Create's crush-wash-smelt then Oritech's later steps), or make it the Act 4
   Blazing tier of that one chain with the same yields as washing. Recommend cut.
3. **Interiors chairs beside Handcrafted chairs.** Kept because they are Create seats that ride contraptions and
   trains. Option: hide them and leave Create's plain seats for contraptions. Applied: keep.
4. **Create Deco's hinged metal doors against Create's sliding doors (wave 3).** Both do a door's job. Applied: the
   andesite and brass doors merge into Create's (Create owns the job, and its doors work on contraptions and
   trains). Zinc and industrial iron doors stay (no twin). Option: keep all of Create Deco's doors as a look.
5. **Macaw's oak templates stay live (wave 3).** Every Compat needs them, so the hidden oak pieces stay craftable
   blind until hook 7 lands. Option: un-hide Macaw's oak pieces only (one wood), which is worse for rule 1.
- Integration (wave 3b): createframed's package washing recipe is removed until it is checked in game whether a package holds items, because washing one could lose its contents. Remove it from the generator too.

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

- **Survivors of the Magic pillar's merges (the rows are goety.csv's and magic.csv's):** Stoneworks' nine cut end
  stones are the pack's (Goety's merged in, and Goety's End recipes take them), as is Chipped's cobbled dirt.
  Chipped's red moss block, DecoCraft's crystal ball and Dusty Decorations' plushie share a name with a different
  Goety block; nothing changed for them.
