# Minecraft and Exile Sim Comparison

Use a private Minecraft 1.21.1 and NeoForge 21.1.267 development environment. The server launcher enters the repository game slot, uses loopback only and refuses an existing destination. Keep every existing hold in force. It never opens a player world.

## Inputs

- Use the checkout's existing Java 21 development run configuration and compatible compiled Exile Core and exile-rules classes. Supply the resolved Exile Core mod descriptor if the classes and resources do not include it.
- Supply an isolated directory containing the pack's compatible mod jars, including Create, Create Crafts & Additions, Alloyed, Chipped, Oritech, CelesTech, NeoTinkers, Exile Tinkers, CC, AE2 and their dependencies. The [reference manifest](../../../docs/multiblocks/evidence/reference/summary.json) identifies the measured versions by SHA-256. Keep a single Oritech implementation in that directory. The pack pin 1.2.14 uses the superconductor block item. The 1.2.15 pack fork uses the crafting part. The CelesTech file name says 0.1.10-alpha and its loader metadata reports 0.601.2.
- Supply the MixinExtras 0.5.5 NeoForge jar and use the local ModDev and Cargo caches. The runner copies only the three relevant hand rod recipes from the progression datapack into its private test classes. The compact environment cannot validate unrelated pack recipes, survival acquisition or release configuration.
- Use Python 3.11 or later. Run from the checkout root. Define the input and private output paths before running these commands. The regular build owner provides compiled game classes.

```sh
export CARGO_TARGET_DIR="$QA/rust"
~/.local/bin/agent-check -- cargo build --locked --offline -j2 \
  --manifest-path libs/exile-sim/rules/Cargo.toml --example machine_trace
sim="$CARGO_TARGET_DIR/debug/examples/machine_trace"
tools=tools/multiblocks/gametest
python3 -B "$tools/run_set.py" "$QA/run" --classes "$CLASSES" --mods "$MODS" \
  --descriptor "$MOD_TOML" --mixinextras "$MIXINEXTRAS" --java "$JAVA_HOME/bin" --simulation "$sim"
python3 -B "$tools/mutations.py" "$QA/run" "$sim"
```

## Comparison

`LineTest` builds controllers, hatches and cables in the server world. NeoForge capability calls take place on the game clock. A Machine Shop receives competing power offers. A Lumber Factory takes eight logs, stops and resumes. A second Lumber Factory starts with twelve full stacks and resumes when a whole six-plank batch fits. The sources disconnect and reconnect. The recorded fields include actual accepted amounts, source balances, machine energy, material counts, exported goods, operating state and next work time. Only the scenario ID, start tick and packed controller position go into the separate Rust process.

`NativeTest` builds the two original mod controllers, including a grade-two native core and speed addon for the Oritech furnace and the upper part for the CelesTech pulverizer. In-progress saves load into independent block entities. The native reference cases cover one input each with preset recipe and addon parameters. The furnace uses an integer charge store with float subtraction and compares work to a float recipe time. The pulverizer tests operating, shutdown and rest states. The first comparison identified that the pause flag reads the input at the start of a tick. The predicted energy and material flows use the same factory engine that handles Exile Sim lines. These are scripted, calibrated configurations. They do not exercise live handover of ownership to an unloaded simulation.

The [reference observations](../../../docs/multiblocks/evidence/reference/server.csv) and [predictions](../../../docs/multiblocks/evidence/reference/simulation.csv) are retained separately, as are the [native observations](../../../docs/multiblocks/evidence/reference/native-server.csv) and [native predictions](../../../docs/multiblocks/evidence/reference/native-simulation.csv). Blank native fields mean that the controller exposes no corresponding measurement in this run. The first private fixture used a compiled class overlay on its recorded base revision. The same 13 tests were repeated with the repository runner and resources at `071675a1a`. Both runs passed all 1,815 comparisons. The initial full-buffer setup had filled only 64 places per stack. In this pack an ordinary stack holds 256. A full 3,072-unit table now fails the extra-insertion probe before the test begins.

Keep `console.log`, `launch.json`, `exit` and both comparison reports for any new run. To repeat comparisons without starting a server, invoke `compare.py` and `native_compare.py` separately with the run directory and the built simulation executable. Any missing tick, divergence, lost material or failed test rejects the comparison. The mutation test alters temporary copies only.

## Two Independent Server Launches

Pass `--restart` to the runner with a fresh destination. It launches a separate Minecraft GameTest server for each phase, through the normal slot. The second directory receives a verified copy of the first closed world. The second JVM must reopen the paused master and the fitted, staged and pending parts. Check saved entity and block data before and after recovery. Compare all samples against the serialized simulation line. The command reads no actual material count or operating state into the predictor. GameTest creates a new clock at each boot. This case verifies persisted machine state across two JVMs while measuring elapsed time separately on each side.

Use `--migrate "$FORK_JAR"` in a separate fresh destination with the Oritech 1.2.14 pin in the original mod set and the patched Oritech 1.2.15 jar as the fork. Keep CelesTech and the other inputs fixed. This test checks native controllers, core links, addons, facing, energy, item slots and in-progress work. A directory that already exists, extra jar differences, missing observations or a failed test should stop the run.

`frame_designs.py` checks the complete fixed construction and access inventory. The compact server set can run without Frontier. When Frontier is absent the two processes that consume its materials are intentionally absent from the game.

The 1.2.15 jar for the upgrade must include the saved core reader in NeoForge, the matching MachineCoreEntity and the Superconductor tab fix. On first load, record serialized work and the recipe identity before CelesTech rebuilds its transient RecipeHolder. The first active tick must have every endpoint and the predicted work count. A transient display reading is preserved in the boundary file. After both recipes finish the harness exercises the actual Oritech wrench, including an explicitly sealed core and stale handles. A plain newly constructed core stays sealed.

## Controlled Lumber Mill

Run the standard suite. Keep the Signal Interface test enabled. It fits two probes to one table on the south and west faces, connects a red signal bundle to the next frame and sets a Run interlock with low and high thresholds of 4 and 14 planks. There is one table reading even though the two probes use different names for the same store. Work stops above 14 planks and resumes below 4. The feeder and outlet both pass two items per tick in batches of one. The outlet always keeps one plank. The harness disconnects one arm at tick 155, reconnects it at 230, holds the controller at 255 and releases it at 335. It checks concurrent edits by fake operators. Run two networked clients separately for real multiplayer acceptance.

Recheck with `signal_compare.py RUN SIMULATION`. The only inputs supplied to the Rust program are the installation tick and packed block position. In NeoForge 21.1.267, the machine ticks first, the world samples on every fifth tick, then the GameTest applies external actions. One colour shares one snapshot during a world tick. Cutting a wire invalidates its topology. The trace includes both the wire and the interlock, so the time between disconnect and the next control sample is observable. The test uses a private disposable game and manual clocked input, without handing an unloaded save to a server.

## Hand Crank

A survival ServerPlayer on a local mock connection operates a loaded Primitive Gravel Riddle through the same block interaction as any player. A wooden inlet feeds twelve gravel over 89 ticks. The harness tries a second click on every attempt, attempts one from out of reach and removes the crank before a scheduled turn. At tick 118 it reinstalls the crank, with Engineering 50. A missed turn incurs no charge. Every completed turn after the first either recovers sooner through rhythm or uses the higher skill level. The trace records stamina spent during each action. Regeneration between actions is outside the balance.

Run `hand_compare.py RUN SIMULATION`. No measured state is passed to the simulation. The four charged turns are at 30, 70, 118 and 154. The rule spends 4 base stamina and works through the normal agility and survival system. The observed new character had no discount. For every tick, the number of gravel accepted equals the remaining input plus three times all flint produced, both held and exported. Separate hands-on checks cover rendering and a networked pair of clients.

## Create Power

DriveLineTest forms real machines beside Create Creative Motors and queries the attached networks. Run `rotor_compare.py RUN SIMULATION`. Each fixture emits 242 server ticks. The direct shaft loses its load when the face is removed or the axis no longer matches. A stalled network does no work. Hold, deliberate overload and remounting leave previously earned rotation on the controller. The separate alternator fixture accepts power on two physically distinct faces until a single shared battery is full. Both release their load. ManualSafetyTest checks the price of a hand turn after a half-turn of shaft work and rejects a forged empty hand, a failed payment and disabled motion.
