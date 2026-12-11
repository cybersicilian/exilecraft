# System: the living world (Exile Legends: Chronicle, lore, RimWorld layer)

Lane doc for the 2026-12-11 "every system to 100%" push. Plan rows: `docs/progression/plan-100.csv`, Kind=System,
Item "Living world (Exile Legends: Chronicle, lore, RimWorld layer)" (50% when the push began).

## What the system is

Exile Legends (`mods/exile-legends`, [README](../../mods/exile-legends/README.md)): the Dwarf Fortress layer that
makes stories. The Chronicle and its book and memorial stones; storied items and earned names; townsfolk traits,
memories, moods and breaks; family, marriage and births; graves, coffins and shades; road travellers; raids,
invasions and the pace; the Founding Record and lore books; the Calling and its relics; the reeve's asks; vermin,
seeps, heat and deep wanderers. Lore text written from the ledger ([lore-generation.md](../lore-generation.md),
epic #1634) and the generated artifacts (heirlooms, #1425) belong to it too, and so do the Artefacts' verbs where
they overlap (#2599).

Not this lane: Annal (libs/annal, epic #3163) and the Rust sim core it hosts, bosses, cutscenes and the pack's scenes
(#1257's scene work), townsfolk talk and shops (#3290), languages, home towns, the loot rework, town ageing (the
towns lane, `folk/` ageing files).

## 100% means

| # | Outcome | Status |
|---|---------|--------|
| 1 | Every Legends package is in code on main and seen working in a boot: Chronicle, graves, the Calling, the reeve's asks | Code on main, much of it uncompiled since the 2026-12-09 sweep. Waits on Ian's build: #3091 (GameTests and a Lens tour) |
| 2 | Legends' unit tests pass on main (its part of #3213: `SeasonTalkTest`, `InvasionLeaderTest`) | This lane: fixed in code, not run (no Gradle). Run with Ian's next `buildMods` |
| 3 | One owner for folk lives, family, the reeve, relief and the dead (#2325) | Lean recorded in DESIGN-CALLS.md (decision 17: the Rust rules own them once ported; Legends' Java is the live rule until then). The port is the Annal/sim-core thread's (#2324, #2325) |
| 4 | Artefact verb overlaps ruled and applied (#2599) | Agent default from the issue's own recommendations (1b, 2a, 3a, 4a, 5a), recorded in DESIGN-CALLS.md; Ashen Sling's anchor verb in code, uncompiled; stand-in summon models filed as art |
| 5 | Lore text says only what happened: the Founding Record from the ledger, memorial stones, artifact histories, placed books, townsfolk pasts (#3277, #3278, #1721, epic #1634) | Antigravity's rows |
| 6 | Heirloom artifacts render their assembled sprite and carry stats (#3286, #3287, #3288) | Antigravity's rows; the parts library is art (#3285, after Dec 15) |
| 7 | Family life follow-ups (#682): player-to-player marriage, children who follow | Ledger rows and spouse drift done earlier; the two features are split into their own issues by this lane |
| 8 | Heat reactions read shared material data (#3227) | Open; needs the shared material contract (successors of #52). Not started by this lane |
| 9 | Art: shade, coffin, headstone, boards, wanderer bodies (#2941); the artifact parts library (#3285) | Art, after Dec 15 |
| 10 | Docs current: the Legends README, lore-generation.md, this file | Kept current by this lane |

The last 20% of every coded outcome is Ian's build: compiled and seen in a game.

## Status, 2026-12-11

About 50% when the lane began. See the end-of-lane line below once it is written.
