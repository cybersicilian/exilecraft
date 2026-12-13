# Nuclear Science: chemistry's radiochemistry branch

**Ian, 2026-12-08:** "I want you to add this for nuclear stuff as one extension of the chemistry system." By card the
same day: **the radiochemistry branch**. Nuclear Science's chemistry machines join the Chemistry skill's nuclear end;
its reactors, accelerator, hazmat, radiation and dark matter merge into what the pack has or are cut. Electrodynamics
and Voltaic, which it requires, stay as hidden libraries.

Pinned: Nuclear Science 1.21.1-0.9.4, Electrodynamics 1.21.1-1.1.1, Voltaic 1.21.1-1.2.2 (Modrinth; the aurilisdev
licence allows pack use with credit and a link to the official page: see Credits in `pack/ROSTER.md`).
Ledger rows: `docs/progression/ledger/nuclear.csv` (`nuclearscience`, `electrodynamics`, `voltaic`).
Recipe cuts: `datapacks/exile-progression/data/exile_core/exile/recipe_rules/nuclearscience.json`.

## Who already owns what

The pack's nuclear work is the HBM port ([plans/hbm-port.md](../plans/hbm-port.md)), Oritech's reactor and
accelerator, CelesTech's gas centrifuge and Exile Core's dose, Geiger counter and cure brew. Nuclear Science fills
the gaps between them on the chemist's side and adds nothing that repeats a verb at the same act.

## Kept: each with its verb

| Piece | Verb | Act, skill | Ties into |
|---|---|---|---|
| Chemical Extractor, heavy-water and deuterium cells | extract heavy water from water | 8, Chemistry 55 | A second, Earth-bound road to deuterium beside CelesTech's nebula gas (rule 13); heavy water moderates the pile and the RBMK |
| Radioactive Processor | dissolve radioactive matter in acid | 8, Chemistry 60 | Thorium leached to thorianite (the thorium road, #2782); contaminated soil and wood washed clean |
| Thorianite dust | thorium's refined mineral | 8, Chemistry 60 | Feed for the RBMK's Th-232 breeder rods. Two roads (Ian, 2026-12-13, #2782): monazite sand from the rare monazite ore, leached here; and a byproduct of the uranium leach at the Chemist's lab |
| Iodine solution and tablet | block uptake before exposure | 4, Chemistry 40 | Iodine from kelp, made from ChemLib iodine at the Chemist's lab. The cure brew treats after a dose; the tablet guards before one |
| Decontamination foam | decontaminate a spot by hand | 8, Chemistry 55 | HBM's land contamination (keep row 13), made at the retort |
| Fallout scrubber | decontaminate an area on power | 8, Chemistry 60 | The automated grade of the foam |
| Irradiated grass, soil, petrified wood | (the ground of contaminated land) | laid by contamination | Land contamination turns ground into them past a threshold; the processor washes them back |
| Lead-lined block, glass, door, trapdoor | shield a room (glass: and see through it) | lead at Act 4, used at Act 8 | `exile_core:radiation_shielding` block tag, so `RadiationDose` counts them |

## Merged

Yellowcake into `hbm:yellowcake`, UF6 into HBM's, plutonium-239 into Oritech's, the Geiger counter into Exile Core's.

## Cut

Fission and molten-salt reactors with their salts, rods, turbines and heat exchangers (Oritech's reactor, the RBMK);
fusion (the ICF); the particle injector, electromagnets, antimatter and dark matter, the atomic assembler (Oritech's
accelerator; dark matter is an invented material, and the assembler duplicates items); the RTG (HBM's); hazmat (HBM's
prefab); the uranium isotope items (HBM's grades); fuel reprocessor (PUREX); nuclear boiler and gas centrifuge (the
hearth and CelesTech's centrifuge); actinium, polonium and methanol (no verb, or HBM's outgasser); the teleporter
(Exile Portals), chunkloader, quantum tunnel, logistics cables (AE2), siren and the reactor modules.

## Electrodynamics and Voltaic

Both are libraries. Every Electrodynamics item is hidden and cut by output; its ore generation goes off so the
globe's ore table stays the one source of ore. Nuclear Science recipes that ran on Electrodynamics' machines (chemical
mixer, crystallizer, reactor) are removed and remade at our stations.

## Power: on the FE grid

Ian, 2026-12-09: "bring it into FE". The kept machines run on Voltaic power (joules at a voltage), and as shipped
none of them takes FE: Nuclear Science registers no FE capability, and Voltaic's own FE component
(`ComponentForgeEnergy`) is opt-in and never added. Exile Core's `compat/voltaic/VoltaicFe` gives every block in
`#exile_core:fe_bridged` an FE input face: one FE is one joule, delivered at the machine's own voltage, so FE can
never over-volt it (Voltaic's own conversion). Input only. Which machines take FE is data: the tag holds the
chemical extractor, the radioactive processor and the fallout scrubber. They join the FE grid at Act 8 like any
Oritech machine, so no Voltaic wire, transformer or generator is ever needed.

`pack/config/voltaic-common.toml` turns Voltaic's radiation system and ore radiation off (Exile Core's dose owns
radiation) and the guidebook off.

## Recipes on pack materials

The kept machines' crafting recipes are overridden in `datapacks/exile-progression/data/nuclearscience/recipe/` on
the pack's Act 8 parts: steel, lead plate, Oritech's motor and processing unit, Create's fluid tank (no Electrodynamics
circuits, motors, heat coils or vanadium steel). The empty cell is glass and lead; the lead-lined block is lead plate
and bricks (Electrodynamics' ceramic plate is hidden); the clear-glass cell recipe is removed. The iodine tablet is
potassium iodide made at the Chemist's lab, iodine dust (kelp ash) and potash in the tub over a fire
(`workshop_recipes/lab/radiochemistry.json`); Nuclear Science's iodine solution is cut with the crystalliser.

## Contamination, the tablet and the scrubber (Exile Core)

- **Iodine tablet** (`contamination/IodineGuard`, `#exile_core:iodine_tablets`, `SicknessSources.damping`): eating
  `nuclearscience:iodinetablet` (32 ticks, so `LivingEntityUseItemEvent.Finish` fires) cuts incoming radiation sickness
  gain to 35% for 6,000 ticks (5 minutes), the length of the Radiation Resistance effect the tablet itself shows
  (Voltaic's `ItemIodineTablet`), so the timer on screen is the guard's.
- **Irradiated ground** (`LandContamination.irradiate`): loaded chunks at contamination 10 or more turn surface grass,
  soils and tree logs into Nuclear Science's irradiated grass, soil and petrified wood, a few columns per wash tick.
  Irradiated grass and soil are `#exile_core:contamination/topsoil`, so digging them carries the load off.
- **Decontamination foam** (`exile_core:radiochemistry/decontamination_foam`): a heated Create mixer turns 500 mB
  water, potash, sulfur dust and a slime ball into 1,000 mB of foam.
- **Fallout scrubber** washes its chunk as a sprinkler does (`#exile_core:contamination/washers`), but only while it
  runs: `compat/voltaic/VoltaicActivity` registers a `LandContamination.washerIdle` test that reads the machine's own
  `active` property (power, water or foam, no redstone stop). Its power face is the **bottom** (Nuclear Science's
  input direction), so the FE cable goes under it.

## Open ([#2889](https://github.com/cybersicilian/exilecraft/issues/2889))

Everything above is written; none of the Java has been compiled (no-build rule) and nothing has been booted.

- Compile `:exile-core` and run `ContaminationGameTest` (`iodineTabletCutsRadiationDoseGain`,
  `heavyContaminationIrradiatesGrassSoilAndLogs`).
- Boot check: the three jars load beside the HBM port and Oritech with no registry clash; an FE cable from an Oritech
  generator runs each bridged machine (the scrubber from below); an unpowered scrubber leaves its chunk's
  contamination alone; nothing of Nuclear Science's own radiation survives `radiationSystemEnabled = false`.
- Re-run `tools/progression/build.py --index DIR --write` after the next `index_pack.sh`, so the ledger rows reach
  `ledger_cuts.json` and the recipe-viewer hide tag.
