# Vehicles family

Mods: Create Aeronautics 1.3.3 (bundles Simulated, Offroad; Sable 2.0.6 is the physics library, no items), Ballast,
Paragliders, Create Jetpack, Steam 'n' Rails (`railways`), Train Parts, Bells & Whistles, Blocks & Bogies
(`create_bb`), Railways Untold, Track Map, Railways Navigator, Pantographs & Wires, Create Big Cannons, Guardian Beam
Defense. Ledger: `ledger/vehicles.csv` (205 rows, every id of the 15 namespaces covered: 1,714 ids).

## What was checked

Every item, block, recipe (about 1,500), loot table, tag, data map, world preset and installed config of the 15 jars
(content index and `pack-run/server/config`), against design.md (Vehicles, Redundancy audit, Audit 2026-11-28,
Units, Finite world, Wiring), materials.md (newer copy: fuels, rubber, steel, bronze, cast iron), skills-and-perks.md,
issue #30, #45, #106 and docs/worldgen.md. Loot: only block drops, CBC boring scrap and the conductor (0-1 andesite
alloy); no structure loot, no gear. Worldgen: Railways Untold's track network, Simulated's two test world presets.

## Act ladder

| Act | Vehicles | Weapons and defense |
| --- | --- | --- |
| 0-2 | Core carts (hook, #30); locometal and smokestack decor (iron); the Paraglider (Act 0, loom, Tailoring 5) and its updrafts | |
| 3 | Physics assembler (bronze) opens built vehicles: wheels, rubber tires, steering, portable engines, springs, winches, propellers and boats, navigation table (Exploration 30), ballast | Artillery: mounts and carriages need bronze; log, wrought iron, cast iron and bronze cannons, solid shot, grapeshot, mortar, smoke, powder charges, basic fuzes; basic guardian beam turret |
| 4 | Borehead and rock cutting wheel (steel): the skid steer and excavator, whose driver earns Mining for what they dig (#2608); hot-air balloons (steel burner); jetpack hover pack; sensors and Create-link receivers (wiring Act 4) | Steel: built-up cannons, screw breeches, autocannons (steel spring wire), HE, AP, shrapnel and fluid shells, nitro, proximity fuzes |
| 5 | Trains: Steam 'n' Rails, Train Parts, Bells & Whistles, bogeys, navigator, catenary masts; gyroscopic autopilot (smart propeller, gimbal); docking | Nethersteel cannons; advanced turret (elder guardian, 10 targets) |
| 7 | Electric trains: pantograph and tensioning device (nickel) on the one FE network | |
| 8 | Levitite airships (End stone) | |

At Act 7 raise a pantograph on an assembled train. Terminate each powered span at a tensioning device.
Put an FE output directly beside the block where the wire connects. Contact with the lower wire costs
25 FE per burn tick once prepaid fuel runs down. Two collectors on a train still pay once. An empty
source, broken wire or unloaded feed leaves normal fuel and speed rules in effect. Handcars stay manual.

## Tubes and train stations

An entrance opens at 16 RPM. It and each accelerator use four stress units per RPM. A second entrance
or an accelerator helps a slow rider reach the speed limit. Wrench an accelerator to brake before a junction.
The limit follows Create’s powered curve speed, normally 20 blocks per second. A fueled scheduled train
can reach 40 on straight track. Without fuel a standard train can still crawl.

At a station, connect an Advanced Display with a Display Link. Wrench the display and choose Departure Board.
Show the service name, destination and departure time. The display lead is 1,200 ticks. Look up transfers
in the Navigator and terrain in the Ledger.

Compare a 64-block commute and a 1,024-block line with one and four riders. Count loaded shafts and
fuel ticks separately. Check actual arrival times, manual and scheduled trains, full and empty tanks,
rapid re-entry, boosted junctions, switching, braking, client interpolation and unloaded chunks.

## First loaded flight

1. Assemble the hull with the Physics Assembler. Load the cargo you plan to carry before trimming the craft.
2. Place Ballast Stones low on the light side. The first layer in a space weighs two units. Further layers
   weigh one each. Move existing ballast before adding more weight.
3. Check steering and propeller direction at low speed. The Aeroworks Gyroscope can help hold the hull level
   once powered by rotation. Recheck the balance after unloading.
4. Test a Solid Fuel Thruster with the hatch shut, a single piece of fuel and a clear flight path.
   Pulse redstone to ignite it. Removing the signal leaves it burning. An open hatch can draw from storage
   behind it and light the next item automatically.

### Moving deck checks

Board a banking hull and compare the horizon and player model in both views. Grab a wall, hang clear of
the deck, climb back on and dismount. Check for a second turn during the transition and a lingering tilt on land.
Repeat on a train to check its separate camera path. For lift, compare a tower, a stationary deck and the same
deck moving underfoot. Hold ascent at eight blocks, then cross the edge over deep water. Check for added thrust
with wings, in a seat and while gliding.

## What the data pack, configs and Core data change

- **Data pack** (`datapacks/exile-progression/data/<ns>/`): 273 recipes removed (242 of them tracks for wood mods not in the pack, 3 wave 3 folds), 30 rewritten or restored, 3 tags. Rewrites put
  each rung on its act material: physics assembler +bronze sheet; tires dried kelp -> `#c:ingots/rubber`; borehead,
  rock cutting wheel and hot-air burner -> steel sheet; jetpack elytra -> propeller, brass -> steel; cannon mounts and wheels iron -> bronze sheet; HE, AP, shrapnel, fluid shells and AP shot iron ->
  steel; CBC steel and nethersteel melt only superheated (Blazing); pantograph and tensioning device -> nickel; the
  engine assembly line no longer drops an iron helmet. Tags: `#createbigcannons:nitro_acidifiers` = saltpeter (was redstone); `#aeronautics:burner_fire` += coke block.
- **Configs**: `pack/config/railways-server.toml` (`realisticTrains = true`: trains burn fuel);
  `pack/config/createbigcannons-server.toml` (shells and smoke don't load chunks);
  `pack/config/create_jetpack-common.toml` (`heightAboveGroundLimit = 8`: hover, not flight);
  `pack/config/railways-untold/config.toml` (no generation, no starting train or station);
  `pack/config/create-track-map.json` (`enable: false`; full file, JSON has no comments).
- **Core data**: `exile/machine_xp/{simulated,aeronautics,offroad,railways,createbigcannons,creategbd,pantographsandwires}.json`
  (Engineering for building engines, assemblers, propeller bearings, mounts, cannon builders, turrets and the like).

## Cuts (full list in the ledger and cuts.md)

Steam vent -> hot-air burner. Mounted potato cannon -> CBC autocannons. Aviator's goggles -> Create goggles (gear).
Create: Ornithopter Glider, whole mod -> the Paraglider (Ian, 2026-11-29: "Paraglider early, cut glider"): its 37
recipes are removed (glider, wing mesh, colouring, elytra, elytra piece, rope). Paraglider's stamina vessels, elixirs
and Horned Statue -> the Ledger's STAMINA picks and Agility.
Netherite jetpack -> jetpack. Benchcart -> the workbench station. Tracks for seven wood mods not in the pack -> pack
woods. Railways Untold's starting train -> trains built at Act 5. CBC: bronze, cast iron, steel ingots, blocks,
nuggets and molten fluids -> the one `#c:` item (merge); its steel, three bronze, cast-iron and cast-iron-nethersteel
recipes -> the materials family's one recipe each; traffic cone, creative ammo container and crafting wand.
Pantographs: copper wire, iron rod, coke, coke block, coke dust (merge) and the book-and-pencil recipe. Beam reactor
helmet -> the turret. Creative physics staff.

## Hooks needed (each becomes an issue)

1. **Core: machine XP for the vehicle mods.** Done (#544): `MachineBuilding` now pays every block any machine_xp
   table names, so simulated, aeronautics, offroad, railways, createbigcannons, creategbd and pantographsandwires pay
   with no compat class; `MachineXpGameTest` checks one machine per loaded namespace.
2. **Vehicles train Exploration and their work skill (#30).** What: Exploration XP per distance driven, flown or
   ridden; work heads train their job skill (borehead Mining, plow Farming) and deplete the ground like hands. Why:
   skills, not a vehicle skill (design). Where: Core, a Sable sub-level and train tick hook. Done when a 1 km drive
   pays Exploration and a borehead pays Mining.
3. **Vehicle fuel from the one fuel table (#35).** What: portable engine, hot-air burner and train liquid fuel read
   `exile/fuels` in MJ; generate `railways_liquid_fuel` data from it; tooltips show engine power in W and fuel per km.
   Why: one fuel table, units in J and W. Where: Core fuels and a generated data file. Done when a train burns 4 MJ
   per coal and the engine tooltip reads in kW.
4. **Cut Simulated's redstone logic blocks when wiring lands.** What: cut the redstone accumulator and inductor. Why:
   wiring replaces redstone. Where: the two `hook` rows in vehicles.csv. Done when Core's logic gates exist and the
   rows are `cut`.
5. **Cut CBC's gas mask when the respirator lands.** What: cut `createbigcannons:gas_mask`. Why: helmets are Tinkers;
   gear is adding a respirator helmet modifier (toxins). Where: vehicles.csv `hook` row. Done when the modifier keeps
   out CBC gas and the mask is cut.
6. **Pollution raids meet turrets and cannons.** What: Core's pollution trigger and Frontier's raiders target
   polluting bases from Act 3; turret damage scales with the raid's act band. Why: base defense is tied to pollution
   (Abiotic ideas). Where: Core pollution, Frontier spawns, `creategbd` config. Done when a polluting base draws a
   raid that a basic turret can hold.
7. **Glider perk rides the wind** (done, #654: `compat/movement/GliderGusts`; encased fans that lift only while
   spinning are still open). What: the Outfitter perk Glider (Tailoring 70) lets the Paraglider ride Weather2
   wind gusts sideways. Why: the perk's old job (the Ornithopter recipe) is gone with the cut. Where: Core perk verbs,
   `skills/tailoring.json`, compat/weather2. Done when a glider with the perk drifts with a gust and one without does
   not.
8. **Vehicle parts in every pack wood and metal** (written, #958; compiled and booted still owed). What: Steam 'n'
   Rails tracks for every pack wood it lacks (55: Exile Wilderness's, Spawn's date palm and the other mods' woods with
   planks and a slab; rubber saws to jungle planks, whose track Steam 'n' Rails has), and Bells & Whistles' pilot, bogie
   steps and grab bars in tin, zinc, lead, silver, gold, iron, bronze, steel and cast iron (its door steps are cut).
   Why: logical completion. Where: Exile Compat `trains/` (PackTracks registers Create track materials, MetalTrainParts
   B&W's own block classes) from `exile_compat/train_parts.json`, which `mods/exile-compat/tools/gen_train_parts.py`
   writes from the family manifest with every model, texture (recolours of the mods' own), recipe, tag and name; the
   manifest's `train_track` (wood) and `train_pilot`, `bogie_steps`, `grab_rails` (metal) members. Done when the family
   test finds no gap (check.py: 0) and TrainPartsGameTest passes in a full-pack run.
9. **Steam 'n' Rails smoke test.** What: start a server with the unofficial 1.21.1 port (0.2.1; hexcasting and
   voicechat optional deps), run a train, check CBC casts take Tinkers' molten metal and compare normal fuel
   with catenary at switches, wire gaps, sloped crossings and dimension boundaries. Meter the FE source. Why: an unofficial port is the biggest crash risk. Where: the Mac dev instance.
   Done when all three pass or the failures have issues.

**Where the hooks stand (2026-12-09, #128):** 1 done (#544). 2 done (#956; Exploration from finds, not distance; the
borehead's Mining #2608). 3 done (#2502, #2607: FuelTable, EngineBurnRateMixin, the goggle readout in W and MJ per km).
4 moves to the signal-wiring hook, #2498 (Core's wires carry energy only so far). 5 waits on the respirator modifier,
#935. 6 done: pollution draws raids (Legends' ThreatPressure, #1115) and the turrets are kept rows. 7 done (#654).
8 is #958 (the jetpack's armour half landed; the parts are written, awaiting a build and TrainPartsGameTest). 9 is a play check for Ian. The paraglider's updrafts and shared stamina
wheel are built (`compat/movement`), and carts count as nearby storage (#2246); the seed drill's soil and a loaded
cart's calories are #912.

## Requests to other families

- **materials**: unify the CBC and Pantographs duplicates above; adopt `pantographsandwires:graphite_ingot` as
  carbon's graphite and nethersteel as an Act 5 Nether alloy (or name its replacement); confirm `#c:ingots/rubber` is
  the vulcanized rubber tag (tires use it); put Tinkers' molten cast iron in `#c:molten_cast_iron` (fluid) so the
  smeltery feeds cast-iron cannon casts; bronze and steel sheets and nickel ingots in every form.
- **vanilla**: drop `simulated:airship_ready` and `simulated:end_sea` from `#minecraft:world_preset/normal` (test
  presets); keep `minecraft:blast_furnace` craftable or tell us (portable engine recipe).
- **gear**: the jetpack is worn in the chest slot and gives no armor (`#exile_core:no_armor`, #958); the
  plunger launcher is treated as a tool, not a weapon; Tinkers wings at Act 8 are assumed by the paraglider and jetpack
  verbs; a respirator modifier for the gas mask.
- **create-core**: Create's trains (track, station, bogeys, controls, railway casing) at Act 5, the design's train
  rung, so Steam 'n' Rails lines up.
- **bosses**: guardians (monuments) in the Act 3 band and elder guardians as an Act 5 Overworld boss, as the turret
  capacitors assume.

## Design calls

1. **Jetpack and glider against Tinkers wings.** Options: keep both with their own verbs; cut both (wings only);
   keep only the glider. Applied: keep both, and the glider is now Paragliders (Ian, 2026-11-29: "Paraglider early,
   cut glider"). The paraglider glides from Act 0 and climbs only on updrafts (heat, fans, vents), spending the one
   stamina wheel it shares with ParCool; the jetpack is a builder's hover pack capped at 8 blocks above ground (Act 4, steel);
   wings are true flight. The netherite jetpack is cut.

   The chest pack needs a solid upper face underfoot. It follows a moving deck and loses lift beyond its edge.
   A nearby wall gives no lift. It gives way to wings and fuelled packs worn on the back, even when their fuel runs
   out. It cannot accelerate an elytra. Underwater swimming still uses the tank.

   Check both sides with a charged tank. Hold jump beside a tall wall, cross from scaffolding onto a moving deck,
   then step over its edge above deep air. Height is measured from the surface directly below the player. Repeat
   during a bank, with the engine off, riding a seat, with each back pack, and while gliding with an elytra.
   Confirm a single source of movement and fuel use, and no fall reset when the chest pack is inactive.
2. **Balloons before airships.** Options: hot-air balloons at Act 4 and levitite airships at Act 8; or all lift at
   Act 8 as the design's vehicle table says (and cut envelopes and the burner, since two lift systems at one act is
   one job done twice). Recommend and applied: balloons at Act 4 (fuelled, slow, polluting), levitite at Act 8
   (fuel-free, holds altitude); the steam vent is cut.
3. **Railways Untold.** It lays track from spawn (the Foundry's Wake Hall, inside the 512-block exclusion) across the
   act rings, clears 3 by 6 blocks along it and gives a free train at Act 0. Options: drop the mod; re-enable it as
   the old order's derelict lines (no train, starting outside the exclusion, stations at Commons villages, so the
   coach stops' rail links run on it, after a Lens tour); keep it off. Recommend: the derelict-lines version once
   world generation agrees. Applied: generation off.
4. **Track Map** serves a web map of the rail network on port 3876, outside the game, where maps are the Ledger's
   job. Options: drop the mod; keep it as a server-side dispatcher page. Recommend: drop. Applied: disabled.
5. **Artillery from Act 3, not Act 1.** Cast iron is an Act 1 metal, but every cannon now needs a bronze mount or
   carriage, so artillery opens with base defense and pollution raids at Act 3. Option: Act 1 log and cast-iron
   cannons for early defense. Applied: Act 3.

## Wave 2

- **Holes: zero** (`check_holes.py --family vehicles`). Disabled the 242 track recipes for wood mods not in the pack (they
  made and used the cut tracks). The jetpack needed `create:copper_backtank`, which create-core cut: it now takes a
  Create fluid tank (the jetpack holds its own air) as a plain mechanical crafting recipe. With `--all`, two lines
  remain and are fine: `#c:water` and `#c:honey` are fluid tags (NeoForge and Create fill them). The empty legacy
  `#c:glass` in the metro window became `#c:glass_blocks`.
- **TFMG's jar disables CBC recipes** (materials' question): the basin forge compacting (molten metal to ingots), the
  steel melts and CBC's only nethersteel recipe. Forge compacting stays off (Tinkers casting tables make ingots, and
  cannon casts take the fluid). Our data pack wins for the steel and nethersteel melts (superheated) and restores
  `mixing/alloy_nethersteel_steel`, or nethersteel cannons would be uncraftable.
- **R2**: Steam 'n' Rails stays at Act 5. create-core's note that trains open at Act 4 is replaced by R2 (Act 5).
  Things and Misc's blaze balloon and portable whistle are create-core's rows at Act 4, beside our hot-air balloons
  at Act 4: the blaze balloon is a second envelope heater only if it lifts Aeronautics envelopes (create-core to check;
  if so, one of the two goes).
- **create-power**: Stats & Power's autopilots and flight computer are cut, which fits (Aeronautics' gyroscopic
  autopilot is the one). Diesel's Track Layer's Bag is create-power's item: it should sit at Act 5 with trains. The
  canister is the one portable fuel can; our portable fuel interface is a train's refuelling port, not a can.
- **late-tech**: Cosmonautics rides on Aeronautics and Sable, which stay in through Act 9; the vehicle table's
  "9 | CelesTech rockets" row becomes Cosmonautics rockets.
- **materials** answered our requests: graphite, nethersteel and `#c:ingots/rubber` as we used them; `#c:molten_cast_iron`
  now holds Tinkers' cast iron.
- **R1** (oil) doesn't touch us: no vehicle mod makes fuel; engines burn what the fuel table lists.
- **Generator**: `tools/progression/generators/vehicles/gen_dp.py` (with `ci.py`) writes every data pack file. The
  ledger generator was overwritten in the shared scratch folder, so `ledger/vehicles.csv` is now maintained by hand.

## Wave 3

Consolidation against `consolidate/vehicles.md` (re-run after the changes: 3 lookalikes, 3 deadends, 6 chains left, every one handled below). Totals: 0 merges inside vehicles, 3 cuts by fold, 3 recipes rewritten, 2 merges requested from other families.

**Folds (one-recipe steps with no verb of their own; recipes disabled, ledger `cut` rows with `replaced_by`):**

- `createbigcannons:empty_powder_charge` into `createbigcannons:powder_charge`: the charge is now shapeless packed gunpowder, two string and a wool. The empty bag was a crafting-grid step with no machine.
- `createbigcannons:hardened_nitro` into `createbigcannons:milling/nitropowder`: the furnace step added nothing; the millstone grinds congealed nitro straight to nitropowder (same yield, 2).
- `createbigcannons:pair_of_cannon_wheels` into `createbigcannons:cannon_carriage`: the bottom row is now bronze sheet, log, bronze sheet. My wave 1 bronze override of the wheels is replaced by this, so the carriage stays an Act 3 bronze item.

**Lookalikes:**

- Music discs: kept. Each disc is a different song, so a different job.
- Throttle lever: request to decor (below). Vehicles keeps `simulated:throttle_lever`.
- Track buffer: request to create-core (below). Vehicles keeps `railways:buffer`.

**Deadends (all kept, each has a use outside recipes):**

- `createbigcannons:quickfiring_mechanism`: kept. It is applied in the world to a sliding breech to make a quick-firing breech.
- `createbigcannons:ram_rod`: kept. It is the hand tool that loads and clears a cannon.
- `pantographsandwires:wire_coil`: kept. It is the tool that strings catenary wire between poles.

**Chains kept:**

- `aeronautics:end_stone_powder`: kept, because crushing is a machine step.
- `createbigcannons:packed_gunpowder`: kept, because compacting is a machine step and it is also the cannon's loose charge block.
- `createbigcannons:spring_wire`: kept. It is cut on a saw and then feeds a sequenced assembly.
- `simulated:engine_assembly`: kept. It is the sequenced assembly's own product.
- `pantographsandwires:empty_wire_coil`: kept. It is the coil's empty state; it is filled with wire to make the wire coil.
- `simulated:rope_coupling`: kept. It is a placed block that couples ropes between assemblies, and the plunger launcher also takes it.

**Beyond the script, kept as different jobs:**

- Honey glue (Aeronautics, marks a physics assembly) vs Create super glue (contraptions): different machines read them.
- Symmetric sails: these are shape variants of Create's sails, not a second windmill.
- CBC basin melting: this is the same metal-to-fluid job as the Tinkers smeltery, but it feeds cannon casts. I checked that no route reaches steel or nethersteel earlier this way: steel and nethersteel melting needs superheat (wave 1).
- Conductor whistle vs create-core's portable whistle: these do different jobs. The conductor whistle calls a train's conductor, while the portable whistle only plays a sound.
- One mounted gun, one envelope heater, one rope, one coke, one wire and one rod were already settled in wave 1.

**Requests (Wave 3):**

- create-core: merge `create_things_and_misc:train_stop` into `railways:buffer`. They do the same job (a track-end stop). Steam 'n' Rails has the fuller family: narrow, wide and mono buffers, and headstocks. Disable train_stop's recipe and add a `merge` row with `replaced_by` `railways:buffer`.
- decor: merge `bits_n_bobs:throttle_lever` into `simulated:throttle_lever`, if the Bits 'n' Bobs lever only sets a redstone or kinetic level. Simulated's lever is the one that drives vehicle engines, and vehicles owns vehicle controls. If the Bits 'n' Bobs lever does something Simulated's cannot, keep both with a note.

## Wave 3b

Colour framework (frameworks.md, "Requests to families", vehicles 1). `gen_dp.py` writes 304 `garnished:<colour>_dye_blowing` recipes and 18 `create:splashing` recipes, plus 18 item tags:
- `<ns>:dyed/<set>`, the coloured members of each set, used as the splashing input so that a base never washes into itself;
- `simulated:dyeable_handles`.

Every recipe sits under `data/<ns>/recipe/dye_blowing/<colour>/<set>.json` or `splashing/<set>.json`. One ledger row covers them: `mechanic:vehicles:fan_dyeing`.

The 18 sets are:
- Steam 'n' Rails' 14 locometal shapes and boilers. The input is the mod's own `railways:palettes/dye_groups/*` tag, and splashing returns the undyed locometal. Stonecut cycling within a colour needs nothing.
- Conductor caps. They wash to white, because no undyed cap is craftable.
- Aeronautics envelopes. These get dye blowing only, because Aeronautics already ships `envelope_washing`.
- Simulated handles, which wash to the iron handle.
- Nameplates, which wash to white.

These sets are left out:
- Simulated portable engines keep their grid recipe, as frameworks asked.
- Symmetric sails have one item, and their colour follows Create's sails, which are create-core's request.
- Pantograph insulators come in two colours only, so they are not a colour set.

## AstikorCarts Redux, 2026-11-29 (weave pass, #335)

All 67 ids now have rows (11 in `ledger/vehicles.csv`). The earlier fork (12c4c3dd, b1c28933, dd8c77a0) installed the
mod, rewrote 44 recipes, added the plow's Farming XP mixin and put the supply cart in nearby storage; its boot test and
GameTest never ran. This pass finishes the recipes and the ladder:

| Act | Cart | Gate |
| --- | --- | --- |
| 0 | Hand cart (the design's Act 0 hand cart), wooden wheel | planks, chest, cordage; no metal |
| 1 | Supply cart (the ox cart), animal cart, plow, seed drill | an iron axle, share or feed (iron is hardware) |
| 4 | Crimson and warped versions of each | Nether wood |

- **Copper left every cart** (copper's role is carrying power); iron gates the Act 1 draft-animal tier, which the
  earlier copper recipes didn't (copper is Act 0). Sticks are `#c:rods/wooden`; the seed drill's hopper became iron
  (the hopper waits for Create's chute).
- **One job, one way with Create**: the plow and seed drill are the driven rung (a draft animal, the driver trains
  Farming, the plow wears down the Tinkers hoes in its slots); Create's mechanical plough and harvester (Act 1) are
  the unattended rung and train nothing; Create has no sower. **The reaper is cut** (11 recipes off): its swath
  harvest breaks crops and skips RightClickHarvest's replant, XP and soil rules (#101), and Create's harvester and
  RightClickHarvest already harvest.
- The animal cart hauls livestock, which nothing else does (husbandry).
- Draft animals: `pull_animals` left at the default (every saddleable animal not steered by an item).
- Every Compat has no Astikor module, so carts exist in the 11 vanilla woods only (hook 3 below).

### #335 checklist

- [x] `packwiz` add, ROSTER.md row (12c4c3dd).
- [x] Recipes at Act 1 (this pass; the hand cart is Act 0 by the design table; iron, not copper, is the gate).
- [x] Supply cart's inventory as nearby storage (b1c28933, `PackAnimals.mobileStorage`).
- [x] Plowing trains Farming (12c4c3dd, `UsePlowCriterionMixin`, hoe only).
- [ ] Boot test (deferred to #632) and the supply-cart GameTest (#624).
- [x] The design document's Vehicles table names the mod (04c8b199).

### Hooks and checks

1. **Hand carts as nearby storage, carts hold blocks (#626).** What: add `astikorcartsredux:hand_cart` to
   `PackAnimals.mobileStorage`, and let cart inventories take placeable blocks like pack animals (decisions.md,
   2026-11-29). Why: the hand cart is the design's Act 0 block hauler. Where: Core `storage/PackAnimals.java` and the
   items-only container rule. Done when a hand cart beside a stockpile feeds a craft and holds stone.
2. **Seed drill trains Farming and follows the soil (#626).** What: each seed sown pays the driver Farming (as planting by
   hand) and reads soil fertility like hand sowing (#101). Where: a mixin on `SeedDrillEntity` (its
   `SeedDrillPlaceCriterion` trigger, as the plow's). Done when a sown row pays Farming once per seed.
3. **Carts in the pack's woods** (redwood, rubber, date palm, mango and the rest): needs code (entity types per wood)
   or acceptance of vanilla woods only. Design call below.
4. **Hand cart costs calories to pull (#626)** (design, Act 0 row). Where: Core body, on the player's pulled cart. Done when
   a loaded hand cart drains calories faster than walking.
5. **Check (#624, boot #632):** boot test with the mod, `./gradlew :exile-core:runGameTestServer -PwithAstikor` for the supply-cart
   test, and that the overridden recipes load (no recipe errors in the log).

### Design calls

1. **The reaper.** Options: cut (Create's harvester and RightClickHarvest do it); keep with a hook so its harvest
   replants, pays Farming and depletes soil. Applied: cut.
2. **Carts in pack woods.** Options: write the entity types for the pack's woods (Exile code); vanilla woods only.
   Applied: vanilla woods only until asked.

## Wheelbarrows and town yards (2026-12-02)

Ian: "add basic vehicles like carts and wheelbarrows please, especially in towns". Carts were in (AstikorCarts, above);
what was missing was the smallest one and any vehicle in a town.

- **The wheelbarrow** (`exile_core:wheelbarrow`, Act 0, Construction 1 at the carpentry bench: planks, sticks, one
  Astikor wheel; eleven woods on one item, the wood a data component). Built on Astikor's drawn-vehicle physics
  (`compat/astikor`, loaded only with the mod), turned round: it stands ahead of whoever pushes it, faces their way,
  and is solid only when parked. Hitch and let go with Astikor's cart key. **Its verb is the tip**: nine slots that take
  blocks (chests refuse them), and sneak-use with its nose at a stockpile shelves the whole load onto the piles and
  into their chests (`StockpileService.putNear`), the rest into any container at the nose. The hand cart pulls more
  behind you; the barrow is the one that unloads itself. Its sprite is drafted per `docs/sprite-style.md`
  (`tools/textures/item_drafts/vehicles_01_*`), its model and per-wood texture painted from the planks and logs like
  Astikor's carts.
- **Nearby storage is a tag** now, `#exile_core:mobile_storage` (supply cart, hand cart, wheelbarrow), which
  `PackAnimals` reads: hook 1's hand-cart half is done (#912).
- **Town yards** (Commons `world/TownVehicles`): each town parks its tier's vehicles once, on open ground on one side
  of its centre, in the wood of the trees that grow there: a hamlet 1 barrow and 1 hand cart, a village 2, 1 and a
  supply cart, a town 3, 2, 1 and an animal cart, a city 4, 2, 2, 1. Parked only in loaded ground no player is within
  24 blocks of, so none appears in view; never refilled (a cart taken is gone until the town grows a tier).
- **Townsfolk wheel barrows to work.** Workplaces' `"vehicle"` names the trade's vehicle (farmer, gardener, mason,
  miner, builder and woodcutter: the wheelbarrow). At the work hour they fetch the nearest free yard barrow, push it to
  work and wheel it home after, and a yard barrow left out near them is wheeled home too. They only take yard
  vehicles, never a player's. Townsfolk lose Astikor's goals that freeze a mob while it pulls and make it shy from
  carts (`Vehicles.accustom`). Core's `vehicle/Vehicles` is the mod-neutral API both use.
- **Not done** (issues): not yet seen in a client (#1858), townsfolk drawing hand carts and supply carts (#1859), taking
  a yard cart counting as theft (#1860), the calorie cost of a loaded cart (#912), Meadow's static wheelbarrow block
  beside the real one (#1861).

## Paragliders (2026-11-29)

Ian: "Paraglider early, cut glider". Paragliders replaces the Ornithopter Glider as the one glider.
- **Glider**: Act 0 at the loom (Tailoring 5) from wool, wooden rods, string and leather. Durability 0. The Leaf Glider
  (was Deku Leaf) is its cosmetic twin, swapped with any leaves.
- **One stamina wheel**: Exile Core's meter. Paraglider and ParCool (`stamina_type = "exile_core:stamina"`) spend from
  it, scaled 0.1, so Agility's discount and the Ledger's STAMINA picks cover gliding and parkour. Gliding costs about
  6 a second: a full 100-point bar glides about 16 s. Paraglider's wheel and ParCool's HUD are hidden.
- **Updrafts**: one wind-source file per source family in `datapacks/exile-progression/data/paraglider/paraglider/wind_sources/`
  (stoves, fire pits, other mods' fires, magma, lava, encased fans facing up, blaze heat, smeltery heaters, kilns and the
  bloomery, machines, chimneys, vents and geysers). Lava lifts only 4 blocks, so lava seas are not flyable.
- **Spirit Orbs**: one loot-modifier file per structure family in `data/paraglider/loot_modifiers/exile/` (YUNG's,
  Dungeons and Taverns, the Sunken Foundry vault, Mowzie's chests) and four per act boss and Twilight boss. Four buy a
  Heart Container at a Wayside Statue (renamed Goddess Statue). Stamina Vessels, elixirs and the Horned Statue are cut.
- **Where the statues stand** (#653): villages and Tarrey Town (Paragliders' own), the niche of a tended wayside shrine
  (a third of them; Exile Wilderness `SettlerWayside`), and every new town: placing an Exile Commons charter sets the
  town's statue down beside it to raise in the square.

## Pillars pass (2026-12-01, #1403)

Look-alikes and dead ends in the Move pillar, read from the jars. Nothing was booted.

- **Ion thruster:** Oritech's part of the same name merged into Create Propulsion's (late-tech's row and notes); the
  accelerator's linear motor takes two ship thrusters.
- **Vector Thruster: one name, two engines, both kept.** Create Propulsion's is the ion thruster that yaws and
  pitches on FE; Cosmonautics' is a steerable liquid rocket engine. Create Propulsion's Liquid Vector Thruster is
  the third, on piped fuel.
- **Dead ends that are tools, each with its verb now:** the quick-firing mechanism (used on a sliding breech) and
  the wire coil (strings overhead wire between two connection points). The ram rod and vector core had theirs.
- **Same name, different thing:** the wheel (Astikor's cart wheel goes into every cart; Superb Warfare's goes into
  its track).

## Carts work like Eco's: use the thing, weighed holds, loads you can see (2026-12-04)

Ian, of a supply cart: "how do I use the carts? vehicles like this really should work like eco", then "Let's also
keep storage balanced like in eco and limited; and have it be visual". Astikor hid everything behind its cart key
(R) and gave the carts chests of 27 and 54 slots with no weight.

- **Use the vehicle itself** (Core `compat/astikor/CartControls`, a `PlayerInteractEvent.EntityInteract` listener,
  so it covers every drawn vehicle): use a parked one to take hold (riding a horse, the horse is hitched); use the one
  you or your horse draw to let go; use a cart something else draws to take its seat (supply and animal carts).
  Sneak-use a goods cart to open its hold; a wheelbarrow you push with its nose at a stockpile or container tips
  instead (and opens when nothing would go). Sneak-use the plow you draw to raise or lower the share; the seed drill's
  and plow's trays and the animal cart's unloading keep Astikor's sneak-use, as does a banner on a supply cart. R and
  Z (slow) still work.
- **Holds are slots and weight** (Core `vehicle/Loads`, `vehicle/HoldMenu`, `VehicleKind.slots/capacity`). The unit
  is a stone block: metal and gem blocks 2, stone and earth 1, wood ½, wool, leaves and plants ⅒; any other item 1/16,
  ingots and raw ore ¼. The guess comes from the block's sound; `#exile_core:load/heavy|light|featherweight` override
  it, and tags reach the client, so the screen predicts what the server takes.

  | Vehicle | Slots | Weight (stone) |
  | --- | --- | --- |
  | Wheelbarrow | 9 | 48 |
  | Hand cart | 18 (was 27) | 96 |
  | Supply cart | 27 (was 54) | 256 |

  Loose items fill the slots first, blocks the weight. Every slot takes only what fits (clicks, drags, shift-clicks);
  hoppers and nearby storage put in only what fits too (`canPlaceItem`). The hold screen has a gauge by the title,
  green, amber, red, the figure on hover. Slots past the count stay shut; an older cart's goods there are set down
  beside it when its hold is opened.
- **A load drags**: whoever draws a cart loses up to 30% of their speed at a full load; a person between the shafts
  of a cart built for an animal (supply cart) loses up to 60%.
- **The load is visible** (`compat/astikor/client/LoadPile`): the bed is a grid of cells (supply cart 36, hand cart
  18, barrow 8), filled layer by layer from the middle out as the share of the weight carried, so a full cart heaps
  over its boards. The goods are the four things it holds most of, each given cells in proportion; blocks sit as small
  blocks, other things lie flat. The share is synced on the cart (mixin on `AbstractCargoCart`). Astikor's flowers,
  paintings and wheel displays stay.
- **A how-to card** stands by a drawn vehicle the first time the crosshair rests on one (new hint trigger
  `look_entity`, `processes.json` `drawn_vehicle`).
- Not yet seen in a client: [#2246](https://github.com/cybersicilian/exilecraft/issues/2246).

## Gate signal fires (2026-12-09, #1489)

Verb: *light a beacon fire* (design-calls-vanilla-systems.md, item 13). When a town's road gets its signpost, a
signal campfire is set on a hay bale beside it, away from the road, lit and fed. Its tall smoke marks the town's end
of the road from far off, so a traveller steers by it before the signpost is in view. The town keeps the fire: on each
road pass (Exile Commons `RoadWorks`, once a minute while that end is loaded) a gate fire that burnt down, or that rain
put out, is fed and lit again once the rain stops (`GateFires`). Players can put it out or take it away, and a gate
fire, once gone, is not set again. Any player's own campfire on hay smokes the same way, for their own waypoints.
Roads whose signposts went up before this keep no gate fire. Ledger: `mechanic:via_romana:signal_fire`.
