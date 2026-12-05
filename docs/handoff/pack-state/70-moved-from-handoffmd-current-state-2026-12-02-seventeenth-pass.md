# Moved from HANDOFF.md Current state, 2 Dec 2026 (seventeenth pass)

Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-02: **No decor palette places a cut block** (Ian's yes; 51072aa2, closed [#1748](https://github.com/cybersicilian/exilecraft/issues/1748)): six Wilderness palettes swapped; `check_decor_palettes.py` reads the generated ledger and runs in `regen.sh --check`. New worlds only; not seen in a client.

2026-12-02: **The Sunken Foundry uses the whole pack** (Ian; 23478dfa, [#1198](https://github.com/cybersicilian/exilecraft/issues/1198)): labyrinth rooms furnished by purpose from four decor palettes (`FoundrySuite`; `DecorPalettes` is Exile Core's now), twelve loot tables by place at Acts 1, 4 and 5 from `tools/progression/site_loot.py`. New worlds only. Builds; Foundry GameTests pass, two others fail ([#1746](https://github.com/cybersicilian/exilecraft/issues/1746), [#1556](https://github.com/cybersicilian/exilecraft/issues/1556)); not seen in a client.

2026-12-02: **The Wake Hall's library reads as a library, and its bays differ** (Ian; 4d3fb3a4, [#1521](https://github.com/cybersicilian/exilecraft/issues/1521); [DESIGN-CALLS.md](docs/progression/DESIGN-CALLS.md) § The library reads as a library): stalls, nooks and a loft (`foundry/WakeStalls`), four of every guide in uneven, mixed piles (`exile-rules` `Shelving`), a fate per cryopod and corner scenes (`WakeBays`), the walled-in supply barrels freed. New worlds only. Unit tests and both GameTests pass; seen only in offline renders with vanilla stand-ins, not in a client.
