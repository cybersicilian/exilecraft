# Design calls: formed multiblocks

Calls for docs/multiblocks.md. Moved here from DESIGN-CALLS.md on 2026-12-05, when the pack began keeping each topic's calls in its own file (design-calls-strategy-1205.md § Defaults).

## Choosing a size

Apply the [multiblock size principle](README.md#multiblock-size) to each proposed layout. These examples
show what the player gains by changing the structure.

| Machine | What changes with size |
| --- | --- |
| Built Kiln | A larger chamber holds more pieces and uses less fuel per piece at full load. |
| Bloomery | Taller shafts hold more charge and smelt more items in parallel at every second block. |
| Grain Silo | Each interior block stores another 512 units of grain before upgrades. |
| Greenhouse | More beds fit under cover and the stove burns fuel faster. |
| Evaporation Tower | Each glass stage boils more brine per cycle at the same heat. |
| Field Gantry | Longer rails reach more rows. Shorter runs revisit each row sooner at the same drive speed. |
| RBMK Reactor | A larger core fits more working columns and allows different fuel, control and cooling layouts. |

The [four Act 10 Works](../multiblock-fittings.md#industrial-layouts) each require the full industrial build.
Their scale is part of the construction challenge. A smaller version that repeats the same operation in
smaller batches would bypass that challenge. Mirroring a plan keeps its size and material requirements.

## Formed multiblocks (2026-12-05, Ian's cards)

Ian asked: "Immersive blocks become multi blocks?", then explained: "this is the immersive engineering shit". He means
a frame of plain blocks, struck with a hammer, that becomes one modelled machine worked by its parts. The block-by-block
proposal is in `docs/multiblocks.md`. By card:

1. **Framework: Exile's own form step**, not IE's API. Exile Core's data patterns (`exile/multiblocks/*.json`) gain a
   `form` block with the forming tool, the model, part names per pattern key and sized templates. One framework serves
   the ladders, the kilns and the processing tiers. Its part names are the step files' `part`, so townsfolk and the
   Spacetime simulation drive the same parts. IE's kept machines (coke oven, blast furnace, excavator, sample drill)
   stay IE's. Issue: #2298.
2. **What forms:** the tier-4 station of five ladders: trip-hammer forge (#2299), power loom (#2300), grand assembly
   table (#2301), great cauldron (#2302) and observatory (#2303). Also **the built kiln (#2305) and the bloomery
   (#2306)**, each with one template per size, so the size is still the player's choice. Rooms (kitchen, lab,
   carpenter's shop, textile room, study, clean room), Act 0 hand-work and the storehouse and factory hall stay as they
   are.
3. **The tool: the Engineer's Hammer** ("should be the primary tool"). It is the one member of
   `#exile_core:forming_hammers` until Ian adds another. Default: its gate moves from Act 3 to Act 1, so the Act 1
   kiln and bloomery can form. An unformed kiln, bloomery or tier-4 station keeps working as before (as tier 3 for the
   stations), so nothing at Act 1 gets harder.
4. **First:** the trip-hammer forge, as the proof of the form step.
5. **Mekanism and Industrial Foregoing, formed** (Ian, the same day: "industrial foregoing types [blocks] but I want
   you to make multiblocks out of them"; "let's also consider mekanism ... multiblockify it ... all part of the
   progression ... preserved in a way that gives everything its unique place"). By card: **native, no jars**; Mekanism's
   ore chain is **Act 6's own ore tier** (#2340, in the processing-tiers lane); every set piece and every
   IF-style machine offered, after a second pass over the families first marked to cut ("let's revisit those 35
   families"). Seventeen formed machines, one verb each: fish weir and grain silo (Act 2, #2354, #2355),
   milking parlour (Act 3, #2350), abattoir for penned livestock with no XP, biogas digester and stoneworks
   yard (Act 4, #2352, #2356, #2358), evaporation tower (Act 5, #2341), field
   gantry (Act 6, #2353), Deep Bore and latex works (Act 7, #2347, #2351), fusion with a daylight
   breeder, dissolving plant, teleporter pads, Hydroponic Bay and Reclaimer (Act 9, #2342, #2343,
   #2345, #2348, #2349), and the cloning vat (Act 10, #2360). The cut list and its rules
   (no XP, no vanilla-style gear, no stat tiers, one fuel table, one owner per job) are in `docs/multiblocks.md`.
   Defaults: osmium's verb is contacts and pivots that never wear (#1507); Oritech keeps fission; the meat feeder and
   the nutritional liquifier become one suit-food station under #926.
6. **Both orders stand: all seventeen** (Ian, by card, 2026-12-05). The orchestration session recorded "Borrow
   designs: only where an act lacks a process; earlier cuts stand" (design-calls-strategy-1205.md). Asked which
   stands, Ian chose "All 17 stand". The machines are still built natively (no jars), which is what "borrow designs"
   meant.
7. **Upgrades for every multiblock** (Ian: "implicit to all multiblocks I want you to go ahead and allow them to be
   upgraded, sort of like oritech's system"). This reverses the first cut of IF's addons and Mekanism's upgrades.
   The multiblock-upgrades session builds it as its own layer read through the controller (`docs/progression/design-calls-upgrades.md`). Mekanism's stat-only factory tiers stay cut.
8. **The factory rung** (Ian, in the orchestration session: "Both, by act"; #2365). Create's machine on a belt at
   Acts 1-2. From Act 4, each processing ladder's factory is a formed multiblock on this form step that adds a new
   step (grading, offcuts into parts, sorting), never only throughput. Its contract is agreed with the
   processing-tiers session.
9. **One hammer** (default, design-calls-strategy-1205.md): the GregTech suite's hammer is the Engineer's Hammer,
   and it forms multiblocks from Act 1.
10. **The food session's larder and curing chamber** use the form step too.
11. **Any hammer forms; the Engineer's Hammer is cut** (Ian: "let's just make it any hammer, and then get rid of the
    engineer's hammer"). This replaces call 3 and the one-hammer default (call 9): `#exile_core:forming_hammers` takes
    every hammer tag, and IE's kept multiblocks form with any hammer through `compat/ie/AnyHammerForms`.
12. **Greenhouse** (Ian: "can we also add a greenhouse multiblock for better crop growing mechanisms?"; by card): Act 3,
    one ladder whose rungs are parts of the same greenhouse (lamps at Act 6, sealed and clean at Act 7) up to the
    Hydroponic Bay at Acts 8-9, shared with the food session's #2359. The Simple Greenhouses trial (#872) is kept, to
    compare. Issue #2381.
13. **Form contract** (agents' calls while building #2298): cells keyed only `any` or `air` are interior and never
    replaced (a greenhouse's beds); a definition's `"keep"` keys are left exactly as they are, so an existing machine's
    block entity (the kiln's hatch, the bloomery's hearth) keeps running inside its formed shell; old shape scans read
    a formed wall through `FormedParts.originalState`.
14. **Light through formed cells** (agents' call): a formed cell lets light through when the block it was did (glass,
    trapdoors, campfires) and stops it otherwise, so a greenhouse roof still lights its beds and a kiln wall still
    keeps the dark in.
15. **Trip-hammer forge shape** (agents' call while building #2299): the anvil stands in front of the frame as a real
    anvil, so hand smithing (lay, pick the part, strike, lift) runs unchanged. The Create shaft is the controller, a
    campfire or blaze burner the hearth, and Create's encased fan the bellows (Supplementaries' bellows is cut). The
    arm strikes once per cam turn while a smith stands within 5 blocks, and that smith gets the grade and the XP.
16. **Latex works: power, bowls, balance** (agents' defaults, #2618; Ian may overrule): Act 7 runs on electricity, so
    the press draws FE through a copper power block behind it, 1,000 FE a sheet times the upgrades' draw, as the
    lumber mill does (no rotation: the Create press is the look, not a kinetic part); the racks dry in the open air and
    cost nothing. Latex stays an item tapped into a bowl, and the bowl comes back: the works returns one a latex (into
    the output barrel, else the intake), and `exile_wilderness:latex` has the bowl as its crafting remainder. Balance
    stays at 4 latex and 250 mB water a sheet, 60 s on the racks: Oritech's centrifuge also spends 250 mB water a
    sheet, but its resin needs naphtha (oil and a refinery) and the two steps cost about 4,500 FE a sheet at 64 FE a
    tick, at several times the works' rate of four sheets a minute (more with jobs upgrades). The works is the cheap,
    slow road that rubber plantations pay for in tapping; the refinery is the fast road for those with oil. The racks
    are still plain fences, as #2351 left them.
