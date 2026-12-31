#!/bin/bash
# Run from the checkout with Java 21, the local NeoForge dev artifacts and the Rust cache.
# The optional path retains the exact tick trace. Run the GameTests separately in the serial queue.
set -eu
ROOT=$(pwd)
W=$(mktemp -d)
trap 'rm -rf "$W"' EXIT
TRACE=${1:-"$W/trace.csv"}
case "$TRACE" in /*) ;; *) TRACE="$ROOT/$TRACE" ;; esac
M=mods/manifold/src/main/java/io/github/stainlessstasis/manifold/rules
O=mods/oritech/common/src/main/java/rearth/oritech
R=libs/exile-rules/src/main/java/com/cybersicilian/exile/rules
C=mods/exile-core/src/main/java/com/cybersicilian/exile_core
D=mods/exile-core/build/moddev
T=tools/multiblocks
N=$ROOT/$D/artifacts/neoforge-21.1.267.jar
CACHE=${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1
A=$(find "$CACHE/org.jetbrains/annotations/26.0.2" -name 'annotations-26.0.2.jar' | head -1)
CP="$N:$A:$(paste -sd: "$D/gameTestServerLegacyClasspath.txt")"
javac --release 21 -proc:none -processorpath "" -cp "$CP" -d "$W" \
    "$C/wiring/PowerTransfer.java" "$C/multiblock/panel/PanelTopology.java" "$C/multiblock/panel/PanelPages.java" \
    "$R/units/EnergyUnits.java" "$R/units/LaserPower.java" "$R"/wiring/{ChargeSignal,SignalValue,SignalProgram}.java \
    "$R"/multiblock/{BlockInfo,BlockLookup,BlockMatcher,MultiblockPattern,MultiblockMatch,Facing,AddonKind}.java \
    "$R/multiblock/form/InterfacePlan.java" "$O/util/EnergyUnits.java" "$O/api/laser/BeamEnergy.java" \
    "$M"/{FactoryBelt,FactoryLine,PowerUnits}.java "$T"/{InterfaceParity,FrameChecks,SignalChecks}.java
(
    cd "$W"
    java -cp "$W:$CP" com.cybersicilian.exile_core.multiblock.panel.FrameChecks \
        "$ROOT/mods/exile-core/src/main/resources/data/exile_core/exile/interface_frames.json"
    java -cp "$W:$CP" SignalChecks
    java -cp "$W:$CP" InterfaceParity "$TRACE"
)
wc -l "$TRACE"
EXILE_INTERFACE_JAVA_TRACE="$TRACE" cargo test --locked --offline --manifest-path libs/exile-sim/rules/Cargo.toml -j2 --test interface_parity
