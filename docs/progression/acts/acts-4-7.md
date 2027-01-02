# Acts 4-7: every pillar moves, fifteen steps to a boss (2026-12-01)

Ian, 2026-12-01: "Acts shouldn't just be combat, but represent progression in most, if not all, of the pillars", then:
Acts 2-10 turn on 15 or more required nodes each ([granular-plan.md](granular-plan.md), #1376, #1407). Acts 0-3 are in
[acts-1-3.md](acts-1-3.md), Acts 8-10 in [acts-8-10.md](acts-8-10.md). Everything here uses content already in the
pack: no new items, mechanics or hint triggers, and no gate reads a node (record only).
Sources: `tools/advancements/tabs/{foundry_keeper,slag_regent,warden,wither}.json`.

| Tab | Nodes | Required | Optional | Keyed on unbuilt content | Was (this morning) |
| --- | --- | --- | --- | --- | --- |
| The Foundry Keeper (Act 4) | 20 | 15 | 5 | 1 (`gearwork_heart`, the Mossback's drop) | 8 nodes, 4 required |
| Heat and Storm (Act 5) | 23 | 15 | 8 | 0 | 13 / 5 |
| The Warden (Act 6) | 20 | 15 | 5 | 0 | 8 / 4 |
| The Wither (Act 7) | 19 | 15 | 4 | 0 | 10 / 4 |

Every required node but the Gearwork Heart is live today: its item, block, mob or place is in the jars and has a live
ledger row at or before the tab's act (`check_ids.py`: 0 problems, 0 act warnings).

**Parties (2026-12-16).** Every boss key a later step asks each player to hold drops once per fighter
(`exile_frontier:fighters` rolls): the Gearwork Heart, the Tuned Core, the Splinter Core, the Regent's Ember, the
Orrery Gimbal, the Keeper's cast keys and the Heart of the Deep. `warden_falls` asks for the Heart of the Deep as well
as the kill, so a shrieker's Warden (no Heart) doesn't close Act 6. The Twilight Forest's gate markers
(`twilightforest:exile/keeper_slain`, `warden_slain`, `wither_slain`, written by
`tools/progression/generators/twilight/gen_data.py`) read the boss nodes, whose `exile_core:slain` credits everyone
near the kill, not vanilla's killer-only `player_killed_entity`. The Warden and the Wither keep vanilla's 500 and 300
health; `yardstick.md` now lists them, far under Act 6 and 7's windows, until the call on late-boss length.

## Which tab a step sits in

An act tab runs from the last boss's drop to its own boss, so a node sits in the tab where the step can first be
done, which is often one tab after the ladder cell that names it. The ladder's act N cell says what the act-N boss
opens; the tab for act N ends on that boss.

| Opened by | So its steps sit in | Steps |
| --- | --- | --- |
| The Keeper's fall (the Descent, Scorchsteel) | Act 5, Heat and Storm | the Nether, far cuisine, Blazing heat, the foundry, cobalt, the Twilight Forest |
| The Gale Orrery's fall (the Aether's lock) | Act 6, The Warden | the Aether, icestone, ambrosium, skyroot, zanite, the moa |
| The Warden's Heart of the Deep | Act 7, The Wither | the Otherside |
| The Wither's Nether Star | Act 8, The Ender Dragon | the Ritual Cairn aura, the ME controller, the infusion altar (essence seeds) |

A step that needs only the act's station and materials stays in its own act's tab: steel, the Undergarden
(the Descent), the packager, core samples, Oritech's machines.

## Pillars by act

**Bold** is required, plain is optional, *(hidden)* shows only once found. The boss is always the last required node:
its `after` lists every other required node of the tab.

| Pillar | Act 4 Foundry Keeper | Act 5 Heat and Storm | Act 6 Warden | Act 7 Wither |
| --- | --- | --- | --- | --- |
| Survive | **under_table** (an Undergarden dish) | **far_cuisine** (a Nether dish), storm_night | **icestone_room** | none (see below) |
| Settle | stoneborn (regalium, their barter crystal) | none (see below) | none (see below) | none (see below) |
| Build | **blast_proof, turtle** | **fireproof** (crimson or warped planks) | **skyroot, soundproof** | **asphalt**, radiance |
| Make | **steel, obsidian**, manasteel | **foundry, netherite** | **core_sample, excavator** | **current, refinery, silicon, processor, extruder** |
| Power | **pylons** | **blazing** (a blaze cake) | **ambrosium**, sculk_radar | **laser, diesel_engine** |
| Store | **packager, frogport**, stock_ticker | **timetable** (a train schedule) | none (see below) | **fluix** |
| Move | **hover_pack**, balloon | **rails** | moa | **catenary** |
| Magic | **apparatus** | **apprentice**, servant | **eldritch, echo_shelf** | **certus**, legendary_ink |
| Fight | **gearwork_heart, froststeel, keeper**, wroughtnaut *(hidden)* | **scorchsteel, cobalt, kindled, regent, lens, orrery**, manyullyn, dead_king, naga, forgotten_guardian *(hidden)* | **cinderite, gimbal, zanite, warden_falls**, gravitite, aether_dungeons, valkyrie_queen | **heart_of_the_deep, three_skulls, wither_falls**, sun_spirit |
| Explore | **sealed_door**, **undergarden** | **nether**, fortress, twilight | **deep_dark, echo_shards, aether** | **otherside**, lost_castle *(hidden)* |

### Pillars without a node, and why

`gen.py` checks this table (#1410). Every node of an act tab names its `pillar`, and a tab must have a node in every
pillar whose ladder cell is built or wired at its act, and fifteen required nodes. A tab that falls short says why in
its `gaps` (`{"settle": "why"}`, or `"required"` for the count), and a gap that stops being true fails the check too,
so the list below cannot go stale. The gaps the tabs carry today are Settle in Act 5, Store in Act 6, and Survive and
Settle in Act 7. A cell that is only designed asks for nothing yet (Act 6's Settle and Survive, Act 7's Fight), and
an optional node counts (Act 6's Move).

- **Settle, Acts 5-7.** Act 5's cell is rail-linked towns, wired (#29): Commons has the train link, but nothing reports
  it to a player, so the Commons tab's `rail_town` (two stations placed) is all a criterion can read, and that is the
  same evidence as `rails`. Act 6's is the Delver (#1074), designed: residents are kept as town flags, with no item or
  hint to key a node on. Act 7's is essence seeds, whose infusion altar takes a Nether Star, so the node is Act 8's
  (`ender_dragon/essence_seeds`).
- **Survive, Act 7.** The ear-cups (#1079) are designed and have no item; the Cairn aura needs the star and is Act 8's.
- **Store, Act 6.** The ladder's cell is the advanced backpack upgrades, which were cut on 2026-12-01 (#1369,
  `storage.csv`): the base upgrades (Act 1) do their work. Nothing else new is stored at Act 6.
- **Move, Act 6** is optional only: the moa is a long hatch, and wall jumps (#933) are wired with nothing to key on.

### Fight, and what a criterion can read

A Tinkers trait or modifier is a component on a tool, which the match grammar cannot read, so Fight's steps are the
things a player can hold or kill: the act metal as an ingot (froststeel, cobalt, zanite, the boss metals), the alloy
out of the foundry (manyullyn), and the kills. Temper steel at any Smithing level. For a safe
straw temper in a harsh bath, cool the steel into the lower half of the straw band. At Smithing 45 the safe
window extends to working heat. The temper is a property of the part. Hushed (#1073) and starsteel (#934) are designed.

## Act 4: The Foundry Keeper, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| Steel | **steel** | obsidian, blast_proof | |
| Below | **undergarden** (after the Keeper: the Descent, #1573) | under_table, froststeel | stoneborn |
| The works | **packager** | frogport, pylons, turtle | stock_ticker |
| The air | **hover_pack** | | balloon |
| The core | **apparatus** | | manasteel |
| The boss | **sealed_door**, **keeper** | | wroughtnaut |

The Undergarden opens only through the Descent, which the Keeper's fall unlocks (the Catalyst portal was cut, #1573),
so its three required steps hang from `keeper` and follow it instead of sitting in its `after`; Act 5 opens once
they are done. `sealed_door` is shown, not hidden: the Wayfinder never names a hidden node, and the walk stalled on it
(#1895).

## Act 5: Heat and Storm, by strand

Two bosses close the act. Each waits on every required step and its own summoner.

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| The Nether | **nether** | far_cuisine, blazing, fireproof, apprentice | fortress |
| The foundry | **foundry** | cobalt, netherite | manyullyn |
| The line | **rails** | timetable | |
| Dusk and the dead | | | twilight, naga, servant, dead_king, forgotten_guardian |
| The bosses | **kindled**, **regent**; **lens**, **orrery** | | storm_night |

`servant` (Goety's Dark Wand, the ladder's Magic headline) is optional: Summoning is one road of several and the wand
is a ritual chain. The required Magic step is the apprentice's book, the next page of Act 3's `novice`.

## Act 6: The Warden, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| The deep | **deep_dark** | echo_shards, soundproof, eldritch, echo_shelf | sculk_radar |
| The sky | **aether** (from the gimbal) | icestone_room, ambrosium, skyroot, zanite | gravitite, moa, aether_dungeons, valkyrie_queen |
| The vein | **core_sample** (from cinderite) | excavator | rich_ground (the resource scanner reads richness at Mining 45, #2370) |
| The boss | **warden_falls** | | |

`deep_dark` was one node asking for the biome and an echo shard; it is two now (reach the dark; open the city's chests).

## Act 7: The Wither, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| Crystal | **certus** | fluix | legendary_ink |
| Current | **current** | laser, silicon, processor, catenary | |
| Oil | **refinery** (from current) | asphalt, diesel_engine | |
| Without end | **extruder** | | radiance |
| Beyond | **otherside** | | lost_castle, sun_spirit |
| The boss | **three_skulls**, **wither_falls** | | |

`certus` was one node asking for certus and fluix; fluix is its own node now (Store's step: the network's wire, before
the star lets the network run). Power's step is the Enderic Laser, the third grid: Oritech's fuel generators, pipes
and batteries were cut on 2026-12-01 (`late-tech.csv`), so the ladder's "generate FE without rotation" has no content.

## The rules this pass followed

- The rules of [acts-1-3.md](acts-1-3.md): every pillar the act builds gets a node, required when one player can do it
  alone and it is not a long chain, one verb per node, free-order strands, places found by `location`.
- **Places by the jar's id.** YUNG's fortress and stronghold replace vanilla's, so `fortress` asks for either fortress
  and `stronghold` (Act 8) for `#minecraft:eye_of_ender_located`.
- **A torch is held, not placed.** A wall torch places under another id, so `ambrosium` asks for the torch carried.

## Not done here

- **Settle 5-7, Survive 7, Store 6**: see above; each waits on an issue (#29, #1074, #1079) or was cut.
- **The sorcerer blaze burner** (Source as heat, Act 7) has no node: it is made by using a source engine on a burner,
  which neither `place` nor `craft` sees.
- Everything here is checked against the jars and the ledger only; #1251's boot confirms the criteria fire.

## Research capstones (Space Elevator batches, #3258)

Each act's research tree (`tools/progression/generators/research/research.json`) ends on a large-batch capstone requiring every technology of that act; it unlocks world-wide automation patterns (never skipping a boss, #22 rule 4):

| Act | Capstone | Batch | Kits per unit | Unlocks (world-wide patterns) |
| --- | --- | --- | --- | --- |
| 4 | `exile:act4/foundry_charter` (Foundry Charter) | 750 | Foundry Kit + Gearwork Kit | `create:packager`, `create:package_frogport`, `create:stock_ticker` |
| 5 | `exile:act5/blazing_protocol` (Blazing Protocol) | 1,000 | Foundry Kit + Gearwork Kit | `create:railway_casing`, `create:track_station`, `create:schedule` |
| 6 | `exile:act6/deep_prospectus` (Deep Prospectus) | 1,250 | Echo Kit + Foundry Kit | `manifold:container`, `minetorio:roboport`, `immersiveengineering:excavator` |
| 7 | `exile:act7/resonance_array` (Resonance Array) | 1,500 | Star Kit + Echo Kit | `manifold:machine`, `manifold:grid_interface`, `ae2:pattern_encoding_terminal`, `oritech:assembler_block` |
