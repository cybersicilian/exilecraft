# Inspiration wave, 2026-11-29: the late-game holes

**Settled (2026-11-29, #451).** Ian handed the verdicts to agents under the design rules. The "Proposed" column now
holds each verdict; the reasons are in `docs/progression/DESIGN-CALLS.md` § "late-game holes wave". Each In, Try and
Borrow row gets an issue of its own.

Mods for Ian's verdict. Nothing here is in the pack until it has one. The rules are the same as the
[games and mods wave](2026-11-29-games-and-mods.md): one system per job, verbs not numbers, a place on the map,
all gear is Tinkers, and every mod is renamed and retextured to the style guide.

**Why this wave.** The compatibility matrix (`docs/progression/matrix.md`, "Where everything sits") is thick at Acts 0
to 4 and nearly empty after them: no Magic past Act 5, no Move at Acts 6, 7 and 9, no Fight at Act 7, Explore down
to one subsystem at Acts 6 and 7 and none at 9, Survive and Settle at zero or one from Act 4 on. Acts 10 and 11 are
the pack's own Reaches and Dark Realm (#434), so no mod is proposed for them.

Every row was checked on 2026-11-29 for a NeoForge 1.21.1 build, on Modrinth's API or the CurseForge file list
(CF-only mods are marked). Mods the earlier waves already checked or decided are not repeated.

## Shortlist: most value for the work

1. **MES (Moog's End Structures)**: 25 vanilla-block End structures, with no items. This is the answer to "what is there to find in the End" at Act 8.
2. **Immersive Aircraft**: built, fuelled aircraft (biplane, airship, cargo airship) with ordinary entities and no physics library. Sable and Create Aeronautics were pinned again on 2026-11-29 (commit `21be136d`, with idle physics), so this is now the fallback if Sable's tick cost comes back, not a second flight family beside it.
3. **Ars Creo and Create Ars Nouveau**: spell turrets ride Create contraptions, and Source heats Create basins. Two small mods that root the magic in tech.
4. **Eternal Nether's Catacombs**: the Wither's court, with elites that keep vanilla's silhouette. It fills Fight at Act 7.
5. **Schematic Energistics**: the schematicannon pulls from AE2 and autocrafts what is missing. Act 8 building on systems that already exist.
6. **Not Enough Glyphs and Ars Additions (trimmed)**: contingency glyphs, Mark/Recall and the Ender Source Jar. Ars' Act 7 and 8 tier.
7. **Weather, Storms & Tornadoes**: storm fronts you can see coming, and a Deflector you build to push them away. A hazard at Act 5 and later that building answers.

## Magic, Acts 6 to 9

| Mod | Version, date | License | Act | What it adds, and what it plugs into | Cuts and risks | Proposed |
| --- | --- | --- | --- | --- | --- | --- |
| [Ars Creo](https://modrinth.com/mod/ars-creo) | 5.4.0, 2026-05-24 | ARR | 6 | Spell turrets and Source jars ride Create contraptions, so a moving drill can cast Break or Harvest | Cut the Starbuncle Wheel (a second SU source). Boot-test it with Create 6.0.10 | In |
| [Create Ars Nouveau](https://modrinth.com/mod/create-ars-nouveau) | 1.20.6, 2026-08-10 | MIT | 7 | The Sorcerer Blaze Burner: Source heats basins and boilers, and Source Tubes raise it to superheated. Resonance becomes Create heat | Small mod, nothing to cut | In |
| [Not Enough Glyphs](https://modrinth.com/mod/not-enough-glyphs) | 4.6.4, 2026-11-25 | LGPL-3.0 | 7 to 8 | Contingency glyphs (a stored spell fires when its condition happens), the Trail and Plane forms, and Omega propagators: Ars' tier III utility | Cut the SpellBinder (a second spellbook) and Plow. Gate contingencies behind the archmage book | In (glyphs only) |
| [Ars Additions](https://modrinth.com/mod/ars-additions) | 21.3.0, 2026-02-18 | LGPL-3.0 | 8 | The Ender Source Jar (your base's Resonance, reachable anywhere), the Mark/Recall and Retaliate glyphs, and the Wixie Enchanting Apparatus, which automates the apparatus | Cut the chunk-load ritual (Outpost Deeds owns chunk loading), the Warp Index (AE2 owns remote access) and its structures | In (3 pieces; Mark/Recall cut, no teleport) |
| [Ars Technica](https://www.curseforge.com/minecraft/mc-mods/ars-technica) (CF only) | 2.7.6, 2026-02-18 | GPL-3.0 | 7 | Glyphs that run Create recipes by hand (crush, press, polish, pack, carve), a Focus of Transmutation and the Runic Spanner | Cut its armour. Thread of Pressure becomes a Tinkers modifier | Out (rule 2) |
| [Ars Controle](https://modrinth.com/mod/ars-controle) | 1.6.16, 2026-09-10 | LGPL-3.0 | 8 | The Warping Spell Prism sends a spell anywhere, across dimensions. The Warp Scroll Holder is a portal you switch on and off | Cut the Scryer's Linkage (it duplicates AE2 P2P) and the Temporal Sensor. Check the warp portal against the travel rule | Out (no teleport, #29) |
| [Discerning the Eldritch](https://modrinth.com/mod/discerning-the-eldritch) | 1.4.6-1.21, 2026-11-20 | ARR | 6 | Iron's eldritch spells tied to sculk: Silence, Rift Walker, Conjure Gaoler. Echo-shard recipes give the Warden act a magic | Keep the spells and recipes. Cut its mobs, boss, weapons and books. Needs Ace's Spell Utils and AzureLib | Out |
| [Ars 'n Spells](https://www.curseforge.com/minecraft/mc-mods/ars-n-spells) (CF only) | 3.4.3, 2026-11-27 | ARR | All | Not a tier. Its "ISS Primary" mode makes Ars draw from Iron's one mana bar, which is what #383 asks for | Switch off cross-casting and cross-school scaling. The Ars version it supports on 1.21.1 is unverified, so boot-test it | Out (#383 done) |
| [Animus](https://modrinth.com/mod/animus) | 5.2.26, 2026-11-10 | MIT | 7 to 9 | Neo Vitae sigils you hold and toggle: cleanse, repair, a ghost form, Nature's Leach | Its rituals, weapons and accelerator are a second set. It's MIT, so we can copy 3 or 4 toggles into Exile Core | Borrow |
| [Starbunclemania](https://www.curseforge.com/minecraft/mc-mods/starbunclemania), [Ars-Botania](https://modrinth.com/mod/ars-botania) | 1.5.9; 1.2.0 | GPL-3.0; MIT | 3+ | Source as a fluid, and Source and mana converted both ways: the fluid faces that the Resonance Bridge (#384) needs | Cut the Starbuncle jobs | Out (#384 done) |

Still empty: nothing ties magic to the Wither directly. Gate Act 7 by recipe instead: a Nether Star or certus reagent
for Create Ars Nouveau and Ars Technica. **Port candidates:** Ars Omega (1.19.2, a fourth glyph tier and the natural
Act 9 tier) and Botanical Machinery (1.20.1, machines that run Botania's crafting).

## Move and Build, Acts 6 to 9

| Mod | Version, date | License | Act | What it adds, and what it plugs into | Cuts and risks | Proposed |
| --- | --- | --- | --- | --- | --- | --- |
| [Immersive Aircraft](https://modrinth.com/mod/immersive-aircraft) | 1.7.0+1.21.1, 2026-10-17 | GPL-3.0 | 6 to 8 | Aircraft built from crafted engines, sails, boilers and hulls, with recipes from Create, Alloyed steel, TFMG plastic and platinum, running on furnace fuel. The biplane is Act 6, the airship and cargo airship Acts 6 to 7, the quadrocopter Act 8 | Ordinary entities, so it carries none of Sable's tick cost. With Aeronautics back (21be136d), it would be a second flight family: keep it as the fallback, or give it only the acts Aeronautics leaves empty. Cut its weapon upgrades (Create Big Cannons owns artillery). Check that its fuel config can read the Exile Core fuel table | Hold (fallback for Aeronautics) |
| [Schematic Energistics](https://modrinth.com/mod/schematic-energistics) | 1.5.6, 2026-11-07 | MIT | 8 | A Cannon Interface: the schematicannon draws blocks from AE2 and autocrafts the missing ones and its gunpowder | Small mod, nothing ticks per block | In |
| [Immersive Machinery](https://modrinth.com/mod/immersive-machinery) | 0.2.3+1.21.1, 2026-10-10 | GPL-3.0 | 6 | The Copperfin submarine with sonar (nothing covers underwater travel yet) and the Tunnel Digger, a slow fuelled borer | Cut the Bamboo Bee and the Redstone Sheep. Give the digger a steel gate, because it overlaps Create drills and Ultimine | Try (Copperfin only) |
| [Building Gadgets 2](https://www.curseforge.com/minecraft/mc-mods/building-gadgets) (CF only) | 21.1.1, 2026-10-24 | MIT | 8 | Building and Exchanging gadgets that run on FE, charged from the Oritech network, with End ore and platinum recipes. An MIT AE2 addon exists | Cut Copy-Paste, Cut-Paste (the schematicannon owns copying) and Destruction. It overlaps Ars' place glyph, so tech or magic: Ian's call | Out (tech builds with the schematicannon) |
| [Create Configured](https://modrinth.com/mod/create-configured) | 1.3.5, 2026-10-29 | MIT | 8 | Per-train speed profiles set at the station; the fast ones burn twice the fuel. Gate them to electric trains on Pantographs. This is high-speed rail with a cost; no maglev mod exists on NeoForge 1.21.1 | A numbers knob, but in a screen we already keep. It can also switch train collisions off, which helps the server | Out (rule 2) |
| [Dragon Mounts Remastered](https://modrinth.com/mod/dmr) | 1.9.2, 2025-09-07 | PolyForm-NC | 8 | The Ender Dragon's egg hatches a mount you raise, breed by biome and cross into hybrids: husbandry as late travel | Cut the whistle (cross-dimension recall breaks the travel rule). Flight overlaps the aircraft. One egg per kill is tight for a group | Out (rule 1) |

Act 9 needs no new travel mod: tag the Flügel Tiara (`botania:trinkets`) and CelesTech's asteroid missions as
`move` in the matrix. Act 9 Build stays empty.

## Explore and Fight, Acts 6 to 9

| Mod | Version, date | License | Act | What it adds, and what it plugs into | Cuts and risks | Proposed |
| --- | --- | --- | --- | --- | --- | --- |
| [MES – Moog's End Structures](https://modrinth.com/mod/mes-moogs-end-structures) | 2.1.1, 2026-09-17 | LGPL-3.0 | 8 | 25 vanilla-block End structures (Phantom Citadel, Ender Spire, crashed mega ships, Manuscript Shrine, Astral Meteorite). Server side only, with no items. Chests go to Lootr with Act 8 loot | Check that it places on Nullscape's islands | In |
| [Eternal Nether](https://modrinth.com/mod/eternal-nether) | v21.1.3, 2025-07-10 | MIT | 7 | The Catacombs, a Wither-shaped ruin of Wither Skeleton Knights, Corpors, Wraithers and Wex: the Wither's court near the altar. Bestiary pages, drops for brewing and a wither modifier | Switch off the Piglin Manor and Citadel. Cut the bell, shield and cutlass. It's MIT, so we can fork it. This moves it up from "Maybe" in the hostile-mobs wave | In (pinned on main, 6ee089de) |
| [Wither: Reincarnated](https://modrinth.com/mod/wither-reincarnated) | 1.0.5, 2026-07-15 | ARR | 7 | The Act 7 rung's fight gets better: a terrain-wrecking first phase, a laser, a charge you stun with a shield, skulls you can knock back | Test the first phase against the arena and land claims | Try |
| [Repurposed Structures](https://modrinth.com/mod/repurposed-structures-forge) | 7.5.22, 2026-08-20 | LGPL-3.0 | 7 to 8 | Only its End set (mineshaft, outpost, pyramid, shipwreck) and its Nether pyramid and outpost | Switch off everything in the overworld (YUNG's has it) and the End and Nether ancient cities (the Warden stays at Act 6). Check its strongholds for End portal frames | Out |
| [Hellish Trials](https://modrinth.com/mod/hellish-trials) | 1.0.5, 2026-01-11 | ARR | 7 | Trial chambers in the Nether, with their vault loot rewritten to Act 7 coins and modifier materials | Little documentation, so check what it spawns in a test world | Out |
| [DnT Ancient City Overhaul](https://modrinth.com/mod/dungeons-and-taverns-ancient-city-overhaul) | v2, 2024-08-11 | ARR | 6 | A bigger ancient city with houses, alarm towers and archaeology rubble, beside Deeper and Darker | Rewrite its iron and diamond gear loot. Check that the portal frame to the Otherside survives | Try |
| [Oh My, Meteors!](https://modrinth.com/mod/ohmymeteors) and [Oh, My AE2 Meteors!](https://modrinth.com/mod/ohmyae2meteors) | 1.6.1, 2026-11-20; 0.1.0, 2026-11-29 | MIT; GPL-3.0 | 9 | The Second Starfall as AE2 meteorites that really fall and leave craters. It reuses `ae2:meteorites`, so there is no second meteor system | Cut its lasers and its own meteor types. The addon was released the day we checked it, so fall back to borrowing the idea if it's unstable | Try |

On hold: [Echoes of the End](https://modrinth.com/mod/echoes-of-the-end-structures) (8 more End structures), in case MES leaves the End too sparse.

## Survive and Settle, Acts 4 to 9

| Mod | Version, date | License | Act | What it adds, and what it plugs into | Cuts and risks | Proposed |
| --- | --- | --- | --- | --- | --- | --- |
| [Weather, Storms & Tornadoes](https://modrinth.com/mod/weather-storms-tornadoes) | 2.8.7, 2026-05-24 | ARR | 5+ | Storm fronts, tornadoes and sand and snow storms, which form where biome temperatures meet (Core's climate). The Deflector block pushes them off a base. It suits the Stormwire | Keep one wind vane (Supplementaries'). Its leaves overlap Particular. Keep snow buildup off. Profile the particles with spark | In (in the pack) |
| [Macaw's Lights and Lamps](https://modrinth.com/mod/macaws-lights-and-lamps) | 1.1.5, 2025-12-07 | ARR | 3 to 7 | Lighting tiers for the room scanner's lamp category, with recipes gated on brass, Create glass and Resonance | Same author as Macaw's Furniture, which is in. Some overlap with Create Deco lamps | In (in the pack) |
| [Simple Greenhouses](https://modrinth.com/mod/simple-greenhouses) | 2.0.0, 2026-10-08 | MIT | 5 to 7 | One controller multiblock (rich soil under glass) that grows crops faster with fertilizer and water: "climate under glass" on the way to Act 9's sealed greenhouses | It must obey Core's crop climate table. 584 downloads and one author, but it's MIT, so we can fork it | Try |
| [Smart Feeding Troughs](https://modrinth.com/mod/smart-feeding-troughs) | 1.2.0, 2026-05-28 | MIT | 4 | Hopper-fed troughs that feed only animals ready to mate and stop at a population cap, which matches Core's regional populations | Check it against Farm & Charm's troughs (accepted): keep one | Out (one trough) |
| [Better Fishtanks](https://modrinth.com/mod/better-fishtanks) | 1.4.2, 2026-10-30 | ARR | 4 | Working aquariums whose fish need feeding and lay eggs: the critter terrarium at its next size, and a decor row | The Aquarist Table is a menu. Needs Mint Lib | Try |
| [Nuclear Radiation](https://modrinth.com/mod/nuclear-radiation) | 1.0.23 beta, 2026-11-26 | MIT | 8 | Radiation from real units (source activity, shielding by block density, dose), a Geiger counter and a dosimeter, for Oritech fission at Act 8 | Its HUD is close to a second meter, and protection must be Tinkers lead lining | Borrow (the model and the Geiger into Core's hazards) |

Still empty: Act 6 (the Warden) has no survival hazard. A sculk hazard looks like Frontier's own work.
Brewin' and Chewin' also came up, but at Act 1; another session is already weaving it in (with the guns).

## Checked and left out

- **Magic:** Ars Elemental (heavy; borrow its forms and foci), Cataclysm: Spellbooks, Wandering Wizardry, Ars Énergistique, Ars Ocultas, Ars Trinkets, Wind's Spellbooks, Paladin Spells, Masterful Botany and Extra Botany Revived (need a different Botania port), Asterism Arcanum (too young; borrow distance spells).
- **Move and Build:** Simple Planes and the Immersive Aircraft addons, Iron Jetpacks, Simply Jetpacks 2, grappling hooks and ziplines (ParCool), construction wands and Effortless Building (Building Gadgets does the job), Mining Gadgets, BuildPrint, Moving Elevators.
- **Explore and Fight:** Stellarity, Enderscape and Unusual End (they fight Nullscape), End Remastered (its eyes take over the End gate), Bosses'Rise, the full Dungeons and Taverns (an End portal frame and elytra vaults), Integrated Dungeons and Structures (good, but mid-game overworld), Better Archaeology (overlaps #315), Explorify, Structory, Moog's Nether Structures, Not Enough Trials, Withering Heights.
- **Survive and Settle:** Botany Pots (ticking pots, no climate), Create Nuclear, Radiach, Medical Remedies, Another Furniture, the End and Nether Delight addons (Garnished has them), Create: Big Pharma (borrow its research fragments), Pillager and Better Caravans, Fairy Lights (Fairy Lighting is already proposed).
- **Port candidates:** Ars Omega, Botanical Machinery, The Outer End, Better Trial Chambers.
