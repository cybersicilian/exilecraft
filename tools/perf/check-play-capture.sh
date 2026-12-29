#!/usr/bin/env bash
# Java 21 offline fixture. Supply an installed game directory for the pinned Iris API.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
dev="$PWD/mods/exile-core/build/moddev"
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core/client/perf
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt"):$PWD/mods/exile-core/build/classes/java/main"
for jar in "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/org.lwjgl/lwjgl-glfw/3.3.3/*/lwjgl-glfw-3.3.3.jar \
    "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar "$game"/mods/iris-neoforge-*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
javac -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/{CompactPacing,FrameWatch,FrameEvents,ClientFrameTrace,StateOccupancy,StateSlots,PlayCapture,PlayRequest,PlayFrames,PlayRecorder,WindowsMemory,WindowsTrial}.java "$core"/../../net/{TrialSample,TrialInbox}.java \
    tools/perf/{CheckPlayCapture,CheckWindowsMemory,CheckTrial,TrialInboxCheck}.java
cd "$out"
java -XX:ActiveProcessorCount=2 -Xmx192m -ea -cp "$out:$cp" com.cybersicilian.exile_core.client.perf.CheckPlayCapture
