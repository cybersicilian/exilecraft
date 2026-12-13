# Terraria audit: biomes, worldgen, events, weather and the sky

**Issues from this slice** (filed 2026-11-30; tracker #1183; summary in [README.md](README.md)): thin spot 1 #1170, 2 #13, 3 #1171, 4 #952, 5-8 #1172, 10 #1179, 12 #1169 (9 and 11 left for later).

Auditor's slice of the Terraria pass (2026-11-30). Read-only audit; nothing in the repo was changed. We take each
thing's **verb** (what the place or event makes the player do differently), never its name, art or exact design, and
retell it through the Starfall story.

**What was read:** `docs/biomes.md`, `docs/worldgen.md`, `docs/weather.md`, `docs/invasions-and-command.md`,
`docs/invasions-and-defense.md`, `docs/inspiration/2026-11-29-{story-acts-0-10,acts-5-onward,acts-5-onward-mechanics,acts-5-9-in-full,the-aether,portal-dungeon,games-and-mods (Part 8)}.md`,
`docs/progression/README.md` (rules, acts), `docs/progression/problems.json`, `docs/progression/families/{depths,twilight,bosses,undergarden}.md`,
`docs/bosses/03-splinter-matriarch.md`, `docs/handoff/design-doc/02-whats-in-the-pack/03-celestech-evaluation.md`,
`docs/progression/ledger/{storage,depths,create-core}.csv` (rows cited), `pack/ROSTER.md`, `mods/terramity/FORK.md`, and code:
`mods/exile-core/.../body/ExposureTable.java`, `.../world/` (listing), `mods/exile-core/src/main/resources/data/exile_core/enhancedcelestials2core/lunar/event/`,
`mods/exile-frontier/.../boss/TollingRingEntity.java`, `mods/exile-frontier/src/main/resources/data/exile_frontier/worldgen/biome/`,
`mods/exile-wilderness/src/main/resources/data/exile_wilderness/worldgen/biome/`, `mods/exile-legends/src/main/resources/data/exile_legends/legends/invasions/`.

**Status words.** *covered*: the verb exists, built or fully designed with an owner (built vs designed is said in the
Where column). *partial*: part of the verb, or the verb exists but is missing a road, a rule or a place. *gap*: no
verb like it. *skip*: deliberately not taken, one-line reason.

**Two repo facts worth knowing before the table.**

- **The Dissonance is designed, not built.** No Dissonance biome, spread code or Harmonizer exists in
  `mods/exile-frontier` (only `verdigris_wilds.json` under `worldgen/biome/`); it is issue #13. It also has **no row in
  `docs/progression/problems.json`** although it is the pack's spreading hazard and speeds up at Act 8, where rule 13
  asks for three lenses.
- **Core's exposure model has no place-based trigger.** `ExposureTable.Trigger` is `NEAR, BREAKING, USING, RADIATING`
  (`mods/exile-core/.../body/ExposureTable.java:37`): a dose comes from a block nearby, a block broken or a machine used.
  The designed biome hazards (ash air in basalt deltas, smog over the pollution line, muffling near sculk;
  `2026-11-29-acts-5-onward-mechanics.md` "Hazards") and every Terraria-style biome hazard below need "while you are in
  a place" (a biome tag, a dimension, a depth, a pollution level, open sky under a storm). One general `AREA` trigger
  is the lean enabler for most of the gaps here.
- **Act of the Second Starfall disagrees between docs.** The story and the mechanics doc start it when the Ender Dragon
  dies (Act 8); `docs/progression/README.md` "Acts" has Act 9 "opens with Second Starfall", and
  `docs/progression/families/bosses.md:195-198` says "the Second Starfall (Act 9)". Worth one line of reconciliation.

## 1. The table

Owners: **Frontier** (our biomes, the Dissonance, Starwake, craters, residents, bosses), **Wilderness** (worldgen,
rings, landforms, landmarks, wayside), **Core** (weather, exposure, climate, pollution, Enhanced Celestials data),
**Legends** (invasions, raids, relief), **Command** (the post), **pack** (config of other mods).

### 1a. Terraria biomes and mini-biomes

| Source | Thing | Its verb | Status | Where in our pack | Proposal (lean change, act, place, condition tested, lenses) | Owner |
|---|---|---|---|---|---|---|
| Terraria | Forest (spawn biome) | Safe start, wood, the first night | covered | Wake ring (0-1,200), Sedgemere, Chalk Downs, Hazel Coppice built (`docs/biomes.md` "Wake"; `mods/exile-wilderness/.../worldgen/biome/`) | none | Wilderness |
| Terraria | Snow / Ice biome | Cold, slippery, frozen water, ice mobs | covered | Hardlands ring snow and ice (`docs/worldgen.md` rings); blizzard frost exposure (`docs/weather.md` "Blizzards and sandstorms"); Trapper's Lodge; Smokewater Hollows warm water in deep winter (`docs/biomes.md`) | none | Wilderness, Core |
| Terraria | Desert + Underground Desert | Sandstorms, sand that falls, a buried layer with its own mobs | partial | Desert in Frontier ring; sandstorm grit (`docs/weather.md`); Reliquary (built), Stormglass Erg, Saltcrust Flats (drafted, `docs/biomes.md`) | No buried-desert layer. Skip a new layer; let Reliquary's brushable sand carry "dig through sand" | Wilderness |
| Terraria | Jungle + Underground Jungle | Dense, hostile growth; rare plants; a deep layer gated by a later boss | partial | Jungles and Verdigris Wilds in the Frontier (`docs/worldgen.md`), rubber trees, Glasshouse landmark, Sinkwater Karst (drafted) | The "later boss opens the deep jungle" shape is TF's biome locks (`families/twilight.md` "Act, gate"). No change | Frontier |
| Terraria | Ocean (world edge) | The edge of the world, sea life, a fishing boss | covered | The Boundary Seas, a wrapping ocean past the land's edge (`docs/worldgen.md` "The Boundary Seas"); oceans follow terrain in every ring; Aquamirae Ice Maze Acts 3-5 (`families/depths.md` "The Ice Maze"); Spawn's islands (`docs/biomes.md`); Tide fishing (`pack/ROSTER.md` Tide row) | none (the deep sea is a gap, below) | Frontier, pack |
| Terraria | Space layer (top of world) | Thin air, low gravity, star-born mobs | partial | Aether Acts 5-7 (`2026-11-29-the-aether.md`); orbit and the Moon at Act 9 (`acts-5-9-in-full.md` Act 9); vacuum hazard (`problems.json` `vacuum`) | No altitude rule in the overworld. Skip: Tectonic peaks + Aether already carry height | — |
| Terraria | Underground / Caverns layers | Deeper is richer and more dangerous | covered | One ore table by act and height (`docs/worldgen.md` "Ores: one table"); deep mine, Undergarden Act 4 below it (`families/undergarden.md`) | none | Wilderness |
| Terraria | Underworld | Lava world, a bottom boss summoned by a sacrifice | covered | Nether (Incendium, Amplified Nether) Act 4-5; the Foundry's furnaces cut into the Nether (`docs/worldgen.md` stack; story Act 4); `nether-heat` problem (`problems.json`) | none | pack, Frontier |
| Terraria | Corruption / Crimson (world evil) | **It spreads; contain it or lose ground; purify it** | partial (designed, not built) | The Dissonance: Act 2, block-tick conversion with a game rule, purified by the Harmonizer (a Create nozzle spraying tuned solution) (`design-doc/.../03-celestech-evaluation.md:156`); seeds in the Settling, creeping outward, faster after the Second Starfall (`families/bosses.md:195-198`). Issue #13 | **Make containment a problem, not a chore** (Thin spot 2): spread crosses only soil/stone that touches; a 2-wide air gap, running water or bellbronze edging stops it (condition: contact); add roads from husbandry (planted chime lilies hold ground nearby), alchemy (splashed tuned solution: a hand purifier), build (trench, edging), tech (Harmonizer), and from Act 8 the Starwake. Add a `problems.json` row. Act 2, Settling. | Frontier |
| Terraria | Evil chasms + Shadow Orbs / Crimson Hearts | Break three hearts in the evil to summon its boss and get its gifts | covered | Discord Hearts at the bottom of heart hollows chime, three broken call the Splinter Matriarch (`docs/bosses/03-splinter-matriarch.md:17-22`; README acts: "three Discord Hearts") | none | Frontier |
| Terraria | Hallow (hardmode, V-stripes) | A second spreading biome, hostile but "good", that fights the evil | covered (designed) | The Starwake: spreads from Second Starfall craters at half the Dissonance's rate on the same code; where they meet both stop on glassed stone; crater glass sown by hand starts a patch (`acts-5-onward-mechanics.md` "World systems") | none. Keep craters, not stripes | Frontier |
| Terraria | Glowing Mushroom biome | A biome of one resource, with its own mobs and a trader | covered (built) | Foxfire Hollows, a deep cave biome (`docs/biomes.md`): foxfire, Spore Cows, glowworms, spore air; replaced mushroom fields (Ian, 2026-11-30) | none | Wilderness |
| Terraria | The Dungeon | A huge guarded labyrinth, its guardian boss, keyed chests inside | partial | The Sunken Foundry at (0,0), ~115x115 labyrinth, Cast Lock vaults (`docs/worldgen.md` "Overworld"; `acts-5-onward-mechanics.md` "Cast Lock keys") | It reads as a mine, not a dungeon: [structures.md](structures.md) § Sketch 2, #1198 | Frontier |
| Terraria | Jungle Temple | Locked temple, the key from a boss, traps, an altar summon | partial | Overgrown Reliquary planned (`docs/worldgen.md` structure table); hangars sealed until a hangar key is cast (`acts-5-onward.md` Act 9) | none beyond the plan | Wilderness, Frontier |
| Terraria | Granite / Marble caves | A stone-themed cave with its own mob | covered (built) | Larvikite Caverns (Norway's Blue Pearl granite, schiller veins, stepped shrines) and Marble Galleries (veined marble, ruined classical colonnades), placed by depth (`docs/biomes.md`, `gen_cave_biomes.py`), each with full stone + 8-piece furniture sets and two guardians | none | Wilderness, Tinkers |
| Terraria | Spider nests | Webbed caves that slow and trap | partial | Old Workings (cave spiders) planned (`docs/worldgen.md`); Nyf's Spiders climb (`pack/ROSTER.md`) | none | — |
| Terraria | Bee hives | A hive inside the jungle: honey, a larva that calls a boss | partial | Apiary wayside with live bees (`docs/worldgen.md` "The wayside"), Heathmoor heather honey (`docs/biomes.md`), bee genetics | none (boss part is slice A's) | Wilderness |
| Terraria | Meteorite (falls, makes a hot crater) | **A star falls; race to it; take its ore while it's hot and guarded** | partial | Starfall craters start on `boss/tolling_ring` (`TollingRingEntity.java:30`) but no crater code exists; AE2 meteorites stand in "in every ring" until they land (`ledger/storage.csv:27`) | Build it as Thin spot 4 ("Starfall nights"): Act 1, Wake and Settling; condition: the crater is hot (Core heat) for a day | Frontier |
| Terraria | Shimmer / Aether pool | Dip items to transmute or uncraft | skip | — | Uncrafting is off (TF's table disabled, `families/twilight.md:54`); a dip-to-transform liquid would be a second alchemy | — |
| Terraria | Graveyard (many tombstones) | Where the dead gather, the place turns: fog, ghosts, its own trades | gap | GraveStone mod keeps your grave (`pack/ROSTER.md` GraveStone row); cold camps "one in three has a grave" (`docs/worldgen.md` wayside) | Thin spot 11, "Cold ground": S | Core |
| Terraria | Living trees | A giant hollow tree with a room and loot inside | covered | Elder redwoods are always hollow: spiral stair, chamber, loot barrel, root cellar (`docs/worldgen.md` "Redwood groves") | none | Wilderness |
| Terraria | Pyramids | A buried desert tomb with treasure | partial | Reliquary (built), an Artificer tomb half drowned in sand (`docs/worldgen.md` structure table): one hall, a ladder and one trap | The trap-filled pyramid: [structures.md](structures.md) § Sketch 1, #1196 | Wilderness |
| Terraria | Floating islands | Sky islands with a chest and a lake | covered | Minor floating islands in the overworld's sky; major ones in the Welkin with an aerie and sky chest, and sky lakes (`docs/welkin.md` "Floating islands"); Terralith skylands in the Outlands; the Aether | none | Wilderness, pack |
| Terraria | Gem caves | A cave lit with gems | partial | Rockhounding specimens in tors and erratics, geode nodules (`docs/biomes.md` "Finds"); Echo caverns microbiome planned Act 6 (`acts-5-9-in-full.md` Act 6) | none | Wilderness |
| Terraria | Ocean caves / underground ocean | A sea cave you swim into | partial | Sinkwater Karst flooded caves (drafted, `docs/biomes.md`); Alex's Caves Abyssal Chasm, Act 4 (`families/depths.md` "Acts by depth") | Folded into Thin spot 1 (the Deep) | Frontier |
| Terraria | Enchanted sword shrine | A rare shrine holding a weapon in stone | covered (planned) | Terramity's sword shrine (embedded sword) "to port" (`mods/terramity/FORK.md` table) | Its reward must be a prefab or material (rule 6) | Terramity port |
| Terraria | Underground cabins | Small abandoned rooms with a chest | covered | D&T crypt, house, deepslate camp (`docs/worldgen.md` "Held to the rings"); AC cabins (`families/depths.md`: cabin maps) | none | pack |
| Terraria | Hell ruins / houses | Ruined towers in the underworld | covered | Incendium structures; the Foundry's Nether landing (`docs/worldgen.md`) | none | pack |
| Terraria | Thin ice | Ice that breaks under a fall | skip | — | A fall cushion, not a verb; no block worth adding | — |
| Terraria | Mini-biome markers (marble, granite, spider, etc.) as a *kind* | Small distinct places inside a biome | covered | Twelve built microbiomes (`docs/biomes.md` "Microbiomes", `exile_wilderness:landform`) | none | Wilderness |

### 1b. Terraria worldgen mechanics

| Source | Thing | Its verb | Status | Where in our pack | Proposal | Owner |
|---|---|---|---|---|---|---|
| Terraria | Evil spread rules (grass, stone, sand, ice convert; gaps stop it) | Terrain decides where it goes, so you dig trenches | gap (no rule yet) | The Dissonance's spread is "a slow block-tick conversion with a game rule" only (`03-celestech-evaluation.md:156`) | Thin spot 2 | Frontier |
| Terraria | Purification (Clentaminator, powder, holy water, sunflowers) | Many tools of different reach turn the evil back | partial | Harmonizer only (tech); TF's Transformation powder is cut because it "breaks ... the Harmonizer, the one system that purifies Dissonance" (`families/twilight.md:83`). Alex's Caves' Conversion Crucible and biome treats are kept as "biome change, Alchemy" (`families/depths.md` "Kept with a verb") | Give the Conversion Crucible a tuned-solution recipe that returns Dissonance to its old biome in a small area: an alchemy road beside the Harmonizer, no new block | Frontier, Core |
| Terraria | Hardmode: the world converts | One boss kill rewrites the world: new spread, new ores, harder nights | covered (designed) | The Second Starfall: Dissonance speeds up, Starwake spreads, meteors seed Act 8 ore, the Eclipse, Starfall Muster, Hollowed split (`acts-5-onward.md` "Terraria's late game"; story Act 8). Act 8 vs 9 disagreement: see top | Reconcile the act in README and `families/bosses.md` | Frontier |
| Terraria | Smashing altars seeds new ore | Renewal of the old world by an act you take | covered (designed) | Meteor seeding: each Act 8 meteor leaves one finite vein (`acts-5-onward-mechanics.md` "Meteor seeding") | none | Frontier |
| Terraria | Ore choice per world (copper or tin, etc.) | Each world differs in its metals | skip | — | One item per element and alloy (rule 7); world variety comes from the rings and seeds | — |
| Terraria | Secret seeds (for the worthy, drunk world) | Alternate world rules chosen at creation | partial | Resonance modes: a "Dissonant world" and a "Hollow world" change bosses (`TollingRingEntity.java` javadoc) | Seeds themselves: skip, the ring layout is fixed by design | — |
| Terraria | Biome keys and biome mimics | Late biomes drop keys for locked dungeon chests; chests bite | covered (designed) | Cast Lock keys from cinder, echo, soot, star mobs (`acts-5-onward-mechanics.md`); cast mimics after the Seal breaks (`acts-5-9-in-full.md` Act 8) | none | Frontier |
| Terraria | Sky and background change by biome and progress | The sky tells you where you are and how far along | covered (designed) | "The sky" column per act (`2026-11-29-story-acts-0-10.md` act table), art batch 10 | none | art |

### 1c. Terraria events

| Source | Thing | Its verb | Status | Where in our pack | Proposal | Owner |
|---|---|---|---|---|---|---|
| Terraria | Blood Moon | A night the monsters open doors and the water turns; fishing pulls up horrors | partial | Enhanced Celestials' blood moon "left as it ships until the boot test" (`games-and-mods.md` Part 8 notes; `pack/ROSTER.md` EC row); proposed as "a Dissonance surge" (`games-and-mods.md` Part 3, EC row) | Thin spot 8, "the Sour Moon": S | Core, Frontier |
| Terraria | Solar Eclipse | A daytime event of elite monsters with rare drops | covered (designed) | The Eclipse, Act 8, one day in ten after the Seal breaks; Starborn elites drop Resonant motes (`invasions-and-defense.md` roster 10) | none | Legends |
| Terraria | Goblin Army | An army marches on your base; a progress bar; a resident moves in after | covered (built) | The Hollowed Muster (`legends/invasions/hollowed_muster.json`; `invasions-and-command.md` table) | none | Legends |
| Terraria | Pirate Invasion | **The attack comes from the sea**: ships land raiders along the shore | gap | No invasion arrives by water; the roster's 13 all march or fly (`invasions-and-defense.md` "The roster") | Thin spot 5, "the Wreckers": Act 4, coasts | Legends |
| Terraria | Frost Legion | A seasonal novelty army | skip | — | A holiday joke army; winter already has the Aurora night and blizzards | — |
| Terraria | Martian Madness | **A scout finds you; if it escapes, the tech invasion comes** | partial | Hangar crews, the tech invasion of Act 9 (`invasions-and-defense.md` roster 11); spotter kites are a war engine's adds (`acts-5-9-in-full.md` Act 9) | Thin spot 9, "Spotter kites": S | Legends |
| Terraria | Pumpkin Moon / Frost Moon | **You summon a night of escalating waves scored by kills; better loot the further you get** | gap | Invasions come by chance with a herald and stop at a fixed total (`invasions-and-command.md` table); the Recurrence is the boss rush, not a wave ladder | Thin spot 3, "the Long Toll": M | Legends, Core |
| Terraria | Old One's Army | **Defend a fixed object in lanes; it dies, you lose** | partial | Invasions target the town centre, stores, the loudest or the polluter (`invasions-and-defense.md` "target"), but losing is a timeout, not an object's death | Thin spot 6, "the Backlash" (defend the Harmonizer) | Legends, Frontier |
| Terraria | Slime Rain | A rain of one harvestable mob | partial | Moth Night (monsters x0.35, moths and fireflies swarm lights, jar-catchable) (`enhancedcelestials2core/lunar/event/moth_night.json`; `games-and-mods.md` Part 8) | none | Core |
| Terraria | Lunar events (four pillars with shields) | Kill enough of a pillar's creatures to drop its shield | covered (designed) | Each Reach's citadel is shielded until its mid-boss falls and enough Reach mobs die nearby (`acts-5-onward.md` Act 10) | none | Frontier |
| Terraria | Meteor fall | A meteor lands somewhere in the world, announced | partial | Act 1 craters designed, not built (see above); Act 8 meteors; "a fresh crater gets a map record and a fall announcement" (`acts-5-9-in-full.md` design table, meteor compass cut) | Thin spot 4 | Frontier |
| Terraria | Fallen stars at night | Stars fall at night; pick them up for mana | partial | Story: "Starfall nights begin: small shards come down again" (Act 1, `story-acts-0-10.md`); no code | Thin spot 4 | Frontier |
| Terraria | Lantern Night (after a boss) | A calm, beautiful night as a reward | covered (designed) | The Quiet after the Warden falls: no mob sound, no raid (`acts-5-9-in-full.md` Act 6); the quiet nights (built data) | none | Core |
| Terraria | Party | Townsfolk throw a party | partial | Harvest Moon opens the towns' Friendsgiving feast (`games-and-mods.md` shortlist 8; Fairy Lighting row in ROSTER) | none (people slice) | Commons |
| Terraria | Windy Day | Wind pushes you, kites fly, some mobs come | covered | WS&T wind, read through `Sky` (`docs/weather.md` "The split"); Paragliders ride updrafts (`pack/ROSTER.md`) | none | Core |
| Terraria | Sandstorm | Visibility drops; sand hurts in the open | covered (built) | Sandstorm grit wears armour and cuts a bare face (`docs/weather.md`) | none | Core |
| Terraria | Rain / Thunderstorm | Rain changes spawns, fishing, lightning | covered (built) | WS&T storms; local rain answered by `Sky`; wildfire and flash floods (`docs/weather.md`) | none (more than Terraria) | Core |
| Terraria | Blizzard | Cold in the open, low visibility | covered (built) | Blizzard frost under open sky; warm clothes, a Warm Belly dish or a fire answer it (`docs/weather.md`) | none | Core |
| Terraria | Torch God | A swarm punishes over-lighting | skip | — | A one-off joke; lighting has the rushlight and Resonance-palette rules | — |
| Terraria | Halloween / Christmas | Seasonal drops and decor | partial | Macaw's Holidays decor (`pack/ROSTER.md`); Aether holiday foods (`the-aether.md` "Food"); Serene Seasons | none | pack |

### 1d. Calamity

| Source | Thing | Its verb | Status | Where in our pack | Proposal | Owner |
|---|---|---|---|---|---|---|
| Calamity | Sulphurous Sea | A poisoned coast: the water itself doses you | gap | — | Folded into Thin spot 7 ("Sour rain") and the Deep: water near the Dissonance or over the pollution line carries the dose | Core |
| Calamity | Acid Rain event | **Rain that harms what stands under it; its own mobs** | gap | Pollution is built (`mods/exile-core/.../pollution/PollutionService.java`); smog is only a planned toxin dose by chunk (`acts-5-onward-mechanics.md` "Hazards") | Thin spot 7, "Sour rain": S | Core |
| Calamity | The Abyss (depth layers; breath drain by depth and darkness; pressure) | **Every layer down costs more air and light; you build or bring both** | gap | Deep ocean content exists (Abyssal Chasm Act 4, Hullbreaker Act 5, `families/depths.md`; Drowned Resonator planned Hardlands deep ocean, Act 5, `docs/worldgen.md`), and the submarine is kept at Act 4-5 (`ledger/depths.csv:273`), but no depth rule | Thin spot 1, "the Deep": M | Core, Frontier |
| Calamity | Astral Infection (spreads from a fallen meteor) | A meteor-born biome that spreads | covered (designed) | The Starwake (see Hallow) | none | Frontier |
| Calamity | Brimstone Crag | A fire biome in the underworld | covered | Incendium's Nether biomes; Terramity Scorched Caves (igneostone, lava deltas) ported (`mods/terramity/FORK.md`) | none | pack, Terramity |
| Calamity | Sunken Sea | A calm, glowing underground sea | partial | Sinkwater Karst (drafted); Abyssal Chasm | Folded into Thin spot 1 as its shallow, friendly layer | Frontier |
| Calamity | Planetoids | Small floating rocks in the sky with ores | covered | Terralith skylands, the Aether, CelesTech asteroid missions (`acts-5-9-in-full.md` Act 8) | none | pack |
| Calamity | Arsenal Labs | **Locked tech ruins: doors open when you power them** | partial | Workshop ruins (planned, `docs/worldgen.md` #43), Cast Lock vaults, hangars opened by a cast key | Thin spot 10, "Powered vaults": doors test a delivered quantity, as the Reach gates do (`problems.json` `reach-gates`) | Frontier |
| Calamity | Shrines (small structures holding an accessory) | A find in each biome | covered | D&T keyed combat shrines climbing per act (`docs/worldgen.md`); Legendary Monsters' structures (`pack/ROSTER.md`); Terramity sword shrine | none | pack |
| Calamity | Death-mode biome hazards (heat, cold, darkness) | The biome itself wears you down | partial | Blizzard frost, sandstorm grit, wildfire (built, `docs/weather.md`); ash air, muffling, smog designed (`acts-5-onward-mechanics.md`); harder worlds via Resonance modes (`TollingRingEntity.java`) | The missing piece is the `AREA` exposure trigger (top), then each hazard is one data row. Darkness: folded into the Deep | Core |

### 1e. Thorium, Spirit, Starlight River, Avalon, Redemption, SotS, Confection

| Source | Thing | Its verb | Status | Where in our pack | Proposal | Owner |
|---|---|---|---|---|---|---|
| Thorium | Aquatic Depths (an underwater cave biome under the ocean) | Swim down into a breathless cave biome | partial | Abyssal Chasm under deep ocean, Act 4 (`ledger/depths.csv:346`) | Thin spot 1 | Frontier |
| Thorium | Blood Chamber and other mini-biomes | Small themed rooms with a chest | covered | Microbiomes and wayside (`docs/biomes.md`, `docs/worldgen.md`) | none | — |
| Thorium | Ore biomes (ore found in one biome) | Go to a place for its metal | covered | Biome-guaranteed materials (`docs/worldgen.md` "Only gating biomes are guaranteed"); one exotic per Reach | none | Wilderness |
| Thorium | Event additions (blood-moon and boss events) | More nights with their own monsters | partial | Thirteen invasion rosters (`invasions-and-defense.md`) | Covered by the Sour Moon | — |
| Spirit | Briar | An overgrown, thorny forest | covered | Verdigris Wilds (`frontier/.../worldgen/biome/verdigris_wilds.json`), Hazel Coppice | none | — |
| Spirit | Spirit biome (hardmode light biome with layers) | A second "good" spreading biome | skip | — | The Starwake is the one counter-biome; a second would be rule 1 | — |
| Spirit | Asteroid belt (world edge, low gravity) | Float and mine rocks at the edge | covered | CelesTech asteroid missions (`acts-5-9-in-full.md` Act 8); the overworld's land ends at 10,000 in the Boundary Seas (`docs/worldgen.md` "The Boundary Seas") | none | pack |
| Spirit | Jelly Deluge | Jellyfish come in; a harvest night | covered (built) | Glow Tide: coasts glow, jellyfish inshore (`enhancedcelestials2core/lunar/event/glow_tide.json`) | none | Core |
| Spirit | Mystic Moon / Calm Night | A peaceful night for critters | covered (built) | Moth Night, Aurora (`enhancedcelestials2core/lunar/event/`) | none | Core |
| Spirit | The Tide | **An ocean invasion: the sea rises against the shore** | gap | — | Merged with the pirate row: Thin spot 5 | Legends |
| Spirit | Aurora | A lit night sky in the cold | covered (built) | Aurora (`enhancedcelestials2core/lunar/event/aurora.json`) | none | Core |
| Spirit | Luminous Ocean | Glowing coast | covered (built) | Glow Tide | none | Core |
| Starlight River | Vitric Desert (glass desert, a glass forge temple) | Heat makes glass; a crystal desert temple | partial | Stormglass Erg: lightning fuses sand into fulgurite (`docs/biomes.md`); Reliquary | none | Wilderness |
| Starlight River | Permafrost temple | An ice temple of puzzles | covered | Ice Maze (Aquamirae), TF Aurora Palace (`acts-5-9-in-full.md` Act 6) | none | pack |
| Starlight River | Overgrow (ability shrines) | Movement abilities from shrines | skip | — | Ruled out: "movement belongs to ParCool, the accessories and wings" (`games-and-mods.md` Part 8 "Left out") | — |
| Avalon | Contagion | A third world evil | skip | — | The Dissonance is the one evil | — |
| Avalon | Tropics | An alternate jungle | skip | — | Terralith's jungles | — |
| Avalon | Hellcastle | A castle in the underworld | covered | Incendium Sanctum, Nether fortresses (`acts-5-9-in-full.md` Act 5) | none | pack |
| Redemption | Wasteland (a radioactive zone after a nuke) | A place where the ground doses you | partial | Alex's Caves Toxic Caves, Act 8 (`families/depths.md`); radiation by distance and shielding (`problems.json` `radiation`); AC's own Irradiated is a `hook` row | Use the `AREA` trigger to give the Toxic Caves the pack's radiation dose so one radiation exists | Core |
| SotS | Planetarium (a star temple in the sky) | Read the stars in a sky structure | covered | Starfall Observatory (built), the Orrery, the Starwatch island (`docs/worldgen.md`; `acts-5-9-in-full.md` Act 8) | none | Wilderness |
| SotS | Pyramid | A big trapped tomb | partial | Reliquary (small) | #1196 | Wilderness |
| Confection | Candy Hallow | A sweet alternate Hallow | skip | — | Vanilla-plus rule: no candy palettes (`docs/worldgen.md` "First rule"); Candy Cavity already covers candy | — |

**Counts (rows above, 90):** covered 43 (10 of them designed or planned, not yet built), partial 29, gap 8, skip 10.

## 2. Thin spots

Ranked by value: what plays most often, fills an empty act, and plugs into the most existing systems. Each uses only
our names and the Starfall story.

1. **The Deep (pressure, air and light by depth).** Act 5, deep oceans in the Hardlands and below (the Drowned
   Resonator, the Abyssal Chasm). *Verb:* every ten blocks below the surface drains breath faster and adds a pressure
   dose, worse in the dark; you bring air and light down, or build them there. *Condition:* water depth and light level
   (the `AREA` trigger with a depth band). *Lenses:* gear (Tinkers breathing and fluid-tank modifiers, which already
   replaced Create's backtank, `ledger/create-core.csv:309`), tech (the kept AC submarine), build (a sealed room
   underwater holds air: the Act 9 sealed-room rule arriving early as a diving bell), alchemy (a breath draught), magic,
   knowledge (a sounding chart). *Hook:* the order sank its resonators where water deadens a ring, hiding them from the
   Hollow Star: the first hint of the Warden's lesson. **M**. Add a `problems.json` row. *Landed (#1170, call 2
   default (a)):* two `area` sources in Core's `exile/exposure/core.json` (the Deep, and the dark Deep at light 7 or
   less), biome tag `#exile_core:exposure/the_deep` (deep oceans, the Abyssal Chasm): from 24 blocks below sea level
   with water over the head, one band more every 10, each squeezing 2 air ticks a second and dosing a new pressure
   sickness (cured by sleeping in a sealed room). Air at the head (a sealed room, a diving bell) and the AC submarine
   keep it off; Respiration and water breathing answer the breath. *Landed (#1299):* a Tinkers tank of oxygen worn
   tops up breath under water (Exile Tinkers `BreathingTank`), and Tide's depth meter reads the Deep's band.
2. **Containing the Dissonance.** Act 2, the Settling, faster at Act 8. *Verb:* the sour ground creeps by contact;
   you decide where it stops. *Condition:* contact (soil and stone touching; air gaps, running water and bellbronze
   edging don't carry it). *Lenses:* tech (Harmonizer), build (trench, edging), husbandry (chime lilies hold ground),
   alchemy (splashed tuned solution; the Conversion Crucible), and from Act 8 the Starwake. *Hook:* the order's own
   bellbronze was made to keep tune; its edging still does. **S** (rules on the spread #13 already owes), plus a
   `problems.json` row.
3. **The Long Toll (a summoned, escalating night).** Act 6 to 7. *Verb:* you choose the night: ring a great bell and
   what the Hollow Star sends comes in waves that climb while you hold; stop when you like, the deeper wave pays more.
   *Condition:* score held across waves. *Lenses:* fight, summon (sentries), tech (turrets), build (killing ground),
   people (the Command Post), magic. *Hook:* the order called stars down with bells (story spine 1); ringing one at night
   still calls. On the invasion framework: `when: summoned`, waves past the file's last repeat with a step up, drops by
   wave. Distinct from Aequus's Demon Siege (left out, Part 8) because it upgrades nothing. **M**. *Landed (#1171):*
   `legends/invasions/long_toll.json`, roster 17 in [invasions-and-defense.md](../../invasions-and-defense.md), with
   default (a) taken for call 3: the summon is a sound level (bell sounds within five seconds at a town at night adding
   up to 4.5: a netherite or bronze bell alone, or three village bells), the fifth wave climbs 15% a wave to the
   fifteenth, a second toll or first light makes the wave on the field the last, and coin pays by wave.
4. **Starfall nights.** Act 1, the Wake and Settling, after the Tolling Ring. *Verb:* watch the sky; a shard falls, and
   you race to its crater before it cools and before others reach it. *Condition:* the crater is hot for a day (Core
   heat). *Lenses:* move (get there), gear (heat), people (the survey post's bearing), knowledge (the Weatherwise-style
   warning). *Hook:* already canon ("small shards come down again"). Replaces the AE2 meteorite stand-in
   (`ledger/storage.csv:27`) and gives sky stone and the inscriber presses their home. **M** (one event, one crater
   feature; the Act 8 meteor reuses it).
5. **The Wreckers (an invasion from the sea).** Act 4, coastal towns. *Verb:* they land anywhere along the shore, not
   at the gate, so the waterfront is the wall. *Condition:* the shoreline (a role, `lander`, that comes from water).
   *Lenses:* build (sea wall, a boom across the harbour), tech (CBC coast guns), fight, people (a lit Lighthouse
   landmark heralds them a night early). *Hook:* drowned crews of the barges the Settlers lost (the Foundered barge,
   `docs/worldgen.md` structure table), out of the Ice Maze. One new role, roster 14. **S-M**. *Landed (#1172):*
   `legends/invasions/wreckers.json`, roster 15 in [invasions-and-defense.md](../../invasions-and-defense.md): drowned
   and tortured souls, all `lander`s, each coming ashore at one of the landing points found on sixteen bearings (the
   first dry ground in from open water), where the Drowned Muster rises at one spot on the water on a new moon. Drop:
   gunpowder, the coast guns' powder. *Landed (#1295):* the herald lights the shore (a light at night over every
   landing point till they come, standing in for the unbuilt Lighthouse landmark), and a harbour boom (chains or Dusty
   Decorations' buoys across the water, `#exile_legends:harbour_booms`) closes the landings behind it.
6. **The Backlash (defend a working machine).** Act 2 to 3, at the Dissonance's edge. *Verb:* the Harmonizer has to run
   uninterrupted for a time; the Dissonance sends shardlings at it, and if it breaks the ground takes back what it
   cleaned. *Condition:* the machine's health and running time. *Lenses:* build, tech (turrets), summon (the Spark post),
   magic (wards), fight. *Hook:* the Dissonance answers being tuned. One field on the invasion file: `target: block` with
   loss on its death. **S**. *Framework landed (#1172):* `"target": "block", "block": {"id", "health"}` on the
   invasion file (machine found among block entities, struck by invaders that reach it, the invasion lost when it
   is gone). The Backlash file itself waits on the Harmonizer and the shardlings (#13).
7. **Sour rain.** Act 2 over the Dissonance, Act 7 over smog. *Verb:* a storm that passes over sour or polluted ground
   rains its dose: crops wilt, copper turns, people under the sky sicken. *Condition:* open sky, a storm overhead (`Sky`),
   pollution or Dissonance beneath. *Lenses:* build (roofs, glass), alchemy (clearbreath draught exists,
   `SicknessSources.java:162`), tech (scrubbers lower the line), magic, knowledge (the forecast). *Hook:* where the
   Hollow Star pulls, even the rain goes sour. **S**, once the `AREA` trigger exists. *Act 7 landed (#1172):* an
   `area` source in Core's `exile/exposure/core.json`, lung sickness 0.003 a second under the open sky while a
   thunderstorm is over a chunk at or past 0.25 pollution (Smog Night's line); any roof keeps it off, a respirator
   stops nine tenths, the clearbreath draught wards it. Waiting: the Act 2 rain over the Dissonance (#13, once the
   sour ground has a biome tag or a pressure to test), and crops wilting and copper turning under it (block effects,
   not an exposure).
8. **The Sour Moon.** Act 2 on, replacing Enhanced Celestials' blood moon. *Verb:* one night the Dissonance pushes
   out: its mobs walk past its edge and try doors, and Dissonant fish bite. *Condition:* being outside walls near sour
   ground. *Lenses:* build, fight, stealth. *Hook:* the Hollow Star's glow points at the Dissonance (story Act 2 sky).
   **S** (Enhanced Celestials data plus Frontier spawns). *Waits on #13* (no Dissonance mobs to push out yet). The
   pack now runs Enhanced Celestials 2, so the replacement is data: override
   `enhancedcelestials2defaultlunarevents:enhancedcelestials2core/lunar/event_probability/blood_moon.json` (and
   `super_blood_moon.json`) with an empty `dimensions` map to retire the blood moon, and add
   `exile_core:enhancedcelestials2core/lunar/event/sour_moon.json` with its modifiers (sky and moon colour, name,
   `force_surface_spawning`, `block_sleeping`) and an `event_probability` like Core's Moth Night; the Dissonance's
   spawns and door-trying come with its mobs.
   **Written 2026-12-13, not compiled or booted (#1172):** the blood moon and super blood moon are retired by empty
   `dimensions` overrides in `datapacks/exile-progression`; Core's `exile_core:sour_moon` (lilac moon, monsters x1.5,
   surface spawning, no sleep) rolls in their place; Frontier's `dissonance/SourMoon` pushes a pack of shardlings at
   any player within 96 blocks of the Dissonance, and those shardlings open wooden doors; Legends' `WorldScore` plays
   T06; the landfall node is now "The Sour Moon". Not built: Dissonant fish biting on the night.
9. **Spotter kites (the scout that must not get home).** Act 9. *Verb:* a hangar crew's kite finds a town; kill it
   before it flies back, or the crew musters. *Condition:* the kite reaching the hangar. *Lenses:* fight (ranged), tech
   (a turret with the storm lens), stealth (keep it from seeing you). `when: scout_escaped` on the hangar crews. **S**.
10. **Powered vaults.** Act 3 on, Artificer workshop ruins. *Verb:* a vault door opens to delivered rotation, current or
    heat, the same test as the Reach gates. *Condition:* a quantity delivered. *Lenses:* tech, magic, alchemy (heat).
    *Hook:* the order's doors stopped when the Resonance did; give them power the Star can't drink. **S**.
11. **Cold ground (where Iterations died).** Act 1 on. *Verb:* where several graves lie close (cold camps, a player's
    own deaths), the ground turns cold: fog, a few restless dead at night, and a reagent for alchemy's dark draughts.
    *Condition:* graves within a radius. *Lenses:* fight, alchemy, magic (Grave bell). *Hook:* the pods rebuild you, and
    what's left of earlier Iterations stays. **S**.
12. **The `AREA` exposure trigger (the enabler).** Not a thin spot by itself, but 1, 7 and the Redemption row, plus
    the already designed ash air, smog and muffling, all wait on it. One enum value and a place predicate (biome tag,
    dimension, depth band, pollution, open sky under a storm) in `ExposureTable`. **S**. *Landed (#1169):* the
    `area` trigger (`body/AreaExposure.java`, predicate `exile-rules` `body.Area`), with ash air as its first rule.

## 3. Calls for Ian

1. **How the Dissonance is held.** (a) Slow spread, Harmonizer only, a game rule to stop it; (b) spread by contact that
   terrain and several lenses can stop, with a `problems.json` row (**recommended**); (c) off by default, on for a
   harder world. Default: (b).
2. **The Deep.** (a) A depth hazard (breath, pressure, darkness by depth) at Act 5 with a sealed-room diving bell
   (**recommended**); (b) no rule, the oceans stay Aquamirae and Alex's Caves content. Default: (a).
3. **The Long Toll.** (a) In: a bell-summoned night of escalating waves on the invasion framework, Act 6 to 7
   (**recommended**); (b) out, since the Recurrence and returning invasions already give repeat fights. Default: (a).
4. **The Wreckers.** (a) A fourteenth invasion from the sea at Act 4 with one new role (**recommended**); (b) only a
   `from: sea` field, so existing invasions sometimes land on the coast. Default: (a).
5. **The blood moon.** (a) Replace Enhanced Celestials' with the Sour Moon (**recommended**); (b) keep it as it ships;
   (c) turn it off. Default: (a).
