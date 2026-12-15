# Design calls: processing ladders, the craft tools and the parts bin

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its size budget, with a pointer there. Design:
[processing-ladders.md](processing-ladders.md).

Ian, 2026-12-05: "resource processing should be increasingly skeumorphized - saws -> crank powered sawmills ->
sawmill factories for example for increased throughput. Thus, we should implement the GregTech tool suite", and
"Parts bin for gregtech pieces?"

Defaults were taken under README rule 10. The calls marked *Ian's card* went to him as question cards, and his answers
are recorded under § Ian's answers.

## Calls

1. **GregTech is reimplemented, not ported.**
   - The pack already decided against installing GregTech CEu on 2026-11-29: its materials, EU and voltage tiers
     break rules 1, 2 and 11 and the one unit system.
   - There is no 1.21.1 build, and a port would have to bring its whole material system with it.
   - What carries over is the tool suite as an idea: a crafting tool is a verb, worn by the work.
2. **Every craft tool is a Tinkers tool, in every material** (rule 6; Ian, 2026-12-05: "with different tools like
   saws, it should really be like tinkers where there are multiple materials, of course").
   - The saw is built from a small blade and a tool handle of any Tinkers material, and its sprite has a variant for
     each one (129 drawn from one draft). Its material's stats and traits carry into sawing as Tinkers' do.
   - Each tool is a new tool definition on parts Tinkers already casts, so no new part or cast is needed. The saw is
     a small blade and a tool handle.
   - Each verb is an item tag, `#exile_core:tools/<verb>`, so a mod's tool or a prefab joins by tag and code never
     names an item.
3. **The suite is lean** (Ian's "lean per piece").
   - **Built:** the saw.
   - **Already in the pack:** the knife, hammer, mortar and wrench.
   - **New, on issues:** the file and the wire cutters.
   - **Ian's card, all three kept:** the chisel (stone), the screwdriver (screws and casings) and the soft mallet
     (starting and stopping a machine by hand, seating soft parts), each a Tinkers tool on #2333.
   - **Cut:** the crowbar, plunger and scoop, whose jobs the wrench, pipes and bug net already do.
4. **Tools wear on surfaces now, and in the grid later.**
   - A surface (the sawhorse) wears the tool by one for each finished piece, through `Worker.use`.
   - Wear in a grid recipe needs a recipe type that returns the tool damaged. That is a follow-up issue. Until it
     lands, no grid recipe takes a craft tool except to use it up.
5. **A ladder is hand, crank, rotation, then factory.** Each rung changes the setup or the verb, and its yield is
   measured against the hand recipe (`rules/work/Rung`).
   - Pack mods own the rotation rung (Create's saw, press, millstone and crushing wheels, and Additions' rolling mill).
   - We build the hand and crank rungs below them, and the factories above them.
6. **Wood yields: the grid stays at four planks, the saw gives six.** *Ian's card.*
   - GregTech's way is to cut the grid to two planks, so that the saw doubles it.
   - Default applied: no change to the first hour. The saw and the crank mill give one and a half times the grid's
     yield.
   - Since every rung follows the grid recipe, cutting the grid to two would move all of them (three at the horse)
     with no code change.
7. **The sawhorse and the crank sawmill are Act 0**, so the hand and crank rungs come before Create's saw at Act 1.
   - The mill's recipe takes a saw, which becomes its blade.
   - Both train Logging and cost calories: 3 a log at the horse, 2 at the crank. Whoever does the pulling pays.
8. **The crank sawmill takes no shaft.**
   - A shaft-driven mill would duplicate Create's saw (rule 1), and reading a shaft's speed without being a kinetic
     block would be free power.
   - A Create deployer aimed at the crank turns it, and pays its stress. The step up from there is to replace the
     mill with Create's saw and keep the funnels (upgrade in place, step 3).
9. **Parts, not sneak modes** (Ian, 2026-12-02).
   - The mill has a crank, a tray and a carriage, and you use whichever you point at.
   - The sawhorse takes a log, a saw or an empty hand, and does what each one means.
10. **The wood factory is a lumber mill: a building that cuts one log to a plan, every product in one pass, on
    electricity at Act 4 (call 15).**
    - Its verb, planning the cut, is what sets it apart from Create's saw, which runs one recipe.
    - It is a formed factory on the multiblocks session's form step (call 16).
11. **Fibre has no second ladder.** The textile station ladder (#2135) already runs from the hand loom to the power
    loom. Grain's crank rung is the quern ([#169](https://github.com/cybersicilian/exilecraft/issues/169)).
12. **The parts bin became one parts pouch** (Ian, 2026-12-06, superseding his 2026-12-05 card for the bin).
    - Vanilla's bundle code, filled by count: up to 512 small items (`#exile_core:small_items`: gems, nuggets,
      screws, bolts, rivets, springs) of any mix. One pouch, not a pouch per kind.
    - A pouch carried or lying in any storage is storage too: crafting, workshops, the nearby panel and
      `StockpileAccess` draw from it. Vanilla's bundle stays hidden.
    - The *file by form* cabinet is dropped (#2338). Design: processing-ladders.md § The parts pouch.
13. **The sprites are one set.** A single ChatGPT draft (`tools/textures/tinkers_tool_drafts/craft_raw.png`) draws the
    saw, file, wire cutters and screwdriver, so that a set is drawn whole (docs/sprite-style.md). The saw is fitted
    now. The second draft was kept because its saw teeth are bigger. At 16 px the teeth show only as a stepped edge,
    and the D handle is what reads as a saw.
14. **The blocks use vanilla textures until the art pass.** The sawhorse and the mill are 3D element models in spruce,
    stripped spruce and iron. The block-art pass is an issue.

15. **The factory rung is both, by act** (Ian's card via the strategy session, [#2365](https://github.com/cybersicilian/exilecraft/issues/2365)).
    - At Acts 1-2 it is Create's machine on a belt, so the mechanical-saw rung stands.
    - From Act 4 it is a formed factory that adds a new step, such as grading, offcuts into parts or sorting by
      species, and never only throughput. The lumber mill moves from Act 3 to Act 4 (call 10).
16. **The factory contract with the multiblocks session**, accepted as proposed:
    - Each factory is one definition, `exile_core` `exile/multiblocks/<ladder>_factory.json`, with a `form` block
      (#2298): a model and a part name for each pattern key. `tool` is left out, so the default
      `#exile_core:forming_hammers` (every hammer) forms it.
    - Each key's first matcher is an exact block id, since GameTests build frames from first matchers. Cells keyed
      only `any` or air are interior and never replaced.
    - `"keep": [keys]` leaves an older machine's block and block entity running inside the formed shell. A crank mill
      or Create saw can stay in place inside its factory (upgrade in place).
    - Its new step is a step in the ladder's `exile/station_steps/<family>/<process>.json` under the factory's tier key,
      and its `part` names are the pattern's part names, so players, townsfolk and the simulation drive the same parts.
    - Unformed, the factory works as the rung below (soft gate). Upgrades come through the controller, from the
      multiblock-upgrades layer.
    - The multiblocks session builds the form step. Each ladder owns its factory definition, its step and its ledger rows.
17. **Any hammer forms.** Ian cut the Engineer's Hammer, so `#exile_core:forming_hammers` takes every hammer tag,
    the suite's included. The hammer that beats a workpiece also strikes a frame to form it.
18. **Create's belt carries every item between rungs** ([#2369](https://github.com/cybersicilian/exilecraft/issues/2369)). Satiscraftory's lane belts are cut, and its Mk1-3
    become upgrades fitted to Create belts at Acts 7-9.
19. **The ore ladder's Act 6 rung is Mekanism's design, built natively as formed plants** ([#2340](https://github.com/cybersicilian/exilecraft/issues/2340), by Ian's card to
    the multiblocks session): purification ×3 with oxygen, injection ×4 with hydrochloric acid. Mekanism's factory
    tiers and precision sawmill are cut as stat tiers, so the "more lanes" verb stays with the sawmill-to-factory line.
    **Merged into one plant (#2490 M10, 2026-12-06):** two Act 6 plants that differed only by number were one job
    twice. The gas-wash plant washes with oxygen (×3) at Act 6, and its Act 7 grade takes hydrochloric acid (×4),
    as other multiblocks take per-act grades. The Moon's dissolving plant (#2343) extracts tungsten and aluminium;
    sintering tungsten into carbide stays #1080's. processing-ladders.md § Ore is the one ore-ladder table.
20. **The stone ladder's lower rungs cut by the stonecutting recipes** ([#2335](https://github.com/cybersicilian/exilecraft/issues/2335), defaults applied). A rung never yields
    more than the cutting menu: the table and the saw add a verb and a pace, not a better yield.
    - The chisel's own gain is rubble: cobblestone is dressed straight to stone bricks (by the stoneworks yard's rubble
      map), which the cutting menu on the table's side can't do. A face is ashlar (polished), brick or carved
      (chiseled); the block is set to the first it can take, and sneaking with the chisel turns it.
    - The crank stone saw is Act 1 (iron blade, smooth stone bed). Its sand is the feed, so sand is not also an
      output: the by-product is a gravel of offcuts every eighth block. Water comes by the bucket (a deployer can pour
      one, and pipes fill it through its fluid handler, #2681).
21. **The lumber mill's own steps are debarking, beams, and grading offcuts down to parts; 400 FE a log stays**
    ([#2682](https://github.com/cybersicilian/exilecraft/issues/2682), defaults applied).
    - Products are the pack's own items. A beam is Hearth & Timber's `<wood>_beam` of the log's wood, two planks'
      worth a beam, on a new fifth plan, Beams (added after Mixed, so a saved plan keeps its meaning). A wood with no
      beam keeps that share as planks. Bark is the pack's bark strip (`#exile_core:bark_strips`, where Farmer's
      Delight's tree bark is merged), one a log; a stripped log gives none.
    - Grading is the grader sending what can't make a whole piece down a grade: the odd plank of a beam share is an
      offcut, cut into sticks by the stick recipe, never rounded back into planks or lost. Quality grades of boards
      (clear and common) are not added, since the pack has no board-quality items and a grade that only changes a
      number breaks rule 2.
    - 400 FE a log is checked against Act 4 power: electricity arrives at Act 3, and Act 4 adds HV lines and the HV
      battery, not a new generator, so the unit of generation is still one Crafts & Additions alternator, 72 FE/t
      (144 kW, `fe_at_max_rpm = 96`). The mill at its base rate (four logs a 100 ticks) draws 16 FE/t (32 kW), about a
      fifth of one alternator, and even four times that rate from upgrades fits in one. 40 kJ a log buys 1.5 times
      the grid's yield and the planned products. Its 800 FE/t intake is only a cap and its 16,000 FE buffer is 40 logs.
      Kept. The cut timing stays a default until it is played.
22. **The evaporation tower boils brine to its salt and lithium, by height and hearth heat**
    ([#2341](https://github.com/cybersicilian/exilecraft/issues/2341), defaults applied).
    - The products are the pack's own: a salt (`#c:dusts/salt`) for every bucket boiled off, the salt the brine mixer
      put in, and a lithium dust (`#c:dusts/lithium`, ChemLib's) every four buckets, the mixer route's one in four
      made certain. No new fluid: the outlet valve gives the crystals, and funnels take them. The tower takes nothing
      but brine and heat.
    - Pace: 25 mB a cycle (a second) for each glass stage and each heat rung at the hearth: a fire or passive heater
      1, Create's heated 2, superheated 3, starfire 4. A 4-high tower over a kindled blaze burner boils a bucket in
      ten seconds; an 8-high over a seething one, a bucket in under three.
    - The hearth is kept (the real burner, heater, campfire or magma), read by Exile's heat ladder and Create's
      burner heat, whichever is hotter. No FE of its own: the electric heater is the electric road to heat.
    - The superheated mixer's recipe (`chemlib:mixing/lithium_from_brine`, #946) is cut (#2694, 2026-12-13): Ian's
      card says the tower takes it over, so the tower is brine lithium's one Act 5 road (rule 1). Design call 21 in
      DESIGN-CALLS.md carries the note.
    - Brine left in the tower when it is unformed boils away.

23. **The three craft tools each get one verb in a system we already have**
    ([#2690](https://github.com/cybersicilian/exilecraft/issues/2690), defaults applied).
    - Wire cutters: aimed at a strand of an Exile Core wire tile, they cut it out and give the wire back whole; the
      last strand takes the tile with it, and a facade must come off first (`wiring/WireCutters`). This was the
      wrench's sneak-click, so the wrench now only turns modes and lifts facades, and no tool keeps a sneak mode for
      strands. Not taken: stripping insulation or cutting wire to lengths at the vise, which no product needs yet.
    - Screwdriver: used on a machine with an upgrade slot, it unscrews the plate and gives back the drive shards or
      the echo core (`boost/MachineBoosts.unscrew`). This replaces sneak-use with an empty hand. Shards come in at
      Act 3, the screwdriver's act. Not taken: opening casings or the multiblock upgrade sockets, which can join the
      same tag when they are built.
    - Soft mallet: on the assembly bench, between seating the head and the first drive, a tap moves it one step back
      toward straight, without driving it and without wobble (`Fitting.tap`). Once it is driven only the hammer moves
      it. This makes a poor seat recoverable at the cost of taps. Not taken: a single tap that straightens at once, or
      setting gears.

## Issues

| Issue | What |
| --- | --- |
| [#2331](https://github.com/cybersicilian/exilecraft/issues/2331) | Umbrella: processing ladders and the craft tools |
| [#2332](https://github.com/cybersicilian/exilecraft/issues/2332) | Wood: the lumber mill, the electric factory rung (waits on the multiblock call) |
| [#2333](https://github.com/cybersicilian/exilecraft/issues/2333) | Craft tools: the file, wire cutters, chisel, screwdriver and soft mallet as Tinkers tools |
| [#2334](https://github.com/cybersicilian/exilecraft/issues/2334) | Craft tools wear in grid recipes (a recipe type that returns the tool damaged) |
| [#2335](https://github.com/cybersicilian/exilecraft/issues/2335) | Stone ladder: the chisel on the mason table, and the crank stone saw |
| [#2336](https://github.com/cybersicilian/exilecraft/issues/2336) | Ore dressing ladder: spalling, the rocker box, the crank stamp mill. Built, not yet compiled. The calls taken by default: the gangue is gravel; the yields are Create's guaranteed result at 1/1 for every rung (the rungs differ by setup, and Create's chance extras stay the rotation rung's gain); the dressing trains Mining. Block art is still owed (the models use vanilla textures) |
| [#2337](https://github.com/cybersicilian/exilecraft/issues/2337) | Metal stock ladder: hand plates, wire and screws, the crank drawing bench |
| [#2338](https://github.com/cybersicilian/exilecraft/issues/2338) | Parts pouch (bundle code, 512 small items, crafts from storage); replaced the parts bin |
| [#2339](https://github.com/cybersicilian/exilecraft/issues/2339) | Sawhorse and crank sawmill: block art, and the GameTests and in-game check |

## Ian's answers

Ian, 2026-12-05, by card:

1. **Grid plank yield:** keep the grid at four planks. The saw and the crank mill give six (call 6 stands).
2. **Extra tools:** the chisel, the screwdriver and the soft mallet all join, as Tinkers tools on
   [#2333](https://github.com/cybersicilian/exilecraft/issues/2333). The screwdriver no longer folds into the wrench.
3. **Parts bin:** build it, with the verb *file by form*
   ([#2338](https://github.com/cybersicilian/exilecraft/issues/2338)).
   Superseded 2026-12-06 by one parts pouch on vanilla's bundle code, 512 small items, drawn on by crafting from
   storage (call 12).
4. **Next ladder:** metal stock ([#2337](https://github.com/cybersicilian/exilecraft/issues/2337)): hand plates, wire
   and screws, and the crank drawing bench.
