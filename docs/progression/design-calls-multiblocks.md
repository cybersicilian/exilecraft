# Design calls: formed multiblocks

Calls for docs/multiblocks.md. Moved here from DESIGN-CALLS.md on 2026-12-05, when the pack began keeping each topic's calls in its own file (design-calls-strategy-1205.md § Defaults).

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
