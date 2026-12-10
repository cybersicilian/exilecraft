# Strategy: one frame for every act, and who builds what (2026-12-05)

On 5 Dec 2026 Ian started ten design sessions from the "Game design roadmap" session:
- each age has a new process and core material;
- each age has its own boss;
- towns get merchants, traders and roads;
- base defence and RTS;
- the CK3 layer;
- emergent dungeons and questlines;
- immersive blocks as multiblocks;
- skeuomorphic processing tiers, the GregTech tools and a parts bin;
- better food;
- more of the simulation moved into the sim core.

Two other sessions ran alongside them: "Progression planning" and the perk icons. This page merges what those sessions found and what Ian decided into one strategy. It sits above the plans for each topic. Each topic keeps its own plan; this page decides what they share.

- What Ian decided: [design-calls-strategy-1205.md](../progression/design-calls-strategy-1205.md).
- The mod capability evaluation behind the per-act table: [mod-capabilities-1205.md](mod-capabilities-1205.md).
- The progression order (close Acts 1-9, then the content the Acts 5-10 plot kept, then Act 10) is still [progression.md](progression.md).

## 1. The frame: every act has the same eight slots

An act is complete when each slot below is filled by something no earlier act had. The slots come from five places:
- the signature ([signatures.md](../progression/signatures.md));
- the core material and process ([ages.md](../progression/ages.md));
- the boss ([bosses/ages.md](../bosses/ages.md));
- the resident, the invasion and the place ([design-calls-acts-5-10.md](../progression/design-calls-acts-5-10.md));
- the logistics grade (this page, § 3).

| Act | Signature (kind) | Core material: its verb | New process | Boss: body verb | Resident | Invasion | Logistics grade |
|---|---|---|---|---|---|---|---|
| 0 | water wheel (siting) | copper: carries power | casting | none (Ian) | | | kelp belt on a shaft |
| 1 | brass (combining) | brass: precision | alloying | Tolling Ring: off the ground on the beat | | | kelp belt, funnels |
| 2 | steam engine (balancing) | silver: wards and mirrors (from galena by cupel) | cupellation | Splinter Matriarch: unstring her | | | brass-laced belt, brass tunnels |
| 3 | overhead lines (transmission) | neodymium: polarity | electrolysis (**partial**, #2294) | Mossback Engine: lead its burrow into the piers | | | drive pulley (wire, speed control), arms |
| 4 | frogport (routing) | steel: quench and temper | heat treatment | Foundry Keeper: quench it | | | steel-mesh belt, packages, frogports |
| 5 | timetable (coordination) | netherite: upgrade in place | upgrading in place | Slag Regent + Gale Orrery (both required) | | Cinder Host | trains, cargo stations |
| 6 | bucket wheel (prospecting) | echo shard: hushed | prospecting | Warden, reworked: pass the noise | Delver (#1074) | | listening shelf (#1589) |
| 7 | clean room (purity) | silicon: logic | printing | Wither, reworked: settle the tithe | (#13) | Smog Night (default) | sealed belt, beam pulley |
| 8 | autocraft (recursion) | platinum: catalysts | collision | Ender Dragon, reworked: haul it down | (#13) | Eclipse (#2287) | AE2 (dearer) + Factory Gauge (Ian, § 2) |
| 9 | crewed rocket (life support) | tungsten: carbide | sintering (**missing**, #1080) | **Selenarch**: drive it over the edge (#2290) | (#13) | second wave (#2287) | the Lumen (hard light), sealed hulls |
| 10 | Starlit Lens (synthesis) | *frozen until the Reach redraft (#2286)* | *frozen* | Hollow Star (#2296) | *frozen* | | |

**Rules for the frame:**
- **Boss material and core material are different jobs.** The core material is the age's working metal, the one every machine of the age is made from. The boss material is a trophy with one verb of its own: Bellbronze, Scorchsteel, Moonhorn and the rest. It never repeats the core material's verb, and each has its own row in `material-roles.md`. Bellbronze at Act 1 sits beside brass, it does not replace it.
- **Act 10 is frozen** until Ian approves #2286. The materials session must not settle Pyrrhium or Prismium. The Starlit Lens (#2284) and the Hollow Star (#2296) wait as well.
- **The curve is evened by adding content, never by moving it** (Ian: "let's just add more content"). Count new verbs, not ledger rows: Mystical Agriculture's 338 rows at Acts 7-9 are one family of "more resources", and today the rows-per-level metric scores them as content (#2371).

## 2. Ian's calls today, with what each one sets

| Call | Ian | What it sets |
|---|---|---|
| The factory rung of each processing ladder | **Both, by act** | At Acts 1-2, the factory rung is Create's machine on a belt (the saw on a belt, after the sawhorse and crank sawmill). From Act 4, a formed factory built on the Exile form step adds a **new step**, never only more throughput: grading by quality, offcuts into parts, or sorting by species. Owners: processing tiers plus multiblocks (#2365). |
| Mekanism and Industrial Foregoing | **Borrow designs** | No jars. Their machines become our own formed multiblocks on the form step. Ian's later card in the multiblocks session: "All 17 stand" (#2340-#2360, including the Act 6 ore tier). |
| Create: Deep Seas | **Trial it** (pinned 2026-12-09) | Pinned; check at the next boot that its hulls seal and hold air. If they do, it covers sealed rooms (#1075) and the empty underwater-travel slot (#868). Cosmonautics: Deep Air only with it (#2367). |
| Factory Gauge and Redstone Requester | **Act 8, second road** | They move from Act 4 to Act 8 as Create's road to recursion beside AE2 (rule 13: many roads). AE2's assembler and pattern provider move from ledger Act 7 to Act 8 to match their signature (#2368). |
| Create's belts under all item logistics (new) | **Ian's ask** | See § 3. |

## 3. One belt: Create's belt carries every item (Ian, 2026-12-05)

Ian: "I'd also like create's belts to underpin satiscraftory / minetorio / item logistics in general."

Before today: Create belts carried Acts 0-6 and Satiscraftory's lane belts took over at Act 7. MineTorio's belts and inserters were already cut.

From today, Create's mechanical belt is the one belt at every act. Default calls (#2369; Ian can overturn any):
- **Satiscraftory's lane belts are cut as blocks.** The tiers below replace them, all fitted to a Create belt in place.

Ian, later the same day: "there should perhaps be a few tiers of create belts to really orchestrate that as the primary mechanism of item transport. I don't necessarily want to use item transport pipes, but AE2 can help facilitate that as well, though AE2 should also be more expensive."

Item pipes are already cut across the pack: Oritech's, CelesTech's tubes, Quark's, and IE's chutes. A belt now has two axes. Both are fitted in place, so the belt keeps its length, its items, and the funnels, tunnels and arms along it.

| Act | Body: what it carries ([#2392](https://github.com/cybersicilian/exilecraft/issues/2392), Ian by card: 4 tiers) | Drive: how it runs ([belt-power.md](belt-power.md)) |
|---|---|---|
| 0 | **Kelp belt**: carries in a line, up to 64 RPM, one item at a time | shaft (rotation) |
| 2 | **Brass-laced**: up to 128 RPM, and splits along tunnels stay even (balancing) | |
| 3 | | **Mk1 drive pulley**: runs from a wire; a signal sets its speed (#2383) |
| 4 | **Steel mesh**: up to 256 RPM, carries full stacks and packages (routing), and takes hot ingots straight from the forge | |
| 7 | **Sealed**: cargo stays clean, so it can feed a clean room (purity) | **Mk2 beam pulley**: runs from a laser beam, with no wire, through glass (#2386) |
| 9 | **The Lumen** (Ian's hard-light conveyance; he named it "lumen"): a lens fed by a beam projects solid light. It replaces the body and carries items, creatures, fluids and gases through open air or vacuum. | beam into the lens |

The drive runs a belt up to its body's cap. The RPM caps are starting numbers to tune in play.

**AE2 helps, and costs more** ([#2394](https://github.com/cybersicilian/exilecraft/issues/2394), Ian by card):
- **Pricier parts:** cables, buses, terminals and cells move to big-grid recipes with Act 7 materials. Cable costs per block.
- **Strict channels:** 8 per cable and 32 per dense cable.
- **Running cost:** each device has an idle power draw, so a large network needs its own power plant.

Its item movers stay at Act 7. AE2 is storage and recursion, and it hands items onto belts through interfaces and packagers, never as a pipe network that replaces them.
- **Satiscraftory's machines take from and give to Create belts.** Miners, constructors and the rest use their ports on Create belts, funnels and arms; they have no second item network.
- **MineTorio's bots meet the belt at depots.** The roboport network keeps its own job, flying delivery and repair (#1335). It loads from and unloads onto Create depots and belts, never a MineTorio chest network beside them.
- **Packages, frogports and trains stay Create's** (Acts 4-5), and AE2 is storage and recursion (Acts 7-8). One mod per job: belts are Create's.
- **The factory engine that runs unloaded factories (#1143) has to model Create belts**, each with its body cap and its drive. This is the riskiest piece, so it goes first: the belt spike (#2369).

## 4. Where the sessions collide, and the default ruling

These are defaults Ian can overturn. They follow the AGENTS.md rules (one checkout, own files, sensible defaults).

| Collision | Sessions | Default |
|---|---|---|
| Java or Rust is the source of truth for the simulation | CK3, sim core, dungeons | The rule lives where it runs. A rule that runs while the world is unloaded (realms, economy, caravans, history) lives in Rust on SpacetimeDB. The Java twin stays only where the game needs the answer in-process, and the golden fixtures are the contract between the two. Sim core owns the ruling and answers CK3 and towns first. |
| Who owns invasions | defence, progression, dungeons, Legends raids | Progression decides **which** act gets which invasion (#2287). Defence owns **when and how** they arrive, the alarm, and the battle report. The dungeons Director reads arrivals as tension, it never schedules them. Battle reports feed "deeds back into history" (#1662). |
| Caravans as people (#2212) | towns, sim core | Towns' `world/Caravans` seam is the contract, and sim core's `econ_caravan` rows plug into it. Neither side builds past the seam until both sign off. Peddlers drive AstikorCarts Redux carts. |
| Via Romana fast travel | towns | Ian: no signpost fast travel; a carriage you ride, Skyrim-style. The ledger row, the `move` ladder cell and the signpost docs change with it. The carriage is a vehicle you use (vehicles like Eco), and its destinations are a pick-list standing in the world. |
| Two hammers | processing tiers, multiblocks | One hammer. The GregTech suite's hammer **is** the Engineer's Hammer, and it does the forming. Its gate moves to Act 1 (multiblocks' default). |
| `story/Hooks.java` | CK3, dungeons | CK3 edits the claim → arc mapping, and dungeons only reads it. Each commits only its own lines (the temporary-index method). |
| `docs/realms.md` and `DESIGN-CALLS.md` | towns, CK3, multiblocks, processing, food, materials | Each topic writes its calls to its own `design-calls-<topic>.md` (as ages, acts-5-10 and this page do). Nobody appends to `DESIGN-CALLS.md` while it holds another session's uncommitted 481-line diff. |
| The Act 9 story | bosses, materials, progression | The Selenarch closes Act 9 and drops the Lodestar, which opens Act 10. The hangar engines' cores build the Cannon frame. `progression.md` and README § Acts still say "war engines" and need updating. Moonhorn needs its row in `material-roles.md`. Tungsten carbide is Superb Warfare's existing `cemented_carbide_ingot`, made by sintering, not "blasted". |
| Signature collision at Act 1 | materials, progression | Satiscraftory's resource scanner (per-chunk ore richness) is Act 1, but seeing the unseen is Act 6's signature. Default: at Act 1 it only says whether a kind of ore is present, and richness reads open at Act 6 (#2370). |
| Late food | food, progression | Food rows at Acts 6-9 are 34, 1, 58 and 1. The food session builds for Acts 4-9 (larders and curing as formed multiblocks, foreign kitchens through shops by place, #2281), not more for Acts 0-3. |
| Machine load | all ten | Ten sessions is more than the cap of about four (memory: agent fan-out cap); load ran 100-129. The sessions stay design-first, and each builds once at the end through `build.py`. If the Mac slows, Ian pauses the GameTest-heavy ones first (defence, dungeons). |

## 5. What the mod evaluation changes

From [mod-capabilities-1205.md](mod-capabilities-1205.md). Each item lands with its act's cell, not as a separate wave.

- **Act 6, filled from mods already installed:**
  - Deeper and Darker's Sculk Jaw, Gloomy Geyser and tendrils are the Otherside's hazards.
  - DnT's Ancient City is the Delver's rescue site (#1074).
  - Alex's Caves' Beholder is an Act 6 "see before you commit" node.
  - Sound Physics Remastered gives the muffling its sound (#1079).
  - An Enhanced Celestials "hush" night runs on the existing lunar engine.
  - The Sculk Transmitter comes back from its cut, trimmed to link-and-chime, as the listening shelf's part (#1589).
  - Sculk Muffler (0.2 MB, MIT, not in the pack yet) is the candidate base-scale answer to muffling. It comes in with #1079 only if the muffling lands.
- **Act 9, parts that exist:**
  - Cosmonautics' Moon dimension is the shell; its ores and sites are ours (#943).
  - Its stage separators and Hologram Table get how-to nodes.
  - CelesTech's air intake and gas centrifuge feed the sealed room (#942, #1075).
  - Deep Seas is on trial for sealed hulls.
- **Act 10 redraft inputs (#2286), not builds:**
  - Weather2 storms can run in any dimension its config lists.
  - MineTorio's biter dimension is the model for how a Reach paces.
  - Create Big Cannons' casting and boring can bore the Stellar Cannon.
  - Veil is the light library if a Reach is about light.
- **Emergent dungeons:**
  - Neo Vitae's procedural Demon Realm is a ready delve target.
  - Doomlike Dungeons (Forge 1.20.1, MIT) is a port candidate for building delve rooms (#1677). The default is still our own template sites (#2262).
- **Settled by Ian:**
  - Cyberspace is the one pocket world and becomes an extension of AE2; Iron's pocket dimension is cut (#2375).
  - Wither: Reincarnated and YUNG's Better End Island are kept as the bases of our Wither and Dragon reworks (#2293, #2295).
- **Still to fix (#2372):**
  - Stale ROSTER notes: Northstar Redux, the Vintage Improvements port, Create: Blazing Hot and Bosses of Mass Destruction now have 1.21.1 builds.
  - A leftover Tom's Storage jar sits in `pack-run`.

## 6. Order across the sessions

1. **Now, no Ian needed.**
   - Close the Acts 1-9 cells ([progression.md](progression.md) step 1). Act 6 first, with § 5's parts.
   - The belt spike (§ 3).
   - Each session finishes its first slice:
     - sawhorse and crank sawmill;
     - the trip-hammer forge on the form step;
     - the site → delve link;
     - turret cards and battle reports;
     - the larder;
     - road gangs and merchants;
     - the realm player house;
     - the sim determinism guard.
2. **Waiting on Ian:**
   - #2286, the Reach redraft. It is the one item that blocks a whole act.
   - Then the pocket-world and trial-mod calls (#2372).
3. **After step 1:** the kept Acts 5-10 content (residents, the Eclipse, the Starwake, one place per act), then Act 10's first Reach on the approved redraft.

## Done when

1. Every act from 0 to 9 has each slot of § 1 filled or carrying an issue, and `check_ladder.py` shows no open cell below Act 10.
2. No item travels on a belt other than Create's, and a graded Create belt runs unloaded on the factory engine.
3. The sessions' calls live in their own design-calls files, and the collisions in § 4 each hold or have been overturned by Ian.
