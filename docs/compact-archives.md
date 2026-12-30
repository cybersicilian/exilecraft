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

## One archive channel per copy

**File-backed mods** in both .8 clients now opens each selected nested JAR
once for staging. SecureJarHandler 3.0.8 routes a UnionFS entry through
ZipFS's in-memory byte channel. On this loader, opening a stream and calling
`Files.mismatch` twice inflated the archive three times. The 24.45 MiB Create
Aeronautics dependency alone allocated about 49 MiB per open in a Java 21
probe. Simulated and Sable followed the same pattern.

The locator now rewinds the same channel to check the staged file and its
published URI separately against the exact bytes it copied. Two 32 KiB
buffers serve the entire scan. The copy must match the declared size and
both comparisons must reach EOF together. A change of file type, size,
modification time or file key during staging prevents registration under
the original lookup key. Staging uses one snapshot, so it cannot detect
a replacement invisible to the filesystem's metadata. Keep mod files
unchanged during startup. No shared archive paths or stale files are used.
Of the first 93 staged entries, 16 are duplicate copies by filename and
digest. Their parent lookups, paths and cleanup remain independent.

| Platform or available Unix descriptors | Minimum entry | Maximum entries | Staged on the .7 input |
|---|---:|---:|---:|
| Windows or at least 2,048 spare | 64 KiB | 128 | 128 |
| 1,024 to 2,047 spare | 128 KiB | 96 | 93 |
| Below 1,024 or unknown on Unix | 512 KiB | 64 | 37 |

The highest tier uses 97.53 MiB of temporary storage on these inputs,
up from 94.20 MiB. Both the 128 MiB total attempt limit and the 256 MiB
minimum free space check at each copy remain. Set
`-Dexilecraft.optimize.archives=false` to bypass staging. The legacy
`-Dexilecraft.keepNestedArchives=true` also works.

On the Mac, the real FML opener and SecureJarHandler resolved all 194 archives.
Both profiles matched the previous digest for 35,198 entries including 29,547
classes and one multi-release selection. Each row uses a fresh Java 21 process
with a 256 MiB heap and Serial GC compacting at every full collection. The
first two rows use the locator at `b64105398`. The middle tier used a soft
descriptor limit of 1,800 and the lowest tier used 960. Staging allocation counts bytes allocated on the
discovery thread only. Retained heap measures the increase after collection
for discovery **and** reading all entries.

| Profile and plan | Files staged | Allocated during staging, MiB | Retained heap, MiB | Open descriptors |
|---|---:|---:|---:|---:|
| Normal, previous | 93 | 594.580 | 34.34 | 368 |
| Compact, previous | 93 | 594.582 | 34.34 | 368 |
| Normal, middle | 93 | 205.765 | 34.34 | 368 |
| Compact, lowest | 37 | 174.752 | 62.29 | 256 |
| Normal, highest | 128 | 214.223 | 27.77 | 438 |
| Compact, highest | 128 | 214.223 | 27.76 | 438 |

The middle tier isolates the cost of reopening the archive. The additional
35 files in the highest tier explain the retained heap reduction and the 70
extra descriptors. Normal JVM exit emptied the isolated staging directory.
These measurements do not establish a change in whole-process RAM or startup
time. Check Windows handles, temporary storage, peak footprint and two joins
with the combined client before drawing an 8 GB conclusion.

## Earlier comparison of 37 and 93 staged archives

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

The earlier replay used 112 more open file descriptors (369 versus 257). On Unix, if fewer than 1,024
descriptors remain before staging or the count is unavailable, the client keeps the old 512 KiB
minimum and 64-file limit. The new Windows plan is described above. Confirm handle use, cleanup,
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
* Both production client profiles use the [descriptor tiers](#one-archive-channel-per-copy) above.
  The .6 test staged 37 files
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
javac -proc:none -sourcepath '' --release 21 -cp "$cp" -d "$tmp" tools/perf/{CheckCompactArchives,CheckArchiveCopy}.java \
  mods/exile-earlywindow/src/main/java/com/cybersicilian/exile_earlywindow/CompactArchives.java
cd "$tmp"
java -ea -Xmx128m --add-opens java.base/java.lang.invoke=ALL-UNNAMED -cp "$cp" \
  com.cybersicilian.exile_earlywindow.CheckArchiveCopy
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
can require an exact staged count after the expected digest. For the .7 fixture, expect
128, 93 or 37 according to the descriptor tiers, or zero for opt-out, non-production,
server or failed staging. To reproduce the staging table, use
`-Xmx256m -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1`
for the staged cases only. Keep the larger heap for stock and use a fresh JVM per profile.
On Unix, run the middle and low cases in separate subshells with soft descriptor limits of
1,800 or 960 and `-XX:-MaxFDLimit`. The fixture also tests gate boundaries and short,
extra and changed bytes at buffer boundaries.
Run the unavailable-storage control without the JFR option since JFR itself needs temporary space.

## Read-Only Archive Indexes

The private #3709 replay uses the published .8 files for the 418 active
Light paths. The pilot itself shared 426 of 435 jar hashes with the
publication. The replay verified each input and took the nine changed
jars from the published package. It omits the 17 parked paths and treats
nested archives as ordinary entries. This measures a different cost from
[staging nested archives](#one-archive-channel-per-copy).

The 693,320 ZIP entries include 42,353,460 filename bytes. The original
Java 21 filesystem stores an absolute byte array per name as well as
the original ZIP directory. It builds a linked hash map of nodes and
also maintains sibling and child links for directory enumeration.

Two private alternatives leave the original validation and ZIP directory
intact. The first uses a flat hash table over the same nodes. The second
indexes file names by their original directory offsets. It checks the full
requested name after matching the hash. Directories, including implicit
parents, keep their names. An ordered sequence of child indexes preserves
listing order. The lookup creates a file node when needed. Directory
iteration reconstructs child links for the requested folder. The existing
filesystem still handles reading, decoding and attribute queries.

### Preserving Class and Model Access

Both experiments indexed 405 jars. Thirteen containing fewer than 32
nodes kept the original index. All 694,016 eligible lookups matched
the original node's name, hash, position and directory status in the
offset check. Across all mounts the two alternatives and control
produced one SHA-256 digest, starting `f1cb2b8bbc6a`, over names in walk
order, file sizes, directory flags, sampled channel tails and every
decompressed file. This covered 55,767 directories and 638,527 files
including 138,149 class files and 138,610 model JSON files. Each pass
read 2,794,626,026 content bytes.

The offset test also exercised four simultaneous readers with directory
filters, versioned entries, UTF-8 paths, hash collisions, missing files,
empty directories and rejected writes. A writable filesystem and a
noncanonical filename both kept their original index. This experiment
uses the JDK's original parsing and entry validation throughout.

### Measuring the Loader

The second check keeps 418 mounts open together through the real
SecureJarHandler 3.0.8 UnionFileSystemProvider, one archive per union.
Each fresh JVM first exercises all three policies on the same twelve jars.
The private adapter changes only its own new ZipFS mounts, before the test
issues its first query. All three cases mark the private views read-only.
The comparison uses Microsoft's Java 21.0.13.1 on macOS, G1, C1, one active
processor and string deduplication. Mount, walk and lookup timing is
main-thread CPU. Neither the GC requests nor the physical sampler runs
inside those timed steps.

With a 96 MiB initial heap and a 480 MiB maximum, run control, flat,
offset, then the same sequence backwards. The table shows the two-run
mean **increase** from each JVM's warmed baseline after collection. The
final sample follows the full traversal and repeated lookups. Physical
memory uses the median of five Mac process footprint samples at each
point. Figures are MiB.

| Index | Mounted Heap | Final Heap | Final Committed Heap | Final Physical |
|---|---:|---:|---:|---:|
| Original | 200.67 | 200.75 | 309.00 | 369.40 |
| Flat | 174.89 | 174.94 | 288.50 | 349.68 |
| Offsets | 110.56 | 110.61 | 173.00 | 229.18 |

Offset indexing saved **90.13 MiB of retained heap** after use in each
pair. Whole-process growth fell by 141.02 and 139.42 MiB alongside 135
and 137 MiB less heap commitment. The smaller flat change had inconsistent
physical results, 47.86 MiB less in one pair and 8.42 MiB more in the other.

With the initial and maximum heap both fixed at 480 MiB, run control,
offset, offset, control. Retained heap growth after the traversal was
89.96 and 89.76 MiB lower. The physical difference contracted from
74.13 and 66.13 MiB after mounting to **29.41 and 23.64 MiB after use**.
The remaining heap margin can accommodate allocations within already
committed space. It does not establish a safe reduction in the heap cap.

There is a cost at reload. In the variable heap runs, mount CPU rose
from 538–543 to 687–850 ms with offsets. Walking all 694,294 nodes and
building the query sample took 3.65–3.68 s versus 3.04–3.11 s. That walk
allocated another 103.65 MiB cumulatively. Each test also shuffled every
fifth eligible model or class, yielding 55,352 paths. Median existence
checks took 111–131 ms per pass versus 108–109 ms. Hits allocated another
2.11 MiB per pass. Regular-file checks went the other way at 135–147 ms
versus 149–162 ms. These timings use nine passes after four warm passes.
The fixed-heap runs did not show a consistent traversal slowdown. The
host was busy. There is no FPS measurement.

**Keep both alternatives private.** SecureJarHandler presents a read-only
union but the underlying ZipFS can be writable. The disposable adapter
uses private JDK fields and the observed locking behavior of iteratorOf.
It covers only the map calls the pinned read-only filesystem uses after
initialization. It does not implement a general LinkedHashMap. Never add
this harness to a game launch. A production patch needs an explicit
read-only boundary before sharing a mount, a supported lookup and listing
interface and fallback on unrecognized versions. Confirm JarJar,
overlays, multi-release selection, signed entries and normal channel and
file lifecycle through the full loader. After #3750 verify model reloads,
process footprint, GC and frame times on both profiles, then check
Windows file handling and paging on the 8 GB target.

Local evidence and trial sources are in work/zipindex/evidence.zip.
In a fresh extraction run `python3 -B review.py bench.log fixed.log` and
`python3 -B sizes_report.py`. REPLAY describes the pinned inputs and
sequential runs. No game binaries are included. This changes the cost
of finding resources. It leaves model contents and class loading order
untouched in the design. Do not subtract the isolated results from the
Mac gameplay baseline.

## Combined build checks

Rebuild both exile-earlywindow and exile-core. Check both profiles for the startup line
`Client prepared N file-backed nested archives` with N positive. Check logs for mod discovery,
class and resource errors. Verify Decocraft furniture, collision and appearance, external model
overrides, reload, join, container use, travel and rejoin in the same process. Match resolution,
DH state, route and Java heap. Compare pause time, full collections, frame stalls, heap after GC
and process physical usage. Confirm OS, graphics and paging headroom on 8 GB Windows before
making Compact automatic there.
