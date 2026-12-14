# Progression spine: acts, gates, ladder, pacing, tiers

Part of the [master list](../README.md). Each system: **verb** (its one job), **where** it lives, **checks** (what
runs today), **test criteria** (what shows it works, with the gaps), **balance criteria** (every figure, with its
source), **progression** (act, gate, order) and **status**. Paths are relative to the repository root. RULES is
`libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/`, CORE is
`mods/exile-core/src/main/java/com/cybersicilian/exile_core/`, COREDATA is
`mods/exile-core/src/main/resources/data/exile_core/exile/`. Surveyed 2026-12-04 from docs and code; nothing here was
booted.

## 1. Acts 0-10

- **Verb:** open the world in eleven boss-ended chapters. The kill is the act tab's last required node; the boss's drop
  opens the next act. Act 0 has no boss: its capstone is "The wheel turns" (andesite alloy, water wheel, millstone).
- **Where:** `docs/progression/README.md` § Acts (parsed by `tools/progression/acts.py`, whose `--check` matches Ages to
  `exile_core.act.<n>.age`); `docs/progression/acts/{act-0-landfall,acts-1-3,acts-4-7,acts-8-10,granular-plan}.md`;
  `docs/bosses/README.md`; machine copy in `docs/progression/map/map-data.json`.
- **Checks:** CI `tools/advancements/gen.py --check` (`REQUIRED_PER_ACT = 15`, gen.py:36: every act tab has a node in
  every pillar whose ladder cell is built or wired, or a `gaps` reason; a gap that stops being true fails);
  `tools/advancements/check_ids.py` (every node id a live ledger row at or before its act); GameTests
  `CORE/progress/WayfinderGameTest` (`followingTheWayfinderFinishesEveryAct`, `everyLoadedNodeShowsInTheTree`),
  `ProgressGameTest` (`theActComesFromTheActRoots`, `carryingANodesItemsEarnsIt`, `aHintEventCountsTowardItsNode`),
  `exile-frontier/.../progress/FrontierWayfinderGameTest`.
- **Test criteria:** a fresh character walks every act with the Wayfinder; each act opens only on the previous boss's
  drop (or Act 0's capstone); every required node can fire in play. **Owed:** boot proof that criteria fire, #1372
  (Acts 0-3) and #1251 (Acts 4-10). Past bugs to regress: the charcoal pit and pit kiln never fired their `place` hint
  (so Act 1 never opened); a blank Tolling Ring loot table dropped no Bellbronze; `orbit` named an unregistered
  dimension (now `rocketnautics:deep_space`).

| Act | Name, Age | Opens with | Boss | Materials | Default skill | Monster band (`Scaling.ACT_BANDS`) | Required/optional nodes |
|---|---|---|---|---|---|---|---|
| 0 | Landfall, Copper | start | none (capstone `turning`) | stone, flint, wood, copper, clay, andesite alloy | 1 | 1-5 | 22/19 |
| 1 | Tolling Ring, Brass | the wheel turns | Tolling Ring (built) | iron, zinc, tin, Starglass, brass, cast iron, bellbronze | 5 | 5-12 | 15/16 |
| 2 | Splinter Matriarch, Silver | Bellbronze + Tuned Core | Splinter Matriarch (slice 1, #2046) | Shardglass, lead, silver, rose gold, electrum | 10 | 12-20 | 15/12 |
| 3 | Mossback Engine, Electric | Splinter Core | Mossback Engine (drafted, #13) | Verdigris, bronze, Resonium, amethyst bronze | 15 | 20-28 | 15/10 |
| 4 | Foundry Keeper, Steel | Gearwork Heart | Foundry Keeper (built) | Nether metals, steel, Scorchsteel, obsidian, blaze heat | 22 | 28-36 | 15/5 |
| 5 | Overworld bosses, Alloy | Scorchsteel + Keeper's Crucible | Slag Regent, Gale Orrery (built) | cobalt, Nether alloys, netherite, manyullyn, hepatizon | 30 | 36-45 | 15/8 |
| 6 | Warden, Echo | Cinderite + Orrery Gimbal | Warden (rework) | echo-bearing ores | 38 | 45-55 | 15/5 |
| 7 | Wither, Silicon | Heart of the Deep | Wither (rework) | Nether Star alloys, starsteel, nickel, certus, fluix, silicon, plastic; first infinite sources | 46 | 55-65 | 15/4 |
| 8 | Ender Dragon (Hardmode), Void | Nether Star | Ender Dragon (rework) | End and asteroid ores, platinum | 55 | 65-75 | 14/6 (15th: #938) |
| 9 | Second wave, Orbital | Dragon's breath + Seal Shard | Sapper Leviathan, Crane Foreman, Iron Harrier | space metals, prometheum | 65 | 75-85 | 16/7 (3 on unbuilt engines) |
| 10 | Four Reaches + Dark Realm, Starfire | the three war engines' cores | Escapement, Crucible Wyrm, Arc Tyrant, Prism Choir, then Hollow Star; Kaplan optional | Tensium, Pyrrhium, Fulgurium, Prismium; Nullium | 75 | 85-100 | 9/0 (grows to 20, +5 per Reach) |

- **Balance criteria:**
  - Act 0 target times (`act-0-landfall.md` L21-28; goals, never measured, #164): waking in the first 10 minutes,
    hand tools in the first hour, camp by the first night, kiln and casting days 2-3, first machine days 3-5.
  - XP to reach each act's default level grows 1.4-2.6x per act (see [character.md](character.md) § XP curve); Act 9
    to 10 (65 to 75) is 2.7x, the steepest step.
  - Monster bands sit above the default level every act (Act 4: 28-36 vs 22; Act 10: 85-100 vs 75). At the combat gap
    factor `1 + 0.05 x (monster - skill)` an at-default fighter earns about 1.3-2x on act-band mobs.
  - Act staging fog (`RULES/ActStaging.java` L12): 0.55, 0.62, 0.70, 0.79, 0.89, 1.0 of the Distant Horizons LOD distance for Acts 0-5+, never nearer than the render distance (loaded terrain is never act-fogged; Ian, 2026-12-14).
    A look, never a gate.
- **Progression minutiae:** Act 0 is `sequence: true`; Acts 1-3 are free-order strands. Act 1 is iron first: coke
  roasted in a pit kiln, then the blast furnace (bricks round a copper ingot), then smeltery, cast iron and coke oven.
  The Cracked Tuning Fork takes a brass ingot. Crushing and concrete are optional in Act 1 until crushing wheels are
  buildable (#1896). The electron tube has an Act 2 road (glass pane, copper wire, iron sheet). Act 2's steam engine
  waits on lead; the conduit on silver. A boss's unlocks sit in the next act's tab. Act 5 has two bosses, each needing
  every required step plus its summoner. Amethyst has three Act 0 roads (#1321): a shard per cold-camp pack, geodes at
  Mining 1, the Peddler at 16 copper, 2 a day.
- **Status:** Acts 0-7 tabs live; Act 8 has 14 required; Act 9 keys 3 nodes on unbuilt content; Act 10 is mostly
  unbuilt (#1076, #1074, #52, #736, #558).
- **Discrepancy:** the Act 9 bosses were renamed on 2026-12-03 (Leviathan, Foreman, Harrier); README L77 and the
  tab and advancement ids follow the new names since #2080. The Concord Engine (#2074) still couples the old trio
  until it is re-planned.

## 2. Advancements (record only)

- **Verb:** track, guide and set the player's act; no gate reads an advancement (`docs/progression/advancements.md`
  L10-12).
- **Where:** `tools/advancements/{gen.py,check_ids.py,walk.py,grounds.py,tabs/*.json}`, `COREDATA/advancement_filter.json`
  with the `AdvancementFilter` mixin, toast `CORE/client/progress/ExileToast`.
- **Rules:** a tab without `opens` opens when the previous act's root and every required node are earned. Criteria count
  from first login and are sticky. Every other mod's advancements are dropped except `keep` and `silent` entries.
- **Checks:** CI `gen.py --check`; `grounds.py --check`; the GameTests in § 1.
- **Gap:** some nodes have no readable criterion (Tinkers traits on tools, the sorcerer blaze burner; acts-4-7
  L72-77, L142).

## 3. The tier ladder (pillar x act)

- **Verb:** every pillar gains a new verb every act, and every material has a job.
- **Where:** `docs/progression/ladder/<pillar>.json` (survive, settle, build, make, power, store, move, magic, fight,
  explore), schema `ladder/README.md`, report `docs/progression/ladder.md`, checker `tools/progression/check_ladder.py`.
  The [progression canvas](../../progression/canvas/README.md) draws it.
- **Checks (CI `--check`):** all 11 acts per pillar with verb, gate and status; `by` subsystems exist in the matrix at
  or before the act; each material resolves to one role row; every live material appears at or after its act;
  designed, wired and hole cells name an issue.
- **Balance criteria:** 110 cells: 80 built, 8 wired, 22 designed, 0 holes (`ladder.md` L6). Fight is designed at
  Acts 3 and 6-10; Act 10 is designed in every pillar; Magic 1-2 are wired (Starglass and Shardglass foci owed). Cell
  gates follow the default levels (Power: Engineering 10, 15, 38, 46, 55, 65 at Acts 2, 3, 6, 7, 8, 9).

## 4. Pacing overlay

- **Verb:** move crowded early content later, with soft skill keys.
- **Where:** `docs/progression/pacing.json` (36 moves), `tools/progression/pacing.py` (`report`, `apply`, `check`),
  output `COREDATA/recipe_skills/pacing/*.json` (25 files), `tools/progression/act_audit.py` (moves a row to its
  material act). Move content by adding a move, never by editing a generated act.
- **Checks:** `pacing.py check` (in `regen.sh --check` only, needs a content index).
- **Balance criteria:** a valley is an act under 0.5x the mean of its neighbours, a crowd over 2x (`pacing.py` L350).
  Moves by target act: 1 (bakery, kinetic refinements, second kitchen, wayside structures); 2 (wok, juicer and casks,
  winery, shops at Trade 10, cobblestone generator at Engineering, gem cutting, factory readouts, exotic gearing, fan
  catalysts, fish tanks, travel cuisines, gunsmithing mods, copycats, beach party, remnant villages, second cuisines,
  settling structures); 3 (stockpot, fine dining, landmark structures); 4 (rose quartz sheet, blaze balloon); 5 (train
  signage); 6 (frost and deep foci, epic ink, Goety second lords, sculptor); 8 (implants tier 1); 9 (pure grist);
  10 (grade-three implants, insanium); `material-acts` is the audit move.
- **Discrepancy (verify):** the `material-acts` audit moved `createaddition:alternator` and `electric_motor` to Act 5
  at Engineering 30 (`ledger/create-power.csv` L3-4), while the Power ladder, `mechanic:ca_fe_network` and README put
  first electricity at Act 3, Engineering 15.

## 5. World pace (slower clocks)

- **Verb:** slow growth and needs together for a casual pace.
- **Where:** `docs/pacing.md`, `COREDATA/pace/pace.json`, `RULES/Pace.java`, `pack/config/dynamictrees-server.toml`,
  `pack/config/sereneseasons/seasons.toml`.
- **Balance criteria:** crops keep 1/3 of growth ticks (a parched field 1/9); trees 0.167 (DT default 0.5); calorie
  burn 600 a day (a full reserve lasts about 5 idle days); shelf life x3 (cooked food fresh 9 days, rotten at 24);
  sub-season 14 days (a 42-day season, 168-day year); seasons don't pass offline. Bone meal and Create harvesters are
  not slowed; action calories (felling) are not halved.
- **Checks:** JUnit `PaceTest`. `FieldWaterGameTest` expects the paced share and has not run (#632).

## 6. Matrix, weave, coverage, problem register

- **Matrix** (`docs/progression/matrix/*.json`, `check_matrix.py --index`, not in CI): 261 content mods, 515
  subsystems, 1,777 links; every subsystem has a pillar, act and role, takes from something (or is a root) and feeds
  something (or is a leaf). The per-mod pages in [../mods/](../mods/README.md) are drawn from it.
- **Weave** (`docs/progression/weave.json`, `check_weave.py --index`, not in CI): 42 part hand-offs, such as andesite
  alloy to alternator, copper spool to motor, precision mechanism to the Oritech motor, Create press to the AE2
  inscriber, Oritech motor and AE2 processor to the CelesTech assembler. A tech mod's recipe change must keep every
  hand-off. Motor then alternator loses 25%, so no loop makes power (`create-power.csv` L4).
- **Coverage** (`coverage.md`, by `build.py`): ids per mod with a ledger row; immersiveengineering misses 13 and
  exile_wilderness 18.
- **Problem register** (`problems.json` to `problems.md`, CI `check_problems.py`): aim for roads from 2 lenses from
  Act 4 and 3 from Act 7. 21 problems, 93 roads: 40 built, 19 wired, 34 designed. No built road yet: thin-air (2), the
  deep (5), muffling (6), smog (7), dissonance front (8), second starfall (9). It fails only on a malformed entry, not
  on a missing lens.

## 7. Reach gates (Act 10 mega-multiblocks)

- **Verb:** test a delivered quantity, never a key item (`docs/progression/reach-gates.md`; data
  `data/exile_frontier/exile/reach_gates/<gate>.json`; #461-#464, #448, #1131). Units: 1 FE = 100 J, 1 FE/t = 2 kW,
  1 su = 10 W.
- **Balance criteria:** Great Flywheel 65,536 su (1.57 GJ) held 48,000 ticks, friction 4,096 su. Mega Foundry every
  hearth Blazing or hotter for 24,000 unbroken ticks. Discharge Tower one pulse of 16,384,000 FE (four layers of
  4,096,000): a 1,024 FE/t laser fills it in 16,000 ticks; a Resonance Coil gives 50 FE/mB up to 100 FE/t; 16 lightning
  strikes at 1,024,000 FE each. Prism Array 1,024 FE/t-equivalent (2.05 MW) for 6,000 ticks; a mirror gives 32 in
  clear sun between ticks 3,000 and 9,000, half in rain, none in storms or at night, so 32 mirrors.
- **Status:** designed; nothing built.

## 8. Gates: ReachRules, WieldRules, rings and station ladders

**ReachRules (soft recipe skill gates).** `RULES/recipes/ReachRules.java`; loader `CORE/crafting/RecipeSkills.java`
(`data/<ns>/exile/recipe_skills/*.json`, `{skill, level, xp, hard, recipes}`, the first rule naming a recipe wins); used
by `TierWork`, `StumpWork`, `CraftingStumpBlockEntity` and the stockpot, cooking pot and stove botch mixins.
- 6% botch per level short, capped at 60% (reached 10 short), `botchPerLevel 0.06`, `maxBotch 0.6` (L18-22). Expected
  cost factor `1/(1-p)`: 2.5x ingredients at 60%. A botch loses ingredients, keeps the XP.
- `"hard": true` refuses below the level; the only hard file is `COREDATA/recipe_skills/tide.json`. Fishing,
  fruitsdelight, tailoring and 25 pacing files are soft.
- Checks: JUnit `ReachRulesTest` (`atOrAboveTheLevelNeverBotches`, `likelierTheFurtherShort`, `neverAWall`,
  `configIsClamped`); GameTest `CookingPotXpGameTest.fineDiningBotchesBelowItsCookingLevel`. **Gap:** no GameTest for a
  grid botch or a hard refusal at the stump or workbench.
- Discrepancy: `docs/handoff/design-doc/04-skills-and-perks.md` L21, L134 say a skill level never unlocks a recipe.

**WieldRules (weapon skill gap).** `RULES/combat/{WieldRules,WieldConfig}.java`, `CORE/combat/{Wielding,WieldLevels,
WieldTable}.java`, `COREDATA/wield/vanilla.json`.
- `slowPerLevel 0.025`, `maxSlow 0.5`, `effectsGrace 0`: -2.5% attack speed per level short, half speed at worst,
  special effects off at any gap. Vanilla levels: wood and gold 1, bow 1, stone 5, iron 15, crossbow 15, trident 30,
  diamond 35, mace 35, netherite 55.
- Checks: JUnit `WieldRulesTest` (6); GameTest `WieldGameTest`.
- **Gap (inferred):** nothing calls `WieldLevels.register`, and the only table covers vanilla gear, which rule 6 cuts.
  Tinkers, prefab and gun gear carries no wield level today.

**Grid rings and station ladders.** `SkillRules.TIER_LEVELS = {20,45,70}` give rings 4, 5, 6 (below 20 the cap is 3;
`CraftGrid.RING_SKILL` L27). Hand grid ring 0-3, backpack 2-4, craft ticks 6 + 4 per ingredient (CraftGrid L15-22).
Big grids: Acts 2-4 ring 4 (workbench), 5-7 ring 5 (engineering bench), 8+ ring 6 (grand assembly table); CI
`big_recipes.py --check` (108 recipes in 24 specs; `design-calls-big-grids.md:10` still says 89 in 22).
Station ladders (`RULES/station/StationLadder.java`): grade drops one per 10 levels short (L95); a tier past the
crafter's act asks 10 more levels per act (`ACT_LEVELS`, L114); spare piece Fine 10%, Superior 20%, Masterwork 30%
(L129). Ladders: joinery, smithy, kitchen, apothecary, textile (see [making.md](making.md)).

## 9. Power, heat, storage, finite world, materials

**Power ladder** (`ladder/power.json`; README L79-81; `design-calls-laser-power.md`, `design-calls-power-tiers.md`):

| Act | Step | Gate |
|---|---|---|
| 0 | Create shafts | |
| 1 | Hot heat (coke) | |
| 2 | Steam engines, kinetic battery | Engineering 10 |
| 3 | Alternator FE, energy wires, LV overhead | Engineering 15 |
| 4 | Blazing heat | |
| 5 | Ambrosium in the Aether | |
| 6 | Sculk signals | Engineering 38 |
| 7 | Enderic Laser, diesel | Engineering 46 |
| 8 | Reactor (wired, #938); lossy laser receiver back to FE | Engineering 55 |
| 9 | Star power | Engineering 65 |
| 10 | Pyrrhium coils (designed, #448) | |

Conversion: alternator 88% (`fe_at_max_rpm 96`; 16,384 su about 164 kW in, 144 kW out); motor 85% (192 kW to 164 kW).
Lines upgrade in place across grids. Checks: GameTests `PowerGameTest` (4), `WireGameTest` (6), `ResonanceCoilGameTest`,
`ElectricHeaterGameTest` (7), Oritech `LaserGridGameTest`.

**Heat** (`RULES/HeatLevel.java` L13-20): Fire 1,100 °C (wood, charcoal, coal; Act 0); Hot 1,400 (coke, lava, Create
Heated; Act 1); Blazing 1,700 (blaze, Create Superheated; Act 4; Source in a sorcerer burner from Act 7); Starfire
2,200 (Pyrrhium; Act 10). A material melts only at its rung or above. Check: `ForgeHeatGameTest`.

**Storage and carry:** stockpiles (0), bigger (1), storehouses, Create vaults, Storage Drawers (3), Create logistics
and trains (4-5), AE2 in Resonium cells (7), ender chest and shulker (8), quantum and dimensional (9), Nullium bin
(10, #1077); Act 6 adds nothing (#1589). Stockpile size by Construction (`RULES/Stockpiles.java` L23-30): 0 → 5x5x2,
5 → 7x7x3, 15 → 9x9x3, 30 → 11x11x4 (the roped-post data `COREDATA/stockpiles/sizes.json` says 8/12/16/24 wide; see
[making.md](making.md) § Stockpiles). Craft-from-nearby radius 4/6/10 at Acts 0/1/3. Inventory (`RULES/Inventory.java`
L17-28): 18 slots, then 27/36/45/54 at Acts 1/4/7/9 through backpacks; Tailoring pockets add rows. `CarryWeight`
MIN_MOVE 8, heavy blocks at 27 stacks.

**Nothing infinite before Act 7** (README rule 5): Create's cobblestone generator is the exception (paced to Act 2).
`COREDATA/finite_world/rules.json`: mob loot needs a nearby player, a breeding cap per kind per radius, spawners give
`max_spawns` then go out (#778), irrigation parched share. Check: `FiniteWorldGameTest`. **Gap:** no checker scans the
pack for infinite sources.

**Material roles** (`docs/progression/material-roles.md`): every material one signature job; role table L32,
ingredient roles L175, collisions L241, 4 calls open (#1386). Checks: `check_ladder.py`, `check_roles.py` (regen).

**Gems** (`gems.json` to `gems.md`, CI `check_gems.py`): 79 gems (66 combat, 13 spell; 23 Apotheosis, 43 new data,
13 custom); by act 0:4, 1:7, 2:18, 3:18, 4:14, 5:5, 6:4, 7:3, 8:3, 9:2, 10:1. Cutting paced to Act 2. A mined garnet is
never money.

**Dyes** (`dyes.json` to `dyes.md`, CI `check_dyes.py`, `gen_dyes.py`): every colour from a plant and an animal (or a
mix); mordants set the finish. GameTests `DyeGameTest`, `DyePlantsGameTest`.
