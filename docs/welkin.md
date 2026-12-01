# The Welkin: above the clouds

Ian, 2026-12-01: "I would like mountains of a certain size to peak through a cloud layer, so we can have them go much,
much taller than the world would typically allow - able to fly up there, and to get to the aether; you have to build
your portal up there", then "(so the "cloud layer" would be a separate dimension below the aether)".

Status: **built, not yet seen in a client** (epic #1610; open work in § Open work). Ian's words are the calls; everything else is a
default (README rule 10) recorded in `docs/progression/DESIGN-CALLS.md` ("The Welkin").

## The sky's layers

The layered globe (`docs/globe.md`) stacks dimensions under the overworld. The Welkin starts the stack above it.

| Layer | Dimension | Heights | How you cross |
|---|---|---|---|
| Aether | `aether:the_aether` | Aether's own | Up: an Aether portal, lit only in the Welkin. Down: the portal, or fall out of the Aether |
| Cloud layer | **the Welkin** (`exile_wilderness:welkin`) | 272 to 1,295 | Down: fall below 272 |
| Crust | overworld | -64 to 320 | Up: rise to 280 by any means |

The Welkin has the same x, z and y as the overworld (1:1, no offset), so F3 shows true altitude all the way up. The
world's build limit is still 320. Above it, the Welkin carries the mountains on for another thousand blocks.

## The cloud deck

The two dimensions meet inside a bank of cloud that hides the seam from both sides.

- **From below** (overworld): cloud banks stand from **256** up past the top of the world, over every chunk that
  reaches 256 and two chunks round it, so a great mountain runs up into cloud and vanishes. Elsewhere the sky stays
  open: there is no global ceiling, and the sun still shines on the lowlands. Climbing or flying into the deck, the fog
  closes in from 240 and is a whiteout by 264.
- **The crossing**: anything that rises to **280** in the overworld is moved to the Welkin at the same x, y, z, with its
  speed, heading, fall distance and riders. Anything that falls below **272** in the Welkin is moved back the same way.
  The 8 blocks between are the hysteresis, so nothing flickers between the two.
- **From above** (Welkin): the deck's top is a sea of cloud at **296**. Below it is fog again, so nobody sees the
  Welkin's floor.

**Why the walk is seamless.** The Welkin's terrain is the overworld's own: when the overworld loads, Exile Wilderness
wires its noise once, and the Welkin adopts the same router and climate sampler. A slope at y 275 is the same slope
in both dimensions, so you walk up through the cloud and keep walking. Above the overworld's top (320) the same
function simply carries on.

**Built things don't carry across.** A tower built in the overworld stops at the seam. A player who crosses while
standing or jumping off something finds its top 3x3 rebuilt in packed snow on the other side (only where that side is
air), so a tower or stair can go on from there. Snow is the deck's own block, so the pad duplicates nothing of value.

## Mountains of a certain size

Tectonic shapes the overworld from a 2D *offset*: the ground lies near y = 128 × (1 + offset). The wiring wraps that
offset in `exile_wilderness:uplift`, which leaves every column below a natural height alone and lifts those above it:

    lift = rise × clamp((h - from) / span, 0, 1) ^ power,   h = 128 × (1 + offset)

Defaults (`data/exile_wilderness/sky/welkin.json`): from 240, span 128, rise 780, power 1.6. So a mountain that would
have stood at 256 reaches about 283 (into the deck but not out of it), 270 becomes about 345, 300 about 530, and the
tallest Tectonic ground (about 368) about 1,150. Valleys and lowland are unchanged, and so is the local craggy detail,
since only the offset is lifted, not the jaggedness. The lift is steepest at the top, so the great peaks are steep and
spired, which is what a mountain over the clouds looks like.

Tectonic fades its terrain out from 290 to 310 so mountains never hit the build limit. The wiring turns that fade
off (`tectonic:__constants/slope_upper` reads 1), because the deck already hides the overworld's top; in the overworld
a great mountain simply runs to 320 inside the cloud.

**Tuning.** `/exile_wilderness welkin survey [radius]` samples the overworld on a grid and reports how much land
pierces the deck, the highest summits and where they are; `/exile_wilderness welkin peak` points at the nearest summit
above the clouds. Change the numbers in the data file, not the code.

## The Welkin itself

- **One biome, "Above the Clouds"** (`exile_wilderness:welkin`): cold, never rains, deep blue sky. Surfaces are
  packed snow, with bare stone where it is steep; vanilla's freeze step lays snow and ice. The snow line is the cloud
  line.
- **No structures, no ores of its own, no spawns yet.** What lives up there is a later, lean pass (#1608).
- **Border.** 1:1 with the overworld, as the Aether: a disc of 10,019, the sphere map's south pole
  (`rings/dimensions.json`). The Boundary Seas' wrap is the overworld's alone.
- **Cost.** The Welkin's generator (`exile_wilderness:welkin`, a noise generator) skips every chunk whose lifted
  ground stays under its floor: most of the Welkin is empty cloud sea and costs nothing to generate. Only chunks
  round a piercing mountain run the noise.

## The Aether's portal

The Aether's own code lights a portal only in its *return dimension* or in the Aether itself. The pack sets the return
dimension to the Welkin (`pack/config/aether-server.toml`, `[Modpack] portal_return_dimension_ID`), so:

- An Aether portal lights only above the clouds. Build it on a summit, on a tower, on an airship's deck, anywhere in
  the Welkin.
- The Aether's portal takes you between the Aether and the Welkin. The Gale Orrery's dimension lock still holds.
- Falling out of the bottom of the Aether drops you into the Welkin's sky, then through the cloud sea into the
  overworld. Wear a glider.

## Getting up there

Many roads, no keys (README rule 13): the only test is altitude.

- **Climb** a piercing mountain. ParCool helps; the last stretch is steep.
- **Fly**: a jetpack, an elytra, a paraglider on a strong updraft. Crossing keeps your speed.
- **Build** a tower to 280 and go on from the packed-snow pad.

## Gotchas

- Players who cross change dimension, so the client shows the terrain screen for a moment (#1609, with Exile
  Portals' #1572).
- Airships (Sable sub-levels) do not cross yet: a ship rising into the deck stays in the overworld while its
  passengers cross alone. Contraptions likewise; entity types tagged `exile_wilderness:below_the_clouds` never cross
  (#1607).
- The lift changes overworld terrain above 240 in **new chunks only**. An existing world shows a seam where old high
  ground meets newly generated chunks; start a new world.
- Blocks placed in the 8-block hysteresis band are not mirrored; only the crossing pad carries anything over.

## Open work

- #1606: look at the deck, the crossing and the Aether portal in a client (Sodium and Iris), run the survey, tune.
- #1609: cross without the loading screen (with #1572).
- #1607: airships and contraptions across the deck.
- #1608: what lives above the clouds (lean): named peaks, a creature or two, thin air.

## Where the code is

Exile Wilderness: `world/sky/` (the Welkin's key and heights, `Lift` and `Uplift`, `SkyWiring` for the noise,
`WelkinGenerator`, `SkyCrossing`, `WelkinCommands`, `WelkinGameTest`), `world/noise/NoiseRewiring` (wrapping
registered density functions while a level's noise is built, shared with the Boundary Seas' `SeaWiring`),
`client/sky/` (`CloudDeck`, `DeckMesh`, `DeckFootprint`, `WelkinEffects`). Data: `data/exile_wilderness/` `dimension`,
`dimension_type`, `worldgen/noise_settings` and `worldgen/biome` `welkin.json`, `sky/welkin.json`,
`tags/entity_type/below_the_clouds.json`. Unit test: `LiftTest`.
