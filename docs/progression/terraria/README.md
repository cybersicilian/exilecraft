# Terraria and its biggest mods: the audit (30 Nov 2026)

Ian, 2026-11-30: "Let's exhaustively audit Terraria (and its biggest mods) content, and figure out how we can fit that
into our progression and narrative."

This page is the audit's summary. It covers the finding, how Terraria's arc lines up with our eleven acts, what the
story can borrow, the ranked build list with its issues, the calls for Ian and what other lanes should know. The detail
is in five slices, one row per boss, biome, event, item family, NPC or mechanic. Wave 2 (4 Dec 2026, § Wave 2 below)
adds four item-level slices. (Wave 1's town slice had three stale rows, corrected on 4 Dec: paint, slopes, the
extractinator.) Each row says what verb the thing
gives the player, whether the pack already gives that verb (with the file that shows it), and what we would change if
it doesn't.

| Slice | What it covers | Rows | Covered | Partial | Gap | Skip |
| --- | --- | --- | --- | --- | --- | --- |
| [bosses.md](bosses.md) | Every boss and miniboss, summons, gating, relics, boss rush and modes | 94 | 60 | 11 | 7 | 16 |
| [world-and-events.md](world-and-events.md) | Biomes, mini-biomes, worldgen, world spread, events, moons, weather, sky | 90 | 40 | 32 | 8 | 10 |
| [player-power.md](player-power.md) | Classes, weapon forms, armor, reforging, accessories, permanent upgrades, potions, mounts | 107 | 79 | 10 | 4 | 14 |
| [town-and-collecting.md](town-and-collecting.md) | Town NPCs, happiness, travel, money, building, wiring, bestiary, critters, fishing, loot | 108 | 51 | 24 | 12 | 21 |
| [structures.md](structures.md) | The dungeon, the pyramid, the temple, cabins, islands, shrines, the mods' set pieces (Ian's follow-up) | 58 | 25 | 24 | 6 | 3 |
| [enemies.md](enemies.md) (wave 2) | Every enemy, by biome and by behaviour; banners, statues, rare and gilded spawns, Hardmode variants | 77 | 46 | 22 | 4 | 5 |
| [building-and-tools.md](building-and-tools.md) (wave 2) | Tools, hooks, liquids, light, blocks, furniture, crafting stations, ores, bars, decor | 108 | 67 | 18 | 2 | 21 |
| [consumables-and-growing.md](consumables-and-growing.md) (wave 2) | Potions, flasks, food, herbs and planting, ammo kinds, fishing catches, critters | 85 | 47 | 20 | 12 | 6 |
| [gear-and-worlds.md](gear-and-worlds.md) (wave 2) | Accessory trees, armour sets, mounts, pets, carts; seeds, modes, death, luck, shimmer, loadouts | 85 | 57 | 11 | 4 | 13 |
| **All** | | **812** | **472** | **172** | **59** | **109** |

**Sources.** The sources are Terraria 1.4.4; Calamity, Thorium, Spirit, Starlight River, Exxo Avalon, Mod of
Redemption, Secrets of the Shadows, Polarities, The Stars Above, Infernum and Fargo's; and the QoL mods (Magic Storage,
Census, Boss Checklist, Recipe Browser, Wikithis, the Alchemist NPC). As everywhere in the pack, **we take verbs and
shapes, never names, characters, art, music or exact designs** (`docs/handoff/memory/terraria-track.md`). Earlier waves
are not repeated: the genre itself (summoned bosses, biomes, residents, accessories, fishing), Calamity's and Thorium's
structure (Afterlight, the Recurrence, Resonance modes, Rogue, Healer and Bard; design doc § "Calamity and Thorium
scale"), Terraria's late-game shapes in [acts 5 onward](../../inspiration/2026-11-29-acts-5-onward.md), and Part 8 of
[games and mods](../../inspiration/2026-11-29-games-and-mods.md).

## The finding

The pack already has most of Terraria. About three in four rows are covered or partly covered, often by something
built. Count is not the problem either: besides the 22 rungs the pack has about 70 side fights, and Act 5 alone has
about 20. What is missing are **verbs no system teaches yet**:

- **A boss you fish up, a boss that runs from you.** Terraria's ocean boss and alien probe teach lessons no fight of
  ours does. (A boss won by talking, the cultists' shape, was weighed and not kept: Ian, 2026-11-30.)
- **A place that changes how you breathe.** Calamity's abyss drains breath by depth and darkness, and we have no
  place-based hazard at all. The cause is one missing hook: Exile Core's exposure model can only dose from a block
  nearby, broken or used, never from *where you are* (#1169).
- **A spreading front you contain.** The Dissonance is the pack's spreading hazard, but it isn't built (#13), and its
  design has only one answer, the Harmonizer.
- **Events that end on a boss, and a challenge night you choose.** None of our invasions ends on a boss, and there is
  no repeatable, escalating night like Terraria's two holiday moons.
- **Carried knowledge.** Terraria's info accessories work from your pocket. Ours read out only while held.
- **Town reasons:** bounties on rare creatures and bestiary completion that pays. (Locked vaults and wake points at
  town pylons were weighed and not kept.)
- **Set pieces:** a trap-filled pyramid, and a Sunken Foundry that reads as a dungeon (Ian's follow-up; § Structures).

Almost everything else either fits a system we have or is skipped for a stated reason. The skips are mostly stat-only
items (rule 2), duplication and infinite resources before Act 7 (rule 5), a second currency or second meter (rule 1),
or something already done another way.

## How Terraria's arc lines up with our eleven acts

Terraria has three phases: before Hardmode, Hardmode, and after the Moon Lord. Calamity and Thorium add bosses before
Hardmode, fill Hardmode out, and Calamity adds a long tier after the Moon Lord. Our Hardmode switch is the Ender Dragon,
so everything Terraria does before Hardmode is spread across Acts 0 to 7, the longest stretch of our game. (The Dragon
falls at Act 8 and breaks the Seal, and Act 9 opens with the Second Starfall; the story doc puts the first meteors in
Act 8's sky, while the README's act table opens Act 9 with them. Both read the same way.) Terraria's Wall of Flesh has
two jobs, and we split them. The boss of the underworld is the Slag Regent (Act 5, in the Nether). The switch that
changes the world is the Dragon.

| Terraria's beat | What it does | Calamity and Thorium add | Ours | Act |
| --- | --- | --- | --- | --- |
| Spawn, the Guide, copper gear | Survive; your first house brings your first resident | | Landfall: the Wake Hall pods, cold camps, the first lead | 0 |
| First summon at night (the slime king, the eye) | Use a summon at night; learn to dodge | A boss for each starting biome | The Tolling Ring, at night with the Cracked Tuning Fork; the Ooze Regent (1b) | 1 |
| The world-evil boss after three orbs or hearts | Go into the spreading evil and break its hearts | A boss for each evil, and the desert worm | The Splinter Matriarch: three Discord Hearts in the Dissonance | 2 |
| The jungle hive queen (optional) | Find a hive and wake it | | The Thrummother (side; its sites are an act late: #53) | 2 |
| The dungeon's guardian | Beat the guardian to open the dungeon | | The Foundry Keeper opens the Sunken Foundry | 4 |
| The underworld boss | The last boss before Hardmode | Brimstone, the underworld rework | The Slag Regent in the Nether; the Gale Orrery in the sky | 5 |
| | | More bosses before Hardmode | The Warden, the Wither, and pinned mods' bosses (Mowzie's, Twilight Forest, Goety, Iron's) | 5 to 7 |
| The cultist at the dungeon door | Faithful who serve the end | | None: the Wither stays the Hollowed's boss (Ian, 2026-11-30: #1163 not kept) | 7 |
| Hardmode: the world changes, new ores appear | The world gets harder and richer | Calamity's astral meteor | The Seal breaks; the Second Starfall, the Starwake against the Dissonance, ore around meteors | 8 to 9 |
| The ocean boss fished up with bait | Fish the boss up | Calamity's sea serpents and sea duke | **A boss catch** for the water bosses we have (new, #1165) | 4 to 5 |
| The gel queen of the Hallow | Optional | | The Gleam Consort (side) | 9 |
| The three mechanical bosses, any order | Three engines, any order, souls as summon parts | Calamity's engineer behind them | The Sapper Leviathan, the Crane Foreman, the Iron Harrier, from Resonant motes | 9 |
| The jungle flower, then the temple and its key | A boss opens a sealed temple | | The war-engine hangars, sealed until a hangar key is cast | 9 |
| The alien probe and its invasion | Catch the scout before it calls the rest | Thorium's star scout | **The Surveyor** on the Moon (new, #1164) | 9 |
| Four celestial pillars, shields dropped by kills | Four elemental towers, then fragments | Thorium's three elemental gods | The four Reaches, each citadel shielded until its mid-boss falls; four keys | 10 |
| The Moon Lord | The final boss | | The Hollow Star in the Dark Realm | 10 |
| | | Calamity's gods after the final boss, its boss rush, its modes | Afterlight (three Echoes, the Archon), the Recurrence, Resonance modes | 10 |

Two numbers check the proportions. Terraria's Hardmode holds about ten bosses, and our Acts 8 to 10 hold about ten
(the Dragon, three war engines, the Gleam Consort, four Reach bosses, the Hollow Star). Calamity's tier after the final
boss has about fifteen and ours has four, which is short on purpose (lean, and the boss brief's length rule). The thin
acts are Act 2, whose side boss sits in the wrong ring, and Act 9, where the Moon has no fight
([bosses.md](bosses.md) § "How thick the ladder already is").

## Narrative fit

Terraria tells its story in fragments: a line from the Guide, the warning when the world changes, and Calamity's lore
items (one per boss, read once it falls). We already tell ours the same way, through leads, books, the bestiary,
residents' greetings and the Pod Log (one entry per rung). So the delivery already matches, and what we can borrow is
the *beats*:

| Terraria or mod beat | What it means there | Our thread | What we do |
| --- | --- | --- | --- |
| The cultists at the dungeon door work to bring the final boss | People who worship the end | **The Hollowed** | Raiders in Acts 1 to 6, defectors from Act 7, as the story doc writes it. Their climax is the Wither they built, and after it the defectors who move in, with no fight of their own (a Hollowed boss, #1163, was not kept) |
| A message announces each world change | The world tells you something changed | The sky (each act's row in the story doc) | The sky does it, without words. At most a one-line notice in the Ledger's voice at the three world changes (the Starfall nights begin, the Seal breaks, the stars come back) |
| Calamity's engineer built the mechanical bosses and talks through lab terminals | An absent maker who left war machines and logs | **The order**, the Archon | Already ours: the hangar logs at Act 9 and the Pod Log. Borrow the terminal: each hangar's log is a lectern that the war engine's death unlocks, in the Archon's voice (data on the lore-book format, #45) |
| The alien probe flees to call its fleet | The world's watchers report you | **The Starwatch** | **The Surveyor** (#1164): the astronomers' instruments still report the Second Starfall to no one, and the first report in centuries is about you |
| Calamity's witch turns on her master and moves in | An enemy changes sides | The Hollowed defectors | Already designed (#557): after the Wither falls, some Hollowed stop believing and move in |
| The Dryad reports how far the evil has spread | Someone measures the world for you | The Starwatch, the Dissonance | The Astronomer or a survey post reads out the world's Dissonance share, a measurement the Harmonizer work already makes |
| The gods you fight were once good | Bosses are fallen guardians | **The Reaches** | Already ours: each Reach boss is its star's keeper gone sour |
| The evil spreads, the Hallow fights it, and you purify | The land itself is a front | **The Hollow Star** | Already ours from Act 8 (the Starwake). Before that, the Dissonance is something you *contain* (#13 comment) |
| The pumpkin and frost moons, called on purpose | A night you choose, at your risk | **Spine 1**: the order rang the stars down with bells | **The Long Toll** (#1171): ring a great bell at night and what the Star sends comes in climbing waves |
| Fallen stars at night, the meteor | The sky gives, if you're quick | **Starfall** | Starfall nights and their craters (#952): race to the crater while it is hot |
| The bestiary and the Zoologist | Knowing the world is its own goal | Bestiary, Systema names | Prestige opens the Zoologist's wares (#1178) |
| The ocean abyss | The deep is the end of the map | **The order** hid resonators where water deadens a ring | **The Deep** (#1170): the first hint of the Warden's lesson (the Star finds Resonance by its ring) |

## Problems, not keys

The pack's principles ([README § Principles](../README.md), "Open problems, not prescribed answers") ask for a
problem to test a condition, not an item. Terraria gates almost everything with an item: a summon, a key, a happy
NPC. Where its shapes come in, they become conditions:

| Terraria's key | Our condition | Issue |
| --- | --- | --- |
| A summon item calls the challenge moon | "A toll loud enough at night" at a place: any loud enough source calls it | #1171 |
| Bait and a biome summon the ocean boss | Lure, water body, depth and moon together; any lure that meets them works | #1165 |
| The probe escapes | A live transmitter reaches a live dish; jam, break, kill or block it | #1164 |
| Abyss gear | Breath, pressure and light at a depth; anything that brings air or light down answers it | #1170 |
| A dart trap's arrow | A trap turret reads as a turret: it fires after a tell at whoever is in its cone, from a hidden store; dodge the tell, block its line or empty its store | #1197 |
| Bounty proof is the kill | Proof of the species: a kill, a sketch, a print or a jarred specimen | #1177 |

## Structures: the pyramid and the dungeon

Ian, 2026-11-30, after the first four slices: "specific Terraria structures should analogue here - I'd like a pyramid,
for example, that is trap filled and has loot. The dungeon also should look more dungeon like." The fifth slice,
[structures.md](structures.md), maps about 55 set pieces from Terraria and the mods. Most are covered by structure mods
in the pack (YUNG's, Dungeons and Taverns, Alex's Caves, Incendium, Twilight Forest, the Aether, Explorify). Two
earlier "covered" rows were wrong, and are now partial:

- **The pyramid.** Ours, the Reliquary, is one hall, a ladder, four chests and one plate over TNT. The pack's one
  trap-filled pyramid, YUNG's Better Desert Temples, is switched off (`ledger/bosses.csv`, frequency 0), though its
  loot is already remapped to act materials. Sketch 1 turns it back on in the Frontier deserts and the Stormglass
  Erg (Acts 3 to 4) and gives it our story: the order buried a still-ringing fallen star under the sand to muffle it
  from the Hollow Star. The Starwatch's star chart is the puzzle that opens the deep chamber, and dead Hollowed
  robbers left a dig tunnel as a second way in. Seven traps, each with a tell before it fires. The deep chamber always
  holds one movement accessory. No guardian (#1196).
- **The dungeon.** The Sunken Foundry reads as a mine or a factory. It is cast as one solid block and carved into 5 to
  9 block rooms, with 3 by 4 tubes that bend once. Every room has workshop props and one lantern. The monsters are
  vanilla stand-ins (#56), and the chests are shared vanilla ones although Lootr is in the pack. Half the Foundry stone
  family (mossy, cobbled, pillar, shingle) and our stairs are registered but never placed. Sketch 2 has a palette that
  uses them, plus bars, chains, banners and candles. It adds room kinds: cells, a cistern, an ossuary, archive stacks,
  a pattern store and the Cast Lock vaults. It adds long halls, sloping halls and one atrium; lighting by room kind;
  plate traps and spike pits; monster rosters by room and by act (new ones after the Second Starfall, as Terraria's
  dungeon changes after its jungle boss); a see-through portcullis at the Keeper's gate; and per-player chests (#1198).
- **Traps are turrets.** The dispenser and piston are cut for Create, and Supplementaries' redstone blocks are off.
  Ian's answer: our base-defence turrets. The turret core gets a trap mode: it targets players in its cone after a
  tell and draws from a hidden ammo store, which a player can dig round to and empty (#1197).

Ian ruled: retheme YUNG's with no guardian; rework the Foundry's dressing and layout; per-player chests; trap turrets.

## The build list

The ranked gaps from all five slices, merged and deduplicated. *State* is Ian's ruling of 2026-11-30 (*kept* or
*not kept*) or, where there was no call, *default* (the slice's recommendation, applied).

| # | What | Act | The verb | Size | Owner | Issue | State |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Place-based exposure trigger (AREA) | all | A dose from where you are, not what is near | S | Core | #1169 | default (the enabler for 2, 7 and the designed ash air, smog and muffling) |
| 2 | The Deep | 5 | Bring air and light down, or build them there | M | Core, Frontier | #1170 | kept |
| 3 | The Cairn-Speaker | 7 | Win its congregation | M | Frontier | #1163 | not kept (#1163 closed; the Wither stays theirs) |
| 4 | Contain the Dissonance by contact | 2, 8 | Decide where the sour ground stops | S | Frontier | #13 (comment) | kept |
| 5 | Invasion leaders become barred minibosses | 4, 5, 7, 8 | Each event ends on its leader's verb | S | Legends, Frontier | #1166 | default |
| 6 | The Thrummother gets Settling-ring sites | 2 | (unchanged: read her dance) | S | Frontier | #53 (comment) | default |
| 7 | The Long Toll | 6, 7 | Choose the night and how deep to hold | M | Legends | #1171 | kept |
| 8 | The Surveyor | 9 | Run it down before it reports | M | Frontier | #1164 | kept |
| 9 | A boss catch | 4, 5 | Fish the boss up | S | Tide, Frontier | #1165 | kept (the three water bosses) |
| 10 | Rare-creature bounties | 1+ | Hunt or record one named rare creature | S-M | Legends | #1177 | kept |
| 11 | Museum prestige opens shops | 2+ | Completion pays | S | Commons | #1178 | default |
| 12 | Carried instruments feed the HUD; an instrument case | 1 to 6 | Carry once, read always | S-M | Core | #1174 | kept |
| 13 | Sealed archive vaults that answer a condition | 3 to 6 | Open it by tuning, power or force | M | Wilderness | #1179 | not kept (#1179 closed; the Foundry's Cast Locks stay as designed) |
| 14 | The Wreckers, the Backlash, the Sour Moon, sour rain | 2 to 7 | Wall the shore; guard a working machine; a sour night; a dosing storm | S each | Legends, Core | #1172 | kept (the Wreckers and the Sour Moon) |
| 15 | Charge cells as a third ammo kind | 3, 7 | Arm from your grid | M | Tinkers, Core | #1173 | kept (cells only; the powered tools and armour cut stands) |
| 16 | Relay pylons as wake points; Recall may step to them | 4, 5 | Wake where the town is happy | M | Commons | #1180 | not kept (#1180 closed; #29 stands) |
| 17 | Lineage at the Starforge | 10 | One tool that remembers every keeper | M | Tinkers | #1175 | kept |
| 18 | Worn flask, hearts fitted at the pod, a fed fairy | 1 to 10 | Small conveniences with a story | S each | Core | #1176 | kept (hearts at the pod); the rest default |
| 19 | Flail and yoyo on existing parts | 2 | Whirl and hurl; steer a tethered blade | S | Tinkers | #542 (comment) | default |
| 20 | The Hollow relic | all | Prove it in Hollow | S | Frontier | #1167 | not kept (#1167 closed) |
| 21 | Named quest fish of the day; regional crates | 0 to 5 | Catch today's fish; fish a region for its goods | S | Tide, Commons | #1182 | default |
| 22 | Terrarium room, festivals, town pets, underground trader, blade in the stone, biome music disks | 0 to 3 | Small town life and finds | S each | Core, Commons, Legends, Wilderness | #1181 | default; music becomes **biome music disks** (Ian's own option) |
| 23 | The Occultor and the Meridian share a verb | 7, 10 | (collision fix) | S | Frontier | #1168 | done: the Occultor now pins its shadow (2026-12-09) |
| 24 | Starfall nights: race to the hot crater | 1, 8 | Get there before it cools | M | Frontier | #952 (comment) | already planned |
| 25 | Wiring, lean first slice | 3 | Wire a signal to a door or a block | L | Core | #22 (comment) | already planned |
| 26 | The trap-filled pyramid | 3, 4 | Read each trap's tell; solve the star chart | M | Wilderness | #1196 | kept: retheme YUNG's, no guardian |
| 27 | The Sunken Foundry reads as a dungeon | 0 to 4 | Halls, cells, cisterns and vaults; traps; per-player chests; rosters by act | M-L | Frontier | #1198 | kept: dressing and layout, per-player chests |
| 28 | Trap mode for the turret core | all | Fire at players after a tell, from a hidden store (enabler for 26 and 27) | S | Core | #1197 | kept: the turret core's trap mode (Ian's idea) |

The tracker for all of them is #1183.

## Calls for Ian (ruled)

Ian ruled every call on 2026-11-30. The record is [DESIGN-CALLS.md](../DESIGN-CALLS.md) § "Terraria and its mods" and
#1183; *State* in the build list above follows it.

Smaller defaults, open to override: mob statues stay decor and Act 7's infinite mob drops come only from bestiary
data cores; no tax or charter dividend (rule 8, active play); no boss duo, hidden superboss, Rage meter,
ice boss or any new fight in Act 5, which is full.

## For other lanes

- **Bosses.** The Occultor and the Meridian collide (#1168). With the citadel mid-bosses, the bosses that work an
  arena device are past the six that [docs/bosses/README.md](../../bosses/README.md) calls the limit. The ledger has
  no rows for the drafted rungs yet, only the four built bosses ([bosses.md](bosses.md), findings F1 to F4).
- **Core.** The AREA trigger (#1169) unblocks hazards that are already designed, not only the new ones.
- **Frontier.** The Dissonance has no row in `problems.json` and no code (#13). It is the pack's spreading front from
  Act 2 and speeds up at Act 8, so it needs both.
- **Tinkers.** The class tool types (#542) are the largest real hole in player power. Every Terraria class verb the
  audit counts as covered by design waits on them.
- **Commons.** Museum prestige is counted, but nothing reads it yet (#1178). The coach stops promised in place of fast
  travel were never built ([town-and-collecting.md](town-and-collecting.md)).
- **Checked (2026-12-04).** Create's washing does not do the extractinator's job: washed gravel gives no ore
  (`families/create-core.md` line 41), so sifting stays out (rule 5).

## Wave 2: the content catalogue (4 Dec 2026)

Ian, 2026-12-04: "Let's go through all the content in Terraria and start seeing where we can fit it in, replicate it,
or otherwise adapt it in." Wave 1 worked by mechanic. Wave 2 goes item by item through Terraria 1.4.4's lists
(terraria.wiki.gg), grouping items that share one verb into one row so every enemy and item lands somewhere, and it
cites the pack file each mapping was read from. Four slices: [enemies.md](enemies.md),
[building-and-tools.md](building-and-tools.md), [consumables-and-growing.md](consumables-and-growing.md),
[gear-and-worlds.md](gear-and-worlds.md). 355 rows: 217 covered, 71 partial, 22 gaps, 45 skips.

### The finding

At item level the pack holds even more of Terraria than wave 1 counted. The alchemy roster's 177 effects answer
nearly every buff potion, imbue and healing tier; the seven keystone herbs match Terraria's seven; paint and its glow
and ghost coats are built; Terra Curio brought most of the accessory catalogue. The gaps are where content meets the
living world and where designed things were never built:

- **Places without enemies.** The Dissonance has no enemies (only the Splinter brood), the Welkin has no hostile, the
  Foundry still spawns vanilla stand-ins, and four mushroom mobs spawn by a retired biome. Starborn, the Act 8
  variant rule, is designed but not built.
- **Collecting does not feed anything yet.** Critters end at the bestiary (bait is a mixer recipe), cave fish share
  the sea's Act 5 gate, and seven Act 0 chemistry reagents and ten critter and plant reagents key no brew.
- **Terraria's names are in the pack.** Thirteen of our own accessory combinations (GPS, PDA, R.E.K. 3000, Goblin
  Tech, Hero Shield and others) and about fifteen kept Terra Curio and Artifacts items use Terraria's names, against
  this audit's own rule.
- **Small daily verbs:** block swap and rulers (Effortless Building is pinned, unfitted), a loadout swap, a one-life
  character, sinks as water, flames that drown.

### Ruled by Ian, 2026-12-04 (question cards)

Taken: the Dissonance gets a **trait rule plus one native mob** (not a new roster); the **sand-swimmer** is the sand
boss's young (one model, two sizes); **no new themed furniture** (Chipped and Create Deco carry themes; the 8 GB
heap); the first **hook stays at Agility 60**; **what burns where** as a place rule; **Effortless Building** fitted;
**critters are live bait**; **cave fishing at Fishing 10**; **all ~13 new brews**; **table effects to about twelve**;
**rename every Terraria name** (ours, Terra Curio's, Artifacts'); **kit swap at an armour stand**; a per-character
**one-life option**; **fairies with one sense per colour**. Not taken: the Sour Moon does **not** turn rabbits
hostile (critters stay safe every night), and **no gilded hostile** (gilding stays a collecting thing). Defaults with
no call: the DPS meter is kept as a gauge row (#1174), the Hollowed outrider (#2185).

### The build list, wave 2

| # | What | Act | The verb | Size | Owner | Issue |
| --- | --- | --- | --- | --- | --- | --- |
| 29 | No Terraria names in any shipped lang, with a check | all | (rule) | S | Core, pack | #2181 |
| 30 | Dissonant traits and the shardling; Starborn from the same table | 2, 8 | The same world, stranger and harder | M | Frontier, Core | #2182 (#13) |
| 31 | The Foundry roster by verb | 0-4, 8 | Walker, phaser, caster, key-carrier | S-M | Frontier | #56 (comment), #1198 |
| 32 | Mushroom kin, weather in spawn data, roosts that wake | 1-3 | The weather and the cave change what comes | S | Core, pack, Wilderness | #2184 |
| 33 | The sand-swimmer | 3-4 | Make it surface | M | Frontier | #2183 |
| 34 | Gale-riders in the Welkin | 5 | Fight a flier in open sky | M | Frontier | #557 (comment) |
| 35 | The Hollowed outrider | 1 | Catch the scout before it reports | S | Legends | #2185 |
| 36 | Live bait from critters; earthworms after rain | 0 | Bait the hook with what you caught | S-M | Core, Tide | #2188 |
| 37 | Cave water at Fishing 10, a sky catch, real fish as reagents | 1-5 | Fish the dark pools and the sky lakes | S | Core, Tide, Frontier | #2189 |
| 38 | About thirteen new brews, two imbues, salt wash, sinking draught, coated rounds, potted herbs | 0-5 | One verb per reagent | M | Core | #2190 |
| 39 | Table effects to about twelve | 1-2 | A dish's verb by cuisine | M | Core | #2191 |
| 40 | Effortless Building with a Construction cap | 0 | Swap and lay out blocks fast | S-M | pack, Core | #2186 |
| 41 | Sinks are water; flames drown under water and in the Deep | 0-5 | Bring the right light | S | Core | #2187 (#1170) |
| 42 | Actuated frame and the hidden door in wiring's first slice | 3 | Make a block passable on a signal | L | Core | #22 (comment) |
| 43 | Readouts as gauges, a compass, the DPS meter as a gauge | 1-6 | Carry once, read always | S-M | Core | #1174 (comment) |
| 44 | Kit swap at an armour stand | 0 | Swap a whole kit | S-M | Core | #2192 |
| 45 | One-pattern sleepers | 0 | One life | S-M | Core, Frontier | #2193 |
| 46 | Fairies: light and one sense per colour | 1 | A light that follows and notices | S | Terramity, Core | #1176 (comment) |
| 47 | Finish the eight designed prefab sets | 0-7 | (consistency) | M | Tinkers | #1007 (comment) |
| 48 | Accessories in loot by act | all | (the ladder as found) | S | Core, pack | #418 (comment) |
| 49 | Hands-free light waits on dynamic lights | 0 | Light with both hands free | S | pack | #567 (comment) |

Already tracked and only pointed to: gem pockets and gem critters (#1513, #1514), the dye vat as the paint station
(#1188). The tracker for wave 2 is #2194; the rulings are also in [DESIGN-CALLS.md](../DESIGN-CALLS.md) § "Terraria, wave 2".
