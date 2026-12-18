# The Fathom: under the sea

Ian, 2026-12-18: "I'd like the ocean to have a bit more of a presence, and perhaps we can consider an oceanic dimension
so we can have an arbitrarily deep ocean".

Status: **proposal, nothing built** (#3602). The overworld half of the ask is built: `docs/oceans.md`, Wave 3. The
name, the depth and the other calls at the bottom are Ian's; everything else here is a default.

## The idea in one line

The Welkin turned over. The Welkin carries mountains of a certain size up through a cloud layer into a second
dimension at the same x, y and z. The Fathom carries seas of a certain depth down through dark water into a second
dimension at the same x, y and z. You don't take a portal: you sink, and the trench wall beside you carries on.

| Layer | Dimension | Heights | How you cross |
|---|---|---|---|
| Cloud layer | the Welkin | 272 to 1,295 | Rise to 293; fall below 284 |
| Crust | overworld | -64 to 320 | |
| Deep sea | **the Fathom** (`exile_wilderness:fathom`) | -1,088 to -17 | Sink below -44 in sea water; rise above -35 |

## How deep "arbitrarily" can be

Minecraft allows no block under y -2,032, so one dimension gives at most **1,984 blocks** of water under the
overworld's floor. The default here is **1,024** (floor at -1,088), the same height the Welkin took, which is already
ten times the deepest sea the overworld can hold. The full 1,984 costs nothing more to build, only more to fill with
things worth the swim. Past that, a second sea dimension could hang under the first the same way; nothing in the
design stops it, and nothing needs it yet.

## How the sea gets there

The overworld's sea floor is now sunk by a curve (`world/sea/Sounding`, data in `sea/deeps.json`): ground shallower
than 23 blocks under the waves is the **shelf** and keeps its shape; past the shelf break the floor drops, up to 62
blocks more, and eases onto y -40 because the overworld has no room below. The Fathom removes that stop:

    sunk = h - drop × clamp((from - h) / span, 0, 1) ^ power      (no floor)

with a second, far larger drop that only the deepest natural basins reach, exactly as the Welkin's uplift only lifts
ground over 240. So the three depths of sea are:

- **Shelf** (0 to 23 deep): overworld only, as today. Most of the sea by area. Coasts, kelp, reefs, wrecks.
- **Slope and basin** (23 to about 100 deep): overworld only. Built today.
- **The deep** (past 100): where the natural floor lay under about y 20 the floor runs through the overworld's bottom
  into the Fathom: basins to about -300, trenches to the bottom.

Most of the map never opens into the Fathom, as most of it never reaches the Welkin. Under land, shelf and basin the
Fathom is solid rock that is never generated in detail (the Welkin skips open sky the same way), so the dimension
costs chunks only round real deeps.

## The seam

The cloud hides the Welkin's seam. **The dark hides this one.** Water already loses its light by `DepthRules` (built
today): from 16 blocks down the water's colour fails, and by 72 it is near black and you see 26 blocks. The seam sits
at about 100 deep, well inside the midnight water.

- **Shared band.** Both worlds hold the same terrain and water from y -64 to -17, as the Welkin's band is 272 to 320.
  The crossing is in the middle: sink below **-44** in the overworld and you are in the Fathom at the same x, y, z,
  with your speed, heading, air and riders; rise above **-35** in the Fathom and you are back. Nine blocks of
  hysteresis, as above the clouds.
- **Only the sea crosses.** The rule is the height *in a column whose floor was sunk past the band*, so a miner at
  y -50 under a mountain crosses nothing. The overworld's bedrock floor and its lava (which the generator pours under
  y -54) are left out of those columns only.
- **Building** in the band stands on both sides (`SkyBand`, made general: today it names the Welkin's heights).
- **Vehicles** cross with their riders, as ships cross the cloud deck (`ShipCrossing`).
- **What you see.** The fog always ends short of where each world stops, so neither edge is ever in sight; the far
  side's chunks are made ready as you near the band.

## What is down there

Lean pieces on systems the pack already has. Each zone is a biome by depth, so its water colour, sound bed, spawns
and catch table come from the biome as everywhere else.

| Zone | Depth | What it is | Its verb |
|---|---|---|---|
| **Twilight** | 23 to 100 (overworld) | The slope: the last light, the Deep's breath squeeze begins (as today) | Dive on a tank |
| **Midnight water** | 100 to 400 | No light but what lives: lantern fish, marine snow, the giant squid's hunting ground. Whale falls on the slopes | Bring your own light; follow what glows |
| **Abyssal plain** | 400 to 800 | Wide, flat, quiet. Manganese nodule fields, brine pools, the Sunk Bell's bigger kin as rest stops | Work the floor from a sealed hull |
| **Hadal trench** | 800 to the bottom | Narrow, walled, hot at the bottom: vent chimneys and their sulphide ores, the oldest wrecks | Reach the bottom at all |

- **Pressure is the gate, and it is soft.** The Deep's rule (`AreaExposure`: breath squeezed and pressure sickness from
  24 blocks down, a band every 10) carries on with wider bands, so a helmet and tank reach the midnight water, a
  diving bell chain reaches a little further, and the plain and the trench want a **sealed hull**. That gives
  submarines their job (csea-5 was parked for want of one): the Alex's Caves submarine first, Create: Deep Seas' hulls
  if they pass their boot (#3450). No flag anywhere: only what your air and hull can stand.
- **Life comes from what the pack has.** Alex's Caves' Abyssal Chasm is a deep sea in a cave; its creatures (lantern
  fish, tripod fish, sea pigs, gossamer worms, the Deep Ones) and its boss, the Hullbreaker, move to the Fathom, where
  they belong. Alex's Mobs' giant squid and deep fish, and Aquamirae's anglers, join them. New creatures only where a
  zone has none.
- **Places.** The Trench whale cache and the Vent Field's smokers move down with their biomes. The landmark kit
  (`SeaLandmarks`, marker floats, the keeper's log) already knows how to stand a thing on a sea floor and mark it from
  above; a float over a trench is the tell that the Fathom is under you.
- **Fishing.** Tide's sounding gauge already reads depth: deep lines catch from the zone's table.
- **A boss of the bottom** is not in this proposal. The Hullbreaker fills the seat until one is wanted.

## The peoples of the deep

Ian, 2026-12-18: "of course the deep sea will need structures, cultures, etc. - I'm thinking very inspired by Shadows
of the Apt book 6" (*The Sea Watch*). Taken from it as a shape, with nothing of its names or story: a whole civilisation
the surface has never heard of; peoples each marked by the sea creature they are kin to; cities that are **grown, not
built**; living beasts doing the work of machines; three ways of life that distrust each other; and a throne whose
quarrel is waiting for an outsider to walk into it.

The pack already has most of the cast. The coast peoples of the creation sheet (Merrow, Krakeni, Pingari) speak
Tidetongue, which is cousin to Deepsong, the Deep Ones' own speech. So the coasts are the deep's lost edge: the folk
who went up. Below are the ones who stayed.

### Three ways to live under the sea

| Way of life | Where | Who, mostly | How they live | What a player gets there |
|---|---|---|---|---|
| **The Holds** | Seamounts and trench walls, midnight water | Krakeni rule, Merrow crew, a new shelled people labour and fight | Cities grown from living shell round pockets of held air: chambers, galleries and tube-ways, lit by lamp polyps. Rank, courts, intrigue | Air, a bed, trade, a court to stand well or badly with. The Deep's real rest stops |
| **The Drift** | Open midnight water, never the floor | Merrow and their beasts | No city. Each family lives in a shell house on the back of one great tamed beast and follows the cold currents. They meet, trade and part | A moving waystation; beast taming; the long way round between holds |
| **The Tread** | The abyssal plain | The shelled people | Caravans of floor-walking beasts on marked roads between holds, vents and nodule fields, with waystations a day apart | Roads to follow in the dark; hired passage; the plain's ores |

Under all three, in the hadal trenches, are the **Deep Ones**: older than the Holds, feared by them, and the reason
no hold is built below the plain. They are the deep's enemy as the Hollowed are the land's.

- **The shelled people** are the one new species: crab and lobster kin, the biggest folk in the pack, armoured by
  birth and slow. Name from the species naming rule (`docs/characters.md`), as the others were.
- **Who lives where follows the body**, as sky cities take only species that fly (`SkyPeoples`): sea towns take only
  species that breathe water.
- **Names, tongues and histories** come from the systems that make them everywhere else: Peoples for persons, the
  conlang seed for speech (a Deepsong town tongue, cousin to Tidetongue, so a Merrow player half understands it), the
  lore ledger for who founded which hold and which holds are dead.

### Grown, not built

Nothing burns down there, so nothing is smelted. This is the deep's one new verb, and it reuses the sea farming of
Wave 2 (`SeaLineBlock`): hang a frame, seed it, come back later.

- **Hold shell**: a living building block that creeps along a frame of rope and stakes a block at a time, as
  tidewater creeps. A wall is planned and waited for, not placed. It holds air.
- **Lamp polyps**: the deep's wet light, grown on shell, fed to stay bright.
- **Beasts for machines**: a pack crab is a cart, a great nautilus is a sealed hull you tame instead of forge. That
  is a second road to the plain and the trench beside the submarine, by the many-roads rule: build a hull or befriend
  one.
- **Shell and chitin gear** come in as Tinkers materials with their own verb, not as a tier.

### Structures

| Place | Zone | What it is |
|---|---|---|
| **Hold** (town, city, capital) | Midnight | A `sea` site on `exile_command:settlement`, as the `sky` site made sky cities: chambers of grown shell joined by tube-ways instead of isles joined by bridges, a beast dock outermost. Six building styles came with the sky cities; the Holds get their own |
| **The Throne Hold** | Midnight, one a world | The capital, grown round the oldest shell. Its succession is in dispute when you arrive |
| **Dead hold** | Midnight and plain | A hold whose air failed: flooded galleries, its polyps dark, something living in it. The deep's dungeon |
| **Drift house** | Midnight, open water | One beast and the house on its back, found at rest; more gather at a meet |
| **Waystation and way-lamps** | Plain | A small air pocket on the caravan road; the lamps are the road. Roads are Via Romana's, laid on the floor |
| **Fighting pit** | Holds | Where the shelled people settle rank. A hold's arena, and a place for a mini boss |
| **Deep One warren** | Hadal | Where nobody from the Holds goes. The Hullbreaker's water |

### The surface and the deep

Neither knows the other is there. The first player to reach a hold is the first land-dweller its people have seen,
and how the Holds take that is the deep's story: one party wants the door shut, one wants the surface's metal and
fire, and the Drift does not care. The Director (`docs/exile-ai.md`) plays the throne's quarrel as it plays any
crisis: nobody essential, plots fairly warned, and the player's side chosen by what they do.

## What it costs

| Piece | Size | Note |
|---|---|---|
| Dimension, generator, the adopted terrain | M | The Welkin's, turned over: `WelkinGenerator`, `SkyWiring.installWelkin` |
| The second drop in `Sounding`, the survey | S | Data and a few lines |
| Crossing | M | `SkyCrossing` made general over two layers instead of copied |
| Shared band | M | `SkyBand` made general the same way |
| Overworld's open floor in sunk columns (no bedrock, water not lava) | M | The risky piece: two generator mixins. Spike this first |
| Fog and readiness at the seam | S | `DepthRules` grows an edge rule like `DeckRules.fog` |
| Zone biomes, sound beds, air | M | `gen_sea_biomes.py`, `soundbeds.py` |
| Pressure bands, hull ratings | M | `AreaExposure` data; ratings on the sealed vehicles |
| Moving the Abyssal Chasm's life and the Hullbreaker | M | Spawn tables and one arena site |
| Holds: the `sea` site, shell chambers and tube-ways, their building styles | L | The sky cities' kit turned to water: `SkyCluster`, `SkyPeoples`, `SettlementStructure` |
| Hold shell and lamp polyps (grown blocks) | M | On `SeaLineBlock` and the tidewater's creep |
| The shelled people (species, look, names) | M | The look kit and creation sheet; art |
| The Drift's beast houses, the Tread's caravans and roads | L | New moving places; the roads are Via Romana's |
| Tamed hulls | M | A second sealed vehicle beside the submarine |
| The throne's quarrel | M | Director data once the Holds stand |

Risks: water-filled chunks are cheap to store and draw (one block all through), but a dimension 1,072 tall is more
light and height-map work per generated chunk than the Welkin's open air, so the first thing built after the spike is
a timing test beside the Welkin's. Worlds made before it keep their old sea floor: only new chunks open.

## Calls for Ian

1. **Build it as the Welkin's mirror** (same x, y, z; sink through dark water; no portal)? Default: yes.
2. **How deep?** 1,024 (default), or the engine's limit, 1,984.
3. **The name.** "The Fathom" is a placeholder that sits beside "the Welkin". Others: the Deeps, the Hadal, the Brine.
4. **Move Alex's Caves' Abyssal Chasm life and the Hullbreaker down into it**, leaving the cave biome out of the
   overworld? Default: yes.
5. **More sea by area too?** The ball is 35% sea by your call of 2026-12-01 (`sea_share`). "More presence" was read
   here as depth and life, not area, and the share was left alone.
6. **The three ways of life** (Holds, Drift, Tread, with the Deep Ones under them) and "grown, not built" as the
   deep's verb? Default: yes, Holds first.
7. **Who they are.** Krakeni, Merrow and one new shelled people, with the coast folk as the deep's lost edge? Or peoples
   that are all new? Default: reuse, plus the one new species.
8. **Playable from the deep?** A character who starts in a hold rather than on land. Default: not in the first wave.
