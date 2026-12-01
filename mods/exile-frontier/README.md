# Exile Frontier

The pack's Terraria-style track, as our own content in the Starfall story: summonable progression bosses,
Frontier biomes, town folk who move into rooms you build, and the Sunken Foundry at the world's center.
Design: the pack plan's Frontier sections (Frontier track, Boss roster, First wave, The four Reaches,
Frontier biomes, Town folk and housing, Accessories, Fishing, Frontier build plan).

## What's in it so far

| Piece | Where | Status |
| --- | --- | --- |
| Room check | Exile Core's one room rule (`RoomScan`, `HomeScore.bedroomProblems`, `LevelBlockGrid`, `RoomSummaries`) | Frontier has no room code of its own (#10, #49) |
| Town folk: Wayfinder, Peddler, Mender, Archivist, Mechanist as data only; Commons' one townsperson entity and dawn arrival check host them | `data/exile_frontier/exile/townsfolk/`, `textures/entity/resident/`; schema in `mods/exile-commons/docs/specialists.md` | Arrival proved by GameTest `town/ArrivalGameTest` (#25, #243) |
| The Tolling Ring: Cracked Tuning Fork summon, two phases, boss bar, drops, `boss/tolling_ring` flag | `boss/`, `client/TollingRingRenderer`, `client/model/` | Model, keyframe animations (sway, toll on the telegraph, bells snapping off) and glow from art batch 05b (#14); not yet seen in a client |
| Verdigris Wilds biome via TerraBlender | `world/`, `data/exile_frontier/worldgen/biome/` | Replaces sparse jungle in Frontier's region |
| Nether portals never light | `world/NetherPortalLockout` | The Descent replaces them |
| Sunken Foundry at (0, 0): the Wake Hall, a central spiral stair, the Archive, the Keeper's Hall, the Keeper's Seal plugging the stair, then the labyrinth with the Descent chamber at its far end | `foundry/FoundryBuilder`, `foundry/FoundryPalette`, `foundry/FoundryWorld` | Built once on first server start (#12) |
| The Wake Hall (world spawn): 11 cryopods (block entities with a custom model and a swinging glass door). A player's first login wakes them in their own pod as Iteration 1. Every death adds an Iteration, and respawning without a bed wakes them in the pod again: the title and the pod's panel show the Iteration, it hisses, frost vents and it unseals, then the door swings open. Spawn radius is set to 0 | `foundry/CryoWake`, `foundry/CryoData`, `foundry/CryopodBlock`, `foundry/CryopodBlockEntity`, `client/CryopodRenderer` | Intro text: #67 (no starter kit: the guides are in the library). Own model art and sounds: #66 |
| The Wake Hall's ancient devices, either side of the south door opposite the wake log and the Resonance panel. The **Specimen Glass** (floor): a glass reliquary in verdigris copper on a deepslate plinth that reads your pattern, as the pods do; a small figure of each creature you've studied turns in it, one after another, and using it opens your Bestiary (the Ledger's Bestiary spread). The **Reckoning Board** (wall): the Archon's war plan as a deepslate dial set into the wall, ten Resonance studs round a copper boss, one per act clockwise from the top, faint once a boss of that act has fallen and full when all have (both redrawn for the barrow crypt, #1522); using it shows each act's bosses by name once fallen or next to face. The ladder is data: `exile/boss_ladder/*.json` (act, entity, optional flag, default `boss/<path>`); rungs whose boss isn't registered stay off until it is, and a ladder boss's death sets its flag | `wake/`, `foundry/WakeDevices` (placed with the hall; fitted once into older worlds), `client/SpecimenGlassRenderer`, `client/ReckoningBoardRenderer`, `client/ReckoningBoardScreen`, `tools/textures/wake_hall.py` | Compiled, not yet seen in a client |
| The library: the Wake Hall's antechamber, in front of its south door, whose skull portal is its inner door. Bookcases on its east, west and south walls, two shelves high, hold a Supplementaries book pile of four copies of every book listed in `data/*/exile/library/*.json` (written by `tools/guides/gen_library.py`, `gen_survivalist_guide.py` and `gen_bug_bible.py`; 44 pile spots), the pack's own guides first, nearest the hall. A barrel stands in for each pile when Supplementaries is absent (dev and GameTest runs). A gable roof runs into the hall's, earth is banked on its sides, and the grove is measured from its outer door | `foundry/WakeLibrary`, `foundry/LibraryShelves` | New worlds only. Compiled, not yet booted; GameTest `libraryHoldsFourOfEveryGuide` |
| The labyrinth: an irregular 3D maze under the Keeper's Hall, sealed until the Keeper falls. Jittered rooms sit on a loose 9x9 lattice on up to 4 layers, with about a fifth left solid. Links are level corridors, ladder shafts and diagonal stair galleries that climb a layer and bridge through other rooms. It has dead-end loot rooms, Cast Lock vaults (Cast Keys come from chests), lava, web, collapse and themed rooms. The Descent is the room farthest from the way in | `foundry/FoundryLabyrinth`, `foundry/FoundryBarrierBlock` | |
| Foundry and Forge stone: the dungeon's walls. They are blast- and Wither-proof, can't be pushed and allow no vanilla spawns. They mine at 0.3% speed without a breaker tool (`#exile_frontier:foundry_breakers` or `FoundryStone.registerBreaker`) and drop only to a breaker | `foundry/FoundryStone`, `registry/FrontierRegistries` | Breaker tier: #65. Own textures: #66 |
| Foundry spawns: guardians top up around players inside it, harder below the Keeper | `foundry/FoundrySpawns` | Vanilla stand-ins until the roster (#56) |
| Foundry Keeper: summoned by talking to the bound Archivist at night; melee, telegraphed molten pours, phase 2 throws hot casts of your held item; 30-block hall leash; `boss/foundry_keeper` flag | `boss/FoundryKeeperEntity`, `boss/CastCopyProjectile`, `client/model/FoundryKeeperModel` | Model, animations (walk, slam, pour, throw, death) and pulsing crucible glow from batch 05b (#14); not yet seen in a client |
| Slag Regent (rung 5, Nether): Kindled Crucible (Keeper's Crucible + 4 magma cream) used within 48 blocks of the Nether landing; slow melee and telegraphed slag-wave rings with two gaps; phase 2 sheds its crust and lobs molten globs that leave short-lived fire; Dissonant phase 3 doubles the waves; Hollow erupts a column under anyone pillared above it; 32-block leash; drops Regent's Ember and Cinderite; `boss/slag_regent` flag | `boss/SlagRegentEntity`, `boss/MoltenGlobProjectile`, `boss/KindledCrucibleItem` | Blaze stand-in look; Cinderite material, Foundry-stone breaking (#65) and the furnace at the landing come later (#181) |
| Captives: Archivist (freed when the Keeper falls) and Mechanist (talk to her after; `rescued/mechanist`) then move to town | `foundry/BoundCaptives`, `exile/townsfolk/archivist.json`, `exile/townsfolk/mechanist.json` | |
| Bestiary pages for every Frontier mob and boss (Town Folk, Tolling Ring, Loose Bell, Foundry Keeper) in Core's format, loaded and validated by Core's book | `data/exile_frontier/exile/bestiary/`, `bestiary/BestiaryCheck` (missing-page check), format in `docs/bestiary.md` | Core's book reads them (#19); sketches wait on #14 |
| The Descent: gate sealed until the Keeper falls. With Immersive Portals, opening it breaks the dais floor into a 3x3 see-through drop: you see the Nether's glow below, step in, and fall 28 blocks out of the Nether sky down a shaft onto a shroomlight pad in the blackstone landing, with no fall damage in the column and sound and particles only. Without Immersive Portals the gate teleports you to the landing (and a world opened with it gets its gate back if the mod is removed). The Ascent gate in the landing takes you back up | `foundry/DescentGateBlock`, `foundry/DescentDrop`, Exile Core's `compat/portals` (the optional Immersive Portals bridge, #531) | Only way into the Nether (#12). Drop: #48. Game tests: `./gradlew :exile-frontier:runGameTestServer [-PwithImmersivePortals]`; client tour: `./gradlew :exile-lens:runClient -PlensWithFoundry -PlensTour=descent`. Follow-ups #291-#295; quitting a world with Immersive Portals hung in dev (#342) |

## Build and test

Java 21. Always from the repo root, because Exile Core comes from the composite build: `./gradlew :exile-frontier:build`,
`./gradlew :exile-frontier:runServer`, `./gradlew :exile-frontier:runClient` (Exile Core and TerraBlender are on the dev runtime classpath).
Running Gradle from inside `mods/exile-frontier` builds outside the composite and can't find `exile_core`.

GameTests (#9's playtest, headless): `./gradlew --offline :exile-frontier:runGameTestServer` runs the Tolling Ring
(fork at night, boss bar, tolls hit the grounded and miss the airborne, four bells at half health), the Nether
portal lockout, the Wake Hall spawn and first pod, and the Archivist → Keeper → Crucible → Descent chain. The Keeper
test kills the Keeper for good, so delete `mods/exile-frontier/run/world` before a rerun. The GameTest world is flat,
so for biomes use `runServer` (which also enables `/test runall` on its real world) and `/locate biome
exile_frontier:verdigris_wilds`. Test players are `gametest/TestPlayers` (FakePlayers that can be hurt and that
record the teleports a connection-less player can't make); vanilla's mock player waits on #243.

## Data you can add without code

- A resident: `data/<namespace>/residents/<name>.json` with `name`, `order`, `arrival`
  (`always`, `player_has_item` with `items`, or `flag` with `flag`), optional `work_block`, `trades`, `lines`.
  Each item slot lists ids in preference order, so a pack item can name a fallback.
- Boss loot: `data/exile_frontier/loot_table/entities/<boss>.json`.
- A boss on the Reckoning Board: a rung in `data/<namespace>/exile/boss_ladder/<name>.json` (`act` 1-10, `entity`, optional `flag`).
- A bestiary page: `data/<namespace>/exile/bestiary/<entity path>.json` (format in `docs/bestiary.md`); every living Frontier entity type must have one (`BestiaryCheck.LIVING`).
