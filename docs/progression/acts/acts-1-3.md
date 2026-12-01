# Acts 0-3: every pillar moves in every act (2026-12-01)

Ian, 2026-12-01: "let's deepen Acts 0 - 3", then: "Acts shouldn't just be combat, but represent progression in most,
if not all, of the pillars." Each act tab now records a step in every pillar its ladder cells ([ladder.md](../ladder.md))
build, and most of those steps are required, so an act turns on a home, a kitchen, a trade, a brew and a journey as
well as a forge and a fight. Everything uses content already in the pack: no new items, mechanics or hint triggers.
Sources: `tools/advancements/tabs/{landfall,tolling_ring,shards_and_steam,first_spark}.json`; Act 0's own map is
[act-0-landfall.md](act-0-landfall.md).

| Tab | Required | Optional | Was (this morning) |
| --- | --- | --- | --- |
| Landfall (Act 0) | 20 | 19 | 16 / 18 |
| The Tolling Ring (Act 1) | 15 | 16 | 4 / 13 |
| Shards and Steam (Act 2) | 10 | 14 | 5 / 6 |
| First Spark (Act 3) | 11 | 12 | 6 / 5 |

## Pillars by act

**Bold** is required, plain is optional, *(hidden)* shows only once found. The boss is always the last required node.

| Pillar | Act 0 Landfall | Act 1 Tolling Ring | Act 2 Shards and Steam | Act 3 First Spark |
| --- | --- | --- | --- | --- |
| Survive | **first_night, fire, table**, bandage | **stove** | **feast** | **machine_kitchen** |
| Settle | **roof, sown** | **market** | deed | mellarium |
| Build | **roof**, shingles, furnished | **concrete**, chisel | printer | **facade** |
| Make | **edge, clay, copper**, mortar | **press, crushing, wire, smeltery**, cast iron | **grey_metals**, cupel | **computer**, magnet |
| Power | **charcoal, turning**, bellows, windmill | **heat, fireclay**, blast, horse_crank | **precision, steam**, battery, resonance | **spark**, wiring, overhead, diesel |
| Store | **keep** | **pipes** (tanks), backpack | **arm** | **drawers**, vault |
| Move | **glide**, ride | **cart** | flight | **wheels** |
| Magic | **petals**, hum, chemist | **brew** | **quicksilver**, tome | **novice** |
| Fight | **edge, bound, hunt**, spear, first_kill | **ring_falls**, first_gun, socket | **matriarch**, ancient_guardian, raid | **bronze, monument, mossback**, cannon, cumulonimbus, brood_mother |
| Explore | camp, lore, ruins *(hidden)* | **delve** (a mineshaft or dungeon), meteor, tavern, treasure_map *(hidden)* | **deep_map, heart_of_the_sea**, cave_biomes, islands, mage_tower *(hidden)* | frozen_sea, jungle_temple, magnetic *(hidden)* |

Act 0's Explore and Act 2-3's Settle stay optional on purpose: the first hour's ranging is the whole act, and an
outpost deed or a mellarium is a long chain (a friendly village with a Scribe; bee genetics) that shouldn't hold an
act. Act 2's Move (subterranodon flight) and Build (the bit printer) are optional for the same reason.

## The rules this pass followed

- **Every pillar the act's ladder builds gets a node in the act tab**, even where a trade tab (Kitchen, Commons,
  Apiary, Spellcraft, Glyphcraft) records the same craft. The act node asks for the act's step (Act 1's stove and
  pot, Act 2's feast, Act 3's machine kitchen); the trade tab keeps the trade's own depth.
- **Required means every player can do it alone.** `market` is any stall trade, in your own town or a friend's;
  nothing required needs the one-per-town charter.
- **Act 0 is one road** (`sequence: true`): `sown` and `petals` sit in the Camp stage before Charcoal, `dry` and
  `glide` became required, and the capstone waits on the paraglider. **Acts 1-3 are free-order strands**: each strand's
  head hangs from the root, and the boss's `after` (or the fork's, in Act 1) lists every required node.
- **Structures are found by `location`** on ids read from the mod jars (2026-12-01): `#bettermineshafts:better_mineshafts`,
  YUNG's four overworld dungeons, the eleven `nova_structures:tavern_*`, fifteen `create_ltab` ruins, Spawn's islands,
  Iron's Spellbooks' towers and forts, `betterjungletemples:jungle_temple`.
- Every item id is a live ledger row at or before the tab's act (`check_ids.py`: 0 problems, 0 act warnings).

## Act 1: The Tolling Ring, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| Hot heat | **heat** (coke oven, coke) | fireclay, smeltery | cast iron (`coke`), blast, retort, first_gun |
| Rotation | **press** (press, mixer, brass) | crushing, wire, pipes | fan, schematic, survey |
| The road | **cart** | concrete | horse_crank, backpack, chisel, brush |
| Hearth and town | **stove** | market, brew | |
| Below | **delve** | | |
| The boss | **night_bells** (after every strand), **ring_falls** | | |

## Act 2: Shards and Steam, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| Steam | **bellbronze** | precision, steam, arm | battery, resonance |
| Grey metals | **bellbronze** | grey_metals, quicksilver | cupel, printer, tome |
| The caves | **deep_map** | | cave_biomes, flight |
| The table | **feast** | | deed |
| The sea | **heart_of_the_sea** | | islands |
| The boss | **matriarch** | | ancient_guardian, raid, graft, gravebell, mage_tower |

## Act 3: First Spark, by strand

| Strand | Head | Required | Optional |
| --- | --- | --- | --- |
| The spark | **spark** | bronze, facade, computer | wiring, overhead, diesel |
| Storage | **drawers** | | vault |
| Afield | **wheels** | | cannon, magnet, magnetic, frozen_sea |
| Kitchen | **machine_kitchen** | | mellarium |
| Glyphs | **novice** | | |
| The sea | **monument** | | jungle_temple |
| The boss | **mossback** | | cumulonimbus, brood_mother |

## Not done here

- **Acts 4-10** need the same pillar pass ([#1376](https://github.com/cybersicilian/exilecraft/issues/1376)).
- **Fight 3's amethyst broadhead** and **Magic 1-2's Starglass and Shardglass foci** (ladder ○/◐) are owed code or
  art; they get nodes once they exist.
- **Act 2's Dissonance** (Discord Hearts, #13) is unbuilt; when its items register, a required `exists`-keyed node for
  the third heart goes before `matriarch`.
- Everything here is compile-checked only; #1372 confirms the new criteria fire at #1251's boot.
