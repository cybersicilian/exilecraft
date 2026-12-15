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
| 1 | Forging at the anvil whole: heat, workpieces, folds, cast blanks, pressed parts, smithy tiers, hand plate/wire/screw (#2337 hand and crank rungs) | Built, not compiled. GameTest fixes in c6e0a848 wait on a re-run (#2920, Antigravity row). The machine shop rung is written, not compiled (#2337, `stock/MachineShop`) |
| 2 | Every material has one role; no metal is an act gate only (Rule 11); about 5 gear materials per act, a target (#2482) | Mostly landed (#1386). The gear cap is a target (Ian 2026-12-12): `check_ladder.py` warns, Acts 4-6 stay over it; the proposed cuts are dropped and #3416 closed. Act 3 magnets back (Ian 2026-12-12): `tfmg:magnet` from iron on a neodymium lodestone, cheaper from nickel at Act 7; the alternator and motor take two each. Uncompiled. Agent leftovers in #1386 (tungsten recipe C14, locator eyes, flight lock, implants' crystals, laser receiver's platinum) |
| 3 | Ores drawn as minerals and metal geodes placed | Built 2026-12-09, not booted. **Ian's build**: look in a client (#3128) |
| 4 | Ore purity reaches the metal and shows as flaws on the anvil | Rule landed (`MeltFlaws`, #304). **Ian's call** where purity lives: component, bloom item, or melt only (#3040); anvil wiring follows (#304) |
| 5 | Gems as data: 56 gem kinds (#1509), hook bonus types (#1511), finds (#1512, #3260), gem pockets in every home (#1513) | Built, not compiled. 28 pockets that waited on #1509's data joined 2026-12-11 (world update epoch 6). **Ian's build**: GemDataGameTest, GemBonusesGameTest, GemFindsGameTest, GemPocketGameTest (#1509, #1513, #3260) |
| 6 | Gemcutting: rough stones and the lapidary wheel replace the Gem Cutting Table | Call defaulted to build (DESIGN-CALLS § "The lapidary wheel's rule"). Rule landed and unit-tested standalone (eebdbbab, `rules/gemcutting/LapGrid`). Built unbuilt on 2026-12-13 (#683, `lapidary/`): the cut component (`exile_tinkers:cut`), the wheel block and its renderer, parcels, the purity raise, rough and cut gem looks, the table cut and hidden, `LapidaryGameTest`. Not compiled or booted; the wheel stands on vanilla textures until its art is drawn (DESIGN-CALLS § "The lapidary wheel (#683") |
| 7 | Jewelry: rings, pendants, circlets from Tinkers parts; gem staves | Not built; Antigravity's row (#684, #1515) |
| 8 | Hot metal: tongs and burns | Ian: tongs needed. Built, not compiled: `forge/Tongs` (glowing metal bare-handed burns 2 s), `exile_tinkers:tongs` (copper and a stick), tag `#exile_tinkers:forging/tongs`, ledger row. Left: its own sprite (art lane, borrows shears) and a GameTest (#2851) |
| 9 | Art: rough and cut gem sprites (#1508), 31 drawn trophy materials (#3236), rough citrine (#3260) | **Art lane**, after Dec 15 |
| 10 | Compiled and seen in game: Tinkers GameTests pass, a part forged, a gem found, cut and set | **Ian's build** (#2920, #1509, #1513, #3260, #3128) |

## Questions for Ian

All four answered 2026-12-11 (DESIGN-CALLS § Ian's calls of 2026-12-11, items 26-30): purity on the melt only
(#3040), magnets nickel and charge certus (#1386), tongs needed (#2851), keep building the lapidary wheel (#683).

## Log

- 2026-12-13: profiles (#2912): a blade or a plate drawn out curved, leaf or broad is a part-wheel row of its own
  (`exile/forging/parts/<part>_<profile>.json`, its outline the drawn sprite's), stamped on `Forged`, shown on the
  part (`MarkedModels` redraws the layer to the profile sprite, the material's texture carried over) and leaning the
  tool by a data modifier (`profile_<id>`: curved quicker, leaf harder, broad longer-lived), re-leaned on a part swap
  (`PartGrades`). Rule `rules/forging/Profile`, gate `Smith.canProfile` (the basic four from Smithing 1),
  `ProfileGameTest`, `gen_forging.py --profiles`. Uncompiled.
- 2026-12-12: Ian's two calls applied (DESIGN-CALLS § Ian's calls of 2026-12-12): an Act 3 magnet (`tfmg:magnet`, iron
  on a neodymium lodestone; four from nickel and iron at Act 7) back in the alternator and motor (#1386); the gear cap
  a target, `check_ladder.py` warns, cuts dropped, seven pillar moves kept, #3416 closed. Data only. Status after: about 57%.
- 2026-12-11: tongs (#2851): `forge/Tongs`, the item, recipe, tag, lang and ledger row; uncompiled.
- 2026-12-11: #2482's gear cap: rule in `check_ladder.py` and `ladder.md` § Gear per act; Acts 4-6 trimmed (clear
  moves to their pillars; defaults in DESIGN-CALLS § The gear cap applied); in-game follow-through #3416.
- 2026-12-11: system doc written (95c8e76e). Gem pockets: the last 28 joined, world update epoch 6 (d2804240, #1513).
  Lapidary wheel's rule, `LapGrid` + `LapGridTest` (eebdbbab, #683). #3260's kiln item needs no recipe (the kiln
  fires smelting recipes). Status after: about 55%.
