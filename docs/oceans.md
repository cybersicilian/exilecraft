# The sea

What the pack's oceans and coasts hold, what they lacked, and what was added (Ian, 2026-12-14: "I want to expand ocean
content as well"). The rule for every addition is `docs/progression/README.md`: a new place or a new verb, never a
bigger number, and small pieces that plug into systems the pack already has.

## What the sea holds (survey, 2026-12-14)

| Layer | What is there | Where it lives |
|---|---|---|
| Water | Every stream and lake drains to the Boundary Seas, the ring of ocean you can sail round the world on | `docs/worldgen.md`, Water; `world/sea/` |
| Biomes | Kelp Forest, Shoals, Ice Shelf, Trench, Vent Field, Sargasso, Barrier Reef, Boundary Seas; on the coast Salt Marsh, Tidal Flats, Black Sand Coast; Spawn's ten coast and island biomes | `tools/gen_sea_biomes.py`, `gen_reef.py`, `docs/biomes.md` |
| Their own blocks | Giant kelp (iodine), manganese nodules, sargassum mats, glasswort (soda ash), black sand (iron sand), sea fans, urchins (roe), anemones, the fumarole | `block/SeaBlocks.java`, `block/reef/` |
| Landforms | Sea stack, sea cave, basalt causeway, bird cliff, tide pools; ballast mounds, weed pillars, cold seeps and rib arches on the floor | `docs/biomes.md`, `tools/gen_sea_finds.py` |
| Structures | Foundered Barge, Drowned Quarter, Drowned Resonator (the rebuilt shipwreck, ruin and monument), smugglers' cache, Sargasso drift wreck, Trench whale cache; Aquamirae's Ice Maze and ships; Fish of Thieves' three | `world/landmark/` |
| Fishing | Tide (our fork) is the one engine: catch tables by biome, depth, weather and moon, crates, the sounding gauge; crab traps for shellfish; the Act 3 trawl net; fish tanks at Act 4 | `mods/tide`, `docs/progression/ledger/fishing.csv` |
| Mobs | Spawn's seals, tuna, octopus and sea cows, Alex's deep fish and giant squid, Naturalist, the sea birds; the drowned; guardians | fauna ledger |
| Bosses | Maze Mother (Act 4) and Captain Cornelia (Act 5) in the Ice Maze, the Elder Guardian (5), Alex's Caves' Hullbreaker in the Abyssal Chasm | `docs/progression/families/depths.md` |
| The Deep | From 24 blocks down breath is squeezed and pressure sickness builds, doubled in the dark; the roads are a breathing helmet, a tank of air, a pocket of air you build, wet lights, a draught, a sealed vehicle | `docs/progression/problems.md`, Act 5 |
| Travel | Boats, Aeronautics ships, the Alex's Caves submarine; Create: Deep Seas' sealed hulls on trial | `pack/ROSTER.md` |
| War | Invasions land from the sea; a harbour boom of chain and buoys closes a bearing | `docs/progression/design-calls-sweep-1130.md` |

## What it lacked

1. **Six sea and coast biomes had no place of their own.** The biome audit's plan is one landmark a biome; only the
   Sargasso and the Trench had one.
2. **Nothing stood on the water.** Every sea structure was a ruin on the bottom, so the open sea read as empty from a
   boat.
3. **The sea-floor landmarks were not on the sea floor.** The site survey gives the water's top, and the structure
   start used it for every kind, so the barge, the Drowned Quarter, the Drowned Resonator and the two dive landmarks
   were laid at the surface (#3502).
4. **Nothing above water said what lay below.** A wreck was found by swimming over it.
5. **The Vent Field's ore was only in its design row** ("the sulphides are the floor's to mine").
6. **The Deep had no rest stop.** A pocket of air had to be built; none was ever found.
7. **The Lighthouse** of the landmark table was never built.
8. **The sea was not on the progression map** (no step in `tools/stages`).
9. Larger, and Ian's to call (#3504, on the calls dashboard): tides, harbours and sea trade, sea farming, a boss of
   the open sea, submarines.

## Wave 1: places at sea (2026-12-14; written, not compiled; #3501)

Each place shows the work its water is for, so it teaches the verb with no text. All are landmarks of the existing
kind (`world/landmark/SeaLandmarks.java`, rows in `tools/gen_biome_landmarks.py`), so Wayworks schedules them with the
rest and their loot is finds.

| Place | Biome | Stands | What it shows, and what is new |
|---|---|---|---|
| **Kelp cutters' raft** | Kelp Forest | Afloat, moored by a chain to an anchor stone | Kelp cut, hung on a rack and baled: the iodine road (#3348). A place on open water |
| **Fish weir** | Shoals | Stakes in the bed, a stage on stilts | Two lines of stakes run the fish into a pen with cod in it: fish are herded, not only hooked |
| **Ice fishers' camp** | Ice Shelf | On the ice | A hole kept open under a roof on four posts (the roof is what keeps the freeze off): how to keep your own hole |
| **Sunk Bell** | Vent Field | On the sea floor, a float above it | An Artificer diving bell with its air still in it: swim up through the pool in its deck. The Deep's first found pocket of air, with a wet light and a cot |
| **Clam diggers' stage** | Tidal Flats | On stilts over the mud | Clay turned up where they dug; baskets and a rack |
| **Glasswort burners' pit** | Salt Marsh | Dry ground | Glasswort stacked, burned and raked to ash: the soda ash road (#3350) |
| **Iron-sand sluice** | Black Sand Coast | Dry ground | A head box, a riffled trough and washed black sand: the iron sand road (#3351) |
| **Lighthouse** | Beaches and stony shores, every ring | Dry ground, named and announced | A banded tower to a gallery, a signal fire that still smokes, and the keeper's log, which charts three places. Lens and herald: #3503 |

With them:

- **Marker floats.** A chain from the thing on the bottom up to a log float with a lantern: over the Sunk Bell (its
  hoist chain) and the Sargasso drift wreck (the salvors' mark). The tell for a dive is the float; follow the chain
  down. The keeper's log says so in the keeper's words.
- **Sea-floor siting** (`LandmarkKind.seabed()`): the kinds that lie on the bed start on the bed (#3502).
- **Vent Field sulphide mounds**: boulders of vent rock with copper and zinc ore in their cracks, under water the
  smokers boil. **Kelp Forest holdfast rocks**: the boulders the kelp grips, clay in their cracks
  (`tools/gen_sea_finds.py`).
- **The map**: four side steps (`tools/stages/extras.json`): work the shore (Act 0), follow a float down to a wreck
  (Act 2), climb the Lighthouse (Act 4), rest in the Sunk Bell (Act 5). Acts are soft gates: nothing here is locked,
  the act is where the step is useful.
- **Lens tour** `sea-biomes`: one stop per place after its biome's low stop.

Defaults taken, recorded in `docs/progression/DESIGN-CALLS.md`: the loot rows are vanilla stand-ins until the sea
blocks' items compile; the Lighthouse lamp is a signal fire until its lens is designed; the Barrier Reef and the
Boundary Seas get no place (the reef is already the strongest sea biome, and the Boundary Seas are empty on purpose).

## Wave 2: working the sea (2026-12-14; written, not compiled; #3505)

From the five calls on the dashboard (rows csea-1 to csea-5, #3504), all answered with the recommendation.

- **The tide** (csea-1). Two a day, high at dawn and dusk, low at noon and midnight; at the full and the new moon it
  runs to both extremes, and at the quarter moons it never bares the ground (`block/sea/Tides`). It is felt only on
  **tidewater** (`TidewaterBlock`), a film laid over the Tidal Flats (`world/sea/TideFlatFeature`) and round the rims
  of tide pools. Tidewater creeps a block at a time on random ticks, so the flood comes in ragged. No sea water
  moves. At low water the bared ground shows the breathing holes of what is buried: dig them by hand for clams and
  **rock oysters**; what was dug settles back under the next flood. The verb is new: come at the right hour.
- **Sea farming** (csea-3), three ways to grow what the sea otherwise only gives up once:
  - **Oyster rope**: rope and two rock oysters, hung under a float, post or deck in salt water. Ropes side by side
    starve each other, so a farm is a spaced raft and not a wall. Picked by hand; the pack's table adds a rare pearl
    (`crittersandcompanions:pearl`, the pearl of record).
  - **Kelp line**: rope and two giant kelp, hung near the surface under open sky. Feeds the iodine leach without
    stripping a Kelp Forest.
  - **Fish pen**: sea water closed in on every side by anything a fish cannot pass (weir stakes do), with a **pen
    float** riding on it. Feed scattered on the float holds the fish (they stop wandering off) and, with two of a
    kind and room to spare, adds one. An open pen washes the feed out with a splash and spends nothing.
- **Quays and barges** (csea-2). Sea lanes between towns already existed and boats already carried them
  (`Transport.Kind.RIVER`, #1950). New: `Transport.Kind.BARGE`, a sea lane between two towns that each keep a
  **quay**, a cargo hoist (a pulley, tag `exile_commons:town_features/quay`) at the water. A barge reaches three times
  as far as a boat and carries more than three times the cargo at less than half the loss. The **Quay House** room
  (a hoist and three crates, barrels or chests; Act 2) counts as a storehouse and takes harbour dues. Generated
  coastal towns get their quay from Wayworks (#3507).
- **The Keel Widow** (csea-4): an Act 5 side boss of the open sea's banks, called from a moored ship, with the amp
  eels (#3377) schooling where she sleeps. Verb: strand her. Plan only, [bosses/32-keel-widow.md](bosses/32-keel-widow.md);
  build #3508.
- **Submarines** (csea-5): no work; decided after the Create: Deep Seas boot (#3450).

Resources come from `mods/exile-wilderness/tools/gen_sea_farming.py`; its textures are stand-ins (#3506).

## Wave 3: the deep (2026-12-18; compiled, unit tests pass, not seen in a world; #3603)

Ian, 2026-12-18: "I'd like the ocean to have a bit more of a presence, and perhaps we can consider an oceanic
dimension so we can have an arbitrarily deep ocean". Read as depth and life, not area: the ball stays 35% sea
(`sea_share`, his call of 2026-12-01). The dimension is a proposal of its own, [fathom.md](fathom.md) (#3602); this
wave is what the overworld gets now, and both pieces are what that dimension would stand on.

What the survey found: the sea was wide and well furnished on top (waves 1 and 2) but shallow. The deepest floor lay
some 28 to 58 blocks down, the Deep's rules began at 24, and the water at the bottom was the same bright blue as at
the top. Nothing about going down felt like going down.

- **A shelf, a break and real deeps** (`world/sea/Sounding`, `Deepened`, `SeaDeeps`; data in
  `data/exile_wilderness/sea/deeps.json`). The Welkin's uplift turned over, wired in the same pass (`SkyWiring`), so
  the overworld is still wired once. Ground shallower than 23 blocks under the waves (y 40) is the **shelf** and keeps
  its shape, so coasts, reefs, kelp and every wave 1 place are where they were. Past it the floor drops:

      sunk = h - drop × clamp((from - h) / span, 0, 1) ^ power

  with from 40, span 26, drop 62, power 1.5. A floor that lay 33 deep is 48 deep; one that lay 43 deep is 85 deep; the
  old deepest sea is about 100 deep. The floor eases onto y -40 over its last 14 blocks instead of stopping on it, so
  the deepest basins still roll. y -40 is the overworld's limit: under y -54 the generator pours lava, not water.
  Nothing is ever raised, and only the offset moves, so the floor keeps its own roughness.
- **The water darkens** (`world/sea/DepthRules`, `client/sea/DeepWater`). From 16 blocks down the water's fog loses
  its colour, and by 72 it is near black and you see 26 blocks: the twilight and the midnight water. Night vision and
  conduit power halve it. Wet lights matter now. Client only; overworld water only (a flooded cave far under sea level
  darkens too, which suits it).
- **The Deep has room.** Pressure sickness and the breath squeeze (`AreaExposure`, from 24 down, a band every 10) had
  two or three bands of sea to work in; they have seven now, with no change to the rule.
- **Tuning.** `/exile_wilderness sea soundings [radius]` reads the wired terrain round you (no chunks loaded): the
  share of sea, how much of it lies past the shelf, mean depth before and after, the deepest floor and where, and the
  split by depth. The defaults assume natural deep floors between y 10 and 40; a survey in a real world should
  confirm that (#3603).

Not changed: the sea's share of the ball, the Trench and Vent Field's placing (they follow climate, not the sunk
floor), and worlds already generated (only new chunks get the deeper floor; an old sea beside a new one meets at a
step, as after any terrain change).

## Sea creatures (2026-12-18)

Ian, 2026-12-18: "I want lots of seas creatures to be adedd plz".

The pack already carried well over a hundred sea creatures, but most of their mods pick waters by vanilla biome
name, so our own seas (the Kelp Forest, the Shoals, the reef, the Trench, the coasts) and the Fathom had only what the
ocean tag brings: Tide's fish and Naturalist's. `mods/exile-wilderness/tools/gen_sea_creatures.py` holds one table of
which creature lives in which kind of water (cold, temperate, warm, deep, coast, and the Fathom's three zones) and
writes it as tags the other mods read and as spawn modifiers that load only with the mod. `--roster` prints this
table; `--check` finds stale files.

| Water | Creatures added (ours in bold) |
|---|---|
| `kelp_forest` | **beluga**, **humpback whale**, **krill swarm**, **leafy sea dragon**, **wolf eel**, bluefish, comb jelly, herring, lobster, orca, sea bunny, spider crab, sunfish |
| `ice_shelf` | **beluga**, **krill swarm**, **narwhal**, **walrus**, bluefish, comb jelly, herring, lobster, orca, puffin, seal, spider crab, sunfish |
| `shoals` | **basking shark**, **cuttlefish**, **humpback whale**, **krill swarm**, **whale shark**, bluefish, cachalot whale, coastal crab, flying fish, great white shark, hammerhead shark, herring, sea bunny, sea cow, tuna |
| `boundary_sea` | **basking shark**, **humpback whale**, **krill swarm**, **oarfish**, bluefish, cachalot whale, coastal crab, flying fish, great white shark, hammerhead shark, herring, tuna |
| `sargasso` | **man o' war**, **sargassum frogfish**, **whale shark**, ancientscales, barracuda, giant clam, great white shark, hammerhead shark, mimic octopus, plentifins, sea cow, seahorse, sunfish |
| `barrier_reef` | **cleaner shrimp**, **cuttlefish**, **lionfish**, **moray**, **whale shark**, ancientscales, barracuda, flying fish, giant clam, great white shark, hammerhead shark, mantis shrimp, mimic octopus, plentifins, sea bunny, seahorse, sunfish |
| `trench` | **oarfish**, **yeti crab**, angler fish, cachalot whale, comb jelly, dumbo octopus, spider crab, tuna |
| `vent_field` | **yeti crab**, angler fish, cachalot whale, comb jelly, dumbo octopus, giant squid, tuna |
| `salt_marsh` | **hermit crab**, **horseshoe crab**, coastal crab, lobster, seagull |
| `tidal_flats` | **hermit crab**, **horseshoe crab**, coastal crab, mantis shrimp, seagull |
| `black_sand_coast` | **hermit crab**, **walrus**, coastal crab, lobster, puffin, seagull |
| `fathom` | **gulper eel**, **oarfish**, **siphonophore**, **vampire squid**, abyss angler, angler fish, anglerfish, cachalot whale, comb jelly, dumbo octopus, glowfish, jellyfish, luminescent jellyfish |
| `abyssal_plain` | **pack crab**, **sea cucumber**, abyss angler, angler fish, anglerfish, blobfish, deep grouper, dumbo octopus, giant isopod, glowfish, spider crab |
| `hadal_trench` | **gulper eel**, **snailfish**, **yeti crab**, abyss angler, angler fish, anglerfish, giant isopod, shadow snapper |

These join what each biome had (seals, otters, blobfish, the Abyssal Chasm's life in the Fathom, and every Tide and
Naturalist fish that goes by the ocean tag). Not yet seen in a client: a mod's own spawn rule may still turn a
creature down by height or temperature. More kinds do not mean more animals, because Minecraft caps water creatures
at 5 and water ambient at 20 a player; raising the sea's caps is an open call. Creatures of our own are the next section.

## Sea creatures of our own (2026-12-18)

Sea cucumbers face against flowing water; still ocean source water has no simulated current, so they share a northward bearing as a placeholder. Clay pellets require a submerged animal on clay, gravel, dirt or sand; the seabed is not consumed (#3669). Runtime and client checks remain open.

Ian, 2026-12-18, of the list of twenty-five in #3624: "build everything".

Twenty-five creatures for the waters and jobs no mod in the pack fills, each with one thing it does. They are one
entity class with a kind (`entity/sea/SeaCreature`), their jobs in one file (`SeaVerbs`), and one model class over
boxes that a script writes.

| File | What it holds |
|---|---|
| `mods/exile-wilderness/tools/sea_roster.py` | The roster: name, scientific name, waters and weights, the bestiary's plain line and account |
| `mods/exile-wilderness/tools/gen_sea_creatures.py` | Spawns, bestiary pages, names, jar tag, ledger and naming-table rows, from the roster |
| `tools/textures/sea_creatures.py` | Each creature's boxes, skin, scale and moving parts; writes `client/sea/SeaShapes.java` and the skins |
| `entity/sea/SeaCreature.java`, `SeaVerbs.java` | The kinds' sizes and paces; how they get about; what each does |

They get about in four ways: swimmers and drifters hang weightless in water and steer for a wet spot, floor walkers
and shore walkers keep their weight and walk the bottom. None uses pathfinding. The deep's kinds are counted in
their own spawn pool (the one axolotls use), so the shallows cannot starve the deep.

| Creature | Scientific name | Waters | What it does |
|---|---|---|---|
| Narwhal | *Monodon monoceros* | `ice_shelf` | Swims in pods under the ice and breaks a breathing hole with its tusk. The hole stays open: fish at it. |
| Beluga | *Delphinapterus leucas* | `ice_shelf`, `kelp_forest` | Follows boats. Sings when something built lies on the sea floor near it: a wreck, a ruin. |
| Walrus | *Odobenus rosmarus* | `ice_shelf`, `black_sand_coast` | Hauls out in herds and warns off anyone who walks onto its beach. Strike one and the whole herd answers. |
| Leafy Sea Dragon | *Phycodurus eques* | `kelp_forest` | Holds still beside kelp and passes for a frond. A collector's catch: look for the frond with an eye. |
| Wolf Eel | *Anarrhichthys ocellatus* | `kelp_forest` | Keeps to a den in the rocks and never leaves it. Bites a hand that comes within reach of the den. |
| Basking Shark | *Cetorhinus maximus* | `shoals`, `boundary_sea` | Harmless. Swims open-mouthed after krill, and small fish school in its wake. |
| Humpback Whale | *Megaptera novaeangliae* | `kelp_forest`, `shoals`, `boundary_sea` | Breaches. Keeps to cold water in summer and passes through the open sea the rest of the year. Eats krill swarms. |
| Krill Swarm | *Euphausia superba* | `shoals`, `boundary_sea`, `kelp_forest`, `ice_shelf` | A drifting pink cloud. Whales and the great sharks come to eat it. A critter net takes a swarm for bait. |
| Man o' War | *Physalia physalis* | `sargasso` | Drifts on the weed line under a blue sail. The threads trailing five blocks below it sting whatever swims through. |
| Sargassum Frogfish | *Histrio histrio* | `sargasso` | Sits in the weed mats and does not move until a small fish passes, which it swallows in one lunge. |
| Lionfish | *Pterois volitans* | `barrier_reef` | Does not attack. Its spines poison whoever touches it or strikes it by hand. |
| Moray | *Gymnothorax javanicus* | `barrier_reef` | Dens in the reef. Lunges at a swimmer who passes its hole, bites once and draws back. |
| Cuttlefish | *Sepia officinalis* | `barrier_reef`, `shoals` | Turns the colour of whatever lies under it. |
| Cleaner Shrimp | *Lysmata amboinensis* | `barrier_reef` | Keeps a station on the reef. Large fish come to it and wait their turn to be cleaned, and leave healed. |
| Whale Shark | *Rhincodon typus* | `barrier_reef`, `shoals`, `sargasso` | Harmless. Take hold of its fin with an empty hand and it carries you. Eats krill swarms. |
| Horseshoe Crab | *Limulus polyphemus* | `tidal_flats`, `salt_marsh` | Walks the shallows. On the nights of the full and the new moon it comes ashore in numbers to spawn. |
| Hermit Crab | *Pagurus bernhardus* | `tidal_flats`, `black_sand_coast`, `salt_marsh` | Wears a borrowed shell. Offer it a nautilus shell and it moves in, leaving behind what it had gathered. |
| Yeti Crab | *Kiwa hirsuta* | `vent_field`, `trench`, `hadal_trench` | Lives only beside a live vent and waves its arms in the warm water. Where it stands, the smoker still burns. |
| Siphonophore | *Praya dubia* | `fathom` | A lit rope forty blocks long, hanging in the midnight water. Seen from far off; it does nothing but drift. |
| Vampire Squid | *Vampyroteuthis infernalis* | `fathom` | When approached or struck it throws out a cloud of light, turns its cloak over itself and is gone. |
| Oarfish | *Regalecus glesne* | `fathom`, `trench`, `boundary_sea` | Keeps to the deep. Rises towards the top of the water when a storm is coming above. |
| Sea Cucumber | *Scotoplanes globosa* | `abyssal_plain` | Walks the ooze in herds, all facing the current, eating mud. Now and then one leaves a pellet of clean clay. |
| Pack Crab | *Macrocheira kaempferi* | `abyssal_plain` | A long-legged crab of the plain that takes a lead and carries a load on its back. Loaded, it walks slower. |
| Gulper Eel | *Eurypharynx pelecanoides* | `hadal_trench`, `fathom` | Comes to a fishing line and swallows the whole lure, hook and float. What it swallowed is in it when it dies. |
| Snailfish | *Pseudoliparis swirei* | `hadal_trench` | The deepest fish there is. It lives only near the very bottom of the trenches: to hold one is to have been there. |

**Individual follow-ups.** These first drafts still need their jobs and appearance verified; each issue owns its creature's completion:

- [Narwhal #3648](https://github.com/cybersicilian/exilecraft/issues/3648), [beluga #3649](https://github.com/cybersicilian/exilecraft/issues/3649), [walrus #3650](https://github.com/cybersicilian/exilecraft/issues/3650), [leafy sea dragon #3651](https://github.com/cybersicilian/exilecraft/issues/3651), [wolf eel #3652](https://github.com/cybersicilian/exilecraft/issues/3652).
- [Basking shark #3653](https://github.com/cybersicilian/exilecraft/issues/3653), [humpback whale #3654](https://github.com/cybersicilian/exilecraft/issues/3654), [krill swarm #3655](https://github.com/cybersicilian/exilecraft/issues/3655), [man o' war #3656](https://github.com/cybersicilian/exilecraft/issues/3656), [Sargassum frogfish #3657](https://github.com/cybersicilian/exilecraft/issues/3657).
- [Lionfish #3658](https://github.com/cybersicilian/exilecraft/issues/3658), [moray #3659](https://github.com/cybersicilian/exilecraft/issues/3659), [cuttlefish #3660](https://github.com/cybersicilian/exilecraft/issues/3660), [cleaner shrimp #3661](https://github.com/cybersicilian/exilecraft/issues/3661), [whale shark #3662](https://github.com/cybersicilian/exilecraft/issues/3662).
- [Horseshoe crab #3663](https://github.com/cybersicilian/exilecraft/issues/3663), [hermit crab #3664](https://github.com/cybersicilian/exilecraft/issues/3664), [yeti crab #3665](https://github.com/cybersicilian/exilecraft/issues/3665), [siphonophore #3666](https://github.com/cybersicilian/exilecraft/issues/3666), [vampire squid #3667](https://github.com/cybersicilian/exilecraft/issues/3667).
- [Oarfish #3668](https://github.com/cybersicilian/exilecraft/issues/3668), [sea cucumber #3669](https://github.com/cybersicilian/exilecraft/issues/3669), [pack crab #3670](https://github.com/cybersicilian/exilecraft/issues/3670), [gulper eel #3671](https://github.com/cybersicilian/exilecraft/issues/3671), [snailfish #3672](https://github.com/cybersicilian/exilecraft/issues/3672).

**Where it stands.** Built, and on a server all twenty-five were summoned in the Fathom and ticked for forty seconds with no errors (23 still stood; the krill swarm and a sea cucumber did not, in a crowd of 25 at one spot that included three krill eaters). Not yet seen in a client, so the models and skins are first drafts
(boxes and colour ramps) and the paces are untested guesses. No GameTest yet. Simplifications worth knowing: the
humpback's migration is a spawn rule by local season, not a journey; the horseshoe crab's spawning is a walk up the
beach with no eggs laid; the hermit crab takes only a nautilus shell; the beluga sings at any structure within three
chunks, not only wrecks; the gulper keeps a swallowed lure as string and iron. Spawn eggs are registered for all 25,
but need client verification (#3628); creature-specific drops remain unfinished (#3624). The creature remodel pipeline
(docs/creatures.md) can draw over any of them.
