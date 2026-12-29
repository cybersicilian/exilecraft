#!/usr/bin/env bash
# Isolated JDK 21 test using pinned Minecraft, Iris and 3D Skin Layers. No client or GL context.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Provide a private instance with skins loaded}" && pwd -P)
build=${2:?Expected release manifest SHA-256}
dev=$PWD/mods/exile-core/build/moddev
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core/client/perf
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt"):$PWD/mods/exile-core/build/classes/java/main"
for jar in "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/org.lwjgl/lwjgl-glfw/3.3.3/*/lwjgl-glfw-3.3.3.jar \
    "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar "$game"/mods/{iris-neoforge-*,skinlayers3d-neoforge-*}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
export PYTHONPATH="$PWD/tools/perf"
python3 -B tools/perf/residency.py "$game" "$build" > "$out/args"
javac -J-XX:ActiveProcessorCount=1 -J-Xmx192m -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/{CompactPacing,FrameWatch,FrameEvents,ClientFrameTrace,StateOccupancy,StateSlots,PlayCapture,PlayRequest,PlayFrames,PlayRecorder,WindowsMemory,WindowsTrial}.java "$core"/../../net/{TrialSample,TrialInbox}.java \
    tools/perf/CheckTextureProbe.java
settings=$PWD/tools/perf/play.jfc
cd "$out"
java -ea -XX:ActiveProcessorCount=1 -Xmx192m @args -cp "$out:$cp" \
    com.cybersicilian.exile_core.client.perf.CheckTextureProbe "$settings" fixture.jfr
python3 -B - "$game" "$build" <<'PYTHON'
import sys
import json, subprocess
from pathlib import Path
from residency import EVENT, Recording, classes, inventory, jfr_bin, require, samples
active, catalog = inventory(Path(sys.argv[1]), sys.argv[2])
jfr = Path("fixture.jfr")
trace = Recording.read(jfr)
vm = trace.identity()
require([row[-1] for row in trace.events["runtime"]] == ["true", "true"], "Timing exclusion missing")
with Path(f"compact-classes-{vm.pid}.log").open() as f:
    counts = classes(f, active, vm.pid, vm.started, {})
require(counts["allObserved"].get("skins", 0) >= 1, "Expected the installed 3D skin class")
events = json.loads(subprocess.check_output([jfr_bin(), "print", "--json", "--events", EVENT, str(jfr)]))
rows = samples(trace, catalog, events["recording"]["events"])
require([r["scene"] for r in rows] == ["title","game"] and all(r["absent"] == len(catalog) for r in rows),
        "Unexpected fixture sample")
print("PASS pinned 3D skin class attribution and two synthetic states over", len(catalog), "texture keys")
PYTHON
