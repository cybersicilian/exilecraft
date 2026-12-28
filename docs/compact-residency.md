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

## Compare the Ledger, reticles and vehicle exit

Use `--windows actions.json` together with `--evidence` on the existing private recording.
Mark quiet intervals before and after opening Ledger search, aiming, leaving a vehicle,
moving away from a boss, resource reload and reconnect. Record epoch milliseconds and
the visit number. The example times are placeholders. Use separate recordings for
integrated and remote worlds. Visit 0 is the title screen.

```json
{"world":"remote","intervals":[
  {"phase":"beforeScope","visit":1,"startMs":1800000000000,"endMs":1800000005000},
  {"phase":"aim","visit":1,"startMs":1800000007000,"endMs":1800000012000},
  {"phase":"afterExit","visit":1,"startMs":1800000020000,"endMs":1800000025000}
]}
```

Use at least two samples per interval. Exclude the transition itself. The tool checks
focus, life, world, visit and coverage. The operator identifies the action. Inspect the
reported scenes to catch a menu covering the game. `actionWindows` lists exact simple
texture keys present at every sample, largest packaged base first. `added` and `gone`
require consistent absence in one interval and presence in the other. `alsoInPrevious`
compares the two adjacent windows, without assuming uninterrupted ownership or object
identity. Aliases, fallback types and changes within a window are uncertain. Compare
`classNamesByFeature.through.action.<phase>` through the last texture sample with the
same window's JVM statistics. Post-GC values remain null without a collection.

### What the .7 files establish

On the `5724fe596b2b` input the 90 large keys had 90 distinct dimensions-plus-RGBA
digests. No exact duplicate was found among those images. The 18 Superb Warfare
overlays and ten crosshairs represent 164,525,184 base RGBA bytes if all decoded.
Only a 400 × 5 region of the 2048 × 2048 `bomb_scope_pitch.png` has nonzero alpha.
AircraftHud, KirovHud and OldAircraftHud use the full coordinate system with pitch
and roll. Check alignment during movement and whether that key persists after exit
before changing its storage. Do not count transparent pixels as process savings.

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
