# System: forging, Tinkers, materials, ores and gems

Owner lane: s-forging (2026-12-11). Plan rows: `docs/progression/plan-100.csv`, Kind=System, this Item.

## What it is

How metal and stone become gear. **Ores**: every placed ore drawn as its mineral, metal geodes, rockhounding finds
([worldgen.md](../worldgen.md) § Ores). **Materials**: one role per material, ladder cells and act gates
([material-roles.md](../progression/material-roles.md), Rule 11). **Forging**: hot metal worked pixel by pixel on the
anvil, folds, cast blanks, pressed parts, smithy tiers and the hand metal-stock rungs (Exile Tinkers `forge/`, rules in
`libs/exile-rules` `rules/forging/`). **Tinkers**: Exile Tinkers' materials, modifiers, trophy parts, prefabs and the
vise (`mods/exile-tinkers`). **Gems**: every gem a mineral ([gemstones.md](../gemstones.md),
`docs/progression/gems.json`): 56 new Apotheosis gem kinds, their bonus types, finds, gem pockets, then cutting on the
lapidary wheel and jewels on the assembly bench ([gemcutting-and-jewelry.md](../gemcutting-and-jewelry.md)).

Status 2026-12-11: about 50% at the start of this lane (code and data written for forging, ores and gem data; none of
the last waves compiled or seen; the lapidary wheel and jewelry not built).

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Forging at the anvil whole: heat, workpieces, folds, cast blanks, pressed parts, smithy tiers, hand plate/wire/screw (#2337 hand and crank rungs) | Built, not compiled. GameTest fixes in c6e0a848 wait on a re-run (#2920, Antigravity row). Machine shop rung waits on the multiblock call (#2337) |
| 2 | Every material has one role; no metal is an act gate only (Rule 11); at most 5 gear materials per act (#2482) | Mostly landed (#1386). Gear cap enforced by `check_ladder.py` (ladder rule 6); over-cap acts 4-6 trimmed on the ladder, in game by #3416. Agent leftovers in #1386 (tungsten recipe C14, locator eyes, flight lock, implants' crystals, laser receiver's platinum). Ian ruled magnets nickel, charge certus (applying) |
| 3 | Ores drawn as minerals and metal geodes placed | Built 2026-12-09, not booted. **Ian's build**: look in a client (#3128) |
| 4 | Ore purity reaches the metal and shows as flaws on the anvil | Rule landed (`MeltFlaws`, #304). **Ian's call** where purity lives: component, bloom item, or melt only (#3040); anvil wiring follows (#304) |
| 5 | Gems as data: 56 gem kinds (#1509), hook bonus types (#1511), finds (#1512, #3260), gem pockets in every home (#1513) | Built, not compiled. 28 pockets that waited on #1509's data joined 2026-12-11 (world update epoch 6). **Ian's build**: GemDataGameTest, GemBonusesGameTest, GemFindsGameTest, GemPocketGameTest (#1509, #1513, #3260) |
| 6 | Gemcutting: rough stones and the lapidary wheel replace the Gem Cutting Table | Call defaulted to build (DESIGN-CALLS § "The lapidary wheel's rule"). Rule landed and unit-tested standalone (eebdbbab, `rules/gemcutting/LapGrid`). Left for an agent with a build to hand: the cut component, wheel block, renderer, upgrade, hiding the table, GameTest (#683) |
| 7 | Jewelry: rings, pendants, circlets from Tinkers parts; gem staves | Not built; Antigravity's row (#684, #1515) |
| 8 | Hot metal: tongs and burns | **Ian's call** (#2851): tongs, no burns, or burns only away from the fire |
| 9 | Art: rough and cut gem sprites (#1508), 31 drawn trophy materials (#3236), blade profiles (#2912), rough citrine (#3260) | **Art lane**, after Dec 15 |
| 10 | Compiled and seen in game: Tinkers GameTests pass, a part forged, a gem found, cut and set | **Ian's build** (#2920, #1509, #1513, #3260, #3128) |

## Questions for Ian

- #683: the wheel is being built by default (your 2026-11-29 ask). Say so if you would rather cut gemcutting and keep
  Apotheosis's cutting table.
- #3040: where ore purity lives: (a) a component on ingots, (b) a bloom item refined to an ingot, (c) only on the melt.
- #1386: magnets: nickel or neodymium; magic charge: Ars source gem or certus.
- #2851: tongs and burns: (a) tongs in the off hand, (b) neither, (c) burns only away from the fire.

## Log

- 2026-12-11: #2482's gear cap: rule in `check_ladder.py` and `ladder.md` § Gear per act; Acts 4-6 trimmed (clear
  moves to their pillars; defaults in DESIGN-CALLS § The gear cap applied); in-game follow-through #3416.
- 2026-12-11: system doc written (95c8e76e). Gem pockets: the last 28 joined, world update epoch 6 (d2804240, #1513).
  Lapidary wheel's rule, `LapGrid` + `LapGridTest` (eebdbbab, #683). #3260's kiln item needs no recipe (the kiln
  fires smelting recipes). Status after: about 55%.
