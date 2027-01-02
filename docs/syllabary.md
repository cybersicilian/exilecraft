# Syllabary

Nightly .11 preview · [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) · [Design](http://exo/office/o-3f171bdf786b)

Enable `-Dexile.syllabary11=true` on both sides of a disposable world with Ars Nouveau. The desk accepts Liquid Resonance from Create Enchantment Industry. The preview uses the existing Rune circuit and supports a single Fork with a common Join as the entry and exit. A placed sign uses one ordinary Resonance Rune socket.

## Build the Platform

Make a 7 × 7 square with a one-block polished blackstone border. Replace the middle block of one edge with the Syllabary, facing into the square. Fill the 5 × 5 interior with full dry blocks and add another layer of full blocks on top of that interior. Leave air above. Replace the eight floor blocks of the inner diagram with Resonance Runes. The desk sits one block below the Rune surface.

Use the same owner throughout. Face the direction of each arrow as you inscribe the Rune. The following diagram faces south. The middle square is empty. Each branch must reach the Join from the side.

```text
         Syllabary
             ↓
Relay ↓   Fork ↓   Relay ↓
Count ↓     ·      Relay ↓
Relay →   Join ↓   Relay ←
```

Use a prismarine shard for Fork, gold nuggets for Relay, a 1 Second Timer for Count and quartz for Join. Give every Rune its ordinary charge. The desk has a separate 4,000 R reserve. Attach a Liquid Resonance pipe to a side or the underside. No block should obstruct the circle.

## Draw and Encode

Make eight doses of Resonant Ink with Rare Ink, an amethyst shard, two glowstone dust and a glass bottle. Use them on the desk to fill the well. Use the desk with an empty hand. Drag with the left button to draw or the right button to erase. Follow the gold edge marks to line up a stroke. Compare **Bound** with **Draft** to see which pixels will change.

| Action | Keyboard |
| --- | --- |
| Move the cursor | Arrow keys |
| Draw or erase a pixel | Space or Backspace |
| Undo a stroke or recover a cleared drawing | Ctrl+Z or ⌘Z |
| Redo | Ctrl+Shift+Z or ⇧⌘Z |
| Encode | Enter |
| Cancel a replacement | Esc |

The button shows the total ink cost. If the well runs short, the line under the drawing gives the amount to add. Choose **Re-encode** to review a change and **Replace** to retire the old copies.

Encoding uses one dose plus one dose per 64 filled pixels, rounded up. You receive an Encoded Rune. Use paper on the desk for another copy. Install a copy on a blank Resonance Rune within the sphere, pointing at the next step. Replacing a binding requires a second confirmation and retires copies of the previous revision.

The desk spends 1 R per 10 seconds while the binding is active and loaded. Each amethyst shard increases the tier, up to three. The two upgrades extend the radius from 16 to 32 and 64 blocks, with respective costs of 2 and 4 R per 10 seconds. Each Rune still pays its own upkeep.

## Test Nested Circles

Place a second desk 12 blocks east. Build the same circle, substituting the first Encoded Rune for Count. Encode the second circle. Put its sign on a Rune 15 blocks farther east, pointing east into a fresh Count. Place a lever immediately west of the outer sign on a charged redstone block. Turn it on once, wait for the flares and read the two Count Runes with an empty hand. Both should advance once.

The first desk checks the sign on the second platform. The second desk checks the outer sign. The whole path must be loaded, powered and within each local range. Restoring power requires a fresh pulse. A desk keeps the drawing, revision, charge, ink and fractional upkeep across reloads. A pulse shares the original 96-step budget throughout nested circuits.

## Verification

Use the shared game slot and an isolated run directory with the .11 property enabled. Run the `syllabary` GameTest batch with `-PwithMagic`. The test exercises the two platforms, a powered lever, ink, duplicate encoding, saved data, upkeep, starvation and recovery. The full pack still needs recipe, progression and player acceptance.
