# Acts 1-3 node maps: the Tolling Ring, Shards and Steam, First Spark (2026-12-01)

Ian, 2026-12-01: "let's deepen Acts 0 - 3". Landfall ([act-0-landfall.md](act-0-landfall.md)) had 16 required and
18 optional nodes; the next three act tabs had only 4-6 required nodes each before their boss, so an act could turn
on a handful of crafts while most of what the act's ladder cells ([ladder.md](../ladder.md)) build went unrecorded.
This pass gives each act Landfall's depth from content already in the pack: no new items, mechanics or hint
triggers. Sources: `tools/advancements/tabs/{tolling_ring,shards_and_steam,first_spark}.json`.

| Tab | Before | After |
| --- | --- | --- |
| Landfall (Act 0) | 16 required, 18 optional | 16 required, 19 optional (`dressed`) |
| The Tolling Ring (Act 1) | 4 required, 13 optional | 10 required, 17 optional |
| Shards and Steam (Act 2) | 5 required, 6 optional | 8 required, 10 optional |
| First Spark (Act 3) | 6 required, 5 optional | 9 required, 8 optional |

## The rules this pass followed

- **Act tabs carry the act's spine; trade tabs carry the trades.** Each act's required nodes come from its ladder
  cells for Make, Power, Store, Move, Build, Explore and Fight. Survive (the stove, the feast), Settle (the charter,
  the deed, the mellarium) and most of Magic (scrolls, tomes, glyphs) are already nodes in the Kitchen, Commons,
  Apiary, Spellcraft and Glyphcraft tabs, so the act tabs don't repeat them: one verb, one node, one toast.
- **Required means every player can do it alone.** Nothing required depends on a shared, one-per-town act (placing
  the charter): a friend's town still lets you carry on.
- **Strands, not a sequence.** Landfall is `sequence: true` because the first hour is one road. From Act 1 the
  player runs several strands at once, so these tabs keep free order: each strand has a head (goal frame) hanging
  from the root, tasks under it, and the boss node's `after` names every required node.
- **Optional nodes are things to stumble on or go looking for**: side bosses, structures (hidden until found),
  workshop extras. Each names one verb.
- Every id is a live ledger row at or before the tab's act (`check_ids.py`: 0 problems, 0 act warnings).

## Act 1: The Tolling Ring

| Strand | Head | Required tasks | Optional |
| --- | --- | --- | --- |
| Hot heat (Power 1, Fight 1) | **heat**: coke oven, coal coke | fireclay, smeltery (iron) | cast iron (`coke`), blast, retort, first_gun |
| Rotation (Make 1) | **press**: press, mixer, brass | crushing, wire (rolling mill) | fan, pipes, schematic, survey |
| The road (Move 1, Build 1) | **cart**: a supply cart | concrete | horse_crank, backpack, chisel, brush |
| Anywhere | | | treasure_map, tavern, socket, meteor, nightlace (hidden) |
| The boss | **night_bells** (the fork, after smeltery, crushing, wire, concrete), then **ring_falls** | | |

```mermaid
flowchart LR
  heat{{Hot enough for iron}} --> fireclay[Fireclay] --> smeltery{{A proper smeltery}}
  press{{Press and mixer}} --> crushing[Crushed ore]
  press --> wire[Drawn thin]
  cart{{On the road}} --> concrete[Poured stone]
  smeltery & crushing & wire & concrete --> night_bells[Bells at night] --> ring((The Ring falls))
  smeltery -.-> coke[Cast iron]:::side
  smeltery -.-> blast[A hotter hearth]:::side
  smeltery -.-> retort[Distilled]:::side
  smeltery -.-> gun[Powder and shot]:::side
  press -.-> fan[Wind through the works]:::side
  press -.-> pipes[Pipes and pumps]:::side
  press -.-> schematic[Built from a plan]:::side
  press -.-> survey[Measured ground]:::side
  cart -.-> crank[Horsepower]:::side
  cart -.-> backpack[On my back]:::side
  cart -.-> brush[Brushed clean]:::side
  concrete -.-> chisel[A finer edge]:::side
  classDef side stroke-dasharray: 4 3,color:#888
```

New nodes: `heat`, `fireclay`, `wire`, `cart`, `concrete` (required); `fan`, `chisel`, `brush`, `treasure_map`,
`tavern` (optional). `crushing` became required. `coke` now asks only for cast iron (coke itself is `heat`).

## Act 2: Shards and Steam

| Strand | Head | Required tasks | Optional |
| --- | --- | --- | --- |
| Steam (Power 2, Store 2) | **bellbronze** | precision, steam, arm | battery, resonance |
| Grey metals (Make 2, Build 2) | **bellbronze** | grey_metals | cupel, printer |
| The caves (Explore 2, Move 2) | **deep_map**: a cave map, then any Alex's Caves biome | | cave_biomes (hidden), flight |
| The sea | **heart_of_the_sea** | | |
| Anywhere | | | ancient_guardian, raid, graft, gravebell (hidden) |
| The boss | **matriarch** (after steam, arm, grey_metals, heart_of_the_sea, deep_map) | | |

New nodes: `precision`, `arm`, `deep_map` (required); `battery`, `printer`, `flight`, `ancient_guardian` (optional).
`cave_biomes` now hangs from `deep_map`.

## Act 3: First Spark

| Strand | Head | Required tasks | Optional |
| --- | --- | --- | --- |
| The spark (Power 3, Build 3, Make 3) | **spark**: capacitor, LV connector | bronze, facade, computer | wiring, overhead, diesel |
| Storage (Store 3) | **drawers** | | |
| Afield (Move 3, Explore 3, Fight 3) | **wheels** (required) | | cannon, magnet, frozen_sea (hidden) |
| The sea | **monument** (three elder guardians) | | |
| Anywhere | | | cumulonimbus, brood_mother (hidden) |
| The boss | **mossback** (after spark, drawers, monument, bronze, facade, computer, wheels) | | |

New nodes: `facade` (required); `overhead`, `magnet`, `frozen_sea`, `cumulonimbus`, `brood_mother` (optional).
`computer` and `wheels` became required.

## Not done here

- **Fight 3's amethyst broadhead** and **Magic 1-2's wired cells** (ladder ○/◐) are owed code or art, not nodes;
  they get nodes once they exist.
- **Act 2's Dissonance** (Discord Hearts, #13) is unbuilt; when its items register, a required `exists`-keyed node
  for the third heart goes before `matriarch`.
- Mineshafts and Create ruins have no node: their structure ids weren't confirmed, and a wrong id in a raw
  `location` criterion fails silently. A follow-up can add them once checked in game (#1251's boot).
