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
    *Overruled for the fish oils by #1650 (2026-12-11): Alex's merges into WilderNature's, which tames the eagle now.*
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

# Second pass: collapse what repeats (phase 2, same day)

Five lanes: kitchen (#1384), power (#1385), materials (#1386), decor, and the act tabs (#1376, #1407, #1408, #1410).
Rules 1, 2, 3 and 11. Every default below was applied; calls marked **Ian** are the ones a player would notice.
Nothing was booted.

## One kitchen (#1384)

What each station does was read from its jar, which changed the job the issue described.

31. **One pot and one pan.** Candlelight's pot and pan had no recipe type of their own and nothing left to cook: cut
    for Farmer's Delight's pot and skillet.
32. **Ian: Bakery's Jam Pot is cut**; its five jams cook in the pot and are served in Bakery's jar. Its in-world
    consistency step ("a perfect jam") goes; Core's cook's grade stands in. Alternative: keep it with that verb.
33. **Candlelight's eleven stoves are looks of Farm and Charm's stove** (same block entity), made at a Chipped bench,
    all Act 1. The basalt, quartz, red nether brick and End stoves no longer need their stone. Alternative: keep their
    recipes as material-gated variants.
34. **Reversed by Ian (answers below): Cultural Delights' oven was cut for Farm and Charm's stove.** The stove has three slots, so five bakes lose an
    ingredient or a repeat (butterscotch pie, chips with cheese, two muffins, rustic loaf) and sausages and mash became
    a pot dish. Alternative: keep the oven as the kitchen's six-slot oven.
35. **One kettle, and the teapot stays**: the copper kettle is a look of Herbal Brews' kettle; Kaleidoscope's teapot
    keeps the verb "tea by the cup" (seven teas only it makes). Alternative: move those teas to the kettle.
36. **One cheese maker: Expanded Delight's cask** (DESIGN-CALLS food item 4). Brewin' and Chewin's flaxen wheel and
    wedge merge into the cask's; scarlet cheese still ferments in the keg, now from a cask wheel. **Cheese opens at
    Act 2** with the cask, so pizza, quiche and four more dishes are Act 2. Alternative: pace the cask to Act 1. (Call
    12 above said the pack's cheese was the wedges; it is the cask's, and `#c:cheese` reaches both.)

## Late-tech and power tiers (#1385)

37. **Reversed by Ian (answers below): stat tiers were merged.** CelesTech chip levels II and III of seven types merge into level I (a board takes one chip
    of a type, so a level is a bigger number on the same slot); Satiscraftory's belt Mk2 and Mk3 merge into the lane
    belt (more throughput is more lanes); Botania's elven and Gaia spreaders merge into the mana spreader.
    Alternatives: keep each as its act's grade.
38. **Ian: repeat machines go.** CelesTech's resonant pulverizer (its four recipes are Create crushing recipes), and
    Oritech's destroyer, placer and fertilizer with their frame and crop filter (Create's drill and deployer, Create
    Biomass's fertilizer). Alternative: keep the Oritech set as the wired fixed-gantry farm and quarry.
39. **Kept, with a verb on record:** containment cells I-V (each holds stars a lower cell refuses), machine structures
    1-5, implant tables I-V, the rolling mill, plasma arc furnace and gas centrifuge (each the only maker of its
    products), Oritech's powered furnace and its pump (Act 7's endless water, rule 5), AE2's dense cables (the
    32-channel trunk), Ars' warping ritual (sends everyone near the brazier).
40. **#1399 needs code.** Speed, efficiency, yield and capacity chips are hook rows naming it and stay craftable until
    CelesTech boards read Oritech's addons (rule 9).

## Materials by role (#1386)

41. **The five swap-test defaults**: epic ink takes a blood vial, not cobalt; the plasma arc furnace's electrodes are
    graphite; the small battery pack is lithium; tin is plating only. The fifth, tungsten bits, is applied to the laser
    quarry addon (a laser mirror, no bit) and **left on the Bedrock Extractor**: tungsten is an act later.
42. **Ian: copper is not structure.** The Act 0 workbench takes cordage, the carpenter's table flint, the mason's table
    cobblestone, the saddle a stick. The workbench can now be built before the first smelt. Alternative: keep copper
    and record it as Act 0's hardware.
43. **Ian: Ars' enchanting apparatus has a manasteel core**, which keeps it at Act 4 but makes Ars' station need
    Botania's pool. Alternative: gold and sourcestone, an act earlier.
44. **Element tokens for diamond**: Goety's frost, banish and telekinesis foci, the star fertilizer and Neo Vitae's
    lava crystal take Ars essences.
45. **By role**: the End locator eyes take silver (optics); Mystical Agriculture's altar and pedestal are gilded, its
    can bronze, its frame iron; the steam engine takes lead governor weights, the ejector and stock ticker brass; the
    magnetic stabilizer sits on iron.
46. **Left, each with its reason in material-roles.md**: five locator eyes and the flight lock (no token is ledgered
    at their act), the dimension gate, the apiary. Ian's four material calls are untouched; the role table now has
    the counts for each (nickel 27 recipes against neodymium 7; source gem 31 against certus 29 with 9 overlapping;
    rose gold in nothing; duratium in 21 implants).

## Decor

47. **Macaw's pavings are whole again**, as looks reached from Stoneworks' paver at a Chipped bench (they had been
    hidden for eight stones while their paths stayed). The paver stays the one crafted paving (#594).
48. **27 look-alikes are one**: snowy stone is Immersive Weathering's, cracked end stone and prismarine bricks IW's,
    Terramity's stone tiles Supplementaries', Chipped's smooth stone bricks Dusty's, Dusty's fish barrels and life
    preserver Crabber's.
49. **Ian, only block states or his word settles these** (nothing changed): Chipped's wood looks for modded woods
    (about 229,000 states, 90 to 115 MB, or cut Chipped's wood variants for vanilla woods too); Bits 'n' Bobs' iron
    casings; a base for the cobblestone pavings.

## Act tabs and pacing

50. **Every pillar moves in Acts 2-9**, 15 required nodes each (Act 8 has 14; Act 10 waits on ids). A node sits in the
    tab where its step can first be done; `gen.py` now fails when a tab lacks a pillar its ladder cell builds.
51. **Pacing**: 23 Settling-ring structures open at Act 2; Goety's Skull Lord and Malghast and Mowzie's Sculptor at
    Act 6 (#1389).
52. **Answered by Ian (below): two sprinklers are live** (Things and Misc's, which the Fields tab asks for, and Farm and Charm's, which
    DESIGN-CALLS #475 names). Not settled.

## Records put straight in the second pass

- **85 rows a later glob had silently reversed.** A Tinkers coin cast was castable again; Monster Expansion's maces and
  spears were live. `build.py` fails on a new one.
- **48 dead rows dropped** where a later row for the same id already won.
- **Two ladder cells said what was cut**: Store 6 is open (#1589); Power 7 is the laser grid.
- **big_recipes specs** match their written recipes again.
- **Eleven materials had a role and no ladder cell**, so `check_ladder` failed. Each now sits in the cell that does
  its job: ichor slime (Fight 4), pyrium the trophy metal (Fight 5), carminite (Build 6), the overcharged crystal
  (Make 8), starlight and pulsing crystals (Power 9), the other corundum colours as socket gems (Fight 2, wired,
  #1517), alumina and chromium oxide in the gem lab (Make 7), ruby and sapphire in the laser (Power 7, designed, #1516).
- **Two more blind spots in the audits.** A loot table's tag entry and the coin entry (`exile_commons:coins`, #1500)
  read as no drop, so three mobs that pay in beads and metal looked hollow; Superb Warfare's vehicle recipes list
  their inputs as strings ("5 minecraft:iron_ingot"), so its battery looked unused. Both are read now.

## Content that arrived between the passes

53. **Hexalia's ancient seed is hidden.** Its only use was the centre of three ritual recipes, and those tools are now
    Tinkers prefabs built from parts on the assembly bench (#1497); the pack's jungle temple chest does not hold it.
    Alternative: add the seed to the three prefab plans as a fitting and put it in the jungle temple's chest, which
    makes those three Act 1 tools wait on a find.
54. **Hexalia's idols, sacs, heartseed and grimoire keep their own uses**, each checked in the mod's code: three idols
    set the weather, the purity idol strips curses from held items, a sac bursts into an effect cloud, a heartseed
    tames a tameable animal at once.
55. **The Sealed Gate has a ledger row** (bosses, Act 4): it holds the End portal where the stronghold did.

Monster Expansion's five boss structures and its matrix entry are left to its port (#1469).

## Ian's answers, by card (2026-12-01)

Put to him as two sets of question cards once both passes had landed. An answer of "keep" leaves the default above as
applied.

| Call | Answer | What changed |
| --- | --- | --- |
| 34. Cultural Delights' oven | **It comes back** as the kitchen's six-slot oven | Its nine bakes are the oven's again; the stove versions are removed; ledger, furniture and the kitchen oven tag name it |
| 37. Stat tiers: CelesTech chips II-III, belts Mk2 and Mk3, elven and Gaia spreaders | **All three stay as tiers**, each its act's grade | 14 chip rows live at Acts 9 and 10, the belts at 8 and 9, the spreaders at 6 and 8; their recipes are back |
| 52. Two sprinklers | **Keep both**, as two tiers | Things and Misc's is the Act 1 sprinkler, Farm and Charm's the powered Act 3 one; both rows say so |
| 49. Chipped's wood looks | **Leave vanilla-only** | Recorded as an exception to the whole-or-cut rule: vanilla woods keep Chipped's looks, the 54 modded woods get none, no block states added |
| 32. Jam Pot; 5. dragonskin dishes | Keep cut | Nothing |
| 38. Oritech's gantry set; 19. the Wroughtnaut slam; 14. framed radon lamps | Keep cut | Nothing |
| 42. Copper out of the Act 0 benches; 43. manasteel in Ars' apparatus; 16. AE2 presses from grist | Keep as applied | Nothing |
| 28, 29. Additional Structures (#1530) | Leave as applied | Wells, camps, two pyramids and static trees stay off; the twelve other kinds keep generating. #1530 closed |
| 23. Alex's Mobs' venom bottles; 15. the spike trap; 49. Bits 'n' Bobs' iron casings | Keep as applied | Nothing |

What this says about rule 2: a tier of an automation part (a chip level, a belt mark, a spreader grade) is its act's
grade and stays, even when the only thing it changes is a number. The pass read "verbs, not numbers" too widely there.
Not asked: a base for the cobblestone pavings (#1591), and the four material calls of #1391.

## Third pass: Store, Move, Fight and Magic (2026-12-01)

`consolidate.py` listed the look-alikes in the four pillars the collapse had not reached: about 110 names shared by
two ids. Most are one name on two different things; these were the same thing twice, and are one now.

56. **One dragon scale, Tinkers'.** Mystical Agradditions' scale merges into it: the dragon egg crux takes Tinkers'
    scale, and Agradditions' drop is off (`pack/config/mysticalagradditions-common.toml`).
57. **Oritech's ion thruster part is Create Propulsion's ion thruster.** The part did nothing and one recipe still
    took it, the accelerator's linear motor, which now takes two ship thrusters. Alternative: keep the assembler part.
58. **Goety's nine cut end stones are Stoneworks'**, its cobbled dirt is Chipped's and its gold trapdoor is
    Supplementaries'. Blocks its structures place stay where they are and drop the kept block.
59. **Hexalia's candle skulls are Amendments'** (a candle set on a skull in the world), **its salt block is Cultural
    Delights'** and its salt is ChemLib's. Its ritual brazier stays: it holds an offering for Hexalia's own table.
60. **One tiny potato, Botania's, from Act 1.** Quark's never loaded its recipes beside Botania, so its "Act 1
    trophy" row was untrue; the stoneling's diamond heart now makes Botania's. Alternative: Botania's Act 3 and no use
    for the heart.
61. **Four tags put straight.** Goety's awakened emerald is no longer a plain emerald to Almost Unified and Tinkers;
    Create: Enchantment Industry's infused breath is no longer dragon's breath to Garnished (one bottle had become
    three); `#c:bale` exists, so horse feed can be made; the Herbalist Hut's chest rolls the pack's lavender, salt and
    silk in place of five cut items.
62. **Confirmed by Ian (below): two grappling hooks stay, as two rungs.** Critters and Companions' is the Act 1 throw-and-pull whose reach
    grows with Agility; ParCool's is the rope swing at Agility 60. Exile Core builds on both. Alternatives: one only,
    which needs a Core change either way.
63. **Answered by Ian (below): two woods share a name twice.** Nothing was merged in the pass itself. Goety's Pine beside Meadow's (the same tree twice,
    both Dynamic Trees species), Goety's Rotten beside Spawn's fallen logs
    ([#1621](https://github.com/cybersicilian/exilecraft/issues/1621), with the facts and a recommended default each).

Not repeats: seven "dead ends" were hand tools or placed parts (the wire coil, the armour plate, the quick-firing
mechanism and so on) and have their verified uses recorded. Our own rename had made Mystical Agriculture's accelerator
"Growth accelerator" beside AE2's; it is "Crop growth accelerator". The other shared names (two Vector Thrusters,
three Flower Crowns, two Hat Stands...) are different things; proposed renames are on
[#1622](https://github.com/cybersicilian/exilecraft/issues/1622).

## Ian's answers to the third pass, by card (2026-12-01)

| Call | Answer | What changed |
| --- | --- | --- |
| 63. Pine twice | **Merge Goety's into Meadow's** | Goety's 31 pine ids are merge, hide or cut rows; 27 recipes off; placed blocks drop Meadow's; the `goety_pine` tree species is gone and the hills and mountains grow Meadow's pine; the jade crystal lamps take Meadow's fence and beam; Every Compat stops copying sets onto Goety's pine |
| 63. Rotten twice | **Rename Goety's** | Goety's set is "Blighted" wood; Wilder Nature's termite log is "Termite-Eaten Log" |
| Names shared by different things (#1622) | **Apply the fourteen** | A new always-on pack, `resourcepacks/one_name` in Exile Core: 51 names in 15 mods (Ion Vector Thruster, Swing Rope, Hat Display, Azalea and Rose Crown, Gun Steam Engine, Bottled Cloud, Crystal Growth Accelerator, Offering Brazier, Ornamental Crystal Ball, Stuffed Toy, Crimson Moss Block, Ritual Pedestal, Dry Grass Block) |
| 62. Two grappling hooks | **Keep both as two rungs** | Nothing; ParCool's is "Swing Rope" |

Left by the Pine merge, on [#1626](https://github.com/cybersicilian/exilecraft/issues/1626): the Goety pine crate and
crafting stump are still registered (generated Java lists), `gen_loot.py` does not know Goety's merges, and
`DESIGN-CALLS.md`'s #812 wood list still names the species.

## Fourth round: the loose ends, and the families no pass had covered (2026-12-01)

The filed loose ends (#1590, #1591, #1623, #1624, #1626), the same look-alike review for every family the earlier
passes had skipped, and what Almost Unified's own log showed. Defaults applied; each is a line to overrule.

64. **One soup at one bowl size** (#1623). Tinkers' and Delightful Creators' beetroot soup, mushroom stew and rabbit
    stew meet through the `c:` fluid tags, and a bowl is 333 mB everywhere it becomes fluid or back (Tinkers' casts,
    Mantle's six tank transfers, the sip, the melting yields: five beetroots or two mushrooms still fill a bowl).
65. **The wing membrane is copied at the grand assembly table** for 32 dragon scales, Tinkers' own price (#1624). The
    part-builder copy could never match: the scale's material recipe is cut with the material, and the membrane is no
    pattern. Alternative: eight scales on a crafting grid.
66. **Goety's pine is out of Exile Core too** (#1626): its crate and crafting stump leave the two wood lists, and
    `gen_crates.py` keeps an id once issued, so Meadow's pieces keep theirs.
67. **Twelve dishes and staples that existed twice are one** (#1590): Bakery's apple, glowberry and sweetberry jam and
    its apple pie; Farm and Charm's onion soup; Brewery's fried chicken and potato salad; Wok and Bowl's egg fried rice
    and rice ball; Camping's marshmallow; Rustic Delight's cooking oil and fried fish; Seed Delight's cherry;
    Candlelight's chocolate box. Avocado tea is offered (it was hidden but makeable). The onion soup lost its Warm
    Belly effect with Farm and Charm's version.
68. **The Chipped bench has one recipe per input, and a check holds it** (#1591). The 12 cobblestone and mossy
    cobblestone pavings are looks of their stone like every other paving, so they start from the stone paver, not
    from cobblestone. Alternative: looks of cobblestone itself.
69. **Every Compat stops copying Twilight's three hidden hollow-log forms** onto 43 woods (about 1,000 block states).
    Read from its code, where the item set must go with the three block sets; not booted.
70. **Wildlife and world.** Naturalist's leftover catfish and blobfish items are Alex's Mobs' (their animals lost
    their spawns on 29 Nov); silk is Butterflies'; clam chowder is Crabber's; fish bones are Tide's; Mobs of
    Mythology's bronze is Alloyed's; the Aether's sourceless candy cane is Create Confectionery's; Twilight's blueberry
    is Fruits Delight's.
71. **Tech and materials.** TFMG's slag, slag bricks and cinder block, Advanced Electricity's hazard concrete, Crafts
    and Additions' chocolate cake and Oritech's banana merge into the kept one. Steel and electrum dust, which had no
    use but the smelt back, lose their 14 loop recipes.
72. **What Almost Unified was doing unseen** (read from its log):
    - Lithium had no ore: it preferred TFMG's cut ore and removed the pack's spodumene. Fixed by tag.
    - It removed the Undergarden's, the Otherside's and the Magnetic Caves' own ore features, which the ledger keeps.
      Their stones are now stone variants (`depthrock`, `shiverstone`, `gloomslate`, `sculk_stone`, `galena`).
      Alternative: turn its world-generation unification off.
    - It kept TFMG's silicon over AE2's, against the ledger; AE2's is the pick now.
    - One iron ingot became eighteen cast iron through Create Deco's unpack of the industrial iron block; removed.
    - The golem Diamond Upgrade was tagged a diamond by the tag audit and hidden; golem upgrades and DecoCraft
      ornaments are no longer sibling-tagged.
73. **A merged item is only one item if something makes it so.** Of 971 merge rows, Almost Unified covers 237. For the
    rest, 62 live recipes still made a merged item and 93 still took one (47 took a vanilla cauldron, which nothing
    makes: sinks, bathtubs, Oritech machines). `check_holes.py` now reports both; they are at zero through swaps,
    overrides and removals.
74. **Ian's card answer applied to the rules audit's tier merges.** CelesTech's fluid and gas tanks 2 to 5, Oritech's
    machine cores 4 to 7, the large bee-frame housing and ExtendedAE's extended interface and pattern provider were
    merged on 1 Dec as "a number only" but kept their recipes, so they were craftable and hidden. They are un-merged,
    as tiers. Alternative: enforce the merges and remove their recipes (#1391).
75. **Every mod is in the matrix.** Monster Expansion and the dye system are placed, the last recipe hand-offs are
    declared, and Better Strongholds and Streams Reflowing, cut today, are excluded.
76. **About ninety more shared names are told apart** in `resourcepacks/one_name`, on the pattern Ian approved:
    Tinkers' Skyroot is "Skybark" (the Aether keeps Skyroot), Alex's Caves' limestone is "Primordial Limestone" and
    Meadow's "Alpine Limestone", DecoCraft's props are "Ornamental ...", SimpleHats' hats say "... Hat".

Not applied, with their reasons, on [#1640](https://github.com/cybersicilian/exilecraft/issues/1640): a rebuild of
the structure chest tables (81 differ from the generator, which would bring back splash potions and bundles), the
cobbled blackstone merge, Cooking XP at the cask (Java), Mantle's tank tooltip, and the pairs that are Ian's to
choose.

## Ian's answers to the fourth round, by card (2026-12-01)

| Call | Answer | What changed |
| --- | --- | --- |
| Three sunflowers | **Vanilla's, with Spawn's as a crop** | Sunflower plains grow vanilla's; Blooming Nature's merges into it; Spawn's stays as the seed crop and no longer replaces the patch |
| Three bananas | **Alex's Mobs' banana** | One banana item; Fish of Thieves' plant gives it; Oritech's and Fish of Thieves' are merge rows |
| Two lemons | **"One lemon, on the tree, and move the lemon slice to that lemon"** | One lemon item, grown on the Dynamic Trees lemon, and the slice is cut from it; the bush, its wild patches and its seeds are cut |
| TFMG's dyed concrete | **Rename TFMG's** | Its 16 blocks and their slabs, stairs and walls are "... Poured Concrete" in the one_name pack; both sets stay |
| Two transformers | **Immersive Engineering's only** | Advanced Electricity's transformer and High Voltage Battery are cut (their recipes go by output); its Transformer Station, a decor block, stays |
| Twilight's banisters | **Join the looks** | Its ten vanilla-wood banisters are looks of Macaw's railing at a Chipped bench, recipes off; bamboo has no railing and stays crafted, as do the eight Twilight-wood ones |
