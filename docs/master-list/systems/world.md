# World

Part of the [master list](../README.md): the globe, layers, rings, biomes, ores, water, sky, seasons, weather,
structures, roads and performance. Simulation and society are in [society.md](society.md). Surveyed 2026-12-04
(issue states from `gh issue list`); paths are from the repository root; "doc:line" is where a number appears;
**Inferred** marks a conclusion rather than a stated fact. Nothing booted.

## 0. Cross-cutting facts (read first)

**CI** (`.github/workflows/checks.yml`) runs **only Python source audits**. It runs no JUnit, no `cargo test`, no GameTests and no Bun tests. The world and society checks it does run:
- `datapacks/tools/check_datapacks.py`:
  - JSON parses.
  - Each ore block is placed once, and vanilla ore features are removed.
  - `ore_table.json` matches the features.
  - Rich deposits are held to the Frontier ring or beyond (#1271).
- `tools/pack-audit/static_trees.py`: Dynamic Trees owns overworld trees (#1235). It is skipped without `pack-run`.
- `tools/skald/receipt.py --check` and `--self-test`.
- `tools/advancements/gen.py --check`: the progression tabs, formerly the Leads.
- `tools/progression/*` ladder checks.

**Tools that have a `--check` mode but are NOT in CI:**
- `tools/worldgen/biome_audit.py --check` (needs a world-map export).
- `tools/worldgen/structure_spread.py --check`.
- `tools/conlang/conlang.py check`, `tools/conlang/bundle.py`, and `tools/conlang/tests/*.py`.
- `tools/skald` `bun test`.

**GameTests run through `runGameTestServer`**, limited by the game slot (AGENTS.md). Many are "written, not yet run".

**JUnit:**
- `libs/exile-rules/src/test/...` holds most of the pure rules.
- Per-mod tests live in `mods/exile-wilderness/src/test`, `mods/exile-commons/src/test` and `mods/exile-legends/src/test`.
- `mods/exile-frontier` has **no** JUnit tests, only GameTests.

**Rust:** `libs/exile-sim/rules` has 47 `#[test]` functions:
- econ: season 8, life 10, steps 4, trade 5, mod 1
- factory: 7
- `tests/golden.rs`: 8
- realm `calc/feeder`: 3
- dice: 1

`libs/exile-sim/module/check.py` checks a live local module (#1755) and needs `EXILE_SIM_URL` and `EXILE_SIM_DB`.

**Doc–state inconsistencies found (flag for the master list):**
1. `tools/worldgen/biome_targets.json` sets `"sea_share": [0.55, 0.62]`. The design is 35% sea / 65% land: `rings/overworld.json` `boundary_sea.sea_share 0.35`, docs/globe.md:90, #1673. Either the audit target is stale or the two measure different things (sea+coast against sea alone). **Inferred stale.**
2. docs/spacetime.md:7 says #1755 "remains open". The issue is **closed**.
3. docs/quest-script.md:8 says "Nothing is in the repo yet". `tools/skald` P0 exists (#1723 closed) and runs in CI.
4. `tools/worldgen/structure_spread.json` "discs" use Nether 1250 and Undergarden 2500. The sphere numbers are 1,252 and 2,505 (docs/globe.md:26-28). Minor drift.
5. The settlement pattern (steadings, hamlets, hubs; docs/worldgen.md:585-609) is written as if built, but **no settlement structure exists** in `mods/exile-wilderness/src/main/resources/data/exile_wilderness/worldgen/structure/`. Only capitals, landmarks and wayside are there, and #131 and #469 are OPEN. **Inferred: designed, not built.**
6. docs/weather.md "Open" lists #480 (boot WS&T, client tour, particle rates) as open; it is **closed**.

---

## 1. The globe (sphere topology, south-pole wrap)
1. **Purpose:** the overworld is the azimuthal-equidistant map of a sphere round the Foundry (the north pole). Its rim is the south pole, and sailing over the pole wraps you to the opposite bearing.
2. **Where it lives:**
   - Doc: `docs/globe.md`. Epics #1570 (layers) and #1612 (sphere generation).
   - Code: `mods/exile-wilderness/.../world/globe/` (`GlobeMap`, `GlobeLayers`, `globe_density`), `world/sea/` (`SeaWrap`, `SeaWiring`, `SeaContinents`, `BoundarySea`), `world/border/` (`DiscBorder`, `EdgeWind`, `DimensionBorders`), and `geo/` for the client display (`GeoClient`).
   - Data: `mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json`. Its `boundary_sea` block (line 47 on) holds `sphere_radius 3189`, `width 256`, `shore 512`, `continentalness -0.47`, `margin 1024`, `home {radius 300, shore 1500, continentalness 0.1}`, `sea_share 0.35`.
   - Data: `rings/dimensions.json`.
   - Web tool: `tools/globe/` (globe.html, stats.mjs).
3. **Automated checks:**
   - JUnit in Wilderness: `GlobeMapTest`, `GlobeDensityTest`, `SphereFieldTest`, `SphereCellsTest`, `RegionGlobeTest`, `SeaShapeTest`, `BoundarySeaTest`, `DrainageOnTheBallTest`.
   - JUnit in exile-rules: `world/GeoTest`.
   - GameTest `world/globe/GlobeGameTest` (5): `theCoreHasSeamsNotBedrock`, `theUndergardenFloorOpensUnderTheNetherRoof`, `theCoreFloorOpensOnItsFarSide`, `aSplineCoordinateReadsTheRewiredFunction`, and one more. globe.md:334 says these are "written but not yet run".
4. **Testing criteria:**
   - Commands:
     - `/exile_wilderness sphere bench [r] [chunks]` times noise fill flat against ball. #1637 holds it to a 10% criterion.
     - `/exile_wilderness sphere survey [points]` gives sea share by ring.
   - Log line "Generated on the sphere: ... lifted by", with a warning when the share was not reached.
   - Wrap: a straight course comes home after 20,037 blocks. A boat or mount keeps its riders, speed and heading. The water across is preloaded within 96 blocks of the pole (worldgen.md:717-721).
   - **Gaps:** no automated sea-share assertion in CI. The land share needs a world-map export.
5. **Balance numbers:**
   - Shape: R = 3,189 (globe.md:13). The pole is 10,019 out (globe.md:15). A great circle is 20,037 (globe.md:16). Land runs to 9,763, then the Boundary Seas, 256 wide (globe.md:25, worldgen.md:714).
   - Map stretch along the rim: 1.1× at 2,500, 1.57× at the equator (5,009), 3.8× at 7,800, 9× at 9,000, 18× at 9,488 (globe.md:59-61).
   - Share of the ball by ring: Wake 3.5%, Settling 17%, Frontier 35.6%, Hardlands 32%, Outlands 11.6% (globe.md:85-86).
   - Land and sea: 35% sea / 65% land by ball area (globe.md:90). Measured over 3,000 sample points (globe.md:93). A column counts as sea when there is no ground within 12 blocks above the water's top (globe.md:94).
   - Home land: within 300 blocks continentalness is at least 0.1, easing off over 1,500 more. Deep sea is land 600 out. At 1,200, deep sea stays sea (worldgen.md:735-738).
   - Coast falls to the sea over the last 512 blocks (worldgen.md:724).
   - Vanilla border backstop: a square 11,043 each way, 1,024 past the pole (worldgen.md:755).
   - Coordinates: latitude is 90°N at the Foundry, 0° at 5,009 out, 90°S at the rim, about 55.7 blocks per degree (globe.md:120-121).
6. **Progression:** distance from the Foundry is the act axis; see the rings in A3.
7. **Status:** the sphere generation, the wrap and the border are built. OPEN: #1570, #1612, #1637 (noise fill cost), #1673 (sea share by ring; Wake 47% to 89% sea in the #1614 spike), #1688.

## 2. Globe layers below: Hive, Undergarden, Nether, Core; seams, Descent, Rising, burrows
1. **Purpose:** nested smaller spheres under the crust. You go down only by the Descent, by digging through layer seams, or by burrows. You come up by the Rising (the Stellar Cannon) or the Ascent.
2. **Where it lives:**
   - Doc: `docs/globe.md` § Going down, Burrows, Core.
   - Code: `mods/exile-wilderness/.../world/globe/`. Frontier `foundry/Below` (the Descent) and `NetherPortalLockout`.
   - Data: `rings/dimensions.json`, `datapacks/exile-world` (hive `coordinate_scale` 2), `placed_feature/burrow.json`.
   - Bosses: `docs/bosses/23-kaplan.md`, `docs/stellar-cannon.md`.
3. **Automated checks:**
   - GameTest `GlobeGameTest` (seams, Core far side).
   - Frontier GameTests `DescentDropGameTest`, `PortalLockoutGameTest`, `KaplanGameTest`.
   - JUnit `CannonPlanTest`, `KeepPlanTest` (Kaplan's Keep).
4. **Testing criteria:**
   - Digging below a floor at (x, z) arrives at (x/2, z/2) in the layer below. Going up a roof gives (2x, 2z) (globe.md:177-178).
   - Arrival is a 3×3×3 hollow walled in the layer's rock (globe.md:202).
   - The Core's floor exits at the antipode, 626 − c on bearing + 180° (globe.md:242).
   - **Gaps:** see-through holes (#1572) and the hive mouth of the Rising (#1576) are not built. The GameTests have not been run.
5. **Balance numbers (globe.md:23-29):**

   | Layer | Scale | Disc radius | Sphere radius | Act |
   |---|---|---|---|---|
   | Hive | 1:2 | 5,009 | 1,595 | 7 |
   | Undergarden | 1:4 | 2,505 | 797 | 4 (catacombs 5) |
   | Nether | 1:8 | 1,252 | 399 | 4–5 |
   | Core | 1:16 | 626 | 199 | 10 |

   - Seams: the mantle seam needs `needs_iron_tool` (Act 4). The core seam needs `needs_diamond_tool` and `#exile_tinkers:needs_tier_8_tool` (Enderite, Act 8). A wrong pick mines slowly with no drops (globe.md:190-192).
   - The Nether roof seam is at y 250–255, because Amplified Nether makes it 256 high (globe.md:194-195).
   - The Descent lands at (0, 48, 0) in the Undergarden (globe.md:326).
   - Rising mouths: overworld (0, 9,876), 143 short of the pole (globe.md:162). Lower layers have a mouth 16 inside each rim: Undergarden (0, 2,489), Nether (0, 1,236), Core (0, 610) (globe.md:165-166).
   - Burrows: only in the Outlands (≥7,800), about 1 per 1,500 chunks of ball area, leading to 3,900–4,882 out in the hive (globe.md:221-222). One-way: the Undergarden roof stays bedrock (globe.md:228-229).
   - Core: y −64 to 127, a lava sea at −40, and Kaplan's cavern 300 across and 150 high (globe.md:261-268).
   - The Core sits opposite the Wake: the antipode of distance r is 10,019 − r (globe.md:253).
6. **Progression:** Undergarden Act 4 (the Descent, iron pick). Nether Acts 4–5, reached only by going down through the Undergarden; portals are locked out. Hive Act 7 (Outlands burrows). Core Act 10 (Enderite pick; Kaplan is the final boss).
7. **Status:** #1573, #1574 and #1575 are **built** (commits 15e1b7fb, 01344283) but their issues are still OPEN. Also OPEN: #1576, #1577, #1592, #1593, #1594, #1952, #1942, #1943.

## 3. Rings (distance gating) and biome placement
1. **Purpose:** biomes and content are laid in rings round the Foundry, with the act rising outward.
2. **Where it lives:**
   - Doc: `docs/worldgen.md:638-800`.
   - Code: `mods/exile-wilderness/.../world/rings/` (`RingLayout`, `RingNiches`, `ClimateMatch`, `RingCache`, `RingInstaller`, `RingStructures`).
   - Data: `rings/overworld.json` (`cell_size 320`, `warp 96`, `anchors_per_biome 2`, `unlisted_from 3`, `world_border 10000`, `slot_sharing.ecoregion_size 640`, `most 6`, `reach 0.45`), `rings/structures.json` (minimum ring per structure, #618).
   - Tool: `tools/ring_map.py`.
3. **Automated checks:** JUnit `RingPickTest`, `ClimateMatchTest`, `RingCellsTest`, `RingNichesTest`, `PaletteOnlyTest`. No GameTest.
4. **Testing criteria:**
   - `/exile_wilderness rings audit` on seed 2027 with a 96-block grid: mis-fitting swaps fell from 94% to 3%, and snow-for-rain breaks from 545 to 8 (worldgen.md:680-682).
   - Lens tour `ring-biomes`.
   - **Gaps:** no CI audit.
5. **Balance numbers (worldgen.md:649-656 and the data file):**

   | Ring | Outer radius | Acts | Land biomes listed | Guaranteed biomes |
   |---|---|---|---|---|
   | Wake | 1,200 | 0 | 21 | 2 |
   | Settling | 3,000 | 1–2 | 29 | 6 |
   | Frontier | 5,400 | 3–4 | 32 | 11 |
   | Hardlands | 7,800 | 5–6 | 28 | 6 |
   | Outlands | 10,000 | 7–9 | 14 | 1 |

   - Cells are about 320 blocks (worldgen.md:664). Each guaranteed biome gets 2 anchor cells, chosen from five samples per cell (worldgen.md:693).
6. **Progression:** this is the act gate itself. Snow never replaces rain. A biome that gates content always gives way to one that gates nothing.
7. **Status:** built. #106 and #638 are closed. OPEN: #1648, #1653.

## 4. Biomes and biome expansion
1. **Purpose:** variety in every ring, without losing large stretches of one kind of land.
2. **Where it lives:**
   - Docs: `docs/biomes.md`, `docs/biome-expansion.md`, `docs/progression/design-calls-biomes.md`.
   - Code: `WildBiomes.java`, `TerraBlenderCompat.java`.
   - Tools: `tools/gen_wake.py`, `tools/worldgen/biome_audit.py`, `tools/worldgen/biome_targets.json`.
3. **Automated checks:** `biome_audit.py --check` exists but is not in CI.
4. **Testing criteria (`biome_targets.json`):**
   - Effective biome count by ring: Wake 18, Settling 30, Frontier 40, Hardlands 45, Outlands 45.
   - Share of the commonest biome capped at Wake 0.15, Settling 0.12, others 0.10.
   - No ghosts (a ghost holds under 0.25% of its ring's land).
   - Patch width at least 300.
   - `sea_share` 0.55–0.62, which conflicts with the 35% design (§0).
   - Baseline from the 2026-12-01 export: Wake 5.8 effective (plains 42%), Settling 29.4, Frontier 43.5, Hardlands 49.2, Outlands 55.7; sea and coast 68%; patch 320 (biome-expansion.md:13-19).
5. **Balance numbers:**
   - Planned: 16 new land biomes (3b), 9 sea and coast biomes (3c), 3 altitude bands (krummholz treeline at about y 170 mild and 130 cold; summit scree 40 over the trees), 4 cave biomes, 6+ sub-biomes (biome-expansion.md:119-193).
   - Wake biome counts by ring after the Terralith move: 13/20/32/37/16 (biomes.md:10-12).
6. **Progression:** each new biome has "one thing it gives", keyed to its ring's act.
7. **Status:** slot sharing built (#1653 open for the boot and tune). The ten drafted biomes are built (#1659). OPEN: #1648 and the catalogue issues #1661, #1663, #1667–#1670. Waiting on a client look.

## 5. Country rock, ores and rich deposits, geothermal vents
1. **Purpose:** one data pack places all ore, keyed to acts. Each region stands on one stone. Rich deposits are the Frontier-and-beyond miner targets.
2. **Where it lives:**
   - Doc: `docs/worldgen.md:254-350`.
   - Data: `datapacks/exile-ores` (46 placed features), `datapacks/tools/gen_ores.py` (`DEPOSIT_ROCKS`), `check_datapacks.py`, `feature_order.py`.
   - Code: `world/rock/CountryRockFeature`, `DepositFeature`.
   - Vents: Core `data/exile_core/worldgen`, `exile_core:geothermal_vent`.
3. **Automated checks:** `check_datapacks.py` in CI. GameTest `CountryRockGameTest.everyCountryRockTakesOre`.
4. **Testing criteria:** the CI failure rules above. **Gaps:** no in-world ore distribution survey.
5. **Balance numbers:**
   - Ore table (worldgen.md:271-286):

     | Ore | Act | Height | Vein size | Veins per chunk |
     |---|---|---|---|---|
     | Coal | 0 | 0–192, peak 96 | 17 | 18 |
     | Copper | 0 | −16–112, peak 48 | 14 | 12 |
     | Iron | 1 | −24–72, peak 24 | 9 | 10 |
     | Zinc | 1 | −16–64 | 9 | 6 |
     | Redstone | 1 | −64–16 | 8 | 5 |
     | Tin | 1 | −16–80 | 9 | 7 |
     | Gold | 2 | −64–32 | 9 | 4 |
     | Lapis | 3 | — | 7 | 2 |
     | Diamond | 6 | −64 to −40, deepslate only | 8 | 3 |
     | Nether quartz | 4 | — | 14 | 16 |
     | Nether gold | 4 | — | 10 | 10 |
     | Cobalt | 5 | — | 5 | 6 |
     | Ancient debris | 5 | 8–24 | 3 | 2 |
     | Echo deepslate | 6 | — | 5 | 2 |
     | Enderite | 8 | outer End | 4 | 16 |

     Emerald is not placed.
   - Deposits: 4–6 veins, one chunk in 64 per ore, Frontier ring or beyond (worldgen.md:263-264).
   - Vents: Nether 1 chunk in 16, 4 tries. Deep dark 1 chunk in 4, Outlands (Act 7) out (worldgen.md:313-314).
   - Country rock: 22 weight units over 10 rocks, from about y 32 up, fraying over 11 blocks into old land (worldgen.md:324-345).
6. **Progression:** the Act column. Lead (Act 2) and Verdigris or Shardglass are not placed yet (worldgen.md:292-294).
7. **Status:** built. OPEN: #1775 (country rock), #1271 (Satiscraftory deposits).

## 6. Drainage: streams, rivers, lakes, all water reaching the sea
1. **Purpose:** one drainage plan. Every water body drains to the Boundary Seas, and streams may go underground.
2. **Where it lives:**
   - Doc: `docs/worldgen.md:94-252`.
   - Code: `mods/exile-wilderness/.../world/drainage/`, the pure core in `geo/drainage/`, `world/noise/ColumnReads`, `StreamWaterBlock`, `StreamFlowMixin`, `client/stream`.
   - Data: `data/exile_wilderness/drainage/overworld.json`.
3. **Automated checks:** JUnit `DrainageTest`, `LakeOutletsTest`, `WatercoursesTest`, `SpillPlanTest`, `ReachTest`, `DrainageOnTheBallTest`, `ReplayTest`, `RiverHeadingTest`, `PlannedWaterTest`, `WaterTest`. No GameTest.
4. **Testing criteria:**
   - `/exile_wilderness drainage` (counts), `here`, `nearest lake|stream|tunnel|sealed [tp|above]`, `drainage bench`.
   - Lens tours `drainage` and `drainage-look`, which drop a boat and a stick.
   - Observed on the #1579 boot: a stick ran 41 blocks in 12 s (worldgen.md:148).
5. **Balance numbers (data file and worldgen.md:118-248):**
   - Grid: `cell` 32, `stream_area` 8, `dry_floor` 0.15.
   - Lakes: `lake_depth` 3, `lake_cells` 2, `lake_max_depth` 12, `lake_max_cells` 600.
   - Width: `min_half_width` 0.4, `width_scale` 1.7, `max_half_width` 16, `tunnel_cover` 8, `headroom` 2.
   - Course: `jitter` 0.3, `bow` 0.15 (maximum 0.225), `current` 0.015 blocks/tick, `river_area` 200.
   - Widths: about 4 at the head, 8 at 40 cells, 18 at 200, 32 at the widest (from about 670 cells). Rivers up to 5 deep.
   - Valley sides: 0.85–1.45 rise per block out, banks to 12 blocks.
   - Lake shores: blend 0.35, slope out to 6 blocks, at most 40 fill, seal down at most 64.
   - Client effects: particle caps 64 foam, 64 spray, 96 bubbles, 24 debris. A fall's roar carries 16 + 2.4 blocks per block of fall.
   - Measured on seed 2027: plan read 58–106 s, solve 0.2 s, 0.8 blocks off the ground on average (5 at worst). 10,579 stream cells (about 340 km), about 1,270 courses (65 rivers), 738 lakes (307 drain underground).
6. **Progression:** Act 0. Fluids are finite until Act 7; vanilla springs are no-ops.
7. **Status:** built. #1578 closed. OPEN: #1579, #1580, #1581, #1619 (a first read of 100 s), #1620, #485.

## 7. Finite fluids, irrigation and water capture
1. **Purpose:** no infinite water before Act 7. In dry places a field's water costs water.
2. **Where it lives:**
   - Doc: `docs/irrigation-and-water.md`.
   - Code: Core `world/FieldWater`, `world/FiniteWorld`, `WarmSprings`.
   - Data: `datapacks/exile-world` (waterSourceConversion off), `pack/config/create-server.toml` (`hosePulleyBlockThreshold -1`).
3. **Automated checks:** GameTests `FiniteWorldGameTest`, `FieldWaterGameTest`, `WarmSpringGameTest`, `HandFedGameTest`. JUnit `IrrigationTest`, `LandAbsorptionTest`.
4. **Testing criteria:** a dry-biome field drinks its bucket and the water is gone. Lens tour `irrigation`.
5. **Balance numbers:**
   - Dry below 0.3 humidity, damp above 0.65, +0.2 while it rains (irrigation-and-water.md, table).
   - 25 mB per growth stage, ×1.5 when hot.
   - Olla: 1,000 mB, waters 3×3 at 40% of a ditch's draw. Ditch waters within 4.
   - Drip line is Act 3. Oritech's endless well is Act 7.
6. **Progression:** Act 0 (ditch, olla) → Act 3 (drip line) → Act 7 (infinite water).
7. **Status:** step 1 (the dry rule) built. Steps 2–4 are a proposal. OPEN #475.

## 8. Welkin (cloud layer) and floating islands
1. **Purpose:** great mountains rise through a cloud deck into a 1:1 dimension up to y 1,295. The Aether portal lights only there. Minor and major sky islands.
2. **Where it lives:**
   - Doc: `docs/welkin.md`.
   - Code: `mods/exile-wilderness/.../world/sky/` (`CloudCover`, `DeckRules`, `SkyCrossing`, `WelkinSky`, `SeaStorms`, `DeckMesh`), `world/island/`, `landmark/Summit*`.
   - Data: `data/exile_wilderness/sky/welkin.json`, `worldgen/structure/{minor,major}_sky_island.json`, `sky_lake.json`, `summit_cairn.json`, `storm_watch.json`, `signal_beacon.json`.
   - Rules: `weather/CloudSea`.
   - Tool: `tools/worldgen/island_preview.py`.
3. **Automated checks:**
   - JUnit `SeaPatchTest`, `DeckRulesTest`, `LiftTest`, `FallsTest`, `CloudCoverTest`, `IslandShapeTest`, `SummitSearchTest`, `CloudSeaTest`, `ThermalsLightningTest`.
   - GameTest `WelkinGameTest` (4): `theWelkinSharesTheOverworldsTerrain`, `thingsCrossTheDeckBothWays`, `anIslandsBiomeIsPaintedInsideTheBiomeStep`, plus one more.
4. **Testing criteria:** `/exile_wilderness welkin survey`. **Gaps:** not yet seen in a client (#1606, #1672, #1635).
5. **Balance numbers (welkin.md):**
   - Deck underside at 256. Fog closes from 240. Visibility in the cloud is 18 blocks (welkin.md:32-41).
   - Crossing: up at 293, down below 290. Welkin floor 272. The cloud sea's top is 296 (welkin.md:43-50).
   - Lift: from 240, span 128, rise 780, power 1.6. So 256 → about 283, 270 → 345, 300 → 530, 368 → about 1,150 (welkin.md:73-75).
   - Islands (welkin.md:114-119):

     | | Height | Radius | Tries |
     |---|---|---|---|
     | Minor | y 150–226 | 5–12 | one per 24 chunks |
     | Major | y 350–620 (sky lakes 340), underside ≥304 | 20–36 (sky lakes 18–30) | one per 16 chunks |

   - Waterfalls stop after 48 blocks and never below 320.
   - Summit: real top at least 320, nothing higher within 96 (welkin.md:216-217).
   - Thin air from y 600: about 21 min to sickness at 600, 3.5 min on the tallest summits, six bands (welkin.md:225-227). Tank: 1,000 mB lasts about 8 min.
   - Thunderheads: about once a minute per player within 384 blocks, cells of 48–112 blocks drifting at most 1.5 blocks/s. A summoned storm is 96 blocks for 5 min. Sea weather is synced every 2 s within 1,024 (welkin.md:241-258).
6. **Progression:** reach it by building or flying to 293. Aether portal (Acts 5–7) lights only in the Welkin. Gale Orrery boss at storm-watches.
7. **Status:** built, not seen in a client. OPEN: #1610 (epic), #1606, #1607, #1609, #1611, #1635, #1672, #1888.

## 9. Sky (local sun, moon, stars) and dawn effects
1. **Purpose:** the sun, moon and stars stand where they would over each place on the sphere, and day length follows the sun.
2. **Where it lives:**
   - Doc: `docs/sky.md`.
   - Rules: `libs/exile-rules` `sky/` (`Sky.place`, `LocalSeason`, `ShadedSide`).
   - Client: `ClientSky`, `RainSync`, `world/moss/`.
3. **Automated checks:** JUnit `SkyTest`, `LocalSeasonTest`, `ShadedSideTest`, `DawnMistRainbowTest`. GameTests `ShadeMossGameTest` (2), `LocalSeasonsGameTest`.
4. **Testing criteria:** `SkyTest` asserts day is over 51% everywhere all year. **Gaps:** #1688 (boot and look).
5. **Balance numbers (sky.md:12-50):**
   - Spin 24,000 ticks. Tilt 23.44°, but `sunSwing` 11.7°. `poleTurn` 50°. `sunLean` 20°.
   - Day at the Foundry 53–64%. At the equator 54%.
   - Moon: 8-day phases, orbit tilted 5.14°.
   - Waking sun 12.4°. Full day from 14.5° up.
   - Dawn mist until the sun is about 16° up. Rainbow at 42° for about 4.5 min after rain (sky.md:137-143).
6. **Progression:** none directly. It feeds seasons, migrants and Starfall Night.
7. **Status:** built, not booted. OPEN: #1688, #1689, #1691.

## 10. Seasons (land, player, NPC layer)
1. **Purpose:** the land yields by the month, stores carry the year, and towns can go hungry.
2. **Where it lives:**
   - Doc: `docs/seasons.md`.
   - Rules: `libs/exile-rules` `economy/SeasonYield`, Rust `libs/exile-sim/rules/src/econ/season.rs`, shared cases in `libs/exile-rules/src/test/resources/economy/seasons.txt`.
   - Data: `mods/exile-commons/.../exile/economy/defaults.json` (`season_yield`, `spoil`, `stores`, `off_season`, `surplus`).
   - Code: Commons `town/Settlement`, `world/DailyTick`. Serene Seasons compat lives in Core `compat/sereneseasons`.
3. **Automated checks:** `SeasonYieldTest`, Commons `SeasonsTest`, Rust `season_tests.rs` (`cargo test econ`), `SpoilageTest`, `LocalSeasonsGameTest`.
4. **Testing criteria:** grain stores fill in Reaping and run down by Hunger. Famine shock reported. **Gaps:** N3–N7 are unbuilt.
5. **Balance numbers (seasons.md:104-150):**
   - Grain yields by month (Thaw → Hunger): 0, 0, 0, 0.5, 0.5, 6, 3, 1, 1, 0, 0, 0. Full rows exist for produce, meat, fish, wool and timber; each averages 1.
   - Off-season switch below 0.5.
   - Spoil per day: fish 0.08, meals 0.10, meat 0.05, produce 0.04, grain 0.003, stores 0.005. Scaled by season: summer ×1, spring and autumn ×0.75, winter ×0.5.
   - Preserver: 0.5 meat + 0.1 salt per unit, 2 units a day.
   - Famine ladder:
     - Hungry under 75% fed.
     - People leave after 14 days under 50%.
     - Famine is declared when a quarter of the town is under 50% for 14 days.
     - Deaths begin after 28 days under 25%, one every 7 days.
     - Famine ends when a quarter of the town is back over 50% for 7 days.
6. **Progression:** this is world-wide. N5 brings campaign season (soft: spring muster, winter war at a cost).
7. **Status:** N1 and N2 built and unit-tested, not seen in a world; #2237 is closed. OPEN: #2207, #2238, #2239, #2206, #2240, #2241, #2242, #2236, #84.

## 11. Calendar (the Reckoning of the Fall) and feasts
1. **Purpose:** a lore calendar of 12 months × 14 days, with four feasts.
2. **Where it lives:**
   - Doc: `docs/calendar.md`, `docs/lore/history.md`.
   - Rules: `libs/exile-rules` `calendar/` (`Reckonings.FALL`).
   - Code: Legends `calendar/CalendarHooks`, `CalendarEvents.register`.
3. **Automated checks:** `ReckoningTest`, which fails while the rules and the Serene Seasons mapping differ.
4. **Testing criteria:** sleeping never skips a feast; each calendar day crossed fires once.
5. **Balance numbers:**
   - Year of 168 days, which is 21 moons. Year 61 is the Wake (calendar.md:14-16).
   - Feasts: Bellmorn 1st of Thaw, Starfall Night 7th of Reaping, Harvest Home 7th of Leaffall, Hearthwatch 7th of Longnight (calendar.md:48-51).
   - The world turn comes every 42 days (calendar.md:95).
6. **Progression:** Starfall Night shards appear from Act 1.
7. **Status:** built, not booted. OPEN: #1641 (feast effects). #1642 closed.

## 12. Weather and natural disasters
1. **Purpose:** WS&T is the engine. Core adds a one-question API (`Sky`) and four disasters capped by ring.
2. **Where it lives:**
   - Doc: `docs/weather.md`.
   - Code: Core `world/weather/` (`Sky`, `Wildfires`, `Floods`, `WeatherHazards`), `compat/weather2`, `mixin/weather`.
   - Rules: `weather/TornadoCaps`, `Wildfire`, `Flood`, `Exposure`, `Forecast`.
   - Legends `relief/`.
   - Data: `datapacks/exile-progression/data/weather2/recipe/`.
3. **Automated checks (weather.md:143-153):**
   - JUnit `WeatherRulesTest` (12), `ReliefRulesTest` (5).
   - GameTests: batch `exile_weather` (7), `VanillaWeatherGameTest`, `ReliefGameTest` (4, including `aFloodedTownAsksForReliefAndRemembersWhoBroughtIt`).
   - With `-PwithWeather2`, batch `exile_weather2` (2), which includes an F4 funnel capped to F0 near the Foundry.
4. **Testing criteria:** those GameTests. **Gaps:** particle rates and a spark profile are not done. The relief network (#511) is closed.
5. **Balance numbers:**
   - Tornado caps by ring: F0 Wake, F1 Settling, F2 Frontier, F3 Hardlands, full scale in the Outlands. The Deflector (Act 4) turns funnels within 150 blocks, stage 4 and up. Sensor and siren are Act 3 (weather.md:31-37).
   - Wildfire (weather.md:38-43):
     - Land is tinder after 3 dry days (1.5 in summer, 6 in winter), with temperature ≥0.5 and downfall ≤0.8.
     - A front lights 6 fires per 2 s and drifts 1–3 blocks.
     - It ends after 3 min, or 4 steps with nothing to burn.
     - At most 4 fronts burn at once.
   - Flood (weather.md:45-49):
     - Squares of 48 blocks; soil dries 4× slower than it soaks.
     - Water rises a block after 2 min of downpour, two after 4.
     - At most 1,500 blocks per square; they drain 2.5 min after the storm.
   - Exposure: a blizzard harms at thickness 0.8 or more; a fire within 3 blocks keeps it off. Sandstorm wears armour 1 point per 3 s and cuts a bare face for half a heart.
   - Relief (weather.md:92-115):
     - A town is its 96-block radius, struck at most once per kind every 6 days.
     - Losses: fire 30/25/15%, flood 20/40/30%, funnel 25/30/15% (the doc's table).
     - The Chronicle line is heard within 384 blocks.
     - Regard +12 for relief, remembered 10 days.
6. **Progression:** danger scales with ring (act).
7. **Status:** built and GameTested in dev, not seen in a client. #480, #481, #482, #510 and #511 closed.

## 13. Structures, landmarks, wayside, structure spread and structure rewrites
1. **Purpose:** our landmarks are placed in code by ring. Other mods' sparse structures get ring placement. Removed blocks inside structures are swapped for their replacements.
2. **Where it lives:**
   - Docs: `docs/worldgen.md:351-560, 801-912`, `docs/structure-rewrites.md`.
   - Code: Wilderness `world/landmark/` (`LandmarkPlacement`, `LandmarkKind`, builders, `SiteSearch`, `SpreadFinder`, `LandmarkLocate`), `DryLand`/`DryLandMixin`, `world/motif`. Core `world/rewrite/StructureRewrites` and `mixin/world/StructureRewriteMixin`.
   - Data: `data/exile_core/exile/structure_rewrites/{ledger,stations}.json`.
   - Tools: `tools/structures/gen_ledger_swaps.py`, `census.py`, `tools/worldgen/structure_spread.py` and `.json`, `mods/exile-wilderness/tools/wild_loot.py`.
3. **Automated checks:**
   - GameTests `WaysideGameTest.waysidesBuild` (all eight kinds in each facing), `LandformSiteGameTest` (3), `HungDecorGameTest`.
   - JUnit `SiteSearchTest`, `LandmarkNamesTest`, `SummitSearchTest`.
   - `structure_spread.py --check` exists but is not in CI.
4. **Testing criteria:**
   - `/exile_wilderness landmarks`, `goto <set>`, `build <kind>`; `/locate` works through `LandmarkLocate`.
   - Lens tours `wayside`, `landmarks`, `wayside-build`.
   - **Gaps:** #158 (other mods' story structures have a copy inside the border), #596.
5. **Balance numbers:**
   - Landmarks: at least 2 per ring, copies at least 3,500 apart, spacing +20% per circle out (worldgen.md:806-810).
   - Foundry exclusion: 512 radius, 32 chunks (worldgen.md:64-66).
   - Wayside spread is spacing/separation in chunks (worldgen.md:872-879): cold camp 26/9 to 3,000; shrine 30/10; old well 34/12 to 5,400 (shaft at most 44 deep); hunter's stand 30/10; apiary and sheepfold 36/12 to 5,400; survey post 36/12 to 3,000. Relay pylons are 15% broken near the centre and 80% at 4,600+.
   - Structure spread thresholds: `min_attempts` 8, `edge_margin` 128, `steer_max` 320, `dense_attempts` 2000. Overworld sets: keep 93, thin 180, skip 97, convert 4. Nether: convert 3.
   - DryLand refuses a start within 8 blocks of water (worldgen.md:745-753).
   - Redwood classes: young 1×1, 22–32 tall, 2 per chunk; mature 3×3, 45–70, 1 per chunk; great 5×5, 80–110, 1 in 3 chunks; elder 7×7, 130–170, 1 in 28 chunks (worldgen.md:614-619).
6. **Progression:** the Sealed Gate (End portal) is in the Hardlands; strongholds are gone. Each landmark's act is in worldgen.md's table.
7. **Status:** built. OPEN: #158, #1864-family follow-ups.

## 14. Named geography, regions and the atlas/gazetteer
1. **Purpose:** seeded names for regions, seas, rivers, lakes and peaks, all unique and with no "the". Regions can carry baronies.
2. **Where it lives:**
   - Doc: `docs/worldgen.md:912-1180`, `docs/naming.md`.
   - Code: Wilderness `geo/NameBook`, `geo/Regions`, `world/places/NameLedger`, `world/gazetteer`, `world/atlas`.
   - Data: `voices.json`, `overworld.json` (geography).
3. **Automated checks:** JUnit `NameBookTest`, `UniqueNamesTest`, `RegionsTest`, `RegionShapesTest`, `RegionLinksTest`, `RegionCostTest`, `RegionSurveyTest`, `RegionFeaturesTest`, `RegionFeaturesOnASeedTest`, `LandmassTest`, `VoiceTest`, `SiteNameTest`, `MapInkTest`, `DiscoveryXpTest`, `AtlasPlacesTest`, `RealmLandsTest`, `PrivilegedTest`, `PeopleWordsTest`.
4. **Testing criteria:**
   - The BC2027 export before the fix had 694 of 970 names starting with "the" and 60 repeats; the target is 0 of each (worldgen.md:927-930).
   - After 48 draws a name takes a numeral.
5. **Balance numbers:** discovery XP totals twice the level-99 XP (13,034,431). `ring_growth` ×3 per ring out. Streams weigh 0.25 (worldgen.md:1063-1068, 235).
6. **Progression:** sextant reveal (#130).
7. **Status:** built. OPEN: #485.

## 15. World map (web export) and globe viewer
1. **Purpose:** a post-generation web map: 2D, 3D globe and cutaways.
2. **Where it lives:** `docs/worldmap.md`. Code in `world/worldmap/` plus `viewer.html`. Also `tools/globe/`.
3. **Automated checks:** none. It feeds `biome_audit.py`.
4. **Testing criteria:**
   - `/exile_wilderness worldmap [step] [radius]`, `worldmap quick`, `worldmap probe`.
   - Default step 16. Each layer below gets its own step: Undergarden 8, Nether 4, Core 2.
5. **Balance numbers:** graticule every 15° of latitude and 30° of longitude.
6. **Progression:** dev and admin tool only.
7. **Status:** built. The kingdom layer waits on #1420.

## 16. Via Romana roads and settlement roads
1. **Purpose:** Via Romana is the one road system for players, towns and traders. Town rail links were cut (decision 2026-12-01).
2. **Where it lives:**
   - Decision: `docs/decisions/00b-decisions-moved-2026-12-01.md:7`.
   - Code: Commons `compat/ViaRomanaRoads`, `world/RoadNetwork`, `world/RoadWorks`, `world/TownLinks`.
   - Mod: `pack/mods/via-romana.pw.toml`.
   - History roads: rules `world/FeederTree`, `Geo.way` (lore-generation.md:133-138).
3. **Automated checks:** JUnit `RoadsTest`, `RouteTest`, `RoutePlannerTest`, `TransportTest`, `CartWayTest`, `FeederTreeTest`. GameTest `FerryGameTest` (3).
4. **Testing criteria:** traders walk charted roads. **Gaps:** no GameTest of a road being laid. Road encounters are #1699 (open).
5. **Balance numbers:** history roads join towns whose tie is 45 or more, and never cross the sea (lore-generation.md:133).
6. **Progression:** Crown faction content. Realm roads (#1948) are built and compiled.
7. **Status:** wired. #1462 closed.

## 17. Dynamic Trees
1. **Purpose:** every overworld tree is a Dynamic Trees tree, orchards included.
2. **Where it lives:** `pack/mods/dynamictrees*.pw.toml` (with Quark and Terralith add-ons), `docs/progression/DESIGN-CALLS.md:700-704, 1109-1112`, `tools/pack-audit/static_trees.py`.
3. **Automated checks:** `static_trees.py` in CI, but only when a `pack-run` exists.
4. **Testing criteria:** no static trees in the overworld.
5. **Balance numbers:** our redwood squares are 1×1 to 7×7; Dynamic Trees tops out at 3×3, so great and elder redwoods stay ours.
6. **Progression:** none stated.
7. **Status:** built. #1235 closed.

## 18. Seasonal migrants (animals)
1. **Purpose:** herds and flocks follow latitude and season.
2. **Where it lives:** `docs/migrants.md`. Rules `migration/Migration`. Wilderness `world/migrants/Migrants`, `client/migrants/Flocks`. Data `data_maps/entity_type/migrant.json`.
3. **Automated checks:** `MigrationTest`.
4. **Testing criteria:** an animal a player has touched never leaves.
5. **Balance numbers:** goose summers at 60°, winters at 25°; reindeer 75°/45°; bison 55°/30°; each with a 30° spread. Geese V's fly 150–200 up (migrants.md:11-13, 27).
6. **Progression:** hunting seasons.
7. **Status:** built. #1780 closed.

## 19. Portals (Exile Portals spike)
1. **Purpose:** see-through, constrained portal windows to replace Immersive Portals.
2. **Where it lives:** `mods/exile-portals-spike` (README and `report/results-run2.txt`, `results-run3.txt`), `docs/globe.md:276-334`.
3. **Automated checks:** none.
4. **Testing criteria:** the spike's numbers (below). Lens tour `portals`.
5. **Balance numbers:**
   - Under Sodium a window costs 0.1 ms GPU and 0.5 ms CPU for an 83k-quad box. A crossing compiles in about 230 ms (globe.md:294-295).
   - A whole-box rebuild took 426 ms; the fix is remeshing per section (globe.md:307).
   - Iris recompiles on every dimension change: 2.3–3.7 s (globe.md:314).
   - Windows are at most 8×8. Far-side chunks are ticketed within 64 blocks (globe.md:285-286).
6. **Progression:** needed for see-through holes, realm portals and the ziggurat's Egress.
7. **Status:** spike done 2026-12-01 ("go, with changes"). OPEN: #1572, #1577, #1601, #1611.

## 20. Foundry surroundings (the Wake start area)
1. **Purpose:** a guaranteed land start, the Wake Hall door opening onto trees, and the Grove of Einhar.
2. **Where it lives:** Frontier `foundry/` (`WakeGrove`, `WakeStair`, `FoundryWorld`), `docs/grove-of-einhar.md`, `docs/worldgen.md:60-77`.
3. **Automated checks:** Frontier GameTests `FoundryGameTest`, `FoundryClearingGameTest`, `FoundryLabyrinthGameTest`, `FoundryStoneGameTest`, `WakeGroveGameTest`, `WakeStairGameTest`, `EinharsGroveGameTest`, `ArrivalGameTest`.
4. **Testing criteria:** those GameTests. Lens tours `wake`, `wake-stair`.
5. **Balance numbers:**
   - The Foundry box spans x and z from −57 to 57, y 24 down to −28.
   - Turf pad: Frontier raises one when fewer than 12 fibre plants or 3 trunks stand within 32 blocks.
   - The grove reaches 192 blocks.
6. **Progression:** Act 0.
7. **Status:** built.

---


# Performance and memory

## P1. Graphics profiles and FPS
1. **Purpose:** five graphics profiles; Auto steps down when the game runs slow.
2. **Where it lives:** `docs/performance.md`, `config/exile_core/graphics.json`, `tools/perf/jfr_hot.py`. Rules `perf/` (`PerfRulesTest`, `ManualPinsTest`). Lens tours `perf`, `smooth`, `memory`.
3. **Automated checks:** `PerfRulesTest`, `ManualPinsTest`.
4. **Testing criteria:** `screenshots/lens-perf.tsv` records mean, median, 1%-low and worst frame.
5. **Balance numbers:**
   - Target: 60 fps with shaders, 90 without, at 12 chunks on a mid-range laptop (performance.md:4-5).
   - Auto floors: 30, 40, 50 and 45 fps. Window 30 s, two windows in a row. Floor never above 85% of the cap. Capped at Medium with fewer than 6 threads, under 5.5 GB heap or under 12 GB RAM (performance.md:24-36).
   - Render/simulation distance: 6/5, 8/6, 12/8, 12/8.
6. **Progression:** none.
7. **Status:** built. OPEN: #1333.

## P2. Memory budget (8 GB hard cap)
1. **Purpose:** `-Xmx8G`, client and server.
2. **Where it lives:** `docs/memory-budget.md`. `pack/tools/boot-test.sh:65-69` (`BOOT_XMX` default 8G, StringDeduplication, SoftRefLRUPolicyMSPerMB=100, GC log). Exile Lens client runs.
3. **Automated checks:** the boot test under 8G (manual, through the game slot).
4. **Testing criteria:** a boot that fits only with more than 8 GB is a regression.
5. **Balance numbers:**
   - Server: 3.7 GB live, then 2,536 MB after the cuts.
   - Client idle: 5.78 GB. Played save: 6.2–6.5 GB. Peak 14.5 GB while loading, so players need a 16 GB machine (memory-budget.md:29-41, 117, 145).
   - Block states: about 1 GB for 2.28 M states.
6. **Progression:** none.
7. **Status:** fits. OPEN: #1358, #1361, #1263.

## P3. Worldgen and simulation cost budgets (cross-reference)
- Drainage first read: 58–106 s (#1619).
- Sphere noise fill: against a 10% criterion (#1637).
- Ring niche sampling: "seconds", cached in `RingCache`.
- `SiteSearch` does 38% fewer height scans (performance.md:125).
- MineTorio resource patches take 8–13% of worldgen (#1392).
- Realm turn under 50 ms. 300-year history at most 5 s. Measured clock 2 ms a tick.
- SpacetimeDB: nothing per tick.
- World-creation progress bar: #1703 (open).
