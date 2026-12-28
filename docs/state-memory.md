# Block states, multipart models and screen classes

[Memory #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Release checks](play-measurements.md) · [Class and texture diagnostics](compact-residency.md)

These three independent Compact client trials are off by default. They use Exile Core
and the stock pack pins. No launcher setting, registry entry, asset, mod or heap limit
changes. Omit the property and relaunch to disable each trial.

| JVM argument for one isolated comparison | Scope | Main risk |
|---|---|---|
| `-Dexilecraft.experiment.stateTraits=true` | NeoForge 21.1.267, share nine consecutive BlockStateBase values | Additional read, private field compatibility |
| `-Dexilecraft.experiment.smallSelectors=true` | NeoForge 21.1.267, start multipart selector maps at capacity for four entries | Extra resizing on complex models |
| `-Dexilecraft.experiment.deferredScreens=true` | Oritech 1.2.14, link typed factories on first use | First menu latency and extra wrappers after all menus open |

## Offline evidence

With Java 21, Python 3.11+, the cached ModDev dependencies and an installed client,
run `bash tools/perf/check-state-memory.sh "$GAME"` from the repository root with
GAME pointing to its .minecraft directory. The isolated JVMs use a mock mod list
for option checks and instrumentation for object sizing. They never attach to the game.
The checks exercise pinned bytecode and the rewrite helpers separately from a full mod load.

* **Block states.** In Java 21 with compressed references, a copy of the pinned
  StateHolder → BlockStateBase → BlockState field layout measured 96 bytes before
  and 64 after. Each distinct row costs 48 bytes. The weak per-thread cache compares
  by identity, including the offset function and instrument. It retains no mutable
  properties. Runs of 1, 2, 4 and 64 states saved −16, 8, 20 and 31.25 bytes per state.
  The six .7 censuses agree on 2,405,090 states for 51,697 blocks. Assuming one row
  per block gives (32 × 2,405,090 − 48 × 51,697) / 2²⁰ = **71.03 MiB**. Other mixins
  can change alignment. A 24-byte size reduction gives 52.68 MiB under the same
  sharing assumption. Neither estimate measures retained game heap or process memory.
  The scan of 444 installed .7 JARs and their embedded archives found two More Culling
  mixins reading canOcclude. Keep that field and the fields preceding it intact.
  Recheck access transformers, injected fields, reflection and accessors after updates.
  A changed constructor sequence, unexpected read or additional write skips the rewrite.
* **Baked models.** The actual allocator after Mixin transformation keeps the same
  fastutil identity map, per-state BitSets and growth behavior. Map plus backing arrays
  fell from 368 to 176 bytes at 0–4 entries and to 240 at 8. Sizes matched at 16, 32
  and 512 entries. Tests used distinct identity keys that all compare equal. The number
  of resident small maps remains unknown. Never multiply this delta by all block states.
* **Screens.** The pinned JAR matched packwiz. With the original handler lambdas linked,
  isolated registration loaded 160 classes versus 51, including 21 versus zero Oritech
  screen classes. Metaspace grew by about 1.51 MB versus 0.14 MB in two comparisons.
  Other paths may already load these classes in game. The harness checked all 37 keys
  in order and the original typed factories, including the narrower centrifuge handler.
  Two passes through the wrappers linked all 20 factories and the same 21 screen classes.
  Metaspace then exceeded the initial control by roughly 39 kB. This replay replaces
  registry writes and stops before GUI construction. The saving is temporary.

## Before enabling anything

Wait for the #3750 operator and stability clearance. Use the same manifest, gameplay
route, active packs, camera, heap, window and settings. Check each trial separately
against Compact Auto, then measure the combination independently. Confirm the actual
transform with diagnostic evidence outside timed runs. Repeat alive visits, reload
and reconnect. Separate remote play and integrated play.

Check redstone, suffocation, view blocking, emissive and post effects, flower offsets,
break particles, note sounds and replacement. Check occlusion with More Culling,
multipart fences and furniture in motion. Compare first and repeat opens of every
machine, including the centrifuge. Reject any content difference, first-use hitch,
worse frame-time tails, reduced FPS or increase in steady process memory. Use physical
footprint for the 6,000,000,000-byte Mac target. Windows still needs direct validation.
