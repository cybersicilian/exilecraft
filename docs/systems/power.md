# Power, factories, Create, wiring and research

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). The roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Power, factories, Create, wiring and research"). Design lives in
[progression/design-calls-power-tiers.md](../progression/design-calls-power-tiers.md),
[design-calls-laser-power.md](../progression/design-calls-laser-power.md),
[design-calls-belt-power.md](../progression/design-calls-belt-power.md), [plans/belt-power.md](../plans/belt-power.md),
[plans/one-belt.md](../plans/one-belt.md) and [plans/hbm-port.md](../plans/hbm-port.md).

## What the system is

Start with Create kinetics in Acts 0–2. In Acts 3–6, use Core wires inside buildings and Immersive Engineering
coils between them. The pylon cross arm uses an MV connector. Change wire tiers with an IE transformer.
In Act 7, an Enderic Laser fitted with a Quarry Addon digs at range. The installed Oritech 1.2.14 lacks the fork’s
mirror and receiver, so general power distribution still uses wire. See [power protection](../progression/families/create-power.md#when-power-stops)
for the two overload checks.

Create's belt is
the one item belt at every tier; Oritech, CelesTech and AE2 machines replace Create machines in place and keep Create's
logistics. Manifold, the factory engine, runs lines unattended (belts, power, pollution) and carries research: labs fed
by Create-made kits finish MineTorio-format technologies that unlock patterns. Wiring (Terraria-style) is to replace
redstone parts. HBM's Nuclear Tech port is the Act 6-9 nuclear branch.

Pieces: `mods/exile-core/.../compat/belt` (drive and beam pulleys, belt bodies), `.../power/lumen` (the Lumen),
`.../compat/ae2/BeamCharge` (beam sinks), `mods/oritech` (fork, change 13: laser grid), `mods/manifold` (engine,
research), `mods/exile-compat/.../manifold` (Create belts and labs into the engine), `libs/exile-sim/rules/src/factory*.rs`
(the unattended engine), `mods/hbm-ntm` (nuclear), ledgers `docs/progression/ledger/create-*.csv`, `late-tech.csv`,
`factory-sim.csv`.

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | Kinetics, IE spans, electric heat, drive pulley and the Enderic Laser | Check the Act 7 quarry at Engineering 46. The laser grid, mirror and receiver are conditional on the fork build under #267. |
| 2 | One belt (#2369): Create's belt is the only item belt; lane belts, splitters and mergers cut; a Lumen goes with a Manifold line and runs unattended | Belt grades and the engine done; the Lumen goes with a line unattended with items, fluids and gases (ad66704f4b, abd773c1, #3178 and #3366 closed, uncompiled). Satiscraftory and Manifold buildings meet Create's funnels, chutes and arms at their ports (Manifold `PortItemHandlers`, uncompiled). MineTorio's robots use Create depots and weighted ejectors as their ends (#3399, uncompiled: `minetorio/DepotEnd*` and two mixins in Exile Compat; an unfiltered depot provides, one with a filtered funnel taking from it requests; `DepotEndsGameTest`); a full robot flight is checked in Ian's build (#2369) |
| 3 | One role per wire and pylon (#1399): CelesTech machines read Oritech's addons; the HV pylon arm recipe takes IE's MV connector | CelesTech reads Oritech's addons as chips: a0c6e21bf8, uncompiled (#1399 open for the in-game check and the chip-row cut); the pylon arm is IE's frame: CA spools refused on it (#3370, uncompiled; the in-game coil check is under #1399) |
| 4 | Research on the engine (#1145): lab, eight kits, 78 technologies, unlocks as world patterns, a Ledger research page | Landed uncompiled (b3631033, 9d1f7732, 5d9c400e). Open: #3257 unload stop and #3256 page (Antigravity), #3255 sprites (art), #3258 big batch (Ian's call) |
| 5 | Wiring replaces redstone (#2498): each `hook` row built, cut or merged | Open, epic. Slice 1, the signal layer, landed uncompiled (#3382: signal wires in four colours, `WireSignals`, redstone as carrier, `SignalWireGameTest`); S2, actuators and timers, landed uncompiled (#3388: `Actuators`, `ActuatedBlock`, `TimerBlock`, `ActuatorGameTest`); S3, logic gates and gate lamps, landed uncompiled (#3408: six gates, lamp and faulty lamp, `LogicGateGameTest`); S4, the modded hook rows, settled (#2498: eleven redstone parts cut for timers, gates, the faulty lamp and the stone button; nine kept with verbs; `recipe_rules/wiring_s4.json`, DESIGN-CALLS § Wiring S4); S5 cut vanilla's repeater and comparator (recipes take the 1 second timer and Create's threshold switch) and stopped dust being laid as wire (`wiring/LooseDust`; #3427 closed); signal wire art #3387. The switched mirror (#1346) is built and waits on its GameTest |
| 6 | The engine's tests pass so jars build with tests: `buildMods` without `-x test` | #3213 (Antigravity row) |
| 7 | Nuclear: HBM slices 1-4 landed; slices 5-8 decided and built or cut; Nuclear Science wired as radiochemistry | Slices 1-4 landed. Ian ruled 2026-12-11 to build slices 5-8. Slice 5a, the crater engine and `StrikeGuard`, landed uncompiled; 5b, the gun-type and implosion bombs with arming, countdown, siren and mushroom cloud, landed uncompiled (#3400); 5c's pack guard landed uncompiled (Exile Core `strike/`: claims stand as islands, a tenth of the fallout, `nukes.claims`, war lifts it, the strike record and the law; Commons towns and outposts, Frontier ziggurats); the port's downwind plume, crater biomes, resume cursor and benchmark GameTest landed too (#3401 closed); a port strike hatches Tremorzilla eggs in range (Exile Core `HbmEggs`, `HbmEggGameTest`); far clients see the sky tint past the cloud's tracking range (`nuke/StrikeGlow`, `client/StrikeSky`, uncompiled; #3412 stays open for the benchmark run in Ian's build); slice 6, the strategic missile, landed uncompiled (#2528: launch pad with assembly and table, designator, a target picked on the atlas (Exile Core `compat/hbm/HbmDesignatorMap`, `HbmDesignatorMapGameTest`, #3413), great-circle flight that loads only the impact, Superb Warfare heads and engine, nuclear and EMP warheads, ABM battery on the pack radar, `MissileGameTest`); slice 7's crashed bomb (defused by crouched shear cuts) and trinitite ground landed uncompiled, its two structures wait on the structures-from-models pipeline (#2529, needs art); slice 8 #2530 is an Antigravity row; #2889 (Antigravity row) |
| 8 | Seen in game: Oritech fork in the pack, `ManifoldResearchGameTest`, `LaserGridGameTest`, Steam 'n' Rails and pantographs | Ian's build: #267, #1145, #1346, #3219 |
| 9 | Art: formed models, Oritech retexture and role marks, coal burner look, kit sprites | Art after Dec 15: #3210, #268, #2971, #917, #3255 |
| 10 | Docs current: this page, the design calls and plans above | This page 2026-12-11 |

## Status

2026-12-12, fifth pass: about 66% before, about 70% after. Landed and pushed: far clients see a strike's sky tint
and the atlas picks a designator's target (b05850a8, uncompiled; #3413 closed, #3412 left only for the benchmark run
in Ian's build); wiring S4, the modded hook rows (ledger, recipe rules and swap; #2498 closed, #3427 opened for the
vanilla parts); wiring S5, vanilla's repeater, comparator and loose dust (#3427 closed); S3's gate and lamp blocks, left out of 10d70d08, added (10c52341). Left: a regen of the generated progression tables (`build.py --index`, already stale before this pass), #2529 structures (art pipeline), slice 8
#2530 (Antigravity), art #3387, and everything waiting on Ian's build.

Earlier, fourth pass:

2026-12-11, fourth pass: about 62% before, about 66% after. Landed uncompiled and pushed: MineTorio robots at Create
depots (7c676143, #3399 closed: a depot is a provider, or a requester with a filtered brass funnel; two mixins); HBM
slice 6, the strategic missile (0c7ea9d8, #2528 closed; #3413 opened for the designator's map mark); slice 7's crashed
bomb and trinitite (c7cc9c2f, #2529 open for the silo and test range templates); wiring S3, logic gates (10d70d08,
#3408 closed); Tremorzilla eggs hatched by a strike (#3412 open for the sky tint and the benchmark run). Nothing of
this has been compiled or seen in game. Left: #3412 sky tint (agent), #2529 structures (art pipeline), #3413, slice
8 #2530 (Antigravity), S4 hook rows #2498, art #3387, and everything waiting on Ian's build.

Earlier, third pass:

2026-12-11, third pass: about 58% before, about 62% after. Landed uncompiled and pushed: wiring S2, actuators and
timers (309dd775, #3388 closed; S3 logic gates filed as #3408); HBM 5b, the two bombs (2d5edac9, #3400 closed); HBM 5c,
Exile Core's strike guard (a8f9ca33) and the port's plume, crater biomes, resume and benchmark (9208417a, #3401
closed; follow-ups #3412). Nothing of this has been compiled or seen in game. Agent work left: MineTorio robots at
Create depots #3399 (mixins; read the decompiled `LogisticRobotEntity` first), wiring S3 #3408, HBM slices 6-8
#2528-#2530, #3412. Art: signal wire, actuator and timer look #3387; the bombs and cores borrow vanilla textures. The
rest waits on Ian's build, art, or the Antigravity rows.

## Ian's calls in this system

- **#2369 (2026-12-11):** MineTorio's five logistic chests are cut in favour of Create depots. The roles were already set
  by his 2026-12-01 (pylons carry IE's wire) and 2026-12-05 (one Create belt, three drive grades) calls.
- **#2527 (2026-12-11):** HBM slices 5-8 are built, not cut (#2527-#2530, agents).
