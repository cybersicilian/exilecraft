# Terraria audit, wave 2: enemies

Owners: **Frontier** (our biomes' mobs, the Dissonance, the Sunken Foundry, PartedMob), **Core** (mob levels,
variant rules, bestiary, gilding, spawn rules), **Legends** (invasions, moons, factions), **Wilderness** (cave and
surface biomes, wild creatures), **pack** (spawn config and data packs for mobs other mods already add).

**Count: 77 rows: 46 covered, 22 partial, 4 gap, 5 skip.** Only the Dissonance (Act 2) lacks enemies for most of the verbs Terraria teaches in that place.

Wave 1 (`README.md` and its five slices, 2026-11-30) stopped at categories. This slice goes down to every Terraria
1.4.4 enemy, from the wiki's enemy list (terraria.wiki.gg "Enemies": common, uncommon, underworld, dungeon, temple,
Hardmode, event and boss-servant groups). Each row groups enemies by place and by **behaviour verb**, and every enemy
falls in some row. Bosses, minibosses and whole events are in [bosses.md](bosses.md) and
[world-and-events.md](world-and-events.md): rows here only point at them. As everywhere, we take verbs and shapes,
never names, art or exact designs. Terraria names appear only in the first two columns.

**What was read:** `pack/ROSTER.md` ("Bosses and dungeons", "Hostile and wild", "Dimensions"),
`docs/inspiration/2026-11-29-hostile-mobs.md`, `docs/mob-uses-and-factions.md`, `docs/bestiary.md`,
`docs/biomes.md`, `docs/biome-expansion.md` § 3e, `docs/welkin.md`, `docs/invasions-and-defense.md` § "The roster",
`docs/inspiration/2026-11-29-acts-5-9-in-full.md`, `2026-11-29-acts-5-onward-mechanics.md`, the ledgers' `mob:` rows
(`fauna`, `hunt`, `depths`, `bosses`, `twilight`, `goety`, `magic`, `ars`, `nether`, `aether`, `vanilla`, `gear`,
`factory-sim`, `undergarden`, `quark`), `mods/exile-frontier/.../exile/foundry_spawns/*.json`,
`exile_frontier/boss/parts/PartedMob.java`, `exile_core/event/MobLevels.java`, `exile_core/hunt/HuntBanners.java`,
`mods/monster-expansion/FORK.md`, `docs/bosses/02-ooze-regent.md`.

**Three repo facts behind the table.**

- **The Dissonance has no enemies yet.** Its whole roster is one planned mob, the shardling (a climber; design doc 05
  fauna table, `invasions-and-defense.md` note 2). No shardling exists in code. Only the Splinter Matriarch's brood is
  built (`boss/matriarch/SplinterEntity.java`), and it is the one user of `PartedMob`.
- **Starborn is designed, not built.** "From Act 8 every ring's night spawns gain a Starborn variant (a higher level
  band and one new attack each) ... one rule in Core's monster levels" (`acts-5-9-in-full.md`, Act 8). Core's
  `MobLevels` writes level bands by place today, and nothing writes a variant.
- **Four mobs lost their home.** Mushroom fields are retired (`docs/biomes.md` "Foxfire Hollows"), but Alex's Mobs'
  bunfungus and mungus, Enderman Overhaul's mushroom-fields enderman and Mobs of Mythology's sporeling still spawn by
  mushroom fields or swamp tags (`ledger/fauna.csv`). Only the mushroom creeper follows `c:is_mushroom` underground.

## 1. Inventory and mapping

### Pre-Hardmode surface

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Zombie and its skins (bald, pincushion, slimed, swamp, twiggy, female, torch), Raincoat, Frozen, Maggot, Moss, Spore zombies | Walker: closes in at night, numbers over skill | covered | Vanilla zombie, Act 0 (`ledger/vanilla.csv`); Variants&Ventures' gelid and thicket subspecies, Ender Zoology's infested zombie, Species' ghoul (`ledger/fauna.csv`); Undergarden rotlings, Act 4 | none | pack |
| Terraria | Demon Eye and variants; Raven (Halloween) | Night flier that swoops and bounces off | covered | Vanilla phantom, Act 0 (`vanilla.csv`); the Tolling Ring is the eye's boss ([bosses.md](bosses.md)) | none | - |
| Terraria | Green, blue, red, purple, yellow, black slimes; Mother Slime and Baby Slime | Hopper; a splitter whose children keep coming | covered | Vanilla slime splits, Act 1; Tinkers' earth and sky slimes, Acts 0-1 (`ledger/gear.csv`); magma cube, Act 4; Aether swets, Act 5 (`aether.csv`); Twilight maze slime and slime beetle (`twilight.csv`); Alex's Caves ferrouslime, Act 3 (`depths.csv`) | none | - |
| Terraria | Pinky (tiny, rare), Golden Slime (rare, sheds coins as it is hit) | A rare variant worth chasing | gap | Gilding is for critters only (`#exile_core:gildable`, `mob-uses-and-factions.md` § 3); 1 in 400 critters come gilded | Let the gildable tag take one hostile: a gilded slime on slime islands, 1 in 400, whose death pays a bead purse by worth and gilt for the Gilded finish (money enters from mob drops; README money rules). Act 1, lens collecting | Core |
| Terraria | Goblin Scout | A lone scout; kill it after the first boss and the army comes | covered | The Hollowed Muster comes by chance after the Tolling Ring, with a herald (`invasions-and-defense.md` roster 1); built (#2185): outriders walk a watched town's road before the Muster (`raids/invasion/OutriderManager`, rules in `Outriders`): home unharmed makes the herald likelier and sets its side, a kill holds it back three days, one tailed home builds its camp and puts it on the follower's atlas | **A Hollowed outrider**: on the nights before the Muster a pillager outrider walks the road toward a town. If it reaches the town and leaves, the Muster comes sooner. Killed, it delays the Muster; tailed home, it marks the camp. Act 1, lenses combat and scouting | Legends |
| Terraria | Meteor Head | A homing flier that guards a fresh crater | partial | Starfall craters designed, not built (#952); the crater beetle is a critter (design doc 05) | While a crater is hot, night spawns within 24 blocks double, so getting there first also means clearing it. One spawn rule inside #952, no new mob. Act 1 | Frontier |
| Terraria | Vulture (desert) | Circles until you are hurt, then dives | partial | Naturalist vultures in the Banded Scarps and Stonewood Barrens are scavengers (`docs/biomes.md`); the soul vulture, Act 5 (`fauna.csv`) | A carrion goal on the vulture: it stoops once at a player in the open below a third of their health. Acts 3-4, lens combat | Core |

### Underground and caverns

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Skeleton, Headache and Misassembled skeletons, Undead Miner | Cave walker and archer; a rare one carries mining gear | covered | Vanilla skeleton, Quark's forgotten in deep caves, Act 1 (`quark.csv`); Variants&Ventures' verdant and murk archers (`fauna.csv`) | none (mining gear stays out, rule 6) | - |
| Terraria | Giant Worm, Digger (HM) | A segmented digger that comes through the walls | partial | Silverfish burst from stone, Act 1 (`vanilla.csv`); Undermining sappers tunnel, Act 3 (`invasions-and-defense.md` roster 3); Alex's Caves' corrodent, Act 6 (`depths.csv`); bone serpent in lava, Act 5 | The segmented digger joins the desert sand-swimmer below (thin spot 5); caves keep silverfish and sappers | Frontier |
| Terraria | Cave Bat, Jungle Bat, Ice Bat, Spore Bat, Giant Bat, Illuminant Bat, Giant Flying Fox | Erratic swooper in the dark | covered | Soul vulture (5), Alex's Caves' vesper (6), Twilight's carminite ghastlings (6); built (#2184): in `#exile_core:roosts` (the cave biomes, the Guano Caves when #1669 lands) a block broken or a light set near hanging bats wakes the roost to swoop and bite for a minute (Exile Core `world/Roosts.java`) | **Roosts that wake**: in the Guano Caves (#1669) a roost disturbed (a block broken under it, a light set beneath it) wakes its vanilla bats as a biting flock for a minute. One Core goal keyed to the roost, no new mob. Acts 1-3, lens exploration | Wilderness, Core |
| Terraria | Blue Jellyfish, Pink and Green Jellyfish, Blood Jelly | A swimmer that shocks you if you strike while it glows | partial | Alex's Caves' abyssal scyphoid, Act 4 (`depths.csv`); comb jelly is harmless; Glow Tide jellyfish ([world-and-events.md](world-and-events.md)) | none (the Deep, #1170, holds the water's threats) | - |
| Terraria | Salamander, Crawdad, Giant Shelly, Cochineal, Cyan and Lac beetles | Small cave fauna: a spitter, a pincer, a shell that rolls | covered | Alex's Mobs' rocky roller, Act 3; Species' cliff and leaf hangers (ceiling ambushers), limpet; our fire salamander and newt (`fauna.csv`); Twilight's fire, pinch and slime beetles (`twilight.csv`) | none | - |
| Terraria | Wall Creeper, Black Recluse (spider caves); Jungle Creeper (HM) | Wall and ceiling crawler | covered | Nyf's Spiders: every spider climbs walls and ceilings (on trial, #887; `pack/ROSTER.md`); Goety's brood mother (3), Iron's ice spider (2), Twilight's hedge and king spiders (4) | none | - |
| Terraria | Granite Golem, Granite Elemental; Hoplite, Medusa (marble) | A stone cave's guard; a gaze you break line of sight from | covered (built) | Larvikite Elemental (pickaxe-crackable Shell Curl) & Larvikite Golem (crossed-arm frontal guard) in Larvikite Caverns; Hoplite (javelin volleys + hoplon phalanx) & Gorgon (28-tick windup Petrifying Gaze + shatter) in Marble Galleries (`entity/cavern/`); drops feed Tinkers (`schiller_sight`, `gorgons_glare`, `phalanx_cast`) and Alchemy | none | Wilderness, Tinkers |
| Terraria | Anomura Fungus, Mushi Ladybug, Fungi Bulb, Spore Zombie and Skeleton, Fungo Fish; Giant Fungi Bulb, Fungi Spore (HM) | The glowing caves' own kin: a rooted ambusher, spore throwers | covered | Foxfire Hollows built: spore cows, glowworms, spore air (`docs/biomes.md`); the mushroom creeper follows `c:is_mushroom`; built (#2184): the sporeling and mushroom-fields enderman live in the upper hollows (Act 2), the bunfungus, mungus and flukeshroom in the spore air below y -24 (Act 3), by Exile Core spawn rules (`exile_wilderness/exile/spawn_rules/foxfire_hollows.json`); `tools/progression/check_retired_spawns.py` keeps any mob from spawning only by a retired biome | Move the four to `c:is_mushroom`, with acts set by depth (thin spot 4). Data only. Acts 2-3 | pack |
| Terraria | Bees, Hornets (hive) | A swarm around a hive | covered | The Thrummother and her hive ([bosses.md](bosses.md)); Waxen Hollow bees (design doc 05); Twilight's mosquito swarm (5) | none | - |
| Terraria | Nymph (Lost Girl), Tim, Doctor Bones, Rune Wizard | Rare disguised or named caster | covered | [bosses.md](bosses.md) rows "Nymph" (skip) and "Tim, Rune Wizard" (Apotheosis invaders and elites); bounties #1177 | none | - |

### Evil biomes (our Dissonance, Act 2)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Eater of Souls, Crimera; Corruptor, Floaty Gross, Blood Feeder (HM) | Fliers that swoop or spit across the evil ground | partial | Built (#2182): Exile Core's variant rules (`exile_core/variant/`, data `exile/mob_variants/variants.json`) give natural spawns on `#exile_core:dissonant_ground` or in `#exile_core:is_dissonance` one Dissonant trait (shard shot, split into shardlings, souring bolt, climb); both tags are empty until the Dissonance lands (#13) | **Dissonant variants** (thin spot 1): mobs spawned on Dissonance ground come with one Dissonant trait. A flier's is a shard it fires before it swoops. Act 2, lens combat | Core, Frontier |
| Terraria | Face Monster, Blood Crawler, Herpling, Crimslime, Corrupt Slime and Slimeling, Slimer | Walker, wall crawler, hopper, splitter | partial | The shardling climbs any face (planned); the Splinter brood is built as a PartedMob (`SplinterEntity.java`); the brood core breaks into three shardlings (`combat-classes.md`) | Build the shardling as a PartedMob climber, the Dissonance's one native mob. The splitter is a Dissonant trait: it dies into two shardlings. Act 2 | Frontier |
| Terraria | Devourer, World Feeder; Clinger, Ichor Sticker; Cursed Hammer, Crimson Axe | Worm; a caster that clings to a wall; an animated weapon | gap | none in the Dissonance | Fold into the trait table: a caster's trait is a resonance bolt that sours the block it hits. The worm goes to thin spot 5, the animated weapon to the Species spectre (Act 2, `fauna.csv`). Act 2 | Core |
| Terraria | Hallow and evil rosters follow the biome as it spreads | Enemies keyed to ground that moves | partial | Starwake mobs are Starborn variants (`acts-5-onward-mechanics.md` "The Starwake"); the Dissonance's spread is #13 | Both variant rules read the block or biome underfoot at spawn, so they follow the spread with no extra code | Core |

### Jungle (the Frontier's jungles, Verdigris Wilds, Sinkwater Karst; Acts 3-4)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Man Eater, Snatcher; Angry Trapper (HM) | Rooted plant that lunges as you pass | covered | Mowzie's foliaath, Act 3 (`ledger/bosses.csv`) | none | - |
| Terraria | Jungle Slime, Spiked Jungle Slime, Derpling (HM) | Hopper; one that fires spikes | covered | Slime row above; Ars' wilden guardian fires spines (`ars.csv`) | none | - |
| Terraria | Hornet, Moss Hornet (HM) | A flier that shoots stingers from range | covered | Ars' wilden stalker, Act 3 (`ars.csv`); tarantula hawk (3); Variants&Ventures' verdant archer fires poison arrows (`fauna.csv`) | none | - |
| Terraria | Piranha, Arapaima (HM) | The water bites: a swarm in jungle pools | partial | Jungle and river water holds catfish and terrapins; the ocean's hammerhead and frilled sharks bite (`fauna.csv`) | none: the sea teaches it, and a jungle swarm fish would be a second shark (rule 1) | - |
| Terraria | Giant Tortoise, Ice Tortoise (HM) | A shell that rolls into you and shrugs off blows | covered | Ars' wilden guardian rolls (`ars.csv`); Monster Expansion's Rakoth rolls (`RakothRollGoal`, `monster-expansion/FORK.md`); rocky roller | none | - |
| Terraria | Lihzahrd, Flying Snake (temple) | A temple guard that turns wall crawler when hurt | partial | War-engine hangars sealed until a cast key; their crews are the invasion (`invasions-and-defense.md` roster 11) | none here: set pieces are [structures.md](structures.md)'s; the turn-when-hurt trick joins Starborn's table | Frontier |

### Snow (Settling and Hardlands snow; the Ice Maze; Acts 2-6)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Frozen Zombie, Undead Viking; Armored Viking (HM) | A cold walker | covered | Variants&Ventures' gelid zombie freezes (2), stray (`vanilla.csv` 5); Twilight's yeti (6) | none | - |
| Terraria | Ice Slime, Spiked Ice Slime, Snow Flinx | Hopper; a roller | covered | Slime and roller rows; Alex's Mobs' tusklin charges (2) | none | - |
| Terraria | Ice Elemental, Icy Merman (HM) | A frost caster or shooter | covered | Friends&Foes' iceologer in its cabin (2), Iron's cryomancer (2, `magic.csv`), Twilight's snow guardian and ice cores (6), snowy creeper (2) | none | - |
| Terraria | Wolf (HM), Ice Golem (blizzard) | A pack hunter; a giant the weather brings | covered | Alex's Mobs' froststalker ambushes (2); Ender Zoology's dire wolf (3); Twilight's winter wolf (6); Goety's ice golem (5); blizzard frost (`docs/weather.md`) | none | - |

### Desert (Frontier deserts, Scintillant Sands, Stormglass Erg, Saltcrust Flats; Acts 3-4)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Antlion, Antlion Larva, Antlion Charger, Antlion Swarmer | A buried turret that flings sand; a charger; a swarm | partial | Alex's Mobs' guster lifts and throws in the desert, rattlesnake ambushes, tarantula hawk flies; Enderman Overhaul's scarab (`fauna.csv` Act 3) | none: the guster carries the flung-sand verb; the buried shooter is the sand-swimmer's tell (thin spot 5) | - |
| Terraria | Tomb Crawler, Dune Splicer (HM), Sand Shark and its three evil and hallowed kin (sandstorm) | A sand-swimmer you must make surface | partial | Built (#2183): `exile_frontier:sand_swimmer` (`sandswimmer/`), a PartedMob that swims under `#minecraft:sand` to footfall and bursts up; stone underfoot, a piston (thumper) or a bass-drum note block (drum) makes it breach and lie stranded; sandstorms let every spawn through. Stand-in model: the Mare Lurker's at 0.6; the boss form (bosses.md thin spot 7) is to reuse `SandSwimmers.spec(scale)` | **A sand-swimmer** (thin spot 5): one PartedMob that swims under loose sand and surfaces at footfall. Stone underfoot, a thumper or a struck drum lures it up. Its grown form is the boss shape from bosses.md, so one model serves both. Acts 3-4, lenses combat and craft | Frontier |
| Terraria | Mummy; Dark, Light, Blood Mummy; Vile, Tainted, Dreamer Ghoul (HM) | A walker whose kind follows the biome's evil or light | covered | Husk (3); biome subspecies of one species (Variants&Ventures, Creeper Overhaul, Enderman Overhaul; `pack/ROSTER.md`); Dissonant and Starborn rules for the evil and light forms | none beyond thin spots 1-2 | - |
| Terraria | Lamia, Basilisk, Desert Spirit, Sand Poacher (HM) | A charger; a caster that drifts through walls; a wall crawler | covered | Rakoth rolls (4); Mobs of Mythology's drake (3); the ziggurat's haunted floors (`docs/ziggurat.md`); spiders climb (Nyf's) | none | - |
| Terraria | Sand Elemental, Angry Tumbler, Bone Biter, Flesh Reaver, Crystal Thresher (sandstorm) | The storm brings its own monsters | partial | Sandstorm grit (`docs/weather.md`); Sand Elemental row in [bosses.md](bosses.md); built (#2184): spawn rules take a `weather` key read from `Sky`, and desert gusters come out only in a sandstorm (`exile_core/exile/spawn_rules/weather.json`) | Weather-keyed spawns (thin spot 8): gusters and sand-swimmers come out in sandstorms | Core |

### Ocean (the Boundary Seas and every coast)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Crab, Sea Snail | A shore pincer and a slow shelled thing | covered | Friends&Foes' crab and barnacle (an ambusher), Alex's Mobs' lobster (`fauna.csv`) | none | - |
| Terraria | Shark, Squid, Pink Jellyfish; Orca, Angler Fish, Arapaima (HM) | Open-water hunters; a lure in the dark | covered | Hammerhead and frilled sharks, giant squid, Alex's Mobs' skelewag charges; Variants&Ventures' murk; drowned, guardian; Aquamirae's anglerfish and eel (4, `depths.csv`) | none | - |

### Dungeon (our Sunken Foundry, Acts 0-4)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Angry Bones, Cursed Skull, Dark Caster, Dungeon Slime (carries the golden key) | Walker; a skull that flies through walls; a caster that blinks; a monster that carries the key | covered | `foundry_spawns/upper.json` by verb (2026-12-09, #56): walker Quark's forgotten, wall-phaser the vex, blinking caster Friends&Foes' illusioner, key-carrier a drowned with a Cast Key in hand that always drops (the roster's `hand` field). The named guardians stay art-gated in #56 | Rosters by room kind wait on the room kinds (#1198). Acts 0-4 | Frontier |
| Terraria | Spike Ball, Blazing Wheel, Water Sphere, Chaos Ball, Burning Sphere | Moving trap hazards | covered | Trap mode for the turret core (#1197); the Rivet Sentry is its mob form ([structures.md](structures.md)) | none | - |
| Terraria | Rusty, Blue and Hell Armored Bones; Paladin; Necromancer, Ragged Caster, Diabolist; Skeleton Sniper, Commando, Tactical Skeleton; Bone Lee; Dungeon Spirit; Giant Cursed Skull (HM) | Come back to a harder dungeon: armour, casters by element, gunners, a spirit from each kill | partial | `foundry_spawns/deep.json` (2026-12-09, #56): Ender Zoology's fallen knight, Goety's haunted armor, Iron's necromancer and pyromancer, and the Cast Key carrier. No harder roster after the Second Starfall yet: [structures.md](structures.md) row "Post-Plantera dungeon" | Thin spot 3: a `deep_act8` roster file once the world records the Second Starfall | Frontier |

### Underworld (the Nether, Acts 4-5)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Demon, Voodoo Demon (drops the boss summon); Red Devil (HM) | A flier that throws through walls | covered | Ghast, blaze (`vanilla.csv` 4); Eternal Nether's wraither and wex (`nether.csv`); the summon is [bosses.md](bosses.md)'s Wall of Flesh row | none | - |
| Terraria | Fire Imp | A fire caster that blinks around you | covered | Iron's pyromancer (4, `magic.csv`); Nether endermen blink (`fauna.csv` Act 5) | none | - |
| Terraria | Hellbat, Lava Bat (HM) | A swooper in the heat | covered | Soul vulture, crimson mosquito (5, `fauna.csv`) | none | - |
| Terraria | Lava Slime | A hopper that leaves lava where it dies | skip | Magma cube splits (`vanilla.csv` 4) | Skip: lava from a death is a free fluid (rule 5) and burns claims; the split is the verb | - |
| Terraria | Bone Serpent | A worm through lava and stone | covered | Alex's Mobs' bone serpent (5, `fauna.csv`) | none | - |
| Terraria | Tortured Soul (HM; purified, it becomes a resident) | An enemy you turn into a resident | covered | The piglin prisoner the Cinder Host leaves; Hollowed defectors (#557); a faction at friendly standing moves one member in (`mob-uses-and-factions.md` § 4) | none | - |

### Sky and space

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Harpy | A flier that shoots from above on the sky islands | partial | The Welkin has goats, leopards, eagles and pegasi and no hostile (`docs/welkin.md`); Aether's zephyr, cockatrice and sentry (5, `aether.csv`); Gale-riders designed as Storm Night's one mob, not built (`acts-5-9-in-full.md` Act 5) | **Gale-riders at home** (thin spot 6): the same mob also lives in the Welkin's thunderheads and over the minor floating islands. One mob, two spawn rules. Act 5 | Frontier |
| Terraria | Wyvern (HM) | A segmented sky dragon | skip | The Crucible Wyrm and the Void Worm hold segmented fliers ([bosses.md](bosses.md)) | Skip: a common sky worm would repeat them (rule 1) | - |
| Terraria | Pigron, Martian Probe (HM) | A hidden flier; a scout that runs | covered | The Surveyor (#1164); Alex's Mobs' farseer watches from afar (6) | none | - |

### Hardmode replacements

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Armored Skeleton, Skeleton Archer, Wraith, Possessed Armor, Hoppin' Jack, Wandering Eye, Giant Bat, Rune Wizard | The old world gets harder at once | partial | Starborn variants designed (`acts-5-9-in-full.md` Act 8); `MobLevels` writes level bands only | **Build Starborn** (thin spot 2): from the Seal's break, night spawns in every ring roll a Starborn variant: a higher band, a glow and one trick from a table shared with the Dissonant rule. Act 8 | Core |
| Terraria | Werewolf (full moon) | A night animal that turns | covered | Species' bewereager: tamed wolves turn on full-moon nights (`fauna.csv` Act 1) | none | - |
| Terraria | Armoured skeleton tiers by depth and act | Same body, heavier kit | covered | Eternal Nether's wither skeleton knight (4, `nether.csv`); Ender Zoology's fallen knight on its mount (3); Goety's haunted armor (5); the possessed paladin's knights (7, `bosses.csv`) | none | - |
| Terraria | Biome forms of one enemy (slimes, mummies, ghouls, mimics, bats) | Learn one enemy, read its local form | covered | Creeper Overhaul (16), Enderman Overhaul (18), Variants&Ventures: subspecies under one Systema species ([bestiary.md](../../bestiary.md) "Variants") | none | - |
| Terraria | Animated weapons (Enchanted Sword, Cursed Hammer, Crimson Axe) | A weapon flies at you | covered | Species' spectre, released from its chamber (2, `fauna.csv`); Goety's haunted armor | none | - |

### Hardmode biomes

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Pixie, Unicorn, Gastropod, Chaos Elemental, Illuminant Bat and Slime, Rainbow Slime, Hallowed Mimic | A bright biome's quick, charging and blinking monsters | partial | The Starwake's mobs are Starborn variants of the ring's (`acts-5-onward-mechanics.md`); the Starwake glowfly critter | Thin spot 2 covers it: Starwake spawns are always Starborn | Core |
| Terraria | Hardened evil rosters (Corruptor, World Feeder, Clinger; Ichor Sticker, Herpling, Floaty Gross) | The evil grows teeth after the switch | partial | Built (#2182): after the Seal Dissonant variants roll two traits (`after` in `variants.json`). Resonant motes were dropped (#533 call 2), so they drop nothing extra | Thin spot 1: after Act 8 Dissonant variants roll two traits | Core |

### Event rosters (the events themselves are [world-and-events.md](world-and-events.md)'s)

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Blood Moon: Blood Zombie, Drippler, the Bride and Groom, Clown, Chattering Teeth Bomb; Corrupt Bunny, Goldfish and Penguin; fishing minibosses | The night opens doors, and the gentle things turn | partial | Enhanced Celestials' blood moon as it ships; the Sour Moon kept (#1172); fishing minibosses in [bosses.md](bosses.md) | **The gentle things turn** (thin spot 10): on the Sour Moon a share of rabbits spawn as vanilla's killer rabbit, a variant the game already has. Acts 2-7 | Legends |
| Terraria | Goblin Army: Peon, Thief, Warrior, Archer, Sorcerer, Warlock, Shadowflame Apparition | A mixed army by role | covered | The Hollowed Muster and its roles (`invasions-and-defense.md` 1; roles #555) | none | - |
| Terraria | Pirate Invasion: Deckhand, Corsair, Crossbower, Deadeye, Captain, Parrot, Pirate's Curse | Raiders land from the sea | covered | The Wreckers and the Drowned Muster (roster 14, 15) | none | - |
| Terraria | Old One's Army: Etherian Goblin, Bomber, Javelin Thrower, Kobold, Kobold Glider, Drakin, Wyvern, Lightning Bug, Wither Beast | Lanes against a defended object | covered | Invasions plus turrets ([bosses.md](bosses.md)); the Backlash guards a machine (roster 16) | none | - |
| Terraria | Frost Legion: Mister Stabby, Snow Balla, Snowman Gangsta | A holiday joke army | skip | [world-and-events.md](world-and-events.md) | Skip there | - |
| Terraria | Solar Eclipse: 16 monster-film riffs and Mothron's brood | Daytime elites with one trick each | covered | The Eclipse, Starborn elites (roster 10) | Rides on thin spot 2 | - |
| Terraria | Martian Madness: Gray Grunt, Ray Gunner, Brain Scrambler, Gigazapper, Engineer, Tesla Turret, Drone, Officer, Scutlix, Walker | A tech army with shields and turrets | covered | Hangar crews (roster 11); the Surveyor (#1164) | none | - |
| Terraria | Pumpkin and Frost Moons: Splinterling, Hellhound, Poltergeist, Scarecrow, Headless Horseman; Zombie Elf, Elf Archer, Gingerbread Man, Nutcracker, Flocko, Elf Copter, Krampus, Yeti, Present Mimic | Climbing waves on a night you choose | covered | The Long Toll (#1171, roster 17) | none | - |
| Terraria | Lunar pillars: Corite, Crawltipede, Drakanian, Selenian, Sroller; Storm Diver, Alien Hornet, Larva and Queen; Nebula Floater, Brain Suckler, Predictor, Evolution Beast; Star Cell, Flow Invader, Milkyway Weaver, Twinkle Popper, Stargazer | Four elemental rosters that drop a shield | covered | Reach incursions and citadel shields (roster 12; README beat table) | none | - |
| Terraria | Rain, wind, sandstorm rosters: Raincoat Zombie, Umbrella Slime, Flying Fish, Angry Nimbus; Angry Dandelion, Windy Balloon | The weather changes what comes | partial | Storm Night for thunder (roster 6); local weather by place (`docs/weather.md`, Core `Sky`); built (#2184): Exile Core spawn rules (`data/<ns>/exile/spawn_rules/`) take a `weather` key (clear, rain, thunder, sandstorm, snowstorm) read from `Sky`, first used by the desert guster in sandstorms. Drowned need water under them to spawn (vanilla's rule), so "ashore in rain" waits for a land spawn; Gale-riders and the sand-swimmer take the key when built | **Weather in the spawn data** (thin spot 8): a `weather` key on a spawn entry, read from `Sky`. Drowned come ashore in rain, gusters in sandstorms, Gale-riders in thunder. Act 1+ | Core |

### Enemy mechanics

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Banners (50 kills), kill counts, the bestiary | Earn a ward, count, study | covered | [town-and-collecting.md](town-and-collecting.md) rows; `HuntBanners`; the trophy ward is a `hook` (`fauna.csv` `mechanic:trophy_ward`) | none | - |
| Terraria | Statues that spawn on wire | Farm a mob | skip | [town-and-collecting.md](town-and-collecting.md) (rule 5 until Act 7) | Skip there | - |
| Terraria | Lifeform analyzer, rare named spawns | Notice a rare creature | covered | Bounties #1177; the town slice's rare-spawn notice | none | - |
| Terraria | Mimics and biome mimics | A chest that bites | covered | Cast mimics (Act 8), Artifacts' mimics, Alex's Mobs' mimicube, the shulker mimic ([bosses.md](bosses.md)) | none | - |
| Terraria | Thieves and runners (enemies grab dropped coins, the Nymph, the scout, the probe) | Catch it before it gets away | covered | The Gleaning's endermen can't blink while carrying (roster 4); Friends&Foes' rascal hides (`mob-uses-and-factions.md` § 3); the outrider above | none | - |
| Terraria | Spawners and splitters (Mother Slime, Corruptor, Mothron eggs, Alien Queen, Star Cell, Dungeon Spirit) | Kill the source or drown in its brood | covered | Slime split; evoker vexes; Iron's necromancer; MineTorio's queen and its biters (`factory-sim.csv`); the brood core's shardlings | none | - |
| Terraria | Drops that are summon parts (lens, gel, rotten chunk, vertebra, voodoo doll, souls of light, night and flight, truffle worm) | Hunt a biome to call its boss | covered | Resonant motes from Starborn and Dissonant mobs make the war-engine summons (`acts-5-onward.md`); earlier summons are made and work by a place condition (`02-ooze-regent.md`, README "Problems, not keys"); the boss catch takes any lure (#1165) | none | - |
| Terraria | Deeper and further means harder | Danger by place | covered | Core `MobLevels`, bands by place (`mob_levels/`); level bands per act in every `mob:` row | none | - |
| Ours | Parts and visible damage (Ian, 2026-12-03) | Aim at a body part; see it break | partial | `PartedMob` exists; only the Splinter brood uses it | Build every new enemy above (shardling, sand-swimmer, Gale-rider) as a PartedMob from the start | Frontier |
| Ours | A Systema name and a scholarly page for every mob | Know what you fight | covered | [bestiary.md](../../bestiary.md); `tools/bestiary/accounts.csv` checks | Each new mob above adds its page and anatomy notes | Core |

## 2. Thin spots, ranked

Ranked by how much of the climb each one fills. Nothing here is a new system. Each is a mob already designed, a
variant rule or a spawn rule.

| # | What | Act | Verb | Size | Owner | What done looks like |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | **Dissonant variants and the shardling** | 2 (two traits from 8) | Fight the evil's swoopers, splitters and casters on its own ground | M | Frontier (shardling), Core (trait rule) | The shardling is a PartedMob climber with a page. Mobs spawned on Dissonance ground roll one trait from a four-entry table (shard shot, split into shardlings, souring bolt, the climb). The Shard Brood and Backlash files run on them (#13) |
| 2 | **Starborn built** | 8 | The old world harder at once | M | Core | After the Seal flag, night spawns in every ring and all Starwake spawns roll Starborn: a band up, a glow and one trick from the shared table. No Resonant mote drop (motes dropped, #533 call 2). A GameTest spawns one of each (`VariantGameTest`, #2182) |
| 3 | **The Foundry by verb** (#56, #1198) | 0-4, 8 | Walker, wall-phaser, blinking caster, key-carrier; harder on return | S-M | Frontier | `foundry_spawns` by room kind and act from pack mobs (forgotten, vex, illusioner, drowned holding a Cast Key; fallen knights, haunted armor and Iron's casters deep; `deep_act8`). No vanilla stand-in rosters left |
| 4 | **Mushroom kin to the Foxfire Hollows** | 2-3 | The glowing caves' own creatures | S | pack | Bunfungus, mungus, the mushroom enderman and the sporeling spawn on `c:is_mushroom`. Their `fauna.csv` acts follow depth. No mob is left spawning by a retired biome |
| 5 | **A sand-swimmer** | 3-4 | Make it surface: stone underfoot, a thumper, a drum | M | Frontier | One PartedMob under loose sand in the Frontier deserts and the Erg. It surfaces at footfall and sandstorms bring more. Its grown form is bosses.md thin spot 7. A page |
| 6 | **Gale-riders built, at home in the sky** | 5 | Fight a flier in the open sky | M | Frontier | Storm Night's one mob exists as a PartedMob. It spawns in the Welkin's thunderheads and over the minor islands as well as on Storm Night |
| 7 | **Roosts that wake** | 1-3 | A swooping flock in the dark | S | Wilderness, Core | In the Guano Caves (#1669) a disturbed roost turns its bats hostile for a minute. One goal, no new mob |
| 8 | **Weather in the spawn data** | 1+ | The weather changes what comes | S | Core | A `weather` key on spawn entries read from `Sky`: drowned ashore in rain, gusters and sand-swimmers in sandstorms, Gale-riders in thunder |
| 9 | **The Hollowed outrider** | 1 | Catch the scout before it reports | S | Legends | Pre-Muster outriders on the roads. One that comes and goes brings the Muster sooner, a kill delays it, and one tailed home marks the camp |
| 10 | **The gentle things turn** | 2-7 | Even the rabbits bite tonight | S | Legends | The Sour Moon's file swaps a share of rabbit spawns to vanilla's killer rabbit |
| 11 | **A gilded hostile** | 1 | Chase the rare one | S | Core | `#exile_core:gildable` takes the slime: 1 in 400 on slime islands, paying a bead purse by worth and gilt |

## 3. Calls for Ian (ruled 2026-12-04: [README.md](README.md) § Wave 2)

1. **The Dissonance's enemies: a variant rule or a native roster?** (a) One native mob (the shardling) plus Dissonant
   traits on whatever spawns there, the same shape as Starborn. (b) A full roster of four or five new shard creatures.
   **Recommend (a):** lean per piece, it reuses every ring mob, and one trait table serves Acts 2 and 8.
2. **The sand-swimmer: one creature at two sizes?** (a) The common desert enemy and the sand boss of bosses.md
   thin spot 7 share one model at two sizes. (b) A separate common mob. (c) None: deserts keep gusters and Rakoth.
   **Recommend (a):** one model, and the player learns the boss's tell from its young.
3. **Should critters turn on the Sour Moon?** (a) Yes, rabbits only, as vanilla's killer rabbit. (b) No: collecting's
   creatures stay safe on every night. **Recommend (a):** it is the clearest "this night is wrong" sign, and jars and
   terrariums aren't touched.
4. **May a hostile come gilded?** (a) Yes, one species (the slime), as a rare chase that pays beads. (b) No: gilding
   stays a collecting thing. **Recommend (a):** it borrows the gilding mechanism whole and adds no new item.
