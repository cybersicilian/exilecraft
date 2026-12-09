# Moved from HANDOFF.md Current state, 2026-12-02, thirty-second pass

2026-12-02: **One talk box with many more topics; quest and shop marks over NPCs** (Ian; [#1810](https://github.com/cybersicilian/exilecraft/issues/1810), [#1811](https://github.com/cybersicilian/exilecraft/issues/1811); cf4a75e9): built, Commons unit tests pass; not booted, no GameTest, unseen in a client. Left: greetings by relationship, envoy and delver lines.

2026-12-02: **The Abyssal Chasm has a range it can reach** ([#1812](https://github.com/cybersicilian/exilecraft/issues/1812)): open sea under -0.2, since the sea lift keeps inland seas over -0.35 (worked out from Tectonic's formulas and the server log, not generated). Simple Voice Chat's leftover jar is out of `fg27-test-all`. A fresh world to prove all six is still wanted.

2026-12-02: **Alex's Caves can find the overworld again; its Tectonic warning and Better Clouds' GPU message are off** ([#1812](https://github.com/cybersicilian/exilecraft/issues/1812)): `RingBiomeSource` hid the level from the mod, and 0 of 36,344 generated chunks held a cave biome; `RingInstaller` samples the climate map before wrapping it. Compiled, not booted; fresh-world check, CSC's notice and voice chat's macOS message are open there.

2026-12-02: **Join chat is quieter** (Ian's screenshot; left: [#1808](https://github.com/cybersicilian/exilecraft/issues/1808)): First Aid's admin command list is off (`commandTipsEnabled`), its login line is cancelled (`mixin/compat/firstaid/client/LoginTipMixin`), and Enhanced Celestials' translation settings ship (`config/enhancedcelestials2core/translations.json`). The mixin is not compiled or seen in a client; it waits for the next build.

2026-12-02: **Item cards show no sentences at rest; tips and screens are shorter** (Ian; [#1807](https://github.com/cybersicilian/exilecraft/issues/1807); [feedback.md](docs/feedback.md) § The look of a screen): prose waits for Alt (`CardFold`, `Prose`), 46 tips cut, tactical and atlas key help are hovers, the reckoning note is gone. Compiled, `ProseTest` passes; not seen in a client, not in the playtest jars.

2026-12-02: **Right-click harvest integration is incomplete** ([#101](https://github.com/cybersicilian/exilecraft/issues/101), reopened). The pinned jar's event order, seedless replanting and possible repeated-harvest XP suppression need fixes and in-game tests; soil N-P-K and its harvest integration remain in [#979](https://github.com/cybersicilian/exilecraft/issues/979) and [#924](https://github.com/cybersicilian/exilecraft/issues/924). The jar audit is in `pack/BOOT-TEST.md`.

2026-12-02: Saltcrust Flats has shovelable salt crust yielding rock salt and is guaranteed in the Frontier (#1710); generated data and texture checked, build queue blocked by sandbox permissions, and in-game verification remains under #1659.

2026-12-02: **A Create contraption's storage is nearby storage; Tom's Simple Storage and Contraption Terminals are cut** ([#73](https://github.com/cybersicilian/exilecraft/issues/73); `compat/ContraptionStores`, `PackAnimals.addSource`, `storage/ItemsOnlyHandler`): riding or standing by a contraption puts its chests and vaults in the nearby panel, craft from nearby, porters and towns; items-only mounts keep the chest rule. Compiled, not seen in a client.

2026-12-02: **Zombie villagers are zombie townsfolk, and townsfolk a zombie kills rise as them** (Ian; [#1815](https://github.com/cybersicilian/exilecraft/issues/1815)): `ZombieFolkRenderer`, same entity id; `Risen`. Built, unit tested, not seen in a game.
