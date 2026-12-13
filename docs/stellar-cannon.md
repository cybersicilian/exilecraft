# The Stellar Cannon and the Vigil

The Stellar Cannon is the south pole's shaft, the Rising, built as a gun. Its bore runs down the globe's polar axis,
so the barrel passes through every layer and the muzzle stands in the overworld's Boundary Seas. A ring city of the
dead, the **Vigil**, stands round the muzzle. Its people are the acolytes of **Maserrinth, the Great Betrayer**, and
they wait there for the Cannon to fire, which they hold will be the end. The Archon's war plan loads the Cannon with
the four Reach keys (Act 10), and its shot opens the way to the Hollow Star.

Built: the overworld section (the muzzle, the bore's climb and the Vigil) in Exile Wilderness. Written, not compiled:
the working chargers, the shot and the acolytes (Exile Frontier `boss/cannon/`). The lower sections are written and not compiled (2026-12-13).
See § Status.

## Ian's calls

Ian, 2026-12-03: "The ascent ("the butthole of the world") should be the stellar cannon, and thus should be modeled
as such. Around the overworld section of the stellar canon, there should be a ring city of undead and revenants -
these are the acolytes of Maserrinth, the Great Betrayer, and now they just linger awaiting for the final end with the
eruption of the Stellar Cannon"

By card, the same day:

1. **CelesTech's placeable cannon is renamed**, and keeps its job of breaking stars for matter at Act 9. Ian then
   named it the **Portable Stellar Cannon** (his follow-up replaced the card's "Star Breaker").
2. **The acolytes ignore you entirely.** The Vigil is a peaceful necropolis: no fights, no drops to farm.
3. **They go up with the shot.** When the Cannon fires (Act 10) the acolytes rise as ash with the beam, and the city
   stays empty from then on.
4. **Maserrinth rang the stars down.** The Starfall was his doing. This settles the story's call 1 ("the order rang
   the stars down", [#533](https://github.com/cybersicilian/exilecraft/issues/533)): yes, and it was one master's act.

**Reading "the ascent".** The Ascent gate at the Descent's landing is the north's way back up, and it stays as it is.
"The butthole of the world" is the south pole, the Foundry's antipode, so the Cannon is the **Rising**
([#1576](https://github.com/cybersicilian/exilecraft/issues/1576)): its bore is the Rising's shaft, and the climb up
the bore is how you come up into the overworld at the pole.

## The Cannon down the polar axis

Each layer's south mouth ([globe.md](globe.md) § The poles) is a section of one gun, read from the bottom up:

| Layer | Where (x, z) | Section | Built |
| --- | --- | --- | --- |
| Core | (0, 610) | The breech: the chamber the shot is fired from | written 2026-12-13, not compiled |
| Nether | (0, 1,236) | Barrel | written 2026-12-13, not compiled |
| Undergarden | (0, 2,488) | Barrel | written 2026-12-13, not compiled |
| Hive | its rim, due south | Passed by: the bore runs from the Undergarden straight to the muzzle, so the hive stays an Act 7 place reached by burrows | no section |
| Overworld | (0, 9,876) | The muzzle, the crown with its four chargers, and the Vigil | **yes** |

**The lower sections and the Rising** ([#1576](https://github.com/cybersicilian/exilecraft/issues/1576); Wilderness
`world/cannon/RisingPlan`, `world/globe/RisingCrossing`; `RisingPlanTest`). Each stands 16 blocks inside its layer's
rim, due south. The pregen never reaches the rim, so a section is laid the first time a player comes within 48 blocks
of its axis or arrives by the bore: a shaft four blocks in radius from just over the layer's floor to just under its
roof, deepslate tiles with a copper band every 12, a ladder up the south side and soul lanterns up the north.

- **Up:** climb to the top of a section and you come out at the foot of the next; from the Undergarden's, on the
  tompion's dais in the overworld's bore.
- **The hatch opens from below first.** Sneaking on the dais knocks, locked, until someone has come up through it.
  After that it goes down to the Undergarden's landing, sneaking on a section's chiselled floor plate goes down to
  the next, and a cavern town's guide may sell the way (`RisingWay.openedFromAbove`).
- A layer whose mod is out is skipped, up and down.
- Owed: a run in a game, the sections' look (the ladder is a stand-in for the rifling's ledge), an Exile Portals
  window pair in place of the plain crossing (#1572), and the issue's GameTest from the Core to the stack.

The overworld muzzle stands 143 blocks short of the pole, in place of the sea stack (globe.md default b): far enough
in for the whole city (radius 124.5) to stay clear of the pole, where `SeaWrap` carries ships over, and to lie within
a structure's reach of 8 chunks. The Core's crossing through the centre leads up the axis to it, as before.

## The overworld section, as built

One structure, `exile_wilderness:stellar_cannon`, placed once by the landmark placement on bearing 180 (due south of
the Foundry), only on a world that has the Boundary Seas. Its pieces draw from a fixed plan (`world/cannon/`:
`CannonPlan` holds the numbers, `CannonBarrel` and `Vigil` draw, `CannonPalette` names the blocks). It shows on the
world map, `/locate` and charting like any landmark.

| Part | Where (radius from the axis) | What it is |
| --- | --- | --- |
| The bore | 0 to 14.5, from y −58 to the sky | Open to the sky. A pool two deep on the floor, with the **tompion's dais** (polished blackstone, a chiselled ring) in its middle: where the Rising comes up |
| The ledge | 11.5 to 14.5 | The rifling's land, a walk three wide spiralling up the bore wall: one turn per 36 blocks, from the pool to the crown, every step half a block or less. Inner rail, a soul lantern every 30° |
| The barrel | 14.5 to 23.5, up to y 118 | Deepslate tiles (some cracked), rifling bands on the bore face, three verdigris copper bands outside (y 86, 98, 110), the muzzle ring standing proud over the top courses |
| The crown | y 118, walked at 119 | Chiselled copper lip, rails on both edges except over the two landings |
| The chargers | four, at radius 19 on the diagonals | Each a blackstone plinth, a polished pillar, a copper cap with a lodestone cradle, and four unlit copper bulbs at its foot. Where the keys go |
| The footing | 23.5 to 28.5, deck at y 82 | A collar round the barrel's foot, down to the sea floor |
| The outer stair | 23.5 to 27 | Winds once round the barrel's outside, clockwise from the footing's north side to the crown, in half steps with an outer rail |
| The moat | 28.5 to 40 | Open sea, crossed by three bridges (north, east, west) on piers. None south, where the Bell lies |

Both climbs end on a level landing just west of north (bearings 352 to 360), and the chargers stand on the diagonals,
so each climb arrives on clear crown.

## The Vigil

The city of the waiting dead, in tuff and pale calcite under black slate, with bone, candles and soul light:

| Part | Where | What it is |
| --- | --- | --- |
| The Kneeling Ring | 40 to 50, at y 82 | The highest ring, where the acolytes kneel facing the bore. Candles in its outer half; a colonnade of bone columns with candles on them round its inner edge |
| The Bell | on the Kneeling Ring, due south | A great copper bell, cracked, lying on its side on a basalt bed with its mouth to the bore |
| Four terraces | 50 to 116, each 4 lower (78, 74, 70, 66) | Each a promenade on its inner edge with soul lanterns on posts, then curved rows of houses (about 10 blocks of arc each, a door and windows, a bier with candles inside). About three in ten are fallen |
| Eight streets | out from the Kneeling Ring | Each climbs from terrace to terrace in a stair of eight half steps |
| The sea wall | 116 to 122, top at y 76 | Crenellated, with a tower on each street's line, and the gate at the north between two gate towers. A landing stage before the gate, broken rock awash elsewhere |
| Braziers | either side of each bridgehead | Soul fire on soul soil |

No monster spawns in the Vigil's bounds (the structure's spawn overrides are empty), so the only dead there are its own.

## The acolytes (written 2026-12-13, not compiled)

- **Who:** Maserrinth's followers. They settled at the pole to wait for the Cannon's eruption, died waiting, and wait
  still. Undead (the acolytes) and revenants (those who keep the chargers).
- **They ignore you.** Passive whatever you do: no aggro, no drops worth farming. They linger in the streets and
  houses, and kneel on the Kneeling Ring facing the bore at dusk.
- **Revenants keep the chargers.** A revenant struck down rises again where it fell. They still ignore you.
- **They go up with the shot.** When the Cannon fires (the flag `exile_frontier:cannon_fired`), every acolyte and
  revenant rises as ash with the beam, and none spawn again. The candles go out with them.
- Each gets a Systema name and a scholarly bestiary account, as every mob does.

**As written (#1961, Exile Frontier `boss/cannon/`, not compiled, not seen in a client):**

- `VigilDead` keeps the city's roll with the Cannon's saved data: 24 acolytes (*Necrosus expectans*), one every
  fifteen degrees, by turns on the four terraces' promenades, and a revenant (*Necrosus custos*) beside each of the
  four chargers on the crown. A place is filled only while a player is within 200 blocks of the bore and none within
  24 of the place, so nobody sees one arrive. The Vigil's numbers are copied from `CannonPlan` and must move with it.
- `AcolyteEntity` lingers within 20 blocks of its place, and from a little before sunset until night has fallen (day
  time 11500 to 14000) walks to the Kneeling Ring's inner half, on the line from its place to the bore, and kneels
  facing it. One that cannot find the way is moved there while nobody is near.
- `RevenantEntity` stands at its charger and tends it. Struck down, it rises 100 ticks later where it fell (at its
  post, if it fell more than 8 blocks away, as down the bore).
- Neither has a target, answers a blow, drops anything or gives experience (empty loot tables).
- **The shot:** on `StellarCannonFiredEvent` every one of them within 160 blocks of the muzzle goes up as ash and
  the lit candles of the Kneeling Ring and the terraces go out. Any not loaded then go up when they next wake, and
  the roll fills no more places once `cannon_fired` is set.
- **Look:** the shared look kit (`client/VigilClient`): an acolyte in a cleric's clothes, a revenant in a guard's,
  with the dead's skin and eyes, and a kneeling body. They have no art of their own yet.
- `VigilGameTest`: a struck acolyte turns on no one, a struck revenant rises, the shot leaves none and none rises
  after it. Still to see in a client: the kneeling at dusk, the walk up the streets, the candles going out.

## Maserrinth, the Great Betrayer

Settled: he rang the stars down, and the Starfall was his doing.

Applied by default (Ian may override): he was a master of the order's bells. The order named him the Great Betrayer.
His followers held that the Cannon's eruption is the final end and went to the pole to meet it. Where he is now stays
open.

The world shows this, and no text in it explains it: the cracked Bell lying before the bore, the dead kneeling to the
gun, the city emptied by the shot. Lore books, if any, are the acolytes' own writings and say only what they believed
(follow-up issue).

## The Portable Stellar Cannon

CelesTech's placeable cannon, which breaks stars for star matter at Act 9, is now the **Portable Stellar Cannon**. Its
English names, GUI and HUD strings, JEI, config, messages and wiki page are overridden in Exile Core's `power_words`
resource pack (`assets/celestech/lang/en_us.json`, `wiki/en_us/canon.json`); its id stays `celestech:stellar_cannon`.
It does not take the keys; the Stellar Cannon at the pole does.

**One way to charge each cannon (#2490 M14).** The Stellar Cannon is charged only by its four chargers: star matter
wakes them and the Reach keys load them (#1962). The older designs are cut: the laser beam charge (#1247) and the
Discharge Tower's pulse (#463). The Portable cannon runs on CelesTech's own power. It stays in
`#oritech:laser_powered` only so that a laser arm aimed at it retargets rather than mining it; no beam sink
charges it.

## In the acts

- **Act 9** ends with reaching the Cannon and waking its four chargers. The Act 10 tab's node *The Stellar Cannon*
  (`hollow_star/stellar_cannon`) is earned on entering the structure (`minecraft:location`). Star matter (any of
  CelesTech's `materia_estelar_*`, tag `exile_frontier:star_matter`) used on a charger's lodestone cradle wakes it, and
  a light rises on each of its four grates.
- **Act 10** builds the **Cannon's frame** from the three war engines' cores (`exile_frontier:cannon_frame`, node
  `hollow_star/cannon_frame`) and seats it on the crown; the Starlit Lens is set in it. The four Reach keys
  (`exile_frontier:key_of_motion`, `_heat`, `_current`, `_light`) go into the woken chargers, one each (node
  `hollow_star/cannon_charged`). Used with an empty hand, the frame fires (node `hollow_star/cannon_fired`): the world
  flag `cannon_fired`, the hint trigger `exile_frontier:cannon_fired`, and `StellarCannonFiredEvent`, on which the
  rift over the muzzle (the Hollow Star's call, [bosses/20-hollow-star.md](bosses/20-hollow-star.md), #3200), the
  Vigil's ash (#1961) and the S4 scene ([score-and-scenes.md](score-and-scenes.md), #3251) hang. The keys stay in;
  it can fire again after a day. Code: `exile_frontier` `boss/cannon/` (not compiled yet).

**Getting there:** sail due south from the Foundry to the Boundary Seas and look for the gate in the sea wall, or
come up the Rising from below and climb the ledge out of the bore.

## Status

Built (2026-12-03): the overworld section and the Vigil (`world/cannon/`), the landmark's fixed `bearing`
(`LandmarkPlacement`), the Act 10 node, the Portable rename. `CannonPlanTest` (JUnit) holds the placement against
the Boundary Seas, the 8-chunk reach and the placement JSON; that both climbs step half a block or less; that the
chargers clear the crown's rails; and that the terraces step down to the sea. Not yet seen in a client.

Open:

- The lower sections, the crossings and the hatch ([#1576](https://github.com/cybersicilian/exilecraft/issues/1576)): written 2026-12-13, not compiled; a run in a game and the look are owed.
- After the Archon a charger takes the Starseed and the Recurrence begins on the Kneeling Ring (#1114, written
  2026-12-13 in `boss/Recurrence.loadStarseed`, not compiled; rule in `design-calls-singularities.md` call 9).
- The acolytes and revenants, and their going up with the shot, are written (#1961, `boss/cannon/VigilDead`, not
  compiled). Left: a compile, `VigilGameTest`, a look at dusk in a client, and art of their own.
- The chargers, the frame and the shot are written (#1962, `boss/cannon/`, not compiled; #533's Reach-gate rule is
  dropped, DESIGN-CALLS.md). Left: a compile and `CannonGameTest`, and the rift the shot opens (#3200).
- A look at the Cannon and the Vigil in a client: [#1963](https://github.com/cybersicilian/exilecraft/issues/1963).
- Done, not compiled (#1964): three of the acolytes' writings (`exile_core/exile/books/vigil_the_count`,
  `vigil_what_we_hold`, `vigil_the_empty_bier`) lie on lecterns on the biers of about one roofed house in eight
  (`Vigil.house`). They state what the acolytes held and waited for. Where Maserrinth is now is left open on
  purpose: the acolytes themselves disagree (down the bore at the breech, out over the ice, never left the bells),
  and no book settles it. Ian can settle it later; the books won't need rewriting unless he does.
