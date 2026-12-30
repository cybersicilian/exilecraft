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

## Public ZIP Interfaces

The second private #3709 prototype changes one mount site in the pinned
SecureJarHandler 3.0.8. The new code uses public Java APIs without
modifying the JDK, opening its ZIP module or changing any mod archive.
The original loader still needs its existing method-handle access.

The outer union still resolves overlays, filters and paths. After Java's
normal ZIP mount succeeds, the trial walks the mounted tree once, keeps
the order and timestamps, and stores each filename component in a single
string with offsets and parent indexes. Hash hits compare every component.
A subtree limit skips descendants when listing a directory. The original
filesystem closes only after the trial has constructed the replacement.
A ZipFile reads the entry data. The trial uses a read-only seekable byte
channel per opened file, like the original in-memory read path.

Only the exact 418 active inputs in the previous replay could participate.
The patch accepted 404 jars. Thirteen had fewer than 32 central directory
entries. Ars Nouveau 5.13.5 had six copies each of LICENSE.txt and
NOTICE.txt under META-INF. It retained the original path because the
number of distinct explicit entries did not match the archive. Nested
and other non-default filesystem paths, unlisted files and changed file
metadata do not qualify.

### Reducing Lookup Work

The first version parsed paths twice. It saved about 65 MiB of heap but
raised allocation for 55,352 successful existence checks from 25.64 MiB
to 61.13 MiB. The revised patch also changes the union's backing path
lookup. It attaches the normalized path's existing components to the
private mount and reuses the already formatted name. A directory child
gets a new array. On the pinned UnionPath, getName and getFileName write
to fresh arrays. The original component array is not changed.

The first version matched the full byte digest through the outer union.
The revised version passed an independent JarContents check across all
418 archives. All 16,911 per-archive package entries and 275 service
records matched. The test sampled a class in 403 jars, a model in 257
and a nested archive in 72. It compared selected resources and nested
entry counts. Six archives contained signature metadata. The experiment
does not establish signature verification in a running mod loader.

Additional fixture checks covered four simultaneous readers, overlay
priority, filtered directory enumeration, version-specific selection,
Unicode names, colliding hash codes, empty and implicit directories,
a direct buffer seek, rejected directory creation and two bypasses.
A jar outside the input list and one with a repeated path separator
kept their original mounts.

### Cost of the Public Interface

The final traversal matched the original loader's order and bytes for
638,527 files (2,794,626,026 bytes), including 138,149 classes and
138,610 model JSON files. All 55,767 directories matched. The content
digest starts with f1cb2b8bbc6ae7e3 and the metadata digest starts with
50ef72ad3941b990. Compare implicit directory timestamps relative to their
own mount. Every benchmark went from five to 423 descriptors and back.

Each row averages two fresh JVMs per policy after traversal. The process
columns are absolute macOS physical footprints in MiB. Heap is the
increase in used heap after collection relative to that JVM's warmup.

Heap limits | Stock heap | Trial heap | Stock process | Trial process
--- | ---: | ---: | ---: | ---:
96–480 MiB | 200.69 | 135.62 | 448.84 | 353.65
480 MiB fixed | 200.72 | 135.85 | 518.64 | 522.31

With flexible commitment the process used 93.77 and 96.63 MiB less.
Growth from each warmed baseline fell by 108.27 and 111.45 MiB because
the trial started about 15 MiB higher. With fixed commitment the process
used **2.27 and 5.06 MiB more**. Right after mounting the fixed-heap
trial was already 253–255 MiB higher than stock. The 65 MiB reduction
in retained heap did not reliably reduce physical memory.

The cost comes early. Building the additional index raised main-thread
mount CPU from 0.51–0.65 s to 2.31–2.49 s and cumulative allocation from
215 to 1,128 MiB. Traversal and sampling then took 1.84–2.00 s versus
2.79–4.17 s and allocated 1,399 versus 1,600 MiB. Existence checks on
55,352 prepared paths allocated 15.76 MiB versus 25.64 MiB. Regular
file checks allocated 19.85 versus 41.53 MiB. These are cumulative
allocations, not additional retained savings. The full scan need not
occur during a normal launch.

Keep the patch private. The next useful comparison would build the
compact index once per unchanged archive and measure cold and repeated
launches separately. Verify invalidation, file replacement, signed
reads and module loading through the real loader before considering
deployment. Compare frame times, reload, physical footprint and GC in
play after #3750. This experiment only changes how the loader finds
classes and models. It neither defers class initialization nor changes
baked geometry. Its savings overlap the earlier ZIP experiment.

Trial sources, checks and pinned input references are in
work/zippublic/evidence.zip. Run `python3 -B verify.py` in a fresh
extraction. REPLAY describes the isolated runs. No release defaults
or content changed.

## Reading Classes and Models

The #3709 replay compared two independent patches against unchanged
SecureJarHandler 3.0.8. Both matched the complete .8 Light input check
above, including all 638,527 files, 55,767 directories, ordering, sizes,
sampled seeks, metadata and content. JarContents returned the same
packages, services and sampled resources, including nested archives.
Neither patch changes which classes initialize or which models bake.

### Reusing an Archive Index

The first patch moves the stock filesystem walk out of the measured
launch. A private preparation step creates immutable directory images
for the same 404 archives. The other 14 keep their original mounts.
The images take 35,064,020 bytes. Preparation took 17.60 s of main
thread CPU under C1, including 14.93 s to hash 1,763,935,801 bytes.
This one-time cost is separate from all repeated mount timings below.

The fixture checks the image against an independent list of SHA-256
digests and matches the runtime, time zone and archive digest in the
verified image. It restores implicit directory times at mount. A missing,
empty or modified index fell back to the original provider. So did a
time zone change and a replacement archive with the same length and
modification time. The latter exposed its new content. Rebuilding its
index restored the optimized path.

The timed comparisons use normal JVM tiered compilation for **both**
arms. C1 alone imposed a large checksum cost. The client launcher does
not set that limit. Keep G1, one active processor and string deduplication
as in the earlier isolated probes. Each comparison runs stock, patch,
patch, stock in fresh JVMs. Each value below averages two JVMs at the
end of the read workload. Heap is used heap after collection and process
is absolute macOS physical footprint. All values are MiB.

Heap limits | Stock heap | Reused heap | Stock process | Reused process
--- | ---: | ---: | ---: | ---:
96–480 MiB | 202.87 | 137.62 | 532.09 | 452.07
480 MiB fixed | 202.79 | 137.79 | 572.97 | 571.11

Relative to each JVM's own warmup, the patch saved 65.12–65.48 MiB
of retained heap. After reading, the process used 75.56 and 84.48 MiB
less with flexible commitment. With fixed commitment it used 0.30 MiB
more in one pair and 4.02 MiB less in the other. The early fixed-heap
result of 59–60 MiB less immediately after mount did not persist.

Opening the archives allocated 161 MiB versus 215 MiB. Mount CPU rose
from 0.22–0.33 s to 1.51–1.75 s. Verifying 1,696,231,758 archive bytes
accounted for 1.21–1.40 s of each trial. Pack.java checks installed
copies during staging. That check cannot establish unchanged bytes at
each future launch. Keep independent verification in the comparison.
Second-pass reads also took more CPU in all four pairs.

### Changing Only the Read Channel

The second patch leaves all original mounts, paths and indexes in place.
It changes the one read call in UnionFileSystem.byteChannel after the
union selects a backing file. For a regular JDK ZipPath up to 64 MiB
opened for reading, the patch reads the stream into an array of the
declared size and checks the end of the stream. An in-memory seekable
channel owns that array. Other paths retain the original operation.
Tests covered stored, compressed and empty entries, rejected writes,
seeks, direct buffers, missing paths, closure, concurrent enumeration
and a plain-file fallback. The separate comparison never consults the
prepared directory images.

Each JVM sampled every fifth class or model JSON path, shuffled with a
fixed seed and read all 55,352 files twice using Files.readAllBytes.
Each pass returned the same 167,923,558 bytes and CRC32C. These are
synthetic reads, with no mod code execution. The full parity test
separately compared all decompressed bytes with SHA-256.

Across eight measured passes the change cut cumulative main-thread
allocation by 912.89–913.14 MiB per pass. In the second pass each pair
went from 1,459.75 to 546.70 MiB. That is **62.5% less allocation**.
Retained heap growth differed by at most 0.14 MiB. After both passes
physical memory ranged from 9.77 MiB lower to 9.66 MiB higher.
The fixed-heap pairs used more process memory and more read CPU on both
passes. Across all pairs first-pass CPU ranged from 0.91 to 2.19 s
for stock and 0.88 to 1.31 s for the trial. Second-pass CPU increased
in three of four pairs. Neither patch demonstrates a frame time gain.

### Decision for the Client

Keep both experiments private. Neither justifies a smaller heap cap.
The channel is independent of the directory format, but both changes
eliminate much of the same temporary allocation. Do not add the two
effects. Test the read change alone if actual resource reloads show GC
stalls from channel creation. Verify channel lifetime, signed reads and
nested file handling on the modular loader. Reusable images additionally
need trusted distribution of the digest list, invalidation and protection
against file replacement. Run matched reload, play and rejoin checks on
both profiles after #3750. The 6 GB goal still needs an OS measurement.

The private sources and measured logs are in work/zipreuse/evidence.zip.
Run `python3 -B verify.py` after extraction. REPLAY identifies the inputs,
preparation costs, paired test order and measurements. No production
code, launch flags, game resources or dependency versions changed.

## Combined build checks

Rebuild both exile-earlywindow and exile-core. Check both profiles for the startup line
`Client prepared N file-backed nested archives` with N positive. Check logs for mod discovery,
class and resource errors. Verify Decocraft furniture, collision and appearance, external model
overrides, reload, join, container use, travel and rejoin in the same process. Match resolution,
DH state, route and Java heap. Compare pause time, full collections, frame stalls, heap after GC
and process physical usage. Confirm OS, graphics and paging headroom on 8 GB Windows before
making Compact automatic there.
