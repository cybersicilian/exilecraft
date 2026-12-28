# Compact heap reductions for Nightly .7

[Memory work #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Combined build #3726](https://github.com/cybersicilian/exilecraft/issues/3726) · 27 December 2026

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

## Java 21 offline results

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
* Compact stages declared direct archives of at least 512 KiB. The limits are 64 successful
  copies, 128 MiB attempted and at least 256 MiB free at each copy. The .6 test staged 37 files
  totaling 80.18 MiB. Fresh temporary directories avoid reuse of stale binaries. Java removes
  the files on normal exit. A hard kill may leave temporary files. Unavailable storage and the
  JVM option `-Dexilecraft.keepNestedArchives=true` use ordinary discovery.
* PathPackResources suppliers reopen the original namespace root plus the existing model path
  only if it round-trips to the listed file. The actual resource selection and metadata stay intact.
* The Decocraft 3.0.11 client loader skips just BBModelParts.Texture.source. No direct readers
  appeared in 666 installed and nested archives. Audit uses again before expanding the version gate.
* Standard keeps normal archive opening, model suppliers and Decocraft parsing. No heap increase,
  server patch, content removal or change to user settings is required.

## Repeat the archive check

From the checkout with Java 21, set GAME to the absolute path of the managed instance's .minecraft directory. Use the
existing NeoForge 21.1.267 development classpath. Run the two JVMs sequentially under the local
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
  java -Xmx1g --add-opens java.base/java.lang.invoke=ALL-UNNAMED -cp "$cp" \
    -Dexilecraft.compact="$1" CheckCompactArchives "$GAME" "$@"
}
stock=$(check_archives false)
echo "$stock"
check_archives true "${stock##*hash=}"
```

The .6 lookup digest was `320a1343842fdbad14826cd660c9a47cce7cb03642e441195b7d3b814b6e54cb`.
Standard, Compact, Compact opt-out and inaccessible temporary storage matched. Only Compact with
working storage staged files. Normal process exit left the test temp directory empty.

## Combined build checks

Rebuild both exile-earlywindow and exile-core. Check the Compact startup line
`Compact prepared N file-backed nested archives` with N positive. Check logs for mod discovery,
class and resource errors. Verify Decocraft furniture, collision and appearance, external model
overrides, reload, join, container use, travel and rejoin in the same process. Match resolution,
DH state, route and Java heap. Compare pause time, full collections, frame stalls, heap after GC
and process physical usage. Confirm OS, graphics and paging headroom on 8 GB Windows before
making Compact automatic there.
