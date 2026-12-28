# Client heap reductions for Nightly .7 and later

[Memory work #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Combined build #3726](https://github.com/cybersicilian/exilecraft/issues/3726) · 27 December 2026

[Nightly .8](memory-budget.md#nightly-8-priority-for-both-clients) extends the expanded archive,
model path and Decocraft changes to Standard. The earlier comparisons below document the .7 baseline.

## Where the heap went

[Two .6 visits](memory-budget.md) left almost no room for new allocations under a 4 GiB heap cap.
The second recorded 823 MiB of byte arrays after collection. A later snapshot of that same process
showed about 343 MiB in 754 ZipFS byte channels under SecureJarHandler and JarJar. Each open of a
nested archive can put another copy of its decompressed JAR bytes into the Java heap. The 295,488
path-based model suppliers also retained filesystem objects and duplicate path components.
The registry's block-state ID map held most block states. Those identities are needed for gameplay.

These are aggregate first strong paths, with a 128 KiB reporting threshold. Shared objects can have
other owners. The private snapshot was deleted after analysis. Exclude its eight-second capture from
play measurements. See also [process and native memory](compact-memory.md).

## Which byte arrays Compact can shed

The earlier .6b JFR count was 823.3 MiB. Grouping the later sanitized paths by the field referencing
each byte array gives **759.55 MiB across 3,957,494 arrays** in reported groups. The 128 KiB cutoff
applied to each path group, including groups containing many small arrays. The difference from the
earlier count cannot be assigned exactly because the timestamps also differ.

| First owner observed | MiB | Action |
|---|---:|---|
| Nested archive channels | 342.66 | Replace duplicate heap copies with verified local files. Keep the archives available. |
| String backing arrays | 181.31 | Includes 52.33 MiB of resource paths and 12.03 MiB of Decocraft texture text. Only the proven unused texture field is skipped in .7. |
| ZipFS central directories | 102.25 | Keep for open resource and class lookups. |
| ZipFS entry names | 76.68 | Keep the filename index. Removing entries risks missing resources. |
| Unix path storage | 32.98 | Includes 31.46 MiB under model suppliers. .7 reconstructs eligible paths on demand. |
| Other reported owners | 23.67 | Includes ZIP, network, occlusion, chunk lighting and audio buffers. No blanket cache clearing. |

Of the nested archive channels, 471 lead to UnionFS embedded file metadata (220.60 MiB)
and 283 to ZipFS channels under JarJar (122.06 MiB). A separate 0.92 MiB byte channel
served an active looping sound. These are attribution figures, not guaranteed savings.

## After .7: prioritize the largest nested archives

The .7 package has 194 direct nested JARs. Expanding the file-backed set from 37 to 93 uses
94.20 MiB of temporary storage instead of 80.18 MiB. The policy caps attempted bytes at 128 MiB.
A bounded queue orders eligible archives by size before staging. This keeps late large files
from losing their slots to small files. NeoForge still discovers the mods in its original order.

| Isolated replay of .7 dependencies | Staged | Retained heap increase | Byte arrays within that increase |
|---|---:|---:|---:|
| Standard | 0 | 253.84 MiB | 213.57 MiB |
| Shipped .7 Compact | 37 | 62.08 MiB | 53.32 MiB |
| Expanded Compact | 93 | 34.06 MiB | 25.33 MiB |

The two Compact rows are medians of three separate Java 21 processes each. Timed staging took
1.82 s and 1.90 s respectively at the median with substantial variation. All 35,198 entries,
29,547 class entries and the multi-release lookup produced the original digest. The expanded
rule saves a further 28 MiB in this workload. The live game also uses native memory and OS
file cache. Measure its footprint, handle count and GC pauses after a combined build.

This replay used 112 more open file descriptors (369 versus 257). On Unix, if fewer than 1,024
descriptors remain before staging or the count is unavailable, the client keeps the old 512 KiB
minimum and 64-file limit. Windows uses the expanded limits. Confirm handle use, cleanup,
resource reloads, two joins and sustained play on the actual 8 GB target.

## Java 21 offline results for .7

| Isolated workload | Original heap | Compact heap | Content check |
| --- | ---: | ---: | --- |
| FML opened 194 direct nested JARs from .6 | 253.97 MiB | 62.34 MiB | Same 35,198 entries, including 29,547 classes and one multi-release selection |
| Model listing, 34,901 UnionFS and 122,840 generated models | 83.03 MiB | 28.94 MiB | Identical ordered IDs and 43,351,445 bytes. Pack priority, re-open after edit and missing-file behavior passed |
| All 635 registered Decocraft models with string deduplication | 73.10 MiB | 61.37 MiB | Identical parsed graph excluding the 3,303 unused image source strings |

These are post-GC heap deltas in separate test JVMs. Live physical footprint, file cache, native and
graphics budgets and frame stalls need a new measurement. No 8 GB acceptance claim.

## Implementation and limits

* The early-window service JAR supplies an IDependencyLocator one priority above FML 4.0.45.
  JarJarFileSystems 0.4.1 reuses an open filesystem by URI. The service gives it an identical
  file-backed copy and registers the resulting URI for round trips. The backing path changes,
  while FML still owns parent association, dependency selection and verification. It never adds
  a mod to the discovery pipeline. Retest this behavior on loader upgrades.
* Both production client profiles stage declared direct archives of at least 128 KiB when expanded. The limits are 96
  candidates, 128 MiB attempted and at least 256 MiB free at each copy. The .6 test staged 37 files
  totaling 80.18 MiB. Fresh temporary directories avoid reuse of stale binaries. Java removes
  the files on normal exit. A hard kill may leave temporary files. Unavailable storage and the
  JVM option `-Dexilecraft.keepNestedArchives=true` use ordinary discovery.
* PathPackResources suppliers reopen the original namespace root plus the existing model path
  only if it round-trips to the listed file. The actual resource selection and metadata stay intact.
* The Decocraft 3.0.11 client loader skips just BBModelParts.Texture.source. No direct readers
  appeared in 666 installed and nested archives. Audit uses again before expanding the version gate.
* In .8 the dependency locator checks FML distribution and production status before staging.
  Dedicated servers and development launches keep the original archive strategy.

## Repeat the archive check

From the checkout with Java 21, set GAME to the absolute path of the managed instance's .minecraft directory. Use the
existing NeoForge 21.1.267 development classpath. Run the JVMs sequentially under the local
agent-check wrapper when installed. The test uses NeoForge's real nested archive opener and
SecureJarHandler with stand-ins for the parent mod and the pipeline receiving the opened jar.
The full loader still needs a boot test.

```bash
set -eu
tmp=$(mktemp -d)
cp="$tmp:$PWD/mods/exile-earlywindow/src/main/resources:$(paste -sd: mods/exile-core/build/moddev/gameTestServerLegacyClasspath.txt)"
javac -proc:none --release 21 -cp "$cp" -d "$tmp" tools/perf/CheckCompactArchives.java \
  mods/exile-earlywindow/src/main/java/com/cybersicilian/exile_earlywindow/CompactArchives.java
cd "$tmp"
check_archives() {
  local compact=$1 keep=$2
  shift 2
  java -Xmx1g --add-opens java.base/java.lang.invoke=ALL-UNNAMED -cp "$cp" \
    -Dexilecraft.compact="$compact" -Dexilecraft.keepNestedArchives="$keep" CheckCompactArchives "$GAME" "$@"
}
stock=$(check_archives false true false)
echo "$stock"
check_archives false false true "${stock##*hash=}"
check_archives true false true "${stock##*hash=}"
```

The .6 lookup digest was `320a1343842fdbad14826cd660c9a47cce7cb03642e441195b7d3b814b6e54cb`.
The .7 inventory produced the same digest in both profiles. Opt-out, unavailable storage,
`-Dfixture.dist=DEDICATED_SERVER` and `-Dfixture.production=false` each staged zero files.
The fixture supplies FML's launch flags in an isolated JVM. Normal exit left the test temp directory empty.

For a byte-array count add `-DmeasureArrays=true` to the test JVM, with a writable temporary
directory. JFR counts objects after collection inside this test process. The fourth argument
can require an exact staged count after the expected digest. For the .7 fixture, expect 93
with expanded limits, 37 under the Unix limit and zero for opt-out, non-production, server or failed staging.
Run the unavailable-storage control without the JFR option since JFR itself needs temporary space.

## Combined build checks

Rebuild both exile-earlywindow and exile-core. Check both profiles for the startup line
`Client prepared N file-backed nested archives` with N positive. Check logs for mod discovery,
class and resource errors. Verify Decocraft furniture, collision and appearance, external model
overrides, reload, join, container use, travel and rejoin in the same process. Match resolution,
DH state, route and Java heap. Compare pause time, full collections, frame stalls, heap after GC
and process physical usage. Confirm OS, graphics and paging headroom on 8 GB Windows before
making Compact automatic there.
