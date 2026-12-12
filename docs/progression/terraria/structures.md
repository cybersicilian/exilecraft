# Terraria audit: structures, the pyramid and the dungeon

Ian, 2026-11-30: "Specific Terraria structures should analogue here - I'd like a pyramid, for example, that is trap
filled and has loot. The dungeon also should look more dungeon like." This page maps every Terraria structure (and the
big mods' set pieces) onto the pack, then sketches the two he named. Shapes and verbs only: no names, art or exact
layouts. File paths are relative to the repository root.

## What the Sunken Foundry is today (read from the code)

Built once in code at (0, 0) by `mods/exile-frontier/.../foundry/FoundryBuilder.java` (740 lines) and
`FoundryLabyrinth.java` (863 lines); both are over the 600-line limit, and #602 already says they get split.

- **Stack, top to bottom.** The Wake Hall on the surface (11 cryopods, hipped roof, tuff and polished deepslate). A
  spiral stair, one step per block around a solid 3x3 core, walled in Foundry bricks with a lantern niche every six
  blocks. The **Archive** (hall 23x23, 8 high: bookshelves, reading tables, the Archivist behind iron bars). The
  **Keeper's Hall** 28 blocks lower (27x27, 12 high: lava channel under copper grates, cauldrons, anvil and blast
  furnaces). A **Keeper's Seal** two blocks deep plugs the stair until the Keeper falls. Under it, the **labyrinth**:
  one block of solid Foundry stone about 115x115, carved.
- **Labyrinth shape.** Rooms on a 9x9 lattice (pitch 12, jitter 3) on up to 4 layers 10 blocks apart; 22% of lattice
  points left solid. Rooms are 5 to 9 blocks wide (1 in 10 gets +4) and 4 to 6 high. Three link kinds: level
  passages 3 wide and 4 high that bend once; ladder shafts to the room below; stair galleries that climb a whole layer
  on the diagonal. Spanning tree plus loops; at least 24 rooms; the Descent chamber is the bottom-layer room farthest
  from the entry.
- **Room kinds and odds** (`pickKind`): plain 38%, loot 10%, lava floor with 1-wide bridges 12%, cobwebs 12%, collapse
  (rubble and dropping dripstone) 10%, themed 18% (layer 0 workshop: crafter, stonecutter, grindstone; layers 1-2
  forge: cauldrons, anvil, blast furnace; layer 3 deep: amethyst and a soul campfire). Dead ends: Cast Lock vault 40%,
  loot 45%, themed 15%.
- **Palette** (`FoundryPalette.java`): `DEEPSLATE_WALL` (Foundry bricks 10, cracked 4, tiles 3, cracked tiles 1,
  polished 2) for the Archive and layer 0; `BLACKSTONE_WALL` (forge bricks 10, cracked 4, forge stone 3) below. Copper
  trim and grates age from cut to oxidized with depth; Create brass casing when present. Stairs are **vanilla**
  deepslate tile and polished blackstone brick stairs, not ours. Registered but never placed: mossy Foundry and Forge
  bricks, cobbled, cut, shingles and pillar blocks (all in `data/exile_frontier/tags/block/foundry_stone.json`), and
  our own Foundry brick and tile stairs, slabs and walls.
- **Lighting.** Halls: shroomlight or sea lantern behind copper grates, lanterns on chains under dark-oak beams. Maze:
  one hanging lantern at the centre of every room except webs, collapse, entry and Descent (lantern on layers 0-1,
  soul lantern on 2-3); soul campfires at the entry; sea lanterns and end rods at the Descent.
- **Traps.** Lava floors, cobweb rooms, falling dripstone. Nothing triggered: no plates, darts or spikes.
- **Spawns** (`FoundrySpawns.java`, `FoundrySpawnTable.java`): every 80 ticks, topped up to 5 monsters within 32
  blocks of each player, ignoring light. Rosters are vanilla stand-ins in
  `data/exile_frontier/exile/foundry_spawns/upper.json` (skeleton, zombie, spider, silverfish) and `deep.json` (wither
  skeleton, stray, cave spider, blaze). The real roster is #56 (Slag Thrall, Rivet Sentry, Ledger Wraith, Cinder
  Acolyte, Deep Choir).
- **Loot** (`loot_table/chests/foundry_*.json`, since 2026-12-02 by kind of place from the whole ledger,
  `tools/progression/site_loot.py`; before that a handful of ingots, books and Cast Keys). Chests are vanilla
  `Blocks.CHEST` (`FoundryBuilder.chest`), shared by everyone, though Lootr is in the pack (`pack/ROSTER.md`).
- **Gate beats that already match Terraria's.** The Archivist woken at night summons the Keeper
  (`docs/bosses/06-foundry-keeper.md`), Foundry stone takes about an hour a block without a post-Nether breaker
  (`FoundryStone.java`), Cast Locks open with a Cast Key (`FoundryBarrierBlock.java`).

**Why it doesn't read as a dungeon.** (1) It is cast solid and carved, so walls have no faces of their own: no
coursing, no plinth, no ceiling vault. It reads as a mine cut through rock. (2) Rooms are small and boxy (5 to 9
wide) and passages are short 3x4 tubes that bend once, so there are no long halls, no grand drops, no sight lines,
which are the things that make Terraria's dungeon read at a glance. (3) The dressing is a factory's: crafters,
stonecutters, anvils, furnaces. Nothing says imprisonment, death or secrets: no cells, bones, banners, chains in the
maze, books or candles. (4) Lighting is even: one lantern per room, every room. (5) No triggered traps. (6) Its
monsters are the overworld's own. (7) Every room looks like every other within a layer.

## Mapping

Status: covered (the pack already does this verb), partial (something nearby, short of the verb), gap, skip.

| Source | Structure | Its verb | Status | Where in our pack (file/mod) | Proposal: lean change, act, ring/biome, story hook | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | The Dungeon | Walk a huge, guarded brick maze that can't be dug, for unique loot | partial | Sunken Foundry (`exile-frontier/.../foundry/`), above | Sketch 2. Act 4, world centre | Frontier |
| Terraria | Old Man at the door, curse, guardian | Talk to the keeper of the door at night to fight the guardian; going in early is death | covered | Archivist at night wakes the Keeper (`docs/bosses/06-foundry-keeper.md`); Keeper's Seal and Foundry stone (`FoundryBarrierBlock.java`, `FoundryStone.java`) | Make the seal visible: a portcullis you can see the maze through (sketch 2) | Frontier |
| Terraria | Locked gold chests, Golden Key | Find keys in the maze to open its locked chests | covered | Cast Lock vaults at dead ends, Cast Keys in `foundry_*.json` loot (`FoundryLabyrinth.vault`) | Lootr for the vault chests | Frontier |
| Terraria | Biome-chest vault | Bring a key earned in a biome far away back to the dungeon | partial | Designed: "biome keys open Cast Lock vaults", Acts 5-9 (`docs/inspiration/2026-11-29-acts-5-onward.md` l.52, 93) | Build it: a deep vault tier whose lock reads a key cast in an act material; the maze is something you come back to | Frontier |
| Terraria | Dungeon traps, water candles, banners, chains, books | Read a hall for plates and slits; candles raise the spawns | gap | Maze kinds list no triggered traps (`FoundryLabyrinth.Kind`) | Sketch 2: plates and dart slits, dripstone spike pits, candle clusters as spawn anchors | Frontier |
| Terraria | Post-Plantera dungeon (spirits, new roster) | Return to a known place and find it harder | gap | Foundry rosters are two flat levels (`foundry_spawns/*.json`) | One roster file per act for the deep layers, `deep_act8` from the Second Starfall: data, no code beyond a level key | Frontier |
| Terraria | Dungeon brick colours | Recognise this world's dungeon by its brick | partial | Two families, copper aging with depth (`FoundryPalette.java`) | No new family. Use the unused mossy, cobbled, pillar and shingle blocks so layers differ | Frontier |
| Terraria | Pyramid | Go down one trapped shaft to a sealed tomb for a movement item | partial | Reliquary: one hall, a ladder, four chests, one plate over TNT (`exile-wilderness/.../ReliquaryBuilder.java`); YUNG's Better Desert Temples cut, set at frequency 0 (`docs/progression/ledger/bosses.csv` l.125) | Sketch 1. Act 3-4, Frontier deserts and Stormglass Erg | Wilderness |
| Terraria | Jungle Temple | Find a key elsewhere to open it; read rooms for pressure plates; summon its guardian at the altar | partial | YUNG's Better Jungle Temples kept at Act 3 (`bosses.csv` l.127), with Supplementaries spike pits and Create crushing and saw rooms (`pack-run/content-index/YungsBetterJungleTemples-*.json`); adopted as "Overgrown Reliquary" (`landmarks/adopted.json`) | Lean: the inner treasure room behind a Cast Lock that takes a key cast from a rung-3 drop, so the temple is "seen early, opened later" | Wilderness, Frontier |
| Terraria | Underground cabins | Stumble on a small furnished room with a chest while caving | covered | Alex's Caves underground cabin (`docs/progression/ledger/depths.csv` l.390); D&T deepslate camp (`bosses.csv` l.520) | None | — |
| Terraria | Mineshafts | Follow rails through old workings | covered | YUNG's Better Mineshafts (`bosses.csv` l.122); Old Workings planned (`docs/worldgen.md`) | None | — |
| Terraria | Living trees and their rooms | Climb inside a giant tree to a root room | partial | Twilight Forest hollow trees and hills (`docs/progression/ledger/twilight.csv` l.450-454); Deadfall microbiome (`docs/biomes.md`) | Skip: Dynamic Trees owns trees; Twilight covers the verb at Act 4 | — |
| Terraria | Floating islands, skyware houses, sky lakes | Get up there first, for a mobility chest | covered | Major floating islands in the Welkin, each with an aerie and its sky chest (a mobility accessory, glowstone), and sky lakes spilling waterfalls; minor islands in the overworld's sky (`docs/welkin.md` "Floating islands", 2026-12-01); the Aether at Acts 5-7 | None | Wilderness |
| Terraria | Underworld ruined houses | Loot burnt houses in hell | covered | Incendium structures (`bosses.csv` l.78-86), Eternal Nether (`docs/progression/ledger/nether.csv` l.22-24) | None | — |
| Terraria | Enchanted sword shrine | Find a hidden cave and pull a sword from stone | partial | Terramity sword shrine "to port", slice S7 (`mods/terramity/FORK.md`) | Port it as a legendary find (rule 6: a prefab found with rolled materials). Act 3, Frontier ring | Terramity port, gear family |
| Terraria | Spider caves | Clear a web-choked cave | covered | Goety spider den, Act 3 (`docs/progression/ledger/goety.csv` l.435); Iron's ice spider den (`magic.csv` l.274); Splinter Matriarch's heart-hollow (`docs/bosses/03-splinter-matriarch.md`) | None | — |
| Terraria | Bee hive with larva | Find the hive and break the larva to wake the queen | covered (drafted) | Thrummother chamber, a Frontier template; uncap the Sealed Royal Comb (`docs/bosses/04-thrummother.md` l.20-23) | None | Frontier |
| Terraria | Granite and marble caves | A cave biome of one stone with its own guardians | covered (built) | Stepped Larvikite Shrines (`larvikite_shrine`, iron-bound coffer finds) and ruined classical Marble Gallery Colonnades (`marble_gallery`, sealed urn finds) in `CavernChamberFeature` (`docs/biomes.md`) | none | Wilderness |
| Terraria | Gem caves | Find a vein of loose gems | partial | Rockhounding #315, Banded Scarps, Tor, Erratic (`docs/biomes.md`) | None | — |
| Terraria | Ocean caves, beached boat | Loot a wreck on the shore | covered | Trek wrecked boat (`bosses.csv` l.690), Aquamirae shipwreck (`depths.csv` l.84); Foundered barge planned (`docs/worldgen.md`) | None | — |
| Terraria | Ice caves, frozen chests | Find chests in ice | covered | Aquamirae's Ice Maze (`depths.csv` l.82-87), Trek ice fort and tower (`bosses.csv` l.674, 712) | None | — |
| Terraria | Underground desert, antlion hives | Slide down sand into a hive | gap | — | Fold into the pyramid: its lowest gallery opens on a sandfall pit (sketch 1). No new structure | Wilderness |
| Terraria | Shimmer lake | Transmute items in a liquid | skip | Chemistry and alchemy own transmutation | — | — |
| Terraria | Random cave traps (boulders, plate TNT) | Watch the floor everywhere | gap | Only the Reliquary's plate (`ReliquaryBuilder.java`) | Skip as scatter. Concentrate traps in the pyramid and the Foundry, where players expect them | — |
| Terraria | Heart crystals in caves | Find a permanent health upgrade in the world | covered (other road) | Spirit Orbs in dungeon chests, Heart Containers at Wayside Statues (`docs/progression/DESIGN-CALLS.md` l.1327, `docs/progression/matrix/magic.md` l.68) | One Spirit Orb in each pyramid and Foundry vault | Progression |
| Terraria | Graveyards | A haunted patch with its own spawns | covered | D&T remnant graveyards (`bosses.csv` l.554, 561), Goety graveyard (`goety.csv` l.430) | None | — |
| Calamity | Abyss | Descend through dark layers, managing light and breath | partial | Alex's Caves Abyssal Chasm, Act 4 (`depths.csv` l.392-393) | None | — |
| Calamity | Sunken Sea | A calm, glowing hidden sea under the desert | partial | Sinkwater Karst: sinkholes into flooded caves (`docs/biomes.md` l.50) | None | — |
| Calamity | Arsenal labs with security | Get past the lab's guns to the schematics | partial | Incendium ruined lab (`bosses.csv` l.82); Act 9 hangars sealed until a hangar key (`acts-5-onward.md` l.137) | Give each hangar one power room: cut it and the dart slits and turrets go dark. A second road in beside fighting | Frontier |
| Calamity | Brimstone Crag ruins | Hell ruins of a fallen order | covered | Incendium, Eternal Nether (`bosses.csv` l.78-86, `nether.csv` l.22-24) | None | — |
| Calamity | Planetoids | Sky rocks with ore | partial | Aether islands (`aether.csv`); Skyland anchor (`worldgen.md`) | None | — |
| Calamity | Biome shrines with a fixed accessory | One guaranteed accessory per biome shrine | partial | Artifacts accessories spread over temple and wreck loot from Act 2 (`docs/progression/ledger/accessories.csv`) | Each trap structure guarantees one accessory from a fixed set (pyramid: movement; jungle temple: utility), instead of one rare roll among many | Progression |
| Calamity | Acid-rain ruins | Ruins under a toxic weather event | skip | Smog nights (`acts-5-onward.md`); Alex's Toxic Caves acid pit (`depths.csv` l.401) | — | — |
| Calamity | Profaned temple | A holy-fire temple for a late boss | covered | Incendium sanctum and Forbidden Castle (`bosses.csv` l.84, 86) | None | — |
| Calamity | Dungeon archive | Read the dungeon's books for lore | partial | The Foundry Archive (`FoundryBuilder.dressArchive`); "the order's books in the Foundry's cinder vaults" (`docs/worldgen.md`, story table, Act 5) | Archive room kind in the maze (sketch 2), each with one lectern book | Frontier |
| Thorium | Blood chamber | Fight a wave for a chest | covered | D&T combat shrines, a tier per act (`bosses.csv` l.575-579) | None | — |
| Thorium | Ancient surface ruins | Pick over ruins for scraps | covered | Explorify ruins, D&T desert ruins, Trek ruins (`bosses.csv` l.152, 521, 633) | None | — |
| Thorium | Aquatic depths ruins | Sunken ruins in deep water | covered | Alex's abyssal ruins (`depths.csv` l.392); Drowned Quarter planned (`worldgen.md`) | None | — |
| Spirit | Bandit hideout | Raid a people-enemy's den | covered | D&T illager hideout as the Hollowed (`bosses.csv` l.536) | None | — |
| Spirit | Sepulchre | A haunted crypt | covered | D&T undead crypt (`bosses.csv` l.599), Goety crypt (`goety.csv` l.428) | None | — |
| Spirit | Goblin tower | An enemy tower on the surface | covered | Hollowed Watch (`docs/worldgen.md`, rebuilt table) | None | — |
| Spirit | Ziggurat | A stepped desert or jungle temple | partial | YUNG's jungle temple (`bosses.csv` l.127) | Covered by sketch 1 | — |
| Spirit | Pagoda | An eastern temple | skip | Culture doesn't fit the four (`docs/worldgen.md`, Cultures) | — | — |
| Spirit | Stargazer tower | An astronomer's tower | covered | Starfall Observatory (`docs/worldgen.md` l.483) | None | — |
| Spirit | Fisherman's camp | Meet the fisher at the shore | partial | Angler townsfolk (`data/exile_frontier/exile/townsfolk/angler.json`) | None | — |
| Spirit | Briar shrines | Small nature shrines | covered | Wayside shrine (`docs/worldgen.md` l.514) | None | — |
| Starlight River | Desert glass temple | Solve the temple's puzzle to reach its boss | partial | Reliquary (`ReliquaryBuilder.java`) | Sketch 1 | Wilderness |
| Starlight River | Ice temple | A puzzle temple in the snow | gap | Trapper's Lodge is a cabin (`docs/worldgen.md`) | Lean: the planned Hardlands Tuning tower (`worldgen.md` l.495) carries a bell-order puzzle to its chest. No new structure | Wilderness |
| Starlight River | Overgrowth temple | A vine-choked temple | partial | YUNG jungle temple adopted as Overgrown Reliquary (`adopted.json`) | None | — |
| Starlight River | Puzzle shrines | Small shrines that test one idea | partial | Terramity Trial Spire, keys, padlock and keyhole, "to port" S5 (`mods/terramity/FORK.md`) | Port it; it is the pack's other "key from elsewhere" structure | Terramity port |
| Exxo Avalon | Hell castle | A fortress keep in hell | covered | Incendium Forbidden Castle, Act 6 (`bosses.csv` l.86); YUNG's fortresses (`bosses.csv` l.133) | None | — |
| Secrets of the Shadows | Great pyramid and its curse | A tomb that curses you until you clear it | partial | YUNG's Better Desert Temples applies mining fatigue until cleared (`pack-run/server/config/betterdeserttemples-neoforge-1_21.toml`), but the temple is switched off | Sketch 1 | Wilderness |
| Secrets of the Shadows | Planetarium | A star dome | covered | Meridian Observatory (`aether.csv` l.525); Orrery landmark planned (`worldgen.md`) | None | — |
| Redemption | Crypts | Clear undead catacombs | covered | Iron's catacombs (`magic.csv` l.270), Undergarden catacombs (`docs/progression/ledger/undergarden.csv` l.169), Eternal Nether catacomb (`nether.csv` l.22) | None | — |
| Redemption | The lab | A sealed lab with security and a boss | partial | Incendium ruined lab (`bosses.csv` l.82); Terramity's infested lab cut (`FORK.md`) | The hangar power room above | Frontier |
| Redemption | Portals | Space that doesn't add up | covered (designed) | The Fold, #681 (`docs/inspiration/2026-11-29-portal-dungeon.md`); impossible rooms #293 | None | Frontier |
| Polarities | Limestone and salt caves | Stone-themed caves with their own hazards | partial | Sinkwater Karst, Saltcrust Flats (`docs/biomes.md` l.49-50) | None | — |
| Terramity | Chthonic dungeon and cathedral | A deep dungeon with its own roster | partial | "To port", S7 (`mods/terramity/FORK.md`) | Act and ring when ported; watch that it doesn't make a second Foundry | Terramity port |

## Sketch 1: the pyramid

**Name and place.** A working name, the **Muffle** (each copy gets an Artificer name through `adopted.json`, "The
Muffle of %s"). Act 3 to 4, Frontier ring, in desert and Stormglass Erg (`docs/biomes.md`: the stormy dune sea, where
lightning strikes more often; the tuning spire on the cap draws it). Two copies per ring.

**Who sealed it.** It touches three threads (`docs/inspiration/2026-11-29-story-acts-0-10.md`):
- **The order** built it. A star came down in the desert and kept ringing. Before the order learned silence from the
  deep city (Act 6), it tried to smother the ring: stone and sand piled over the star, and the traps were set to keep
  people from digging it out. The cap's lightning rod drains its ring into the sky. It is a first, clumsy try at the
  silence the Warden's city teaches later, so Act 6 reads back onto it.
- **The Starwatch** charted the fall. The tomb's puzzle is a star chart: the right stars (from a chart page found in
  a Starwatch landmark, or by reading the night sky) open the deep door.
- **The Hollowed** tried to dig the star out "to give it back" (their creed). Their dead lie in the trap galleries
  with creed lines scratched on the walls, and their tunnel is a second way in.

**Layout** (top down):
1. **The cap.** A stepped sandstone pyramid half in the dunes, verdigris spire (the Reliquary's look, reused).
2. **The shaft.** One long sloped corridor down, Terraria's single shaft: YUNG's main entrance hall and `slopes` pool.
3. **Trap galleries,** each one trap: YUNG's crushing corridor, drowning trap, parkour pit, water maze and wipeout
   rooms (all in `hall_room`), plus three of ours: the sand-fall gallery, the dart hall and the spike pit.
4. **The puzzle.** YUNG's `main_puzzle` pool (seven `puzzle_big` variants) gates the tomb. Its exact mechanics are a
   boot check (#632); the star-chart door is our addition on its last piece.
5. **The Hollowed tunnel.** A crude side tunnel from a collapsed dune into the middle gallery: the stealth or dig
   road, which skips two trap rooms but runs through a husk nest.
6. **The deep chamber.** The muffled star in a cradle of sand and lead, four chests. No guardian (Ian). Below it a sandfall
   pit drops into a cave: the underground-desert beat, and the way out.

**Traps, all readable before they fire** (Ian's boss rule, extended to traps: fair as the player sees it):

| Trap | Trigger | Tell | Answers (any that meets the condition) |
| --- | --- | --- | --- |
| Trap turret, darts | stone pressure plate, or its sight cone | A brass muzzle at ankle height; a click and a puff of dust about 10 ticks before it fires | Step round it, block its line, take it on a shield, or dig round and empty its hidden ammo store |
| Trap turret, flame (a later launcher) | tripwire | The string shows; soot streaks under the muzzle | Cut the string, fire resistance, a bucket, empty its store |
| Sand fall | plate | Vanilla falling-dust particles drift from the sand overhead | Don't stand under it, prop the ceiling, run |
| Spike pit | cracked sandstone floor | Cracked tiles in a line; a hollow step sound | Jump, bridge, slow fall; pointed dripstone points up at the bottom |
| Crushing corridor (YUNG) | timed | Grinding sound, scrape marks | Time the gap |
| Drowning room (YUNG) | timed | Water channels in the walls | Breath, speed, blocks |
| Plate TNT (the Reliquary's) | plate | Gunpowder grit around the plate | Mine the charge first, or set it off from range |

Damage is a share of the act's health band, so no trap one-shots a player who stepped in at the right act.

**Loot.** The YUNG chests are already remapped to act materials and coins
(`datapacks/exile-progression/data/betterdeserttemples/loot_table/chests/*.json`), held to the ring by
`structure_loot.py`. What only the pyramid gives: the deep chamber **always** holds one movement accessory from the
Artifacts set (Cloud in a Bottle, Helium Flamingo, Aqua-Dashers, Bunny Hoppers; all Act 2 rows in `accessories.csv`).
That's Terraria's sandstorm-bottle and flying-carpet role. It also holds a Spirit Orb and a Starwatch chart page. No
vanilla gear. YUNG's own tables carry a golden sword, diamond horse armour and emeralds; the remap must keep them out.

**No guardian** (Ian, 2026-11-30). The traps and the star chart are the whole challenge. (The sketch had a small
off-ladder guardian, "tip the scales": a warden on a balance, beaten by loading the far pan. It is not kept.)

**Build path (Ian's choice: retheme YUNG's, keep the Reliquary).**
1. Turn the set back on: undo the frequency-0 override in Exile Wilderness data. Give it a ring floor (biome tag
   or `data/exile_wilderness/rings/structures.json`) and an `adopted.json` entry for name, title and map record.
   Change the `bosses.csv` rows 125-126 from `cut` to `loot`.
2. A Lithostitched processor addition on `betterdeserttemples:main`: swap its concrete and wool accents and banners
   to the ruin palette (verdigris, cut copper, the `ruin` decor palette's roles), and swap any block the ledger cuts.
3. Add three pieces to its pools (sand-fall gallery, Hollowed tunnel, star chamber) as NBT in exile-wilderness,
   through Lithostitched's pool additions (check its modifier list in the boot). Its `mobs/pharaoh` element is dropped (no
   guardian); husks get a Systema name. A processor swaps the templates' dispensers for trap turrets (#1197).
4. The Reliquary stays as the small tomb (brush the drift, beat one plate). Its verb is different, so the two count
   as two roads under the many-roads principle, not a duplicate.
- **Alternative:** grow `ReliquaryBuilder` (151 lines) in code into the full pyramid. That gives full control and
  our own look, but means hand-building fifteen or so rooms that YUNG has already made, as jigsaw pieces with variety.

## Sketch 2: making the Sunken Foundry read as a dungeon

**Built 2026-12-01 (Ian: "the top layer doesn't look very dungeonesque", then "both, but also the cryochamber,
and the descent").** The top of the Foundry now reads as a dungeon: the Wake Hall is a barrow half sunk in earth,
its pods in arched bays under soul flames (`WakeHall.java`); the stair is a catacomb well with burial niches,
barred slots onto sealed cells, and light in pools (`FoundryStair.java`); the Archive is a vaulted crypt library,
a nave between arcades, shelf-stack aisles with carrels, and a cell block round the Archivist
(`FoundryArchive.java`); the labyrinth's top layer is the Keeper's prison: lined walls, ribbed corridors, and the
cells, ossuary, archive-stacks and warders' kinds below, candle-lit (`LabyrinthCarver.line`, `LabyrinthRooms`).
Both builder classes were split under 600 lines on the way. Still open under #1198: long and sloping halls, the
atrium, traps, the portcullis, rosters by room kind, Lootr chests, and the deeper layers.

The goal: the Keeper's Hall already reads well. The labyrinth should read as a prison and catacomb built
by the order's crew, with long halls and drops, not as a mine.

**Palette** (`FoundryPalette.java`).
- Give walls a face. Carve each room and passage one block wider, then line it: a plinth course of cut or polished
  stone, brick field above, a chiseled band at head height, shingles or tiles on the ceiling. Use the blocks already
  registered and never placed: mossy Foundry and Forge bricks (damp on layers 2-3), cobbled (rubble at collapses),
  `foundry_pillar` and `forge_pillar` for pilasters (now polished stone), shingles for vault ceilings.
- Swap vanilla deepslate and blackstone stairs for our Foundry brick and tile stairs, slabs and walls. They are in the
  `foundry_stone` tag, so steps and cornices become as hard as the walls.
- Dungeon set dressing, per room kind below: iron bars, chains, skulls and bone blocks, candles, bookshelves and
  chiseled bookshelves, banners in an Artificer pattern. All are `keep` in `docs/progression/ledger/vanilla.csv`.
  Decor-mod pieces (sconces, urns, book piles) come through a `foundry` decor palette. That needs #602's step 1
  (palettes in Exile Core). **Done 2026-12-02**: `DecorPalettes` is Exile Core's `world/decor`, the palettes are
  `exile/decor_palettes/foundry_*.json` and rooms take a purpose each (`FoundrySuite`, `FoundryFurnish`).

**Room kinds** (new `FoundryLabyrinth.Kind` values, chosen in `pickKind`; a room gets its kind from the story, not
at random):
- **Cells** (layers 0-1): a block of 3x3 cells behind iron bars along one wall, chains, a bucket, a skull. Story: the
  Keeper holds the Archivist "to his books" (`06-foundry-keeper.md`). These are where it held crew who stopped
  working. Spawns are biased to skeletons here.
- **Cistern** (layers 1-2): a half-flooded room under the Keeper's Hall, the tanks that feed its sluices. Drowned spawn
  here; the water is finite.
- **Ossuary** (layer 2): bone-block niches, skulls on ledges, candle clusters. The crew's dead.
- **Archive stacks** (any layer, rare): shelves, one lectern book (a lore book or a treatise), a Ledger Wraith (#56)
  spawn bias. Pays off "the order's books in the Foundry's cinder vaults" (story table, Act 5).
- **Pattern store** in place of an armoury (rule 6: no vanilla gear): casting racks holding one prefab plan
  (`exile_tinkers/prefab_plans/`) or a legendary on a stand.
- **Vaults** stay behind Cast Locks. Add the deep tier whose lock takes a biome key (acts 5-9), so the maze is
  revisited.
- Thin out plain rooms (38% now) and workshop dressing to layer 0 only.

**Corridors** (`passage`, `candidates`, `link`).
- **Long halls:** let a link skip a solid lattice point, so a hall runs 20 to 30 blocks straight. 5 wide and 6 high,
  pilasters every 4 blocks, banners between them. One or two per layer.
- **Sloping halls:** a straight version of the stair gallery, one block down every two, so some layer changes are long
  ramps you can see down.
- **Atrium:** one shaft per maze through 2 or 3 layers with balconies on each, chains hanging the full height. This
  is the multi-level drop that Terraria's dungeon is known for.
- Keep 3-wide bends for the rest, so the maze still twists.

**Lighting.** Take the guaranteed centre lantern out of plain rooms. Light by kind: candles in ossuaries and archives,
lava glow through floor grates on forge layers, soul lanterns rarely on the deep layer. Long halls get lanterns every
8 blocks, with dark gaps between. Candle clusters double as spawn anchors (Terraria's water candle):
`FoundrySpawns` prefers a dark cell within 12 blocks of one. Light then tells you where monsters come from.

**Traps** (the same trap turrets as the pyramid; Call 5):
- Plate-and-turret halls: trap turrets in long halls, on stone pressure plates that sit on chiseled tiles, each fed
  from an ammo store behind the wall that a player can dig to and empty.
- Spike pits: a cracked-tile floor over a pit of upward pointed dripstone (vanilla, kept). A new `PIT` kind beside
  the existing `COLLAPSE`.
- Steam vents on forge layers, if the fumarole vent block from `docs/biomes.md` is built (it puffs steam on a timer you
  can see).
- The Rivet Sentry from #56 is the mob version of the trap turret: one look, two forms.

**Denizens.** #56's roster goes in through the existing data (`foundry_spawns/<level>.json`). Add a level key per
room kind (cells, ossuary, archive) and per act for the deep layers (`deep_act8` after the Second Starfall). That
needs one code change in `FoundrySpawns`: look up the room kind at the spawn spot (the room map is already built at
layout time; save it in `FoundryData`).

**The gate beat.** Swap the opaque Keeper's Seal plug under the Keeper's Hall for a portcullis: the same
`FoundryBarrierBlock` in `KEEPER_SEAL` mode with an iron-bars model and no occlusion. From the stair you see the
entry hall and the first long hall, lit cold blue, before you can go in. The Archivist's night line stays the summon.

**Loot.** `FoundryBuilder.chest` places a Lootr chest when Lootr is installed (`lootr:lootr_chest`, with a vanilla
fallback), so every player gets their own roll in the one structure everyone starts in. Vaults add one Spirit Orb.

**What it touches.** `FoundryPalette.java` (mixes, stairs), `FoundryLabyrinth.java` (kinds, links, dressing; split
first into layout, passages and rooms, each under 600 lines, per #602), `FoundryBuilder.java` (chest, seal),
`FoundrySpawns.java` and `FoundryData.java` (room-kind lookup), `foundry_spawns/*.json`, the loot tables, a
`foundry` decor palette. GameTests to extend: `FoundryLabyrinthGameTest` (seed 320, minimum rooms),
`FoundryGameTest`. The maze is built once per world, so only new worlds get the change.

## Thin spots, ranked

1. **The pyramid has no trap gallery.** The Reliquary is one hall, a ladder and one plate, and the one trap-filled
   pyramid in the pack (YUNG's) is switched off (`bosses.csv` l.125). Sketch 1.
2. **The Foundry maze reads as a mine.** Solid-cast walls, 5-9 block boxes, 3x4 tubes, workshop props, even lighting.
   Half its stone family is never placed. Sketch 2.
3. **Trap primitives are thin across the pack.** Dispenser and piston are cut for Create (`vanilla.csv` l.342, 347),
   and Supplementaries' redstone blocks are off (`pack/config/supplementaries-common.toml`). The pyramid, the
   Foundry, the jungle temple's swaps and the hangars all need one shared answer: the turret core's trap mode (Call 5, #1197).
4. **Foundry denizens are vanilla stand-ins** (#56 open). The labyrinth won't feel like its own place until they land.
5. **Foundry chests are shared vanilla chests** in the structure every player starts in, though Lootr is in the pack.
6. **"Key from elsewhere" structures are designed, not built.** The Foundry's Cast Lock vaults (as designed; the ring vaults, #1179, were not kept), the Terramity Trial
   Spire (S5), the hangar keys (Act 9). The verb exists only as the Cast Key, found in the Foundry itself.
7. **Nothing changes in the Foundry after the Second Starfall.** Terraria's dungeon gets new monsters after Plantera.
   One roster file per act fixes it.
8. ~~**No sky chest before the Aether.**~~ Closed 2026-12-01: the Welkin's major floating islands hold the sky chest,
   and minor islands float in the overworld's sky (`docs/welkin.md`, "Floating islands").

## Calls for Ian (ruled 2026-11-30)

1. **How to build the pyramid.** Ruled: **(a)**, turn YUNG's Better Desert Temples back on, retheme it with processors
   and three pieces of ours, and keep the Reliquary as the small tomb. (b) was growing the Reliquary in code; (c) the
   Reliquary as the cap over YUNG's rooms.
2. **A guardian in the pyramid?** Ruled: **none**. The traps and the puzzle are the challenge.
3. **How far the Foundry rework goes.** Ruled: **(b)**, the dressing and the layout (long halls, sloping halls, one
   atrium). Only new worlds get it.
4. **Lootr chests in the Foundry** (per-player loot): **yes** (the default, with (b)).
5. **Dart traps.** Ruled, Ian's own option: **"Use our turret system from base defence?"** The turret core
   (`exile_core/defense/TurretBlockEntity`, `Turrets` in exile-rules) gets a **trap mode**, set only by structure
   templates. It targets players in its cone or on a plate signal in place of `Enemy` mobs, gives a click and a puff
   of dust about 10 ticks before it fires, draws from a hidden ammo store behind the wall (finite, and emptied by a
   player who digs round to it), and drops nothing. Darts are tipped arrows on the arrow launcher; flame and bolts can
   come later as launchers. A processor swaps YUNG's and Terramity's dispensers for trap turrets, so the dispenser stays
   cut and wiring (#22) never has to drive placed redstone (#1197).
