# Acts 5 to 10: a content plot, our own and other mods' (2026-11-29)

For Ian's verdicts (issue linked at the foot). Nothing here is in the pack until it has one. Ian asked for "a mix of
original content and new content to flesh it out", and to look at Terraria for ways to fill the holes and shape the
progression. The rules are the usual ones: one system per job, verbs not numbers, a place on the map, all gear is
Tinkers, every material has one verb ([material-roles.md](../progression/material-roles.md)), every mob has a Systema
name, and we take Terraria's shapes, never its names, bosses or art.

**What is already fixed and not reopened here.** Each act's boss, gate, core, tech and world (design document,
"Progression map" and "Boss roster"; the act table in [progression/README.md](../progression/README.md)), the late-game
mod wave in [2026-11-29-late-game-holes.md](2026-11-29-late-game-holes.md) (#451, 29 mods for Acts 4 to 9), the Reach
gates (#461 to #464), the rung 5 bosses (#181) and Afterlight (#182). This plot places those and fills what's left.

Two companion docs go with it: [the story through Acts 0 to 10](2026-11-29-story-acts-0-10.md) and [how Acts 5 to 10
play](2026-11-29-acts-5-onward-mechanics.md) (fights, world systems, hazards, the Reaches as places, the finale).

**Where the holes are.** The matrix ("Where everything sits") has no Survive, Settle or Store at Act 5, almost nothing
at Act 6, no Survive, Settle, Move, Magic or Fight at Act 7, no Survive, Settle, Build or Magic at Acts 8 and 9, and
nothing at all at Act 10 (#434). Acts 10 and 11 are now one final act, Act 10 (Ian, 29 Nov 2026), and Acts 5 to 9
are where the work is: [Acts 5 to 9 in full](2026-11-29-acts-5-9-in-full.md) gives each one a full kit.

**How to read the tables.** *Source*: **Ours** (a new piece in one of our mods), **Pinned** (a mod already in the pack,
used in a new place), **#451** (a row of the late-game wave; its verdict decides), **Port** (no 1.21.1 build yet),
**Rows** (it exists or is designed, it only needs its matrix and ledger rows). *Size*: S (data or one block), M (a
mob, a structure or a small system), L (a dimension or a boss).

## Five patterns that fill most holes

Each is one small thing per act, on a system that already exists, so a hole is filled by data, not by a new mechanic.

1. **One rescued resident per act.** The Archivist and the Mechanist set the pattern at Act 4, and every Reach already
   has one. Each act gets a town folk found in its place, who moves in and sells or repairs that act's things.
   Frontier data on Commons' townsperson system. *(Terraria: residents who arrive as you progress.)*
2. **One invasion per boss rung, not every rung.** The invasion framework and the Hollowed Muster exist (#422);
   Ian's open call on #423 asks for more per rung. Proposed: Acts 5, 7, 8 and 9, a new roster each, no new code.
   *(Terraria: the goblin and pirate armies, and the events that follow bosses.)*
3. **One hazard per act, answered by building or a Tinkers modifier.** The design document's hazards row (cold,
   heat, toxins, radiation; lead and fur lining, the respirator) already holds most of them; each act names one.
4. **One place per ring.** [biomes.md](../biomes.md) has drafted Hardlands (5 to 6) and Outlands (7 to 9) biomes and
   microbiomes; this plot assigns them to acts, plus two new ones.
5. **Rows for what already exists.** About a third of the holes are bookkeeping: content that is designed or pinned
   but has no matrix row at its act (listed per act as **Rows**).

## Terraria's late game, and what we borrow

| Terraria's shape | Our version | Lands at |
| --- | --- | --- |
| Beating the gate boss changes the world: two new biomes carve stripes across the map | The Ender Dragon's Seal Shard starts the Second Starfall: the Dissonance speeds up (already designed), and a counter-biome, the **Starwake**, spreads from each new crater and fights it. Same block-tick spread code as the Dissonance | Act 8 |
| Smashing altars seeds new ores into the old world | Each Second Starfall meteor seeds a small vein of Act 8 ore around its crater, through the ore table. The finite world gets renewal by event, not a generator | Act 8 |
| Biome mobs drop the summon materials (souls) | Starwake and hardened Dissonance mobs drop **Resonant motes**, the shared ingredient of the three war-engine summons | Act 8 to 9 |
| Three mechanical bosses, any order | Already ours: the Siege Loom, the Cannon Walker and the Drill Abbot (rung 9). This plot gives each a hangar and an arena rule | Act 9 |
| Biome keys open locked dungeon chests | The Sunken Foundry already has dead-end vaults behind **Cast Locks**. Each late biome's mobs rarely drop a key cast in its material, and one deep vault opens per key. No new structure | Acts 5 to 9 |
| A temple locked until a boss drops its key | The war engines' hangars stay sealed until a meteor's Resonant motes are cast into a hangar key | Act 9 |
| Night and day events with their own drops (moons, eclipse) | **Storm nights** (Act 5, the Orrery's weather), **Smog nights** (Act 7, from pollution), the **Eclipse** (Act 8, a daytime event after the Seal breaks). Each is an invasion roster on a sky condition | 5, 7, 8 |
| Celestial pillars whose shields drop when you kill enough of their creatures | Each Reach's citadel is shielded until its mid-boss falls and enough Reach mobs are killed nearby. The four Reaches are already our pillars | Act 10 |
| Four fragments craft the endgame | Already ours: one exotic per Reach, the four keys | Act 10 |
| Boss-tier crafting stations | One station upgrade per act at the existing stations (the Forge, the Arcana bench); the last is the Starforge from Afterlight | 5 to 11 |
| The angler's daily fishing quests | The act's resident asks for one fish from that act's waters, paid in coin and a lure. Data on Commons and Fishing | 5 to 10 |

## Act 5: Overworld bosses ("Heat and Storm")

Spine: the Slag Regent (Nether) and the Gale Orrery (storm peaks), Mowzie's bosses, Twilight Forest beside them.
Every act from 5 to 9 also has a full kit in [Acts 5 to 9 in full](2026-11-29-acts-5-9-in-full.md).
Cobalt, Nether alloys, netherite, manyullyn, hepatizon, Cinderite. Gold coin. Ring: Hardlands.

| Pillar | Source | What | Plugs into | Size |
| --- | --- | --- | --- | --- |
| Fight | Ours | The Slag Regent and the Gale Orrery (#181) | Frontier, Leads' Act 5 chapter | L |
| Fight | Ours | **Storm night** invasion: Orrery-called sky raiders on thunderstorm nights after the Orrery falls | Invasions (#422), WS&T storms | S |
| Survive | Pinned | Storm fronts and tornadoes (WS&T), with its Deflector gated to Cinderite | Core climate, #480 | S |
| Survive | Ours | **Ash air** in basalt deltas and soul valleys: Core's toxin hazard, answered by the respirator modifier | Core hazards, Exile Tinkers | S |
| Settle | Ours | **Rail towns**: a Create train station in a town counts as a town building, and two towns on one line share a market | Commons market, Create trains (Act 5) | M |
| Settle | Ours | Resident: the **Stoker**, found at the Nether landing; repairs Cinderite and sells superheat fuel | Commons townsfolk | S |
| Power | Ours | **Lava exchanger**: a Cinderite plate over Nether lava heats a boiler and slowly cools the source to basalt. Heat without fuel, but it uses up the lava | Create steam, the finite world | S |
| Make | Rows | Tinkers Nether alloys in the foundry, Create's superheated tier from Regent's Ember | ledger rows exist; matrix rows missing | S |
| Store | Rows | Create packages and frogports, if their ledger act is 5 (README says logistics at 4 to 5); otherwise Store stays empty here on purpose | create-core.json | S |
| Explore | Pinned | Twilight Forest, Mowzie's structures, the Ice Maze; the Hardlands biomes Smokewater Hollows and Tusk Steppe | biomes.md, #327 | Rows |
| Explore | Ours | **Fumarole field** microbiome (drafted): sulphur, steam, the ash-air hazard in small | biomes.md | S |

## Act 6: The Warden

Spine: the Warden rework, the Sculk Tuning Bell, the Otherside. Echo-bearing ores. Gold coin.

| Pillar | Source | What | Plugs into | Size |
| --- | --- | --- | --- | --- |
| Survive | Ours | **Muffling**: long time near sculk dulls your hearing (game sounds fade, footsteps of mobs go silent). Answered by tuned ear-cups, an accessory with echo shard | Accessories, a client sound filter; fills "Act 6 has no hazard" | S |
| Make | Ours | **Echo's verb: relay.** Echo-bearing metal is the ingredient of whatever senses or signals at range: wireless wire relays, the sculk radar, the Resonance theodolite | Wiring (#22), material roles | S |
| Explore | Rows | The Resonance theodolite (Act 6 survey device, designed): ore regions, area monster levels | Maps (#520) | Rows |
| Explore | #451 | DnT Ancient City Overhaul; the Otherside (pinned) | — | Try |
| Move | #451 | Immersive Machinery's Copperfin submarine: the first underwater travel | Aquamirae oceans | Try |
| Magic | Pinned, #451 | The eldritch school (designed); Ars Creo spell turrets on contraptions; Discerning the Eldritch's spells | magic-by-act | Rows, Try |
| Settle | Ours | Resident: the **Delver**, caged in the Ancient City; sells echo maps and repairs sculk gadgets | Commons townsfolk | S |
| Build | Rows | Deeper and Darker's gloomslate and sculk stone as a Chipped group | decor | S |
| Fight | Ours | Biome-key vault: Otherside mobs rarely drop an **echo key** for one Cast Lock vault in the Foundry | The Foundry's Cast Locks | S |
| Power, Store | — | Empty on purpose: FE and AE2 wait for the Wither | — | — |

## Act 7: The Wither

Spine: the fortress altar, the Nether Star, AE2, Oritech power, oil and diesel, the first infinite sources.

| Pillar | Source | What | Plugs into | Size |
| --- | --- | --- | --- | --- |
| Fight | #451 | Eternal Nether's Catacombs (the Wither's court) and Wither: Reincarnated (the fight) | — | Try |
| Fight | Ours | **Smog nights**: once a region's pollution passes a line, soot-wraith raids come for the worst polluter. This is the bible's "raids drawn by pollution", made concrete | Core pollution, invasions | S |
| Survive | Ours | **Smog** reaches the body: the Hg and As toxins from Act 7 industry, answered by the respirator and by scrubbers on the stacks | Core hazards and pollution | S |
| Settle | Rows | The gene lab (designed: write an earned trait into another organism) | Bees and genetics (#54), Oritech fork | Rows |
| Settle | #451 | Simple Greenhouses, climate under glass | Core crop climate | Try |
| Move | Ours | Industrial vehicles on diesel: skid steer, excavator, dump truck (#381), on the asphalt that is already Act 7 | Offroad, TFMG | M |
| Magic | #451, Rows | Create Ars Nouveau (Source heats basins), Ars Technica; legendary ink and the Starcharm (designed). Gate them with a Nether Star or certus reagent | magic-by-act | In, Try |
| Explore | Ours | **Tar pits** microbiome in the Outlands: crude seeps you find with the theodolite, so oil has a place on the map | Oritech oil, biomes.md | S |
| Explore | #451 | Hellish Trials; Repurposed Structures' Nether set | — | Try |
| Settle | Ours | Resident: the **Refiner**, found in a ruined fortress camp; sells plastics and repairs AE2 parts | Commons | S |

## Act 8: The Ender Dragon (Hardmode)

Spine: the Seal Shard starts the Second Starfall. End and asteroid ores, platinum. The diamond chip coin.

| Pillar | Source | What | Plugs into | Size |
| --- | --- | --- | --- | --- |
| Explore | Ours | **The Starwake**: a counter-biome spreading from each new crater, starlit grass and pale glass, which overwrites the Dissonance where they meet. The Harmonizer can steer it | Dissonance spread code, Frontier | M |
| Make | Ours | **Meteor seeding**: each Hardmode meteor seeds a small vein of platinum or an End ore around its crater | The ore table, #451's Oh My Meteors | S |
| Fight | Ours | **The Eclipse**: a daytime event after the Seal breaks; Starborn elites that drop Resonant motes | Invasions, the sky | S |
| Survive | Rows | Radiation from fission (designed), with lead lining; borrow #451's Nuclear Radiation model and Geiger counter | Core hazards, Oritech reactor | S |
| Settle | Ours | Resident: the **Astronomer**, found on an End island; sells star charts and pays for meteor finds | Commons, the star chart (designed) | S |
| Settle | #451 | Dragon Mounts Remastered, as husbandry only | Husbandry (#330) | Try |
| Build | #451 | Schematic Energistics; Building Gadgets 2 | AE2, the Oritech network | In, Try |
| Magic | #451 | Ars Additions (4 pieces), Not Enough Glyphs, Ars Controle | — | In, Try |
| Explore | #451 | MES, Repurposed Structures' End set | Nullscape | In, Try |

## Act 9: The second wave

Spine: the Siege Loom, the Cannon Walker and the Drill Abbot, any order, each at its buried hangar; CelesTech's space
tier, orbit and the Moon; the Stellar Cannon's frame.

| Pillar | Source | What | Plugs into | Size |
| --- | --- | --- | --- | --- |
| Fight | Ours | The Siege Loom, the Cannon Walker and the Drill Abbot: fights planned in `docs/bosses/13` to `15`. Each summon takes Resonant motes and its own core part | Frontier, CBC | L |
| Explore | Ours | Three **hangars**, one per engine, buried in the Outlands (Stonewood Barrens, Stormglass Erg's edge, deep under the Tusk Steppe), sealed until a hangar key is cast | Frontier structures, Cast Locks | M |
| Fight | Ours | **Hangar musters**: woken engine crews raid the nearest town once per hangar opened | Invasions | S |
| Settle | Ours | **Sealed rooms**: the room scanner learns "sealed" (an airlock door counts as a door), so homes and greenhouses score on the Moon | Core room scanner, Rocketnautics vacuum | M |
| Survive | Rows | Space rations and sealed greenhouses (designed, bible row 9) | Core food | Rows |
| Magic | Rows, Port | Implants as Act 9's magic, the mana pool from CelesTech implants (magic-by-act fix 8); Ars Omega as the fourth glyph tier | Iron's mana | Rows, Port |
| Build | Ours | Regolith: one Moon stone family drawn by vanilla rules, a Chipped group | decor | S |
| Settle | Ours | Resident: the **Pilot**, found in a hangar; repairs rockets and sells fuel | Commons | S |

## Act 10, the final act: the four Reaches

Spine (designed): four dimensions at Nether or End scale, any order, each behind its own tech gate (#461 to #464),
each with three or four biomes, about eight mobs, three structures including a citadel, a mid-boss, a boss and key,
an exotic, fish, an accessory, a rescuable resident and a currency drop. Below is one card each, kept to one hazard and
one signature verb per Reach. Mods already in the pack carry much of the work, so each Reach is mostly our data.

| | The Gearward (motion) | The Kiln (heat) | The Stormwire (current) | The Prism (light) |
| --- | --- | --- | --- | --- |
| Biomes | Stalled Works (gear islands), the Gust Shelf (open sky, updrafts), Pendulum Gardens (brass vines) | The Glass Sea (molten glass), Slag Reefs, the Ember Steppe (cooled glass, cracked) | Spire Forest (copper spires), the Charged Flats (shallow water that carries current), the Thunderhead (above the clouds) | Crystal Steppes, the Umbral Grove (things hide in shadow), Mirror Lakes (reflections show hidden paths) |
| Hazard and answer | Gusts throw you; heavy Tinkers armour resists them and wings ride them | Radiant heat through Core's climate; kiln-glaze lining | Standing in water or wearing bare metal arcs you; the Act 1 Grounding band comes back as the answer | Glare blinds, shadow hides; tinted lenses (the Act 2 focus lens line) |
| Signature verb | Ride turning gears: gear blocks carry you like Create belts | Fish and wade the molten glass with Pyrrhium gear | Route lightning: rods and Fulgurium wire steer strikes into machines | Turn mirrors to send a beam that opens doors |
| Mods doing the work | Create, Exile Tinkers wings and gliders; Aeronautics for any moving island, if Sable's tick cost allows | Tinkers' molten glass fluid for the sea; the smeltery | WS&T storms as the Reach's permanent weather; the energy wires | CelesTech star radar and optics |
| Mobs (named in the Systema) | Cogmites (critters, terrarium), ratchet hounds, winders, brasswing birds | Glassfin (fish), slagback crabs, cinder moths (bug net), bellows imps | Arc eels, static moths, coilback spiders, conductor sentries | Lumen moths, prism snails, refractors, shadow stalkers |
| Mid-boss guarding the citadel | The Governor, which spins faster as it's hurt | The Annealer, which you must heat-shock | The Capacitor, discharged into a grounded spire | The Occultor, which eclipses the light |
| Boss and key | The Escapement, Key of Motion | The Crucible Wyrm, Key of Heat | The Arc Tyrant, Key of Current | The Prism Choir, Key of Light |
| Exotic and its verb | Tensium: stores motion in springs and flywheels | Pyrrhium: heat without fuel | Fulgurium: lossless power and signal | Prismium: light into power; the Cannon's lens |
| Resident | The Horologist | The Glassblower | The Lineman | The Lens-grinder |

The mid-boss and boss fights are planned in `docs/bosses/16` to `19`, which own them; the rows above are the places.

Terraria's pillar rule ties the card together: the citadel's shield drops only when the mid-boss falls and enough of
the Reach's mobs are killed near it, so each Reach plays as a short act, not one fight.

**Build order.** The design document says one Reach per release. Proposed order: the Stormwire first (WS&T, the energy
wires and the Grounding band already exist, so it needs the least new code), then the Kiln (Tinkers fluids), the Prism,
and the Gearward last (moving islands are the performance risk). Each Reach gets its own issue under #434.

## Act 10, the end: the Dark Realm

Spine (designed): the four keys fired from the Stellar Cannon; a starless void of drifting rubble; the approach and
the arena only; the Hollow Star; the Ledger ends.

| Pillar | Source | What | Plugs into | Size |
| --- | --- | --- | --- | --- |
| Explore | Ours | **The approach**: drifting rubble you cross while Nullium unmakes the blocks you place behind you, so you can't build a bridge and must keep moving | Frontier dimension | M |
| Fight | Ours | **The Hollow Star**: one phase per Reach force (motion, heat, current, light), each echoing that Reach's boss, then a last phase of its own. Fought by the whole group | Frontier | L |
| Make | Ours | Nullium's verb, **unmake**: a Nullium tool deletes blocks with no drop, the last Build tool, earned only by winning | Exile Tinkers | S |
| After | Ours | Afterlight and the Recurrence (#182); the Starforge as the last station | Frontier | L |

## Calls for Ian

1. The five patterns: yes to residents per act, invasions at 5, 7, 8 and 9, a hazard per act?
2. The Terraria borrowings: the Starwake counter-biome, meteor ore seeding and Resonant motes at Act 8?
3. The Reach cards: are the four hazards and verbs right, and is the build order Stormwire, Kiln, Prism, Gearward?
4. Anything here that is "too extra" to strike now.

Verdicts go on [#533](https://github.com/cybersicilian/friendsgiving-mc-27/issues/533). Once he answers, each accepted row becomes an issue (or a box on an existing one: #181, #182, #381, #434, #461 to
#464), and the **Rows** entries go into `docs/progression/matrix/*.json` so `check_matrix.py` shows the acts filled.
