# Moved from HANDOFF.md Current state, 2026-12-02, twenty-ninth pass

2026-12-02: **Speech bubbles are dark panels, Jade's box is at the top left** (Ian; 3b1110fd; `cue/client/SpeechRenderer`, `pack/config/jade`): compiled, not seen in a client ([#672](https://github.com/cybersicilian/exilecraft/issues/672)).

2026-12-02: **Stream foam no longer crashes the client** ([#1797](https://github.com/cybersicilian/exilecraft/issues/1797), de3510a0; a zero lifetime divided by): on `main`, and that one class patched into `fg27-test-all`'s jar (backup in its `.jar-backups`); not seen in a client. Ian's 12:10 freeze at a tower was the whole Mac (boot reason `pwrbtn`, no panic), short of CPU since 11:40; no game fault found.

2026-12-02: **Sprites have one style guide**, [docs/sprite-style.md](../../sprite-style.md) (Ian); 63 Exile Core items are redrawn to it from ChatGPT sheets (83da908e, `tools/textures/item_drafts.py`), not yet seen in a client ([#1794](https://github.com/cybersicilian/exilecraft/issues/1794)).

2026-12-02: **The inventory panel is as tall as its open rows** (Ian: "Yes, shrink it"; [#1795](https://github.com/cybersicilian/exilecraft/issues/1795)). `inventory/InventoryRows` closes Exile's inventory up over pack and own rows not open, `PackInventoryScreen.cut` does the same for your own rows with a backpack worn; both grow as pockets and packs open rows. Built, unit-tested, not seen in a client. Detail: [hud-and-inventory.md](docs/handoff/hud-and-inventory.md).
