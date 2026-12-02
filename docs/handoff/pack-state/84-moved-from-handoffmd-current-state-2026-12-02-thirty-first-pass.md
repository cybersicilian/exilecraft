# Moved from HANDOFF.md Current state, 2026-12-02, thirty-first pass

2026-12-02: **Clothes and armour resist elements and harsh places**, as pips on their cards (Ian; 96800e65, [#1800](https://github.com/cybersicilian/exilecraft/issues/1800); [resistances.md](docs/resistances.md)). Compiled and unit tested, not booted.

2026-12-02: **Players are shown as their character, by the name they chose** (Ian; 78dcf7c4, [#1799](https://github.com/cybersicilian/exilecraft/issues/1799); [characters.md](docs/characters.md) § Wherever you are shown): obituary, graves, tab list, chat heads, player heads, books, maker's marks, chronicle lines. Built, on `main`; not seen in a client, not in the test client's jars.

2026-12-02: **Seasons differ by hemisphere; migrants follow them** (Ian; #1786, #1780; [sky.md](docs/sky.md), [migrants.md](docs/migrants.md)): tests pass, unseen in a client.

2026-12-02: **F3 is an instrument roll in survival; the compass bar and map follow technology** (Ian; 28718c50, [#1789](https://github.com/cybersicilian/exilecraft/issues/1789); DESIGN-CALLS § Instruments). Unit tested, not seen in a client.

2026-12-02: **Join chat is quieter** (Ian's screenshot; left: [#1808](https://github.com/cybersicilian/exilecraft/issues/1808)): First Aid's admin command list is off (`commandTipsEnabled`), its login line is cancelled (`mixin/compat/firstaid/client/LoginTipMixin`), and Enhanced Celestials' translation settings ship (`config/enhancedcelestials2core/translations.json`). The mixin is not compiled or seen in a client; it waits for the next build.

2026-12-02: **Item cards show no sentences at rest; tips and screens are shorter** (Ian; [#1807](https://github.com/cybersicilian/exilecraft/issues/1807); [feedback.md](docs/feedback.md) § The look of a screen): prose waits for Alt (`CardFold`, `Prose`), 46 tips cut, tactical and atlas key help are hovers, the reckoning note is gone. Compiled, `ProseTest` passes; not seen in a client, not in the playtest jars.

2026-12-02: **Right-click harvest integration is incomplete** ([#101](https://github.com/cybersicilian/exilecraft/issues/101), reopened). The pinned jar's event order, seedless replanting and possible repeated-harvest XP suppression need fixes and in-game tests; soil N-P-K and its harvest integration remain in [#979](https://github.com/cybersicilian/exilecraft/issues/979) and [#924](https://github.com/cybersicilian/exilecraft/issues/924). The jar audit is in `pack/BOOT-TEST.md`.

2026-12-02: **A Create contraption's storage is nearby storage; Tom's Simple Storage and Contraption Terminals are cut** ([#73](https://github.com/cybersicilian/exilecraft/issues/73); `compat/ContraptionStores`, `PackAnimals.addSource`, `storage/ItemsOnlyHandler`): riding or standing by a contraption puts its chests and vaults in the nearby panel, craft from nearby, porters and towns; items-only mounts keep the chest rule. Compiled, not seen in a client.
