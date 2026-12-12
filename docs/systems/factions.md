# System: factions, names and characters

Lane doc for the 2026-12-11 "every system to 100%" push. Plan rows: `docs/progression/plan-100.csv`, Kind=System,
Item "Conlang, tongues, names, factions and characters" (52% when the push began).

## What the system is

- **Core factions** ([factions.md](../factions.md)): the Crown, the Starwatch, the Hollowed, the living Vigil and
  (Ian's card of 2026-12-04) the Adherents. Data in Exile Legends `legends/core_factions/` and `legends/orders/`;
  pure rules in `libs/exile-rules` `order/` (CoreFaction, CoreStandings, VigilCells) and `story/` (OrderBeats,
  OrderCast); in-world wiring in Legends `factions/` (CoreFactions, CoreStandingData, CoreFactionHooks).
- **Peoples** ([mob-uses-and-factions.md](../mob-uses-and-factions.md) § 4): town standing with invasion forces and
  the afflictions' courts and packs (Legends `legends/factions/`).
- **Names** ([naming.md](../naming.md), #1540): one engine (`libs/exile-rules` `names/`) and one table of cultures
  (Exile Core `exile/naming/`) for people and places.
- **Characters** ([characters.md](../characters.md)): character creation, species, backgrounds, per-character
  claims and standing keyed by `Characters.id`.

Not this lane: the conlang, tongues, dialects and townsfolk voices and talk (#2277, #2278, #3290, the languages
thread), bosses, Annal, cutscenes, home towns. Rows marked Antigravity (#3306, #3307, #3308, #2277, #2278) are
Gemini Antigravity's.

## 100% means

| # | Outcome | Status |
|---|---------|--------|
| 1 | The four core factions load as data, with per-character standing, ranks, the Hollowed oath and Ledger lines | Done in code (5e05c900, ca44a018; #2112), uncompiled. Waits on Ian's build: run `CoreFactionGameTest`, swear to the Hollowed and see a band spare you (#2112) |
| 2 | Each core faction has an order line of five bands around the Director's crisis | Done in data and tests (#2111, #2113, #2115, #2117, #2119 beats) |
| 3 | The Adherents are the fifth core faction (Ian's card 2026-12-04): faction file, order line, rank titles, a name voice | Done in data (this lane, 2026-12-11; scope default in DESIGN-CALLS.md § The Adherents in scope): faction file, order line, lang, names, tests. Uncompiled. Confession wired (a Penitent pardoned by a town's cleric for a gold tithe, `AdherentConfession`). Grand Aester is a capital style (terraced, placed act 2, act-2 loot). All four rank powers wired (`AdherentPowers`, #3335). Left on #2266: the Blender Basilica as a template, delta siting, Jev's room pass |
| 4 | Rank powers, quartermasters and the defector's way are wired | Landed on main by Antigravity (67945ad1 #3306, 1347058a #3307, 29053189 #3308), uncompiled; their issues are theirs to close |
| 5 | The living Vigil in the world: members marked, the letter, rumour tellers, night meetings | Marks, the letter, the first beat, night meetings and the Archon's offer landed (this lane: `VigilMarks`, `VigilHooks`, `VigilMeetings`, `ArchonOffer`, #2119, #3346), uncompiled; cell letters came with #3306. Left: tellers (#3290's talk thread), the Archon's scene (bosses thread) |
| 6 | Names: every people the world has names in its own voice | Done: Settler, Starwatch, Artificer, Hollowed (#1540) and the Adherent voice (this lane). PeoplesTest updated; waits on a test run |
| 7 | Characters: creation, species and backgrounds in code | On main; play checks in #2489 and #3126 (Ian). Art: #2995, #3059 |
| 8 | Docs current: factions.md, naming.md, this file | Kept current by this lane |

## Status, 2026-12-11

About 76% (from 52%): everything this lane can write without a build is in, Grand Aester's city (edbe5f81c7), the
Vigil's night meetings and the Archon's offer (#3346) and the Adherents' powers (#3335) included. Agent work left: Grand
Aester's Blender Basilica as a template and true delta siting (#2266). Waiting on Ian: a build and the GameTests (#2112), play
checks (#2489, #3126), art (#2995, #3059), the NeoVitae soul network call (#2841).

The last 20% of every coded outcome is Ian's build: compiled and seen in a game.
