---
name: living-world
description: Dwarf Fortress-inspired "Living world" simulation proposal for the pack: where it lives, the ranked ideas, status
metadata:
  type: project
  modified: 2026-11-29T01:52:54.127Z
---

- 2026-11-29 Ian asked to explore Dwarf Fortress for emergent simulation ("make the world really feel alive").
- Proposal = design document tab "Living world" (tab id 7ee4cf99-8f62, body 1cfabeaf-cc9e): https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm#7ee4cf99-8f62. Tracking issue #153; HANDOFF PR #154 (draft -> user/Ian).
- Ranked: 1 Chronicle (Ledger event log + carved memorials, Core), 2 maker's marks/storied items, 3 townsfolk traits/likes/memories/ties + Census Board (Commons), 4 graves/shades, 5 travelers on roads, 6 named raid leaders who return (Frontier), 7 Founding Record prehistory (60 yrs, dozens of figures, authors lore books), 8 the Calling (strange-mood analog -> relic with a unique verb), 9 reeve asks, 10 vermin/predators, 11 water-bearing stone seeps, 12 heat from material table, 13 generated deep wanderers.
- Rules: DF gives rules not content; all sim on Commons' daily step, event hooks or one-time worldgen job; no per-block temperature or pressure fluids.
- Ian 2026-11-29: ALL Living world ideas live in one mod, **Exile Legends** (mods/exile-legends, depends on Core+Commons+Frontier, nothing depends on it). First slice of all 13 ideas merged into user/Ian via PR #154 (73591c4); Commons got MoodModifiers/TownEvents/GRAVE+TOMB hooks. Compiles on the Mac, 65 tests; full server/client run not done yet. Follow-ups #171-#173, #175-#177.
- By hand tab (Vintage Story knapping etc., #156) is owned by the Act 0 thread; part builder removed at Act 0.
- Ian may be playing on the Mac: then Gradle only, launch nothing.
