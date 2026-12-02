# Moved from HANDOFF.md Current state, 2026-12-02, twenty-third pass

2026-12-02: **Twelve superskills hold the skills in groups** (Ian; ee55f626, 3c763aea, [#1761](https://github.com/cybersicilian/exilecraft/issues/1761); [superskills.md](docs/progression/superskills.md)): XP, learning, head starts and three perks each; one Skills page in the Ledger. Its 11 GameTests pass; no client look yet.

2026-12-02: **The Bestiary has every creature, and every Ledger list searches and filters** (Ian; 5c1557ef, 143a7d55, f6658f52, [#242](https://github.com/cybersicilian/exilecraft/issues/242); [bestiary.md](docs/bestiary.md)): 975 pages (322 critters, own filter; forms count for their species) with accounts and notes. The notes are anatomical highlights under plain, shared part names, in the Herbarium and Lapidary too (Ian; 7436df9d, 85ff0971). The page was seen in a client at 08:17; the fixes since (9aa8d72f: notes beside their parts, inked leaders, boxes that fit what is drawn), traits, folds and critters were not: Ian stopped all tours (10:13). Guessed facts: [#1766](https://github.com/cybersicilian/exilecraft/issues/1766).

2026-12-02: **Waiting for a build slot is cheap** (c5c385a1, [#1706](https://github.com/cybersicilian/exilecraft/issues/1706)): eight waiting builds start 5 processes a second, not 100. Same rules and messages; `python3 tools/game-slot/test_build_slot.py` passes.
