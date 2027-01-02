# Progression: the plan from here (2026-12-05)

Umbrella: [#2291](https://github.com/cybersicilian/exilecraft/issues/2291). Ian, 2026-12-05: pace the progression content "throughout the 10 acts to tell the narrative of progression we want
to", with "a signature technological challenge" per act, each "a new type of challenge as well, not just 'get more
resources'". The signatures landed the same day ([signatures.md](../progression/signatures.md)). This plan orders what
is left so every act carries its own weight and its own story.

It builds on what exists, never beside it: the ledger (`docs/progression/ledger/*.csv`), the pacing overlay
(`pacing.json`, `tools/progression/pacing.py`), the ladder (`ladder/*.json`, `check_ladder.py`), the act tabs
(`tools/advancements/tabs/*.json`) and the design rules in [README.md](../progression/README.md) § "Rules every family
follows".

The whole roadmap now sits in [strategy.md](strategy.md), above this plan. Calls made there since: the Factory Gauge and
Redstone Requester move to Act 8 as the second road to recursion, with AE2's assembler and pattern provider (#2368);
the Satiscraftory scanner shows ore presence at Act 1 and richness at Act 6 (#2370); one belt, Create's (#2369); and
the pacing check counts verbs and families, not rows (#2371).

## Where it stands

`pacing.py report` and `check_ladder.py`, 2026-12-05. *Open cells* are ladder cells not yet built (designed or wired).

| Act | Age | Boss | Signature (kind) | Rows | Rows/level | Open cells |
|---|---|---|---|---|---|---|
| 0 | Copper | (Landfall) | water wheel (siting) | 1,372 | 343 | 0 |
| 1 | Brass | Tolling Ring | brass (combining) | 1,293 | 259 | magic: the Starglass gem item (#1528) |
| 2 | Silver | Splinter Matriarch | steam engine (balancing) | 1,104 | 221 | fight gems (#1517), magic: the Shardglass gem item (#1528) |
| 3 | Electric | Mossback Engine | overhead lines (transmission) | 1,080 | 154 | 0 (brews by machine, #1082, built 2026-12-06, unbooted) |
| 4 | Steel | Foundry Keeper | frogport (routing) | 879 | 110 | 0 |
| 5 | Alloy | Regent, Orrery | timetable (coordination) | 756 | 94 | settle: towns by rail (#29) |
| 6 | Echo | Warden | excavator (prospecting) | **325** | **41** | 0 (settle #1074, survive #1079 and store #1589 built or refilled 2026-12-06, unbooted) |
| 7 | Silicon | Wither | clean room (purity) | 428 | 48 | fight (#934), power (#1516) |
| 8 | Void | Ender Dragon | autocraft (recursion) | 545 | 54 | 0 |
| 9 | Orbital | Selenarch (Moon, #2290) | rocket (life support) | 350 | 35 | explore (#943), fight (#563), magic (#558), make (#1080), settle (#1075), survive (#942) |
| 10 | Starfire | the Reaches, Hollow Star | Starlit Lens (synthesis) | 136 | 5 | all ten but none built (#1081, #1076, #564, #558, #52, #448, #1074, #1077, #2284) |

Seven cells were marked unbuilt though their issues had closed with the code in the tree (broadhead, Hushed and
Displace traits #1073; the galena cupel #1078; wall jumps #933; reactor radiation #938). They were set to built on
2026-12-05; the table counts them built.

Three things stand out:

1. **The front is crowded.** Acts 0-3 hold 59% of live rows. Most of the excess is food (1,219 rows, 296 to 426 an
   act) and two mods: Kaleidoscope Cookery (108 at Act 2, 54 at Act 3), Garnished (127 at Act 3), Create Café (63 at
   Act 3), the Delights (Cultural, Expanded, Rustic, Fruits: 45 to 61 each at Act 2), and Better Fish Tanks (131 tank
   rows at Act 2). Ian, 2026-12-05: leave it ("let's not worry about that, let's just add more content"); the curve is
   evened from the back.
2. **Act 6 is a trough of missing content, not misplaced content**: almost nothing Echo Age leaks early, and three of
   its cells are open.
3. **Act 10 is unbuilt.** Nothing of the Reaches exists, and Ian sent their 29 Nov cards back for a full redraft
   (#2286), so the final act has its boss, its signature and no place to do them in.

## Done when

1. Every ladder cell from Act 1 to Act 9 is built or wired (`check_ladder.py`: 0 open below Act 10), and each act tab
   turns on 15 or more required nodes with plain how-to lines (#1408, #1895).
2. `pacing.py report` shows no act from 4 to 9 below half its neighbours' verbs per level (distinct things to do, so a
   family of more resources such as Mystical Agriculture's counts once, #2371), reached by adding content to the later
   acts, never by moving early rows.
3. The Reaches' redraft is approved (#2286), and one Reach is playable end to end on it.

## Order

Ian's calls of 2026-12-05 ([design-calls-acts-5-10.md](../progression/design-calls-acts-5-10.md)) set it: the open
cells of Acts 1-9 first, then the new content the Acts 5-10 plot kept, then Act 10 once its redraft is approved.

### 1. Close the Acts 1-9 cells (first)

Each is one issue, already written. Act order, so the soft curve fills from the front:

| Act | Pillar | Cell | Issue |
|---|---|---|---|
| 1-2 | Magic | Wands and staves replace the test wand (built 2026-12-05); left: the real Starglass and Shardglass gems | #736, #1528 |
| 2 | Fight | Corundum's seven other colours as socket gems, one verb each | #1517 |
| 3 | Magic | A brew repeated by machine: a recipe card in a Create basin. **Built 2026-12-06** (`alchemy/BasinBrews`, `BasinBrewsGameTest`), not compiled or booted | #1082 |
| 5 | Settle | Two towns joined by rail share cargo and migrants | #29 |
| 6 | Survive | ~~Sculk muffling and ear-cups~~ cut by Ian 2026-12-06; the cell is the Otherside's own hazards (sculk jaws, gloomy geysers, tendrils) | #1079 |
| 6 | Settle | The Delver, freed from the Ancient City, moves into a town (the first resident of the per-act pattern). **Built 2026-12-06** (`exile_frontier/delver`), not compiled or booted | #1074 |
| 6 | Store | The listening shelf: ask for an item, and the chest in range that holds it chimes and glows. **Built 2026-12-06** (`storage/nearby/ListeningShelfBlock`), not compiled or booted | #1589 |
| 7 | Fight | Starsteel gear draws its trait from the mana bar. **Built 2026-12-06** (Resonant, `exile_tinkers` `ResonantModifier`, `ResonantGameTest`; starsteel cast over a Nether Star), not compiled or booted | #934 |
| 7 | Power | The ruby rod as every laser's gain medium, sapphire glass as its window. **Blocked** on the gems themselves (#1517) and the lapidary wheel (#683): no ruby or sapphire exists yet | #1516 |
| 9 | all | One push: the Moon (#943), carbide and airframe (#1080), sealed rooms (#1075), the vacuum seal (#942), implants (#558), the three hangar engines with their own summons (#563), whose cores build the Stellar Cannon's frame; the Selenarch's Lodestar opens Act 10 (#2290) | |

Act 6 is the trough (41 rows per level against 94 and 48 beside it), so its three cells are the ones to watch in
`pacing.py report` as they land.

### 2. Add what the Acts 5-10 plot kept

- **A resident per act** (#13, #1074): one townsperson found in each act's place who moves in and sells or repairs
  that act's things. The Delver (Act 6) is first; the rest follow its code.
- **Invasions at Acts 5, 7, 8 and 9** (#2287): 5 and 7 exist (Cinder Host, Smog Night); add the Eclipse at Act 8 and a
  second-wave roster at Act 9. No hangar musters, no other sky events.
- **The Starwake** (#2288): Act 8's counter-biome spreading from the craters, on the Dissonance's spread code.
- **One place per act** (#2289, assigned 2026-12-10): Smokewater Hollows (5), the Outwash Plain (6), the Obsidian
  Flows (7), Titan's Rest (8) and Stonewood Barrens (9), each hosting its act's new content (docs/biomes.md § One
  place per act). The three unbuilt ones are #1663.

### 3. Act 10, after the redraft

The Reaches are redrafted first (#2286): themes, verbs, size and names, leaner than the 29 Nov cards, put to Ian as
options. Then one Reach as a thin vertical slice, then the rest on its code. The Starlit Lens (#2284) names Prismium and
Pyrrhium, so it is rewritten with the redraft; until then its node is `exists`-keyed and counts as met.

### 4. The tree follows the content

Every cell that lands gets its node in the same change (`gen.py --check`). As step 1 closes: Acts 8-10 to 15 required
(#1408), plain how-to lines for Acts 4-10 (#1895), trade tabs as full ladders (#1409, #1411).

## Not doing

- **Moving early content later** (the food audit, cuisines by region, fish tanks as decor). Ian: add content instead.
- From #533: a hazard rule for every act, meteor ore seeding, Resonant motes, Storm nights and other sky events but
  the Eclipse, hangar musters, residents' fish asks, citadel shields.

## Rules this plan keeps

- **Production and Practice.** Anyone can use a complete setup. Let precision, timing, materials and machinery carry the challenge. See [Rule 12](../progression/README.md#production-and-practice).
- **A new kind of problem per act.** No act's new content is "more of the last act"; it answers the act's signature
  kind ([signatures.md](../progression/signatures.md)).
- **Lean.** Each addition plugs into a system that exists; no new currencies, no XP or emerald rewards, one verb per
  piece.
- **Whole families.** A family lands whole for every material, or not at all.
