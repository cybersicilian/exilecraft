# Moved from HANDOFF.md Current state, 2026-12-02, thirty-second pass

2026-12-02: **No cloud walls round floating islands, and a smoother Welkin crossing** (Ian; 11b0f27b, [#1635](https://github.com/cybersicilian/exilecraft/issues/1635), [#1609](https://github.com/cybersicilian/exilecraft/issues/1609); [welkin.md](docs/welkin.md) § The cloud deck): built and unit tested, not seen in a client; that the banks are the boxes Ian saw is inferred from code.

2026-12-02: **Rivers flow** (Ian; 56b2a9ee, [#1581](https://github.com/cybersicilian/exilecraft/issues/1581); [worldgen.md](docs/worldgen.md) § Water): new chunks lay the top two blocks of river-biome rivers as running water; built and unit tested, not seen in a world.

2026-12-02: **Favourite foods are learned by offering them** ([#1817](https://github.com/cybersicilian/exilecraft/issues/1817); [bestiary.md](docs/bestiary.md)): `bestiary/Diet`; a food used on a creature, or that it comes to, is recorded and is one study. `:exile-core:build` passed; not seen in a game.

2026-12-02: **Level-up banners and skill XP rows** (Ian; 75849976, [#1816](https://github.com/cybersicilian/exilecraft/issues/1816); `LevelBanner`, `SkillRows`): `exile-core` tests pass, not seen in a client.

2026-12-02: **The atlas lists its landmarks** (Ian; [#1814](https://github.com/cybersicilian/exilecraft/issues/1814); [worldgen.md](docs/worldgen.md) § Maps and the atlas): a searchable column of the peaks, villages, landmarks and landforms its maps letter; hovering one rings it on the plate or points to it from the edge, clicking centres on it. `exile-wilderness` builds and `AtlasPlacesTest` passes; not seen in a client.

2026-12-02: **One talk box with many more topics; quest and shop marks over NPCs** (Ian; [#1810](https://github.com/cybersicilian/exilecraft/issues/1810), [#1811](https://github.com/cybersicilian/exilecraft/issues/1811); cf4a75e9): built, Commons unit tests pass; not booted, no GameTest, unseen in a client. Left: greetings by relationship, envoy and delver lines.

2026-12-02: **The Abyssal Chasm has a range it can reach** ([#1812](https://github.com/cybersicilian/exilecraft/issues/1812)): open sea under -0.2, since the sea lift keeps inland seas over -0.35 (worked out from Tectonic's formulas and the server log, not generated). Simple Voice Chat's leftover jar is out of `fg27-test-all`. A fresh world to prove all six is still wanted.

2026-12-02: **Alex's Caves can find the overworld again; its Tectonic warning and Better Clouds' GPU message are off** ([#1812](https://github.com/cybersicilian/exilecraft/issues/1812)): `RingBiomeSource` hid the level from the mod, and 0 of 36,344 generated chunks held a cave biome; `RingInstaller` samples the climate map before wrapping it. Compiled, not booted; fresh-world check, CSC's notice and voice chat's macOS message are open there.

2026-12-02: Saltcrust Flats has shovelable salt crust yielding rock salt and is guaranteed in the Frontier (#1710); generated data and texture checked, build queue blocked by sandbox permissions, and in-game verification remains under #1659.

2026-12-02: **Zombie villagers are zombie townsfolk, which hunt townsfolk; the killed rise as them** (Ian; [#1815](https://github.com/cybersicilian/exilecraft/issues/1815)): `ZombieFolkRenderer`, same entity id; `Risen`. Built, unit tested, not seen in a game.
