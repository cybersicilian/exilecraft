# The Fathom: under the sea

Ian, 2026-12-18: "I'd like the ocean to have a bit more of a presence, and perhaps we can consider an oceanic dimension
so we can have an arbitrarily deep ocean".

Status: **on, and filling** (#3602, #3617). The dimension, its basins and trenches and the crossing were proven on a
server boot (water to y -970 in a real basin, both worlds agreeing at the seam), so `"fathom": true`. The floor now
has zones, life, six places, their chests and their books (§ What is in it now); nobody has swum it in a client yet.
Ian saw the plan with its recommendations on 2026-12-18 ("I like that - that's a good start"), so the defaults below
are taken; the name is still a placeholder. The overworld half is `docs/oceans.md`, Wave 3. § Built so far says what
stands and what changed from the plan.

## The idea in one line

The Welkin turned over. The Welkin carries mountains of a certain size up through a cloud layer into a second
dimension at the same x, y and z. The Fathom carries seas of a certain depth down through dark water into a second
dimension at the same x, y and z. You don't take a portal: you sink, and the trench wall beside you carries on.

| Layer | Dimension | Heights | How you cross |
|---|---|---|---|
| Cloud layer | the Welkin | 272 to 1,295 | Rise to 293; fall below 284 |
| Crust | overworld | -64 to 320 | |
| Deep sea | **the Fathom** (`exile_wilderness:fathom`) | -1,088 to 16 | Sink below -20 in the sea over the abyss; rise to -11 |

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

- **Shared band.** Both worlds hold the same terrain and water in a band, as the Welkin's band is 272 to 320.
  The crossing is inside it: sink below one height in the overworld and you are in the Fathom at the same x, y, z,
  with your speed, heading, air and riders; rise above another in the Fathom and you are back (the heights as
  built are in § Built so far). Nine blocks of
  hysteresis, as above the clouds.
- **Only the sea crosses.** The rule is the height *in a column whose floor was sunk past the band*, so a miner at
  y -50 under a mountain crosses nothing. The overworld's bedrock floor and its lava (which the generator pours under
  y -54) are left out of those columns only.
- **Building** in the band stands on both sides (`SkyBand`, made general: today it names the Welkin's heights).
- **Vehicles** cross with their riders, as ships cross the cloud deck (`ShipCrossing`).
- **What you see.** The fog always ends short of where each world stops, so neither edge is ever in sight; the far
  side's chunks are made ready as you near the band.

## Built so far (2026-12-18)

All in Exile Wilderness, `world/sea`. Numbers in `data/exile_wilderness/sea/deeps.json` (`fathom`, `abyss`).

- **Where the sea opens** (`Abyss`, `Opened`, `SeaDeeps`). The pack's deep ocean floor is nearly flat (Tectonic puts
  it near y 6), so depth alone can't pick basins out of it. A broad noise does: about half the deep sea is **basin**,
  the rest keeps the overworld's floor at about 100 deep, where its wrecks and monuments stand. In a basin the Fathom's
  floor falls to an abyssal plain near y -300, rolling by 130, and a ridged noise cuts trenches to about y -1,030.
  `/exile_wilderness sea soundings` reports the share that opens and the deepest floor.
- **The dimension** (`Fathom`, `FathomGenerator`, `FathomWiring`; `dimension/fathom.json`). y -1,088 to 16, no sky
  light, sea all the way down. From y -32 up its terrain is the overworld's own final density, so the worlds agree
  block for block where you cross; from -48 down it is the Fathom's own floor; between, they blend. Chunks with no
  basin within 24 blocks are filled with plain rock and read no noise.
- **The crossing** (`SeaCrossing`). In the overworld's sea, over a basin, sinking below **-20** puts you in the Fathom
  at the same x, y, z with your speed, heading, air and riders; rising to **-11** in the Fathom puts you back. Leaving
  a basin sideways inside the band also puts you back, since the sea over a closed column is the overworld's. Dry
  caves and closed columns cross nothing. The far side's chunks are made ready as a player nears the seam.
- **The dark** (`DepthRules.fog`, `client/sea/DeepWater`): the Fathom's water darkens by the overworld's rule, and the
  fog ends short of the overworld's last blocks and of the Fathom's top, night vision included.

**Changed from the plan above, and why.** The seam was drawn at about 100 deep, through the overworld's floor, which
needed the generator patched in two places (its bedrock, and the lava it pours under y -54). It sits at 83 deep
instead, still in midnight water, where neither patch is needed: over a basin the overworld's floor simply falls away
to y -62, out of sight, and you cross 36 blocks above it. The shared band is therefore -48 to 16, not -64 to -17.

**Not built yet:** the shared band's building mirror (`SkyBand`), vehicles crossing with a ship, pressure bands and hull ratings (the Deep's rule runs on unchanged, which is far too harsh at depth), and the
living Holds: towns, the Drift, the Tread's caravans, the shelled people (#3617). Sea-floor landmarks of the overworld
don't yet refuse a basin (#3610).

**Measured on the boot (2026-12-18):** 64% of the sampled map is sea, 78% of that past the shelf, mean depth 82 (it
was 44). About one part in five of the sea opens onto the abyss (4% to 19% by region), fewer than the half of the
deep sea first aimed at; the basin noise's threshold is the number to turn if that reads thin in play.

## What is in it now (2026-12-18)

Ian, 2026-12-18: "Structures, flora, fauna, mobs, loot, lore". A first wave of each, on kits the pack already had.
Data comes from `mods/exile-wilderness/tools/gen_fathom.py` (`--check` in CI style); the places are
`world/landmark/FathomLandmarks`, their books `FathomPages`.

**Zones** (`Zones`, `FathomBiomes`; biome source `exile_wilderness:fathom_zones`). A column's biome is read from its
sea floor: **Midnight Water** over everything and between basins, **Abyssal Plain** within 64 blocks of a basin's
floor, **Hadal Trench** where the floor is cut below y -470. Each has its own water colour; marine snow falls on the
plain, and the trench has the odd living spark.

| | Abyssal Plain | Hadal Trench | Midnight Water |
|---|---|---|---|
| **Floor and flora** | Gravel under pale ooze (clay, mud, shell sand); manganese nodules; cold seeps; glass sponge spires with a lit tip; cold-water reef mounds; wild sea pickles; a rare smoker. Tube worms, mussels, ping pong sponges and all three anemones (Alex's Caves) | Bare basalt and blackstone, magma seeps, smokers in number, rib arches, black spires with crying obsidian and gilded blackstone in their cracks. Tube worms, midnight anemones, black vents | Open water: nothing grows |
| **Fauna** | Lanternfish schools, sea pigs, tripod fish, gossamer worms, blobfish, glow squid | Tripod fish, gossamer worms, a few glow squid | Lanternfish, gossamer worms, glow squid, frilled sharks, a rare giant squid |
| **Mobs** | What a dead hold keeps: its mine guardian, a guardian in a side chamber | Deep Ones, their knights and mages, and the **Hullbreaker** in its own water | A Hullbreaker, rarely, far from the trench |

Creatures of Alex's Caves and Alex's Mobs join by biome modifiers that load only with the mod. The pack disables
new Abyssal Chasm placement through Alex's Caves' biome-generation config (#3682), while retaining the biome
registry and existing chunks. Fathom spawn modifiers are present; natural spawning and new-world generation still
need in-game verification (#3681 and #3682).

**Places** (all on the sea floor; `/locate structure exile_wilderness:<id>` in the Fathom).

| Place | Zone | What stands there | Chest | Book |
|---|---|---|---|---|
| **Tread Waystation** | Plain | A shell dome on legs holding a breath of air, entered from below through its pool: a bed, the keeper's stores, and the way-lamps of the caravan road running off either way | Nodules, kelp, sea pickles, prismarine, a lamp or two | *Tally of the lamps*, in Deepsong |
| **Lamp Garden** | Plain | Rows of lamp polyps on their stalks, young ones set between, the tender's basket | Lamps, sea pickles, glow ink | |
| **Dead Hold** | Plain | The deep's dungeon: three chambers of holed shell joined by tube-ways, the air long gone, the polyps dark, something still on guard | The hold's chest (prismarine, nautilus, scute, diamonds, a heart of the sea) and two store rooms | *Count of the Air*, in Deepsong |
| **Deep One Warren** | Trench | A ring of pillars round a sunken pit and its altar, held by Deep Ones; outside the ring, the Holds' marker | What fell from above, kept as owed: iron, gold, a lantern, a compass | *Go No Deeper*, a Tread scout's warning, in Deepsong |
| **Leviathan Fall** | Plain | The spine, ribs and skull of something that sank from the midnight water, muck under it, sea pigs on it | Bone, ink, what it swallowed | |
| **Long-Fallen Barge** | Plain | A settlers' barge from the surface that fell the whole way | Its cargo, and the wreck's own chests | *Ledger of the barge*, in the common tongue |

**Loot** is material, by where it lies: the plain's own goods in the Holds' places, surface metal in the warren and
the barge. No vanilla gear. Signature finds with a use of their own belong to the deep's boss and to the living Holds,
and are not in this wave (#3617).

**Lore.** The Holds' people have never seen the surface, so their books never name it: what falls from above comes
"through the roof of the sea". They write in **Deepsong**, so a player without the tongue sees the script and a Merrow
or Krakeni half reads it (`docs/languages.md`); the barge's ledger is the one book down there a land-dweller can read,
and it gives the bearing home. Each book opens on its place, draws three lines from its pool and closes the same, as
every landmark's does. The places are named in the Holds' own voice (`holdfolk` in `geography/voices.json`:
Nacrecourt, Slackwater, Hushgate), and their people in Exile Core's `holdfolk` culture (Maeru Lampfeeder, Sethel of
Dimstair). The bestiary's Abyssal Chasm entries now list the Fathom's zones as habitat.

**Stand-ins.** Hold shell is calcite and smooth quartz, lamp polyps are froglights, and the Deep Ones' stone falls
back to blackstone without Alex's Caves. Their own blocks, with the growing-on-a-frame verb, are #3617.

### Living shell and lamps (#3674, 2026-12-27)

Hold shell and lamp polyps are implemented in `block/hold`. Salvage shell and polyps at Holds or lamp gardens; craft growth frames from wooden rods, place shell and frames in water, and wet shell grows into adjacent wet frames one cell at a time. A polyp on shell matures underwater; feed it kelp to advance a stage, and harvest a mature one for a new polyp while its parent regrows. Light rises with its age. Dead Holds retain holes and have dark dead polyps; the waystation ceiling lamp is dry. The truth table and generated 16 px resource graph have offline checks; compilation, growth, frame loss, lighting, drops, fluid behavior and visual appearance remain unverified in a game under #3674.

### Shell and polyp implementation notes (#3674, 2026-12-21)

At the time of this earlier investigation, no new blocks or art had been implemented. `SeaLineBlock` is a vertical hanging crop: it requires support above,
increments age in place under tagged salt water, and harvests back to age zero. It does not grow a solid wall along
a planned frame. Its salt-water biome tag currently contains ocean and beach tags, not the Fathom biomes; adding a
Fathom crop requires explicitly supporting those waters without accidentally changing oyster or kelp behavior.
Design a frame and seed path that grows one solid, air-holding shell block at a time, and a polyp grown on shell with
feeding and brightness; preserve the existing sea farms. Define acquisition and drops so the loop is playable.

`FathomLandmarks` uses calcite, smooth quartz and dead coral in shell palettes, pearlescent and verdant froglights for
lamps, sea pickles for young polyps and dead bubble coral for dark ones. Lamps occur both underwater and in the dry
waystation dome, so generated states must be valid in both environments. Replace the relevant stand-ins with suitable
living and dead states without changing the intentionally holed dead hold. Block faces follow
`tools/textures/README.md`; item sprites follow `docs/sprite-style.md`. Add growth and placement coverage, then inspect
both blocks and their generated landmarks in a client. On 2026-12-21 `tools/game-slot/game-slot.sh status` refused
process inspection in this sandbox; no client was launched.

### Sound beds (2026-12-21, #3687)

All three Fathom biomes are named in AmbientSounds’ ocean region by `tools/soundbeds.py` (under
`mods/exile-wilderness`), without assigning ocean world-generation tags. The existing underwater and deep-ocean
regions provide the shared water bed and occasional whale calls when their conditions match. Client listening and
biome transitions remain unverified: the game-slot guard could not inspect processes in this sandbox.

### Pressure implementation investigation (2026-12-21, #3689)

The existing Deep sources match `#exile_core:exposure/the_deep`, which contains deep-ocean biomes and Alex's Caves' Abyssal Chasm, but none of the Fathom's three biomes. Pressure and the depth-meter band therefore drop to zero after crossing into the Fathom. Adding those biomes to the tag unchanged is not a fix: its ten-block bands reach over 100 at the bottom, while `sealed_vehicles` exempts a matching direct vehicle at every depth. Fathom sea level remains 63, and crossing keeps Y: the downward seam at y < -20 is already about 84 blocks deep, so any wider-band curve must preserve the existing dose and breath squeeze across the seam in both directions. Light doubles both through a second source. Air at the head, water breathing and oxygen bonus have distinct effects; preserve them when implementing the new curve. The seam moves the root entity and its riders through `changeDimension`; rated hull protection and rider continuity still need actual vehicle tests.

**Implementation, 2026-12-27:** Fathom exposure now keeps the Deep's ten-block bands through depth 103, then adds a band each 100 blocks. Separate lit and dark sources preserve breath squeeze and doubled darkness. The sounding uses the same curve. `#exile_core:fathom_hulls_800` rates the Alex's Caves submarine through depth 800 inclusive, with warnings approaching and exceeding that rating; an unrated vehicle offers no exemption. Air at the head still shelters, exposure fades away from a source, and a sealed-room bed cures pressure sickness. No progression flag or save data was added.

An Alex’s Caves submarine protects its passengers through depth 800 at damage levels 0 to 3. Level 4 ends protection.
A built Deep Seas hull uses its material and shape. Trim it with ballast, check the goggles for weak panels and
supply the oxygen diffuser. A steel cable reaches 1,000 blocks. A dry compartment shelters everyone whose eyes
are in air. Flooding restores the usual pressure and breath costs. A breathing tank replaces air and does not
remove pressure sickness.

For #3689 compare lit and dark water, a submerged dry room, a flooded room, boarding, dismount and repairs.
Test both sides of the seam, old saves, multiple passengers and depths 799 to 801. Verify the server loads
the diver setting and the pressure model still damages weak hulls. With diver pressure disabled, check that no
copper suit meter or crushing thought appears past 108 blocks. Exile exposure and hull alarms still apply.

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
- **Fishing (#3686, source implemented; runtime unverified).** Craft a Deep Line from Tide’s depth meter and fishing line, rope and iron. Hold it with a baited Tinkers rod in the other hand: use on water to deploy, sneak-use to lower in 64-block soundings, use to reel after a short wait, or sneak-use while looking away to cancel. The reel checks loaded water continuously across the seam, reports depth and exact biome, and rolls Tide’s fish with the angler’s normal gates and credit. The midnight grouper and plain abyss angler need Fishing 10; the hadal tripodfish needs Fishing 30. The line takes wear if the angler leaves it or its water is obstructed. Tide’s ordinary short surface hook remains unchanged. Build, seam, chunk-ticket, catch and client checks are still open.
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
  Source increment (#3685): the Dead Hold main barrel also supplies living hold shell in a separate pool. Shell has an optional Wilderness-dependent Tinkers shield-plating recipe and Shellward trait intended to reduce projectile damage; this is data-checked only, not compiled or observed in game. Chitin and both signature finds remain open.
  Warren follow-up (#3685): barrels guarantee chitin for a Tinkers binding with Trench Hunter against named trench threats. Offline-checked only; compilation, damage behavior, icon and signature finds remain open.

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

### Sea Hold source (#3675, 2026-12-27)

A sea settlement source path now lays calcite shell chambers and covered galleries with beds and a ledger; the capital has four households and an open-water landing. A saved, seed-ordered plain-floor survey nominates one Throne Hold chunk; ordinary Holds keep clear of it. Gilled Merrow households are founded through Commons, which supplies the existing Deepsong and trade systems. The source uses calcite and froglight stand-ins and has not been compiled or visited. The bounded survey can return no site, and existing occupied town columns can refuse founding; an unconditional capital is not yet established. The planned styles, court and succession remain unimplemented. The new Python checks are source and model checks, not Minecraft execution. Compile, test actual terrain selection and chunk order, tour entry and trading, check underwater survival, and reload the same world before closing #3675.

### The surface and the deep

Neither knows the other is there. The first player to reach a hold is the first land-dweller its people have seen,
and how the Holds take that is the deep's story: one party wants the door shut, one wants the surface's metal and
fire, and the Drift does not care. The Director (`docs/exile-ai.md`) plays the throne's quarrel as it plays any
crisis: nobody essential, plots fairly warned, and the player's side chosen by what they do.

## Follow-up work (2026-12-20)

The first wave above is built but has not been seen in a client. The remaining work from #3617 is tracked separately; these links describe work still to do, not finished features.

| Piece | Issue |
|---|---|
| Hold shell and lamp polyp blocks, art and growth | [#3674](https://github.com/cybersicilian/exilecraft/issues/3674) |
| Sea towns, water-breathing residents and one Throne Hold | [#3675](https://github.com/cybersicilian/exilecraft/issues/3675) |
| Shelled people | [#3676](https://github.com/cybersicilian/exilecraft/issues/3676) |
| Drift beast houses | [#3677](https://github.com/cybersicilian/exilecraft/issues/3677) |
| Tread caravans and Via Romana roads | [#3678](https://github.com/cybersicilian/exilecraft/issues/3678) |
| Fighting pit | [#3679](https://github.com/cybersicilian/exilecraft/issues/3679) |
| Deepsong town tongue | [#3680](https://github.com/cybersicilian/exilecraft/issues/3680) |
| Verify Alex's Caves and Alex's Mobs spawns at depth | [#3681](https://github.com/cybersicilian/exilecraft/issues/3681) |
| Close the overworld Abyssal Chasm | [#3682](https://github.com/cybersicilian/exilecraft/issues/3682) |
| Own creatures, including midnight beasts and pack crab | [#3624](https://github.com/cybersicilian/exilecraft/issues/3624); individual creature issues linked there as picked up |
| Great nautilus hull | [#3683](https://github.com/cybersicilian/exilecraft/issues/3683) |
| Aquamirae anglerfish spawn rules and integration | [#3684](https://github.com/cybersicilian/exilecraft/issues/3684) |
| Dead Hold and Warren signature finds; shell and chitin materials | [#3685](https://github.com/cybersicilian/exilecraft/issues/3685) |
| Deep-line catch tables by zone | [#3686](https://github.com/cybersicilian/exilecraft/issues/3686) |
| Biome sound beds | [#3687](https://github.com/cybersicilian/exilecraft/issues/3687) |
| Exile-lens tour | [#3688](https://github.com/cybersicilian/exilecraft/issues/3688) |
| Pressure bands and hull ratings | [#3689](https://github.com/cybersicilian/exilecraft/issues/3689) |
| Stage graph and progression ledger | [#3690](https://github.com/cybersicilian/exilecraft/issues/3690) |
| Assess basin share in play before tuning | [#3691](https://github.com/cybersicilian/exilecraft/issues/3691) |
| Generator column height reports water, not floor | [#3692](https://github.com/cybersicilian/exilecraft/issues/3692) |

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

### Second boot, with the zones and places in (2026-12-18)

A server boot with all of the above: no error names the Fathom, its places or its features. From the deepest basin
in 6,000 blocks (floor y -946 at -2320, 3660) all three zones are found within 170 blocks. All six places are found
by `/locate`; a Tread Waystation (its lamps at y -218 to -189) and a Lamp Garden (y -428 to -399) were built and
counted, and by the garden the floor held 254 calcite, 457 clay, 102 tube worms and 147 manganese nodules in a
32-block square (no ping pong sponges or mussels there). **Open:** the places are far too rare. The nearest of each
was 5,000 to 19,000 blocks from that basin, though their spacing asks for one every 160 to 350 blocks; letting them
stand on any slope did not change it, so something else turns the starts down (#3617). The Dead Hold, the warren, the
Leviathan Fall and the barge were located but not built in the check. No creature has been seen, and nothing has
been seen in a client.

### Third boot: why the places were rare, and the fix (2026-12-18)

`/exile_wilderness sea floors [radius]`, run in the Fathom, compares the floor the generator reports at open chunk
middles with the floor the abyss was drawn to. It showed the cause: read one column at a time, the generator answers
with the top of the water (mean y 11 and y -39 in two worlds, where the floor was drawn near y -400 and -510), so of
3,583 open chunk middles only 220 were judged to stand in a floor zone. A place in the Fathom now stands at its
chunk's middle on the drawn floor (`LandmarkStructure`). After the fix the nearest Tread Waystation was 720 blocks
from a trench's deepest point and the nearest Leviathan Fall 493. Why the generator's column read is wrong there is
still open (#3692); anything else that asks the Fathom for a height gets the same wrong answer.

### Third-party spawn verification inventory (#3681, 2026-12-21)

The generated `neoforge:add_spawns` modifiers name the following creatures. An entry is only a biome spawn-list addition: it does not establish that the native placement predicate permits a spawn, or that one occurs naturally. Method-level findings are recorded below; full predicates and natural spawns remain unverified. The pack pins Alex's Caves Continued 1.1.3 and Alex's Mobs Continued 2.3.0 (NeoForge 1.21.1); inspect those exact versions, including spawn placement registration and inherited predicates.

| Creature | Configured Fathom biomes | Predicate / client evidence |
|---|---|---|
| Alex's Caves lanternfish | midnight water, abyssal plain | See method findings below / not observed |
| Alex's Caves tripodfish | abyssal plain, hadal trench | See method findings below / not observed |
| Alex's Caves sea pig | abyssal plain | See method findings below / not observed |
| Alex's Caves gossamer worm | midnight water, abyssal plain, hadal trench | See method findings below / not observed |
| Alex's Caves hullbreaker | midnight water, hadal trench | See method findings below / not observed |
| Alex's Caves deep one | hadal trench | See method findings below / not observed |
| Alex's Caves deep one knight | hadal trench | See method findings below / not observed |
| Alex's Caves deep one mage | hadal trench | See method findings below / not observed |
| Alex's Mobs frilled shark | midnight water | See method findings below / not observed |
| Alex's Mobs giant squid | midnight water | See method findings below / not observed |
| Alex's Mobs blobfish | abyssal plain | See method findings below / not observed |

**Bytecode inspection, 2026-12-21:** Both pinned jars were downloaded and their SHA-512 hashes matched the pack manifests. `javap -c -p` on the named entity classes shows the following *methods*, not yet their registered placement types or all inherited checks. With Fathom sea level 63, the absolute limits below follow from those methods. No natural spawn has been observed.

| Native method | Conditions found in the pinned jar |
| --- | --- |
| Lanternfish `checkLanternfishSpawnRules` | Water and Y < 33. |
| Tripodfish `checkTripodfishSpawnRules` | Water, Y < 33, and a 1/2 random roll. |
| Sea pig `checkSeaPigSpawnRules` | Water and Y < 38. |
| Gossamer worm `checkGossamerWormSpawnRules` | Water, Y < 38, and a 1/3 random roll. |
| Hullbreaker `checkHullbreakerSpawnRules` | Water and Y < 38. |
| Deep one base `checkDeepOneSpawnRules` | Water below and at spawn, non-peaceful, monster darkness, Y < -17, and a 1/110 random roll (spawners have an exception for water at the spawn position). Registration for each variant remains to be checked. |
| Frilled shark `canFrilledSharkSpawn` | Water at and above the spawn position (except spawners); `checkSpawnRules` also invokes its configured spawn roll. |
| Giant squid `canGiantSquidSpawn` | Water at and above the spawn position (except spawners); `checkSpawnRules` also invokes its configured spawn roll. |
| Blobfish `checkSpawnRules` | Invokes its configured spawn roll; placement and inherited predicates remain unchecked. |

These method-level observations do not establish compatibility or natural spawning. Inspect registration and inherited predicates for all eleven, then address confirmed incompatibilities. The game-slot status still refuses because it cannot inspect running processes, preventing a permitted client launch in this environment. Observe each natural spawn in its configured zone with coordinates, biome, Y, conditions and evidence; a summoned mob does not prove natural spawning. The separate heightmap discrepancy remains tracked in #3692 and may affect spawn attempts.
### Tread road and caravan implementation notes (#3678, 2026-12-21)

The waystation generates four nearby way-lamps (`FathomLandmarks.treadWaystation`); they are not connected routes. Existing `RoadWorks` plans town links with generator heights, treats open water as a sea lane, and paves at `MOTION_BLOCKING_NO_LEAVES` with surface bridges. It cannot be used unchanged on the floor. The Fathom generator's base height problem is tracked in #3692; floor routing must use a reliable floor source and check the actual generated terrain.

`ViaRomanaRoads` is the existing adapter for charting connected, per-level path nodes. `CaravanRoads` materializes economy-database town-to-town caravans only, with a carter and a land cart; `RoadsManager.spawn` uses the water-surface heightmap. Pack crabs already exist as floor-moving, leashable cargo creatures (`SeaCreature.Kind.PACK_CRAB`); their cargo persistence and speed have a GameTest, but that test does not establish caravan navigation. No Tread-specific route, trader, passage, or road connection was implemented in this investigation.

To finish #3678: connect generated waystations and appropriate holds, vents and fields with persisted floor routes and lamps, chart those routes through the Via Romana adapter, and integrate floor-capable caravans and hired passage with the existing travel and economy systems where applicable. Account for loaded chunks, terrain changes, navigation and save/reload; do not pave through structures or replace existing land-road behavior. Verify a generated network, Via Romana chart, caravan movement and player passage in the Fathom, including reload and more than one route. The game-slot status command refused process inspection in this sandbox on 2026-12-21, so no game was started and none of these behaviors was verified.
