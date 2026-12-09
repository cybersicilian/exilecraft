# Design calls: mod wave 1130 (two mods Ian listed, 30 Nov 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Ian's words: Create Propulsion:
Simulated, and Clay Soldiers Reborn ("of course weave this into the other content and maybe make it useful for
summoners"). Every call below is a default by the content rules, and each can be reversed by the line that names it.
In-world checks: [#1050](https://github.com/cybersicilian/exilecraft/issues/1050).

## Create Propulsion: Simulated (vehicles family, Acts 4 to 9)

The Sable and Aeronautics port of Create: Propulsion (2.0, Modrinth `create-propulsion-simulated`). The games-and-mods
list had Create: Propulsion as "no NeoForge 1.21.1 build"; this port is that build. Generator:
`tools/progression/generators/_waves/fit_wave_1130_propulsion.py --index DIR` (81 ledger rows in `vehicles.csv`,
recipe rules, two replacement recipes, a thruster fuel, the ore features off, the matrix entry).

Its verb is **thrust without rotation**. Aeronautics' propellers need a shaft turning; a thruster pushes on its own.
Each thruster brings its own verb and sits at its act:

| Piece | Act | Verb |
| --- | --- | --- |
| Solid fuel thruster | 4 | Thrust from burnt solid fuel (the fuel table's solids), on or off; its hatch pulls fuel from containers behind it |
| Copycat wings (and their wider and symmetric shapes) | 4 | Lift from forward speed: fixed-wing flight, in any block's look |
| Lidar | 4 | A 64-block rangefinder that gives a signal on a hit: landing, docking, collision |
| Redstone converter | 4 | Maps one signal strength onto another: a throttle curve |
| Hush kit | 4 | Muffles a thruster by 70% |
| Thruster, and the oxidizer multiblock | 5 | Throttled thrust (analog signal) from piped liquid fuel |
| Liquid vector thruster | 5 | The nozzle yaws and pitches: thrust vectoring |
| Ion thruster | 7 | Thrust from electricity, no fuel (with Oritech's power) |
| Vector thruster, vector core | 8 | Ion vectoring (platinum is the electrode metal); thrust through the centre of mass, so it never twists the ship |
| RCS thrusters, hydrazine | 9 | Attitude jets that need no fuel or power. Free thrust waits for space and Cosmonautics (rule 5) |

Recipes are Engineering at the engineering bench, at each act's level (22, 30, 46, 55, 65), as Aeronautics' and
Aeroworks' are.

1. **Fuels are the fuel table's.** Thrusters burn Diesel Generators' biodiesel, ethanol and plant oil (built-in
   compatibility) and Oritech's diesel, the one diesel (ruling R1), through a `thruster_fuels` file. Turpentine and pine
   resin are cut: a third liquid biofuel, as Create Biomass's was.
2. **Platinum is ChemLib's, at Act 8.** Propulsion's ore, raw and crushed metal, ingot, nugget, sheet and blocks merge
   (Almost Unified); its ore features are off, as every mod's are since exile-ores places platinum (#937). Two early
   sources are gone: its copy of Create's gold washing (a 5% platinum nugget at Act 1) is back to Create's own, and the
   scorchia crushing recipe is removed. Its four platinum casings stay as Act 8 casings.
3. **The lidar's recipe** takes brass sheets for platinum (brass is the precision metal; a sensor is not an electrode)
   and a redstone link for the cut cable relay, so it sits at Act 4 with the ships that need it.
4. **Cut, each for the pack's own way** (rule 1): the stirling engine and its solid and liquid burners (steam and
   diesel engines turn heat and fuel into rotation), the coral generator and its coral fluid (the pack's generators),
   the hydropump (Create's mechanical pump), the cables, cable hub, relay and spool (the wiring family), the redstone
   transmission (the rotation speed controller), and the platinum pipes, tanks and vessels (Create's own, at twice the
   number: rule 2).
5. **Hidden:** the creative thrusters and the contraption tools (toolgun, super bucket, cloner, mover, remover, auto
   glue, assembler stick, gauge) are creative-only, and must never get a recipe: the super bucket copies fluids and the
   cloner copies ships (rule 5). The legacy wings and tilt adapters are registered but ship no recipe, loot or other
   way in, so they stay hidden. The reaction wheel, the lenses and the propulsion core's parts are only models in 2.0:
   no such item is registered, so there is nothing to make or gate (checked in the jar's registries, #1050). The 8 m
   and 12 m copycat wings need no recipe: sneak-using a copycat wing on a placed one widens it 4 to 8 to 12 m and uses
   up the wing in hand (the symmetric ones the same way).
6. **Air density is Sable's** (`data/<ns>/dimension_physics`; the pack ships none, so Sable's defaults hold): wings
   and propellers lose lift as the air thins. Propulsion's own `data/minecraft/atmospheres` files are read by nothing
   in 2.0 (no class in Propulsion, Simulated, Sable or Sable Companion names them), so nothing conflicts. Thrusters
   ignore pressure: Propulsion's `useAtmosphericPressure` is off by default, and the pack leaves it off.
7. **Checked in the jars (#1050):** `oritech:still_diesel` is Oritech's diesel (its `#c:diesel` tag), and the 1 Dec
   client boot parsed the thruster fuel file; the one fuel file skipped there is Propulsion's own
   `immersiveengineering:plant_oil` (IE's fluid is `plantoil`), which is harmless. No other jar in the pack has a
   hydrazine. Propulsion's platinum comes only from its ore features (off), the gold washing and scorchia crushing
   (both gone), and recipes that start from raw or crushed platinum, which only Act 8 ore gives.

## Clay Soldiers Reborn: Summoning's warband (automata family, Act 1)

Upstream (slainlight / matthewperiut, MIT) stops at 1.20.6 on CurseForge, but its source targets 1.21, so it is
ported as `mods/clay-soldiers` (mod id `clay`, NeoForge 1.21.1 only, Architectury and Fabric dropped, GeckoLib 4.9.5;
`FORK.md` says what changed). Generator: `tools/progression/generators/_waves/fit_wave_1130_clay.py --index DIR`
(32 ledger rows in `automata.csv`, the recipes, the magic matrix entry).

Its verb is **the warband**: Summoning's swarm beside the few constructs (Modular Golems, #629). Small clay soldiers
you set down from a doll arm themselves from what lies on the ground (a stick, flint on the stick, leather, wool over
the leather, glowstone) and fight. They don't collide with the constructs: a construct is one heavy you build from
metal parts, a warband is many cheap figures you lose and replace.

1. **Owned soldiers** (the port's owner layer). A soldier a player places is theirs: it never hurts them, their other
   soldiers or their pets; it attacks what hurts them, what they hit, and hostiles near them; with nothing to fight
   it follows them, and it holds still while they are away. Colours still fight each other, so the tabletop war
   upstream is built for is still there, between players or with unowned soldiers.
2. **Summoning.** Exile Core caps how many soldiers one player fields (`combat/Warband`): 4 at the start, one more
   every ten Summoning levels (13 at 99), counted within 128 blocks. One more is refused as it joins, and the doll
   stays in hand. A hostile killed by a minion you own, anything in `#exile_core:minions` (the warband and Modular
   Golems' golems), pays you Summoning (`exile_core:minion_kill`, 4 XP). That also covers the golems' half of #629.
3. **Act 1, Summoning 1, at the workbench.** A block of clay and a common ink (Iron's, Act 1, Arcana 5) make four
   soldiers: the ink is the word written on the clay. Upstream's soul sand is Nether (Act 4), too late for Summoning's
   first tool. The horses take the ink the same way, and so does reviving a brick doll (upstream: a ghast tear).
4. **The Command Post orders them.** The soldiers are in `#exile_command:commandable`; the post already orders only
   the player's own.
5. **Port changes for the pack.** A punch picks a soldier back up only for its owner (or anyone, for an unowned one).
   The disruptor sweeps your soldiers and unowned ones, never another player's, and no longer breaks clay blocks.
   The doll sets the owner before the soldier joins and stops at a refused join, which is what lets the cap work.
6. **Cut:** the terracotta and obsidian disruptors (more uses, and unbreakable: numbers, rule 2). **Kept as looks:**
   the 16 colours (teams) and the 10 horse dolls (13 horse looks; they differ in nothing else).
7. **Systema:** soldiers are *Golemus argillaceus*, horses *Golemus hippoformis* (colours and looks are forms of one
   species).
