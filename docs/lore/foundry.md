# The Sunken Foundry: lore

The Foundry's story as the world tells it. Dates are the Reckoning of the Fall ([history.md](history.md)); the
dungeon as built is `mods/exile-frontier/.../foundry/` (`FoundryBuilder` and the classes it names) and
[../worldgen.md](../worldgen.md); the boss is [../bosses/06-foundry-keeper.md](../bosses/06-foundry-keeper.md).

## Canon

Settled for [#1892](https://github.com/cybersicilian/exilecraft/issues/1892) (2026-12-08; DESIGN-CALLS § Sunken
Foundry canon). Anything else that disagrees with this section is wrong and should point here.

1. **Built on the surface, sunk on purpose.** The Foundry was the order's bell foundry, standing at the centre on
   the coppice's charcoal; on Starfall Night its masters watched the stars burn from its roof (`record_starfall`).
   Over the Sixty Years, as the Hollow Star drained the Resonance, the order cut its furnaces down toward heat that
   isn't Resonance and sank the Foundry after them, by its own hand ("We sank the Foundry ourselves", the letter
   `exile_core:books/foundry_sinking`). It was neither buried by the Starfall nor built underground. The Wake Hall
   over its shaft is the Archon's, a barrow raised on the old ground.
2. **Sealed for one season.** The last of the order went down and sealed the doors in the winter of year 60
   (`record_foundry_sealed`); the Wake is the 1st of Thaw, year 61. The decay in the halls (fallen shelves, cracked
   stone, the dead at their books, moss and roots) is sixty years of a failing order abandoning level after level
   as it went deeper, not years of the seal.
3. **The Descent opens onto the Undergarden.** The Descent is the shaft the order cut under the labyrinth; it lands
   in the Undergarden at (0, 48, 0) (`foundry/Below`, [../globe.md](../globe.md) § The poles). The order's furnaces
   went on down through the Undergarden's floor to the Nether forges the Slag Regent keeps, so the Nether is "under
   the Foundry" one layer further down: the polar axis runs Descent, Undergarden, Nether, Core. No text says the
   Descent drops into the Nether.
4. **The Archivist is bound in the Archive.** He stands chained to his ledgers in the cell block at the north end of
   the Archive's nave, the first hall under the Wake Hall (`FoundryArchive`, at (0, f + 1, -9)), not at a door and
   under no curse. The Archive is the order's record room: the Foundry's ledgers, which he kept forty years, and the
   books the Keeper still makes him keep. The Keeper's Hall lies below it.
5. **The Keeper is grey cast iron with copper fittings.** Sand-cast grey iron, copper fittings and a pale fireclay
   crucible (the caster redraw, #2045); its spawn egg is grey and copper (`0x5d6066`, `0xb87333`). Ember orange is
   only its heat (its skin goes from grey to white heat) and the hall's fires. It is not rust-red; rust and slag are
   the Slag Regent's.
6. **Resonance never shows as a vanilla light** ([../worldgen.md](../worldgen.md), blocks for built things). The blue-
   white of the deep's vents and the Descent chamber is meant as Resonance; as built it is sea lanterns, which breaks
   that rule, so those lights need a Resonance block of their own (follow-up, not yet built).
7. **Act.** The Keeper is fought in Act 4. The upper halls (the Archive and the Keeper's Hall) are open from day one,
   so their stores are the Archive's early loot (`FoundryLoot.ARCHIVE_STORE`); the bell-foundry look is the Foundry's
   own, which is why it reads as the Acts 4-5 palette. Loot follows when a room is reached; the look follows what
   the place was.
