# Compact memory experiments

28 December 2026 · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Release checks](play-measurements.md)

## Inactive cloud buffers

To test, add `-Dexilecraft.experiment.cloud=true` to a Compact client with
`-Dexilecraft.compact=true`. Removing the experimental property restores normal retention.
Standard ignores it. No launcher defaults, saves, protocol or server files change.

A cloud mesh with no vertices releases its previous buffer on upload. An unused cloud deck
releases its vertex buffer after five seconds of inactivity, checked when rendering resumes.
A return before the deadline cancels retirement. Dimension changes and retirement invalidate
draw keys so returning to a layer rebuilds its geometry. Logout still releases both buffers
and timing queries. Rebuilding can cost frame time, particularly at the edge of a cloud.

## What the test measured

Run `~/.local/bin/agent-check --gib 1.7 -- bash tools/perf/cloud/check.sh "$(mktemp -d)"`
on macOS with Java 21, local ModDev caches and compiled Core and Wilderness classes.
Use a quiet window outside game measurements. The check opens only a hidden GL context.
The shader, player route and dimension event dispatcher are outside this test. It uses
the real mesh builders, DeckBuffer and Minecraft VertexBuffer, a test clock for idle calls,
and a fixed weather and coverage input. It reads back the uploaded bytes and checks GL
buffer lifetime through a short absence, a long absence, an empty upload, return and logout.

M5 Max, OpenGL 4.1 Metal 91.7. A Standard process with the switch set kept both buffers.
Eight fresh Compact JVMs ran off/on/on/off twice. Each pre-touched a 192 MiB heap,
warmed up four times, then sampled the median of five macOS physical footprint readings
per phase. For each pair the table gives the drop from both meshes resident in the enabled
process minus the same drop in the disabled process, in **bytes**. Positive values mean
more memory returned. Mesh sizes were 458,752 bytes for the sea and 325,248 for the
underside. Closing the two GL objects retired 784,000 bytes of vertex storage.

| Phase | Pair 1 | Pair 2 | Pair 3 | Pair 4 | Median |
|---|---:|---:|---:|---:|---:|
| Sea idle | 458752 | -2686976 | 458752 | 360448 | 409600 |
| Both idle | 7077888 | -1900544 | 786432 | 704536 | 745484 |
| Both rebuilt | 6275072 | -2686976 | 0 | -32768 | -16384 |
| Closed | 6275072 | -3145728 | 0 | -16360 | -8180 |

The spread exceeds the buffer sizes. The experiment demonstrates deletion, with no reliable
whole-game RAM estimate. Do not add the process and GL figures. No reduction applies to
an active deck. Before enabling by default, compare the same packaged Compact client off/on
on a route crossing the Overworld and Welkin. Include an absence of at least five seconds,
a short return, an empty region and reconnect. Check missing clouds, frame stalls, visual
parity and process memory. A flat route may never trigger the change.

## Other candidates

The eight Exo investigations used source baseline `184766d88` and the current .7 test inputs.
Earlier estimates are planning hypotheses. These checks give no additional process RAM credit.

| Candidate | Finding and next check |
|---|---|
| Block states | The .7 Compact census included 52 wall lanterns with 79,872 states. StateDefinition and NeoForge enumerate and retain the objects. Packed IDs cannot remove them while those references remain. Verify identity and remap compatibility before changing that contract. |
| Models | Nine Mobs of Mythology model files and nine animation files remain. The existing [AzureLib replay](memory-budget.md) retained 4.29 MiB combined. Trace first use, identity and reload before eviction. |
| Native pixels | All 64 modeled Compact frames of each Ichor strip were distinct. Independent compression round-tripped all tested interpolation steps. CPU buffer reuse needs fences for queued uploads and mip access. |
| Static GPU pages | This GL context did not advertise BPTC. Require proven binding, mip, gutter and UV safety, including the size of the remaining dynamic atlas, before BC7. |
| Class loading | Backpack registration and the storage mixin reference the screen. Check actual class loads before extracting a drawing helper that may add another loaded class. |
| Collections | Quark 4.1-489 already uses deferred empty maps through the pack mixin. No attributable population of nonempty gameplay maps has been measured. Preserve live map views and ordering. |
| Remote play | A two-page prototype using the combo recipes checked fallback, stale responses and invalidation. Existing JEI and recipe consumers still require the original data. A second cache alone would add memory. Keep the full protocol. |
