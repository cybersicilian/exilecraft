# Simulation and society

Part of the [master list](../README.md): the SpacetimeDB simulation, lore, the Exile AI, Skald, conlangs, names,
settlements, townsfolk, economy, homes, companies, factions, capitals, realms, crime, quests and invasions. Shared
findings (CI, doc drift) are in [world.md](world.md) section 0. Surveyed 2026-12-04; nothing booted.

# Simulation

## B1. SpacetimeDB world simulation (exile-sim)
1. **Purpose:** the off-screen ledger (politics, war, history, economy between towns, unloaded factory lines), in Rust, one database per server.
2. **Where it lives:**
   - Docs: `docs/spacetime.md`, `docs/spacetime-factory-1757.md`.
   - Code: `libs/exile-sim/rules` (crate; `econ/`, `realm/`, `factory.rs`, `tests/golden.rs` with fixture `tests/fixtures/featured_40.jsonl.gz`), `libs/exile-sim/module` (tables and reducers; `check.py`, `local.sh`), `libs/exile-sim/view` (web view), `libs/exile-sim/spike`, `libs/exile-sim/new-server.sh`.
   - Game link: Core `ExileServices.sim()` over `java.net.http`, config `config/exile_core-sim.toml`; Legends `realm/RealmSeasons`.
3. **Automated checks:**
   - Rust: 47 tests, including golden histories event for event against the Java.
   - JUnit: `SimClientTest`, `SimLiveTest`, `SpacetimeLoginTest`, `GoldenHistoryTest`, `AnnalsResumeTest`, `RealmContractTest`.
   - `module/check.py` needs a live server. None of these run in CI.
4. **Testing criteria (spacetime.md):**
   - Same seed gives the same events.
   - A deed counts once, and a cut link loses nothing.
   - An older save rewinds, kept for the last 8 turns.
   - A second identity sees nothing.
   - **Gap:** the JSON WebSocket row transport is not implemented; the link uses HTTP.
5. **Balance numbers:**
   - Calls: nothing calls per tick. The view holds at most 400 seasons. A call is capped at 2 MB over HTTP.
   - Local speed: 1,200 seasons in 7.8 s, a season in 32 ms, the ledger (224 KB, 298 sites) read in 29 ms.
   - Maincloud: median 99 ms, p95 147 ms, worst 390 ms. The free plan gives about 3M calls, 12.5 GB out and 1 GB a month; Pro is $25.
   - Size: 300 regions → 97 KB of lands, 502 KB of state after 300 years. A view over 26,300 events costs 42 ms, so use `fresh_events`.
   - History runs in slices of about 16 ms (120 slices took 2.6 s).
   - Measured clock: 1,000 components cost 0.013 ms a tick. A live season costs 1.96 ms.
6. **Progression:** runs from world creation. Each season is reported by the game's calendar.
7. **Status:** rules, module and HTTP link built locally. Nothing published to Maincloud (Ian's call each time). #1753, #1754, #1755 and #1773 closed. OPEN: #1442 (epic), #1756 (story rules in Rust), #1757 (factory lines; the database half is done), #2216, #1770, #1774.

## B2. Factory simulation engine (Manifold measured clock)
1. **Purpose:** unloaded factory lines run at measured rates.
2. **Where it lives:** `docs/simulation-engine.md`, `mods/manifold`, rules crate `factory.rs`.
3. **Automated checks:** Manifold JUnit (9 tests, plus `AdapterTest`, `MeasuredClockTest`). Rust `factory_tests.rs` (7).
4. **Testing criteria:** `AdapterTest` fits 100 adapted lines inside 2 ms.
5. **Balance numbers (simulation-engine.md):**
   - Budget: 2 ms a server tick (line 121). A measured step every 20 ticks. At most 5 steps (100 ticks) of dilation (line 146).
   - Cost: 1,000 components 0.013 ms average (maximum 0.015 ms), 0.026 ms for the whole engine; 10,000 cost 0.55 ms (lines 157-158).
   - Fluid edge: 16,000 mB tank, 250 mB a tick (line 88).
6. **Progression:** cross-cutting.
7. **Status:** the clock is built. Game hand-over is #2216 (open); #2214 and #2215 are closed.

## B3. Deep history and lore generation (Realm R7, lore from places)
1. **Purpose:** about 300 years of Dwarf Fortress-style history on the real land features, writing a site ledger (ruins, battlefields, vaults, shrines, lairs), names with their eras, and roads.
2. **Where it lives:**
   - Docs: `docs/lore-generation.md`, `docs/realms.md:267-283`, `docs/lore/history.md`, `mods/exile-core/src/main/resources/data/exile_core/exile/books/`.
   - Rules: `libs/exile-rules` `realm` (`History.run`, `RealmState.sites`, `calc.SiteNames`).
   - Code: Wilderness `geo/RegionFeatures`. Legends `record/` (Founding Record), `chronicle/`.
   - Rust: `realm/history/*`.
3. **Automated checks:** JUnit `RealmHistoryTest`, `RealmPlacesTest`, `RealmSitesTest`, `RealmBeastsTest`, `RealmPlotsTest`, `RealmGeoTest`, `RealmStepsTest`, `GoldenHistoryTest`, `FoundingRecordTest`, `ChronicleTest`, `AnnalsTest`. GameTests `HistoryGameTest` (2), `HistoryPerksGameTest` (8).
4. **Testing criteria:**
   - `RealmPlacesTest`: 55 of 72 seats stand on a feature their people want (lore-generation.md:73).
   - Seed 1 on the 40-land fixture over 300 years gives 9 beasts, 129 raids, 9 slain and 18 people killed (line 189).
5. **Balance numbers:**
   - 300 years at four turns a year. The deep history is years 240–1 before the Fall, then the Founding Record years 1–60, and the Wake in year 61.
   - Ruins are resettled after a generation (20 years). Living memory is 30 years.
   - Lore-feature read: 36 regions within 2,500 blocks read in 2.7 s.
   - Budget: `RealmPerfTest` asserts 300 years ≤ 5,000 ms CPU (line 31).
6. **Progression:** world creation. The Chronicle and the Archive read it from day 1.
7. **Status:** rules built. Sites saved with the world, but nothing builds them yet. OPEN: #1421, #1634, #1674, #1677, #1694. Closed: #1632, #1633, #1678, #1682, #1700.

## B4. Exile AI (director, judge, writer) and the pace
1. **Purpose:** questlines, figures, events and letters from the ledger, with RimWorld-style pacing. The writer is Claude; the judge is Jev.
2. **Where it lives:**
   - Doc: `docs/exile-ai.md`.
   - Rules: `libs/exile-rules` `story` (Director, `Pacing`, archetypes) and `ai` (Writer contract).
   - Code: Core `ai/` (`ExileServices.ai()`), Legends `pace/`.
   - Config: `exile_core-server.toml [ai]`.
3. **Automated checks:** JUnit `StoryDirectorTest`, `StoryFactsTest`, `StoryVarietyTest`, `PacingTest` (including `aYearKeepsItsRests` and `aLongQuietEndsByItself`), `StoryAdaptTest`, `EventBudgetTest`, `StoryBondsTest`, `StoryIntriguesTest`, `StorySitesTest`, `JevJudgeTest`, `JevLiveCheckTest`, `BreaksTest`.
4. **Testing criteria (exile-ai.md:526-535):**
   - Same seed gives the same skeletons.
   - Every role is cast from the ledger, with at least 2 endings by different verbs.
   - The fact check rejects an invented name.
   - An offline world runs on templates.
   - In game: hear a rumour and follow it.
5. **Balance numbers:**
   - Pace: a rest of 5 seen days; 10 after two loud moments within 14 days. Each quiet day adds +10% odds, to at most ×1.5. Hurt heals over 14 seen days. Wealth counts stock above a 4-day target (exile-ai.md:156-166).
   - Plots: 5‰ a season per point of lean, 4% found per season, 70% succeed, at most 1 per 8 lands (line 453).
   - Budget: at most 2 questlines a realm a season, and 1 event a day per player (lines 167, 460).
   - Cost: $25–40 per world over about 400 calls. The room judge has 50 calls a day (lines 520-521).
6. **Progression:** sagas are threaded across the act bands.
7. **Status:** planned or rules-only. Closed: #1655, #1695, #1696, #1697, #1718, #1719, #1720. OPEN: #1649, #1656 (state not checked), #1658, #1660, #1662, #1664, #1665, #1698, #1699, #1716, #1721.

## B5. Skald (quest scripting language)
1. **Purpose:** a scripting language for quests, triggers and patches. The TypeScript compiler targets Java and TypeScript; Curve proves the laws.
2. **Where it lives:** `docs/quest-script.md`, `tools/skald/` (`curve/`, `src/core`, `src/vocab/realm.ts` is a stub, `samples/heirlooms.skald`, `bench/`).
3. **Automated checks:** `receipt.py --check` and `--self-test` in CI. `bun test` (`compile.test.ts`, `forms.test.ts`) is not in CI.
4. **Testing criteria:** the sample compiles, and each check fails on a bad sample. P5: patches commute, and conflicts name both positions.
5. **Balance numbers:** none.
6. **Progression:** none yet.
7. **Status:** P0 built (#1723 closed). The design doc's status is stale. OPEN: #1722.

## B6. Conlang toolchain and Languages/Linguistics skill
1. **Purpose:** plug-and-play `.conlang` languages (lexicon, grammar, translator, script, culture) inferred from a seed file. In game, tongues are learned by substitution.
2. **Where it lives:**
   - Docs: `docs/conlang.md`, `docs/conlang-culture.md`, `docs/languages.md`.
   - Tools: `tools/conlang/` (README, `font/`, `culture/`, `infer/`, `tests/`, `examples/` with 10 languages: hesk, hill-tazhri, kesh, lirenna, ostrak, osv-test, sarn, tazhri, varr, vessan).
   - Game data: `mods/exile-core/src/main/resources/data/exile_core/exile/tongues/`.
3. **Automated checks:**
   - Python: `tools/conlang/tests/` (test_english_forms, font, infer, logograms, mask, numbers, register), `culture/test_culture.py`, `conlang.py check examples/*.txt` (the golden `[examples]`).
   - JUnit: `TongueTest`, `ScriptTest`, `GeneratedScriptTest`.
   - **None of these are in CI.**
4. **Testing criteria:** golden translations round-trip both ways. `test_infer.py` fails until a new switch has its Route.
5. **Balance numbers:** none.
6. **Progression:** the Linguistics skill (#1724).
7. **Status:** tool built. Lanes #2173–#2176 and #2199. OPEN: #1724. #2176 closed.

## B7. Naming engine (Peoples)
1. **Purpose:** one engine for every person and place, mixing racial, syllabic, phonetic and other layers.
2. **Where it lives:** `docs/naming.md`. Rules `libs/exile-rules` `names/`. Peoples data in `exile_legends/.../realm/peoples/{artificer,hollowed,settler,starwatch}.json`.
3. **Automated checks:** `PeoplesTest`, `NameGenTest`, `NamingTest`, `UniqueNamesTest`. GameTest `NameTagGameTest`.
4. **Testing criteria:** a town of 50 rarely repeats a name.
5. **Balance numbers:** population weights per culture (naming.md:18-19).
6. **Progression:** none.
7. **Status:** built. OPEN: #1540.

## B8. History skill / Chronicle timeline
1. **Purpose:** a Scholar skill showing the Chronicle on a timeline, local and global.
2. **Where it lives:** `docs/history-skill.md`, Legends `chronicle/`.
3. **Automated checks:** `HistoryPerksGameTest` (8), `HistoryGameTest` (2).
4. **Testing criteria:** as the GameTests.
5. **Balance numbers:** none found.
6. **Progression:** the realms' 300 years join the timeline after #1421 (#1726).
7. **Status:** built. OPEN: #1724.

---


# Society

## C1. Settlements (steadings, hamlets, hubs) and town tiers
1. **Purpose:** primitive, post-collapse settlements placed by ring. Hubs grow through their builder.
2. **Where it lives:**
   - Doc: `docs/worldgen.md:533-609`.
   - Code: Commons `town/Settlement` (`grow`), `Migration.destination`, `economy/Tier.java`, `world/SettlementData`, `world/DailyTick`, `world/TownBuildings`. Wilderness `city/` (planner, used by the capitals).
3. **Automated checks:** JUnit `TownTest`, `TownsfolkArrivalTest`, `RoomTest`, `CellRoomTest`, `KeepingTest`, `CityPlannerTest`. **No settlement-placement GameTest; none can exist yet** (§0 item 5).
4. **Testing criteria:**
   - `/commons found`, `/commons step`, `/commons info` (free bedrooms).
   - The doc says "each house type ships with a room-scanner game test". **Not found** for settlements.
5. **Balance numbers:**
   - Tiers (`mods/exile-commons/.../economy/Tier.java:9-12`):

     | Tier | Population | Needs | Chunks kept |
     |---|---|---|---|
     | Hamlet | 0 | — | none |
     | Village | 6 | — | 3×3 |
     | Town | 15 | mill, smithy | 5×5 |
     | City | 30 | + train station, powered workshop | 7×7 |

   - Per-ring counts (worldgen.md:587-589):

     | Size | People at start | Wake | Settling | Frontier | Hardlands | Outlands |
     |---|---|---|---|---|---|---|
     | Steading | 1–2 | 8 | 12 | 12 | 8 | 4 |
     | Hamlet | 3–5 | 2 | 3 | 3 | 2 | 1 |
     | Hub | 6–10 | 0 | 1 | 1 | 1 | 0 |

   - Spacing: hubs ≥2,500 apart, hamlets ≥600, steadings ≥250 (worldgen.md:593-594).
   - Hubs generate with 3–5 derelict houses.
   - Town ground is a 96-block column (#29).
6. **Progression:** a hub reaches town tier by itself; a city needs player tech (rail, power).
7. **Status:** the Commons town and tier logic is built. Worldgen settlements are **designed, not built**. OPEN: #131, #469.

## C2. Townsfolk roster, arrivals, jobs, needs
1. **Purpose:** Terraria-style arrivals: specialists, founders of core trades, then anyone. 13 core trades plus market trades.
2. **Where it lives:** `docs/townsfolk-roster.md`, `mods/exile-commons/docs/specialists.md`, Commons `town/`, `resident/`, Legends `folk/`, `family/`, `talk/`.
3. **Automated checks:** JUnit `TownsfolkArrivalTest`, `TownWantsTest`, `ChildrenTest`, `SpecialistVerbsTest`, `FolkRulesTest`, `FamilyRulesTest`, `TalkRulesTest`, `WordRulesTest`, `BreaksTest`, `FolkTest`, `GrapevineTest`. GameTests `BuilderCommissionsGameTest` (2), `EmpathSightGameTest`, `ShowingGameTest`.
4. **Testing criteria:** the Census Board ticks and crosses. A lectern built into a house with a spare bed brings a scribe.
5. **Balance numbers (townsfolk-roster.md:10-17):** at most 1 arrival a dawn. Fed means 2 days of food a head; content means mood 40 or more.
6. **Progression:** specialists unlock on boss flags.
7. **Status:** built. OPEN: #2155 (artisans at their stations).

## C3. Travelling merchants
1. **Purpose:** lasting merchants who walk circuits between linked towns and replace the wandering trader.
2. **Where it lives:** `docs/townsfolk-and-merchants.md:105-125`, Legends `roads/Merchant`, `MerchantRules`, `MerchantCircuits`.
3. **Automated checks:** JUnit `MerchantsTest`, `RoadsTest`. GameTest `MerchantCoinsGameTest` (Commons, 2).
4. **Testing criteria:** a killed merchant is gone for good and is named in the Chronicle.
5. **Balance numbers:**
   - 1 merchant per 2 links, at most 12. Each remembers the last 3 towns and stays half a day.
   - They buy at 80% of the town's price. Goodwill takes up to 15% off.
   - The Trading Post lists merchants within 24 blocks.
6. **Progression:** none stated.
7. **Status:** built.

## C4. Economy (markets, coins, inflation, the economy simulation)
1. **Purpose:** town markets with prices from stock, four bead coins, and one server price level.
2. **Where it lives:** `docs/economy.md`. Commons `economy/` (`CommodityRegistry`, `Tier`, `PriceLevel`, `WorldEconomy`), data `exile/economy/{defaults,money,appetites}.json`. Rust `econ/`.
3. **Automated checks:** JUnit `EconomyTest`, `InflationTest`, `TownTradeTest`, `TownTradeLawTest`, `ShopLotsTest`, `EconomyCurvesTest`, `HouseholdsTest`. Rust econ tests. GameTests `TownShopGameTest` (7), `TradePostGameTest`, `CoinTurretGameTest`.
4. **Testing criteria:** `/commons economy`.
5. **Balance numbers:**
   - Beads: 100 of each are worth one of the next.
   - Lots of about 32 copper, at most 16 lots a visit.
   - Commodity base prices: grain 2, produce 3, meat 6, fish 5, wool 4, timber 3, stone 2, fuel 4, tools 60 (`CommodityRegistry.java:42-55`).
6. **Progression:** goods above a town's tier are not offered.
7. **Status:** built. OPEN: #2206, #2207.

## C5. Houses and homes (room scanner)
1. **Purpose:** find, score and name a player's home.
2. **Where it lives:** `docs/houses.md`, Core `house/`, Commons `room/`, rules `HouseTest`, `RoomTest`.
3. **Automated checks:** `HouseTest`, `RoomTest`, `RoomFloorsTest`, `AestheticsTest`, `BedRightsTest`, Commons `RoomAppraiserTest`, `RoomViewsTest`.
4. **Testing criteria:** `HomeScore.problems` returns the room-rule failures.
5. **Balance numbers (houses.md:8-30):**
   - A room is enclosed when the fill stays under 4,096 blocks. Room rule: at least 24, at most 750, height at least 2.
   - A house is up to 12 rooms. The best 8 count; a second room of a kind adds +25%.
   - Bare walls ×0.6. Home multiplier 1.0–3.0.
   - Rescans 3 s after a change, then 65 s. A scan needs walls on all four sides within 48 blocks.
   - Rent a room: 7 days.
6. **Progression:** none stated.
7. **Status:** built.

## C6. Companies (parties, player houses, rubber band)
1. **Purpose:** parties on the road and player guilds, made of characters rather than accounts.
2. **Where it lives:** `docs/companies.md`. Rules `company/CompanyRulesTest`.
3. **Automated checks:** `CompanyRulesTest`. **The GameTest for shared progress is still to write** (#262).
4. **Testing criteria:** the same gesture back accepts the offer within 1 minute.
5. **Balance numbers:** `party.size` 8 (range 2–32), `shareRange` 48 blocks, `rubberBand.lead` 0.25, `minLead` 5, `payback` 0.5.
6. **Progression:** none stated.
7. **Status:** built, not booted. Follow-ups #1847, #1848, #1849.

## C7. Characters (sleepers, species, backgrounds; per-character standing)
1. **Purpose:** several characters per account. Standing, crime records and claims are kept per character.
2. **Where it lives:** `docs/characters.md`. Core `character/`, rules `character/`, data `exile_core/exile/characters/`.
3. **Automated checks:** `CharacterRulesTest`, `CreationTraitsTest`, `DialogueTagsTest`, `FolkTest`.
4. **Testing criteria:** the first character's id is the account UUID, so data from before characters migrates to it.
5. **Balance numbers:** 3 character slots by default.
6. **Progression:** none stated.
7. **Status:** built (#1643).

## C8. Core factions, peoples' standing and reputation
1. **Purpose:** four core factions (the Crown, the Starwatch, the Hollowed, the secret Vigil), each with ranks, order lines and a quartermaster. Standing is per character and per town.
2. **Where it lives:** `docs/factions.md`, `docs/mob-uses-and-factions.md`. Legends `factions/`. Rules `FactionStandingTest`.
3. **Automated checks:** JUnit `FactionTest`, `FactionStandingTest`. GameTests `FactionGameTest` (3), `EnvoyGameTest` (2), `RecruitGameTest` (4), `DelverGameTest` (2).
4. **Testing criteria:** the core factions have **no tests yet**; the existing tests cover the eight peoples-as-data factions.
5. **Balance numbers:** 4 ranks per faction (rank 4 is the lead). Order lines have 5 beats across 5 act bands (I = Acts 0–2).
6. **Progression:** seats are Ashford (ring 1), Aelaris (ring 3) and Vrakgath (ring 5). The Vigil matters at Act 9–10.
7. **Status:** designed. OPEN: #2111, #2113, #2115, #2117, #2119, #1239.

## C9. Capitals
1. **Purpose:** three walled faction cities, one each per world.
2. **Where it lives:** `docs/capitals.md`, `docs/capitals/jev-*.md`. Wilderness `city/` and `world/capital/`. Data `exile/capitals/<culture>.json`, `decor_palettes/capital_<culture>.json`. Tools `tools/capitals/jev.py`, `tools/decor/check_decor_palettes.py`.
3. **Automated checks:** `CityPlannerTest`, `check_decor_palettes.py` (not in CI), and the Jev audit of every room.
4. **Testing criteria:** 98% of rooms judged to the right purpose (97% on the holdout).
5. **Balance numbers (capitals.md:5-9, 22, 46):**

   | City | Ring band | Buildings | Rooms | Towers |
   |---|---|---|---|---|
   | Settler (Ashford) | 1,600–2,800 | 60 | 121 | 21 |
   | Starwatch (Aelaris) | 3,400–5,000 | 50 | 112 | 20 |
   | Hollowed (Vrakgath) | 5,800–7,400 | 50 | 65 | 23 |

   - Site: at most 6% water, at most 16 blocks of ground spread (10th–90th percentile), footprint sampled every 14 blocks.
   - Jev audit cost: $0.638 over 5,995 calls.
6. **Progression:** Act 1, Act 3, Act 5.
7. **Status:** built.

## C10. Realms (holdings, the world turn, war, titles, artifacts, the Archive)
1. **Purpose:** politics above the town: houses, baronies, duchies and kingdoms, opinion, succession, the seasonal world turn, war, rumours.
2. **Where it lives:** `docs/realms.md`, `docs/plans/realm-politics-deepening.md`. Rules `libs/exile-rules` `realm`. Legends `realm/` (`RealmSeasons`, `RealmHamlets`, `RealmRumours`, toll, law). Commons `world/TownRealms`. Rust `realm/`.
3. **Automated checks:** the Realm* JUnit tests listed in B3, plus `RealmTradeTest`, `RealmLawsTest`, `TollPostTest`, `RealmPerfTest`. GameTests `TollGameTest` (6), `HunterGameTest` (3).
4. **Testing criteria:**
   - `/legends realm`, `/legends realm turn`.
   - Done-when for #1423: see it in a world against `libs/exile-sim/module/local.sh`, then talk *news* in a town.
5. **Balance numbers:**
   - A turn costs under 50 ms a season for about 12 realms (realms.md:230; `RealmPerfTest.java:49` asserts `ms < 50`).
   - Rumours reach within 3 km. Chronicle salience 30 or more. A raised hamlet has 3 settlers, raised once its chunk and the 8 round it are loaded (realms.md:476-483).
6. **Progression (realms.md:431-441):**
   - Act 0: rumours only.
   - Act 1: banners.
   - Act 2: seat, tithes, mandates.
   - Act 3: titles, Archive.
   - Acts 4–5: wars.
   - Acts 5–7: champion and envoy, artifacts.
   - Act 7+: crowns.
7. **Status:** rules built. The live turn is built and compiled, not seen in a world. OPEN: #1420, #1421, #1423, #1424, #1425, #1426, #1428, #1441, #1845.

## C11. Crime and law
1. **Purpose:** ownership, witnesses, heat, the watch, fences, courts, warrants, dungeons and bounty hunters.
2. **Where it lives:** `docs/crime/` (README, law, watch, stores, talk, thief, realm), `docs/realms.md` R10. Rules `crime/`. Commons `law/`, `law/watch`, `law/fence`, `law/talk`, `pickpocket/`. Core `pickpocket/`, `lockpick/`, `api/CrimeAccess`. Legends `realm/law/`.
3. **Automated checks:**
   - JUnit: `CharterTest`, `FenceRulesTest`, `PersuasionTest`, `HeatTest`, `LawRulesTest`, `RealmLawTest`, `WatchRulesTest`, `PickpocketRulesTest`, `LockRulesTest`, `PickSessionTest`, `BreakInsTest`, `NoticeTest`, `StealthMeterTest`, `TalkLinesTest`.
   - GameTests: `LawGameTest` (5), `WatchGameTest` (4), `DungeonGameTest` (4), `FenceGameTest` (3), `PickpocketGrudgeGameTest` (3), `HunterGameTest` (3), `CrimeSkillsGameTest`, `CrimePerksGameTest`.
4. **Testing criteria:** the "one crime, end to end" flow in `docs/crime/README.md`.
5. **Balance numbers:**
   - Witnesses see 16 blocks (crime/law.md:58). Guards see 24 (watch.md:44).
   - Shadowing: 30 s at about 7 blocks, then 3 min before that guard shadows you again (watch.md:52-53). The stop comes at 3 blocks.
   - A bribe costs 60% of the fine (watch.md:73). On the Payroll: 3 bribes, holding 7 days (watch.md:86-87).
   - Walking away: 10 blocks or 20 s means you resist, worth 2 heat (watch.md:90-93).
   - Sentence at least 20 s. Four minutes or more goes to the dungeon, 16 blocks down (realm.md:56-58).
   - Heat spreads: half to the lord, a quarter to the liege, an eighth to the crown. Petty crime is 1 heat; a strict town's murder is 8 heat, a 4-heat warrant (realm.md:24-27).
   - Bounty hunters: 1, plus 1 per 10 heat past outlaw, at most 4, set down 28–40 blocks away, calling out within 16 (realm.md:75-78).
   - Fence bonuses up to 30%, 20% and 20% (stores.md:40-41).
6. **Progression:** the Vigil's content. The crime skills come in niche wave 5 (#1501).
7. **Status:** built, GameTests written. OPEN: #1427, #1501.

## C12. Observed artisans (watching teaches) and lessons
1. **Purpose:** watching a better NPC artisan work pays XP, and skilled townsfolk sell lessons.
2. **Where it lives:** `docs/station-work.md:236-270`. Core `work/Watchers`, Commons `world/TownLessons`. Rules `work/Watching`, `work/Lessons`.
3. **Automated checks:** `WatchingTest`, `LessonsTest`, `StationPaceTest`, `WagesTest`.
4. **Testing criteria:** nothing comes until the worker is 5 levels above you.
5. **Balance numbers:**
   - Watching: within 8 blocks and about 25°, with input in the last minute.
   - 1 XP a stroke at a 10-level gap, up to 3 at 30. The 20th paying stroke pays half; nothing after 120 a day. Plus 1 Observation XP a stroke.
   - Lessons: 25–75 XP, cost 2 copper per teacher level × the price level, one a day per teacher.
6. **Progression:** none stated.
7. **Status:** built. OPEN: #2155, #2143.

## C13. Quests and progression plot (Leads → advancement tabs)
1. **Purpose:** an advancement tab per act, nodes for the old leads. Party of 2–8.
2. **Where it lives:** `docs/leads-plot.md`, `docs/progression/advancements.md`, `tools/advancements/tabs/`.
3. **Automated checks:** `tools/advancements/gen.py --check` in CI.
4. **Testing criteria:** each tab ends on the node that opens the next.
5. **Balance numbers:** none beyond the party size.
6. **Progression:** Act 0 to Afterlight.
7. **Status:** built. #260.

## C14. Invasions, raids, relief, pace (Legends)
1. **Purpose:** raid bands, Terraria-style invasions, relief, and one tension per town.
2. **Where it lives:** Legends `raids/`, `raids/invasion/`, `relief/`, `pace/`. Docs `docs/invasions-and-defense.md`, `docs/invasions-and-command.md`.
3. **Automated checks:**
   - GameTests: `InvasionGameTest` (8), `InvasionLeaderGameTest` (4), `InvasionTollGameTest` (2), `RoleGameTest` (7), `SnareGameTest` (3), `EruptionGameTest` (2), `DefenceAnswersGameTest` (4), `PostSurveyGameTest` (3), `WallSurveyGameTest` (3).
   - JUnit: `RaidsTest`, `RaidForceTest`, `InvasionTest`, `InvasionMusterTest`, `InvasionLeaderTest`, `BitersHorrorTest`.
4. **Testing criteria:** as above.
5. **Balance numbers:** see the pace numbers in B4 and the relief numbers in A12.
6. **Progression:** invasions unlock on world flags.
7. **Status:** built. (Detail is outside this slice.)

---

