# Finer advancements: Acts 4-10 and the trade tabs (plan, 2026-12-01)

Ian, 2026-12-01: "Let's plan out the advancements to be more granular as well." Acts 0-3 were deepened the same day
([acts-1-3.md](acts-1-3.md), #1372, #1376): every pillar moves in every act, 10-20 required nodes per act. This plan
brings the rest of the tree up to that grain. Umbrella: [#1405](https://github.com/cybersicilian/exilecraft/issues/1405). Nothing here adds a gate: advancements stay record only, and soft gates stay
skill-based (README rule 12, [advancements.md](../advancements.md)).

## Ian's calls (question cards, 2026-12-01)

1. **Acts 4-10 turn on 15 or more required nodes each**, denser than Acts 1-3: several nodes per pillar where an act
   brings more than one verb. Default (ours): Acts 2 and 3 are raised to 15 too, so the curve has no step down after
   Act 1.
2. **Trade tabs become full ladders**, about 130 nodes across the existing twelve.
3. **Bundled nodes are split**, one verb per node.
4. **Nine new trade tabs**, one per skill that has none: Husbandry, Foraging, Hunting, Smithing, Gunsmithing,
   Gemcutting, Mining, Engineering, Construction. Defaults (ours): Apiary stays its own tab and Husbandry covers
   livestock and animal genetics; Critters keeps kept critters (jars, terrariums, companions) and Foraging the wild
   plants, herbs and mushrooms; a new tab's nodes are its skill's verbs by act, never levels alone.
   The nine tabs hold 134 nodes (#1411). Drover, Apex and Maker’s Mark now require breeding, hunting and
   quenching respectively. Ten skill-only nodes remain to review against the verb rule.

The tables below are the floor (one node per pillar). Each act lane adds the second and third verbs a pillar's
subsystems bring that act (from the matrix, `matrix/`) until the act has 15 required.

## Where the tree stands (measured 2026-12-01, after the act lanes, `tools/advancements/tabs/*.json`)

| Tab | Act | Nodes | Required | Was (morning) | Pillars without a node |
| --- | --- | --- | --- | --- | --- |
| Landfall | 0 | 39 | 20 | 39 / 20 | none |
| The Tolling Ring | 1 | 32 | 16 | 31 / 15 | none |
| Shards and Steam | 2 | 26 | 15 | 24 / 10 | none |
| First Spark | 3 | 25 | 15 | 23 / 11 | none |
| Foundry Keeper | 4 | 20 | 15 | 7 / 4 | none (Settle is optional) |
| Heat and Storm | 5 | 23 | 15 | 12 / 5 | Settle (rail towns, #29) |
| Warden | 6 | 20 | 15 | 8 / 4 | Settle (the Delver, #1074), Store (its cell's upgrades were cut, #1369); Move is optional |
| Wither | 7 | 19 | 15 | 10 / 4 | Survive (ear-cups, #1079), Settle (essence seeds need the star: Act 8) |
| Ender Dragon | 8 | 20 | 14 | 8 / 6 | Magic (its cell needs the End: Act 9); Make, Power and Move are optional |
| Above the Sky | 9 | 23 | 16 | 13 / 8 | none (Settle is optional) |
| The Hollow Star | 10 | 9 | 9 | 9 / 9 | everything but Fight and Power: the Reach ids do not exist yet |
| Trades (12 tabs) | - | 2-8 each, 60 in all | all | 58 | most trades stop by Act 3 (#1409, #1411; since 2026-12-10: 21 tabs, 267 nodes) |

Acts 2-7 and 9 turn on 15 or more required nodes; Act 8 on 14 and Act 10 on 9 (why, and what would close them:
[acts-8-10.md](acts-8-10.md)). The maps are [acts-1-3.md](acts-1-3.md), [acts-4-7.md](acts-4-7.md) and
[acts-8-10.md](acts-8-10.md). A node sits in the tab where its step can first be done, which for the steps a boss's
fall opens is the next act's tab (the table in acts-4-7.md), so the proposed tables below show those
steps one column early. The trade tabs are still a handful of firsts each: Fishing has two nodes, Apiary, Library and Spellcraft
three.

## Done when

1. Every act tab 4-10 has a node in every pillar whose ladder cell is built or wired, and an `exists`-keyed node for
   each designed cell, so the node appears the day its content lands (`gen.py --check` and `check_ids.py` clean; a
   pillar-coverage check in `gen.py` fails an act tab missing a built pillar).
2. Every trade tab runs the whole length of its trade, with one node per new verb at each act it reaches.
3. No node bundles two verbs: a node whose criteria are two different things done is split, or one of them dropped.

## The rules (same as Acts 0-3, plus two)

- **One verb, one node.** A node records one new thing the player can do (README rule 2). A bigger number is never a
  node; neither is a skill level by itself (see the trade-tab rule below for the one use of `skill`).
- **Required = solo-doable, built, and the act's own step.** Long chains (bee genetics, a deed, an airship home) and
  side bosses are optional. Designed content is `exists`-keyed and so never blocks the act chain.
- **Acts 4-10 are free-order strands** like Acts 1-3: each strand's head hangs from the root, the boss's `after` lists
  every required node.
- **Each node lives in the tab where it is first doable.** A ladder cell at act N names what the act-N boss
  *opens* (its `gate` is that boss: the Keeper's fall opens the Nether, the Gale Orrery the Aether, the Wither's star
  the ME network), so most of a cell's nodes go in the act N+1 tab, the one that boss's drop heads. Checked 2026-12-01
  (#1406): no current node is misplaced. The tables below are by tab, so read each column's content as "opened by the
  previous boss or built during this act".
- **New (trade tabs): a trade's node sits at the act its verb opens**, so the tree reads as a ladder per trade. A
  trade's capstone may also ask its skill at the act's skill band (`skill` beside a doing criterion, never alone).
- **New (granular inside): split bundles.** A node whose criteria are different verbs becomes one node per verb, the
  later hanging from the earlier; where one part is only the evidence of the other (a machine and what it makes, a
  wand and the skill that uses it) it stays one node. Of the ~75 multi-criterion nodes, five were true bundles and
  were split on 2026-12-01 (#1406): Tolling Ring press / brass, Foundry Keeper packager / frogport, First Spark
  drawers / drawer_controller, Critters companion / bred, Slag Regent twilight / naga. New nodes follow the rule.

## Acts 4-10 by pillar (proposed)

**Bold** = required, plain = optional, *(exists)* = keyed on content not built yet, → = moved from another tab.
Sources: the ladder cells ([ladder.md](../ladder.md)) and the existing nodes.

| Pillar | Act 4 Foundry Keeper | Act 5 Slag Regent | Act 6 Warden | Act 7 Wither |
| --- | --- | --- | --- | --- |
| Survive | **far_cuisine** (a Nether dish), → from Kitchen as the act step | **icestone_room** (a room cooled by icestone) | ear_cups *(exists)* | (beacon stays Act 8: it needs the star) |
| Settle | stoneborn_barter | rail_towns *(exists until wired)* | delver *(exists)* | **essence_seeds** (an ore crop grown) |
| Build | **blast_proof** (an obsidian-hardened facade) | skyroot_home | **soundproof** (soundproof glass) | **asphalt** (a paved road) |
| Make | **steel** | **netherite_upgrade** (a netherite modifier on an owned tool) | **core_sample**, **excavator** | **pulverizer**, fragment_forge |
| Power | **blazing** (a blaze burner superheating) | ambrosium (a light in the Aether) | vibration_speaker | **fe_generator**, flux_gate |
| Store | **frogport** split into **packager** then frogport, stock_ticker | **freight** (a train loads at a station) | pack_upgrades (an advanced backpack upgrade) | → **network** from Ender Dragon, autocraft |
| Move | balloon, hover_pack | **rails** made required (a scheduled train) | wall_jump (Agility 40 with a wall kick) | **catenary** made required, ion_thruster |
| Magic | **apparatus** (the enchanting apparatus) | **servant** (a Goety servant; → also stays in Dark Arts as its trade step) | **eldritch** (an eldritch spell learned) | **certus** kept, charged_certus |
| Fight | **temper** (a tempered steel blade) | **trait_metal** (a cobalt or manyullyn head) | hushed *(exists)*, cinderite kept | starsteel *(exists)*, sun_spirit kept |
| Explore | → **nether** from Slag Regent, undergarden, → twilight | → **aether** from Warden, aether_dungeons, valkyrie_queen | **deep_dark** kept, sculk_radar | **otherside** made required, lost_castle, demon_realm |

| Pillar | Act 8 Ender Dragon | Act 9 Above the Sky | Act 10 The Hollow Star |
| --- | --- | --- | --- |
| Survive | **beacon** kept, lead_lining *(exists until wired)* | hermetic_seal *(exists until wired)* | one node per Reach hazard answered *(exists)* |
| Settle | airship kept as a home (`room` hint aboard) | moon_home *(exists)* | one node per resident rescued *(exists)* |
| Build | **schematicannon_network** (printing from ME) | **factory_building** | one per Reach rule *(exists)* |
| Make | **arc_furnace** (titanium) | carbide *(exists)* | one per Reach exotic alloy *(exists)* |
| Power | reactor kept *(exists until wired)* | **star_radar** kept, nebula_condenser | **pyrrhium_coil** *(exists)* |
| Store | **ender_chest**, shulker | **spatial** split into cell and port, quantum_ring | **nullium_bin** *(exists)* |
| Move | **levitite** (a floating craft) | **rocket**, orbit, moon kept | gearward_ride *(exists)* |
| Magic | **ender_school** (an ender spell), source_jar_link | implant split per implant *(exists)* | one focus per Reach *(exists)* |
| Fight | gaia_guardian (→ also in Botany), void_worm → from Above the Sky | the three war engines kept | the four Reach bosses kept |
| Explore | **eyes** kept, outer_end → from Above the Sky | asteroid_mission | **one node per Reach entered** *(exists)* |

That takes Acts 4-9 from 4-8 required nodes to about 10-12 each, and Act 10 to 4 Reaches x 5 nodes plus the boss. Every
proposed id still needs `check_ids.py` to clear (each item a live ledger row at or before its act).

## Trade tabs as ladders (proposed)

Each trade gets a node at every act its trade opens a verb, from the ladder and the trade's skill
([skills-30.md](../skills-30.md)). Targets, one node per verb:

| Tab | Today | Proposed reach | Steps it gains (examples) |
| --- | --- | --- | --- |
| Kitchen | 7 | Acts 0-9, ~16 | pot, stove, salt, smoker, keg, feast, spice mix, machine kitchen, far cuisine, Aether dishes, freeze-dried rations, space food |
| Fields | 6 | Acts 0-7, ~12 | sown, irrigation, greenhouse, crop breeding, Aether crops, essence seeds |
| Apiary | 3 | Acts 1-6, ~8 | wild bee, skep, apiary, first hybrid, frame, mellarium, a Nether or Aether bee |
| Critters | 6 | Acts 0-8, ~12 | jarred bug, terrarium, tamed companion, bred pair, moa, sniffer, a dragon egg kept |
| Fishing | 2 | Acts 0-9, ~10 | rod, bait, net or trap, each water (river, sea, cave, lava, Aether, Otherside), a trophy fish |
| Alchemy | 5 | Acts 0-9, ~14 | one node per brew family (the brews are wanted in quantity), chemist's bench, first element, distillation |
| Spellcraft | 3 | Acts 1-9, ~10 | one per school opened (scroll, tome, each school), ward ring, circle |
| Glyphcraft | 5 | Acts 3-8, ~9 | novice, apprentice, archmage book, a ritual, a familiar |
| Botany | 7 | Acts 0-8, ~10 | apothecary, mana pool, runes, terrasteel, elementium, Gaia |
| Dark Arts | 5 | Acts 2-8, ~9 | servant, cursed focus, blood altar tiers |
| Library | 3 | Acts 1-8, ~7 | library, apparatus, liquid resonance, blaze enchanter |
| Commons | 6 | Acts 1-9, ~10 | market, deed, charter, each resident moved in, rail-linked town |

That is roughly 130 trade nodes instead of 58 (#1409, 2026-12-09: the twelve tabs now hold 133, each at its verb's act, ids checked against the ledger), nearly all optional to the acts (trade tabs never feed act opening).

## Order of work

1. **Splits** (small, #1406, done 2026-12-01): the five two-verb bundles split; the planned moves were dropped (see
   the rules: nothing was misplaced).
2. **Act tabs 2-7** (medium, one lane, #1407): the table above, Acts 2-3 raised to 15, ids checked against the ledger.
3. **Act tabs 8-10** (medium, one lane, #1408): mostly `exists`-keyed; Act 10 waits on the Reach item ids.
4. **Trade tabs** (medium, #1409 for the twelve, #1411 for the nine new; two lanes: food-and-fields, magic-and-critters).
5. **Pillar-coverage check** in `gen.py` (small, #1410, done 2026-12-01): an act tab missing a node for a built or
   wired ladder cell, or with fewer than 15 required nodes, fails unless its `gaps` says why; nodes carry a `pillar`.
   Four trade nodes moved to the act their step opens at the same time: Fields' `seed_crop` (Act 8, the star),
   Critters' `moa` (Act 6, the Aether's lock), Kitchen's `far_cuisine` (Act 5, the Descent; its End dishes are the
   new `end_cuisine`, Act 9) and Alchemy's `cauldron` (Act 0, the clay cauldron; `flask` keeps Act 1).
6. **Boot check** at the next boot (#1251): the new required nodes fire.

At most four lanes at once (the fan-out cap).
