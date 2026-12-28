# Compact memory at the title screen and after disconnecting

[Issue #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Launcher controls](launcher-optimizations.md) · [Play measurements](play-measurements.md)

The first 50 seconds of the .7 Compact visit had a median physical footprint of 9.455 GB. During the 34 samples on the title screen before connecting it was already 8.511 GB. These are decimal GB on the 128 GiB M5 Max. Only a matched .8 client measurement can establish progress toward 6,000,000,000 bytes.

## Idle heap

**Return idle memory** is automatic in Compact. The game keeps its 4 GiB cap. One opportunity opens after four uninterrupted seconds on the title screen or multiplayer list, without an overlay, connection or integrated server. Playing in a world arms the next opportunity. Leaving the menu cancels the window. A collection already in progress can finish.

On HotSpot G1 with concurrent periodic collection and stock settings, a daemon temporarily sets minimum and maximum free heap ratios to 3 and 6 percent and the idle period to two seconds. This allows G1 to finish a mixed collection and to uncommit free regions during remark. It stops on a concurrent collection count change, cancellation or 6.5 seconds. It restores the three settings in reverse order if their values are still ours. There is no explicit full collection. Other collectors and custom values are left alone. Disable with `-Dexilecraft.optimize.menuHeap=false` if menu pauses or the cost of growing again outweigh the benefit. Compare startup, first login and rejoin separately. A lower heap cap remains a separate, manual experiment.

### Offline physical measurement

Eight fresh processes used the Minecraft Java 21.0.13.1 runtime on this Mac. Two on/off/off/on blocks used four visible processors, a 512 MiB initial heap and a 4,096 MiB maximum. This fixture touches byte arrays, keeps 3,365 MiB, drops a temporary batch after reaching 3,790 MiB, makes 384 temporary class loaders eligible for collection and refills to 3,674 MiB. It checks the cap, surviving data and restoration of the VM settings. The object layout and allocation schedule differ from the game.

| Median of four per setting | Off | On |
|---|---:|---:|
| Process footprint before idle, MiB | 4190.82 | 4210.71 |
| Process footprint at idle, MiB | 4190.86 | 3944.30 |
| Process footprint after refill, MiB | 4208.30 | 4069.88 |
| Refill time, ms | 87.85 | 68.65 |

The idle difference was 246.56 MiB and the refill difference was 138.42 MiB. A prior 6/10 percent trial gave about 110 MiB less at idle in two pairs. The full-size fixture with the tighter policy recorded individual periodic young pauses up to 87 ms. Refill times varied from 24.6 to 140 ms. Do not infer gameplay speed, predict a live memory saving, or assume all class metadata can be unloaded. The isolated mixin and class checks use Java 21 and the populated NeoForge, Curios, Ponder, Sodium and Exile Core caches.

```sh
~/.local/bin/agent-check -- bash tools/perf/check-menu-memory.sh
# macOS only. Set MENU_JAVA to the actual java binary, without a wrapper.
MENU_JAVA="$JAVA_HOME/bin/java" ~/.local/bin/agent-check --gib 6 -- bash tools/perf/check-menu-memory.sh --physical
```

## World-only work

**Load world cues on demand** (`worldCues`) is on in both profiles. Keep all seven packet handlers ready before login. Resolve interaction cues, block readouts, crafting, handoffs, speech and dialogue only on demand. Keep the original translucent drawing order. Logout drops active queues, folding state and shudder time. The isolated class-load log checks that binding alone loads none of the six classes, sending crafting cues loads the expected renderer, and two queue resets succeed. Other mods or screens may also refer to those classes. Check each first cue, a document, a dialogue and switching worlds in game.

**Limit spare terrain buffers** (`spareBuffers`) is automatic in Compact for Sodium 0.8.13+mc1.21.1. After upload batches retain up to 12 MiB from its eight detached buffers. Drop the largest first. Drain that free list when deleting render regions at renderer shutdown. Active mesh data and the allocator's growth rules are untouched. The check applies both mixins to the pinned classes and exercises 1,024 sparse array cases. Measure GPU allocations, buffer recreation, frame pacing during traversal and residual memory on exit separately.

**Repeated animation frames** stays opt-in. The extended [strip replay](shared-client-memory.md) checks each timed frame in the bundled fluids. No sprite, recipe, registry entry or gameplay feature was removed by these controls. Check resource overrides, first draws, reloads and shaders before changing experimental defaults.

## Acceptance

Run the combined client through the [matched route](play-measurements.md). Record at least 15 seconds at title and after disconnect, including memory before and after the idle window. Compare first input, fast reconnect, two living visits, five minutes of play, reload peaks, GC pauses, frame times and system paging. The final 8 GB Windows check is still outstanding.
