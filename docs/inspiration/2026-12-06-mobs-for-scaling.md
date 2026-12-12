# Inspiration wave, 2026-12-06: mobs for scaling and later progression

Ian, 2026-12-06: "Let's make a list of Terraria mobs and mobs from other games that we can implement here to add
scaling or use as inspiration for further progression."

Terraria's enemies are already audited one by one in [progression/terraria/enemies.md](../progression/terraria/enemies.md)
(77 rows, 11 thin spots, Ian's calls of 2026-12-04). This list doesn't repeat it. It takes what Terraria and other
games do to make enemies **scale** (the same world getting harder in a way you can read) and the mobs from other games
that fit acts we haven't filled. As in every wave: we take verbs and shapes, never names, art or exact designs, and
every row is held to [progression/README.md](../progression/README.md) § "Rules every family follows" (verbs not
numbers, lean per piece, soft gates, plug into what exists).

**Status: a proposal.** Nothing here is decided or built. § 4 holds the calls for Ian.

## 1. How enemies scale: patterns worth taking

What we already have: `MobLevels` writes a level band by place and act; Starborn (Act 8) and Dissonant (Act 2)
variants are designed as trait rolls (thin spots 1 and 2); bosses have trials; MineTorio's biters evolve on
pollution. The rows below say what each pattern would add on top.

| # | Pattern | From | What the player reads | Fit here | Status |
| --- | --- | --- | --- | --- | --- |
| P1 | **Elite affixes** | Risk of Rain 2 (blazing, glacial, overloading, malachite elites), Diablo and Path of Exile rares and champion packs | A glowing mob with an icon: you know its one extra trick before it uses it | Fold Dissonant and Starborn into **one affix table** keyed by act and place. Each act opens one or two affixes (Act 1 *burning*, Act 3 *charged* that arcs to metal armour, Act 5 *shielding* that covers its pack, Act 6 *hushed* that makes no sound, Act 8 Starborn's tricks). An affixed mob shows its icon over its head (icons before words) and drops a little more of its act's material | extends thin spots 1-2 |
| P2 | **Tiers that add a verb, not a number** | Rain World's lizards (each colour hunts differently: climbs, jumps, packs, hides, spits), Deep Rock Galactic's glyphids (grunt, guard, praetorian, oppressor, dreadnought) | Same silhouette, and the higher form does a new thing you must answer | A **rule for every family we add**: its later-act forms gain a behaviour, never only health. The colour/kit is the tell. BotW's red-blue-black-silver bokoblins and Skyrim's draugr ranks are the number version of this and are what we avoid | new rule (README) |
| P3 | **Growth stages** | Subnautica's juvenile and adult leviathans, Ice and Fire's dragon ages | You meet the young early and learn its tell; you meet the grown one later | Generalises Ian's sand-swimmer call (one model at two sizes, enemies.md call 2) to any big species: young in the act it appears, grown two or more acts later, same bestiary page | extends thin spot 5 |
| P4 | **The world answers what you do** | Don't Starve (tree guardians wake when you fell too many trees; a punisher comes for killing too many gentle creatures), RimWorld (deep drilling wakes an insect hive), Deep Rock Galactic (noise brings a swarm), Noita (breaking the shrine summons its guardian) | You caused it, so you can avoid it or prepare | One **provocation** rule: a per-region counter for an action, a threshold, and a spawn. Rows: the Act 6 excavator and core drill wake a hive in the rock; clear-felling a stand wakes a grove warden; over-hunting one species brings its predator in force. Telegraphed first (ground tremor, a creaking canopy), never instant | new (Core) |
| P5 | **Dormant clusters** | RimWorld's mechanoid clusters, Breath of the Wild's dormant guardians | A visible threat that sleeps until you touch it; you pick the time | Artificer automata in their ruins sit cold until a cell is taken or power reaches them. Reuses the golem cell slot ([automata.md](../automata.md)) as the wake trigger | new (Frontier) |
| P6 | **Roaming field elites** | Elden Ring's night riders and tree sentinels | A named elite on the road at night; you can ride around it or fight it | One elite per region patrols the Via Romana at night, its level the region's act. Its kill is the region's road bounty (#1177). Close to the Hollowed outrider (thin spot 9) | new (Frontier) |
| P7 | **An early elite you beat later** | Dark Souls' black knights, Elden Ring's opening sentinel | "Not yet": a fair fight you lose now and win on return, with a reward worth coming back for | A soft gate, unlike Terraria's unkillable Dungeon Guardian (skipped in bosses.md). One per act-0-2 region, levelled two acts up, guarding a chest of the next age's material | new (Frontier) |
| P8 | **Break the armour first** | Hades' armoured elites, Monster Hunter's tenderising | A bar you strip before damage lands; the right weapon strips it fast | Armoured elites take blunt (or the damage kind their page names) on a separate armour bar. Gives blunt its verb (material roles) and reads on PartedMob plates | new (Core) |
| P9 | **Your killer remembers you** | Shadow of Mordor's nemesis captains, DCSS player ghosts, Dark Souls invaders | The mob that killed you comes back with a name, a scar and your dropped item | A Hollowed or bandit mob that kills a character takes a name from Peoples, a rank, and the item; it hunts that character and shows on the Ledger's wanted page. A character's death site may leave a ghost with its kit for others (multiplayer). Uses Legends' existing nemesis tie ([exile-ai.md](../exile-ai.md)) | new (Legends) |
| P10 | **Tempered reruns** | Monster Hunter's tempered and arch-tempered monsters | A boss you know, harder, with a new move and better parts | After the Seal (Act 8) beaten bosses can come back Starborn: one new move, part breaks that drop Starborn parts. Boss trials record both | new (bosses) |
| P11 | **Seasonal giants** | Don't Starve's winter and autumn giants | A giant that comes with the season and smashes what's built | One giant per local winter in each hemisphere ([seasons.md](../seasons.md), #2322), walking toward the biggest settlement in range. Base defence and invasions already exist to meet it | new (Legends) |
| P12 | **A sealed elite you choose to free** | Path of Exile's essence monsters | A risk you opt into for a crafting reward | A mob locked in a crystal in ruins. Break it and it fights empowered; it drops an essence of its affix, used where P1's affix materials go | new (Core) |
| P13 | **A rift that widens while you fight** | Path of Exile's breaches | Kill fast and it grows and pays more; stall and it closes | Echo-world rifts (Exile: SCP's specimens) open as a ring that grows with each kill inside it and closes on a timer | new (Exile: SCP) |
| P14 | **Scale by players present** | Terraria Expert/Master (boss life per player), Diablo | The fight is as hard with four as with one | Elites and bosses take a health share per character within range. The pack is mostly played multiplayer | check: no rule found in docs |
| P15 | **Old places harder on return** | Terraria's post-Plantera dungeon | The place you cleared teaches new enemies later | Covered: the Foundry by verb, `deep_act8` (thin spot 3) | covered |
| P16 | **Evolution by pollution** | Factorio | Industry calls its own enemy | Covered: MineTorio biters (factory-sim direction) | covered |

## 2. Mobs from other games, by act

Each row is a creature shape and its one verb, placed where our acts lack it. Names are the source's.

| Act | From | Mob | Its verb | Our version |
| --- | --- | --- | --- | --- |
| 0-1 | Valheim | Greydwarf brute and shaman | A forest band: one hits, one heals the others | A woodland pack where killing the healer first is the lesson. Drops bark and resin for Act 0 crafts |
| 1 | Rain World | Green and pink lizards | A predator that climbs walls and ceilings | First climbing predator; teaches that height isn't safety. A P2 family root |
| 1-2 | Don't Starve | Tree guardian | Fell too much, the forest stands up | P4's grove warden. Slow, burns, drops living wood for Act 2 magic |
| 2 | Hollow Knight | Mantis tribe | A hostile people who respect you once you beat their lords | A faction whose standing turns by deed, not gifts: beat their champion and their village opens to trade (faction standing exists) |
| 2-3 | Deep Rock Galactic | Cave leech | Hangs from the ceiling and pulls you up | Undergarden and deep caves; light the ceiling to see it |
| 3 | Subnautica | Crabsquid, ampeel | Drains or shorts electric gear | The Act 3 electric age's enemy: a water creature whose pulse empties FE in armour and tools nearby. Bronze-cased (weatherproof) parts resist it, which gives bronze another reason |
| 3-4 | Monster Hunter | Great Jagras | A ravenous one that swallows prey whole and swells | A PartedMob whose belly is the weak part when full |
| 4 | Valheim | Fuling camps | A camp of a people guarding the age's metal | A Hollowed or bandit camp sitting on the Act 4 ore; clearing it is a soft gate to steel. Ties to districts and open pits |
| 4-5 | Deep Rock Galactic | Bulk detonator | Explodes and digs a crater for you | A slow bloated cave mob: kill it near ore to strip-mine; kill it near your base and lose the base. Act 5 explosives |
| 5 | Elden Ring | Night rider | Roams the road at night | P6 |
| 5-6 | Deep Rock Galactic | Glyphid praetorian, oppressor | Armoured front, soft back; the swarm's tank | P2 and P8: the hive's guard caste that P4's drilling wakes |
| 6 | RimWorld | Insect hive | Deep drilling wakes it; it spreads jelly | P4 at the excavator, Act 6 prospecting. Jelly is food and an Alchemy base |
| 6 | Subnautica | Reaper leviathan | Roars before it comes; the sea at depth is its | The Boundary Seas' deep bands; P3's grown form of a juvenile met at Act 3 |
| 7 | Subnautica | Warper | Teleports you and removes what doesn't belong | An Artificer enforcer near clean rooms, P5's cluster |
| 7-8 | Breath of the Wild | Guardian stalker | Ancient machine; aim at the eye to stop the beam | Artificer automaton; its eye is a PartedMob part, the beam is fairly warned |
| 8 | Path of Exile | Essence monster | Sealed and empowered by choice | P12 |
| 8+ | Monster Hunter | Tempered monsters | The old boss, harder | P10 |
| 9 | Subnautica / Starbound | Moon fauna | A low-gravity hunter that leaps far | Moon mobs that use the gravity: long leaps, slow falls, knockback that sends you far (#943 is the Moon) |
| 10 | Terraria | Lunar pillar rosters | Elemental rosters behind a shield | Covered by Reach incursions (enemies.md) |

## 3. Shortlist, ranked

Nothing here is a new system unless it says so. Sizes as in the triage (S, M, L).

| # | What | Act | Size | Owner | What done looks like |
| --- | --- | --- | --- | --- | --- |
| 1 | **One affix table** (P1, with P12's essence as its chase) | 1+ | M | Core | Dissonant and Starborn are rows of one table keyed by act and place; affixed mobs show an icon; each affix has a page in the bestiary's traits |
| 2 | **"Tiers add a verb" as a family rule** (P2) | all | S | docs | README rule 2 text, built-family audit (0 number-only forms), and `wall_skink` climbing predator line (Acts 1-6) landed in `docs/progression/README.md` & `balance/roster.json` (#3374) |
| 3 | **Provocation spawns** (P4) | 1+, 6 | M | Core | One region counter rule with three data rows: felling, over-hunting, deep drilling; each telegraphed |
| 4 | **Nemesis killers and player ghosts** (P9) | 1+ | M | Legends | A killer mob is named, ranked and keeps the item; the Ledger lists it; a GameTest kills a player and checks the promotion |
| 5 | **Electric-draining sea mob** | 3 | S | Frontier | One mob whose pulse drains FE nearby; bronze parts resist; a bestiary page |
| 6 | **Road elites at night** (P6) | 2+ | S | Frontier | One elite per region on the Via Romana at night, its kill a bounty |
| 7 | **Scale by players present** (P14) | all | S | Core | Elites and bosses take health per character in range; a config table |
| 8 | **Tempered reruns** (P10) | 8+ | M | bosses | One boss returns Starborn with a new move; the trial screen shows both |
| 9 | **Seasonal giants** (P11) | 3+ | L | Legends | One giant per hemisphere's winter that walks on the nearest big settlement |

## 4. Calls for Ian

1. **Affixes:** fold Dissonant and Starborn into one affix table that opens by act (P1)? Recommend yes: one table,
   one icon set, every act gets a little.
2. **Tiers add a verb:** make it a rule that a family's later forms must add a behaviour, not only health (P2)?
   Recommend yes; it is rule 2 ("verbs, not numbers") applied to mobs.
3. **Provocation:** should the world answer felling, over-hunting and deep drilling with spawns (P4)? Recommend yes,
   always telegraphed.
4. **Nemesis:** should a mob that kills a character come back named and holding the item (P9)? And may a dead
   character's ghost fight other players? Recommend the first; the ghost is optional.
5. **Which of the rest to file as issues** (rows 5 to 9 of § 3).

## Checked and left out

- **Procedural megabeasts with a history** (Dwarf Fortress): the design doc rules out forgotten beasts by name
  (`docs/handoff/design-doc/08-living-world.txt`), and our bosses are authored.
- **Part spoor and tracking** (Monster Hunter): dropped by Ian on 2026-11-29 ([games and mods wave](2026-11-29-games-and-mods.md)).
  Part breaks themselves came back with Monster Expansion (2026-12-03).
- **Procedurally assembled monsters** (Starbound): too extra for what it adds; PartedMob is authored per species.
- **Number-only colour tiers** (Breath of the Wild, Skyrim): see P2; we keep their readability, not their maths.
- **An unkillable punisher** (Terraria's Dungeon Guardian): skipped in bosses.md; P7 is the fair version.
