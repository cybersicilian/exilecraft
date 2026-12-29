# Late tech: Oritech, CelesTech, Creating Space, Cosmonautics

Family `late-tech` (namespaces `oritech`, `celestech`, `creatingspace`, `rocketnautics`). Ledger:
`docs/progression/ledger/late-tech.csv` (711 rows; every one of the 1,013 item and block ids is covered).
Audited 29 Nov 2026 against the content index (Oritech 1.2.14, CelesTech 0.1.10 alpha, Creating Space 1.7.23,
Cosmonautics 26.08.307). Our fork is Oritech 1.2.15 (`mods/oritech`); the index is one patch behind.

## What was checked

- Every item, block, fluid and entity of the four mods; all 1,665 recipes (Oritech 965, CelesTech 387, Creating Space
  248, Cosmonautics 65), including Oritech's compat recipes for mods that are in the pack (Create, AE2, Iron's Spells,
  ExtendedAE). Recipes for mods not in the pack (Mekanism, EnderIO, IE, Productive Metalworks, Powah...) never load.
- Every loot table: Oritech 161 (block drops, plus its override of vanilla's jungle leaves for bananas), CelesTech 80 and
  Cosmonautics 40 (block drops only), Creating Space's three chest tables (its own cobalt, nickel and blueprints: emptied).
- Worldgen: Oritech's nickel, platinum (Overworld and End), uranium patches, oil springs and bedrock resource nodes;
  CelesTech's ilmenite, pentlandite and spodumene; Creating Space's Overworld nickel, Moon, Mars, Venus and orbit;
  Cosmonautics' Overworld titanium, orbit and seven-biome Moon.
- Configs: `oritech-common.toml`, `oritech-startup.toml`, `celestech-server.toml`, `creatingspace-*.toml`,
  `rocketnautics-server.toml`.

## The act ladder

| Act | Gate | What opens |
| --- | --- | --- |
| 7 | Nickel (every Oritech machine needs a motor or magnetic coil), Engineering 46 | Oritech: pulverizer, fragment forge, foundry (adamant, energite, biosteel), centrifuge, refinery and oil, assembler, cooler, laser arm and quarry, pump, gantries, basic/lava/steam generators, plastic (FE runs on the Act 3 energy wires; Oritech's energy pipe is cut, #407) and carbon fibre |
| 8 | Platinum (End only now), uranium, Engineering 55 | Oritech: flux gate and superconductor, large storage, solar, bio generator, reactor (radiation), particle accelerator, atomic forge, duratium, deep drill. CelesTech's entry: structure assembler, arc furnace (titanium from ilmenite under argon, invar, lithium), fabricator tiers I-II, PEM electrolyzer, cryogenizer, rocket shipyard and uncrewed asteroid missions; tier I implants at the implant table, made of Oritech's Act 8 parts (pacing move `implants-tier-1`) |
| 9 | Star matter, titanium alloy, Engineering 65 | CelesTech's stellar tier (star radar, Portable Stellar Cannon, nebula condenser, star generators, stellar foundry and forge, fabricator III-V), implant tier II (tier III at Act 10), combat drones (Summoning); Oritech's prometheum and core 7; Cosmonautics: crewed rockets, orbit and the Moon |

## The space spine (design call 1, default applied)

One way to space. **Cosmonautics owns crewed rockets and the places they reach (orbit and the Moon).** Its rockets are
thrusters, separators and RCS on Aeronautics ships, so space flight is the pack's one vehicle family, built block by
block. **CelesTech owns the space tier's tech:** uncrewed asteroid-mining rockets (Act 8, the "CelesTech rockets" of the
map), star power, the Portable Stellar Cannon, implants and drones. **Creating Space is cut**: its Create-contraption rockets are a
second vehicle system, its Moon duplicates Cosmonautics', Mars and Venus have no act, its spacesuits are gear and its
five alloys have no Tinkers rows. Titanium has one ore: Cosmonautics' `titanium_ore` and `raw_titanium` (materials' table, wave 2; CelesTech's
ilmenite ore and ilmenite merge into them). Raw titanium crushes to CelesTech's ilmenite dust, which its arc furnace
reduces under argon; Cosmonautics' titanium ingot, sheet and block merge into ChemLib's titanium, so Act 8 CelesTech
feeds Act 9 rockets. Materials puts titanium at Act 9; I keep the ore at Act 8 because CelesTech's Act 8 shipyard needs
titanium plates (materials, please confirm or move both).

## What the data pack changes (`datapacks/exile-progression/data/{oritech,celestech,creatingspace,rocketnautics}/`)

- **552 recipes removed** (wave 3 added 34; see Wave 3) (`neoforge:false`): every Creating Space recipe (248); Oritech's cut gear, pipes, augment
  stations, enchanter, spawner, drone port, nukes and all 29 `oritech:augment/*` definitions; Oritech's by-hand alloys,
  its Create mixing/crushing/washing compat (including `mixing/compat/create/electrum`), its Iron's Spells raw-mithril
  grinder and pulverizer recipes (mithril is cut by magic), nine particle collisions that conjured other acts'
  materials (diamond, echo shard, elytra, heavy core, Nether Star, netherite, platinum, plutonium, fluxite), second
  routes in the ore chain (dry centrifuge, sheol refining, atomic-forge dusts), silicon wash, bio-plastic, assembler
  transmutations (blaze rod, book, fire charge, shroomlight, slime), `crafting/assembleralt` (the crafter route), the
  fuel generator and its `fuelgen/*` fuels, the biofuel line (`centrifuge/fluid/biofuel`, `refinery/biodiesel`), the
  1:1 netherite foundry recipe; CelesTech's ore crushing and dust smelting, its steel, nickel, silicon and plate
  recipes, cables, item tubes, water pump, charger, thermoelectric generator, kinetic transducers and the implanted
  pocket; Cosmonautics' jetpack and leg thrusters.
- **39 recipes rewritten** (wave 3 added 6): Oritech's fluxite inputs to `#c:gems/fluix`, fluxite byproducts dropped; recipes that took
  Oritech pipes take a hopper or `#c:plates/copper`; electrum is gold with silver; foundry brass takes `#c:ingots/zinc`.
  Wave 2: the assembler takes a crafting table instead of the crafter (vanilla's request); the hunter addon and tree
  feller take `#c:ingots/steel` instead of an iron sword and axe; the silk-touch addon uses a diamond. For the Quarry Addon, set a silver plate
  under lead glass and above the machine plating between two motors. The motors sweep the laser across the quarry.
  This Act 7 recipe loads when Oritech has the addon and lacks the Laser Mirror. Builds with the mirror keep its recipe.
  Ten CelesTech entry recipes (structure
  assembler, structure loader, arc furnace, resonant pulverizer, rolling mill, PEM electrolyzer, implant table,
  tracking antenna, chip bank, neural visor) take `#c:ingots/platinum`: they needed only iron and steel, which opened
  the space tier at Act 4.
- **26 recipes added** (wave 2): `celestech:crushing/raw_titanium` (`#c:raw_materials/titanium` to ilmenite dust, 50%
  a second) and `celestech:crushing/spodumene` (to lithium dust, 50% a second), the Create crush steps materials asked
  for; `oritech:centrifuge/bees/*`, 24 recipes mirroring nature's `complicated_bees:pressing/*` (nature's request),
  each product the press gives at 25% or more as one item, 100 ticks.
- **Loot**: Creating Space's three chest tables emptied.
- **Worldgen**: Oritech's Overworld platinum off (End only); its three resource-node features keep their nodes but the
  surface boulders are plain deepslate (no loose diamond, gold or emerald ore at Act 0), emerald and platinum nodes are
  gone and the rare node's turbofuel overlay is crude oil. Creating Space's Overworld nickel off. CelesTech's ilmenite
  (`menas_acto1`) off, since titanium is Cosmonautics' ore now; its pentlandite placement emptied (count 0).
  Cosmonautics' Overworld titanium stays on until exile-ores places it (hook 3).

Configs: `pack/config/oritech-common.toml` (accelerator collisions can no longer light Nether or End portals; chainsaw
tree cutting off), `pack/config/celestech-server.toml` (the Holotablet guide is not handed out). Core data:
`machine_xp/oritech.json` loses the cut machines; new `machine_xp/celestech.json`, `machine_xp/rocketnautics.json`,
`skill_xp/celestech.json` (ids, since CelesTech's tags are broken).

## Cuts and what replaces them (full list in the ledger and cuts.md)

Oritech tools, exosuit, jetpacks, mace and laser (Tinkers; Exile Tinkers' wings); augments and stations (CelesTech
implants); enchanter and catalyst (Apotheosis at the Arcana bench); spawner cage and controller (fauna rules); item and
fluid pipes, ducts, booster and filter (Create); fuel generator (Diesel's engine into the CA alternator); liquid
biofuel (Diesel's biodiesel); drone port (trains and vehicles); nukes (Big Cannons); fluxite (AE2
fluix); Oritech silicon routes (AE2 silicon); emerald and Overworld platinum nodes. Merged into one item: Oritech's and
CelesTech's steel, electrum, silicon, nickel, platinum, uranium, titanium, lithium and dusts; CelesTech's ilmenite ores
and ilmenite into Cosmonautics' titanium ore and raw titanium. CelesTech's cables
(the energy wires, Ender IO conduits; #407), item tubes and junction sorter (Create), charger, thermoelectric generator, solar panel, energy bank
(Oritech), kinetic transducers (Crafts and Additions), water pump (Create). Creating Space: everything (Cosmonautics and
CelesTech). Cosmonautics: jetpack and leg thrusters (wings).

## Hooks (each can become an issue)

1. **Oritech ore chain and foundry counts** (Oritech fork, #8). *Partly done (#267): foundry counts shipped, netherite is 4 scrap + 4 gold; the Roast step and yields remain (#120).*
   What: rename the clump-and-gem chain to crush, wash, roast, reduce, refine with SO2 capture; give the foundry
   ingredient counts so netherite is 4 scrap + 4 gold; cut the target designator if nothing kept needs it. Why: the
   design's ore chain, and the foundry ignores counts (the 1:1 netherite recipe is removed meanwhile). Where:
   `mods/oritech` recipe types and `oritech:foundry/*`. Done when the chain shows the five steps and the foundry runs 4 + 4.
2. **Oritech units, screens and pollution** (Oritech fork, #8, #35, #38).
   What: J and W instead of FE and RF/t, in-world screens, generators and processors feed pollution and garbage. Why:
   the pack's units and pollution rule. Where: `mods/oritech` UI and machine tick code. Done when no FE or RF/t shows
   and machines pollute.
3. **Ore placement moves to exile-ores** (world generation, #7).
   What: place nickel (Act 7), platinum in the End and uranium (Act 8), titanium, pentlandite and spodumene (Act 8; deep
   or the outer End) in the ore pack, then switch off `oritech:ore_nickel`, `ore_platinum_end`, `uranium_patch`,
   Cosmonautics' `add_titanium_ore` and CelesTech's `menas_tier1`. Why: one ore system with act bands. Where: the
   exile-ores data pack and these biome modifiers. Done when each ore is placed once, by exile-ores. Until then the
   mods' own placement stays (rule 9).
4. **Reactor radiation** (Exile Core hazards).
   What: the uranium reactor's spent fuel and waste irradiate; lead lining protects. Why: Act 8's hazard. Where: Core
   hazards plus an Oritech fork hook on the reactor. Done when the Act 8 reactor has a hazard that a lead-lined set
   blocks, shared with create-power's hook 2.
5. **Implants on Core stats** (done, #939). CelesTech keeps its surgery; Exile Core scales each implant by the health
   of the body part its zone sits in, and the learning implant raises skill XP, not vanilla XP (`CelestechImplants`,
   docs/implants.md). Tiers II-III stay as upgrades in place, each its act's grade (DESIGN-CALLS: CelesTech implants on
   Core's body).
6. **CelesTech plumbing and gases** (done, #940). Its machines open their fluid ports to Create's pipes, pumps, valves
   and tanks (`#exile_core:celestech_fluid_conduits`); its nine pipes are cut to Create's fluid pipe and the recipes
   that took them take it. Its code-made hydrogen, oxygen, helium, argon and nitrogen are ChemLib's (one fluid holder,
   `ChemLibGasesMixin`), and its recipes take `#c:helium` and `#c:argon`. Its tanks stay (Ian's 2026-12-01 card on tank
   tiers); chip levels II-III stay as tiers (Ian, 2026-12-01). The liquid gases, nebula gas, enriched gas and
   deuterium stay CelesTech's.
7. **Asteroid loot and multiblock costs** (CelesTech fork).
   What: mission returns become loot tables returning only what maps don't drop; multiblock build costs use Act 8-9
   materials. Why: missions must not short-cut the acts. Where: CelesTech's mission and multiblock code. Done when
   missions roll our loot tables. (The keys go into the Stellar Cannon at the south pole, not CelesTech's:
   [../../stellar-cannon.md](../../stellar-cannon.md).)
8. **CelesTech tags point at stale ids** (materials or CelesTech fork).
   What: 0.1.10's tag files name Spanish ids (`lingote_niquel`, `mena_ilmenita`), so every celestech `c:` tag is empty.
   Why: AU and recipes read tags. Where: materials' tag files, or the fork's `data/c/tags`. Done when `#c:ingots/nickel`
   etc. hold CelesTech's real ids (materials says this is done).
9. **Cosmonautics vacuum and boots** (Cosmonautics compat).
   What: its vacuum check accepts CelesTech's hermetic seal implant, then the space helmet is cut; anchor boots become
   gear's magnetic-anchor Tinkers boots modifier. Why: one breathing route (design call 5). Where: a compat mixin on
   Cosmonautics' vacuum check. Done when the implant lets a player breathe in orbit and the helmet is gone.
10. **The Moon's content** (world generation).
    What: Cosmonautics' Moon has no ores, structures or loot; add the Act 9 space metals, Moon pieces of the
    second-wave hangars, and the space music disc as loot. Why: Act 9 needs a reason to land. Where: rocketnautics
    dimension data. Done when the Moon has Act 9 ores and a structure with loot.
11. **Drop Creating Space from packwiz** (roster). Done (#120): the jar, its data-pack overrides, its rule file and its
    ledger rows are gone.
    What: remove the jar. Why: the data cut leaves it inert. Where: `pack/mods/`. Done when the jar is gone and the
    ledger's creatingspace rows are dropped.
12. **Oritech cables take any FE** (Oritech fork; create-power's request).
    What: Oritech cables pull from and push to any block with an FE capability (CA alternators and accumulators, New
    Age generators). Why: one electric network after Act 7. Where: the cable network code in `mods/oritech`. Done when a
    CA alternator powers an Oritech machine through Oritech cables.
    Since #407 the energy pipe is cut and the energy wires (Ender IO conduits) carry FE between mods; the fork change
    now matters only for the superconductor (Act 8).

13. **Sulfuric acid (closed in wave 3b).** Materials merged ChemLib's acid bucket into Oritech's acid (AU), so Oritech's
    acid is the survivor. The leach takes `#c:sulfuric_acid`, which holds both. Merging the other way would make a cycle.
14. **Create's wrench works on CelesTech machines** (CelesTech fork).
    What: `celestech:wrench` is merged into `create:wrench` and its recipe is off. Check whether CelesTech's code reads
    its own wrench (to rotate or dismantle machines), and if so make it accept `#c:tools/wrench`. Why: Create's wrench
    is the pack's wrench. Where: CelesTech's wrench handling. Done when Create's wrench rotates and dismantles CelesTech
    machines.
    Status: done (#944). CelesTech's pipes read its own wrench class; Exile Core's `PipeWrenchMixin` lets any
    `#c:tools/wrench` toggle them. Its machines have no wrench code, so they join `#create:wrench_pickup` (Core data):
    sneak with Create's wrench to pick one up. GameTest `CelestechWrenchGameTest` (`-PwithMagic -PwithCelestech`).
15. **CelesTech's monitors as the Act 8-9 surface style** (Exile Core surfaces and the CelesTech fork, #705, #38).
    What: Core's surfaces get a per-act style extension point; the fork registers CelesTech's monitor and hologram
    renderer as the Act 8-9 style; Oritech's Act 8 machines (reactor, particle accelerator, atomic forge, deep drill,
    large storage, flux gate) and our Act 8+ blocks draw through it. Why: rule 4 and one look per act. Done when one
    Oritech Act 8 machine works through a CelesTech-style monitor in a dev world.
16. **Holotablet without its guide apps** (#707). What: remove the Wiki and Blueprints apps; keep
    telemetry, missions, atlas, meteorites and report. Why: rule 4 (the Ledger is the guide). Done when the tablet
    opens with neither.
    **Applied** without a fork, by Exile Core mixins (`celestech.client.HolotabletGuideAppsMixin`,
    `TeclaVerOffMixin`): Wiki, Blueprints and the newer "Stuck?" recipe path (it only opens Wiki pages) are off the
    home screen and can't be opened; the hold-to-view keys are gone. Building the machines is the Ledger's
    "Space-age machines" process (Structure Loader and Structure Assembler).

## Requests to other families

- **materials**: tag CelesTech's real ids (`celestech:nickel_ingot`, `titanium_ingot`, `titanium_plate`, `steel_ingot`,
  `steel_plate`, `nickel_plate`, `lithium_ingot`, `lithium_dust`, `invar_ingot`, `silicon`, its dusts, `pentlandite`,
  `ilmenite`, `spodumene` and the three ores) into `c:`; Almost Unified survivors: ChemLib for nickel, platinum,
  uranium, titanium, lithium; one steel, electrum and silicon (AE2's); confirm `#c:gems/fluix` and
  `#c:storage_blocks/fluix` hold AE2's fluix; give ilmenite and spodumene a Create crush step; add material rows for
  invar, titanium, lithium (Act 8), titanium alloy, solar alloy, iridium alloy (Act 9); TFMG's oil and plastic versus
  Oritech's oil chain ("no second plastic").
- **gear**: Tinkers modifiers to carry on Oritech's drill head and jetpack module, and a magnetic-anchor boots modifier;
  no vacuum-breathing helmet modifier (the hermetic seal implant is the one way); Tinkers rows for adamant, duratium and
  titanium alloy if they are to be gear.
- **vanilla**: merge Oritech's `minecraft:blocks/jungle_leaves` override (done; since Ian's card of 1 Dec the pack's
  table has no banana pool: Alex's Mobs' loot modifier sheds the pack's one banana, `alexsmobs:banana`, #1403); mining-tier tags so
  ilmenite and spodumene (tagged `needs_iron_tool`) and platinum need the Act 8 tier.
- **create-power**: CelesTech's kinetic transducers are cut for Crafts and Additions; check Diesel Generators against
  Oritech's fuel generator (done: Oritech's is cut); decide design call 8 with me.
- **food**: `oritech:banana` is merged into Alex's Mobs' banana (Ian's card, 1 Dec), which has the food row; Creating Space's space food is cut, so Act 9 rations are the food family's.
- **vehicles**: Cosmonautics rides on Aeronautics and Sable: keep them reaching Act 9; the vehicles table's
  "9 | CelesTech rockets" becomes Cosmonautics rockets.
- **docs**: `docs/wiring.md` gains CelesTech and Cosmonautics rows (machine_xp and skill_xp now exist); the design's
  Multiblocks table (Oritech pulverizer and foundry at Act 3, centrifuge and assembler at Act 4) needs the call below.

## Design calls

1. **Which mod owns space.** (a) Cosmonautics owns crewed rockets, orbit and the Moon; CelesTech owns uncrewed missions,
   star power, implants and the Cannon; Creating Space is cut. (b) Creating Space owns rockets and three planets; cut
   Cosmonautics. (c) Cosmonautics rockets fly to Creating Space's planets (fork work in both). **Recommend and applied:
   (a)**, since it keeps one vehicle family and the map's "Orbit and the Moon".
2. **When Oritech opens.** Act 7 (Materials tab, Audit, the family brief) or the Multiblocks table's Act 3 pulverizer
   and foundry. **Applied: Act 7**; Acts 3-6 processing is Create's. The Multiblocks table should change.
3. **One Stellar Cannon.** CelesTech already ships a Stellar Cannon that breaks stars for matter. Make it ours (the fork
   adds firing the four keys) or build ours and rename CelesTech's. **Applied: one cannon, CelesTech's.**
   *Superseded* (Ian, 2026-12-03): the Stellar Cannon is ours, the south pole's Rising built as a gun
   ([../../stellar-cannon.md](../../stellar-cannon.md)), and takes the keys. CelesTech's is renamed the **Portable
   Stellar Cannon** and keeps breaking stars for matter at Act 9.
4. **When implants start.** With Oritech's augments cut, nothing fills the design's Act 7 implants, and CelesTech's
   tier I recipes need stellar parts (Act 9). Keep Act 9, or rewrite tier I to Act 8 materials. **Applied: Act 9.**
5. **Breathing in vacuum.** CelesTech's hermetic seal implant or a Tinkers respirator helmet. **Applied: the implant**
   (Tinkers' respirator stays for toxins).
6. **Two endless-ore systems.** Oritech's deep drill (its recipe needs duratium, so Act 8) and Create: Ore Excavation
   (Hardmode). Keep both, make Oritech's nodes the Ore Excavation veins, or cut one. **Applied: both at Act 8**, with
   nodes free of surface ore; recommend one.
7. **The PEM electrolyzer.** CelesTech ships one (Act 8); the Materials tab planned one in the Oritech fork at Act 7.
   **Applied: CelesTech's is the PEM tier**; the fork need not build one.
8. **Fission: Oritech's uranium reactor or New Age's thorium reactor** (new in wave 2, with create-power).
   create-power recommends New Age's at Act 8 and Oritech's cut or moved later. The Materials tab and the Audit put
   Oritech's reactor at Act 8, and its uranium and particle accelerator hang on it. Options: (a) both, two fuels at Act
   8 (thorium heats boilers, uranium makes FE); (b) New Age only, cut Oritech's reactor and uranium; (c) Oritech's at
   Act 9. **Ruled by Ian (wave 3): Oritech's uranium reactor is the one reactor, Act 8; New Age's is cut (create-power).**
   The reactor rows are final: controller, rods, ports, walls, vents and reflectors at Act 8 (Engineering 55), the
   mechanic row carries the ruling, and radiation stays hook 4.
9. **Oritech's fuel-burning generators against Create's steam** (new in wave 3). Oritech's basic and lava generators
   make FE from solid fuel and lava at Act 7; Create's boiler, steam engine and the CA alternator do the same from Act
   2. Options: keep them (direct FE, no rotation loss, and the basic generator is a part of the bio generator); or cut
   both and rebuild the bio generator on another part. **Applied: kept.**
10. **Two assembling machines** (new in wave 3). CelesTech's fabricator (tiers I-V, multi-step) and Oritech's assembler
    both assemble parts, in Act 8-9 and Act 7. Each makes only its own mod's parts, so both stay; the fork could move
    CelesTech's tier I recipes onto the assembler. **Applied: kept.**
11. **CelesTech's displays at the top of the ladder** (Ian, 2026-11-29; DESIGN-CALLS late-tech 14). CelesTech's
    machine monitors, holograms, camera optics and Neural Visor HUD are the Act 8-9 surface style; CelesTech's machines
    keep them as their only interface, and Oritech's Act 8 machines join them (hook 15). The Holotablet moves from
    hidden to an Act 8 gate (Engineering 55; platinum and a basic circuit in place of the book and redstone), because
    its meteorite log is the only display of what the tracking antenna finds; its guide apps go (hook 16). Jade stays on
    at every act, not tied to the Neural Visor (Ian: "Keep Jade on"). **Applied.**

## Wave 2

- **Requests done**: create-power's electrum mixing cut (was already in); the reactor goes to design call 8; Oritech's
  big solar (FE, Act 8) stays beside New Age's solar heating plate, since one makes FE and the other heats a boiler;
  the cable request is hook 12. Materials: CelesTech ids are tagged; crush steps added; titanium follows the AU table.
  Nature: bee combs centrifuge. Vanilla: crafter swapped out; `oritech:deepdrill/emerald` was already disabled.
- **Declined**: bosses' Witherite in the AE2 controller or Oritech's first generator. Ruling R3: the controller keeps
  the Nether Star and Witherite becomes gear's Withering modifier.
- **R1 oil**: Oritech's crude is the one crude oil (Act 7, finite wells and the rare resource node), and Oritech's
  refinery is the one refinery (create-power's finding): crude to heavy oil to diesel, recipes as shipped. late-tech
  adds no refinery, fuel or fuel recipe. Gasoline is cut on Diesel's side; Oritech makes none.
- **create-power under R1 (done)**: `oritech:fuel_generator_block` is cut for `createdieselgenerators:diesel_engine`
  (the one combustion engine, rotation into the CA alternator), with `crafting/fuelgen` and all `fuelgen/*`; the
  centrifuge biofuel recipe is cut (`centrifuge/fluid/biofuel`; `still_biofuel` and its bucket are cut for Diesel's
  biodiesel). `refinery/biodiesel` is back (Ian, 29 Nov 2026) and reads `#c:biodiesel`: the farm's renewable feed
  into the one refinery, diesel and naphtha only (create-power § Biofuel refining). Solid biofuel stays: it
  feeds the bio generator and biopolymer for biosteel. Core's `machine_xp/oritech.json` drops the fuel generator.
  Oritech's FE generators left at Act 7 are the basic, lava and steam generators.
- **Holes**: `check_holes.py --family late-tech` reports none (the mithril recipes are removed; the hunter, tree feller,
  quarry and silk-touch addons are rewritten).
- **Generator**: `tools/progression/generators/late-tech/gen.py` writes the ledger and this family's data pack files.

## Wave 3 (consolidation)

`consolidate.py` was re-run, and every remaining line is handled below. Totals: **8 merges, 8 item cuts, 2 folds, 1
hook** (acid), with 34 more recipes removed and 6 more rewritten.

- **One steel**: biosteel ingot, block and dust merge into `#c:ingots/steel` (Alloyed). Molten biosteel is cut. The
  bio generator takes steel. Biosteel (iron with biopolymer) did steel's job, and its other uses were cut gear and
  augments.
- **One biomass line (Create: Biomass, create-power)**:
  - `oritech:biomass` merges into `createbiomass:biomass_powder`, and `solid_biofuel` into `createbiomass:bio_pellet`.
  - `biomass_block` is cut for CA's pellet pallet, and `packed_wheat` for the hay block.
  - Oritech's six biomass-making recipes and its solid-biofuel assembler recipe are off.
  - Recipes that took `#c:fuels/bio` take biomass powder: the bio generator, dirt and camo paint.
  - Biopolymer is now made only from bio-pellets. It stays for the weed killer and as a bio-generator fuel.
- **One steam engine**: Oritech's steam engine and steam boiler addon are cut for Create's boiler and steam engine with
  the CA alternator. Steam stays a refinery byproduct for the cooler. Core's `machine_xp` drops the steam engine.
- **One wrench**: Oritech's pipe wrench is cut, since its pipes are gone. CelesTech's wrench merges into
  `create:wrench` (create-core's request); nothing in the index shows a job Create's can't do. Hook 14 covers code
  that might read it.
- **One sulfuric acid**: Oritech's acid leach takes `#c:sulfuric_acid`. Its own acid is a hook (13) until ChemLib's
  fluid id is checked.
- **Folds**: CelesTech's security chip and security core were crafting-table parts used once by another crafting-table
  recipe. The chip bank and security console now take the basic circuit directly. If the fork finds code that reads
  either item, restore it.
- **Second route**: the structure assembler's fabricator recipe is cut. The crafting-table recipe with platinum is the
  bootstrap.
- **Dead loop**: small uranium dust is cut with both its recipes. It only round-tripped with uranium dust once the
  redstone-to-uranium recipes were gone.
- **One ceiling light** (create-power's request): Oritech's industrial light and hanging light are plain decor (steel
  and glowstone, no power), so both merge into Advanced Electricity's ceiling light. Their two recipes are off.
- **Storage's request**: done. `centrifuge/compat/ae2/endericcompound` takes `#c:dusts/ender_pearl`.
- **Kept, because each does a different job**:
  - CelesTech's iridium plate is rolled from its iridium alloy; ChemLib's is the element.
  - CelesTech's foundry core belongs to the stellar foundry (Act 9).
  - (Merged 2026-12-01, #1367: CelesTech's superconductor became Oritech's, the crafting part since #1104.)
  - `rocketnautics:music_disc_space` is unique, and its home is Moon loot (hook 10).
- **Chains kept**:
  - The neural visor is wearable tier I.
  - The unfired crucible is fired in a furnace, which is a verb.
  - (Merged 2026-12-01, #1403 pillars pass: the ion thruster became Create Propulsion's, below.)
  - The silicon wafer: the atomic forge has three slots, and folding it would need seven.
  - The small iron clump is the grinder's byproduct, packed nine to one like nuggets.
- **Requests**:
  - materials:
    - Take `celestech:iridium_plate` out of `#c:plates/iridium`.
    - Tag ChemLib's sulfuric-acid fluid into the fluid tag `c:sulfuric_acid`.
    - Take `oritech:biosteel_ingot` out of `#c:ingots/steel`.
  - create-power: put `createbiomass:biomass_powder` in `#c:fuels/bio` for other mods' recipes.

## Wave 3b (frameworks and materials)

- **Cut**:
  - `oritech:small_tank_block`, replaced by `create:fluid_tank` or Diesel's canister. The refinery module takes a
    Create fluid tank.
  - The nine machine paints, replaced by `mechanic:dye_framework`. Their recipes are off.
- **Refinery**: `refinery/oilbase` and `oilalt` read `#c:crude_oil`, since `#c:oil` also holds Petrolpark's sunflower
  oil.
- **Gases**:
  - CelesTech's hydrogen and oxygen merge into ChemLib's. The PEM electrolyzer makes ChemLib's, and the six star-core
    condensers take ChemLib's hydrogen.
  - Helium, argon and nitrogen are hooks (hook 6), because CelesTech's code makes them.
  - Fluid ids follow ChemLib's blocks (`chemlib:hydrogen`, `chemlib:oxygen`). They are not checked in a jar.
- **Materials' list**:
  - Already done before wave 3b:
    - Oritech's steel ingot, block and dust, its metal dusts, and its biomass.
    - CelesTech's steel, nickel and titanium plates, and its dusts.
  - `oritech:biomass_block` is now a merge into CA's pallet.
  - Oritech's small dusts stay: they are pulverizer and centrifuge byproducts, packed nine to one.
  - **Declined**: `celestech:iridium_plate`. It is rolled from CelesTech's iridium alloy, not the element, so it does
    a different job from ChemLib's plate.
- **Sulfuric acid**: Oritech's acid survives, following materials' merge; hook 13 is closed. This contradicts
  frameworks' table, which names ChemLib's acid, so the coordinator should confirm.
- **check_merges**: nothing from late-tech. create-power's three Diesel rows name `oritech:still_oil` and
  `still_diesel`, which are fluid ids. The item ids are `oritech:still_oil_bucket` and `still_diesel_bucket`.

## Collapse pass (2026-12-01, #1385, #1403)

Rule 1 and rule 2 over the rows the `oritech:*` and `celestech:*` catch-alls had let in. Read from CelesTech's jar
(0.1.10: `mejoras/TipoMejora`, `AlmacenMejoras`, `astro/TipoAstro`, the machines' block entities, `data/celestech/implantes`,
its wiki pages) and the Oritech fork's source. Nothing was booted.

- **Upgrade chips.** A board takes one chip of a type, so a level is a number on the same slot.
  - Speed, efficiency, yield and capacity I-III are `hook` rows naming #1399 (Ian: Oritech's addons are the one upgrade
    system); they stay playable until CelesTech's boards read an Oritech addon, then go with their recipes.
  - Cadence, fleet, hold, rapid repair, recycling, slow burn and stability keep all three levels, at Acts 8, 9 and
    10 (Ian, 2026-12-01, by card: chip levels stay as tiers, each its act's grade). The pass had cut II and III.
  - Throughput I-III, reach and solar tracker fit only cut machines (energy bank, water pump, solar panel): cut.
    Auto-loading fits no board (the mod switches the type off): hidden.
  - The one-level chips each have their verb recorded (cooling, network, telemetry, insulation, weather shield, fast
    crane, auto-aim, auto-scanner, both analysis chips, minor body tracking, targeted prospecting, assisted return).
    Cooling matters only above a 2x work rate, which only a Speed Chip III reaches: it goes with #1399's mapping.
- **Tiers that are verbs, kept.** A containment cell holds stars up to its tier (I-V, three or four kinds each). A big
  machine's casing tier decides which fabricator recipes and stars it takes, and is raised in place from its TIER tab.
  An implant table fabricates only the implant families of its tier or lower (13, 13, 9, 7 and 3 families, the
  last three counting the cut implanted pocket). On the
  small two-block machines a tier is speed and buffer only.
- **Machines.** The resonant pulverizer is cut for Create's crushing wheels: its four live recipes (ilmenite and
  lithium dust) were Create crushing recipes already. The magnetic rolling mill (star-alloy plates), plasma arc
  furnace (titanium under argon) and gas centrifuge (argon, helium, nitrogen, deuterium; code-made) keep, each with
  the recipes only it runs. Oritech's powered furnace keeps as the wired furnace of power-tiers step 3 (#1347).
- **Frame machines.** Oritech's destroyer, placer and fertilizer are cut for Create's drill and harvester, the deployer
  and Create: Biomass's fertilizer; the machine frame and crop filter served only them. The quarry, silk-touch and
  hunter addons stay for the Enderic Laser. The pump keeps: water it pumps is endless (the Act 7 unlock of rule 5,
  with Create's hose pulley set finite), and it drains an oil spring source by source.
- **Machine cores 1-3** keep as the audit left them; each step lets addons chain one layer further (two, three, four).

Found, not fixed here: 31 implant families' level I rows sit at Act 8 (pacing move `implants-tier-1`) while the table
tier they need (II-V, `params._tier`) takes Act 9 materials; and `world.py` does not read CelesTech's `salida` and
`resultado` result keys, so the fabricator's and foundry's products are invisible to `check_holes.py`.

## Pillars pass (2026-12-01, #1403)

Look-alikes in the Move pillar, read from the jars and the Oritech fork's source. Nothing was booted.

- **Ion thruster: merged into Create Propulsion's** (rule 1). `oritech:ion_thruster` is a plain item
  (`ItemContent.ION_THRUSTER = new Item(...)`) with one live recipe left, the accelerator's linear motor
  (`oritech:crafting/particlemotor`, two thrusters): its flight and speed augments and both jetpack recipes were
  already removed. The motor now takes `createpropulsion:ion_thruster`, the ship engine that is "thrust from
  electricity" (`ingredient_swaps/pillars_arms.json` in Exile Core), and the assembler recipe is off
  (`recipe_rules/pillars_arms.json`). The motor stays Act 8 by its duratium and superconductor.
- **Vector Thruster: one name, two engines, both kept.** Cosmonautics' is a steerable liquid rocket engine (redstone
  on its sides tilts the nozzle; rocket thruster plus redstone); Create Propulsion's is the ion thruster that yaws and
  pitches on FE. `rocketnautics:vector_thruster` has its own row with that verb. A rename is the coordinator's.
- **Loose ends (2026-12-01, #1403).** One banana: `oritech:banana` merges into `fishofthieves:banana` (the default
  DESIGN-CALLS left for this family), and jungle leaves shake down that one. Oritech's steel and electrum dust have no
  job (nothing took them but the smelt back), so the grinder and pulverizer recipes that made them from ingots are
  removed. Same name, different thing, left for a rename: CelesTech's and Oritech's "Foundry", Cyberspace's "Wrench".
- **The banana, by Ian's card (2026-12-01, #1403): "Alex's Mobs' banana".** `oritech:banana` now merges into
  `alexsmobs:banana` (Fish of Thieves' does too), superseding the default above. Nothing gives Oritech's any more:
  its one source was the pool it added to `minecraft:blocks/jungle_leaves`, and the pack's table leaves that pool out,
  because Alex's Mobs' own loot modifier already sheds its banana from the same table. No recipe took it by id.
