# Vanilla rework

Ian, 2026-11-29. The vanilla ledger (`ledger/vanilla.csv`) had placed every vanilla id on an act, but 651 of its 852
rows were plain `keep`: vanilla doing its vanilla job at a chosen act. This pass gives vanilla's workstations,
creatures and Act 0 content jobs in the pack's own systems. Ian's verdicts on the six proposals:

| # | Proposal | Verdict | Issue |
| --- | --- | --- | --- |
| 1 | The furnace stops smelting ore | "Replace the furnace altogether, and use a kiln for things that are a replacement. I would also like to be able to make larger kilns." | #410 |
| 2 | The blast furnace gets a verb | "The blast furnace should become a multiblock." | #411 |
| 3 | Fletching table and grindstone get a verb | "Reworked accordingly, as long as it uses diegetic design." | #412, #413 |
| 4 | Vanilla critters are collectables | "Yep, as long as they are integrated into the same systems." | #414 |
| 5 | Every vanilla mob gets a bestiary page and a job | "Yep." | #362 |
| 6 | Thin Act 0 | "Yeah I like this." | #415 |

## 1. Kilns replace the furnace

The vanilla furnace is cut. A kiln does what it did that is not ore or food.

At recipe reload, after the pack applies its removal rules, Exile Core moves surviving smelting and blasting
records to the `exile_core:firing` and `exile_core:blast` tables. The new IDs use
`exile_core:thermal/<namespace>/<path>`. The kiln, hearth and beam read those tables. The vanilla furnace
and blast furnace recipe lists are empty. The wiki applies the same routing before it builds the recipe graph.

- **What a kiln fires.** Each kiln reads Exile Core's `exile/kiln_firing` table first (pottery). After that it takes any
  `exile_core:firing` recipe whose input is not refused by `exile/kiln/pack.json`, so every mod's glass, brick,
  smooth stone, terracotta and dye recipes keep working. The kiln refuses ores and raw metals, which go to the
  crucible (Fire) and the blast furnace (Hot). It refuses food, which goes to the campfire and the kitchen, and logs,
  which go to the charcoal pit. So there is one route per job.
- **Pit kiln** (Act 0, unchanged): one block, four pieces, most of a day, rain puts it out.
- **Built kiln** (Act 1): a **Kiln Hatch** set in the wall of a closed chamber of kiln walls
  (`#exile_core:kiln_walls`: Kiln Bricks or refractory lining). The chamber can be any
  hollow box from 1x1x1 to 5x5x5 inside. A **larger kiln** holds 16 pieces per block inside, and its fuel need grows
  more slowly than its capacity (`KilnRules`, need proportional to volume^0.75), so a big kiln fires each piece for
  less fuel. Walls keep the rain off, and the fire takes half the pit's time. Bind two pit-fired Roof Shingles with one tray of Unfired Bricks
  for four Kiln Bricks. Six blocks and two copper ingots make the hatch. Five more blocks enclose the smallest
  chamber. Fire spare Kiln Bricks here for Firebricks. Glazes and Firebricks need a built kiln.
- **Diegetic.** No menu. You load the kiln through the hatch the way you load the pit: a piece with a sneak-use,
  fuel with a use. The status is a glance dial over the hatch (docs/feedback.md), the pieces stand on the chamber floor where you can see them,
  and the hatch glows while it burns. An empty hand takes out what has been fired. Create funnels can feed the hatch
  and pull from it (an item handler).
- **Old furnaces.** `minecraft:furnace` (and every block in `#exile_core:retired_furnaces`, Quark's variant furnaces
  among them) is uncraftable and hidden. Structures no longer place one (#1866, `docs/structure-rewrites.md`): a
  smithy's furnace becomes the Blast Furnace hearth and any other a stove of the building's stone. A furnace that is
  in the world anyway never cooks, and using one says to fire in a kiln. Recipes that used a furnace as an
  ingredient now take the kiln hatch.
- **Heat.** A lit built kiln is Fire heat (`HeatLevel.FIRE`), and the shared query `exile_core` `heat/Heat.at(level,
  pos)` reports it. Forging (#141) reads heat through that query or the block tags `#exile_core:heat/fire`
  and `#exile_core:heat/hot`.

## 2. The blast furnace is a multiblock

The vanilla blast furnace is cut the same way. The Act 1 iron furnace is Exile Core's **Blast Furnace**: a hearth
block at the foot of a shaft.

- **Recipe.** Seven Firebricks around a hollow centre with a copper ingot at the top (copper is Act 0, cast from the crucible). It can't need iron: the hearth
  is where iron comes from. Coke comes first from roasting coal in a kiln (coal has a smelting recipe and no metal),
  then from TFMG's coke oven.

- **Shape.** The hearth sits under a column of 3 to 8 open blocks, walled on all four sides by
  `#exile_core:blast_furnace_walls` (Firebricks or refractory lining), and open at the top.
  A taller shaft holds more charge.
- **Charge from the top.** Drop ore and coke into the shaft by hand, from a chute, or off a belt. The hearth takes
  what falls onto it: any item with a `exile_core:blast` recipe (or a firing recipe the kiln refuses as ore), and
  fuel from `#exile_core:blast_furnace/fuels` (coke).
- **Blast air.** Pump the bellows (`exile_core:bellows`, the alchemy tool) on the hearth. Each pump blows for a few
  seconds, and a Create deployer holding bellows does the same. While the blast runs and coke burns, the heat climbs.
  When the blast stops, it falls.
- **Heat you can see.** The hearth's face goes dark, red, orange, then white (`heat` 0 to 3). At white it is Hot
  (1400 °C), and ore turns to metal: one item at a time, more at once in a taller shaft.
- **Tap it.** An empty hand on the hearth taps the metal out of the front. Create funnels can pull from it.
- **Heat** is reported through the same `Heat.at` query (Hot while it is at white).

## 3. Fletching table and grindstone

Both keep their vanilla blocks, so villages keep their job sites. They lose their menus, and the work happens on the
block. Items placed on a block show as display entities through Exile Core's shared `worktop/Worktop`, which other
stations can reuse.

- **Fletching table: arrows** (Archery). Set a Tinkers arrow head, shaft and fletching on the table, and a use with an
  empty hand fletches them into a `tconstruct:arrow` of those materials. This is the one place arrows are made, and
  the Tinker station's arrow building is removed.
- **Grindstone: salvage** (Smithing). Set a Tinkers tool, weapon or armor piece on the wheel and crank it (empty-hand
  uses). It comes apart into its parts, each of its own material. Modifiers are lost, and a broken tool loses the part
  that broke (its head). Vanilla's disenchanting screen is gone, because enchanting runs through the Apothic-Tinkers
  bridge.

## 4. Critters

Already done by #314: every vanilla critter fits a Supplementaries jar or cage (`tools/guides/critters.json`, one
table), bottled critters count as decor in the room scanner, and the Bug Collector's Bible lists them. What is left
is #414: a catch (jar, cage or mob bucket) counts as a bestiary study, once the bestiary's study counter is on `main`
(#19, #242).

## 5. Bestiary pages for vanilla mobs

Every vanilla living entity that spawns gets a page in `data/minecraft/exile/bestiary/<path>.json` and lore and
behaviour lines, written by `tools/progression/generators/vanilla/bestiary.py` through the shared writer
`tools/progression/bestiary_pages.py`. The fauna generator (#346) moves onto the same writer when it merges. Its habitat
comes from vanilla's biome spawners, and its job (what the mob feeds) goes in the behaviour line and the ledger note.
Taxonomic names (`taxon`) come from the hostile-mobs session's table when it lands.

## 6. Act 0 thinned

These move from Act 0 to Act 1, gated by an Act 1 machine and not by a number:

- **Concrete powder**: mixed in Create's mechanical mixer (its whisk is iron), no longer crafted.
- **Stained glass**: glass dyed in the mixer. Five colours come from a metal in a heated mixer instead of a dye
  (#984): cobalt blue, copper green, iron oxide amber, gold ruby, tin oxide opal white.
- **Glazed terracotta**: fired only in a built kiln.
- **Banners**: woven at the loom from cloth, not crafted from raw wool (the hook on `exile:loom`, #20). Until the loom
  lands, the banner recipe also needs an iron nugget for the crossbar's fitting.
