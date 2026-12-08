# Town, realm and defence systems: the master plan

**The goal (Ian, 2026-12-07).** "I'm not finding any settlements or anything?" → "Let's start building out all of
this content on top of the Millenaire work" → "Grab all the tickets pertaining to these systems, come up with an
extensive master plan that is suitably parallelized, and then start executing, maintaining comprehensive handoff
documents (that may exceed the typical limit) so I can pass it off to other agents seamlessly and with high fidelity."
When the first cut covered 60 issues: "(only 60? CK3, base defense, etc.?)". The scope is the whole stack a town lives
in: settlements and growth, defence, realms and the CK3 layer, factions, crime and law, the sim core and story,
economy, roads, districts and townsfolk.

This file is the entry point. It runs long on purpose (Ian asked for that). A cold agent reads § Pick it up cold,
then its lane's brief in [lanes/](lanes/), then works.

| File | What it holds | Kept up by |
|---|---|---|
| this README | Goal, system map, state, workstreams, critical path, contracts, rules, Ian's calls, progress log | Every agent that finishes work here |
| [lanes/*.md](lanes/) | Per lane: state with code paths, open issues in order with size and blockers, sub-lanes with file ownership, seams, Ian's calls, gotchas | The agent working the lane |
| [inventory/*.md](inventory/) | Every open issue per lane with kind, blockers (closed ones struck through) and done-when | Generated: `python3 tools/handoff/town_systems.py` (live from GitHub), never by hand |

## Pick it up cold (five steps)

1. Read `AGENTS.md` (monolith workflow: main checkout, no worktrees, **no Gradle builds unless Ian asks**, the game slot) and `HANDOFF.md` § Triage.
2. Run `python3 tools/handoff/town_systems.py` to refresh the inventory (it reads `gh`; add `--check` to see only what would change). Commit the regenerated files with your work.
3. Pick a workstream in § Workstreams. Take the first unclaimed item in its order from its lane brief. Claim it: comment "taking this" on the issue, and with Composite `fork_handoff claim=#N`.
4. Work only in the files your workstream owns (§ Workstreams). To change a shared contract (§ Shared contracts), say so in the issue first and change every reader in the same commit.
5. Land with `tools/git/land.py` (§ Working rules). Close or comment on the issue. Add a line to the lane brief's state and to § Progress log here. Re-run the inventory.

## System map

| System | Module and packages | Pure rules | Lane brief |
|---|---|---|---|
| Settlements, town growth (Millénaire) | Command `role/growth/` (`Blueprint(s)`, `TownGrowth`, `TownBuilds`, `BuildWork`, `Settlement*`, `TownPlan`, `CavernPiece`), `compat/CommonsTowns`; data `datapacks/exile-world/data/exile_command/{command_blueprints,command_town_layouts,worldgen}` | `rules/growth/VillageGrowth` | [settlements](lanes/settlements.md) |
| Towns (the base everything reads) | Commons `world/` (`SettlementData`, `DailyTick`, `TownspersonEntity`, `TownTalk`, `TownShop`, `TownLinks`, `RoadWorks`, `VillagerConversion`, `HiredHands`, `TownErrands`), `town/` (`Settlement`, `Townsperson`, `TownGround`, `Transport`, `PlaceNamer`) | `rules/world/*` | (no lane: shared base, see § Shared contracts) |
| Defence | Legends `raids/` (`invasion/`, `roles/`, `defence/`), Command `post/`, `order/`, `squad/`, `role/` (`work/`), Core `defense/` | `rules/defence/`, `rules/command/` | [defence](lanes/defence.md) |
| Realms, CK3 layer, factions | Legends `realm/` (`RealmSeasons`, `RealmCompanies`, `RealmCourts`, `RealmTrade`, `RealmRoads`, `toll/`), `factions/`; Commons `world/TownRealms` | `rules/realm/**` (Java) and `libs/exile-sim/rules/src/realm/**` (Rust), kept in step by goldens | [realms](lanes/realms.md) |
| Crime and law | Commons `law/`, `watch/`, `fence/`, `contraband/`, `pickpocket/`; Core `pickpocket/`, `lockpick/`, `api/CrimeAccess`; Legends `realm/law/`, `realm/toll/TollGate` | `rules/crime/`, `rules/pickpocket/` | [crime](lanes/crime.md) |
| Sim core, SpacetimeDB, story | `libs/exile-sim/{rules,module}` (Rust), `libs/exile-rules/.../sim/*` (the link), Core `exile_core/sim/`, Commons `EconomyLink`/`EconomySync`; Java `rules/story` (until Spacetime 4h) | Rust `econ/`, `realm/`, `story/`, `simcore/` | [sim](lanes/sim.md) |
| Economy, shops, merchants | Commons `economy/`, `world/TownShop`, `MarketStallBlock`, `TradePost`, `Caravans`; Legends `roads/Merchant*`, `emporium/`; Core `shop/` | `rules/economy/`; Rust `econ::` is the truth while linked | [economy](lanes/economy.md) |
| Roads and travel | Commons `world/TownLinks`, `RoadWorks`, `RoadNetwork`, `compat/ViaRomanaRoads`, `town/Transport`; coaches and caravans | `rules/world/FeederTree` | [travel and districts](lanes/travel-and-districts.md) |
| Districts, real work | Command `post/Zoning`, `client/LayerBar`, `role/work/*` | `rules/district/` | [travel and districts](lanes/travel-and-districts.md) |
| Townsfolk life and talk | Commons `TownTalk`, `TownspersonEntity`; Core `tongue/`, `ask/`; Legends `folk/`, `family/`, `reeve/`, `relief/`, `dead/` | — | [folk](lanes/folk.md) |

Paths are under `mods/<mod>/src/main/java/com/cybersicilian/<mod_package>/` and
`libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/`.

## State on 2026-12-07

Open issues in scope: **171 of 834** (see [inventory/index.md](inventory/index.md)). Nearly everything recent in this
stack is **written but not compiled**, because Ian's rule since 2026-12-05 is to land code unbuilt and test it later.
So the first wave is a build and boot window (§ Critical path, P0).

| Lane | One line |
|---|---|
| Settlements | **New today (7914b780, uncompiled)**: steadings, hamlets and hubs laid out at generation from the converted Millénaire layouts, founded as Commons towns on first load, growth carrying on from what stands; cavern steadings and hamlets in the deepslate with a spiral-stair mouth (#2661). Boot check #2697. Vanilla villages are off (#2698, 94a5d038) |
| Defence | Invasions, nightly bands, raider roles, the Command Post, orders, squads and turrets are written and mostly compiled; most GameTests never run (#1938 first). Aftermath, killing grounds, plan pieces, bombards and on-screen sieges are design only |
| Realms | The turn is compiled and golden-tested in Java and Rust. Orders from play (#2310) and siege results back into the sim are unwired. Spacetime 4g/4h will move or delete the Java realm and story packages |
| Crime | Rules tested; base law GameTested; perks and contraband uncompiled; toll and smuggling next (#1939, #1940) |
| Sim | Rust economy, factory and realm in the database; story director ported with goldens; migration chain #2319-#2327 and Spacetime 4b-4h ahead; Exile AI planned only |
| Economy | Unit-tested, mostly unseen in a world; while linked the database decides; market surfaces next (#1801, #2123) |
| Travel | Links, road works, coaches and caravans run; tamper, signal smoke and carts open |
| Districts | D0-D7 and D10 landed; D8 and D9 re-scoped onto Millénaire growth |
| Folk | The high-priority NPC push (#2282: tongues → voices → trades and shops → requests) has not started |

## Workstreams (run up to four sessions at once)

Ian's cap is about four lanes of fan-out, with every session in the one checkout on `main` (AGENTS.md: monolith; no
worktrees). The nine lanes group into four workstreams, each with its own files, so four sessions can run without
touching one another's code. Within a workstream, work in its lanes' order, one session at a time.

| Workstream | Lanes (sub-lanes) | Owns (only this workstream edits) | First items |
|---|---|---|---|
| **W1 World and towns** | Settlements (S-A, S-B, S-C, S-D), Travel, Districts | Command `role/growth/**`, `datapacks/exile-world/data/exile_command/worldgen/**`, command blueprints and layouts, `tools/millenaire/`, `rules/growth/`, `rules/district/`, Command `post/Zoning`; Commons `world/TownLinks`, `RoadWorks`, `RoadNetwork`, `compat/ViaRomanaRoads`, `town/Transport`; `docs/capitals.md`, `docs/cavern-towns.md` | #2661 site scoring (deep peoples wait on F-A), #2699, #1465, #1489, then #2662 |
| **W2 Defence** | Defence (D-A, D-B, D-C, D-D) | Legends `raids/**`, invasion data; Command `post/**` except `Zoning`, `order/**`, `squad/**`, `role/` except `growth/`, `client/` defence views; Core `defense/**`; `rules/defence/`, `rules/command/` | #1763, #1912, #1909, #1921 (code); #1938 when Ian builds |
| **W3 People and market** | Folk (F-A to F-D), Economy (E-A to E-C), Crime (C-B, C-C) | Commons `world/TownTalk`, `TownShop`, `MarketStallBlock`, `TownErrands`, `economy/**`, `law/**`, `watch/**`, `fence/**`, `contraband/**`; Core `tongue/**`, `ask/**`, `shop/**`; Legends `folk/**`, `family/**`, `reeve/**`, `relief/**`, `dead/**`, `roads/Merchant*`, `emporium/**`, `realm/law/**` | **#2277 tongues** (Ian's high priority), #1542, #2123, #1860 |
| **W4 Realm and sim** | Sim (M-A to M-D), Realms (R-A, R-B, R-C), Crime C-A (tolls) | `libs/exile-sim/**`, `libs/exile-rules/.../{sim,story,realm}/**`, Core `exile_core/sim/**`, Commons `EconomyLink`/`EconomySync`/`economy/WorldEconomy` (with W3 on `WorldEconomy`), Legends `realm/**` except `realm/law`, `factions/**` | #2319, #2320, #2321, #2312 (turn rules, one session), #2112 |

Two rules on top: (a) the **turn rules and goldens** (R-A) and the **Rust story port** (M-A) both rewrite fixtures
under `libs/exile-sim/rules/tests/`, so W4 runs them one after the other, never in two sessions; (b) a file named in two
workstreams (`WorldEconomy`, `TownLinks`) goes to whichever claims it first in the issue, and the other waits.

**Subagents.** Inside a session, use subagents only to read and research (AGENTS.md point 3): no builds, no
worktrees, no edits.

## Critical path and phases

```mermaid
flowchart LR
  P0[P0 Ian's build + boot window] --> S1[#2697 settlements boot]
  P0 --> D1[#1938 roles GameTest]
  P0 --> R1[#2309 companies boot]
  P0 --> L1[#1995 Legends GameTests]
  L1 --> C1[#1947 law GameTests]
  S1 --> S3[#2699 paths]
  S1 --> S4[#2662 Undergarden towns]
  F1[#2277 tongues] --> F2[#2278 voices]
  F2 --> E1[#2280 barter] & E2[#2281 shops]
  M1[#2319 speak] --> M2[#2320 identity] --> M3[#2322 season clock]
  M4[#2323 price level] --> M5[#2324 town day in DB] --> M6[#2325 folk hooks as steppers]
  R2[#2310 orders from play] --> R3[#1919 player-house deals]
  X1[#1698 letters] --> R2 & X2[#2434 Spacetime 4c]
  X3[#2433 4b] --> X4[#2435 4d] --> X5[#2436 4e] --> X2 --> X6[#2437 4f] --> X7[#2438 4g] --> X8[#2439 4h delete Java realm/story]
  E3[#1660 play-side runtime] --> F3[#2279 requests]
  F2 --> F3
```

| Phase | What | Needs | Runs in |
|---|---|---|---|
| **P0 Build and boot** | One build of Command, Commons, Legends, Core (`tools/game-slot/build.py`), then GameTests and a boot, through the game slot: #2697 (settlements, caverns), #1938 (raider roles), #1995 (Legends GameTests), #2309 (companies), #1947 (law), #2364 and #2208 (uncompiled sim/economy fixes), #1763 (coin turret), #2450/#2451 (district growth), #1801 (shop prices) | **Ian's word to build** (no builds by default) | One session, whichever Ian asks |
| **P1 Foundations (code, in parallel)** | W1: #2661 rest, #2699. W2: #1912, #1909, #1921. W3: #2277, #1542, #2123. W4: #2319, #2320, #2321 | none | Four sessions |
| **P2 Building on them** | W1: #2662, capitals. W2: #1946, #1911, #556, #557. W3: #2278, #2123/#2125, #1900-#1905. W4: #2322, #2323, #2310, #2312-#2317, Spacetime 4b/4d | P0 results; P1 | Four sessions |
| **P3 Joins between lanes** | Sieges on screen (#1910, needs R's `SiegeRaised` hand-over), barter and shops (#2280, #2281), requests (#2279, needs #1660), town day in the database (#2324, #2325), Spacetime 4c-4h | P2 | Coordinated per issue |
| **P4 Close the epics** | #131, #2508, #2282, #2441, #1418, #1756, #1442 | everything above, and client checks | Ian's client tour |

The longest chain is Spacetime 4 (#2433 → … → #2439). It decides when the Java `realm` and `story` packages disappear.
Until #2438, **build new game glue against `SimService`, not against `exile.rules.realm`/`.story` directly**, so it does
not have to move twice.

## Shared contracts

Change these only with an issue comment first and every reader updated in the same commit.

| Contract | Defined in | Read by | Rule |
|---|---|---|---|
| `SettlementData` (towns, `found`, `TOWN_RADIUS`, `links()`, `Town` fields) | Commons `world/SettlementData` | Every workstream | Add only; one writer at a time (#524, #1925 also want edits) |
| `CommonsTowns.View`, `townFor`, `settle` | Command `compat/CommonsTowns` | Growth, settlements, districts | Command reaches Commons only here; keep the `ModList` guard |
| `VillagerConversion.settle` | Commons | Settlements | Profession must be in `DailyTick.professions` |
| Blueprint and layout JSON | `tools/millenaire/convert.py` | `Blueprints`, `TownPlan`, `TownGrowth` | Regenerate freely; change fields only with all readers |
| `VillageGrowth` tiers and slots | `rules/growth/VillageGrowth` | Growth, settlements, districts | — |
| `TownBuilds` save | Command `role/growth/TownBuilds` | Growth, settlements | Saved data: add only |
| `TownLinks` / `Transport.Link` | Commons | Travel, settlements, economy, realms (`TownRealms`) | Planning moves to the DB with #2326 |
| `Front`, `Defences.Survey` | `rules/defence/Front`, Command `post/Defences` | Legends survey, Command client | Change both sides together |
| `RaidRole`, `OrderKind`, `CrimeKind` | rules, Command, rules | Saved on mobs or in data | Append only |
| `TurretBlockEntity.Settings`, `Launcher`, turret tags | Core `defense/` | Command `compat/CoreTurrets`, `client/TurretCard` | — |
| `SimService` (Report, EconomyReport, deed), `WorldView`, `CompanyView`, `PlayerOrder.Kind`, `RealmCodec` | `libs/exile-rules/.../sim`, `realm/world` | Legends realm, Commons, Core | Java and Rust together, goldens rewritten |
| `simcore::contract` (`CONTRACT` 2, `OLDEST` 1, `SYSTEMS`), `econ_*`/`factory_*` tables, the snapshot JSON | `libs/exile-sim` | `EconomySync`, the web view bindings | Regenerate bindings and `economy-live.js` together |
| `ShopLots` pricing (price × mood × goodwill × hygiene), appetites schema, `curves.txt` | Commons, rules | Economy, folk | — |
| `Law`, `Heat`, `Courts.Provider`, `CrimeAccess`, `WantedStars` | Commons, Core | Crime, realms, folk | — |
| `Ask`/`Asks` (one board for every errand) | Core `ask/` | Folk, economy, Millénaire errands | — |

## Working rules (all workstreams)

- **Main checkout, on `main`**; stage your own paths by name; never `git add -A`; never `git checkout NEW -- <paths>`.
- **Land with `tools/git/land.py`** (added 2026-12-07). On this machine at load 200+ `git read-tree` into a temporary index took over ten minutes, and the old temp-index recipe kept losing the race for `main`. `land.py` builds the tree with `ls-tree`/`mktree` along your paths only, then moves `main` by compare-and-swap and retries:
  ```
  python3 tools/git/land.py -m MSGFILE [--compose HANDOFF.md=edit.py] [--base REV] PATH...
  ```
  `--compose` lands only your lines in a shared file: the script edits main's own copy, never the working copy that holds other sessions' unstaged lines. Use it for `HANDOFF.md` and `docs/progression/DESIGN-CALLS.md`.
- **No Gradle builds** unless Ian asks (AGENTS.md, 2026-12-05). Land code unbuilt and say "uncompiled" in the commit. When Ian asks: one build per task through `tools/game-slot/build.py`, covering every module touched. GameTests and boots go through the game slot. Never touch `~/.cache/exile-game-slot.hold`.
- **Files stay under 600 lines** (Java and Rust); split into new classes, as `BandMuster` did.
- **Diegetic UI**: no chat or action-bar text; things stand in the world (WorldBoard, process cards, panels). Icons before words. Plain player text.
- **Content rules**: `docs/progression/README.md` § Rules every family follows; agent defaults go to `DESIGN-CALLS.md`, Ian's choices to question cards.
- **Every unfinished piece has an issue**; close issues when work lands; HANDOFF.md triage points at the next items.

## Ian's open calls across the stack

Defaults stand until he answers. None blocks P1.

| # | Question | Default in force | Where |
|---|---|---|---|
| Q-S1 | Settlement density (320 / 576 / 1,440 block grids; caverns 640 / 2,048) | As built; tune from #2697 | DESIGN-CALLS § Settlements on the town layouts |
| Q-D1 | Do leaves block sight on the Command Post's fog? | — | #523 |
| Q-D2 | Paper-map edge; sphere vs column territory | Column, in Commons | #524 |
| Q-D3 | Charge cells as a third ammo kind | Not built | #1173 |
| Q-D4 | Which built floors keep biters out | — | #1328 |
| Q-D5 | Where Command Post templates come from | (c) catalogue first | command-post-rts §9 call 1 |
| Q-R1 | The five court questions | Parked | #1927 |
| Q-R2 | Character creation asks for sex instead of reading build | Reads build | #2309 |
| Q-R3 | Opinion between people: build now? | Build it (his 2026-12-05 card) | #2314 |
| Q-R4 | Where `TradeLaw` and `TollPost` go before the Java realm package is deleted | Unplanned | #2439 |
| Q-C1 | Close #2629 (law perks landed, rest in #2645)? | Close | #2629 |
| Q-C2 | Hollowed and bandit holdings lawless? Bounty hunter look? | — | crime/law.md |
| Q-M1 | Every Maincloud publish | Ask each time | docs/spacetime.md |
| Q-M2 | Does the facts wording stay in the game (Spacetime 4d)? | — | #2435 |
| Q-M3 | DF yardstick; Skald laws review | — | #1665, #1722, #1971 |
| Q-F1 | Remote towns with no common at all? Refuse service or only charge more? | — | town-npc-life.md |
| Q-F2 | Rivalrous wants; elders and heirs | — | #1899, #1898 |

## Progress log

Newest first. One line per landed piece: date, commit, what, issues. Agents add here and in their lane brief.

- 2026-12-08 — 94a5d038 (another session) — vanilla and Terralith villages off, Nova's and Trek's cut, settlements tagged `#minecraft:village` (#2698 closed). Docs brought in line.
- 2026-12-07 — checked, not new code: districts D8/D9 (#2450, #2451) and shop prices by mood (#1801) are already in the code, so all three are now verify items for the P0 window.
- 2026-12-07 — trails wear a one-block dirt footpath along their planned route (Commons `RoadWorks.wear`, `Transport.Link.worn`), so steadings and hamlets in reach of a town have a visible path (#2699, uncompiled).
- 2026-12-07 — this plan, the lane briefs and the inventory tool (`tools/handoff/town_systems.py`) written; 171 open issues sorted into nine lanes and four workstreams.
- 2026-12-07 — 7914b780 — Settlements on the Millénaire layouts (steadings, hamlets, hubs; founding; growth carries on) and cavern settlements (chamber and spiral-stair mouth), uncompiled. `tools/git/land.py`. Issues: #131 (commented), #2661 (commented), opened #2697, #2698, #2699.

## Updating this document

- Lane state and order: edit the lane brief in `lanes/`. This README holds only the one-line state, workstreams, critical path, contracts and calls.
- The inventory is generated: `python3 tools/handoff/town_systems.py` (live) or `--from FILE` (saved `gh issue list --json number,title,body,labels`). To put an issue in a lane, add it to that lane's `pin` set in the script; to drop a misfile, add it to `OUT`.
- When a workstream finishes an item: lane brief state → this README's progress log → inventory → `HANDOFF.md` triage if the next item changed.
