# Design calls: belt power and the Lumen (Ian, 2026-12-05)

These are the calls for [docs/plans/belt-power.md](../plans/belt-power.md): how the one Create belt (#2369) climbs the power ladder, and the hard-light top tier. Ian asked: "I of course would like to be able to upgrade from requiring mechanical gear driven power to electrical and eventually laser power - could we do 'hard light conveyances' like from portal as a top tier transport option?" The first four calls are his, by question card.

## Ian's calls

| Call | Verdict |
|---|---|
| Which acts the belt grades take | **They follow the power ladder.** Mk1 is electric at Act 3, Mk2 is laser at Act 7, and Mk3 is the Lumen at Act 9. Each grade arrives with its grid. This replaces the old Satiscraftory marks at Acts 7, 8 and 9. |
| The electric grade's new verb | Ian: "speed control?" A wiring signal sets the belt's speed from stopped to full. The question mark is kept: this is his pick, open to his revisit once it is played. |
| What the hard light carries | **Items, creatures, fluids and gases.** |
| The name | **Lumen.** The Lumen Lens projects a lumen. |
| Belt bodies (in a sibling fork) | **Four bodies**: kelp at Act 0, brass-laced at Act 2, steel mesh at Act 4, sealed at Act 7 (#2392). Each sets the speed cap and what the belt carries; a drive runs it up to that cap. "I'd also like the hardlight 'fiber optic' conveyances I also suggested" is the Lumen. |

## Defaults (agents' calls; Ian can overturn)

| Call | Default | Instead |
|---|---|---|
| How the grades are fitted | In place: the drive pulley replaces an end pulley, the beam pulley is a face fitted to the drive pulley, and the Lumen Lens replaces the belt's body and takes the same funnels and pipes | A new belt per grade |
| Mk2's verb | Distance, the laser grid's verb: a belt runs where no wire reaches, including into a sealed room through glass. It keeps Mk1's speed control. | A new verb of its own |
| The Lumen and the "a beam never carries items" rule | It holds. The beam powers the lens, and the solid light it makes does the carrying. | Amend the laser call |
| The Lumen's reach and turns | 32 blocks per lens. A Laser Mirror turns it 90°, and each turn costs a quarter of the remaining reach. | Unlimited reach; its own turning block |
| The Lumen through blocks | It passes glass and stops at any other solid block. That is how it enters a sealed room without breaking the seal. | Glass stops it |
| The Lumen's speed and cost | A sprint (about 5.6 blocks/s). 200 kW of beam per lens at any length, with no buffer. | Speed scaled by beam power |
| When the beam stops | A 2-second flicker and hum, then it goes out: items drop, fluids and gases in transit are lost, creatures fall. The same rule applies while unloaded. | It holds its cargo until power returns |
| Reversing | A wiring signal into the lens reverses the flow. | One-way only |
| Where the code lives | Exile Core blocks. The beam reaches them through the Oritech fork's `BeamSinks`, as AE2's beam charge does, so the fork stays small. | In the Oritech fork |
| Satiscraftory's lane belts | Cut and replaced by the three grades (the ledger plan is in #2369) | |
| A drive pulley with nothing to signal it (#2383) | It runs at its body's cap: a signal 0-15 sets the speed only when a signal source stands beside it, so a pulley on a bare wire just runs | 0 with no signal: stopped until wired to a lever |
| How the drive pulley is fitted and set (#2383) | Wrench in the main hand, the pulley in the off hand, on a belt's end (or any pulley along it), one a belt; the wrench alone flips it; sneak-wrench takes it off; breaking the belt drops it | A block placed beside the belt |
| Hot metal on the belt bodies (#2617) | Only steel mesh and sealed carry metal at or above 60 °C (Exile Tinkers' forge heat, read through Core's `heat/ItemHeat`); kelp and brass-laced hand it back whole, from a funnel, chute, arm, hand or drop. So before Act 4 the hot press line (#303) runs over a depot and by hand, and a belt to the quench is the steel-mesh step. | Every body carries hot metal and steel mesh keeps only full stacks |
| The beam face and the wire (#2386) | The face covers the pulley's wire terminals: a beam pulley takes no wire and holds no FE, and runs only on the shot landing now (that tick or the one before), which must cover its need at the set speed | Beam and wire both feed it |
| A beam on a Create belt (#2386) | Create's belt joins `#oritech:laser_powered`, so a beam on any belt is held, not cut, as on a formed machine's controller; only the segment holding a beam pulley takes it, and it spends the whole shot | Belts stay cuttable and the face is a separate block |
| How the beam face is fitted (#2386) | Wrench in the main hand, the face in the off hand, on a fitted drive pulley; one a pulley; sneak-wrench takes the pulley and its face off together | A face placed as its own block |
| The beam pulley unattended (#2386) | It goes as the engine's `beam` drive on the line's energy store at the emitter its last shot came from (the fork's `BeamSinks.source()`); with no store there, or no shot seen, the belt stays as it stood | The store at the pulley |
