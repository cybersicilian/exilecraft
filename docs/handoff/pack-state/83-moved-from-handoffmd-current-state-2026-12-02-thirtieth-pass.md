# Moved from HANDOFF.md Current state, 2026-12-02, thirtieth pass

2026-12-02: **Townsfolk's and pre-placed beds don't make a home, and inns let rooms** (Ian; 9e5646bf, [#1793](https://github.com/cybersicilian/exilecraft/issues/1793); [houses.md](docs/houses.md)): compiles, unit tests pass, not seen in a game ([#1804](https://github.com/cybersicilian/exilecraft/issues/1804)).

2026-12-02: **Everyone who keeps a shop has Shop in both talk boxes, and only they speak of prices** (Ian; a61f4381; `TownShop.keeps`, `TownShop.serve`): built, unit tests pass; its GameTest (`TownShopGameTest`) not run, not booted. Next: [#1801](https://github.com/cybersicilian/exilecraft/issues/1801), a worker's prices don't follow their mood as they say.

2026-12-02: **The location tag names the building and its owner** (Ian; dc13c039, [#1798](https://github.com/cybersicilian/exilecraft/issues/1798); [houses.md](docs/houses.md)): builds and tests pass, unseen in a client.

2026-12-02: **Every species has its own body, and the creation sheet has icons** (c92f957c, [#1802](https://github.com/cybersicilian/exilecraft/issues/1802)): builds, not seen in a client.

2026-12-02: **Peat lies under the Blackmoss Fen's moss and burns as a slow fuel** ([#1708](https://github.com/cybersicilian/exilecraft/issues/1708); `RingBlocks`, `gen_ring_biomes.py`, `tools/textures/designs_rings.py`): 2-4 deep in place of mud, shovel, 2400 ticks; the fen is now guaranteed in the Settling ring (design call 16). Compiles; the ring tests pass (the guaranteed list still fits its anchors); not booted, so the fen ground is unseen in a world. Jet finds and cold-smoking: [#1806](https://github.com/cybersicilian/exilecraft/issues/1806).
