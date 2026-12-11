# Design calls: GTNH-style recipes (2026-12-10)

Ian, 2026-12-10: "I want you to emulate a bit of GTNH in terms of recipes." This follows the crafting audit
(https://claude.ai/artifact/PM2fCwpuaaFtqFRy6Bv64X), which found that the pack makes plates, rods, wire and screws at every
rung of the processing ladders but that almost nothing asked for them (34% of tech grid recipes used a part; 4 asked for
screws). The work landed unbuilt and unbooted.

## What landed

1. **Parts batch** (`tools/progression/gtnh.py` + `gtnh.json`, table in `gtnh.md`). 105 machine recipes, Acts 1 to 9, ask
   for parts instead of raw ingots: plates for housings, rods for shafts and cores, wire for current, `#c:screws` where a
   thing is fastened. A jar's recipe gets an override at its own id in `datapacks/exile-progression`; ours is rewritten in
   place. Rerun the script after a mod update; it fails loudly when a recipe id has gone.
2. **Tier parts on hulls.** The machine cores carry their age's tier part: Brass hull a precision mechanism, Bronze hull
   an electron tube, Cobalt hull a capacitor, each with plates and screws.
3. **Tier parts by line.** Create sequenced assembly makes the electron tube (iron plate, glass pane, copper wire, pressed)
   and the capacitor (zinc plate, paper, 50 mB sulphuric acid, copper plate, pressed), two a pass where the grid gives one.
   Their half-built items are `exile_core:incomplete_electron_tube` and `incomplete_capacitor` (`crafting/AssemblyKits.java`).
4. **Industrial chemistry** (`workshop_recipes/lab/industrial_chemistry.json`, 16 recipes). Each byproduct feeds the next
   chain: galena roasted to litharge (SO₂ caught in a retort, or lost as smoke), litharge to lead plus silver; blende
   roasted and retorted with coke to zinc; SO₂ + saltpetre + water in the lead chamber to sulphuric acid; that acid on salt
   to HCl (or Cl₂ burnt in H₂); HCl takes nickel out of its ore as a chloride the cell splits back to nickel and chlorine;
   lye on clay to alumina; cobaltite to cobalt and arsenic; Haber and Ostwald at Act 8 for ammonia and nitric acid.
5. **Alloys by process.** Crucible steel as a heated Create mix (2 iron, charcoal, sand flux, slow) beside the alloyer's
   superheated road. The fireside crucible melts bronze and lead; bronze casts the copper moulds' three heads and ingots,
   lead casts ingots.
6. **New plate and screw makers.** Tin and cobalt plates on the press (`chemlib:cobalt_plate` unhidden); screws cut from an
   iron rod on a Create saw (4 a rod), beside the vise and the grid.

## Better pieces, better output; Tinkers in the machines (2026-12-11)

Ian: "overlap with tinkers, ... be coherent and cohesive, and also act as a pseudo technological improvement (i.e.,
using more complex pieces improves output, like in GregTech)."

- **Upgrades need the age's tier part.** The speed, yield, processing, capacity and efficiency upgrades (the pack's
  overclocking) are plate plus screws (Brass), an electron tube (Bronze) or a capacitor (Cobalt) around the upgrade
  before them. Machine grades already gate which upgrades light, so better pieces mean a faster, richer machine.
- **Better lines, more per pass.** Electron tube: grid 1, Act 2 line 2, Act 4 line (steel plate, rose quartz, electrum
  wire) 4. Capacitor: grid 1, Act 3 line 2, Act 7 line (electrum, plastic) 4. Precision mechanism: Create's five-loop
  gold line about 0.8, the Act 3 screwed brass line 2.
- **More steps, more metal.** A raw ore smelts or crushes to 1 ingot; the lab's captured roast and reduction give 1.5,
  with silver, sulphur dioxide, chlorine or arsenic on top. The open roast loses the fumes and the extra half.
- **Tinkers in the machines.** The Create drill's bit is a Tinkers pick head and the saw's blade a Tinkers blade, the
  same parts the player knaps, casts and forges for tools. The smeltery's casting table is a machine road for plates,
  gears, wire and rods; bronze and lead cast in the clay moulds; the forge's press line (PressedParts) already presses
  hot blanks into Tinkers parts on a Create press.
- The third Curve law, `yields_rise`, holds every ladder to this (docs/progression/curve-laws.md).

## Calls made (Ian can overturn any)

- **Parts are required from Act 1, not a second road.** The audit proposed parts as a second road at Acts 1-2 and required
  from Act 3. GTNH requires them from the start, and every part has a hand road from Act 0-1 (vise, crank drawing bench),
  so the rewrites replace the ingot outright. To soften an act, delete its rows from `gtnh.json` and rerun.
- **Gold heat pipes become copper** (`oritech:reactorheatpipe`): heat transfer is copper's role in material-roles.md.
- **The factory controller's brass becomes a precision mechanism**: its clockwork.
- **Lines reward, grids stay.** Every tier part keeps its grid recipe; the line doubles output. Many roads.
- **The lab chains add roads, they do not remove the ore's others** (the crusher, the Create washer, Tinkers melting).

## Follow-on chemistry (#3234, 2026-12-11)

- **Cracking**: 250 mB light naphtha (`#c:naphtha`, Oritech's refinery) and 250 mB water, superheated in a basin, give
  250 mB ethylene (`chemlib:ethylene_fluid`); 500 mB ethylene (`#c:ethylene`) pressed hot sets into a plastic sheet. A
  Create road to plastic at Act 7 beside Oritech's centrifuge and the latex works; TFMG's own cracking stays cut.
- **Creosote graphite**: two coke dusts bound with 100 mB creosote (`#c:creosote`), superheated, give a graphite ingot
  at Act 4, where the Act 1 press takes four dusts. A new yield ladder, "graphite ingots a coke dust", holds it.
- **Nitric acid into nitro shells**: the Ostwald bucket (`chemlib:nitric_acid_bucket`, Act 8) joins
  `#createbigcannons:nitro_acidifiers` beside saltpetre. The retort's Act 2 nitric acid item is left out on purpose,
  so nitro shells do not move earlier.

## Not done (issues)

See #3233 (boot check: also confirm the three #3234 recipes load and `chemlib:ethylene_fluid` is a registered fluid).
The Tinkers bronze material id `tconstruct:bronze` and the half-built item textures need a boot to confirm.
