# Moved from HANDOFF.md Current state, 2 Dec 2026 (eighteenth pass)

Entries moved out of `HANDOFF.md` § Current state to keep the hand-off under its size limit. They were true when written.

2026-12-02: **Townsfolk and other people are drawn by the character kit** (Ian: "use this character customizer engine for townsfolk, etc. too (and NPCs, etc. wherever possible)"; e85f0698, [#1749](https://github.com/cybersicilian/exilecraft/issues/1749); [townsfolk-and-merchants.md](docs/townsfolk-and-merchants.md) § Looks): townsfolk, travellers, the 13 specialists and shades are cast from the sleepers' look kit (32061b2a, [#1742](https://github.com/cybersicilian/exilecraft/issues/1742): 14 look slots, 48 clothes, 3D parts; unbooted too, [#1645](https://github.com/cybersicilian/exilecraft/issues/1645)) and wear 3D hair, hats and clothes (`FolkRenderer`, `FolkLayer`; tables and art in `tools/skins/folk*.py`). Builds and unit tests pass; not booted.
