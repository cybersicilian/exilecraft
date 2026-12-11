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
| 2 | Legends' unit tests pass on main (its part of #3213: `SeasonTalkTest`, `InvasionLeaderTest`) | Fixed in code 9151afbc, not run (no Gradle). Waits on Ian's next `buildMods` with tests (#3213; its other modules are other lanes') |
| 3 | One owner for folk lives, family, the reeve, relief and the dead (#2325) | Done 33fcf12e: default recorded in DESIGN-CALLS.md (decision 17: the Rust rules own them once ported; Legends' Java is the live rule until then). The port is the Annal/sim-core thread's (#2324, #2325) |
| 4 | Artefact verb overlaps ruled and applied (#2599) | Done 33fcf12e (#2599 closed): the card's recommendations 1b 2a 3a 4a 5a as agent defaults; the Ashen Sling anchors to an ash mark (uncompiled); the stand-in summon bodies are art, #3355 |
| 5 | Lore text says only what happened: the Founding Record from the ledger, memorial stones, artifact histories, placed books, townsfolk pasts (#3277, #3278, #1721, epic #1634) | Antigravity's rows |
| 6 | Heirloom artifacts render their assembled sprite and carry stats (#3286, #3287, #3288) | Antigravity's rows; the parts library is art (#3285, after Dec 15) |
| 7 | Family life follow-ups (#682): player-to-player marriage, children who follow | #682 closed: ledger rows and spouse drift were done; player-to-player marriage (#3356) written: both offer a ring within a minute, no births (DESIGN-CALLS.md), uncompiled; children who follow (#3357) written: a parent sneak-uses a grown child with an empty hand to cycle follow, stay and free, as Exile Command's MOVE and HOLD orders stamped with the parent (`ChildOrders`, `ChildFollow`, test `ChildOrdersTest`), no cost (kin aren't hired, so #2516's day hire doesn't apply); uncompiled |
| 8 | Heat reactions read shared material data (#3227) | Open. #52 closed without block heat points, so Legends' `heat/materials.json` is the table today; #3227 needs whichever lane owns shared material data to add ignite/melt points first. Not started |
| 9 | Art: shade, coffin, headstone, boards, wanderer bodies (#2941); the artifact parts library (#3285) | Art, after Dec 15 |
| 10 | Docs current: the Legends README, lore-generation.md, this file | Kept current by this lane |

The last 20% of every coded outcome is Ian's build: compiled and seen in a game.

## Status, 2026-12-11

About 50% when the lane began; about 55% after the first pass (calls settled, tests fixed in code, Ashen Sling
reworked, players can wed; nothing compiled or seen); about 57% after the second (grown children follow and stay,
#3357, cb0dc69c; uncompiled). No Claude-lane rows are left. Left, by who: Ian's build (#3091, #3213's test run,
#1257's play-through, #3356's two-client check), Antigravity (#3277, #3278, #1721, #3286-#3288), the Annal / sim-core
thread (#2324, #2325 ports; #1562 realm history; #1716 and #3135, whose Java story wiring waits on the Rust port,
#2433 and #2439), art after Dec 15 (#2941, #3285, #3355). #2138 (Grove lore from the Record) waits on #3277.
#3227 waits on a decision of who owns shared block material data (ignite and melt points): no such contract exists
since #52 closed, and defining one is a cross-system call, not this lane's; Legends' own `heat/materials.json` stays
the live table until then.
