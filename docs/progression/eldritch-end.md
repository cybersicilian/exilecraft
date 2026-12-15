# The eldritch end: rifts from the End to the Hollow Star

Ian, 2026-12-05: "i in particular want the end to have a much more dramatic aesthetic that is almost eldritch in
nature - alien, bizarre, rifts erupting everywhere, etc." By card, the same day: **both, escalating**. The look starts
strange in the End (Act 8), leaks into the world in Act 9 and is everywhere in Act 10. The calls are in
[design-calls-acts-5-10.md](design-calls-acts-5-10.md) § "The eldritch end". This page is the direction. It is also an
input to the Act 10 redraft (#2286), which is still frozen: nothing below names a Reach, its theme or its exotic.

## The look in one line

The world is being drawn out of shape by something outside it. That something is the Hollow Star, which draws back
(music.md: "the Draw"), and what fell through with the stars. It is not dark fantasy: no skulls, gore or gothic
ruins. It is alien. Shapes are wrong, colours sit outside the pack's palette, matter floats, sound detunes, and the
sky comes apart.

### What makes it eldritch

| Sense | Rule | Never |
| --- | --- | --- |
| Shape | Wrong geometry: inverted overhangs, terrain hanging upside down, a shape that repeats too many times, a window that shows a place that isn't behind it (Exile Portals) | Plain floating islands (Nullscape already has those) |
| Colour | One outside palette: bruised violet, bone white, oil-slick iridescence and a cold cyan that glows. Drawn by vanilla rules (memory: block art in vanilla style), never a recolour of End stone | Black and red "evil" |
| Motion | Matter drifts up near an open rift, slowly, and falls when it closes | Constant particle snow |
| Sound | The Draw (a reversed bell) at every rift. Near one, the world's music detunes | Jump-scare stingers |
| Light | A second light in the sky that moves. Veil if it needs a library | Vanilla particles as stand-ins (#2061 holds here too) |

## The rift

One mechanism carries the escalation: **a rift is a tear in space that opens, spills, and is sealed or entered.**

- **Opens.** A vertical slit hangs in the air with a ragged, glowing edge. Through it you see the place it leads to:
  it is an Exile Portals see-through window (#1572), so the Reach behind it is real and visible.
- **Spills.** While it is open, its matter spreads around it on block ticks. This is the Dissonance's spread code
  (Exile Frontier), the code the Starwake already uses. Things come through it, the Draw sounds and nearby blocks
  drift up.
- **Sealed.** A rift closes when it is answered. The verb is the act's, not one generic button. A closed rift leaves
  a **scar**: a patch of its matter that no longer spreads, so the map remembers where the world broke.
- **Entered (Act 10 only).** A raw rift is too unstable to step through. The **rift stabilizer**, a multiblock built
  round it (larger at the upper tiers, GTNH as the model, ages.md), holds it open, and then it is a Reach's door.

The ward is the one Act 9 already has: the **Magnum ward torch** (keeps natural spawns off a whole base,
`DESIGN-CALLS.md` § Magnum Torch) also keeps rifts from opening inside its radius. No new ward block.

## By act

| Act | Where | How strange | What erupts | Built on |
| --- | --- | --- | --- | --- |
| 8 | The End; the Starfall craters in the overworld | The End stops being bland: the outer islands get the outside palette, wrong shapes and the first small rifts, which open only in the End. In the overworld the **Starwake turns alien**: what spreads from the craters is the first matter from outside, and it still beats the Dissonance. The Eclipse is its sky | Small rifts on the outer islands after the Dragon falls; the Starwake from the craters | Nullscape, YUNG's Better End Island (Dragon rework base, #2295), the Starwake (#2288), the Eclipse (#2287) |
| 9 | The overworld at night, the Moon | Rifts open in the overworld for the first time: rare, small, at night, far from wards. The Draw is heard more often | Brief night rifts that spill and close on their own; scars stay | The rift; the ward torch (Act 9) |
| 10 | Everywhere | Rifts erupt across the overworld, inside towns and bases too, unless a ward holds them off. **The sky breaks**: cracks across it, wrong stars, a second light that moves. **Gravity and shape go wrong** near open rifts. **Sound goes wrong**: the music detunes and the Draw sounds at every rift. **Scars stay** | Large rifts, often, each leading to a Reach; the stabilizer makes one a door. The Cannon's shot opens the last rift, to the Hollow Star | The rift, the stabilizer, the Stellar Cannon, the Hollow Star (#2296) |

Act 10 rifts run on the world's clock while nobody plays (memory: time runs unattended): a server catches up on the
rifts it missed when chunks load, with a cap so nobody comes home to a ruined base. The cap is a balance figure, not a
design question. Built (`reach/RiftCatchUp`, DESIGN-CALLS § The rift's life, 5): a returning player is owed one rift
per 30 minutes away, at most 3, timed on the wall clock between logging out and in.

## The End restyled: what is built (#2380)

Written 2026-12-13, not compiled, not seen in a client. Exile Frontier `eldritch/`.

- **The block set** (`OutsideStone`, textures `block/eldritch/`, ledger rows in `bosses.csv`, Act 8), each with one job:
  bone stone (the islands' skin; cuts 4 to 4 into bone bricks, and those into repeat tile), bruised stone (the flesh
  under the skin and every underside), slick stone (as slippery as packed ice), cyan vein (the one light, level 9),
  hanging root (grows downward from what it hangs under, six long at most), eye stone (lights and gives a redstone
  signal while a player within 16 looks straight at it).
- **The restyle** (`OutsideEndFeature`, placed once a chunk at the last generation step in `#exile_frontier:outer_end`
  by a NeoForge biome modifier). It reads the terrain Nullscape made and changes End stone only: the block under open
  air becomes skin (bone, with slick pools, bare bruises and thin cyan veins from slow noise), the three blocks under
  it bruised stone, undersides bruised stone with roots trailing. The End stone core stays, and so does any column
  with something standing on it, since chorus only grows on End stone.
- **The wrong shapes.** Hanging terrain: one chunk in three hangs a bell from the island's underside, a spire that
  narrows and then flares at its tip, veined with cyan. The repeat: one chunk in ten stands a bone-brick post with a
  plate of repeat tile every third block, 7 to 12 times, an eye stone on top. One chunk in six has a lone eye in its
  skin.
- **Left alone:** the central island (`minecraft:the_end`), which the Dragon rework (#2295) owns. The first small
  rifts after the Dragon falls were already built (`reach/RiftEruptions`, #2377).
- **To check in a client:** a new End's outer islands show the palette and shapes; chorus still stands; End cities
  are untouched (they are purpur, not End stone).

## What it touches

- **#2286 (the Reach redraft).** Reaches are entered through stabilized rifts, not built gates. Each Reach's look sits
  inside this palette and these rules; its theme, verb and exotic are still the redraft's to settle.
- **#2288 (the Starwake).** Alien, not starlit. Its spread code, its win over the Dissonance and the Harmonizer's steer
  are unchanged.
- **The Hollow Star (docs/bosses/20-hollow-star.md).** It already fights from beyond a rift over the Cannon. It is the
  source of the Draw, so its arena is the far end of this palette.
- **Music ([../music.md](../music.md)).** The Draw already grows more frequent act by act. Act 10 adds detuning near
  rifts. That is a playback effect, not new tracks.
- **Ages ([ages.md](ages.md)).** The stabilizer is an Act 10 multiblock, so it lands with the age's process once the
  redraft settles it.

## Issues

| Piece | Issue |
| --- | --- |
| The rift: open, spill, seal, scar, ward torch keeps them out, escalation by act | #2377 |
| The rift stabilizer (Act 10 multiblock; waits on #2286) | #2378 |
| Act 10's broken world: the sky breaks, gravity and shape go wrong, music detunes | #2379 |
| The End restyled at Act 8: the outside palette and shapes on the outer islands | #2380 |
| The Starwake turns alien | #2288 (updated) |
