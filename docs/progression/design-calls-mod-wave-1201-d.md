# Design calls: mod wave 1201-d (Create: Molten Metals, 1 Dec 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Ian's words: "I'd like this to be
made compatible with all metals; tinkers; etc." Every call below is a default by the content rules, and each can be
reversed by the line that names it. In-world checks: [#1493](https://github.com/cybersicilian/exilecraft/issues/1493).
Metals left out: [#1494](https://github.com/cybersicilian/exilecraft/issues/1494).

## Create: Molten Metals (materials family, Acts 1 to 8)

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
   ingot-cast metal that has a `#c:ingots/<metal>` tag and a molten fluid the ledgers keep: 30 metals today (table
   below). It reads the ledgers and tags, not a list of its own, so a fluid the gear family unhides later gets its
   recipes on the next run (#1494).
3. **Heat by act.** The mixer melts on Heated (the coal burner, Act 1) below Act 4 and on Superheated (Blazing, Act 4)
   from Act 4. This is the heat ladder Big Cannons' basin melt already follows (steel and nethersteel superheated), so
   the foundry lid and the mixer, two machines on the same melt, ask the same heat.
4. **Metal, not ore; no fluid alloying.** The basin melts ingots, nuggets and blocks. Raw ore stays the crusher's and
   the smeltery's (ore doubling is theirs), so the port's raw-ore melts and their slag go. The port's fluid alloying
   (bronze, brass, electrum, steel, netherite) goes too: alloys are the mixer's item recipes and the smeltery's
   Keeper's Crucible (#930), and a basin alloy would skip that gate.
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
| Steel | 4 | superheated mixer: ingot, nugget, block | `tconstruct:molten_steel` | `alloyed:steel_ingot` |
| Steeleaf | 4 | superheated mixer: ingot, block | `tconstruct:molten_steeleaf` | `twilightforest:steeleaf_ingot` |
| Cinderslime | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_cinderslime` | `tconstruct:cinderslime_ingot` |
| Cobalt | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_cobalt` | `tconstruct:cobalt_ingot` |
| Hepatizon | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_hepatizon` | `tconstruct:hepatizon_ingot` |
| Knightmetal | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_knightmetal` | `twilightforest:knightmetal_ingot` |
| Manyullyn | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_manyullyn` | `tconstruct:manyullyn_ingot` |
| Netherite | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_netherite` | `minecraft:netherite_ingot` |
| Nethersteel | 5 | superheated mixer: ingot, nugget, block | `createbigcannons:molten_nethersteel` | `createbigcannons:nethersteel_ingot` |
| Queen's slime | 5 | superheated mixer: ingot, nugget, block | `tconstruct:molten_queens_slime` | `tconstruct:queens_slime_ingot` |
| Adamant | 7 | superheated mixer: ingot, block | `oritech:still_molten_adamant` | `oritech:adamant_ingot` |
| Energite | 7 | superheated mixer: ingot, block | `oritech:still_molten_energite` | `oritech:energite_ingot` |
| Nickel | 7 | superheated mixer: ingot, nugget, block | `tconstruct:molten_nickel` | `chemlib:nickel_ingot` |
| Duratium | 8 | superheated mixer: ingot, block | `oritech:still_molten_duratium` | `oritech:duratium_ingot` |
| Platinum | 8 | superheated mixer: ingot, nugget, block | `tconstruct:molten_platinum` | `chemlib:platinum_ingot` |
| Uranium | 8 | superheated mixer: ingot, nugget, block | `tconstruct:molten_uranium` | `chemlib:uranium_ingot` |

**Not covered** (no molten fluid the pack keeps; #1494 asks for the call): aluminium, tungsten and osmium (ingots in
the pack, but the gear ledger hides their Tinkers fluids as metals the pack doesn't make, while material-roles gives
aluminium and tungsten Act 9 roles); invar and biosteel (merged into steel); bendalloy, cadmium, chromium,
constantan, duralumin, enderium, lumium, nicrosil, pewter, refined glowstone, refined obsidian and signalum (Tinkers
compat fluids for metals the pack doesn't make); knightslime and dawnstone (no fluid); the ChemLib-only elements
and Exile Tinkers' forged materials (no molten fluid at all). The generator's report
(`fit_wave_1201_molten.json`) lists each with its reason.

## Left for later

- **In-world checks** (#1493): the Create 6 recipe codecs (component result, `neoforge:components` input), the
  tint and model, Almost Unified leaving the filled mold alone, and a regeneration (`tools/progression/regen.sh`) once
  the jar is in pack-run, so the cuts reach the hidden tag and cuts.md.
- **Metals with no kept fluid** (#1494).
- **The materials row of the family table** in `docs/progression/README.md` should list `molten_metals` (left to the
  merge: the README is shared by every lane).
