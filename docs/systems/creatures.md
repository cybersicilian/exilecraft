# System: creatures, bestiary, genomics, hunting and fishing

Slug `creatures`. Status stamp: 2026-12-11 (system lane). Plan rows: `docs/progression/plan-100.csv`,
Kind=System, Item "Creatures, bestiary, genomics, hunting and fishing".

## What it is

Everything alive that the player studies, breeds, catches or kills for parts:

- **Roster and bestiary.** The pack's mobs (about 400 pages), each with a Bestiary page, a Systema name and a role and
  acts span (`docs/bestiary.md`, `docs/progression/balance/roster.json`, `census.md`). Exile Core `bestiary/`.
- **Our own fauna.** Moon fauna (`exile_frontier/moon/`), the crystalback (`exile_wilderness`), mob variants
  (`exile_core/variant/`), remodels of weak mobs on our GeckoLib models (`docs/creatures.md`).
- **Genomics.** One genome for everything bred (`libs/exile-rules` `genome/`, `mods/exile-genomics`,
  `docs/genomics.md`): crops first, bees through the Breeder's Loupe, livestock next.
- **Hunting.** Trophies, pelts, Monster Expansion's hunts and weapons (`exile_core/hunt/`, `docs/progression/families/hunt.md`).
- **Fishing.** Tackle, night lines, the fish weir, boss catches, perks (`exile_core/fishing/`, `families/fishing.md`).

## 100% means

| # | Outcome | Status |
|---|---|---|
| 1 | Every bestiary page's facts are read from the jars, none guessed, and every page agrees with the ledger | Partly done: three rounds landed (a8be6914 and earlier). The family-level acts left need a look in game. #1766 (Antigravity) |
| 2 | The Act 9-10 roster is built to the cap in DESIGN-CALLS ("Act 9-10 roster cap") | Moon's seven forms are built (3baa5d57, e5e6799e; not compiled). Strikefields' three are #3299 (the Reaches thread) |
| 3 | Livestock carry genes: rolled when they first appear, inherited at breeding, read by the Breeder's Loupe, and every gene acts in play; breeding pens at Husbandry 20 | Code done, not compiled (4495101f and the temper/pen and twin commits): yield, twins, temper, hardiness and pens act; `LivestockGameTest` (7). Left: coat's look waits on skins (art), plus the in-world check (#316, Ian's build) |
| 4 | Every Monster Expansion species can be hunted again through a bounty that spawns a fresh target; Monstereology is in the Ledger | Weapons became prefabs (973f3961). Bounties: #1472 / #1470 (Antigravity) |
| 5 | Beasts live at their lairs from the roster data; regional populations thin when hunted and regrow by climate | #1694 (Antigravity); populations: #3341 (Antigravity) |
| 6 | Fishing, hunting, bestiary, genomics and crystalback GameTests pass in a build, and a client check reads a page, catches a fish and loupes a hybrid | Code and tests are on main, never run. #2489, #3282 (Ian's build) |
| 7 | Ian has ruled on mob scaling (affixes, verb tiers, provocation, nemesis); the Act 9-10 roster cap is settled | Roster cap: default recorded (bc123170, DESIGN-CALLS). Mob scaling waits on Ian: #2472 (five yes/no calls in the issue) |
| 8 | Weak mobs remodelled, and Moon fauna drawn | Art after 12-15: #2710, #2660, #2837 |
| 9 | This doc and `docs/genomics.md` are current | Done 2026-12-11 |

**Honest level: about 50% (40% at the start of the 2026-12-11 lane).** Most of the code and data is on main, but almost none of it has been compiled or seen
in play. The last 20% is outcome 6.

## Play checks (for Ian's build)

GameTests, by class: exile-core `BestiaryGameTest`, `CritterCatchGameTest`, `fishing/*GameTest` (BossCatch,
CritterBait, LegendSeeker, NightLines, Tackle, weir/FishWeir), `skills/FishReleaseGameTest`,
`skills/FishingPerksGameTest`, `hunt/HuntTrophyGameTest`, `hunt/pelt/PeltGameTest`, `variant/VariantGameTest`;
exile-genomics `gametest/*` (with `LivestockGameTest`, seven tests); exile-frontier `MoonFaunaGameTest`; exile-wilderness
`CrystalbackGameTest`.

In a client: open a Bestiary page; catch a fish with tackle; use the Breeder's Loupe on a hybrid seed and on a cow;
breed two cows and use the loupe on the calf; leave two cows at a trough with no herder near and see that they don't breed.

## Decisions

- 2026-12-11: Act 9-10 roster capped at the ten planned forms; livestock's five genes and their first effects
  (DESIGN-CALLS.md, "Act 9-10 roster cap, and livestock genes").
- 2026-12-11: livestock temper, hardiness and breeding pens (a trough plus a Husbandry 20 herder, for self-breeding only); the loupe reads animals by Husbandry (DESIGN-CALLS.md).
- 2026-12-11: #3314 (Tackle Room act versus the rod holder) was left alone because Ian has not ruled on it.
