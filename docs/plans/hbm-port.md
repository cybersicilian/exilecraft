# HBM's Nuclear Tech: the port plan (#2492)

**Ian, 2026-12-07:** "drop in port, but within the respect of our coherence, cohesion, and redundancy guidelines. Trim
content to fit things in, modify content, etc."

HBM's Nuclear Tech Mod (NTM) exists only for Forge 1.7.10. Upstream: github.com/HbmMods/Hbm-s-Nuclear-Tech-GIT,
branch `master`, read shallow on 2026-12-06 (3,509 Java files; 34 MB of textures, 38 MB of models, 20 MB of sounds).
A 1.7.10 mod cannot be dropped into NeoForge 1.21.1: blocks, tile entities, rendering, networking, items with
metadata and fluids all changed. "Port" here means translating the kept parts onto NeoForge 1.21.1, reading the
upstream classes as the reference. The translated code is still a derivative of NTM, so its licence travels with it
(below).

The yardstick is [README § Rules every family follows](../progression/README.md#rules-every-family-follows), rule 13
and the many-roads principle. Everything NTM does sits at **Act 8** in this pack: uranium is an Act 8 ore (Oritech's
deepslate uranium, Mining 55), the fission reactor is Act 8 (`oritech:reactor`, #938), and the Ender Dragon opens
it. The port does not pull nuclear work earlier.

## What the pack already has (checked, not assumed)

| Job | Owner today | Where |
| --- | --- | --- |
| Uranium ore and raw uranium | Oritech (`oritech:deepslate_uranium_ore`); Alex's Caves uranium merged into it by Almost Unified | `ledger/late-tech.csv`, `ledger/depths.csv` |
| Fission power (FE) | Oritech's reactor, Act 8, Engineering 55 | ladder Power 8, ● built #938 |
| Plutonium | Oritech plutonium dust and pellet; ChemLib's element item | `ledger/late-tech.csv` |
| Radiation dose, lead shielding | Exile Core `body/RadiationDose`, `ExposureTable`, `AreaExposure`, tag `exile_core:radiation_shielding` | #875 (closed) |
| Geiger counter; radiation sickness cure | Exile Core `GeigerCounterItem` (#1033); an alchemy brew (#1037) | closed |
| Radioactive places | Alex's Caves Toxic Caves (Act 8), its radiation and Irradiated effect | `ledger/depths.csv` |
| A nuclear bomb | Alex's Caves `nuclear_bomb`, Act 8, configured to break no blocks | `ledger/depths.csv` |
| Missiles, warheads, C4, mines | Superb Warfare (missiles Acts 5 and 9, C4 and claymore Act 3) | `ledger/warfare.csv` |
| Thrown charges | Exile Core `explosive/` (13 charges, Acts 1-4) | [explosives.md](../explosives.md) |
| Guns | Iron's Arms, Create: Gunsmithing, Superb Warfare's heavy pieces | [guns-and-brewing.md](../guns-and-brewing.md) |
| Processing machines | Create (rotation, Acts 0-6), Oritech (FE, Act 7), IE, TFMG, MineTorio belts and bots | ladder Make and Power rows |
| Power ladder | rotation (Acts 0-2), electricity (Act 3 on), laser grid (Act 7), fission (Act 8), stars (Act 9), Pyrrhium (Act 10) | [ladder.md](../progression/ladder.md) Power |
| Pollution | Exile Core `pollution/`, emitter table `tools/pollution/emitters.csv` | |
| Elements and acids | ChemLib (one item per element), the Chemist's bench and Chemistry skill | [chemistry-early.md](../progression/chemistry-early.md) |
| Fluorite | a gem, Act 1, Chalk Downs veins | [gems.md](../progression/gems.md) |

So radiation, a reactor, a bomb, missiles, guns and every generic machine already have owners. What the pack lacks is
the **fuel cycle**: nothing enriches uranium, nothing reprocesses spent fuel, no reactor is something you run by hand,
and radiation never stays in the land. That is what NTM is uniquely good at, and that is what the port keeps.

## 1. Inventory by family

Counted from the upstream source (`com.hbm.*`).

| Family | Upstream content | Size |
| --- | --- | --- |
| **Ores and materials** | `inventory/material/Mats.java`: about 100 materials, from real ones (uranium and its isotopes U-233/235/238, plutonium 238-241, thorium, polonium, radium, technetium, lead, titanium, tungsten, beryllium, zirconium, niobium, tantalum, lithium, cobalt, rare earths, asbestos, fluorite, borax) to invented ones (schrabidium, australium, desh, saturnite, ghiorsium, star metal, digamma). About 80 ore blocks: overworld, nether, gneiss, depth deposits, bedrock ores, meteorite, Sellafield glass ores | large |
| **Enrichment chain** | yellowcake; uranium hexafluoride (UF6, from fluorite via HF); gas centrifuge cascades (`MachineGasCent`); SILEX laser isotope separation fed by the free-electron laser (`SILEX`, `FEL`); PUREX reprocessing of spent fuel (`MachinePUREX`); dozens of fuel rods and pellets, one set per reactor | medium |
| **Reactors** | Chicago Pile (`pile/`), research reactor, breeding reactor, ZIRNOX, RBMK (`rbmk/`, about 30 parts: fuel, control, moderator, reflector, boiler, outgasser, console, crane, autoloader, dials), PWR, Watz, ICF, fusion torus (`fusion/`), dark fusion core (`Core*`), particle accelerator (`albion/`), cyclotron, RTGs | large |
| **Radiation and hazards** | `hazard/` (radiation, digamma, asbestos, coal dust, hot, hydroactive, explosive, blinding); chunk radiation (`handler/radiation/`, five handlers including a 3D one); fallout; hazmat armour; Geiger counter, dosimeter, medicines, decontaminator; its own pollution (`handler/pollution/`) | medium |
| **Machines** | about 250 tile entities: assembly machine and factory, chemical plant and factory, press, shredder, centrifuge, electrolyser, crystallizer, arc furnace, crucible and foundry, rotary and blast furnaces, the whole oil chain (well, pumpjack, fracking, refinery, vacuum distillation, cracker, reformer, coker, hydrotreater, liquefactor, solidifier, flare), steam, gas and industrial turbines, diesel and combustion engines, Stirling, solar boiler, batteries, cables, fluid ducts, crates and tanks, radar, satellites, teleporter, mining laser, excavator, conveyors, chimneys, cooling towers, blast and vault doors, force field | very large |
| **Weapons** | the SEDNA gun system (about 30 caliber and weapon factories, from .22 to rockets, flamers, energy guns), about 90 armour classes (power armour included), about 100 tools with area abilities, grenades, 15 turrets | very large |
| **Bombs and missiles** | eleven nukes (Gadget, Little Boy, Fat Man, Ivy Mike, Tsar, Prototype, FLEIJA, Solinium, N2, Balefire, custom); charges (C4, semtex, dynamite, miner charge, det cord); landmines; missiles tiers 0-4, anti-ballistic, stealth, custom missile assembly, launch pads, Soyuz rocket, satellites | large |
| **Structures and world** | dungeons (ancient tomb, antenna, arctic vault, three desert atomic sites, ruins, silo, two spaceships, library); glyphid hives; No Man's Land and crater biomes; meteorites; geysers; volcano; bedrock ores | medium |
| **Mobs** | about 25: glyphids, nuclear and other creepers, Mask Man, UFO, FBI agents and drone, cyber crab, tesla crab, taint, ducks, pigeons, Balls-O-Tron | medium |

## 2. Settled: keep, merge, gate, hide or cut

Every row that is cut names who already does the job (rule 9: never leave a hole). Every kept family names its one
verb and its act.

### Ores and materials: **merge**, then **cut** the rest

- **Merge** into existing items by `#c:` tags (rule 7): uranium (Oritech's ore, ChemLib's element items), plutonium
  (Oritech's pellet and ChemLib's element), lead, fluorite (the pack gem), graphite, boron, beryllium, zirconium if a
  kept part needs them. NTM's copies of these are never registered.
- **Keep** only the forms the fuel cycle needs, as items of the port: yellowcake, uranium hexafluoride (fluid, mB),
  enriched uranium, depleted uranium, spent fuel, plutonium-239 as a form of ChemLib plutonium, fission waste. Each is
  a stage of one verb, not a new material (rule 11 is unchanged: uranium's role stays "fission fuel"; depleted
  uranium gets no gear role of its own unless the gear family asks).
- **Cut** every invented material (schrabidium, australium, desh, saturnite, ghiorsium, star metal, digamma and their
  alloys): they would be stat-only tiers with no role (rules 2 and 11). **Cut** every NTM ore block and its
  worldgen: the pack's ores and the globe's ore table own generation.

### Enrichment chain: **keep**. Verb: *enrich*. Act 8

Raw uranium goes from ore to reactor fuel through real chemistry, and the fissile share is raised step by step.

1. **Leach** crushed uranium with sulfuric acid at the Chemist's bench into yellowcake (Chemistry skill). The crusher
   is Create's or Oritech's; NTM's shredder is cut.
2. **Fluorinate**: hydrogen fluoride from fluorite and sulfuric acid (real chemistry, so fluorite gains a reagent use;
   update [material-roles.md](../progression/material-roles.md)), then yellowcake to UF6.
3. **Spin** UF6 through a cascade of gas centrifuges (ported from `MachineGasCent`). Each centrifuge raises the
   fraction a little; a cascade is many of them in a row, each fed by the last. Out come enriched and depleted
   uranium. They run on the pack's electricity (FE on Exile wiring), the plain port.
4. **A second road, later:** SILEX, laser isotope separation, as a laser-only machine on the Act 7 laser grid
   (#1104). It is compact and fast but needs the beam; the cascade is big and slow but needs only wire. Two lenses,
   two verbs (rule 13).

**Cohesion:** Oritech's reactor fuel rods take enriched uranium instead of raw uranium, so the chain has a sink from
the first slice, and Alex's Caves' uranium rod stays a light and nuclear-furnace fuel, as its ledger row says.

### Reactors: **keep the RBMK**; **cut** the rest

- **Keep: the RBMK.** Verb: *steer a reactor*. Act 8. A column reactor built block by block, which you run: fuel
  rods, manual and automatic control rods, graphite moderators, reflectors and boiler columns, read on its dials and
  console. Its heat boils water in a Create boiler built over its boiler columns (they register as a Create boiler
  heater, a step hotter than a superheated blaze), so it drives Create steam engines and, through the alternator,
  the electricity grid: the pack's own engines, not NTM's turbines. Overheat it and it melts down. NTM's
  RBMK is its signature machine and nothing in the pack does this.
- **Oritech's reactor stays** beside it: a sealed block that turns fuel into FE with no steering. Two roads to the
  same problem (power at Act 8) with two verbs: operate a live reactor, or build and feed a sealed one. This is the
  default; whether the RBMK should replace Oritech's reactor instead is Ian's call (below).
- **Merge** breeding into the RBMK: a breeder rod is one of its rod kinds, so the breeding reactor goes.
- **Cut** the Chicago Pile, research reactor, ZIRNOX and PWR (each a second reactor with the same verb as the RBMK,
  rule 1); Watz, ICF, the fusion torus and the dark fusion core (stat tiers above fission; Act 9 power is stars and
  Act 10 is Pyrrhium, rule 2); the particle accelerator (Oritech's is Act 8) and the cyclotron; RTGs (fuel-free heat
  is Pyrrhium's verb at Act 10).

### Radiation and hazards: **merge** into Exile Core

- **Dose stays Exile Core's.** NTM's `HazardSystem` and its radiation numbers are not ported as code. Each kept item's
  and block's radiation becomes a row in Exile Core's exposure data (`data/exile_core/exile/exposure/`), and kept
  block entities that radiate are tagged so `RadiationDose` finds them. Lead lining, lead walls and leaded concrete
  already stop it (#875). The Geiger counter (#1033) and the cure brew (#1037) stay the pack's.
- **Merge: land contamination.** NTM's chunk radiation (`handler/radiation/`) is the one hazard idea the pack lacks:
  radiation that stays in the ground after a meltdown, a waste spill or a bomb, decays over time, and doses whoever
  stands there. It becomes an Exile Core chunk field beside pollution, read by `AreaExposure` (the way it already
  reads `min_pollution`). Verb: *decontaminate*: scrape and bury topsoil, wash it, or wait it out. Act 8. Sources: an
  RBMK meltdown, spilled waste, Alex's Caves' bomb.
- **Cut:** hazmat armour (gear rule 6: Tinkers with lead lining), digamma, asbestos and coal dust (Exile Core has lung
  hazards: spore air, ash air), NTM's dosimeter and medicines (the Geiger counter and the brew do it), NTM's own
  pollution handler (Exile Core's pollution owns smoke; kept machines get emitter rows in
  `tools/pollution/emitters.csv` if they burn anything).

### Machines: **cut**, except the fuel cycle's own

- **Keep** only machines that carry a kept verb: the gas centrifuge, the RBMK's parts, PUREX (below) and, later,
  SILEX.
- **Keep: PUREX.** Verb: *reprocess*. Act 8. Spent fuel dissolves in nitric acid (the retort's aqua fortis) and
  splits into uranium to reuse, plutonium-239 and fission waste. The waste is stored in drums that radiate and can
  spill into land contamination. This closes the fuel cycle and gives plutonium a made source next to Oritech's.
- **Cut** everything else. Each has its owner: presses, crushers, mixers and centrifuges (Create, Oritech); foundry,
  crucible and casting (Tinkers smeltery, Create, Oritech foundry); arc and blast furnaces (IE, the pack's
  bloomery); the oil chain (TFMG, Oritech refinery); engines and turbines (Create, IE, TFMG, Create Diesel
  Generators); batteries, cables and ducts (the alternator, modular accumulator, Exile wiring, pipes); storage
  (the pack's storage family); radar, satellites and rockets (CelesTech, Act 9); conveyors and cranes (MineTorio);
  the mining laser and excavator (Satiscraftory miners, Create drills); teleporter, force field, blast and vault doors
  (no verb the pack wants that its own mods lack).

### Weapons: **cut**

All guns, tools and armour are cut (rule 6, and the gun contract in [guns-and-brewing.md](../guns-and-brewing.md):
Iron's Arms, Create: Gunsmithing and Superb Warfare own every gun job). NTM's turrets are cut (MineTorio, Superb
Warfare). Its grenades are cut (Exile Core's thrown charges). Nothing is asked of the gear family: no NTM tool or
armour has a verb a Tinkers build lacks except radiation shielding, which lead lining already gives.

### Bombs and missiles: **merge** the nuke, **cut** the rest

- **Merge:** the pack keeps one nuclear bomb, Alex's Caves', at Act 8 (rule 1). NTM's eleven nukes are cut. Its blast
  and fallout code is kept on the shelf as the way to give that one bomb a crater and fallout, should Ian want bombs
  that break the world (it is configured today to break no blocks).
- **Cut** NTM's charges, det cord and landmines (Exile Core's charges, Superb Warfare's C4 and claymore), and all
  missiles, launch pads, the Soyuz and satellites (Superb Warfare's missiles at Acts 5 and 9, the Stellar Cannon,
  CelesTech's space at Act 9).

### Structures and world: **cut**

Dungeons, biomes, meteorites, geysers and volcanoes are cut: the pack's places come from its own structure pipeline
([structures-from-models.md](../structures-from-models.md)) and its own biomes. Alex's Caves' Toxic Caves already is
the radioactive place at Act 8. Glyphids are cut (MineTorio's horror biters own the hive-bug role).

### Mobs: **cut**

The nuclear creeper duplicates Alex's Caves' nucleeper; the rest are NTM's in-jokes. No mob is ported, so no Systema
or bestiary rows are owed.

### Summary

| Family | Call | Verb | Act |
| --- | --- | --- | --- |
| Ores and materials | merge (real), cut (invented) | (forms of uranium only) | 8 |
| Enrichment chain | keep | enrich (leach, fluorinate, spin) | 8 |
| RBMK | keep | steer a reactor | 8 |
| Other reactors | cut, breeding merged into RBMK | | |
| Radiation dose | merge into Exile Core | | |
| Land contamination | merge into Exile Core | decontaminate | 8 |
| PUREX | keep | reprocess | 8 |
| SILEX | gate (later slice, laser grid) | enrich by laser | 8 |
| Other machines | cut | | |
| Weapons, armour, tools, turrets | cut | | |
| Nukes | merge into Alex's Caves' bomb | | |
| Missiles, charges, mines | cut | | |
| Structures, biomes, mobs | cut | | |

Roughly 5% of NTM survives: the gas centrifuge, the RBMK, PUREX, SILEX later, the land-contamination idea, and the
fuel cycle's items. That is the whole of what it does that nothing else in the pack does.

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
   port may use other open mods' APIs (Create's boiler heaters, MIT), but talks to the pack's own code only through
   data (tags, exposure rows, recipes, the fuel table, emitter rows) and through a
   small interface declared inside the port (say `ContaminationSink`) that Exile Core implements at runtime. That
   keeps Exile Core and the rest of the pack under their own terms, and keeps every line that must be LGPL inside
   one folder.

**Does it force a separate repository?** No. The LGPL asks for the source to be available and for the library to be
a separable work, not for its own repository. The pack already carries other licences side by side under `mods/`
(Satiscraftory GPL-3.0, Tide MPL-2.0, Oritech CC0, several MIT). One condition: if the exilecraft repository ever
goes private, `mods/hbm-ntm/` must move to a public repository of its own first.

## 4. Target module and port order

**Target:** a new mod, **`mods/hbm-ntm/`** (mod id `hbm`, display name kept off every player surface: the pack never
shows mod names). A fork like `mods/oritech/` and `mods/monster-expansion/`: `FORK.md` records the upstream commit, the
licence and the pack changes. It is its own Gradle build, so its licence boundary is also a build boundary. It does
**not** go in Exile Core (point 4 above). Its hard dependencies are NeoForge and Create (for the boiler heater);
GeckoLib only if a kept machine needs animation.

Each slice lands with its ledger rows (a new `docs/progression/ledger/nuclear.csv`), its `problems.json` rows where it
adds a hazard, and its material-roles update.

**Slice 1, the minimal chain (enrich and burn):**

- Module skeleton, `LICENSE`, `LICENSE.LESSER`, `FORK.md`.
- Items and fluids: yellowcake, hydrogen fluoride, UF6, enriched and depleted uranium.
- Recipes as data: leaching and fluorination at the Chemist's bench (Chemistry skill); fluorite to HF.
- The gas centrifuge, ported from `MachineGasCent`, on FE, chainable into a cascade.
- Oritech's reactor fuel takes enriched uranium (a datapack recipe change).
- Exposure rows: UF6, enriched uranium and the centrifuge's contents dose by Exile Core's rules.
- Done when: raw uranium to enriched uranium to an Oritech fuel rod works in a dev world, and a GameTest checks a
  three-centrifuge cascade raises the fraction.

**Slice 2, the RBMK:** fuel, control (manual and automatic), moderator, reflector and boiler columns, the console and
dials; the boiler columns as a Create boiler heater, so a Create boiler over them runs steam engines; meltdown as a blast
that scatters radiating debris blocks (dosed by Exile Core's block-entity rule until slice 3). Done when an RBMK runs
stably, drives a steam engine, and melts down when its rods are pulled.

**Slice 3, land contamination (in Exile Core):** a chunk field beside pollution, its decay, its read in
`AreaExposure`, and the decontaminate verbs; the port's meltdown and spills write to it through `ContaminationSink`.

**Slice 4, close the cycle:** PUREX, spent fuel, plutonium-239 (merged with Oritech's and ChemLib's), waste drums that
radiate and spill. Then SILEX as the laser-grid road to enrichment.

**Slice 5 (only on Ian's word):** a crater and fallout for Alex's Caves' nuclear bomb, from NTM's blast code.

## Ian's calls

1. **The RBMK beside Oritech's reactor, or instead of it?** Default taken: beside (two roads to Act 8 power).
2. **Should a nuclear bomb break the world** (crater and lasting fallout), or stay as configured now, breaking no
   blocks? Default: stays as is; slice 5 waits.
3. **A strategic missile** (a launch pad that strikes a far coordinate): none in the plan. Default: cut.
