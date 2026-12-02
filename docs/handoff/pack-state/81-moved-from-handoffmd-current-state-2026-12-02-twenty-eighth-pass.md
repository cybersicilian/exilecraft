# Moved from HANDOFF.md Current state, 2026-12-02, twenty-eighth pass

2026-12-02: **Stream foam no longer crashes the client** ([#1797](https://github.com/cybersicilian/exilecraft/issues/1797), de3510a0; a zero lifetime divided by): on `main`, and that one class patched into `fg27-test-all`'s jar (backup in its `.jar-backups`); not seen in a client. Ian's 12:10 freeze at a tower was the whole Mac (boot reason `pwrbtn`, no panic), short of CPU since 11:40; no game fault found.

2026-12-02: **New icons for all 48 vanity clothes** (Ian; a39af03f, 92bcae45; [characters.md](docs/characters.md)); not seen in a client ([#1645](https://github.com/cybersicilian/exilecraft/issues/1645)).

2026-12-02: **More day than night at every latitude** (Ian: the cycle "more "natural" at all latitudes", "more daylight than night especially in the starting area"; [sky.md](docs/sky.md) § More day than night): the sky's pole is turned off the Foundry, the sun shows half its seasonal climb and leans toward you. The Foundry has a day of its own (53% to 64% of the clock, sunrise in the map's east), the prime meridian's equator at an equinox is still vanilla's. Sky tests pass; not booted ([#1688](https://github.com/cybersicilian/exilecraft/issues/1688)).

2026-12-02: **Sprites have one style guide**, [docs/sprite-style.md](docs/sprite-style.md) (Ian); 63 Exile Core items are redrawn to it from ChatGPT sheets (83da908e, `tools/textures/item_drafts.py`), not yet seen in a client ([#1794](https://github.com/cybersicilian/exilecraft/issues/1794)).
