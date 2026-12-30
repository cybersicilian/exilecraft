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
