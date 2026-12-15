# Character growth, meals and homes, money and the economy

Part of the [master list](../README.md). RULES, CORE and COREDATA as in [progression.md](progression.md). Surveyed
2026-12-04; nothing booted; figures marked "computed" were worked from the formula, not read.

## 1. Skills: roster, discovery, importance, foundations

- **Verb:** doing a thing trains its skill; a skill appears the first time it trains.
- **Where:** `COREDATA/skills/*.json` (163 files); `RULES/Skill.java` (30 core constants L51-85; retired ids migrate:
  blades, blunt, polearms → warrior; defense → sentinel, L91-92); loader `CORE/skills/SkillTable.java`; docs
  `docs/progression/skills-30.md`, `skills-niche*.md`, `skill-importance.md`, `superskills.md`,
  `docs/handoff/design-doc/04-skills-and-perks.md`; generators `tools/skills/gen_skills_niche.py`, `importance.py` (the
  30 core tables are edited by hand: `gen_skills_30.py` is retired and refuses to write, #2803).
- **Counts (data):** 163 files: settle 10, make 11 (core 10 + Chemistry), fight 10, odd 120, super 12; 161 levelled,
  2 bonus (Social, Overachiever, `character_level: false`); weighted units 159.75. Stale elsewhere: `skill-importance.md`
  L37 (155 skills, 157.75 units), `superskills.md` L5 ("130 skills"), README "Skills (21)".
- **Importance** (`CharacterLevel.weight` L29-33): rank 1 weight 4 (13 skills), rank 2 weight 2 (19), rank 3 weight 1
  (30), rank 4 1/2 (57), rank 5 1/4 (39); share of the road to 999: 33%, 24%, 19%, 18%, 6%.
- **Foundations** (`RULES/Foundation.java` L13-21): a skill whose foundation is ahead gets up to +25% XP
  (`MAX_BOOST`, full at a 50-level gap); a skill may lead its foundation by 20 levels (`FREE_LEAD`), then is braked
  0.025 per level to a floor of 0.25 (reached 50 past). 13 skills name a foundation.
- **Checks:** JUnit `ProgressTest` (30 core in three areas of ten, data skills register once, retired skills migrate,
  importance weighs), `FoundationTest` (2); GameTest `SkillsGameTest` (core tables, old save migrates, 11 "X trains Y"
  tests: melee → Warrior, hits → Sentinel, spear → Throwing, healing → Warding, horn → Performance, a lit charge →
  Siegecraft, enchanting, breeding, mushrooms → Foraging, game → Hunting); perk GameTests (`SettlePerks`,
  `FishingPerks`, `CrimeSkills`, `NicheSkills`, `NicheMakes`, `PassiveVerbs`, `SkillActsWaveTwo`, `Hardiness`,
  `SpellBonus`, `LinguisticsPerks`, `CrimePerks`, `MachineXp`, `StationXp`, `LoomXp`, `HistoryPerks`, `Commanding`);
  `tools/skills/check_perks.py` (every perk acts in Java or data, or is in `COREDATA/perk_status/deferred.json`; not in
  CI).
- **Test criteria:** every levelled skill has at least one XP source in data (`skill_xp`, `machine_xp`, `act_xp`,
  `recipe_skills`) or code; every skill file's verbs act. **Known unpaid verbs** (#2145): wires, factory ports, market
  stall and trade post deals, irrigation.

## 2. XP curve and sources

- **Where:** `RULES/XpCurve.java` (RuneScape: `xp(L) = floor(Σ_{l=1}^{L-1} floor(l + 300·2^(l/7)) / 4)`, MAX 99,
  L4-8); tables `COREDATA/skill_xp/*.json` (27), `machine_xp/` (35), `act_xp/` (17), `recipe_skills/`; award door
  `CORE/data/ExileXp.award` (L48-57).
- **Anchors (computed):** level 5 388; 10 1,154; 15 2,411; 20 4,470; 22 5,624; 30 13,363; 38 30,408; 45 61,512; 46
  67,983; 55 166,636; 65 449,428; 70 737,627; 75 1,210,421; 85 3,258,594; 90 5,346,332; 92 6,517,253 (half of 99); 99
  13,034,431.
- **Multiplier chain:** base x boost (e.g. scholar's draught #718) x superskill learning (to +25%) x Social x
  Overachiever x Foundation x (meals x home); fractions carry (`XpCarry`, #1119). First time doing a thing x5
  (`SkillRules.FIRST_MULTIPLIER`). Combat gap `1 + 0.05(monster - skill)` clamped 0.1-2.0. Felling counts each log to
  16, then `16 + 4(√n - 4)`, capped at 400 logs. No calories, no XP. No vanilla XP orbs
  (`VanillaXpRemovalGameTest`); XP costs become Resonance.
- **Balance criteria:** most `skill_xp` values are 2-7, a few 20 and 50. Per-action XP in [making.md](making.md)
  (knapping 6, carving 5, smithing 8 per ingot, assembly 4, vise 6, grindstone 5, fletching 3, clay 4, fishing 4-60,
  mining 1-120, logging 4 per log, farming 3 per crop, husbandry 2-15, Observation 20 per new kind). Criterion to keep:
  the time to each act's default level at typical XP per minute should match the act's intended length; nobody has
  measured it (an issue in the README's list).
- **Checks:** JUnit `XpCurveTest` (RuneScape anchors, inverse, past-max), `XpCarryTest`, `XpMultiplierTest`;
  `MobLevelGameTest`.

## 3. Character level (1-999)

- **Where:** `RULES/CharacterLevel.java`, `Progress.java`.
- **Formula:** MAX 999 (L18); a skill at 99 is worth `SKILL_XP = 2+…+99 = 4,949` (L20); Skyrim's shape
  `raw(L) = 6.25(L-1)L + 62.5(L-1)`, scaled so 999 lands exactly when every levelled skill and superskill is 99,
  weighted by importance (L22-25, L56-59, L71-73); before load the count defaults to 142 (L25); head starts never
  count; a Legendary skill counts as 99.
- **Computed (159.75 units):** total about 790,600 character XP; level 10 about 140, 50 about 2,279, 100 about 8,443,
  250 about 50,192, 500 about 197,304.
- **Checks:** `ProgressTest.characterLevelCurveIsSkyrimsScaledToTheSkills`, `skillLevelUpsGiveCharacterXpEqualToTheNewLevel`.
- **Discrepancy:** design doc 04 L52 (`12.5·L + 62.5` unscaled) and L89 (100 drafts, 315 nodes, 21 skills) are stale.

## 4. Level-up draft: attributes, perks, feats, knacks

- **Where:** `RULES/{Draft,Attribute,Perks,Feats,Progress}.java`; `CORE/skills/SkillDraft.java`; Ledger Growth page;
  `/exile draft`; `COREDATA/feats/{feats,knacks}.json`, `characters/{feats,knacks}.json`.
- **Draft** (Draft L25-38): STATS 3, PERKS 3, PICKS 2, PERK_PICKS 1: keep one stat plus a second stat or one perk or
  feat (both stats may match); world-new weight 4, unseen weight 2; a flaw buy-off costs one whole offer.
- **Attributes** (Attribute L12-16): Vitality +1 health per limb; Stamina +10 stamina, +5 carry; Focus +10 mana, +5
  Resonance. The nth raise is worth `√(100/(100+n))` of the first (100th 0.71, 300th 0.5, 1,000th 0.3);
  `worth(n) = 2√100(√(100+n) - √100)` (240 raises worth 169). No cap since 2026-12-04.
- **Feats** (Feats L19-21): first at level 2, then one per 10 (`1 + level/10`); knacks fill empty slots and don't count.
  Data: 41 feats + 7 knacks; `characters/feats.json` has 38.
- **Perk ladder:** 5, 10, 15, 25, 40, 65, 90 per branch (`tools/skills/ladder.py` L16-20); five-node branches sit at
  5/25/40/65/90 until their two new perks are written; superskill three-node branches at 15/40/90. Counted shapes: 188
  at five nodes, 31 full seven, 8 superskill, 3 at (5, 25, 40), 1 at four; 231 branches, 1,194 nodes. New perks in
  `tools/skills/ladder_perks.json` (#2223, #2233).
- **Pool rule** (#2232, `tools/skills/check_pool.py`): perks + feats + knacks must exceed 2 x 999 = 1,998. Today
  1,194 + 41 + 7 = 1,242, short by 756. **Plan (#2252, 2026-12-06):** (1) fill every branch to the seven-rung ladder
  (231 x 7 = 1,617 perks, 423 still to write, #2223/#2233), which with 48 feats and knacks makes 1,665 and leaves 334
  short; (2) close that with new niche odd jobs at ten perks each (about 33 jobs, `perk_budget.py` "owed" lists the
  rest by superskill), since the draft rewards a wide roster; (3) raise `perk_budget.py`'s `NOW` as each lands. The
  other rule, Ian's 2 Dec "up to 240 stat increases", is the narrower one: the sum needs 1,756 perks and feats,
  so the pool target is the binding one. `check_pool --strict` stays red until (2) is written.
  **2026-12-13:** (1) is written (231 of 231 branches hold seven, 1,617 perks) and the rest was closed with feats and
  knacks instead of new odd jobs: 14 knacks that act by a lever alone and 314 feats in `exile/feats/written.json`,
  each marked `deferred` and not loaded until its verb is in code. `check_pool --strict` passes at 2,003; 423 perks
  and those 314 feats are written but not in play (#2223, #2232).
- **Checks:** JUnit `DraftTest` (13), `ProgressTest.focusPicksGrowTheOneBar`. **Gaps:** no GameTest for the Growth page
  or a draft round trip. `check_pool --strict` passes at 2,003. `perk_budget.py --check` holds today's figures
  (1,996 picks, 1,617 perks, 386 feats and knacks, so 7 fewer than nought left over for stats) and `--strict` still
  asserts the 240 aim, which it cannot meet.
- **The perk budget against the rules as they stand (state on 2026-12-13, #3461; Ian's call, not decided here):**
  `perk_budget.py` still counts two picks a level (1,996 by 999) with the leftover going to stat raises, aimed at
  Ian's 2 Dec "up to 240 stat increases". Three later calls moved under it. The 240 cap went on 2026-12-04. A level
  gives one card and no stat raise since 2026-12-09 (`Draft.STATS = 0`, `PICKS = 1`, #3107), so there are 998 picks
  by 999 and no stat raises to count. And "Keep them all" (2026-12-11, #2232) sends the pool past twice 999. So the
  pool (2,003) is 7 over the tool's 1,996 picks, 247 over the 1,756 the 240 aim allows, and about twice the 998
  picks a character really gets. The tool's "owed" list (381) is the older every-odd-job-to-ten plan, which the
  314 written feats replaced. What Ian has to say is whether the 240 aim is retired with the stat raises it
  counted, or comes back in another form.
- **Discrepancies:** settled (#2252). `Perks.branchLevel` follows `tools/skills/ladder.py`: 5/10/15/25/40/65/90, and
  5/25/40/65/90 for a branch of five or fewer. Fixed in docs:
  `superskills.md` now says seven perks (15/40/90 plus 5, 10, 25, 65); the flaw buy-off is one whole offer
  (`Draft.FLAW_BUYOFF_DRAFTS = 1`, DESIGN-CALLS: it stands for the old three perk points), and design doc 04 says so.
  `Background.java` L12-13 still says "three perk points" (a comment; needs a code edit).

## 5. Superskills

- **Where:** `docs/progression/superskills.md`; `RULES/SkillTree.java`; `CORE/skills/superskill/`; data files with
  `"area":"super"`.
- **The twelve:** Combat, Magic, Naturalist, Wayfarer, Survivor, Artisan, Architect, Industrialist, Collector, Scholar,
  Socialite, Criminal (Combat, Magic, Artisan, Industrialist rank 1; Collector rank 5).
- **Rules:** XP is the average of their skills (each capped at 99); `<id>.learning` gives up to +25% to the skills
  under it at 99; head start for a newly found skill: superskill at 20/45/70/99 → starts at 5/10/15/20
  (`SkillTree.HEAD_START_AT`, `HEAD_STARTS`); no Legendary. Perks at 15/40/90, plus 5/10/25/65 written for Artisan,
  Combat, Magic and Industrialist. "Loses you" is a 5-second truce within 8-16 blocks; bosses excluded.
- **Checks:** JUnit `SkillTreeTest` (4); `SuperskillsGameTest` (3 + 8 perk tests), `SuperPerksGameTest`. Open: #2011,
  #2008, #2009, #2010, #1761.

## 6. Passives (flat bonuses)

- **Where:** `RULES/FlatBonus.java` (`scale = (L-1)/98`), `tools/skills/passives.json` and `passives.py` (writes skill
  files' `bonuses` and `docs/progression/passives.md`), readers `CORE/skills/passive/`, `SkillPassives`.
- **Ladder** (`passives.py` LADDER L51-68), ranks 1-3 / rank 4 / rank 5 at level 99:

| Family | 1-3 | 4 | 5 | Family | 1-3 | 4 | 5 |
|---|---|---|---|---|---|---|---|
| work | 50% | 75% | 100% | stamina | 40% | 60% | 80% |
| yield | 50% | 75% | 100% | move | 20% | 25% | 30% |
| damage | 50% | 75% | 100% | unseen | 40% | 50% | 60% |
| use | 40% | 50% | 60% | wear | 50% | 60% | 75% |
| edge | 30% | 45% | 60% | effect | 40% | 50% | 60% |
| guard | 15% | 20% | 30% | save | 30% | 40% | 50% |
| ward | 30% | 45% | 60% | heal | 30% | 40% | 50% |
| aura | 20% | 30% | 40% | launch | 30% | 40% | 50% |

  A figure of 2 or more is a count. Superskill learning 0.25. Before the rework 177 of 282 bonuses were text only.
  Example fixed unlocks (Mining): Ultimine 3 at 10, 8 at 30, 16 at 45, 24 at 60, 32 at 70, 48 at 85, 64 at 99; vein
  sense within 4 at 20; raw gems at 70.
- **Checks:** `passives.py --check` (not in CI); `PassiveVerbsGameTest`. **Gap:** rows still `pending` (no reader).

## 7. Legendary, Social, Overachiever

- **Legendary** (Progress L297-306; SkillRules L13): at 99 a skill resets to 15 (`LEGENDARY_RESET_LEVEL`); its perks
  refund as offers (one per 2 perks, rounded up); it keeps a star; feats and attributes never refund.
- **Social** (`CORE/skills/Social.java`): 0.1 of base XP while a party member is within `CompanyConfig.shareRange`;
  `social.party_xp` lifts the party; not levelled.
- **Overachiever** (`CORE/skills/Overachiever.java`, `XpCurve.pastMax`): XP past 99 in any skill;
  `legendary_xp` +10% at 99 on Legendary skills; Show-Off 20, Extra Credit 45, Teacher's Pet 70 (Legendary resets to
  20), Valedictorian 99; perks study_group +10%, muscle_memory -15% wear, no_days_off -10% hunger.
- **Checks:** `XpCurveTest`, `DraftTest.legendaryRefundsPerks…`. **Gap:** no GameTest for Social or Overachiever.

## 8. Characters: species, classes, origins, boons, flaws

- **Where:** `RULES/Background.java`, `RULES/character/*`; `COREDATA/backgrounds/landfall.json` (42 classes),
  `characters/species.json` (40), `origins.json` (15), `flaws.json` (20), `trait_groups.json` (7), `knacks.json`,
  `clothes.json`, `dialogue_tags.json` (117); `docs/characters.md`; picker per character on the world list (#1844).
- **Balance criteria:** a class gives 2 skills at level 5, a kit, 1 boon and 1 flaw (the Unremembered draws 2 random
  skills and 2 boons); an origin gives 2 more skills at 5 and a keepsake; boons cost 1 trait point, flaws give 1,
  Humans start with 1; at most 2 boons and 2 flaws; Fellborn wakes boons at 10, 25, 45 and flaws at 10, 45; Silver
  Tongue and Notorious shift townsfolk opinion ±20.
- **Checks:** `tools/skills/check_traits.py` (not in CI); JUnit `CharacterRulesTest`, `CreationTraitsTest`,
  `DialogueTagsTest`, `FolkTest`; `VanityGameTest` (7). Client checks #1978-#1984, #2228; icons #2227.

## 9. Meals, stomach and the XP multiplier

- **Where:** `RULES/{Stomach,CalorieReserve,FoodTier,Nutrients,Cuisine,FoodConfig,RulesConfig,XpMultiplier}.java`;
  `COREDATA/foods/`, `kitchen_recipes/`; `tools/progression/check_foods.py` (regen).
- **Balance criteria** (RulesConfig L25-34): max calories 3,000; stomach window 6,000 (about 2 days); meals 0.5-2.0;
  max balance 1.5; density cap 100; variety +0.04 per dish up to 10 dishes of 200+ calories; home max 3.0 with
  half-score 60; multiplier 0.5-6.0; monster growth 1.045 per level (unapplied, [combat.md](combat.md) § 0); boss +0.75
  per extra player. Meals = `(0.5 + density) x balance x variety`, clamped (Stomach L101-106). Repeats -0.15 per
  earlier serving, floor 0.4. Density: raw 1.0, campfire 1.25, cooked 1.5, complex 2.0; heart points 0/1/1/2. Low
  calories: -10% below 25%, -25% below 10%, -40% at 0; starvation 1 damage every 4 s; a Spoiling meal poisons 25%.
  Variety hearts: half a heart per 8 points, at most 10. Cooking grades: one per 10 Cooking levels, +2 at 99, +10%
  nutrients per grade, max 5, perfect chance 10% at 99. Cooking XP by tier 0/4/10/25. Kitchen -8% time per extra
  appliance kind to 0.5x, up to 64 blocks. Burn 1 Cal/s, halved by pace.
- **Checks:** JUnit `StomachTest`, `CuisineTest`, `XpMultiplierTest`, `SpoilageTest`; GameTests in
  [making.md](making.md) § Cooking. Client look owed (#5).

## 10. Home score

- **Where:** `RULES/{HomeScore,RoomScore,RoomTyper,HouseScan}.java`; `/exile scanroom`.
- **Balance criteria:** room volume 24-750 blocks, headroom 2+; decoration capped 4.0; garbage -2.0 each; best room
  full, next two at half; a duplicate room type +0.25; at most 8 rooms; hearth tier `min(5, 1 + floor(score/12))`;
  home multiplier `1 + 2.0 x score/(score + 60)` (1.0-3.0, L157-160). An NPC's or pre-placed bed is not your home
  unless rented (#1793).
- **Checks:** JUnit `RoomTest`, `HouseTest`, `RoomFloorsTest`, `RoomClimateTest`, `CleanRoomTest`.

## 11. Table effects

`Cuisine.tableEffect` (L106-117), `FoodConfig.tableEffectLevel 60`: complex dishes always carry their effect; cooked
dishes once the cook has Cooking 60; campfire and raw never. Effects steady_hands, green_thumb, taut_line, warm_belly,
sure_foot, keen_nose, each with its own minutes. Placed feasts carry the effect at Cooking 10 (Survive, Act 2). Dishes
carry work effects, flasks combat effects; neither raises a level. Check: `CuisineTest`. **Gap:** no GameTest of an
effect applying in play (#97).

## 12. Money: four gem beads

- **Where:** README rules 1 and 8, L102-118; `RULES/Coins.java` (split, L17-25); `mods/exile-commons/.../economy/Coins.java`
  (garnet 1, topaz 100, sapphire 10,000, diamond 1,000,000); `CORE/purse/Purse.java`, `PurseCommand`; items
  `exile_commons:{garnet,topaz,sapphire,diamond}_bead`; loot entry `exile_commons:coins` (finds only; mobs are paid by
  `CoinDrops` from `exile/bead_drops/drops.json`, bosses name beads, #3487); amounts named "copper" in
  code (#1523, #1500, #1359).
- **Rules:** no bead belongs to an act; how much a source pays may grow with danger, never which bead; money enters by
  loot, drops, trade and bounties and leaves by fees and prices; nothing mints or breaks beads (Coin Die cut).
- **Balance criteria:** `coin_worth.py` L23-28: worths 1, 100, 10,000, 1,000,000; an emerald is 100 copper and a block
  900 at every act (not block drops). Merchant currencies (`COREDATA/merchant_coins/`): emerald 100, block 900,
  amethyst shard 25 (Ribbits). Act 0 stump inlay 3 garnet beads; ring costs 3 garnet, 2 topaz, 2 sapphire, 1 diamond
  for rings 3-6.
- **Checks:** `coin_worth.py --check` (regen); JUnit `ScalingTest.coinsSplitAndRejoin`; `MerchantCoinsGameTest`,
  `CoinTurretGameTest`. **Gap:** nothing checks that no recipe or loot makes beads.

## 13. Shops and counters

- **Where:** `CORE/shop/{Shop,ShopCounter,ShopPrice,ShopValues,CounterTrade,MerchantCoins}.java` (honest merchants
  refuse stolen goods; fences buy them); Commons `world/TownShop`, `economy/ShopLots`, `world/MarketStallBlock`,
  `TradePostBlockEntity`.
- **Checks:** `ShopGameTest` (9), `TownShopGameTest` (6), `TradePostGameTest`, `BuilderShopGameTest`,
  `CarpenterShopGameTest`, `ToolsmithShopGameTest`; Commons JUnit `ShopLotsTest`, `EconomyTest`, `TownTradeTest`,
  `TownTradeLawTest`, `TownWantsTest`.
- **Progression:** Numismatics' depositor and vendor at Trade 10, Act 2 (soft). Trade unlocks: haggle 1, ring 4 at 20,
  mood 20, stock days ahead 30, standing orders 45, a stall 60, best price 99. The shop screen becomes counters (#26).
  Client look owed (#502, #452).

## 14. Town economy simulation

- **Where:** `docs/economy.md`; `RULES/economy/{PriceCurve,DemandCurve,Appetite(s),Provisioning,Households,SeasonYield}`;
  Commons `economy/{Market,PriceRule,PriceLevel,TownWants,Treasury,WorldEconomy}`; `exile_commons/exile/economy/
  {defaults,appetites,money}.json`; Rust `libs/exile-sim/rules/src/econ/`.
- **Balance criteria:** price `base x clamp((target/stock)^0.6, 0.25, 4)`, target 4 days of use (PriceCurve L10-14);
  demand: need elasticity 0.15, cap 1 (90% taken at 2x); want 1.0, cap 1.5 (50% at 2x); mood `-12(1 - needs met) + 6 x
  wants met`, outside offsets ±25; wages half the town's pay; a shopkeeper holds back a day of need; daily buys round
  to whole garnets. Inflation (`money.json`, `PriceLevel.Params` L16): elasticity 0.5, P 0.8-4.0, drift 0.1/day, hold
  30 days, player reserve `500 x step^2.0` (step 1-100 as level runs to 999, #2253), active 30 days. Commodities: grain base 2 (0.5 a day), meat 6, fish 5,
  meals 15, drink 8, with seasonal yields. Caravans: trail 0.10, road 0.15, river 0.20, train 0.60 blocks/tick.
- **Reserve at level 999 (#2253, fixed):** the reserve `500 x level^2` was tuned for a 100 cap; the level is now scaled
  onto that range first (`reserve_steps` 100 over `level_cap` 999), so a top-level player holds 5 million copper, not 499
  million (`InflationTest.reserveStaysSensibleAtLevel999`).
- **Checks:** JUnit `EconomyCurvesTest`, `HouseholdsTest`, `SeasonYieldTest`; Rust `cargo test econ` (season 8, life
  10, steps 4, trade 5). Open: #1459, #1920, #2123-#2128, #2131, #2206-#2212, #2239. Built and unit-tested, unseen in a
  world.

## 15. SpacetimeDB economy and world simulation

See [world.md](world.md) § Simulation. Commons `world/EconomyLink`, `EconomySync`; `/exile sim setup`; one
`exile-<uuid>` database per server; nothing calls per tick; Maincloud turns median 99 ms, p95 147 ms; 2 MB call cap;
1,200 seasons in 7.8 s; doubles travel as u64 bits. Checks: Rust module tests, `MeasuredClockTest`, `RealmPerfTest`,
`RealmContractTest`, `RealmTradeTest`. WebSocket transport (#1755) not built.
