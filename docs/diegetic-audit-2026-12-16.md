# Diegetic systems audit, 2026-12-16

Ian, 2026-12-16: "Please audit the diegetic systems for gameplay, UI / UX clarity and quality, and immersion as well as
'replay value'. Overhaul them, make them nicer systems, easier to understand, and generally more immersive."

The audit covered the 59 registered in-world processes, plus the ten hand stations the registry had missed. It was read
from the code, the cards and the registry, not played. Scores are a judgement from 1 (poor) to 5 (strong).

## Scores before the overhaul

| Group | Gameplay | Clarity | Immersion | Replay value | Why |
|---|---|---|---|---|---|
| Shaping by hand: knapping, carving, clay forming | 4 | 2 | 5 | 4 | Real skill on the piece itself. The card on the block was a paragraph with no steps |
| Forge, crucible, assembly, quench, gem setting | 4 | 3 | 5 | 4 | Heat, aim and timing matter. Assembly and casting cards listed no steps |
| Cranks and hammers: quern, sawhorse, sawmill, stamp mill, stone saw, spalling, rocker box, mason table, bench vise, drawing bench | 2 | 2 | 4 | 1 | Hold the button until done. Good motion and sound, but no skill, and missing from the registry |
| Lab and blast furnace | 3 | 4 | 4 | 3 | Many roads through the recipes, but paddle and bellows were also hold-to-work |
| Cauldron, mortar, apothecary | 5 | 3 | 5 | 5 | The chart makes each brew a route. The clay cauldron's card listed no steps |
| Kitchen: prep table, pot, stove, kettle, cook's table | 3 | 3 | 4 | 3 | Clear loading; few blocks tell the next step |
| Waits: tanning, pit kiln, charcoal pit, kiln, salt pan, pickling, keg, larder | 2 | 3 | 5 | 1 | They look right, but nothing you do after loading changes the result |
| Stores, racks and crates | 3 | 4 | 4 | 2 | Point and use, as it should be |
| Town: stalls, ledger, tolls, memorial | 3 | 4 | 5 | 3 | Prices and coins stand in the world |
| Wiring, defence, pollution, factory, explosives | 3 | 3 | 3 | 3 | Built once, then run. Each turret had its own unstepped card |

## What changed

1. **Hand work has a swing.** At the cranks, hammers, saws, the lab's paddle and bellows, the blast furnace's pump and
   kitchen handwork, a stroke in time with your body's last one builds a swing, and each stroke then does the work of several. A
   ring on the dial shows the moment. Holding the button works as before (docs/station-work.md § Working in time).
2. **Ten hand stations joined the registry**: sawhorse, crank sawmill, mason table, crank stone saw, spalling stone,
   rocker box, crank stamp mill, bench vise, drawing bench, quern. Each has a goal, steps with icons, a Ledger entry, a
   lit step and a test kit.
3. **Cards that listed no steps now do**: knapping, carving, clay forming, pit kiln, moulds, the assembly bench, lab
   appliances, the clay cauldron, the stockpile and the five defence cards (`cards`, docs/process-registry.md).
   Two cards for one process no longer stand at once.
4. **More blocks light the current step**: drying rack, charcoal pit, salt pan, pickling crock, keg, bow drill, bench vise.
   A dry salt pan holding salt now says to scrape it; before, it asked for water.
5. **`tools/diegetics/audit.py` guards this**: it fails when a block's own card lists no steps, when a listed card doesn't
   exist, or when a step is lit past the end. It counts processes that light no step.

## Ranked fixes still open

| Rank | Fix | Why it comes here | Issue |
|---|---|---|---|
| 1 | Build it and try the swing in game | The timing can only be judged by hand | [#3555](https://github.com/cybersicilian/exilecraft/issues/3555) |
| 2 | Give the long waits a decision | Lowest replay value in the audit; needs Ian's call | [#3557](https://github.com/cybersicilian/exilecraft/issues/3557) |
| 3 | Light the current step at the 37 processes that don't | Knapping, carving, clay forming and assembly are met first | [#3556](https://github.com/cybersicilian/exilecraft/issues/3556) |
| 4 | Ponder scenes for the remaining cards | Watching beats reading | [#3239](https://github.com/cybersicilian/exilecraft/issues/3239) |

## Checked and not checked

Checked: the changed Java type-checks with `javac`, `CadenceTest` passes (6 tests), and `audit.py --check` finds no faults
in 69 processes. Not checked: no Gradle build, no GameTest run (`SwingGameTest` is written), no client.
