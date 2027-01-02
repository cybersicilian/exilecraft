# Master list: systems, test criteria, balance criteria

Every system in the pack and every part of every mod, with how to test it and what to balance it against. Started
2026-12-04 (Ian: "a master list of systems and testing criteria and balancing criteria including minutia concerning
progression"; "each individual part of each individual mod").

## Two halves

- **[mods/](mods/README.md): every part of every mod, generated.** One page per mod in the ledger (326 mods,
  23,903 parts): its matrix subsystems, where the ladder and problems.json cite it, the GameTests that cover it, its
  balance flags, and every part (grouped where act, gate, station, skill, change and mechanism agree) with the test
  criterion its change word implies. Regenerate with `python3 tools/progression/master_list.py`; `--check` fails when
  the pages are stale. Edit the ledger, matrix, ladder or problems.json, never the pages.
- **[systems/](systems/): the systems that cut across mods, by hand.** Each section gives where it lives (code,
  data, docs), its automated checks, test criteria, balance numbers with their file and line, and where it sits in
  progression.

| Page | Covers |
|---|---|
| [progression.md](systems/progression.md) | acts, bosses, advancements, the ladder (110 cells), pacing, world pace, matrix, weave, problem register, reach and wield rules, station ladders, power, heat, storage, finite world, material roles, gems, dyes |
| [combat.md](systems/combat.md) | boss framework and every boss, archetypes, combat XP, resistances, stealth, gear, forging grades, guns, turrets, explosives, implants, mobs, invasions, command, body, sickness, death |
| [character.md](systems/character.md) | skills, XP curve, character level 999, draft, attributes, feats, perks, superskills, passives, species, classes, meals, home, money, shops, town economy |
| [making.md](systems/making.md) | Act 0 by hand, stumps and benches, big grids, recipe rules, clay and kilns, fire, crucible, blast furnace, smithing, workshops, chemistry, alchemy, cooking, spoilage, beverages, gems, dyes, explosives, factories, wires, automata, station workers, storage, automation mods, genomics, gathering, husbandry |
| [ui.md](systems/ui.md) | the feedback rule, WorldBoards, process cards, the Ledger, the look-at panel, HUD and Dusk UI, creation sheet, sprites, sound and scenes |
| [world.md](systems/world.md) | globe, layers, rings, biomes, ores, drainage, water, Welkin, sky, seasons, calendar, weather, structures, geography, map, roads, trees, migrants, portals, the Wake; performance and memory |
| [society.md](systems/society.md) | SpacetimeDB sim, Manifold, lore, Exile AI, Skald, conlang, names, settlements, townsfolk, merchants, economy, homes, companies, characters, factions, capitals, realms, crime, watching, quests, invasions |
| [testing.md](systems/testing.md) | CI, local checks, JUnit, GameTests, the game slot, boot test, Lens tours, performance, creative kits, what nothing covers |

## The progression map (canvas)

The acts x pillars grid is a Composite Office board Ian can sketch on: [Exilecraft: progression
canvas](http://127.0.0.1:8765/open?route=office%2Fo-d20d36a4bfc6). The grid as a page: [docs/progression/canvas/README.md](../progression/canvas/README.md); how to draw on it
and have a sketch carried out: [HOWTO.md](../progression/canvas/HOWTO.md).

## How to use it

- **Testing a system:** its section's "Checks" are what exists; "Test criteria" are what a playthrough or a new test
  must show; [testing.md](systems/testing.md) § 10 lists what nothing automated covers.
- **Balancing:** the numbers in each section are the current values with their source line; the per-mod pages flag a
  part whose practice rating exceeds the next act's default, a part made at a station that arrives later, a part placed
  before its mod's first subsystem, and a hook with no issue.
- Follow [Production and Practice](../progression/README.md#production-and-practice) when reading the tables.
  The gate describes required equipment, materials or world progress. The trade and practice rating describe
  training. Test a fitted station with a level 1 visitor and a veteran.

## Cross-cutting findings (2026-12-04)

Each has an issue; the system pages hold the detail.

| Finding | Issue |
|---|---|
| The monster-level health and damage curve (`Scaling.monsterMultiplier`) is applied nowhere | #2250 |
| Station and part acts disagree (workbench 0 vs 1 flags 255 parts; engineering bench, wires, Resonance cell, Cook's Table, rod holder, storehouse controller, alternator) | #2251 |
| Character rules vs docs: branch levels, flaw buy-off, `perk_budget.py`, draft pool short by 756 | #2252 |
| Town reserve `500 x level^2` against a 999 level cap | #2253 |
| Boss HP convention (solo vs four), stale Act 9 names, `boss_fights` tag and shares | #2254 |
| No DPS or time-to-kill ladder | #2255 |
| CI runs no JUnit, `cargo test` or generator checks | #2256 |
| Docs out of step with the tree (big-grid counts, diegetics-map tests, Stockpiles sizes, sea-share target, closed issues cited as open, missing `docs/exile-scp.md`) | #2258 |
| 146 hook rows cite no issue | #2260 |
| Wield levels have no source for Tinkers or gun gear | #241 |
| Recipes ledgered before their reagent's act | #1652 |
| Unpaid XP verbs (wires, factory ports, stall deals, irrigation) | #2145 |
| Act 0's first hour never played | #164 |
| Hand-worked systems with no automated test | #2147 |
| Canvas in Modlab | #2249 |

Not verified: nothing was booted for this list; figures come from code, data and docs as they stood on 2026-12-04.
