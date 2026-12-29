# create-power: Crafts & Additions, New Age, Power Grid, Diesel Generators, Better Motors, Stats & Power, Advanced Electricity, Biomass

Audited 29 Nov 2026 against the brief (`docs/progression/BRIEF.md`); Wave 2 (`WAVE2.md`, ruling R1 on oil) applied the
same day. `check_holes.py --family create-power` reports zero. Generator: `tools/progression/generators/create-power/`.
Ledger: `ledger/create-power.csv` (397 rows; every
one of the 895 item and block ids of the eight mods is covered, `build.py --coverage create-power` reports none
missing).

## What was checked

Every item, block, recipe (891 in the eight jars), loot table (all are block self-drops; no chest loot), worldgen
piece (New Age thorium and magnetite, Better Motors reggarfonite, Stats & Power's four berry patches) and installed
config of the eight mods, against the Power row of the redundancy audit, the Units section of `design.md` and the
materials table. TFMG (materials family) and the Oritech fork (late-tech) were read where they overlap.

## The one power line

Five electricity addons became one line. For each job there is one system, and each later tier brings a new verb.

| Act | What arrives | Mod | Verb |
| --- | --- | --- | --- |
| 0-2 | Create rotation only. Rolling mill (rods, wires) at Act 1; ethanol and plant oil by fermenting and pressing, mixed into biodiesel; bio-pellets | CA, Diesel, Biomass | — |
| 3 | First electricity: alternator, electric motor, IE connectors and copper/gold/electrum spools, accumulator, tesla coil, capacitor. Fuses, breakers, lamps, switches, wooden utility poles, electric fence. Liquid-fuel burner, bulk fermenter | CA (magnets and graphite in the motor and alternator), Advanced Electricity, Diesel | Rotation to FE and back, wires that overheat past their rating, overload protection |
| 4 | Steel pylons, MV connectors and steel doors | Advanced Electricity and IE | Carry power between buildings |
| 7 | Diesel engine and modular engine (steel pistons, plastic) on Oritech's refined diesel or Diesel's biodiesel; Oritech's refinery also takes biodiesel (diesel and naphtha, the renewable feed); asphalt from Oritech heavy oil; the energy wires (Act 3) carry it to Oritech's machines | Diesel | A new fuel (refined oil); free power waits for Act 7 |
| 8 | Fission is Oritech's uranium reactor (late-tech; Ian 2026-11-29). New Age's thorium reactor, fuel and ore are cut | Oritech | — |

Units: 1 FE = 100 J (1 FE/t = 2 kW), 1 su = 10 W. Crafts & Additions shipped free power (an alternator took 164 kW of
rotation and gave 720 kW). With `fe_at_max_rpm = 96`, the alternator gives 144 kW from 164 kW (88%) and the motor draws
192 kW for 164 kW of rotation (85%), so at 256 RPM the alternator returns 72 of the motor’s 96 FE/t.
The motor draws at least 8 FE/t while spinning. The first turn costs the same as a running turn. Redstone stops the motor without another charge.
Both rates round down. At 16 RPM that means 8 in and at most 4 out.
The alternator also needs sufficient speed and space in its buffer. The electric pump draws 12 kW at full speed.

Kept per job: **wire** IE's LV and MV coils and connectors (CA's connectors, festive spool and redstone relay cut 2026-11-30, #1044, IE call 4a; CA's spools stay as the coil part in its machines); **alternator and motor** CA; **battery** CA modular accumulator (Act 3); **charger** CA tesla coil; **lamps and fittings** Advanced
Electricity; **solar** Oritech's big solar panel (Act 8, late-tech; New Age left the pack, #1106); **wind** the formed tower mill (docs/windmills.md; Create's windmill bearing kept as its windshaft, turning only in a formed mill) into a CA alternator;
**liquid-fuel heater** Diesel's burner; **combustion engine** Diesel's engine and modular engine; **fission** Oritech's
uranium reactor (late-tech); **solid biofuel** Create: Biomass; **ethanol, plant oil, biodiesel** Diesel; **crude oil, refining,
diesel** Oritech (late-tech, Act 7 finite wells; ruling R1), and the refinery's renewable feed is Diesel's biodiesel; **asphalt** Diesel's (bound with Oritech heavy oil);
**concrete** TFMG (materials). No gasoline: the one refinery makes none.

## What the data pack, configs and Core data change

- **Data pack** (`datapacks/exile-progression/data/<ns>/`): 622 recipes removed, 106 rewritten, 2 added
  (`createdieselgenerators:crafting/sheet_metal_panel`, since compression molding is cut; `createaddition:crafting/straw_to_farmersdelight_straw`). The motor and alternator use
  iron plates, graphite and magnets. The capacitor uses copper and zinc plates, paper and a redstone torch. Other gates include steel (Act 4) in engine pistons, pylons and steel
  doors; plastic (Act 7) in diesel engines; every kept Advanced
  Electricity recipe moved from item ids to `c:` tags. Wave 2: Diesel's burner and diesel engine and Advanced
  Electricity's flare stack take `minecraft:flint` instead of the cut flint and steel; asphalt (crafting and heated
  mixing) takes gravel, `#c:sands` and Oritech heavy oil; Advanced Electricity's road-line blocks use Diesel's asphalt. Biome modifiers set to `neoforge:none`: New Age magnetite, Better
  Motors reggarfonite, Stats & Power's four berry patches. Tag `createbiomass:biomass_sources` adds leaves, flowers,
  grasses, ferns, vines, kelp, seagrass and lily pads (Crafts & Additions' old biomass inputs).
- **Configs**: `pack/config/createaddition-common.toml` (conversion rates above; amulet effect off),
  `pack/config/light_bulb_addon_create_crafts_and__addions-common.toml` (display in W at 2,000 W per FE/t; grid chunk
  loading off; no Power Grid push target), `pack/config/create_stats-common.toml` (route chunk loading and login nag
  off), `pack/config/createdieselgenerators-server.toml` (huge engine off; all oil chunks off, including the
  infinite ones: Oritech's wells are the one crude).
- **Exile Core data**: `skill_xp/create_new_age.json` pays Mining for `create_new_age:thorium_ore` (no longer placed;
  only old worlds hold it). `machine_xp/create_new_age.json` lost its reactor entries in Wave 3. New `machine_xp/` files for createaddition,
  create_new_age, createdieselgenerators and Advanced Electricity; `furniture/light_bulb_addon_create_crafts_and__addions.json`
  (lamps, signs, extinguisher, power meter).

## Cuts (full list with replacements: `cuts.md` and the ledger)

- **Power Grid, Better Motors, Stats & Power: everything.** Power Grid is a second electricity system (and its logic
  parts are Exile Core wiring's job); Better Motors is stat tiers of the CA motor and alternator plus an off-table ore;
  Stats & Power's readouts speak RPM, su and FE with no unit setting, and it brings a third wire, battery and motor
  network, a kitchen (crops, cakes, toasters), vehicle autopilots, chunk loaders and security blocks, each of which
  another system already does.
- **New Age**: energisers, motors and extensions, generator coil, magnets, wires, connectors, circuits, heater, heat
  pump, Stirling engine, lamps, advanced solar plate, thorium-from-stone mixing, and (Ian's fission ruling) the thorium reactor, rods, casing,
  fuel, thorium and its ore (biome modifier set to none); corium hidden.
- **Crafts & Additions**: liquid blaze burner (its straw merges into Farmer's Delight straw, 1:1 recipe), biomass, pellets, bioethanol, seed oil (one line each in
  Biomass and Diesel), gold-to-electrum charging, book-to-enchanted-book charging, Tinkers alloy mixing, amulet.
- **Diesel**: huge engine, turbocharger, distillation tower and distilling (Oritech's refinery is the one refinery),
  pumpjack (Oritech's pump), oil scanner and oil chunks, oil barrel, gasoline, cement and its encased pipes (TFMG
  concrete), chemical sprayer and turret, lighter, hammer, wire cutters, molds, compression molding and casting, all
  fermenting except ethanol (cobblestone to lava was infinite lava). Its crude oil and diesel merge into Oritech's
  (`oritech:still_oil`, `oritech:still_diesel`); un-merged from TFMG's, which materials cut.
- **Advanced Electricity**: low-voltage battery, solar panels, wind turbines, subsea and concealed cables, charging
  station, diving suit, oxygen tanks and air pump, the computer set (PCs, servers, laptops, USB, chips, boards), and
  duplicate parts (relay, resistor, transistor, capacitor, LED, screwdriver, electric valve, power box).
- **Biomass**: liquid biomass and the bio-charged cake.

## Hooks (each can become an issue)

1. **Fuel table: create-power fuels in MJ**
   What: add to `exile/fuels`: bio-pellet 2.5, biomass powder 0.5, biomass pellet block 22.5, wood chip 0.2; per bucket
   ethanol 12, plant oil 10, biodiesel 18, diesel 24 (crude oil is not an engine fuel). Why: Diesel's burner and engines,
   Biomass and furnaces must agree on energy. Where: `exile/fuels` (#35) and Diesel Generators' fuel data (how it reads
   fuel types is unverified; may need a data file or a mixin). Done when an engine's burn time per bucket follows the table.
2. (Removed: New Age radiation; fission and its radiation are Oritech's, late-tech's hook.)
3. (Removed: thorium placement; thorium is cut.)
4. **J and W on every power readout**
   What: show joules and watts everywhere. Why: Advanced Electricity now shows W but stores Wh; CA's goggle tooltips
   still say FE. Where: Core UI kit (#35), CA tooltips. Done when both show J and W.
5. **Mechanical fertilizer restores soil**
   What: CA's fertilizer should restore N and P on a field instead of bone-meal growth. Why: soil rule. Where: Core soil
   (#21). Done when a fertilized field's nutrients rise and crops do not jump stages.
6. **Flare stack adds CO₂**
   What: burning gas off in Advanced Electricity's flare stack adds CO₂ to the region's air. Why: pollution rule. Where:
   Core pollution (#16). Done when a running flare raises the region's CO₂.
7. **Redstone relay until wiring**
   What: the relay switches the FE line by redstone until Core wiring replaces redstone. Why: one logic system. Where:
   Core wiring (#22). Done when wiring drives the relay and redstone no longer does.

## Requests answered (Wave 1)

- **create-core** (steam engines Act 2, before CA at Act 3): agreed; nothing here makes rotation before Act 3 except Create.
- **decor** (D&D's stirling engine at Act 1 on the fuel table): kept; it sits below the CA alternator at Act 3 and makes
  rotation only, so it does not overlap this ladder.
- **food** (CA straw into FD straw; Stats flour, toaster, cake): straw merged with a 1:1 recipe, and `create:rolling/bamboo`
  and `paper` now make a straw that converts; Stats & Power is cut whole.
- **late-tech** (CelesTech transducers cut; Diesel vs Oritech fuel generator): see design call 6 and the late-tech request.
- **materials** (TFMG electricity and engines cut; cement cut for TFMG concrete; asphalt is Diesel's): all done.

## Requests to other families

- **materials**: keep `#c:ingots/bronze`, `#c:plates/bronze`, `#c:plates/steel`, `#c:plates/nickel`, `#c:plates/lead`,
  `#c:ingots/platinum`, `#c:plates/platinum`, `#c:plates/plastic` filled. One electrum item and one zinc sheet. Unify
  ethanol with ChemLib's if it has one.
- **create-core**: `create:crushing/tuff`, `tuff_recycling`, `ochrum`, `ochrum_recycling` are overridden by CA's and
  Better Motors' jars to drop electrum nuggets (and reggarfonite); please rewrite them without those.
- **late-tech**: (1) Ruling R1: Oritech's refinery is the one refinery, its `oritech:still_oil` the one crude and
  `still_diesel` the one diesel; Diesel's fluids merge into them; keep `oritech:still_heavy_oil` (asphalt binder) and
  `#c:fluid/diesel`. (2) Cut `oritech:fuel_generator_block` for Diesel's engine plus a CA alternator (design call 6),
  and Oritech's centrifuge biofuel line (biodiesel is Diesel's). (3) Cut `oritech:mixing/compat/create/electrum`.
  (5) Oritech cables accept CA FE.
- **gear**: CA's amulet, Advanced Electricity's diving suit and oxygen tanks, Power Grid's tools, Diesel's chemical
  sprayer and Stats & Power's helmets are cut. Ideas: an air-supply helmet modifier, and lead lining (for Oritech's reactor).
- **food**: add Crafts & Additions' honey and chocolate cakes to the food table.
- **vehicles**: Stats & Power's autopilots and flight computer are cut; check Diesel's Track Layer's Bag against the
  trains' act; the canister is the one portable fuel can.
- **storage**: Stats & Power's security locker and slot/stack upgrades are cut in favour of stockpiles.

## Design calls

1. **Drop three jars.** Power Grid, Better Motors and Create: Stats & Power have nothing left in play. Options: drop
   them from the roster, or keep them loaded with everything cut. Recommend dropping. Default applied: everything
   cut by data, jars still ship. (Advanced Electricity also can't be fetched by packwiz, #108; if it is dropped, CA
   still works alone, without fuses, pylons and lamps.)
2. **Wires after Act 7.** Options: CA overhead wire and the Oritech fork's cables are two carriers on one FE network
   (wire spans between buildings, cables inside them); or CA connectors stop being craftable once Oritech arrives.
   Recommend the first. Default applied: both stay, one network. Since #407 the cables are the energy wires (Exile Core
   wiring, Act 3, #1230), not Oritech's energy pipe (cut).
3. **One combustion engine.** Options: Diesel Generators' engines (small, then modular) or TFMG's engine line. Recommend
   Diesel's (scales by building it longer, Create-native, burns any fuel by tag). Default applied: Diesel's kept at Act
   7; TFMG's cut by materials.
4. **Fission.** Options: New Age's thorium reactor (heat into Create boilers, stays on the rotation path), Oritech's
   uranium reactor (FE direct), or both as two fuels. **Ruled by Ian (2026-11-29): Oritech's uranium reactor.** New
   Age's reactor, fuel and thorium are cut.
5. **Solar.** Options: New Age's solar heating plate (sunlight heats a boiler) or an FE panel (Advanced Electricity,
   Power Grid, Stats). Recommend the plate: it keeps sunlight lossy through the alternator. Default applied: the plate,
   at Act 7 with free power. **Superseded 2026-11-30 (#1106, Ian):** the factory engine grid (biomass burner Act 6,
   geothermal vents Act 7) and Oritech's big solar panel (Act 8) cover it, so the plate and New Age are cut.

6. **One liquid-fuel generator at Act 7.** Options: Diesel's engine (rotation, works on contraptions, feeds the CA
   alternator) or Oritech's fuel generator (FE direct, burns oil, diesel, heavy oil, naphtha). Recommend Diesel's: it
   keeps fuel on the rotation path, so the alternator's loss applies. Default applied here: Diesel's kept; Oritech's
   generator left to late-tech (request 2).
7. **Oil refining (R1).** Oritech's refinery turns crude into heavy oil and heavy oil into diesel, so it is the one
   refinery; Diesel's distillation stays cut and gasoline is cut (Oritech makes none). Asphalt is Diesel's, bound with
   Oritech heavy oil.

## Unverified

Diesel Generators' fuel data (whether its engines take any `c:fluid/diesel` member, i.e. Oritech's diesel) and the exact
CA efficiency formula are from config comments, not code. Check both in game.

## Wave 3: consolidation

Worked `consolidate/create-power.md` (13 lookalikes, 3 chains, 0 deadends) and looked beyond it with a name scan of
every create-power id against all jars. Totals: **11 merges, 1 cut, 0 folds** (plus the fission cut already applied
by the coordinator, now carried in the generator). Each merge disables the loser's recipe and adds a 1:1 conversion
recipe so old stock becomes the survivor.

Merges and cuts:
- **Zinc sheet**: `createaddition:zinc_sheet` merges into `chemlib:zinc_plate` (ChemLib is the canonical
  `c:plates/zinc`, materials ledger); CA's `pressing/zinc_ingot` removed; Power Grid's sheet re-pointed there too. CA's
  capacitor already reads `#c:plates/zinc`.
- **Catwalks (6)**: Advanced Electricity's andesite, iron and copper catwalks and stairs merge into Create Deco's
  (`createdeco:<metal>_catwalk(_stairs)`): Create Deco is the decor mod with the full metal set. Stats & Power's grating
  and railing now point at Create Deco's iron catwalk.
- **Steel door and hatch**: Advanced Electricity's merge into `alloyed:steel_door` and `alloyed:steel_trapdoor` (the
  one steel decor set; AE's were iron sheets labelled steel).
- **Diamond grit sandpaper**: cut for `create:sand_paper` (more uses is a number, not a verb). Diamond grit itself stays
  as `#c:dusts/diamond`, which Oritech and Tinkers recipes read.

Kept, with reasons:
- **Ethanol** (`createdieselgenerators:ethanol` vs `chemlib:ethanol`): Diesel's fluid stays the fuel; its burner and
  engines read it through `fuel_type/ethanol` and `#c:fluid/ethanol`, and fermenting is the Act 1 verb. Materials merged `chemlib:ethanol_bucket` into it (createmadlab's is cut).
- **Industrial lamp** (`dndecor` vs Advanced Electricity): different job. AE's draws power from the CA network; D&D's
  is a decor light.
- **Biomass pallet** vs `oritech:biomass_block`: they store different items (Create: Biomass pellets vs Oritech
  biomass). Late-tech merged `oritech:biomass` into Create: Biomass and cut its block for CA's pallet.
- **Chains**: biomass powder is a fuel (0.5 MJ) as well as a fertilizer input, and crushing is its verb. A 320 kW breaker
  into the arc-fault breaker and a 2.5 MW fuse into a 2.5 MW breaker: fuses and breakers are working parts of the fuse box
  (overload protection), not steps.
- **Beyond the script**: `key` (AE vs Supplementaries): AE's opens only AE's security doors. `iron_rod` (CA vs Quark):
  Quark's is a decor block. Electrum: CA's full set (ingot to spool) is the survivor; Oritech's already merges to the
  tag. Duplicates of TFMG, Power Grid, Stats and New Age were cut in waves 1 and 2.

Wave 3 requests:
- **late-tech**: merge `oritech:ceiling_light` into Advanced Electricity's
  `ceiling_light` if it is plain decor; `creatingspace:flow_meter` into AE's `flow_meter`. Oritech's big solar panel
  (Act 8, FE) is the one solar generator since New Age left (#1106).
- **decor**: merge `dndecor`'s three catwalks into Create Deco's (AE's already go there).

Design calls: none new. Fission was settled by Ian's ruling.


## Wave 3b: frameworks (one fluid framework: Create, `c:` fluid tags)

- **Diesel's fuel types and `#c:ethanol` / `#c:plantoil`**: not verified, and no data written. The content index lists
  `createdieselgenerators:fuel_type/{ethanol,plantoil,diesel,biodiesel,gasoline}` by path only, no jar is on disk, and
  Modrinth is blocked from this session, so the files can't be read. Overriding them blind with a guessed schema could
  stop the engines burning. The risk is small. Diesel's jar already tags its own fluids into `c:ethanol`,
  `c:plantoil`, `c:diesel` and `c:biodiesel`. The merged fluids are re-pointed at Diesel's ids: ChemLib's ethanol
  bucket is merged, and Garnished's peanut-oil recipes make Diesel's plant oil. So the fluids that are actually made
  burn whether a fuel type names an id or a tag. The one case that depends on it is `oritech:still_diesel` (the one
  diesel, R1), which burns only if `fuel_type/diesel` reads `#c:diesel`. Added to hook 1: open the jar's
  `data/createdieselgenerators/createdieselgenerators/fuel_type/*.json`. If any names an id, override it in this
  data pack with the tag (`#c:ethanol`, `#c:plantoil`, `#c:diesel`, `#c:biodiesel`). Done when an engine runs on
  Oritech diesel.
- **Industrial lamp is electric** (answer to decor): the addon's config has `industrialLampConsumption = 10` FE/t
  (20 kW), and its recipe takes the addon's light bulb and CA copper wire. Kept; not merged into D&D's.

## Biofuel refining: the farm's line into the refinery (Ian, 29 Nov 2026)

Ian: "we probably want biofuel as an option and add a processing line from that". Biodiesel already ran the burner
(Act 3) and the diesel engine (Act 7), but everything the refinery makes came only from finite crude. Now Oritech's
refinery takes Diesel's biodiesel too, so the farm can feed the plastic line once the oil springs run dry.

The line, all on machines the pack already has:

| Step | Machine (act) | In | Out |
| --- | --- | --- | --- |
| Ferment | basin lid (1) or bulk fermenter (3) | sugar, cane, apples, potatoes | ethanol |
| Press | mechanical press (1) | seeds, peanuts | plant oil |
| Mix | mechanical mixer (1) | 100 mB plant oil, 100 mB ethanol | 200 mB biodiesel |
| Refine | Oritech refinery (7) | 1000 mB biodiesel, clay catalyst beads | 500 mB diesel, 200 mB naphtha |
| Resin | Oritech centrifuge (7) | 100 mB naphtha, sand | 2 polymer resin |
| Plastic | furnace or centrifuge (7) | polymer resin | plastic sheet |

- **One refinery, one plastic.** The refinery gains a feed, not a sibling: `oritech:refinery/biodiesel` is back, reading
  `#c:biodiesel` (Diesel's fluid; Oritech's own `still_biofuel` stays cut). Plastic is still made one way, from naphtha;
  Oritech's straight bio-plastic and biodiesel-to-resin shortcuts stay cut.
- **Crude keeps its own verbs.** Biodiesel gives no heavy oil (so no asphalt and no heavy-oil cracking) and no sulfuric
  acid (so no acid leach), and it eats a catalyst bead per batch. Crude is the rich feed; biodiesel is the slow,
  renewable one.
- **Never an energy gain.** A bucket of biodiesel is 18 MJ and its 500 mB of diesel is 12 MJ; in the engine biodiesel
  is 4096 su against diesel's 6144, so a bucket refined gives back three quarters of its shaft work plus the naphtha.
- **Act 7 is the right place.** Infinite sources start at Act 7 (README rule 5), and the refinery is Act 7.
- **The weave:** Diesel Generators and Oritech now hand off both ways (Oritech's diesel and heavy oil into Diesel's
  engines and asphalt; Diesel's biodiesel into Oritech's refinery), so the pair is a declared seam in `weave.json`.
- **Verified from the jars (29 Nov):** Diesel's `fuel_type/*` read tags (`#c:diesel`, `#c:biodiesel`, ...), and
  Oritech's jar puts `oritech:still_diesel` in `#c:diesel`, so the engines burn Oritech's diesel. That settles the
  open check in Wave 3b above.

## Loose ends of the tightening pass (2026-12-01, #1403)

- **One chocolate cake, Bakery's.** `createaddition:chocolate_cake` merges into `bakery:chocolate_cake`; the spout
  still fills a baked cake base with chocolate and gives Bakery's cake (a Create road to the same cake). The honey
  cake has no twin and stays.
- **One hazard concrete, MineTorio's.** Advanced Electricity's block is the same yellow and black striped block
  without the paving floor's verb; it merges and its recipe is removed.
- **Changing voltage.** Use Immersive Engineering coils between buildings and its transformer between tiers.
  The Transformer Housing is decorative. Build a modular accumulator for storage. Core energy wires carry power indoors.

## When power stops

| Device | What happened | What to do |
| --- | --- | --- |
| Fuse Box | A connected circuit requested over 125% of its rating for eight consecutive seconds. An arc fault breaker also reacts to hot wiring. | Reduce the load. Replace a blown fuse or reset the circuit breaker. The rating limits a circuit. The supply may be lower. |
| Core Breaker | Power enters above and exits below. A live line accumulates strain when demand exceeds delivery. Ten seconds of continuous shortage drops the handle. The limit is 20 MW. | Reduce demand or add supply above the breaker. Reset the handle. The Fuse Box perk resets a fault after two seconds of sufficient supply and leaves a manual disconnect open. |
| IE redstone breaker | A control signal has switched the line. | Check the signal before replacing protection. |

Read power in watts. A 320 kW fuse starts counting overload above 400 kW. A fully supplied line can still exceed a fuse rating.
A dead line adds no strain to a Core Breaker. Check the source and the wire connections first.
