# Current state carried from HANDOFF, 2026-12-02

2026-12-02: **Structure motifs become real decor** ([#1864](https://github.com/cybersicilian/exilecraft/issues/1864); Ian: "Motifs like this in all structures should use actual decorative blocks"): every structure piece, from any mod, is rewritten as it is placed (Exile Wilderness `world/motif/`, `StructureMotifsMixin`): open trapdoors over a drop become Macaw's balcony rails, trapdoors flat beside a window Macaw's shutters, capped fence posts Handcrafted tables, stairs with trapdoor or sign arms Handcrafted chairs and couches, and rails on logs log straps (folded in). Same wood or nothing (`WoodPieces`, Exile Core `world/decor/`). Any motif turns off in `exile_wilderness-motifs.toml`. Compiled and tested (`:exile-wilderness:build`); not seen in a client (the look is in #602's tour). Ambiguous trapdoor uses wait on [#1865](https://github.com/cybersicilian/exilecraft/issues/1865). Detail: docs/worldgen.md § Structure motifs.

2026-12-02: Globe exports show live (`tools/globe/preview.html?live`); a fresh world on seed `BC2027` waits on Ian and the game slot: [details](docs/handoff/pack-state/91-globe-live-bc2027-2026-12-02.md).

Still true from the entries moved below: cut-id pruning is off (`unload.json` `enabled: []`) until [#1297](https://github.com/cybersicilian/exilecraft/issues/1297)'s keep list is booted, and 103 issues whose code is on `main` wait on a boot ([#1506](https://github.com/cybersicilian/exilecraft/issues/1506)).

**Older entries of 1 and 2 Dec, a file per pass:** parts 21 to 94 of [docs/handoff/pack-state/](docs/handoff/pack-state/), newest last; `grep -rn <word> docs/handoff/pack-state/` finds one.

**Systems built earlier, waiting on a client look:** skills, meals, coins and shops, townsfolk, invasions, the Resonant Art, turrets, weather, irrigation, wires and the aesthetic pass; the list with its issues is in [docs/handoff/systems-awaiting-client-look.md](docs/handoff/systems-awaiting-client-look.md).

**Waiting on Ian:** verdicts on the Acts 5-10 plot ([#533](https://github.com/cybersicilian/exilecraft/issues/533)) and the perk-tree draft ([#547](https://github.com/cybersicilian/exilecraft/issues/547)); the sickness cures ([#80](https://github.com/cybersicilian/exilecraft/issues/80) item 2, board card c-ac62c3). The rest of #80 is on main: First Aid's config, its wounds key unbound, sprint blocking inside vanilla's check (`client/SprintGate`), hit location left to First Aid (DESIGN-CALLS § Body follow-ups, #80); its medicines go to Core draughts in [#1796](https://github.com/cybersicilian/exilecraft/issues/1796).

