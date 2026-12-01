# Design calls: mod wave 1201-d (Create: Molten Metals, 1 Dec 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Ian's words: "I'd like this to be
made compatible with all metals; tinkers; etc." Every call below is a default by the content rules, and each can be
reversed by the line that names it. In-world checks: [#1493](https://github.com/cybersicilian/exilecraft/issues/1493).
Metals left out: [#1494](https://github.com/cybersicilian/exilecraft/issues/1494) (done: see "Every metal melts" below),
and the next wave, [#1519](https://github.com/cybersicilian/exilecraft/issues/1519).

**Decided (Ian, 2026-12-01, #1494):** fluid alloying is allowed, in the smeltery and in Create's mixer, with every
alloy gated by its act; every kept metal gets a molten form (the forged metals, and aluminium, tungsten and osmium's
Tinkers fluids unhidden); osmium gets ingots.

## Create: Molten Metals (materials family, Acts 1 to 9)

The original (AstralOrdana, LGPL) stops at Forge and Fabric 1.20.1. Its NeoForge 1.21.1 port is on Modrinth as
`create-molten-metals-neoforged` (sniffth, 1.0.1, mod id `molten_metals`, needs Create 6.0.10, which the pack runs), so
it is added as a jar, not ported by us. Generator:
`tools/progression/generators/_waves/fit_wave_1201_molten.py --index DIR --mods DIR --jar MOLTEN_JAR` (the recipes,
the recipe rules, 129 ledger rows in `materials.csv`, the matrix entry, the filled mold's model and overlay). Code:
`mods/exile-tinkers/src/main/java/com/cybersicilian/exile_tinkers/molten/` (one item and one component).

Its verb is **the smeltery's job on a belt**: a mixer melts metal in a heated basin, a spout pours it into an ingot
mold, and a fan's splashing quenches it into the ingot. The Tinkers smeltery melts in a multiblock and casts on a
table under a faucet; this is the same melt and cast through Create's machines, so a Create factory can melt scrap
nuggets and blocks and pour them back to ingots without a smeltery. That is a road (README rule 13), not a duplicate:
a different lens with its own machines. Create: Metallurgy was cut for being a third melting, alloying and casting
system with its own fluids (DESIGN-CALLS call 1); this one brings no fluids and no alloying of its own (calls 1 and 4).

1. **One molten fluid per metal: Tinkers'.** The port registers fourteen fluids of its own at 144 mB an ingot, beside
   Tinkers' at 90. Every recipe the port ships is removed (`exile_core/exile/recipe_rules/molten_metals.json`:
   mixing, filling, splashing, emptying, crushing, slag and the ceramic molds), and its fluids, buckets and fluid
   blocks are cut: nothing makes them. The generator's melt makes the fluid Tinkers' own melting makes, at Tinkers'
   units (90 mB an ingot, 10 a nugget, 810 a block), so a smeltery and a basin agree to the mB. Where Tinkers has no
   fluid the melt makes the one the pack already uses: Big Cannons' molten cast iron (Tinkers' pig iron is merged
   into cast iron) and nethersteel, and Oritech's molten adamant, energite and duratium. The pour reads
   `#c:molten_<metal>`, so Big Cannons' molten steel and bronze, already merged into those tags, pour too.
2. **Every metal, from the pack's own lists.** The generator takes every `#c:molten_<metal>` tag and Tinkers
   ingot-cast metal that has a `#c:ingots/<metal>` tag and a molten fluid the ledgers keep: 42 metals today (table
   below). It reads the ledgers and tags, not a list of its own, so a fluid unhidden or added later gets its recipes
   on the next run (#1494 added twelve that way).
3. **Heat by act.** The mixer melts on Heated (the coal burner, Act 1) below Act 4 and on Superheated (Blazing, Act 4)
   from Act 4. This is the heat ladder Big Cannons' basin melt already follows (steel and nethersteel superheated), so
   the foundry lid and the mixer, two machines on the same melt, ask the same heat.
4. **Metal, not ore; alloys by act.** The basin melts ingots, nuggets and blocks. Raw ore stays the crusher's and
   the smeltery's (ore doubling is theirs), so the port's raw-ore melts and their slag go. The port's own fluid
   alloying goes with its 144 mB fluids. In its place (Ian, 2026-12-01: fluid alloying allowed, gated by act) every
   Tinkers alloy the pack keeps is also a Create mixer recipe on Tinkers' fluids at Tinkers' ratios
   (`alloying/<alloy>`), at the heat that keeps it from opening before its act: see "Alloys by act" below.
5. **One mold, iron, Act 1.** The port's iron ingot mold stays (Engineering 5 at the workbench; its recipe reads
   `#c:ingots/iron` and `#c:plates/iron`, rule 7). Its ceramic mold, which cracks one pour in five, is the same mold
   with a worse number (rule 2): cut, with the unfired one. The mold casts ingots only, so Tinkers' gold casts
   (Act 2) keep every part shape; a lasting ingot mold at Act 1 doesn't undercut them.
6. **One filled mold for every metal.** The port ships a filled mold per metal for its own fourteen fluids, so its
   pour could never cover the pack's metals (consistency: a family is whole for every material or cut). Exile Tinkers
   adds one item, `exile_tinkers:filled_ingot_mold`, with the fluid it holds in a component
   (`exile_tinkers:mold_fluid`). Create 6 recipes can set components on a result and match them on an ingredient, so
   the generator writes four recipes per metal: melt (`melting/<metal>_from_<form>`), pour (`pouring/<metal>`: the
   spout fills the mold with 90 mB), quench (`quenching/<metal>`: splashing gives the canonical ingot and the mold
   back) and drain (`draining/<metal>`: an item drain pours it out again). The item is named for its fluid ("Molten
   Cobalt Ingot Mold") and its molten face is tinted by `minecraft:dyed_color`, set by the pour to the average colour
   of the metal's still fluid texture (Oritech's from its fork's tints). The port's 28 filled molds are cut.
7. **Canonical ingots.** Splashing gives Almost Unified's item for `#c:ingots/<metal>` (its priority overrides, then its
   mod order). The port's own bronze, electrum, lead, silver, steel and tin ingots merge into theirs; `molten_metals`
   is in no priority list, so they are never picked.
8. **Rules checked.** Coins can't be melted: no coin is in any `#c:ingots`, `#c:nuggets` or `#c:storage_blocks` tag the
   melt reads. Nothing here touches gear (rule 6). Mystical Agradditions' molten fluids stay cut: they have no
   `#c:molten_*` tag and no ingot cast. Slag stays cut pack-wide.
9. **Kept as the port ships it:** the empty mold placed as a block (the port's `MoldBlock`, decoration only), and the
   port's lang. Its two creative tabs list the cut items until the regeneration hides them (#1493).

## Metal coverage

Melt: the mixer recipe, by the forms the pack has tags for. Pour: spout into the ingot mold, splash to quench, drain to
undo; the same for every row. Act is the fluid's act in the ledger.

| Metal | Act | Melt | Fluid (made by the melt) | Quenched into |
| --- | --- | --- | --- | --- |
| Bellbronze | 1 | heated mixer: ingot | `exile_tinkers:molten_bellbronze` | `exile_frontier:bellbronze_ingot` |
| Brass | 1 | heated mixer: ingot, nugget, block | `tconstruct:molten_brass` | `create:brass_ingot` |
| Cast iron | 1 | heated mixer: ingot, nugget, block | `createbigcannons:molten_cast_iron` | `tfmg:cast_iron_ingot` |
| Copper | 1 | heated mixer: ingot, nugget, block | `tconstruct:molten_copper` | `minecraft:copper_ingot` |
| Iron | 1 | heated mixer: ingot, nugget, block | `tconstruct:molten_iron` | `minecraft:iron_ingot` |
| Slimesteel | 1 | heated mixer: ingot, nugget, block | `tconstruct:molten_slimesteel` | `tconstruct:slimesteel_ingot` |
| Tin | 1 | heated mixer: ingot, nugget, block | `tconstruct:molten_tin` | `chemlib:tin_ingot` |
| Zinc | 1 | heated mixer: ingot, nugget, block | `tconstruct:molten_zinc` | `create:zinc_ingot` |
| Electrum | 2 | heated mixer: ingot, nugget, block | `tconstruct:molten_electrum` | `createaddition:electrum_ingot` |
| Gold | 2 | heated mixer: ingot, nugget, block | `tconstruct:molten_gold` | `minecraft:gold_ingot` |
| Lead | 2 | heated mixer: ingot, nugget, block | `tconstruct:molten_lead` | `chemlib:lead_ingot` |
| Rose gold | 2 | heated mixer: ingot, nugget, block | `tconstruct:molten_rose_gold` | `tconstruct:rose_gold_ingot` |
| Silver | 2 | heated mixer: ingot, nugget, block | `tconstruct:molten_silver` | `chemlib:silver_ingot` |
| Amethyst bronze | 3 | heated mixer: ingot, nugget, block | `tconstruct:molten_amethyst_bronze` | `tconstruct:amethyst_bronze_ingot` |
| Bronze | 3 | heated mixer: ingot, nugget, block | `tconstruct:molten_bronze` | `alloyed:bronze_ingot` |
| Froststeel | 4 | superheated mixer: ingot, nugget, block | `exile_tinkers:molten_froststeel` | `undergarden:froststeel_ingot` |
| Manasteel | 4 | superheated mixer: ingot, nugget, block | `exile_tinkers:molten_manasteel` | `botania:manasteel_ingot` |
| Scorchsteel | 4 | superheated mixer: ingot | `exile_tinkers:molten_scorchsteel` | `exile_frontier:scorchsteel_ingot` |
| Steel | 4 | superheated mixer: ingot, nugget, block | `tconstruct:molten_steel` | `alloyed:steel_ingot` |
| Steeleaf | 4 | superheated mixer: ingot, block | `tconstruct:molten_steeleaf` | `twilightforest:steeleaf_ingot` |
| Cinderite | 5 | superheated mixer: ingot | `exile_tinkers:molten_cinderite` | `exile_frontier:cinderite_ingot` |
| Cinderslime | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_cinderslime` | `tconstruct:cinderslime_ingot` |
| Cobalt | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_cobalt` | `tconstruct:cobalt_ingot` |
| Forgotten metal | 5 | superheated mixer: ingot, nugget, block | `exile_tinkers:molten_forgotten_metal` | `undergarden:forgotten_ingot` |
| Hepatizon | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_hepatizon` | `tconstruct:hepatizon_ingot` |
| Knightmetal | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_knightmetal` | `twilightforest:knightmetal_ingot` |
| Manyullyn | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_manyullyn` | `tconstruct:manyullyn_ingot` |
| Netherite | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_netherite` | `minecraft:netherite_ingot` |
| Nethersteel | 5 | superheated mixer: ingot, nugget, block | `createbigcannons:molten_nethersteel` | `createbigcannons:nethersteel_ingot` |
| Queen's slime | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_queens_slime` | `tconstruct:queens_slime_ingot` |
| Elementium | 6 | superheated mixer: ingot, nugget, block | `exile_tinkers:molten_elementium` | `botania:elementium_ingot` |
| Terrasteel | 6 | superheated mixer: ingot, nugget, block | `exile_tinkers:molten_terrasteel` | `botania:terrasteel_ingot` |
| Adamant | 7 | superheated mixer: ingot, block | `oritech:still_molten_adamant` | `oritech:adamant_ingot` |
| Energite | 7 | superheated mixer: ingot, block | `oritech:still_molten_energite` | `oritech:energite_ingot` |
| Nickel | 7 | superheated mixer: ingot, nugget, block | `tconstruct:molten_nickel` | `chemlib:nickel_ingot` |
| Duratium | 8 | superheated mixer: ingot, block | `oritech:still_molten_duratium` | `oritech:duratium_ingot` |
| Enderite | 8 | superheated mixer: ingot | `exile_tinkers:molten_enderite` | `exile_wilderness:enderite_ingot` |
| Osmium | 8 | superheated mixer: ingot, nugget, block | `tconstruct:molten_osmium` | `chemlib:osmium_ingot` |
| Platinum | 8 | superheated mixer: ingot, nugget, block | `tconstruct:molten_platinum` | `chemlib:platinum_ingot` |
| Uranium | 8 | superheated mixer: ingot, nugget, block | `tconstruct:molten_uranium` | `chemlib:uranium_ingot` |
| Aluminium | 9 | superheated mixer: ingot, nugget, block | `tconstruct:molten_aluminum` | `chemlib:aluminum_ingot` |
| Tungsten | 9 | superheated mixer: ingot, nugget, block | `tconstruct:molten_tungsten` | `chemlib:tungsten_ingot` |

**Not covered** (no molten fluid the pack keeps): invar and biosteel (merged into steel); bendalloy, cadmium, chromium,
constantan, duralumin, enderium, lumium, nicrosil, pewter, refined glowstone, refined obsidian and signalum (Tinkers
compat fluids for metals the pack doesn't make); knightslime (cut) and dawnstone (not in the pack); plastic (not a
metal). Kept metals with an ingot and no molten fluid yet (cloggrum, ironwood, fiery, wrought iron, pyrium, gaia,
lithium, titanium, prometheum and others) are the next wave, #1519. The generator's report
(`fit_wave_1201_molten.json`) lists each with its reason.

## Every metal melts (#1494, Ian, 2026-12-01)

1. **Aluminium, tungsten and osmium: unhidden.** The gear ledger hid their Tinkers fluids as "a metal the pack doesn't
   have", which was stale: material-roles gives aluminium (airframes and hulls) and tungsten (drill carbide) Act 9
   roles and ChemLib's ingots are kept at Act 9. Their fluids are kept at their metals' acts (aluminium and tungsten
   9, osmium 8). That doesn't touch material-roles' "no Tinkers row" for aluminium: a fluid that casts ingots, nuggets
   and blocks is not a part material.
2. **Osmium gets ingots, at Act 8.** ChemLib's osmium ingot, nugget and block are kept (Almost Unified already
   unifies `#c:*/osmium` by its ChemLib priority) and their nugget, ingot and block conversions come back. Its source
   is platinum's: washing crushed raw platinum gives a 1 in 4 osmium nugget beside the nine platinum nuggets
   (`create/recipe/splashing/crushed_raw_platinum.json`, and the same on Create Propulsion's crushed platinum), as
   osmiridium rides with sperrylite. It is in the materials generator's element list (Act 8). Its one verb is open:
   #1507.
3. **A Tinkers molten fluid for every forged metal.** Exile Tinkers registers one per row of
   `mods/exile-tinkers/src/main/resources/exile_tinkers/molten_metals.json` (`molten/MoltenMetals.java`: one loop over
   the table, through Mantle's fluid register as Tinkers registers its own: still and flowing fluid, burning fluid
   block, bucket, `#c:molten_<metal>`). `mods/exile-tinkers/tools/gen_molten.py` writes the rest from the same
   table: the fluid texture (Tinkers' grey molten texture tinted, no new art), blockstate, bucket model, fluid tags,
   lang, and Tinkers' smeltery melting (ingot 90 mB, nugget 10, block 810, Tinkers' time formula) and casting
   (ingot and nugget on the table with gold or sand casts, block in the basin), each on a filled tag. Nine metals:

   | Metal | Act | Smeltery heat | Source of the ingot |
   | --- | --- | --- | --- |
   | Bellbronze | 1 | 700 | The Tolling Ring |
   | Froststeel | 4 | 950 | Undergarden ore |
   | Manasteel | 4 | 850 | Botania's mana pool |
   | Scorchsteel | 4 | 950 | The Foundry Keeper |
   | Cinderite | 5 | 1050 | The Slag Regent's ember on cobalt |
   | Forgotten metal | 5 | 950 | The Forgotten Guardian |
   | Elementium | 6 | 900 | Botania's apparatus |
   | Terrasteel | 6 | 1000 | Botania's apparatus |
   | Enderite | 8 | 1250 | Outer-End ore |

   Adamant already had Oritech's fluid. Each keeps its own verb (rule: every material has its own role): melting
   recycles ingots, nuggets and blocks and nothing more. **No part casting**: these metals' tool parts stay the
   anvil's (forging), so no `tconstruct:material_fluid` recipes. **No alloy**: none of them is made by alloying (each
   comes from a boss, an ore or a mana recipe), so a fluid alloy would skip its gate.
4. **Rules checked.** Coins can't be melted: no coin is in the `#c:ingots`, `#c:nuggets` or `#c:storage_blocks` tags
   these recipes read. No new art (tinted Tinkers texture). Fluids above 1000 (cinderite, terrasteel at the edge,
   enderite) need the foundry's blazing fuel, which arrives with their acts.

## Alloys by act

Ian (2026-12-01): fluid alloying is allowed, in both the smeltery and Create's mixer, but no alloy may open before its
act. Two machines, two gates:

- **Tinkers' smeltery** alloys only with the Keeper's Crucible in its shell (#930), the Foundry Keeper's drop at
  Act 4, so no smeltery alloy opens before Act 4. Every kept Tinkers alloy is at or after Act 4 that way, except
  cinderslime (Act 5, whose inputs all arrive at Act 4: open in #1519).
- **Create's mixer** (`molten_metals:alloying/<alloy>`, generated): heated (the coal burner, Act 1) only when the alloy
  is below Act 4 and its inputs already come at its act; otherwise superheated (Blazing, Act 4); if its inputs and
  superheat still come before its act, no Create recipe. Tinkers' ratios, Tinkers' fluids.

| Alloy | Act | Inputs (mB) | Makes (mB) | Smeltery (crucible) | Create mixer | Opens |
| --- | --- | --- | --- | --- | --- | --- |
| Brass | 1 | copper 90, zinc 90 | 180 | Act 4 | heated | 1 |
| Slimesteel | 1 | iron 90, sky slime 250, seared stone 250 | 180 | Act 4 | heated | 1 |
| Electrum | 2 | gold 90, silver 90 | 180 | Act 4 | heated | 2 |
| Rose gold | 2 | copper 90, gold 90 | 180 | Act 4 | heated | 2 |
| Amethyst bronze | 3 | copper 90, molten amethyst 100 | 90 | Act 4 | superheated (inputs by Act 2) | 4 |
| Bronze | 3 | copper 270, tin 90 | 360 | Act 4 | superheated (inputs by Act 1) | 4 |
| Hepatizon | 5 | copper 180, cobalt 90, molten quartz 100 | 180 | Act 5 | superheated | 5 |
| Manyullyn | 5 | cobalt 270, molten debris 90 | 360 | Act 5 | superheated | 5 |
| Netherite | 5 | molten debris 40, gold 40 | 10 | Act 5 | superheated | 5 |
| Queen's slime | 5 | cobalt 90, gold 90, magma 250 | 180 | Act 5 | superheated | 5 |
| Cinderslime | 5 | gold 90, ichor 250, scorched stone 250 | 180 | Act 4 (#1519) | none: inputs and superheat by Act 4 | - |

The item alloys stay as they were: Create's mixer makes brass (Act 1) and bronze (Act 3, Smithing 15) from ingots, so
the bronze ingot still arrives at Act 3 and only its fluid route waits for Act 4. The smeltery's removed alloys
(constantan, invar, pewter, enderium and the other compat ones, `recipe_rules/progression/tconstruct.json`) stay
removed: their metals aren't in the pack.

## Left for later

- **In-world checks** (#1493): the Create 6 recipe codecs (component result, `neoforge:components` input, sized fluid
  ingredients on the alloys), the tint and model, the new fluids' textures, buckets and smeltery recipes, Almost
  Unified leaving the filled mold alone, and a regeneration (`tools/progression/regen.sh`) once the jars are in
  pack-run, so the cuts reach the hidden tag and cuts.md (the hidden tag and `progression/gear.json` were edited by
  hand for this change).
- **The remaining kept metals, and cinderslime's act** (#1519). **Osmium's verb** (#1507).
- **The materials row of the family table** in `docs/progression/README.md` should list `molten_metals` (left to the
  merge: the README is shared by every lane).
