# Fortifications

Open **Multiblocks** in the Ledger. Select a plan, turn it to face the approach and
follow the layers from the ground up. Place the controller on the barrel and use
the controller with an empty hand. The same action reports operating range,
upgrades or the coordinates of the first block to repair. The Act on the plan
is required for commissioning in Survival. Each structure has four rotations.

The outline is made of ordinary blocks. Put stripes in the stonework, mix planks,
turn the logs or change the finish later using the alternatives in the plan. The
frame stays in the world. Its block faces, orientation, lighting, inventories and
collisions stay with it. Moving parts copy the block states at the plan’s
surface coordinates. For example, use two woods on opposite sides of a Ballista
Tower to give its moving arms different finishes.

## Field Guide

Sizes are width × depth × height. The block total includes the controller and
magazine, and excludes the separate cannon and consumables.

| Act | Plan | Size | Blocks | Controller | Supply | Reach |
| --- | --- | --- | ---: | --- | --- | ---: |
| 1 | Archer’s Nest | 3 × 3 × 4 | 28 | Arrow Turret | arrows | 22 |
| 1 | Musket Emplacement | 5 × 4 × 3 | 47 | Musket Turret | bullets or charged cells | 26 |
| 1 | Gatehouse | 7 × 5 × 8 | 161 | Arrow Turret | arrows | 20 |
| 1 | Watchtower | 5 × 5 × 12 | 106 | Arrow Turret | arrows | 34 |
| 3 | Seismic Listening Station | 5 × 5 × 3 | 34 | Fire Control | none | 36 |
| 3 | Ballista Tower | 7 × 7 × 10 | 147 | Arrow Turret | arrows | 31 |
| 3 | Artillery Battery | 13 × 17 × 7 | 294 | Fire Control | CBC rounds | 56 |
| 4 | Frost Spire | 7 × 7 × 15 | 110 | Fire Control | Frost Sac (8 pulses) or snowball (1 pulse) | 20 |
| 5 | Grave Bell | 9 × 9 × 13 | 137 | Fire Control | Congealed Blood (8 pulses) or rotten flesh (1 pulse) | 22 |
| 7 | Storm Coil | 11 × 11 × 21 | 299 | Fire Control | Charged Certus Quartz Crystal (12 pulses) or redstone dust (1 pulse) | 35 |
| 7 | Anti-Air Battery | 13 × 13 × 9 | 214 | Musket Turret | bullets or charged cells | 44 |
| 8 | Arcane Shield Generator | 17 × 17 × 19 | 237 | Fire Control | Source Gem (8 pulses) or amethyst shard (1 pulse) | 22 |
| 10 | Strategic Defense Array | 31 × 31 × 25 | 887 | Fire Control | Prismium Dust (16 pulses) or glowstone dust (1 pulse) | 64 |

### Working Positions

- The Archer’s Nest draws a bow and fires over the parapet. The Musket Emplacement
  cycles a sliding breech. The Ballista Tower winds two torsion arms and shoots
  critical, heavier arrows. Fit the extra barrel for a second paid shot.
- The Gatehouse winch covers a **three-wide** road. Its fence gates open when the
  approach is clear and shut on hostiles. Redstone power overrides the automatic
  close. Leave the approaches clear. The turret also fires arrows.
- The Watchtower sweeps a telescope, marks visible enemies and rings the town
  alarm on a raid. Guards muster without luring the next wave. A lookout waits
  at least 30 seconds between alarms.
- The Listening Station extends the drum network. A dig points the needles and
  reveals nearby hostiles. Each lost drum reduces the area covered.
- Face the Create Big Cannons mount toward Fire Control. Assemble the actual
  cannon and supply matching munitions. Keep the swept arc clear. The loading
  lift follows the fire signal. The cannon still controls which rounds it accepts.
- The Frost Spire slows groups. The Grave Bell calls a
  short-lived soul that pursues one enemy. A solid obstruction stops it. The Storm
  Coil arcs at visible hostiles without starting fires.
- The Anti-Air Battery tracks flying enemies. The Arcane Shield intercepts
  incoming hostile projectiles. Its pylons sustain its reach. The Strategic
  Defense Array sweeps a larger area, intercepts volleys and designates enemies
  for linked guns. It spends one charge per interception group or marking sweep.

## Supply, Damage and Upgrades

Build any Exilecraft barrel for the block directly below the controller. At a
carpentry bench, band six oak planks with two copper ingots for one oak barrel.
Load a single type of round before covering a recessed store. Guns can also
draw from adjoining stores. For a sealed magazine, use the extra barrel touching
the controller for refills. Powered defenses draw only from the main barrel.
Start dark walls with polished deepslate and the radar tip with a lightning rod.
Set the Smart Observer against a horizontal face at the centre of the radar.
Leave the arcane core above the shield tower clear. Existing drives still fit.
Load a prepared supply in the first available slot and keep single-use fuel behind it.
A powered defense takes the first usable item in slot order when a target calls for a pulse.
One pulse covers a whole group. The gauge shows the charges left in the current batch.
Stand-down and unloading preserve unused charges. Removing the controller ends its
commission and discards the reserve. The ordinary turret works before commissioning.

Use Seared Bricks in the masonry, Industrial Iron Blocks in the frame and Metal
Girders in place of iron bars. The Gatehouse winch takes a Create Gearbox or an iron block.
Use the Command Post for orders.

The controller checks the site once a second. A missing drive, main barrel or
cannon mount stops it. Losing the optic halves detection range. A missing
capacitor doubles the cycle time. A breach exceeding one fifth of the supporting
cells shuts the site down. Obsidian footings raise that limit to one third.
A partially unloaded site pauses. Replace the affected blocks to restore service.

Socket locations appear below as **(left, up, forward)** offsets from the controller,
looking out at the approach with the plan's front to the south. In the unrotated
plan positive X is east, positive Y is up and positive Z is south.

| Socket | Replacement | Effect |
| --- | --- | --- |
| Lens | Managlass, Crystal Glass, Quartz Glass or tinted glass | Eight extra blocks of range |
| Foundation | Steel block or obsidian | Tolerates a larger breach |
| Magazine | Any Exilecraft barrel | Another adjoining inventory for rounds |
| Barrel | Deployer | Fires a second shot after four ticks if ammunition and a target remain |
| Cooling | Packed ice | Shortens the cycle by a quarter, rounded down to whole ticks |
| Capacitor | Brass, Fluix or full copper block, including waxed or aged copper | Shortens the cycle by a fifth, rounded down to whole ticks |
| Link | Redstone Link or target | Prioritizes marked enemies, extends designation or marks intercepted attackers |
| Rune | Source Gem Block or amethyst block | Doubles the targets or interceptions in a group |

No cycle runs faster than four ticks.

- **Archer’s Nest** · arrow rack drive (0, -1, -1) · lens (-1, 0, 0) · foundation (0, -2, 0) · link (0, 0, -1) · barrel (1, 0, 1) · magazine (1, 0, 0) · **Motion sources** wood (-1, -1, 0) · wood2 (1, -1, 0) · iron (0, -2, 0)
- **Musket Emplacement** · ammo crate drive (0, 0, -1) · lens (-1, 0, 0) · foundation (1, -1, 1) · cooling (-1, -1, 1) · barrel (1, 1, -1) · magazine (1, 0, 0) · **Motion sources** iron (-1, -1, 1) · dark (-1, 0, 1)
- **Gatehouse** · gearbox drive (0, -1, -1) · lens (-1, 0, 0) · foundation (2, -5, -1) · link (0, -1, -3) · barrel (1, 0, 0) · magazine (0, 0, -1) · **Motion sources** wood (-2, 1, -1) · wood2 (2, 1, -1) · iron (0, -1, -1)
- **Watchtower** · alarm bell drive (0, 1, -2) · lens (0, 0, 1) · foundation (0, -9, -1) · link (1, -1, -1) · barrel (-2, 0, -1) · magazine (0, 0, -1) · **Motion sources** brass (-1, 1, -2) · glow (0, 0, 1)
- **Seismic Listening Station** · note block drive (0, 0, -1) · lens (1, 0, 1) · capacitor (1, 0, -1) · foundation (0, -1, -1) · link (-1, 0, 1) · **Motion sources** brass (1, 0, -1) · dark (-1, -1, 0)
- **Ballista Tower** · Tinkers’ Anvil drive (0, -1, -1) · lens (0, -1, 1) · foundation (1, -8, 0) · cooling (0, -2, 0) · link (1, -2, -1) · barrel (-1, 0, 0) · magazine (1, 0, 0) · **Motion sources** wood (-1, 0, -2) · wood2 (1, 0, -2) · iron (-3, 0, -2)
- **Artillery Battery** · gearbox drive (0, -1, -1) · lens (1, 0, 0) · capacitor (-1, -1, 1) · foundation (0, -2, 1) · cooling (1, -1, 1) · link (0, -1, 2) · magazine (-1, 0, 0) · **Motion sources** dark (-5, 0, 1) · brass (-1, -1, 1)
- **Frost Spire** · blue ice drive (0, 6, -2) · lens (0, 9, -2) · capacitor (0, 2, -2) · foundation (0, -2, -2) · rune (0, -2, 0) · cooling (1, -1, 0) · **Motion sources** ice (0, 6, -2)
- **Grave Bell** · bell drive (0, 5, -3) · lens (3, 3, -5) · capacitor (-3, 3, -1) · foundation (0, -2, -3) · rune (0, -2, -5) · link (3, 2, -1) · **Motion sources** brass (-1, 7, -3) · dark (-3, 5, -5)
- **Storm Coil** · lightning rod drive (0, 18, -5) · lens (0, 15, -5) · capacitor (0, 5, -5) · foundation (0, -2, -5) · rune (1, -2, -4) · cooling (0, 2, -9) · link (1, -2, -6) · **Motion sources** brass (0, 17, -5)
- **Anti-Air Battery** · Smart Observer drive (0, 4, -5) · lens (0, 5, -5) · foundation (0, -2, 0) · cooling (2, 0, -2) · link (-2, 0, -2) · barrel (-1, 0, 0) · magazine (1, 0, 0) · **Motion sources** iron (-2, 5, 0) · iron2 (2, 5, 0) · dark (-2, 4, 0) · glow (0, 5, -5)
- **Arcane Shield Generator** · arcane core drive (0, 16, -3) · lens (0, 13, -3) · capacitor (0, 7, -3) · foundation (0, -2, -3) · rune (0, -2, -1) · link (1, -2, -2) · **Motion sources** glow (-8, 8, -3)
- **Strategic Defense Array** · lodestone drive (0, 21, -4) · lens (1, 14, -4) · capacitor (0, 7, -4) · foundation (0, -2, -4) · rune (0, -2, -5) · cooling (0, -2, -2) · link (1, -2, -3) · **Motion sources** iron (-8, 19, -10) · iron2 (6, 19, -12) · dark (-2, 12, -6) · glow (-2, 13, -6)

## Authoring and Verification

Use `tools/multiblocks/fortifications.py` to regenerate the ordinary patterns under
`exile/multiblocks/fortifications/`, the Ledger text and this guide. Run with
`--check` to verify all three. The server reads the patterns directly on startup
and datapack reload. The `properties.fortification` section selects the action,
range, interval in ticks, motion, optional fuel and socket effects. A powered
drawing may add a batch item worth 2 to 64 pulses in BATCHES. New drawings
can reuse these behaviors. New actions and animation types require Java.

The surfaces map names source cells using (X, Y, Z) offsets from the controller.
The controller is C, the magazine M and the drive !. Each socket has a normal
block and a replacement. Add equivalent upgrade IDs or tags to the optional
`also` array and to the corresponding palette. The neutral block stays first.
Keep the launcher compatible with the action. For the
offline probe, compile `tools/multiblocks/FortProbe.java` on the Core game-test
classpath and pass all 13 definition paths to
`com.cybersicilian.exile_core.defense.FortProbe`. The world test is
`FortGameTest.rotatedNest`. In the pack, check all four turns, raid muster,
stand-down and resupply, a damaged magazine, the assembled CBC mount, a partial
chunk unload and a remote viewer after reconnect.
