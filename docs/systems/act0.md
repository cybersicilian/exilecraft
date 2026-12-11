# System: Act 0, primal crafting by hand

What it is: the first act's by-hand path from the cryopod to the first machine, with no crafting grid at the start.
Knap a stone edge, cut a crafting stump from a log, twist cordage, whittle a handle, bind a first tool (cordage, bark
or rawhide), hunt, tan on a drying rack, light a fire with a bow drill, form clay by hand and fire it in a pit kiln,
burn charcoal, cast copper in a crucible, and end on The Wheel Turns (a water wheel driving a millstone). Docs:
[act0-first-hour.md](../act0-first-hour.md), [acts/act-0-landfall.md](../progression/acts/act-0-landfall.md).
Code: Exile Tinkers `act0/` (knapping, carving, stump, bark strips) and `tools/gen_act0.py`; Exile Core `pottery/`
(clay forming, pit kiln, charcoal pit, crucible), `crafting/LogStumps`, `storage/` (stockpile, basket, jars); rules in
`libs/exile-rules` (`knapping/KnapGrid`, `CarveGrid`, `pottery/ClayForm`, `ClayPattern`); advancements
`tools/advancements/tabs/landfall.json`; core route `tools/stages/spine.json` act 0.

Status 2026-12-11: about 80% (was 75%). Everything below is written and landed; the by-hand hour was played once in a
dev world (#164, closed), and nothing since has been compiled or seen in game. The last 20% is Ian's build, a blind
playthrough and one call.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | The by-hand path exists end to end: knapping, stump, cordage, whittling, three bindings, hunt and hides, drying rack, bow-drill fire, clay forming, pit kiln, charcoal pit, crucible casting | Done in code (act0-first-hour.md steps 1 to 15); played in #164 |
| 2 | Wired into progression: every Act 0 core step has a way that exists in the pack, and the act turns on The Wheel Turns | Done: 25 `route_*` steps, all `ref` ways (#3228's Act 0 items: `samples`, `alloy`, landed in 4b1cf09f and 3ab263d3) |
| 3 | Hand work tells its player what to do (#2677, the Act 0 lines) | Stump ghost, bow-drill odds, pit-kiln dust, drying-rack figures landed before; knapping crack (5b269b7154) and clay stray mark (09b7e82a28) landed 2026-12-11. The stockpile's roping cap belongs to the storage lane (docs/systems/storage.md) |
| 4 | Every fired piece has a verb: the clay cooking pot | Ian's call, #2910: (a) campfire stews, (b) the Farmer's Delight pot's Act 0 form, or (c) cut it |
| 5 | Its GameTests pass (charcoal pit, clay forming, knapping, whittling, stump cut) | Antigravity, #2918 (charcoal pit and the other Core failures) |
| 6 | Generated data matches its generator (`gen_act0.py`) | Done 2026-12-11 (no drift; see below); a CI check is an Antigravity row with no issue of its own |
| 7 | The Act 0 to 1 pyrotechnics bridge: black powder mixed by ratio | Ian's build and playtest, #986 |
| 8 | Docs current: the act's node map and the first-hour path | Done 2026-12-11: act-0-landfall.md gained the core-route table and the guide nodes added since |
| 9 | Compiled and seen in game, blind: from the cryopod to The Wheel Turns with only the hints | Ian's build, #3337 |

## Generator drift

Checked 2026-12-11 by running `gen_act0.py` over a copy of the committed resources: one file drifted,
`tags/item/fibre_cutters.json`, whose `#exile_tinkers:artefacts/*` refs `tools/progression/artefact_items.py` layers on
(#2509) were dropped by a rerun. The generator now keeps them, and a rerun changes nothing. A CI check that does the
same on every push is still an Antigravity row (plan-100).

## Waiting on

- **Ian's call:** #2910 (clay cooking pot: campfire stews, the FD pot's Act 0 form, or cut). DESIGN-CALLS leans to "one
  cooking pot" (rule 1), which rules out (a) as a second pot but does not choose between (b) and (c).
- **Ian's build:** #3337 (blind playthrough), #986 (black powder), the two 2026-12-11 tells (#2677).
- **Antigravity:** #2918 (GameTests), the gen_act0 CI check.
- **Other lanes:** the stockpile's roping cap (#2677, storage).
