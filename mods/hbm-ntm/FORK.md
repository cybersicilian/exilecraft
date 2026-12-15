# HBM's Nuclear Tech, ported to NeoForge 1.21.1 for Exilecraft

**Upstream:** HBM's Nuclear Tech Mod by HbMinecraft and contributors, https://github.com/HbmMods/Hbm-s-Nuclear-Tech-GIT,
branch `master` at `d45f58741d68ded0e52e318e28ae4dfe67004535` (2026-12-02, "Merge pull request #3535", the head when the
port plan read it on 2026-12-06). Forge 1.7.10 only. Tracking issue: cybersicilian/exilecraft#2492; the plan is
[docs/plans/hbm-port.md](../../docs/plans/hbm-port.md).

**Licence:** LGPL-3.0-only (the upstream README: "licensed under the GNU Lesser General Public License version 3", no
"or later"). `LICENSE` is the GPL-3.0 text and `LICENSE.LESSER` the LGPL-3.0 text, both copied unchanged from the
upstream commit above; the LGPL is written as extra permissions on the GPL, so the two travel together, and the jar
carries both (`LICENSE_hbm`, `LICENSE.LESSER_hbm`). Upstream's copyright and notices are kept. This is a modified
version (GPL-3.0 § 5a, which the LGPL carries): every change is listed below with its date, and the git history of
`mods/hbm-ntm/` holds each one. The source is public in this repository, which is how every player who gets the jar
can get it (plan § 3, point 3); if the exilecraft repository ever goes private, this folder moves to a public
repository first.

**The boundary (plan § 3, point 4).** The port is its own mod and its own jar. Exile Core may depend on it; it never
depends on Exile Core or any other pack code. It talks to the pack only through data: tags, recipes in other mods'
formats behind `mod_loaded` conditions, and Exile Core's own data files that name the port's items (which live in
Exile Core, not here). Later slices add small interfaces declared here that Exile Core implements at runtime
(`ContaminationSink`, `ReactorUpgrades`, `ReactorCrew`, `StrikeGuard`).

## What was ported

Nothing is translated line for line: upstream's 1.7.10 item, fluid and recipe systems have no 1.21.1 counterpart, so
each kept piece is rewritten on NeoForge, with the upstream class named as its reference.

### Slice 1 (2026-12-08, #2523): the module and enrichment

| Here | Upstream reference | Change |
| --- | --- | --- |
| `hbm:yellowcake` | `ModItems.powder_yellowcake` | one plain item |
| `hbm:fluorspar` | `ModItems.fluorite` | a powder; the fluorite mineral is the pack's gem (`exile_tinkers:single/fluorite`), crushed by Create |
| `hbm:reactor_grade_uranium`, `hbm:weapons_grade_uranium`, `hbm:depleted_uranium` | `billet_uranium_fuel`, `billet_u235`, `ingot_u238` and kin | three grades as plain items; natural uranium is ChemLib's (one item per element) |
| fluids `hbm:uranium_hexafluoride`, `hbm:reactor_grade_uranium_hexafluoride`, `hbm:weapons_grade_uranium_hexafluoride` | `inventory.fluid.Fluids.UF6` | NeoForge fluids, no world block, sealed buckets (`SealedBucketItem`); UF6 split by grade so a cascade pipes |
| fluid `hbm:hydrogen_fluoride` | none (upstream fluorinates with fluorite directly) | new for the pack's chemistry: the fluorine carrier, distilled from fluorspar and sulfuric acid and recovered at deconversion |
| `UraniumGrade` | the gas centrifuge's enrichment steps (`MachineGasCent`, `TileEntityMachineGasCent`) | the grade ladder only; the machine is not ported |
| `data/hbm/recipe/centrifuge/*` | `GasCentrifugeRecipes` | the cascade as `oritech:centrifuge_fluid` recipes for Oritech's centrifuge (DESIGN-CALLS § "HBM slice 1", call 1) |

**Not here, and where it is:** leaching, HF distillation, fluorination and deconversion are workshop recipes at the
Chemist's lab (`mods/exile-core/.../exile/workshop_recipes/lab/nuclear.json`); carried radiation is an Exile Core
exposure row (`exile/exposure/nuclear.json`, trigger `carried`); Oritech's pellets take reactor-grade uranium through
the progression data pack (`datapacks/exile-progression/data/oritech/recipe/assembler/uranpellet*.json`). Ledger
rows: `docs/progression/ledger/nuclear.csv`.

### Slice 3 (2026-12-08, #2525): the RBMK

| Here | Upstream reference | Change |
| --- | --- | --- |
| `rbmk/sim/RbmkSim`, `Rod`, `RodSpec`, `ColumnState` | `TileEntityRBMKBase`, `TileEntityRBMKRod`, `ItemRBMKRod`, `RBMKNeutronHandler` | a pure grid sim: rod burn, xenon, core-to-hull diffusion, four neutron streams of range 5, moderators, reflectors, absorbers, heat flow and passive cooling, upstream constants. One block per column |
| `rbmk/sim/RodSpec` | `ModItems.rbmk_fuel_*` | five rods: MEU, ThMEU, MOX, Ra-226Be and Po-210Be sources; upstream stats |
| `rbmk/sim/ColumnType`, `ColumnBlock`, `ColumnBlockEntity` | `RBMKRod`, `RBMKControl(Auto)`, `RBMKModerator`, `RBMKReflector`, `RBMKAbsorber`, `RBMKBoiler`, `RBMKOutgasser`, `RBMKStorage`, `RBMKBlank` | ten columns; the boiler heats a Create fluid tank instead of upstream's steam fluids |
| `rbmk/LidBlock` | `RBMKBase` lid states | a lid block you load through; a column without its lid leaks contamination |
| `rbmk/ControlBlocks`, `DisplayBlock` | `TileEntityRBMKConsole`, `RBMKAZ5`, `RBMKKeypad`, `RBMKDisplay` | a world panel of separate blocks (lever of four notches, AZ-5, heat gauge, four-key band keypad) instead of the console GUI |
| `rbmk/CoolingTower` | `MachineCoolingTower` | drain-only water return of the boilers' condensate |
| `rbmk/Crane` (2026-12-10, #2774) | `TileEntityCraneConsole`, `TileEntityRBMKAutoloader` | merged into one block with no player seat: it swaps spent rods into storage, loads fresh ones from a hopper-fed rack and gives cooled rods out, each move timed by the speed upgrade |
| `rbmk/Meltdown` | `TileEntityRBMKBase.meltdown`, `spawnDebris` | local: lids flung as debris, columns to debris, the console wrecked, an entity-only blast, contamination through `ContaminationSink` (SPILL) |
| `rbmk/Outgassing` | `RBMKOutgasserRecipes` | lithium to `hbm:tritium_cell`, bismuth to ChemLib's polonium |
| `api/ReactorUpgrades`, `api/ReactorCrew` | none | seams Exile Core fills: upgrades as a `Boost`, Engineering XP and refusal cues |
| `data/hbm/exile/multiblocks/rbmk_3..19` | none | the reactor as an Exile Core formed machine, written by `tools/multiblocks/rbmk.py` |

**Not here, and where it is:** forming, the panel, the upgrades read and the Engineering 55 gate are Exile Core's
(`compat/hbm/HbmRbmk`, `HbmReactorUpgrades`, `HbmReactorCrew`); the Create boiler heater is registered from
`compat/create/CreateBoilers` only when Create is loaded (Create is an optional dependency, compile-only). Not
The process cards and the build XP are Exile Core data (`exile/hints/hbm_rbmk.json`, `exile/machine_xp/hbm.json`).
The one exception to "Core's data lives in Core": the multiblock definitions are the port's own data in Core's format
(`data/hbm/exile/multiblocks/`), as slice 1 ships Oritech's recipe format, so the machine ids are `hbm:rbmk_<n>`;
nothing reads them without Exile Core. Not
ported: the crane and autoloader (#2774), ReaSim and the RBMK steam tank. Upstream's deep columns
and free-shaped grids are declined (#2776): columns are one block under the lid and grids square, a rectangular core
being a square padded with blank columns (DESIGN-CALLS § "RBMK tall columns and rectangles (#2776)").

### Slice 4 (2026-12-08, #2526): the back of the fuel cycle

| Here | Upstream reference | Change |
| --- | --- | --- |
| `cycle/Reprocessing`, `cycle/Purex` (`hbm:purex`) | `MachinePUREX`, `TileEntityMachinePUREX`, `PUREXRecipes` | one block on the FE grid, no GUI: use a spent RBMK rod (75% burnt, cold) and nitric acid on it, take the products with an empty hand or a hopper. Yields per kept rod (MEU, ThMEU, MOX); plutonium is the `#c:dusts/plutonium` member (Oritech's dust, else ChemLib's), uranium ChemLib's ingot |
| `cycle/DrumRules`, `cycle/WasteDrum` (`hbm:waste_drum`), `hbm:nuclear_waste` | `WasteDrum`, `TileEntityWasteDrum` | upstream cooled drums by the water blocks around them; kept, as one water face per 4 units of decay heat (lazy half-life, 20 days). Dry for 5 minutes, or broken, it spills through `ContaminationSink` (SPILL). Waste never comes out. `StorageDrum` is not ported |
| `cycle/PileRules`, `cycle/Pile` (`hbm:pile_channel`), `hbm:pile_control_rod`, `hbm:irradiated_uranium` | `pile/` (`BlockGraphiteDrilled`, `TileEntityPileFuel`, `TileEntityPileSource`), `MachineReactorBreeding` | one drilled-graphite channel block whose top shows what it holds (natural uranium, a Ra-226Be source rod, a control rod); deterministic rays along the six axes through graphite instead of upstream's random rays; control rods are in unless powered. NTM's breeding reactor merges in (plan keep row 7); the pile's lithium and detector rods are not ported (the outgasser makes tritium) |
| `cycle/RtgDecay`, `cycle/Rtg` (`hbm:rtg`, `hbm:rtg_pellet`), `hbm:plutonium_238` | `MachineRTG`, `ItemRTGPellet` | a pellet carries its age (`hbm:pellet_made`, game time) and halves every 2 in-game years; FE out to every face. Pu-238 comes from neptunium in the RBMK outgasser (`rbmk/Outgassing`), the real route; upstream's other pellets (Po-210, Sr-90, Am-241 and the invented ones) are cut |
| `rbmk/Outgassing` | `RBMKOutgasserRecipes` | a third recipe: neptunium to plutonium-238 |
| `recipe/rbmk/fuel_mox.json` | | the MOX rod takes `#c:dusts/plutonium` (the merged plutonium) instead of ChemLib's hidden element item |

**Not here, and where it is:** the radiation of drums, RTGs and carried waste is Exile Core data (`exile/exposure/fuel_cycle.json`, tags `exposure/fuel_cycle`, `exposure/fission_products`); the process cards are `exile/hints/hbm_cycle.json`; the pile's plutonium is parted out at the Chemist's lab with no power (`exile/workshop_recipes/lab/reprocessing.json`, the bismuth phosphate process). Breeder rods in the RBMK follow.

### Breeder rods (2026-12-08, #2775)

| Here | Upstream | Change |
| --- | --- | --- |
| `rbmk/sim/RodSpec` `U238`, `TH232` (`hbm:rbmk_fuel_u238`, `hbm:rbmk_fuel_th232`) | none (upstream breeds in its separate breeding reactor) | breeder rods for the fuel column: they burn nothing and send nothing on; every neutron caught counts toward a dose of 5e7 (times the yield upgrade), and a fully bred rod comes out (`Rod.takenOut`, on take or drop) as a fresh MOX or HEU-233 rod. Thorium breeds on slow neutrons only |
| `rbmk/sim/RodSpec` `HEU233` (`hbm:rbmk_fuel_heu233`) | `ModItems.rbmk_fuel_heu233` | bred only (no recipe); linear burn, stats after upstream |
| `rbmk/sim/RbmkSim.burn`, `Rod.breed` | `ItemRBMKRod.burn` | a breeder's tick: capture heat, no out-flux |
| `recipe/rbmk/breeder_u238.json`, `breeder_th232.json` | | 4 steel and 2 depleted uranium, or 2 `#c:ingots/thorium` |

### Slice 5a (2026-12-11, #2527): the crater engine

| Here | Upstream | Change |
| --- | --- | --- |
| `nuke/Crater` | `ExplosionNukeRayBatched` | rays on a Fibonacci sphere spend a resistance budget (6.5 per block of radius, so stone gives way to the radius) and stop at unbreakable blocks or shielded ground; blocks gathered by chunk, then removed chunk by chunk with no drops, block entities dropped first, no neighbour updates; a scorch ring to 1.5 radii (leaves and plants burn, logs char to basalt, sand glasses, soil to coarse dirt); fallout to three radii into `ContaminationSink` (FALLOUT), falling off with the square of distance |
| `nuke/Craters` | none | one crater a dimension at a time, 5 ms a tick, the queue saved with the level (`hbm_craters`) and retraced after a restart |
| `nuke/NukeKind` | `NukeBoy`, `NukeMan`, `NukeMike` radii | gun-type 40, implosion 48, thermonuclear 112 with a fifth of the fallout |
| `api/StrikeGuard` | none | the claims seam: shields, fallout share, no-go (spawn's 256 blocks until the pack installs its own), the strike record |
| `nuke/CraterGameTest` | | a radius-4 crater in stone, with one shielded block |

### Slice 5b (2026-12-11, #3400): the devices

| Here | Upstream | Change |
| --- | --- | --- |
| `nuke/NukeBlock`, `nuke/NukeDevice` | `bomb/NukeBoy`, `NukeMan`, `TileEntityNukeBoy` | one block class for both devices; arming in two steps (the core, then the arming key), refused on forbidden ground; a 30 s countdown with a siren (the raid horn) heard within three radii and the device outlined through walls (a glowing block display); sneak-turning the key disarms; then `Craters.detonate` and a flash to players within 1,024 blocks |
| `nuke/MushroomCloud` | `EntityNukeTorex` | no model: client particles on a budget of 48 a tick, falling with distance to none past eight radii; stem, cap and ground ring; not saved |
| `nuke/NukeRegistry` | `ModBlocks`, `ModItems` | the devices, HEU slug, Po-Be initiator, plutonium pit, arming key, the cloud entity |
| `nuke/NukeDeviceGameTest` | | arm, refuse on forbidden ground, count down, crater, cloud |

Alex's Caves' nuclear bomb merges into the gun-type: `recipe_rules/hbm_merges.json` removes its recipe. Placeholder
art: vanilla textures until the devices and cores are drawn. The sky tint past render distance is not built (#3401).

### Slice 5c (2026-12-11, #3401): plume, crater biomes, resume, benchmark

| Here | Upstream | Change |
| --- | --- | --- |
| `nuke/Crater` PLUME | `EntityFalloutRain` | after the ring, a band three chunks wide runs downwind three radii past the crater, its fallout 40% of ground zero's at the root and falling off; the wind comes through `api/Wind` (Exile Core installs its weather's) |
| `nuke/Crater` BIOMES, `worldgen/biome/crater*.json` | `BiomeGenCrater` | `hbm:crater` inside the radius and `hbm:crater_ring` to 1.5 radii, written once per chunk at the end as `/fillbiome` does and resent to clients |
| `nuke/Craters` save | none | each crater saves its phase and cursor: past the carve it resumes there, before it retraces |
| `nuke/CraterBenchmarkGameTest` | | radius 48 in stone, force-loaded: 18 TPS, done inside 60 s, heap growth under 256 MB (not required; never run yet, #3412) |

The pack's guard (claims stand as islands, a tenth of the fallout, `nukes.claims`, war, the record and the law) is
Exile Core's `strike/` with `compat/hbm/HbmStrikeGuard`. Left: the Tremorzilla egg, the sky tint and running the
benchmark (#3412).

### Slice 8 (2026-12-12, #2530): laser roads and Act 9

| Here | Upstream reference | Change |
| --- | --- | --- |
| `laser/LaserBridge` | none | reflective hook onto Oritech's `rearth.oritech.api.laser.BeamSinks` (no compile dependency); both blocks join `#oritech:laser_powered` |
| `laser/Silex` (`hbm:silex`) | `MachineSILEX`, `TileEntitySILEX` | Act 8 compact laser isotope separator fed by Oritech's Enderic Laser (NTM's FEL is cut); 1,000 mB UF6 + 16,000 FE beam light -> 350 mB next-grade UF6 + 1 depleted uranium tails; exposes no `EnergyStorage` so lasers route to `BeamSinks` |
| `laser/Icf` (`hbm:icf`, `hbm:dt_pellet`) | `ICF*` | Act 9 laser-ignited D-T fusion chamber (fusion torus is cut); takes `hbm:dt_pellet` or piped `#c:deuterium` + `hbm:tritium_cell`, spends 100,000 FE beam light per shot, yields 320,000 FE pushed out to wires on non-null faces (`side == null` returns null so lasers hit `BeamSinks`) |
| `nuke/NukeRegistry` `THERMONUCLEAR`, `THERMONUCLEAR_CORE` (`hbm:nuke_thermonuclear`, `hbm:thermonuclear_core`) | `bomb/NukeMike`, `NukeTsar` (merged) | Act 9 Project Plowshare excavation device on the slice 5 crater engine: 112-block radius, 0.2x fallout share; core takes `hbm:plutonium_pit`, `#hbm:deuterium`, `hbm:tritium_cell`, and `hbm:depleted_uranium` |
| `laser/LaserSliceGameTest`, `nuke/NukeDeviceGameTest` | | SILEX two-step enrichment, ICF net FE output + direct D-T mode, thermonuclear radius/fallout/cratering |

Placeholder art: vanilla block/item textures for SILEX, ICF, D-T pellet, thermonuclear device and core until drawn.

### Cut from upstream (plan § 2)

Everything outside the 26 kept pieces, including NTM's own gas centrifuge (merged into a centrifuge the pack has),
every ore block and its worldgen, invented materials, and NTM's own fluid, hazard and pollution systems.

## Placeholder art (#2761)

The formed reactor's own look is not placeholder: `assets/hbm/models/formed/rbmk_<n>.json` (the biological shield as a
ceramic curb with a gilt coping, the console's face in it, in Exile Core's Star sheet; a seam alight when it runs
hot) is written by `tools/multiblocks/formed_models.py`, which `tools/multiblocks/rbmk.py` calls (#2773; not seen in
a client). The RBMK blocks and sprites below are still to draw.

The fuel-cycle items (yellowcake, fluorspar, the three uranium grades) and slice 4's items (nuclear waste, irradiated
uranium, plutonium-238, the RTG pellet, the pile control rod) are drawn: ChatGPT drafts fitted to 16 px by
`tools/textures/item_drafts.py` (sheet `sweep_b`, 2026-12-10). The buckets use NeoForge's fluid-container model and
need no sprite. What is still a placeholder (flat swatches with a magenta-and-black checker in the top-left corner):

The RBMK's (#2525) are placeholders of the same kind, redrawn under #2773: every `textures/block/rbmk_*.png`
(columns, lid, shield, cooling tower, debris, panel side, console, AZ-5, gauge and keypad fronts, the lever's five
notch faces), `textures/item/rbmk_fuel_*.png` and `textures/item/tritium_cell.png`; the panels use the vanilla
`orientable` model.

Slice 4's blocks (#2526: PUREX, waste drum, RTG, pile channel side and its five tops) and the RBMK crane's own top
and side (#3190) are drawn too, by `tools/textures/block_faces.py` (sheets `blocks_01`, `blocks_02`, 2026-12-10).

### Slice 6 (2026-12-11, #2528): the strategic missile

| Here | Upstream | Change |
| --- | --- | --- |
| `missile/LaunchPad` (`hbm:launch_pad`) | `TileEntityLaunchPad`, `MachineMissileAssembly`, the launch table | one block: four slots (airframe, sustainer stage `#hbm:missile_engines` = Superb Warfare's missile engine, warhead, fuel `#hbm:missile_fuel` at 250 blocks each to 4,000), aimed with a designator, fired by a redstone edge for 50 kFE; refuses a target the guard forbids before spending anything |
| `missile/Flight`, `missile/Flights` | `EntityMissileBaseNT` | the flight is figures saved with the level (`hbm_missiles`), not an entity: 4 blocks a tick along `api/FlightPath` (straight; Exile Core installs the globe's great circle), an arc to 320 over the higher end. Nothing is loaded on the way; at the mark a ticket (`hbm:missile`) holds the impact's cells, or a crater's reach until the crater queue is idle |
| `missile/MissileEntity` | the missile models | drawn only near players (320 blocks), never saved, as the airframe item at 4x; hurting it shoots the flight down, so Superb Warfare's CIWS meets it (`superbwarfare:destroyable_projectile`) |
| `missile/Warhead` | missile tiers 0-4 | not ported as tiers: `#hbm:warheads/he`, `cluster`, `incendiary`, `penetrator` are Superb Warfare's four heads; `gun_type` and `implosion` the slice 5 cores on the crater engine (`NukeDevice.strike`); `emp` the port's own |
| `missile/Emp` | `ItemEMP`-style blackout | every extractable FE store within 48 blocks drained twice a second for two minutes; `Emp.stopped` for the pack's machines; in memory only |
| `missile/Designator` | `ItemDesignator` | a 512-block beam marks a block; the mark is custom data (`hbm_target`) the Ledger's map can write |
| `missile/AbmBattery` (`hbm:abm_battery`, `hbm:abm_interceptor`) | `EntityMissileAntiBallistic` | a battery, not a missile you fire: guards 256 blocks, meets a missile past its apex within 384 that is coming down on its ground; needs a block in `#hbm:abm_sensors` (Create Things and Misc's radar) within 3; 10 kFE and one interceptor a shot, 2 s reload |
| `missile/MissileGameTest` | | refusals, a 2,000-block EMP strike on its mark, an ABM battery letting a passing missile go and shooting down an incoming one |

NTM's CIWS (`TurretHoward`) is not ported (DESIGN-CALLS "Invasions system lane" 2). Placeholder art: vanilla textures.

### Slice 7, first part (2026-12-11, #2529): what the found places hold

| Here | Upstream | Change |
| --- | --- | --- |
| `place/CrashedBomb` (`hbm:crashed_bomb`) | `BlockCrashedBomb`, `TileEntityCrashedBomb` | no GUI or defuser item: three wires cut with shears while crouched (a block-state counter); a standing cut or a pickaxe sets it off (a TNT-sized blast and a spill of 60 through `ContaminationSink`). Defused, it gives `hbm:gameplay/crashed_bomb` |
| `place/Trinitite` (`hbm:trinitite`) | `ModBlocks.sellafield`-style hot ground, trinitite ore | a random-ticking glass that keeps its chunk at 20 contamination (worldgen places blocks without updates, so the tick seeds it) |
| `place/PlaceGameTest` | | defuse, set off, trinitite's floor |

The missile silo and the atomic test range themselves are not built yet: structure templates through
`docs/structures-from-models.md` (#2529). Placeholder art: vanilla textures.

## Build and test

One ModDevGradle project in the house pattern of `mods/clay-soldiers` (Java 21, NeoForge 21.1.267, Parchment
2024.11.17); a member of the root build (`settings.gradle`), so `./gradlew buildMods` builds it and `build` copies the
jar to `dist/hbm.jar` for `pack/tools/export.sh`. Under the monolith rule (AGENTS.md) build through
`tools/game-slot/build.py :hbm-ntm:build`, and only when Ian asks.

GameTests: `CycleGameTest` (slice 4) checks PUREX's yields, a drum's spill, pile breeding and RTG output. `EnrichmentGameTest` walks the centrifuge cascade from natural to weapons grade. Without Oritech it checks
the grade ladder only; with `-PwithOritech=<path to mods/oritech/neoforge/build/libs/*.jar>` it walks the loaded
recipes. Run tasks go through the game slot (`tools/game-slot/`).

## Updating from upstream

Upstream is a different Minecraft version, so there is no merge: read the upstream class named in the table above
for a changed mechanic and carry the change over by hand, then record it here with its date and the upstream commit.
