# Compact class loading and large textures

[Memory #3709](https://github.com/cybersicilian/exilecraft/issues/3709) · [Matched play](play-measurements.md) · [Nightly #3750](https://github.com/cybersicilian/exilecraft/issues/3750)

Use a separate private diagnostic to decide whether an asset is still in Minecraft’s texture
manager or a launcher feature actually loads classes. Keep the timing runs clean. These
options add logging and work on the render thread. They provide no process RAM delta.

## Offline check

Use JDK 21, Python 3.11+, the populated ModDev cache, a private .minecraft from an
installed release with Iris and 3D Skin Layers, and its expected client manifest SHA-256.

```sh
python3 -B tools/perf/test_residency.py
~/.local/bin/agent-check --gib 1 -- bash tools/perf/check-residency.sh "$GAME" "$BUILD"
```

The fixture checks the bytecode of the pinned two-argument TextureManager.getTexture.
It reads byPath with Map.getOrDefault. The one-argument method could create, load and
register a texture, invalidating the measurement. The fixture uses synthetic rows,
an installed skin class without initialization, the normal JFR settings and no game.

## Operator procedure

1. Wait for stability clearance and an exclusive slot from the .8 operator. Use a fresh
   isolated Compact instance. Leave the launcher, public server, saves and managed
   settings alone. Run the command below before launch. It checks the expected index
   digest and the relevant pinned JARs. Pass each output line as one literal JVM
   option in the operator’s private diagnostic launch. Use the game directory as the
   working directory. Keep the class log local because JVM sources can contain private
   filesystem paths. Do not upload or copy it into a support report.

```sh
python3 -B tools/perf/residency.py "$GAME" "$BUILD"
```

2. Use the existing single recorder with frame and state events. The second option
   sets exilecraft.diagnostic.textureKeys. It has no default. Without that property,
   Compact mode and an active frame/state recording together, no texture probe runs.
   An invalid list or a lookup failure disables that probe without stopping frame timing.
   Never run another observer or force collection. Avoid unrelated resource packs.
3. Visit title, enter the world, use the Ledger, look through a scope and vehicle sights,
   leave the vehicle, encounter a boss, move away, reload, disconnect and rejoin.
   Record the times of those actions. Separate a remote visit from integrated world
   evidence. A flat test route alone may never load any target.
4. After normal exit and recording closure, preserve the evidence directory and use
   the same game files before changing parked features. The analyst runs this command
   outside timed play. Remove both JVM options for every comparison run.

```sh
python3 -B tools/perf/residency.py "$GAME" "$BUILD" --evidence "$EVIDENCE" > diagnostic.json
```

## Reading the report

Each exilecraft.CompactTextures event uses the existing once-per-second state sequence.
The catalog hash binds the status vector to sorted packaged keys. S means an exact
SimpleTexture, = another key with the same object, - no entry and ? an unverified type
(including fallback or custom implementations). Only S contributes to simpleByGroup.
The report separates Frontier base, glow and cracks from Superb Warfare overlays and
crosshairs. Missing samples or a different catalog invalidate the texture series.
A resource pack can change the actual dimensions. Packaged width × height × 4 only
describes potential RGBA8 base bytes. Manager membership proves neither GPU residency
nor exclusive ownership. Check callers, resource reload and first-use stalls before
retiring any texture. Keep existing damage-sheet eviction accounted for separately.

The class log starts at JVM boot. For each observed checkpoint the report counts
distinct binary names per direct pinned archive, grouped by launcher feature. It
skips shared, nested and unknown owners, counts unmatched events and leaves checkpoints
after the last log line unconfirmed. It cannot measure live unloading or attribute
metaspace bytes to a mod. Missing matches can mean an unsupported loader source.
Check aggregate class counts and metaspace in the existing recording as well.

Compare the same package with equal caps and settings before making recommendations.
Keep 3D Skin Layers on by default. Preserve JEI as the Ledger reader and Ponder
registration until an independent, avoidable live owner is established. Neither JAR
sizes nor a diagnostic run qualifies a setting for Auto.
