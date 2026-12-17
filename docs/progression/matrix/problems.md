# The compatibility matrix: Problems

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Problems

### Unplaced mods (9)

- `avaritia` (ledger family endgame)
- `brandonscore` (ledger family endgame)
- `codechickenlib` (ledger family endgame)
- `create_abyss` (ledger family vehicles)
- `create_high_seas` (ledger family vehicles)
- `create_submarine` (ledger family vehicles)
- `draconicevolution` (ledger family endgame)
- `hbm` (ledger family nuclear)
- `mcendgame` (ledger family endgame)

### Part links with no recipe (5)

- `createaddition:power` ← `alexscaves:tech`: scarlet and azure neodymium ingots: the magnets of the alternator and electric motor (material roles C6, #404) (createaddition:mechanical_crafting/alternator)
- `garnished:kitchen` ← `chemlib:elements`: salt (#c:dusts/sodium_chloride) (no recipe of the consumer takes a part of the supplier)
- `garnished:kitchen` ← `expandeddelight:crops`: peanuts, garnished and in the shining dish (no recipe of the consumer takes a part of the supplier)
- `complicated_bees:apiary` ← `chemlib:elements`: silver (stand-in for the Royal Comb) (no recipe of the consumer takes a part of the supplier)
- `complicated_bees:mellarium` ← `alloyed:alloys`: bronze plates (no recipe of the consumer takes a part of the supplier)

### Orphans (6)

- `terramity:side_bosses`: dead end: nothing takes from it and it is no leaf
- `exile_core:beam_work`: dead end: nothing takes from it and it is no leaf
- `exile_core:gas_wash_plant`: dead end: nothing takes from it and it is no leaf
- `exile_core:fusion_reactor`: dead end: nothing takes from it and it is no leaf
- `exile_command:town_growth`: dead end: nothing takes from it and it is no leaf
- `oritech:deep_drill`: dead end: nothing takes from it and it is no leaf

## Where everything sits

Subsystems per pillar and act.

| Pillar | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Survive | 33 | 15 | 7 | 5 | 2 | 2 |  |  | 1 | 1 |  |  |
| Settle | 25 | 11 | 7 | 1 | 1 |  |  |  |  | 1 |  |  |
| Build | 48 | 15 | 1 | 4 | 2 | 6 |  | 1 | 1 | 1 |  |  |
| Make | 12 | 17 | 2 | 5 | 7 | 1 | 3 | 7 | 3 | 4 |  |  |
| Power | 4 | 9 | 1 | 6 | 2 |  | 1 | 6 | 1 | 3 | 1 |  |
| Store | 6 | 2 |  | 5 | 2 |  | 1 | 3 | 1 | 2 |  |  |
| Move | 9 | 3 | 1 | 8 | 8 | 8 |  |  | 2 | 4 |  |  |
| Magic | 1 | 3 | 2 | 14 | 3 | 6 | 2 |  | 2 |  |  |  |
| Fight | 13 | 18 | 6 | 8 | 3 | 6 | 1 | 1 | 2 | 1 | 1 |  |
| Explore | 42 | 11 | 3 | 4 | 8 | 3 | 3 | 4 | 6 | 1 | 1 |  |

## Which family takes from which

Declared links between families (row takes from column).

| Takes from → | accessories | aether | ars | automata | bosses | botania | brewing | computers | create-core | create-power | decor | depths | exile | factory-sim | fauna | fishing | food | frameworks | gear | goety | guns | hunt | immersive-engineering | late-tech | letsdo | magic | materials | nature | nether | pastimes | quark | storage | twilight | undergarden | vanilla | vehicles | vitae | warfare | weathering |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| **accessories** | · |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |  |
| **aether** |  | · |  |  |  | 1 |  |  |  |  |  |  | 4 |  |  |  |  |  | 2 |  |  |  |  |  |  |  |  | 1 |  |  | 1 |  |  |  | 1 |  |  |  |  |
| **ars** |  |  | · |  | 2 | 2 |  |  | 3 |  |  |  | 5 |  |  |  |  |  | 1 |  |  |  |  |  |  | 1 | 3 |  |  |  |  | 3 |  |  | 2 |  |  |  |  |
| **automata** |  |  |  | · |  |  |  |  | 1 |  |  |  | 2 |  |  |  |  |  | 1 |  |  |  |  |  |  | 1 |  |  |  |  |  |  | 1 |  | 1 |  |  |  |  |
| **bosses** |  |  |  |  | · |  |  |  |  |  |  | 2 | 4 |  |  |  |  |  | 3 |  |  |  |  |  |  |  | 1 |  |  |  |  |  | 1 |  | 7 |  |  |  |  |
| **botania** |  |  | 2 |  | 1 | · |  |  | 1 |  |  |  | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  | 5 | 1 |  |  |  |  |  |  | 4 |  |  |  |  |
| **brewing** |  |  |  |  |  |  | · |  |  |  |  |  | 5 |  |  |  | 2 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |  |
| **computers** |  |  |  |  |  |  |  | · | 7 | 3 |  |  | 6 |  |  |  |  |  | 1 |  |  |  |  | 1 |  |  | 2 |  |  |  |  |  |  |  |  |  |  |  |  |
| **create-core** |  |  | 2 |  |  |  |  |  | · | 4 | 5 | 1 | 35 | 1 |  |  | 1 |  |  |  |  |  |  | 1 |  |  | 7 | 1 |  |  |  | 1 |  |  | 16 | 1 |  |  |  |
| **create-power** |  |  |  |  |  |  |  |  | 12 | · |  | 1 | 10 |  |  |  | 1 |  |  |  |  |  | 1 | 2 |  |  | 6 |  |  |  |  |  |  |  | 5 | 2 |  |  |  |
| **decor** |  |  |  |  |  | 1 |  |  | 21 | 1 | · | 1 | 24 |  | 1 |  | 1 |  | 3 | 1 |  |  |  |  | 2 |  | 2 |  |  |  | 3 |  |  |  | 56 |  |  |  |  |
| **depths** |  |  |  |  |  |  |  |  |  |  |  | · | 3 |  |  |  |  |  |  |  |  |  |  | 1 |  |  | 1 | 1 |  |  |  |  |  |  | 5 |  |  |  |  |
| **exile** |  |  |  | 1 | 9 | 2 |  |  | 6 | 5 | 16 | 6 | · |  | 28 | 3 | 8 |  | 8 | 1 |  |  |  | 10 | 6 | 2 | 7 | 5 |  |  | 5 | 1 | 5 | 2 | 13 |  | 1 |  |  |
| **factory-sim** |  |  |  |  |  |  |  |  | 9 | 5 |  |  | 16 | · |  |  |  |  | 1 |  |  |  |  | 3 |  |  | 8 |  |  |  |  | 2 |  |  | 6 |  |  |  |  |
| **fauna** |  |  |  |  | 10 |  |  |  |  |  |  |  | 5 |  | · |  | 3 |  | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 16 |  |  |  |  |
| **fishing** |  |  |  |  |  |  |  |  | 1 |  |  |  | 6 |  | 3 | · |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  | 5 |  |  |  |  |
| **food** |  |  |  |  | 1 |  | 1 |  | 11 |  |  | 3 | 74 |  | 8 |  | · |  | 2 | 3 |  |  |  |  | 2 | 1 | 5 | 12 |  |  | 1 |  | 2 |  | 32 |  |  |  |  |
| **frameworks** |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | · |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| **gear** |  |  |  |  | 8 |  |  |  | 3 | 1 |  |  | 21 |  | 2 |  |  |  | · |  |  |  |  |  |  |  | 3 | 1 |  |  |  |  | 2 |  | 9 | 1 |  |  |  |
| **goety** |  |  | 2 |  | 1 |  |  |  | 1 |  | 1 |  | 4 |  |  |  | 1 |  |  | · |  |  |  |  |  |  | 1 |  |  |  |  |  |  |  |  |  | 1 |  |  |
| **guns** |  |  |  |  |  |  |  |  | 2 |  |  |  | 6 |  |  |  |  |  | 1 |  | · |  |  |  |  |  | 4 |  |  |  |  |  |  |  | 2 |  |  |  |  |
| **hunt** |  |  |  |  | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | · |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| **immersive-engineering** |  |  |  |  |  |  |  |  | 1 | 3 |  |  | 6 |  |  |  |  |  |  |  |  |  | · |  |  |  | 3 |  |  |  |  |  |  |  | 1 |  |  |  |  |
| **late-tech** |  |  |  |  |  |  |  |  | 9 | 5 |  |  | 20 |  |  |  |  |  |  |  |  |  |  | · |  |  | 13 |  |  |  |  | 4 |  |  | 3 | 2 |  |  |  |
| **letsdo** |  |  |  |  |  |  | 1 |  | 3 |  |  |  | 24 |  |  |  | 8 |  |  |  |  |  |  |  | · |  | 1 |  |  |  |  |  |  |  | 15 |  |  |  |  |
| **magic** |  |  |  |  | 3 |  |  |  | 8 | 1 |  |  | 11 |  |  |  | 1 |  | 2 |  |  |  |  | 1 |  | · | 4 | 1 |  |  |  |  | 1 |  | 3 |  | 1 |  |  |
| **materials** |  |  |  |  |  |  |  |  | 7 |  |  |  | 13 |  | 1 |  | 1 |  | 3 |  |  |  | 1 | 1 |  |  | · |  |  |  | 1 |  |  |  | 2 | 1 |  |  |  |
| **nature** |  |  |  |  | 4 |  |  |  | 3 | 1 |  |  | 10 |  |  |  |  |  |  |  |  |  |  | 1 |  |  | 3 | · |  |  |  | 1 |  |  | 11 |  |  |  |  |
| **nether** |  |  |  |  | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | · |  |  |  |  |  |  |  |  |  |  |
| **pastimes** |  |  |  |  |  |  |  |  | 2 |  |  |  | 5 |  |  |  |  |  |  |  |  |  |  |  |  |  | 2 |  |  | · |  |  |  |  | 1 |  |  |  |  |
| **quark** |  |  |  |  |  |  |  |  | 1 |  |  |  | 4 |  | 5 |  |  |  |  |  |  |  |  |  |  |  | 1 | 2 |  |  | · |  |  |  | 24 |  |  |  |  |
| **storage** |  |  |  |  |  |  |  |  | 6 | 1 |  |  | 15 |  |  |  | 2 |  |  |  |  |  |  | 5 |  |  | 2 | 1 |  |  |  | · |  |  | 2 |  |  |  |  |
| **twilight** |  |  |  |  |  |  |  |  | 1 |  |  |  | 5 |  |  |  | 2 |  | 2 |  |  |  |  |  |  |  |  | 1 |  |  |  |  | · |  | 3 |  |  |  |  |
| **undergarden** |  |  |  |  |  | 1 |  |  |  |  |  |  | 1 |  |  |  |  |  | 1 |  |  |  |  |  |  |  |  | 1 |  |  |  |  |  | · |  |  |  |  |  |
| **vanilla** |  |  |  |  |  |  |  |  | 1 |  |  |  | 11 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 5 |  |  |  |  |  |  | · |  |  |  |  |
| **vehicles** |  |  |  |  | 2 |  |  |  | 24 | 2 | 1 |  | 44 |  |  |  | 1 |  | 3 |  |  |  |  | 4 |  |  | 7 |  |  |  | 1 |  | 2 |  | 10 | · |  |  |  |
| **vitae** |  |  | 3 |  |  | 1 |  |  | 1 |  |  |  | 2 |  |  |  |  |  | 1 |  |  |  |  |  |  | 1 | 1 |  |  |  |  | 2 |  |  |  |  | · |  |  |
| **warfare** |  |  |  |  |  |  |  |  | 1 | 1 |  |  | 2 |  |  |  |  |  |  |  |  |  |  | 1 |  |  | 2 |  |  |  |  |  |  |  | 1 | 1 |  | · |  |
| **weathering** |  |  |  |  |  |  |  |  |  |  | 3 |  | 5 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  | 1 |  | 1 |  | 8 |  |  |  | · |

Carriers: gate 420, material 383, part 304, place 179, hook 163, host 161, drop 86, power 71, fluid 20, carry 16, trade 11
