# Design calls: the tightening pass (2026-12-01, #1403)

Ian, 1 Dec: "Go through, and weave together content to make it consistent and coherent per my design principles."
This is the record of phases 0, 1 and 3 of [TIGHTENING.md](TIGHTENING.md), run against a fresh index of the pack by
one coordinator and four lanes (tech, living, worlds, matrix). Every default below was applied; each is a line to
overrule. Calls marked **Ian** are the ones a player would notice either way. Nothing here was booted.

## What moved

| Measure | Before | After |
| --- | --- | --- |
| Recipe holes (`check_holes.py`) | about 250 findings | 0 |
| Items with no purpose (`check_purpose.py`) | 198 | 0 |
| Mobs with no job | 73 | 0 |
| Structures with no job | 408 | 0 |
| Undeclared matrix seams (`check_matrix.py`) | 157 | 0 |
| Mods the matrix had not placed | 10 seen, 35 more hidden | 0 |
| Weave islands (`check_weave.py`) | 1 | 0 |
| Flora species under two systems | 24 of 204 | 0 of 199 |
| `hook` rows naming no issue | 287 | 0 |
| Ids with conflicting rows in two family files | 19 | 0 |
| Problems in the many-roads register | 17 | 20 |

## Instruments that were lying

Half of the first numbers were the tools' fault, and each fix changed what the pack looked like.

1. **The index listed optional dependencies as installed mods** (122 of them: Cataclysm, Atmospheric, Mekanism), so
   recipes waiting on an absent mod read as live. `index_jars.py` now reads only a jar's own `[[mods]]`.
2. **The hole check read ids that are not items as items**: Tinkers modifier and material ids, Superb Warfare's
   vehicle results, Goety's entity tags, the Aether's block-tag bypass, AE2's fluid circumstance (73 false holes).
3. **The purpose audit could not see jars from a worktree**, so every structure read as "built in code" and 41 items
   and 46 mobs lost uses only jar data shows. Its NBT reader also began matches one byte early whenever a string's
   length byte was itself an id character (976 pool references resolved to nothing). True starting list: 89 items, 9
   mobs and 180 structures in the world families, not 198, 73 and 408 across the pack.
4. **The act audit priced every `#c:ingots/steel` recipe at Act 1**: a merged steel ingot fell through to its mod's
   Act 1 glob row. 114 rows sit before their materials, not 88.
5. **README's Families table had drifted from the ledger files.** 35 mods with rows were missing, so the hole check
   filed them under "?" and the matrix's unplaced check and `consolidate.py` never saw them (Modular Golems, Alex's
   Caves, eleven kitchen add-ons, Dusty Decorations, Create Propulsion).
6. **`world.py` ignored a recipe rule's `keep`**, so the tools counted restored recipes as removed.

`regen.sh --check` now fails on a new hole or an under-woven plant, and `build.py` on an id with disagreeing rows in
two families.

## Holes: kept things that had lost a part

100 dead recipes go by rule (`recipe_rules/weave_holes.json`): recycling cut gear, smelting cut ores, unpacking cut
slabs, compat for cut parts, Mystical Agradditions' Tinkers compat for cut essence metals.

1. **Iron's hogskin is a raw hide** (`exile_core:raw_hide`), so the arcane kitchen's pot, which needs hogskin slices,
   can be built at all. The ledger's `#c:leathers` would have let synthetic leather be sliced into food.
2. **Goety's brew is any Exile draught** in the necromancer's kitchen (pure drink, tainted drink, candy fish).
3. **The CC:C Bridge target block is made from a Create display link** (its source block is cut for the link).
4. **A frontier cap starts from a Travelers helmet** (rule 6).
5. **Ian: dragon pizza drops its dragonskin plate; the dragonskin aspic and the mithril cheese are cut.** The pack
   has no dragonskin or mithril, and a dish named for a material that does not exist reads as broken. Alternative:
   bring dragonskin back as an Ender Dragon drop for the kitchen.
6. **Red velvet cake takes milk** where it took Iron's tarnished crown (cut gear).
7. **The necromancer's stews are served in a cooking pot** (the cursed pot is cut for it); the Bone Lord's rice takes
   a bone block for his hammer; the ancient golden apple no longer asks for an XP bottle (rule 8).
8. **The golem slicing axe starts from a diamond block** (the golem axe it upgraded is cut).
9. **Tattered scrap is back.** It was cut as "used only by the cut stove", but it is what ember blocks are made of.
   An ember block no longer smelts to netherite scrap: ancient debris is netherite's one source (rule 11).
10. **The Aether's fire ban names the flint and brick**, since flint and steel is cut.
11. **Invar is steel in the recipes too** (material-roles C10j said so on 30 Nov): CelesTech's invar recipe goes, solar
    alloy takes steel, Mystical Agriculture's invar crop is cut for the steel crop.

## Seams: recorded, and five that were wrong

The matrix declares every recipe hand-off between subsystems (245 mods, 1641 links). Five seams could not be honestly
declared because the recipes behind them were wrong:

12. **Cheese, milk and flour mean the pack's own.** `#c:cheese` held one live item (almond cheese), so Meadow's
    cheese dishes needed nut cheese; it takes Brewin' and Chewin's wedges. `#c:foods/milk` held only goat milk and
    `#c:flour` only nut flour; they take any milk and wheat flour.
13. **TFMG's industrial pipe and smokestack are cast iron**, as their own ledger gate said. The recipes asked for
    steel three acts early (rule 11: cast iron is the casting metal).
14. **Ian: framed radon lamps lose their 32 recipes**, because the ledger hides the 16 blocks. Alternative: keep them
    as an Act 8 decor variant beside Alex's Caves' radon lamps.
15. **Neo Vitae's spike trap loses its recipe** (a hidden Demon Realm structure block). Alternative: keep it as a
    player-built trap for base defence.
16. **AE2 presses from certus grist stay** (Mystical Agriculture's four recipes), a second road to the first press
    beside the Starfall craters. Alternative: cut them so the craters are the only first source.
17. **Twilight Delight's cooked transformation powder stays** as a road; its ledger row said "loot only".
18. **Create: New Age is gone from the weave.** It left the pack with #1106; the "island" was its stale entry.

## Plants: every species feeds two systems

Stale species removed (flora tables for Broken Bad, Mad Lab and Create: Stats, which left the pack; Twilight's cut
oreberries). The rest take the leanest second system on a pattern the pack already has: the seven keystone herbs and
nine other plants compost, barren roots burn like a stick, tiny cactus smelts to green dye, a small chorus plant pops
like chorus fruit, clover gives green dye, glow shroom cyan, lava lily orange, four lunar moss pack into a moss block
(the Moon's greenhouse gets its compost and moss from the Moon). Any dye recipe can be traded for an alchemy reagent
role later; dye was the smallest true use.

## Purpose: what each lane settled

**Tech** (automata, factory-sim, warfare, late-tech, immersive-engineering, gear, vehicles).

19. **Ian: three golem upgrades go.** The Enchanted Golden Apple and Extendo upgrades are cut as stat tiers (rule 2;
    Golden Apple and Naga do the jobs). The Wroughtnaut Slamming upgrade and ingot are hidden with their recipes,
    since all need the cut axe or helm. The slam is a real verb; the alternative is a unique Wroughtnaut drop to make
    it from.
20. **MineTorio's seven biter parts are alchemy ingredients** (acid gland, flyer stinger, pincer claw, charger horn,
    digging claw, tanker plate, plasma bladder), each walking to the node its bug suggests. Open to tuning.
21. **The Queen's Heart and Overmind Ganglion are hidden** until the bosses family gives them a rung (#1529).
22. **Oritech's basic battery is cut** for the modular accumulator; Superb Warfare's reset kit and smoke dye get their
    recipes back; Cosmonautics' fluid hose and anchor, which ship no recipe, are hidden. Alternative for the hose: write
    a recipe, since a flexible fluid line is a real verb.

**Living** (fishing, fauna, letsdo, food, decor, nature, pastimes, weathering, vanilla, quark).

23. **Alex's Mobs' two brewing-stand intermediates are cut** (komodo spit bottle, poisonous essence); the stand is
    cut. Alternative: make them alchemy's venom reagents. Ian wants many brews, so this one is worth a look.
24. **Mobs that dropped nothing get a job from materials the pack already uses:** the barracuda gives fish meal, the
    clam its meat, WilderNature's scorpion the poison gland, the Gwib raw gwibling, the Nargoyle leather, the Slime of
    Vitae what a slime gives. WilderNature's ten duplicate animals are cut (one animal, one mod).
25. **Two fish oils and two cameras stay**: Alex's fish oil tames the bald eagle and WilderNature's is a fuel and the
    Clean Gut perk's yield; Meadow's camera block stands beside Exposure's. Alternative: merge each pair (rule 1).
26. **The instruments follow `families/pastimes.md`** (#576): two Bard instruments (trumpet, lute), the rest pastimes
    at Acts 0-1. An earlier pass had left steel-string recipes on the vielle, piano and ender bass and Summoning
    gates in gear.csv; those go, and the handpan is brass.

**Worlds** (bosses, goety, twilight, aether, undergarden, depths, nether, botania, ars, vitae, magic).

27. **Scenery is scenery on purpose.** 180 structures get a verb, by glob where a set is one thing (Additional
    Structures' logs, boulders, bones and boats are set dressing).
28. **Ian: Additional Structures' wells, camps, two pyramids and static trees stop generating**, as the same kinds
    from Moog's, Trek, Explorify and Dungeons and Taverns did on 29 Nov. Our Old Well, Cold Camp and Reliquary and
    Dynamic Trees do those jobs. Players lose visible scenery and two camp chests.
29. **Ian: twelve more same-kind pairs are listed, not cut** ([#1530](https://github.com/cybersicilian/exilecraft/issues/1530)):
    villager statues, rocks, fossils, log scraps, nether pillars, the meteor (a lore clash with the Starfall craters),
    the Maya temple and pyramid dungeon, underground dungeons, towers, tombs, the illager house, the underground
    portal. The dungeons, tombs and towers hold loot and spawners, so cutting them is noticeable.
30. **Twilight's two cubes that nothing spawns are hidden**; Botania's lens clip, which only fitted the cut Mana
    Blaster, is cut; Alex's Caves' submarine item is hidden (the vehicle is assembled in place round its engine).

## Records put straight

- **One row per id.** The Dead King and the Echo of Tyros have their one row in bosses.csv; the built golems' hooks are
  `mechanic:` rows and the mobs stay fauna's; `mechanic:spell_entities` was one id for two mods' mechanics.
- **Every hook names its issue.** 230 rows mapped to the issue that owns them; 55 with none to point at are collected
  in [#1528](https://github.com/cybersicilian/exilecraft/issues/1528). The vanity hats were never waiting: the slot is
  built, so they are `keep` with a verb.
- **Many roads.** Muffling (Act 6), smog (Act 7) and the Second Starfall's invasions (Act 9) are registered;
  radiation gets its gear road (lead lining, built), the Dragon a summon road, the war engines a build road, vacuum
  an alchemy road. The Twilight's zone locks and the Otherside's portal are boss locks (rule 12), not open problems.
- **14 alchemy ingredients had no name** and showed raw keys at the cauldron; named, and the check covers every file.
