# HBM's Nuclear Tech: the port plan (#2492)

**Ian, 2026-12-07:** "drop in port, but within the respect of our coherence, cohesion, and redundancy guidelines. Trim
content to fit things in, modify content, etc."

**Revised the same day, on Ian's answers to the first plan:**
- **"Keep more."** The first plan kept about 5% of NTM (the fuel cycle) and cut whatever touched an existing system.
  Now NTM's distinct content stays, reshaped, wherever it fills a gap or offers a different road (rule 13). Only two
  things are merged or cut: true duplicates (same verb, same act) and invented materials that collide with the pack's
  materials.
- **The RBMK** stays, as a station multiblock that takes the pack's per-act upgrades, beside Oritech's reactor.
- **Nukes leave a crater and fallout,** and the fallout feeds land contamination.
- **The strategic missile is in.**

HBM's Nuclear Tech Mod (NTM) exists only for Forge 1.7.10. Upstream: github.com/HbmMods/Hbm-s-Nuclear-Tech-GIT,
branch `master`, read shallow on 2026-12-06 (3,509 Java files; 34 MB of textures, 38 MB of models, 20 MB of sounds).
A 1.7.10 mod cannot be dropped into NeoForge 1.21.1: blocks, tile entities, rendering, networking, items with
metadata and fluids all changed. "Port" here means translating the kept parts onto NeoForge 1.21.1, reading the
upstream classes as the reference. The translated code is still a derivative of NTM, so its licence travels with it
(§ 3).

The yardstick is [README § Rules every family follows](../progression/README.md#rules-every-family-follows), above all
rule 13 (many roads). Every kept piece names **one verb, its act and its power grid** on the ladder: rotation
(Acts 0-2), electricity (Act 3 on), the laser grid (Act 7), fission (Act 8), stars (Act 9), Pyrrhium (Act 10)
([ladder.md](../progression/ladder.md) Power). Nuclear work starts at **Act 8**, as before: uranium is an Act 8 ore
(Oritech's deepslate uranium, Mining 55), Oritech's reactor is Act 8 (#938), and the Ender Dragon opens it. A few
pieces sit at Act 9, where they need the Act 9 stellar chain.

## What the pack already has (checked, not assumed)

| Job | Owner today | Where |
| --- | --- | --- |
| Uranium ore and raw uranium | Oritech (`oritech:deepslate_uranium_ore`); Alex's Caves uranium merged into it by Almost Unified | `ledger/late-tech.csv`, `ledger/depths.csv` |
| Fission power (FE) | Oritech's reactor, Act 8, Engineering 55: a sealed block you feed | ladder Power 8, #938 |
| Gas separation by mass | **CelesTech's gas centrifuge**, Act 8: air into N2/O2/Ar; nebula gas into H, He and **deuterium** | `ledger/` celestech rows |
| Lithium, tritium | CelesTech spodumene (Act 8), "for batteries and tritium" | celestech rows |
| Plutonium | Oritech plutonium dust and pellet; ChemLib's element item | `ledger/late-tech.csv` |
| Radiation dose, lead shielding | Exile Core `body/RadiationDose`, `ExposureTable`, `AreaExposure`, tag `exile_core:radiation_shielding` | #875 |
| Geiger counter; radiation sickness cure | Exile Core `GeigerCounterItem` (#1033); an alchemy brew (#1037) | closed |
| Radioactive places | Alex's Caves Toxic Caves (Act 8) | `ledger/depths.csv` |
| A nuclear bomb | Alex's Caves `nuclear_bomb`, Act 8, set to break no blocks | `ledger/depths.csv` |
| Missiles and warheads | Superb Warfare: vehicle-fired munitions (TOW at Act 5; large anti-ground and anti-air at Act 9) and warhead parts (HE, cluster, WP, AP at Act 4) | `ledger/warfare.csv` |
| A radar | Create Things and Misc's radar, "the pack's one radar" (Ian, 2026-11-30) | DESIGN-CALLS |
| Thrown charges | Exile Core `explosive/` (13 charges, Acts 1-4); claims see every blast through `level.explode` | [explosives.md](../explosives.md) |
| Guns | Iron's Arms, Create: Gunsmithing, Superb Warfare's heavy pieces | [guns-and-brewing.md](../guns-and-brewing.md) |
| Processing machines | Create, Oritech (FE, Act 7), IE, TFMG, MineTorio | ladder Make and Power rows |
| Multiblock upgrades | Exile Core `multiblock/upgrade/` on Oritech's model, per-act grades | [multiblock-upgrades.md](multiblock-upgrades.md), #2402 |
| Pollution | Exile Core `pollution/` (`PollutionData`, `AirMap`), emitters in `tools/pollution/emitters.csv` | |
| Elements and acids | ChemLib, the Chemist's bench, the Chemistry skill | [chemistry-early.md](../progression/chemistry-early.md) |

## 1. Inventory by family

Counted from the upstream source (`com.hbm.*`).

| Family | Upstream content | Size |
| --- | --- | --- |
| **Ores and materials** | `inventory/material/Mats.java`: about 100 materials. Real ones: uranium and its isotopes, plutonium 238-241, thorium, polonium, radium, technetium, lead, titanium, tungsten, beryllium, zirconium, niobium, tantalum, lithium, cobalt, rare earths, asbestos, fluorite, borax. Invented ones: schrabidium, australium, desh, saturnite, ghiorsium, star metal, digamma. About 80 ore blocks | large |
| **Fuel cycle** | yellowcake, UF6, gas centrifuge cascades (`MachineGasCent`), SILEX fed by the free-electron laser, PUREX, fuel rods and pellets per reactor, waste drums, RTG pellets | medium |
| **Reactors** | Chicago Pile (`pile/`), research reactor, breeding reactor, ZIRNOX, RBMK (`rbmk/`, about 30 parts), PWR, Watz, ICF, fusion torus, dark fusion core, particle accelerator (`albion/`), cyclotron, RTGs | large |
| **Radiation and hazards** | `hazard/` (radiation, digamma, asbestos, coal dust, hot, hydroactive, explosive, blinding); chunk radiation (`handler/radiation/`); fallout (`EntityFalloutRain`, the fallout layer); hazmat armour; Geiger, dosimeter, medicines, decontaminator | medium |
| **Machines** | about 250 tile entities: assembly, chemical plant, press, shredder, crystallizer, foundry, the oil chain, turbines and engines, batteries, tanks, radar, satellites, teleporter, mining laser, excavator, chimneys, cooling towers, blast and vault doors, siren, force field | very large |
| **Weapons** | the SEDNA gun system, about 90 armour classes (power armour too), about 100 tools with area abilities, grenades, 15 turrets | very large |
| **Bombs and missiles** | eleven nukes (Gadget, Little Boy, Fat Man, Ivy Mike, Tsar, Prototype, FLEIJA, Solinium, N2, Balefire, custom); charges and landmines; missiles tiers 0-4, anti-ballistic, stealth, custom missile assembly, launch pads, Soyuz, satellites; the crashed bomb | large |
| **Structures and world** | dungeons (ancient tomb, antenna, arctic vault, desert atomic sites, ruins, silo, spaceships, library), glyphid hives, crater biomes, meteorites, geysers, volcano, bedrock ores | medium |
| **Mobs** | about 25: glyphids, nuclear creeper, Mask Man, UFO, FBI agents, cyber crab, taint, ducks and others | medium |

## 2. Settled: keep, merge or cut

Every cut names who already does the job (rule 9). Every kept piece names its verb, act and grid.

### The keep list

**26 pieces in 8 families.** About a third of NTM's families survive, and every one of NTM's signature
systems (the RBMK, the fuel cycle, the nukes and their fallout, the missiles) is there.

| # | Piece (upstream) | Family | Verb | Act | Grid | Reshaped how |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Yellowcake leaching | Fuel cycle | enrich: leach | 8 | none (Chemist's bench) | Sulfuric acid on crushed uranium, Chemistry skill. Crushing is Create's or Oritech's |
| 2 | UF6 fluorination | Fuel cycle | enrich: fluorinate | 8 | none (Chemist's bench) | HF from fluorite and sulfuric acid, so fluorite gains a reagent use |
| 3 | Gas centrifuge cascade (`MachineGasCent`) | Fuel cycle | enrich: spin | 8 | electricity | **Merged into CelesTech's gas centrifuge** (same verb, same act: separate gas by mass). It gains a UF6 recipe, and each pass raises the grade one step: natural, reactor grade, weapons grade. The cascade is centrifuges piped in a row |
| 4 | SILEX (with the FEL) | Fuel cycle | enrich by laser | 8 | laser grid | A second road to the cascade: compact and fast, but it needs the beam. NTM's free-electron laser is cut: the laser grid's emitter feeds it |
| 5 | PUREX (`MachinePUREX`) | Fuel cycle | reprocess | 8 | electricity | Spent fuel in nitric acid gives back uranium, plutonium-239 and waste |
| 6 | Waste drums (`WasteDrum`, `StorageDrum`) | Fuel cycle | store waste | 8 | none | They radiate, need cooling water, and spill into land contamination when broken or neglected |
| 7 | Chicago Pile (`pile/`) | Reactors | breed | 8 | none (makes no power) | Graphite and natural uranium stacked block by block: neutron flux turns some uranium into plutonium without enrichment or reprocessing. NTM's breeding reactor merges into it |
| 8 | **RBMK** (`rbmk/`) | Reactors | steer a reactor | 8 | makes rotation (Create steam), then electricity via the alternator; its pumps and crane draw electricity | A station multiblock that takes upgrades (§ 2.1). Beside Oritech's sealed reactor: one you run, one you feed |
| 9 | RBMK outgasser columns | Reactors | irradiate | 8 | (the RBMK's) | Lithium to tritium (a second road beside CelesTech's), bismuth to polonium-210 |
| 10 | Cooling tower (`TowerLarge`, `TowerSmall`) | Reactors | condense steam | 8 | none | The RBMK's water loop: spent steam back to water, so the reactor doesn't drain a river. A built structure you can see from afar |
| 11 | RTG (`MachineRTG`) | Reactors | power a far post on decay heat | 8 | makes electricity | Pu-238 pellets give a small, steady current for in-game years, radiating. Not Pyrrhium's: Pyrrhium is fuel-free Starfire heat at Act 10; an RTG's pellet decays and runs down |
| 12 | ICF (`ICF*`) | Reactors | ignite a pellet | 9 | laser grid in, electricity out | Laser shots crush deuterium-tritium pellets. A second Act 9 road to power beside the stars (CelesTech), and the laser grid's biggest sink |
| 13 | Chunk radiation (`handler/radiation/`) | Hazards | decontaminate | 8 | none | **Land contamination**, an Exile Core chunk field beside pollution (§ 2.2). Dose stays Exile Core's |
| 14 | Hydroactive hazard | Hazards | keep alkali metals dry | per element (lithium is the one made; sodium and potassium stay unmade, #2815) | none | ChemLib's sodium, potassium and lithium burn or burst when wet: an exposure rule in Exile Core's chemistry, not ported code. **Wired** ([#2768](https://github.com/cybersicilian/exilecraft/issues/2768)): rules `chemistry/Hydroactive` (vigour 1 lithium, 2 sodium, 3 potassium), Core `chemistry/HydroactiveMetals`, data `exile/hydroactive/alkali.json` and the `#exile_core:hydroactive/<metal>` tags; no act gate, so it holds from Act 0 |
| 15 | Fallout layer and crater biomes | Hazards | (the mark of a strike) | 8 | none | Laid by the crater engine (§ 2.2). Rain washes the layer; the crater biome stays |
| 16 | Hazmat suit | Gear | work in contamination | 8 | none | A **prefab**: real Tinkers armour, lead-lined, graded and modifiable (prefab rule, #1007). Power armour is cut |
| 17 | Vault door, blast door | Gear | shelter from fallout | 8 | electricity (to open) | Closes a sealed room against fallout: inside, contamination dose is zero. Uses the pack's sealed-room check |
| 18 | Gun-type bomb (Little Boy) | Nukes | level ground | 8 | none | Weapons-grade uranium. **Alex's Caves' bomb merges into it** (same verb, same act) |
| 19 | Implosion bomb (Fat Man, with Gadget) | Nukes | level ground | 8 | none | The plutonium road (PUREX or the pile). A polonium-beryllium initiator and shaped charges from Exile Core's explosives. Two fuels, two roads to one bomb (rule 13) |
| 20 | Thermonuclear device (Ivy Mike, Tsar) | Nukes | excavate | 9 | none | A fission primary, deuterium (CelesTech) and tritium (outgasser). A huge crater with little fallout: you dig a harbour, a canal or an open pit with it (Project Plowshare). One device; the two upstream bombs merge |
| 21 | Strategic missile and launch pad (`LaunchPad`, `MissileAssembly`) | Missiles | strike beyond sight | 8 | electricity (pad) | One airframe. Its range is set by the fuel loaded, and it flies a great circle on the globe. Its payload is a warhead (§ 2.3) |
| 22 | Target designator, launch table | Missiles | aim at a far place | 8 | none | A map coordinate from the Ledger's map or a designator beam |
| 23 | Nuclear and EMP warheads | Missiles | level ground; black out | 8 | none | Nuclear: a gun-type or implosion core in a missile. EMP: FE machines and wires in its radius stop for two minutes |
| 24 | Anti-ballistic missile battery (`EntityMissileAntiBallistic`) | Missile defence | intercept | 8 | electricity | Guards an area against incoming missiles. Its sensor part is the pack's one radar (Create Things and Misc's) |
| 25 | ~~CIWS (`TurretHoward`)~~ | Missile defence | intercept | 7 | electricity | **Cut (2026-12-11, DESIGN-CALLS "Invasions system lane" 2):** Superb Warfare's H/PJ-11 CIWS (Act 7) is the close-in layer; the strategic missile's entity joins `superbwarfare:destroyable_projectile` so it shoots them down |
| 26 | Missile silo; atomic test range; the crashed bomb | Places | defuse; salvage | 8 | none | Two structures built through [structures-from-models.md](../structures-from-models.md), rewritten into the Artificers' dead order. The silo holds a rusted launch pad. The test range is a crater with old contamination, so you see fallout before you make any. Its crashed bomb is defused for parts (Siegecraft, the Sapper's Bomb Squad) |

**Materials that come with them** (real, by `#c:` tags; NTM's own copies are never registered): uranium and its
grades, plutonium-239 and -238, thorium (a fuel road in the RBMK: Th-232 bred to U-233), beryllium (RBMK reflectors,
the initiator), zirconium (fuel cladding), polonium-210, tritium, lead, graphite, fluorite, lithium. Uranium's role
stays "fission fuel". Thorium, beryllium and zirconium each need a role row in
[material-roles.md](../progression/material-roles.md) before their slice lands: thorium for breeding fuel, beryllium
for neutron reflectors, zirconium for cladding, which is what stands between fuel and water.

**Slice 6 as landed (2026-12-11, #2528; unbuilt).** The launch pad is also the assembly and the launch table (four
slots: airframe, Superb Warfare's missile engine, warhead, fuel; a designator aims it, redstone fires it). The flight
is saved figures, not a loaded entity: it flies the globe's great circle (Exile Core's `HbmFlightPath`) and loads only
the impact's cells when it lands. Warheads: Superb Warfare's four heads, slice 5's two cores, the EMP. The ABM battery
guards 256 blocks with the pack's radar as its eyes; Superb Warfare's CIWS shoots missiles it sees. Calls: DESIGN-CALLS
§ "HBM slice 6".

**Slice 4 as landed (2026-12-08, #2526; unbuilt).** PUREX is one block on the FE grid (spent rod and nitric acid in,
uranium, plutonium, neptunium and waste out); waste drums want a pond (one water face per 4 units of decay heat) and
spill when dry or broken; the pile is drilled-graphite channels in a lattice, breeding natural uranium beside a
Ra-226Be source, and its plutonium is parted at the Chemist's lab (bismuth phosphate) with no power; Pu-238 is bred
from PUREX's neptunium in the outgasser, and an RTG pellet gives 10 FE/t halving every 2 in-game years. Calls:
DESIGN-CALLS § "HBM slice 4"; element roads for thorium, beryllium and zirconium are #2782.

### Merged or cut, and why

| Upstream | Call | Why (who does it) |
| --- | --- | --- |
| Invented materials (schrabidium, australium, desh, saturnite, ghiorsium, star metal, digamma) and everything built from them: Watz, the dark fusion core, Prototype, FLEIJA, Solinium, Balefire, schrabidium and black-hole missiles, taint | **cut** | They collide with the Act 10 materials (Pyrrhium's fuel-free heat, Nullium's unmaking, the Stellar Cannon's lens), or are stat tiers with no role (rules 2 and 11) |
| Every NTM ore block and its worldgen | **cut** | The globe's ore table generates ore. Thorium is placed by `exile-ores` if Ian keeps the thorium road |
| Research reactor, ZIRNOX, PWR | **cut** | Same verb and act as the RBMK (ZIRNOX) or Oritech's reactor (the PWR, a sealed automated block) |
| Fusion torus | **cut** | Same verb and act as the ICF, which wins because it rides the laser grid |
| Particle accelerator, cyclotron | **cut** | Oritech's accelerator, Act 8 |
| Dose code, dosimeter, medicines, decontaminator | **merge** into Exile Core | `RadiationDose`, the Geiger counter, the cure brew. NTM's numbers become exposure rows |
| Asbestos, coal dust | **cut** | Exile Core's lung hazards (spore air, ash air) |
| NTM's own pollution handler, chimneys | **cut** | Exile Core pollution; kept machines that burn get emitter rows |
| Generic machines: assembly, chemical plant, press, shredder, crystallizer, centrifuge, electrolyser, foundry, furnaces, the oil chain, turbines and engines, batteries, tanks, crates, conveyors | **cut** | Create, Oritech, IE, TFMG, MineTorio, the storage family |
| Radar (large, tracking, screen) | **merge** | The pack's one radar is the ABM battery's sensor |
| Satellites, Soyuz, Lambda rocket, sat dock | **cut** | CelesTech's space, Act 9 |
| Teleporter, force field, mining laser, excavator | **cut** | Exile Portals; no wanted verb; Satiscraftory miners and Create drills |
| SEDNA guns, grenades, tools with area abilities, power armour | **cut** | The gun contract (Iron's Arms, Create: Gunsmithing, Superb Warfare); Exile Core's thrown charges; Tinkers and FTB Ultimine. Power armour is Fallout's look, and armour is the gear family's |
| Turrets, the CIWS included | **cut** | MineTorio's base defence; Superb Warfare (its CIWS is the close-in layer); Core turrets |
| Charges, det cord, landmines | **cut** | Exile Core's charges; Superb Warfare's C4 and claymore |
| N2 mine, custom nuke | **cut** | A non-nuclear huge blast is a number on dynamite; the custom nuke is a stat dial |
| Missile tiers 0-4 (generic, strong, cluster, incendiary, buster, burst, inferno, rain, drill, MIRV, volcano, doomsday, decoy, stealth, micro) | **merge** into one airframe | Tiers are stat steps (rule 2). The conventional payloads are Superb Warfare's warheads (§ 2.3) |
| Glyphids, nuclear creeper, Mask Man, UFO, FBI, cyber crab, ducks and the rest | **cut** | MineTorio's biters own the hive bug; Alex's Caves' nucleeper is the nuclear creeper; the rest are in-jokes |
| Ancient tomb, antenna, arctic vault, ruins, spaceships, library; meteorites, geysers, volcano, bedrock ores | **cut** | The pack's own places and biomes; the Starfall owns meteorites |

### 2.1 The RBMK: a station multiblock that takes upgrades

Ian: "I like the RBMK, but it needs to fit in and support upgrades etc."

**What it is.** A column reactor built in a pit: a grid of RBMK columns (fuel, manual and automatic control, moderator,
reflector, absorber, boiler, outgasser, storage), each a 1x1 column several blocks deep, under a lid. Around it stands
the **biological shield**, a ring of shield blocks (leaded concrete). The **console** sets it going. Fuel rods take
reactor-grade uranium, thorium or plutonium MOX.

**Formed like every pack multiblock.** The console forms the reactor the way a formed machine does (#2298): it scans
the shield ring, finds a rectangular grid of columns inside it (3x3 to 15x15), and becomes the master. The footprint
for upgrades is the shield ring plus the lid. Columns built or broken inside a formed reactor re-form it, and a gap in
the shield unforms it (it keeps running, unshielded, and doses whoever is near).

**Upgrades on the pack's model.** The RBMK reads `MachineUpgrades` exactly as other multiblocks do
([multiblock-upgrades.md](multiblock-upgrades.md) § 1): upgrade blocks stand against the shield, and core blocks set
into the lid set its quality. Its definition carries `"upgrades": { "slots": 6, "act": 8 }`: a big machine gets two
more slots than the default 4, and its act is 8, so Oritech's addons (the Act 8 grade in
`exile_core/exile/machine_upgrades/oritech.json`) are its first grade and the Act 9 grade comes with #2404. What each
effect means here:

| Upgrade effect | On the RBMK | Why this mapping |
| --- | --- | --- |
| Speed | Control rods drive faster, and the crane and autoloader move faster | A faster SCRAM and quicker refuelling, never a hotter core: speed never makes a meltdown easier |
| Efficiency | More heat per unit of fuel burned: rods last longer | Fuel economy |
| Capacity | Every column's heat capacity and every boiler's steam store rise | Thermal headroom before a column fails: the forgiving upgrade |
| Chambers | The console can address a larger grid (up 2 columns a side per chamber, to 19x19 at most) | A bigger reactor without a second console |
| Yield | Outgasser and breeder columns make more per neutron (tritium, polonium, plutonium, U-233) | The irradiation road gets better |
| Extender | Two more slots each (Oritech's rule) | |

**Licence boundary.** The port may not depend on Exile Core (§ 3, point 4). So the port declares a small interface,
`ReactorUpgrades` (one call: the multipliers for a formed reactor, with a default of none). Exile Core's compat
implements it with `MachineUpgrades.read(level, footprint, 6, 8)` and registers it when both mods are loaded. This is
the same seam as the IE and TFMG adapters (#2407, #2408), with the arrow pointing from Exile Core to the port.

**Fitting in.**
- *Diegetic.* NTM's RBMK already has physical dials, gauges, levers, keypads and Numitron displays (`RBMKDials`,
  `TileEntityRBMKGauge`, `TileEntityRBMKLever`, `TileEntityRBMKKeyPad`). They are kept as the console's world panel: you
  pull rods at a lever, read heat on a gauge and type a setting on a keypad, with no GUI box (memory "diegetic construct
  menus"). A process card stands by the console the first time.
- *Power.* Boiler columns are a Create boiler heater a step hotter than a superheated blaze. A Create boiler built over
  them runs steam engines, and the alternator turns rotation into electricity. Its pumps and crane draw electricity.
  The cooling tower closes the water loop.
- *Skill.* It trains Engineering. Forming it needs Engineering 55 (Act 8).
- *Meltdown.* A column over its heat limit fails: the lid blows, radiating debris blocks scatter, and the core writes
  land contamination around the pit (§ 2.2). No world-sized blast: a meltdown is a local disaster, not a nuke.
- *Beside Oritech.* Oritech's reactor is a sealed block you feed for FE. The RBMK is a plant you build, run by hand or
  by its automatic rods, that heats Create's steam and breeds isotopes. Two roads to Act 8 power, with two verbs.

**As landed (2026-12-08, #2525; unbuilt).** Square grids only, 3x3 to 19x19, one template each
(`tools/multiblocks/rbmk.py`; over 15 a side runs only with chambers, +4 a side per chamber step); columns are one
block under a lid layer, and a boiler's lid cell may be the bottom of the Create tank. The sim runs only while formed:
a shield gap unforms the reactor and drops every rod (fail-safe), not the unshielded run above (#2777). The world panel
is separate blocks (lever, AZ-5, gauge, a four-key keypad) that serve the nearest reactor within 16 blocks. Boiler
columns give Create heat level 1, 2 or 3 at 100, 400 and 700 °C. Crane and autoloader (#2774), breeders (#2775) and
deep or rectangular grids (#2776) follow. Calls: DESIGN-CALLS § "HBM slice 3"; the port's side: `mods/hbm-ntm/FORK.md`.

**Breeders as landed (2026-12-08, #2775; unbuilt).** Two breeder rods go in fuel columns: U-238 (depleted uranium)
and Th-232. They burn nothing and send no neutrons on, so they are a neutron sink the core must feed; every neutron
caught counts toward a dose of 5e7 (half a fuel rod's life), times the yield upgrade. A fully bred rod comes out as a
fresh fuel rod: U-238 as MOX, Th-232 as HEU-233 (upstream's `rbmk_fuel_heu233`, bred only, a linear burn that never
levels off). Spent rods still go to PUREX (slice 4), HEU-233 for uranium and waste. GameTests
`RbmkGameTest.breederRodComesOutAsBredFuel`, `yieldUpgradeBreedsMore`. Calls: DESIGN-CALLS § "RBMK breeder columns (#2775)".

**Depth and shape settled (2026-12-08, #2776; declined).** Columns stay one block under the lid and grids stay square:
the sim is per column, so depth only adds blocks, and a rectangular core is a square padded with blank columns, which
burns exactly as the bare shape (`RbmkGameTest.blankPaddedStripBurnsLikeTheBareStrip`). An n x m template set (289
files, about 13 times the forming search) was rejected; a Core variable-size matcher is the road if one is ever wanted.
Calls: DESIGN-CALLS § "RBMK tall columns and rectangles (#2776)".

### 2.2 Nukes: crater, fallout, claims and limits

**Crater.** NTM's batched ray explosion (`ExplosionNukeRayBatched`) is ported as one crater engine for every nuke and
the nuclear warhead. Rays go out from the centre, each spending strength on block resistance, and the blocks are
removed chunk by chunk. Crater radius by device: gun-type 40, implosion 48 (more efficient, smaller core), thermonuclear
112 (the excavation device). Broken blocks drop nothing. A ring of scorch (charred logs, glassed sand, fallout layer)
lies to 1.5 times the radius, and the crater and its ring take the crater biomes (inner crater, scorched ring), written
once per chunk at the end.

**Fallout.** It feeds the land-contamination field and lays no falling-block rain. Each chunk gets a level that falls
off with distance, plus a plume downwind along the local wind (`pollution/AirMap`), about three times the radius long.
The fission bombs are dirty. The thermonuclear device is clean: its plume is a fifth as strong, which is why it digs.
The fallout layer block is cosmetic and inside the scorch ring only, and rain washes it off over a few days.

**Land contamination** (Exile Core, slice 2):
- A float per chunk in a SavedData beside `PollutionData`, with the time of its last write.
- *Decay.* Fallout's short-lived isotopes halve every 8 in-game days. A meltdown or waste spill halves every 40.
  Decay is reckoned lazily, from the time stamp when a chunk is read, so unloaded land decays while nobody plays and
  nothing ticks (memory "time runs unattended").
- *Dose.* `AreaExposure` reads it as it reads `min_pollution`, and the Geiger counter clicks.
- *Decontaminate* (the verb): scrape the topsoil (the top layer of a chunk's soil, dug and buried below Y 0 or sealed
  in drums, takes most of the level), wash it (water from a sprinkler or rain over time), or wait.
- *Sources:* nukes, the nuclear warhead, RBMK meltdowns, spilled waste drums, the test range.
- *Food* (#2767, built): a crop harvested or an animal killed on a chunk at 1 unit or more drops items carrying a
  twentieth of the chunk's level each (loot modifier `exile_core:hot_harvest`, `contamination/HotHarvest`; the crop's
  seed stays clean unless it is food; hide and wool stay clean). The load is the item component the scraped soil uses,
  shown in the tooltip, and crafting carries it on (hot wheat into bread); so does cooking (#2797): a furnace or
  smoker (any built on vanilla's), a campfire, a Farmer's Delight pot, the Cook's table, the crafting stump, board
  hand work and the pickling crock, the load pooled over the output stack so hot and clean food still share a slot. Eating doses radiation sickness at 0.1 per
  unit, cut by nothing. Livestock standing on hot land are slowed (amplifier 0 from 1 unit, 1 from 10, 2 from 100) and
  a pairing fails by level/100. Grazing builds a body load (#2798, `contamination/GrazeDose`, an attachment on the
  animal): on hot land it comes halfway to the land's food load in half a day and never past it; off hot land it
  halves every 4 days, reckoned lazily on the unattended clock. Its meat carries the land's load or its own, whichever
  is more, wherever it dies. Feeding it its breeding food clean clears one more day for the time since its last
  feeding (at most twice as fast, fed daily); hot fodder brings it up to the fodder's load. A newborn carries half its
  parents' average load (#2814). Loaded food stacks: stacks differing only by load (clean ones too) merge in the
  inventory pass (`FoodStacks`) with the load averaged by count; other loaded items (scraped soil) merge loaded with
  loaded only (#2814). Numbers are drafts in exile-rules `world/Contamination`.

**Claims and multiplayer.** The pack is played multiplayer, so a nuke must not be a way to wipe a neighbour's work.
- *Protected ground:* home claims (a bed-claimed house, [houses.md](../houses.md)), outpost deeds, town ground (NPC
  towns, Millenaire's and the realms'), boss arenas and ziggurats (`FightBlocks`, `ZigguratProtection`), and the
  structure-guarded blocks.
- *Outside a war (`war` mode), or in `shield` mode:* the crater never removes a block on protected ground the device's owner may not build on. The
  rays stop at its edge, so a town stands like an island in the crater. Fallout from another player's device settles
  there at a tenth of its level. On land the owner may build on (their own home, their company's outposts, the
  wilderness), the crater and fallout fall in full.
- *Server choice:* a server config `nukes.claims` = `war` (default, Ian 2026-12-07: the shield lifts between companies
  or houses at war in the realm simulation, R5), `shield` (claims always stand) or `off`.
- *Towns:* even shielded, a strike on town ground is the worst crime grade: a bounty (`crime/Bounty`), that people's
  and realm's standing crashes, and the realm simulation records an attack, a cause for war.
- *Warning, so no one dies unseen:* arming takes two steps (load the core, then turn the arming key), and a lit device
  counts down 30 seconds. Everyone within three radii hears a siren and sees the device's glow through walls. A missile
  in flight is announced by the radar and siren of any ABM battery whose area it crosses.
- *No-go:* no crater within 256 blocks of the world spawn or a Wake Hall. Players' pods and the Wake Hall are never
  broken.
- Every detonation is written to the war damage record (who, where, what), which the explosives work already keeps.

**Performance limits.**
- *One at a time:* one crater in progress per dimension. A second detonation queues and its flash still plays.
- *Tick budget:* crater work runs in slices on the server thread, at most 5 ms a tick (config). Rays are gathered
  first, then sorted by chunk (as upstream does) and applied a chunk section at a time with direct section writes.
  There is one light update per section, one packet per chunk, and no per-block updates, drops or neighbour cascades.
  A 48-radius crater is about 70 chunks.
- *Resumable:* the crater's work list is saved with the level, so a restart picks it up. Its chunk tickets are freed
  when it ends.
- *Memory (the 8 GB cap):* rays are streamed and the work list is bounded per chunk, so no whole-crater block map is
  held.
- *Clients:* one mushroom-cloud entity (NTM's `EntityNukeTorex` idea) with a particle budget and a level of detail.
  Beyond render distance a client sees only the flash and the sky's tint.
- *Contamination:* reading it costs one float per player per second, and writing it once per chunk per strike.
- *Done when:* a GameTest benchmark detonates an implosion bomb in a loaded test world, and the server holds 18 TPS or
  better throughout, the crater finishes inside 60 s, and the heap does not grow past the run's baseline by more than
  256 MB.

### 2.3 The strategic missile against Superb Warfare's

| | Superb Warfare's missiles | The strategic missile (NTM) |
| --- | --- | --- |
| Fired from | a vehicle or a launcher you crew (TOW at Act 5; the large anti-ground and anti-air at Act 9) | a fixed **launch pad**, assembled at the missile assembly |
| Aimed at | what you can see: guided by line of sight or a lock | a **place**: a coordinate from the Ledger's map or a designator, far beyond sight |
| Range | a few hundred blocks | set by fuel loaded, up to 4,000 blocks along a great circle of the globe (flight chunk-loads only the cell it is in) |
| Countered by | flares, smoke, armour | the ABM battery, then Superb Warfare's CIWS close in |
| Verb | hit a target you see | **strike beyond sight** |

**Distinct, so both stay:** a crew-served guided munition and a fixed ballistic strike on a coordinate are two
roads with different conditions (rule 13).

**Merged:**
- *Conventional warheads.* The strategic missile's conventional payloads are Superb Warfare's warhead parts: HE
  (`he_head`), cluster (`cm_head`), incendiary (`wp_head`) and bunker buster (`ap_head`). NTM's generic, cluster,
  incendiary and buster missiles are not ported.
- *Motor.* Superb Warfare's `missile_engine` is the strategic missile's sustainer stage. Its booster and airframe are
  the port's.

**Added:** the nuclear warhead (a gun-type or implosion core) and the EMP warhead, which only the strategic missile
carries. Neither is on Superb Warfare's vehicles, so its munitions stay conventional. Anti-air stays Superb Warfare's
(aircraft); the ABM battery is against missiles only.

## 3. The licence, file by file

**What the upstream carries.** The repository root holds `LICENSE` (the GPL-3.0 text) and `LICENSE.LESSER` (the
LGPL-3.0 text), and the README says: "licensed under the GNU Lesser General Public License version 3". That pair is
how LGPL-3.0 is always shipped: the LGPL is written as extra permissions on top of the GPL, so its text needs the
GPL's beside it. The GPL file is not a second licence on some files.

**File by file** (every one of the 3,509 Java files was searched for licence and copyright headers):

| Files | Licence | Note |
| --- | --- | --- |
| `src/main/java/com/hbm/**` and `api/hbm/**` (3,497 files) | LGPL-3.0 (repository licence) | no per-file headers at all; **no file is GPL-only** |
| `com/hbm/render/model/ModelCrab.java` | unclear | generated by the Minecraft-SMP Modelling Toolbox with a "Copyright (C) 2017 Minecraft-SMP.de" header, originally for Flan's mod. The cyber crab is cut, so it is not ported |
| `com/hbm/handler/ability/IToolAreaAbility.java` (one method) | CC0 | a ray-trace taken from Tinkers' Construct, public domain. Tools are cut; nothing to carry |
| `com/hbm/blocks/BlockDummyable.java` (one method) | LGPL-3.0, credited "taken from Mellow" | multiblock dummy-block helper. Write our own on NeoForge rather than translate this method |
| `com/hbm/blocks/machine/BlockBeamBase.java` | LGPL-3.0 | a one-line idea credited to GregsLighting; cut with the floodlight |
| `src/main/java/cofh/api/**` (12 files) | CoFH's RF API, no header | the old RF energy interface. Not ported: the pack uses FE |
| `src/main/resources/assets/hbm/**` (textures, models, sounds, lang, manual) | LGPL-3.0 (no separate asset licence) | the sounds' sources are not documented. Item and block art is redrawn to [sprite-style.md](../sprite-style.md) anyway; reuse a sound or OBJ model only after checking where it came from |

The README gives no "or later", so the port is **LGPL-3.0-only**. The issue's note of "some GPL-3.0 files" is not
borne out: there are none.

**What the port obliges:**

1. **Its own licence.** All code translated from NTM, and the module that holds it, is LGPL-3.0-only. The module
   carries both `LICENSE` (GPL-3.0 text) and `LICENSE.LESSER` (LGPL-3.0 text), and its `neoforge.mods.toml` says
   `license="LGPL-3.0-only"`.
2. **Notices.** Keep NTM's copyright and licence notices; say in `FORK.md` and in each changed file's history that
   it was modified, and when (GPL-3.0 § 5a, which the LGPL carries).
3. **Publishing its source.** Anyone who receives the jar (every player on the server, every pack download) must be
   able to get the module's source. The exilecraft repository is **public** on GitHub, so pointing `FORK.md`, the jar's
   `mods.toml` `displayURL` and the pack's credits at `mods/hbm-ntm/` meets this.
4. **The boundary with our own code.** The LGPL lets other code *use* the library under any terms (LGPL-3.0 § 4,
   Combined Works) as long as the library stays a replaceable, separate jar. So the port is its own mod and its own
   jar, and the dependency runs one way: **Exile Core may depend on the port, never the port on Exile Core.** The
   port may use other open mods' APIs (Create's boiler heaters, MIT; CelesTech's and Superb Warfare's items by tag and
   id), but talks to the pack's own code only through data (tags, exposure rows, recipes, the fuel table, emitter rows)
   and through small interfaces declared inside the port that Exile Core implements at runtime: `ContaminationSink`
   (meltdowns, spills, fallout), `ReactorUpgrades` (§ 2.1) and `StrikeGuard` (whether a block may be cratered, § 2.2).

**Does it force a separate repository?** No. The LGPL asks for the source to be available and for the library to be
a separable work, not for its own repository. The pack already carries other licences side by side under `mods/`
(Satiscraftory GPL-3.0, Tide MPL-2.0, Oritech CC0, several MIT). One condition: if the exilecraft repository ever
goes private, `mods/hbm-ntm/` must move to a public repository of its own first.

## 4. Target module and port order

**Target:** a new mod, **`mods/hbm-ntm/`** (mod id `hbm`; the pack never shows mod names). A fork like
`mods/oritech/`: `FORK.md` records the upstream commit, the licence and the pack changes. It is its own Gradle build, so
its licence boundary is also a build boundary. Hard dependencies: NeoForge, Create (boiler heater) and GeckoLib (the
mushroom cloud and the missile). Changes to CelesTech's centrifuge go in CelesTech's fork, and Exile Core's side
(contamination, upgrades, claims, hazards) goes in Exile Core.

Each slice lands with its ledger rows (a new `docs/progression/ledger/nuclear.csv`), its `problems.json` rows where
it adds a hazard, its material-roles rows, and its art redrawn to [sprite-style.md](../sprite-style.md). Under the
monolith rule the code lands unbuilt unless Ian asks for a build.

The riskiest unknowns come first: the contamination field everything writes to, and the RBMK's multiblock seam.

| Slice | What | Issue |
| --- | --- | --- |
| 1 | **Skeleton and enrichment.** Module, licences, `FORK.md`; yellowcake, HF, UF6, uranium grades; leaching and fluorination at the Chemist's bench; UF6 in CelesTech's gas centrifuge, a grade per pass; Oritech's fuel takes reactor-grade uranium. Done when raw uranium becomes an Oritech fuel rod in a dev world, and a GameTest checks three passes reach weapons grade | [#2523](https://github.com/cybersicilian/exilecraft/issues/2523) |
| 2 | **Land contamination and hazards (Exile Core).** The chunk field, lazy decay, `AreaExposure` read, the Geiger reading, scrape/wash/wait, `ContaminationSink`; contaminated crops; the hydroactive rule for alkali metals. Done when a GameTest writes contamination, a player there takes dose, and scraping lowers it | [#2524](https://github.com/cybersicilian/exilecraft/issues/2524) |
| 3 | **The RBMK.** Columns, shield, lid, console world panel, forming, Create boiler heater, meltdown into contamination, cooling tower, outgasser; `ReactorUpgrades` and Exile Core's adapter. Done when a formed RBMK drives a steam engine, an Oritech speed addon on its shield speeds its rods, and pulling every rod melts it down | [#2525](https://github.com/cybersicilian/exilecraft/issues/2525) |
| 4 | **Close the cycle.** PUREX, spent fuel, plutonium-239 merged with Oritech's and ChemLib's, waste drums that spill; the Chicago Pile; the RTG; thorium, beryllium and zirconium roles. Done when spent RBMK fuel returns uranium and plutonium, and a pile breeds plutonium from natural uranium | [#2526](https://github.com/cybersicilian/exilecraft/issues/2526) |
| 5 | **Nukes.** The crater engine with its tick budget and resume, fallout into the field, crater biomes, the `StrikeGuard` claims rules and `nukes.claims`, the gun-type bomb (Alex's Caves' bomb merged into it) and the implosion bomb, arming and siren; the hazmat prefab; vault and blast doors. Done when the benchmark in § 2.2 passes and a shielded home stands in a crater | [#2527](https://github.com/cybersicilian/exilecraft/issues/2527) |
| 6 | **Strategic missiles and defence.** Missile assembly, launch pad, designator and launch table, great-circle flight, Superb Warfare warheads and motor, nuclear and EMP warheads; the ABM battery with the pack radar, and the strategic missile in Superb Warfare's CIWS tag. Done when a missile launched in a dev world lands 2,000 blocks away on a coordinate, and an ABM battery shoots one down | [#2528](https://github.com/cybersicilian/exilecraft/issues/2528) |
| 7 | **Places.** The missile silo and the atomic test range through the structures-from-models pipeline, the crashed bomb to defuse, Artificers lore. Done when both generate on the globe and the test range reads as contaminated | [#2529](https://github.com/cybersicilian/exilecraft/issues/2529) |
| 8 | **The laser roads and Act 9.** SILEX on the laser grid (Act 8); the ICF; the thermonuclear excavation device. Done when an ICF fed by the laser grid makes electricity, and the device cuts a 112-radius crater within the budget | [#2530](https://github.com/cybersicilian/exilecraft/issues/2530) |

## Ian's calls (settled 2026-12-07)

1. **Nukes on other players' land:** war lifts the shield. `nukes.claims` defaults to `war`; `shield` and `off` stay
   server options.
2. **Alex's Caves' nuclear bomb** merges into the gun-type bomb.
3. **Thorium ore** goes on the globe's ore table at Act 8, at uranium's depths.
