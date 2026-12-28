#!/usr/bin/env bash
# Offline Java 21. Transform and test Punchy 3.2c without launching Minecraft.
set -euo pipefail
params=("${2:-65536}")
if [[ -n "${3:-}" ]]; then params+=("$(cd "$(dirname "$3")" && pwd)/$(basename "$3")"); fi
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/punchy-3.2c-*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
# Use only these client mixins. The live plugin needs NeoForge discovery, unavailable here.
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json > "$out/punchy.json" <<'PYTHON'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
name = "punchy.CompactTuningMixin"
if config["client"].count(name) != 1:
    raise SystemExit("Expected client mixin " + name)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=[name]), sys.stdout)
PYTHON
javac -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/{optional/PunchyExportSnapshot,perf/PackedMap}.java \
    "$core"/mixin/compat/punchy/CompactTuningMixin.java tools/perf/{frames/OfflineMixin,CheckPunchySnapshots}.java
cd "$out"
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 -Xms512m -Xmx512m -cp "$out/woven:$out:$cp")
"${jvm[@]}" CheckPunchySnapshots weave
for compact in false true; do
    for pair in "false true" "true false" "true true"; do
        read -r snapshots keys <<< "$pair"
        "${jvm[@]}" -Dexilecraft.compact="$compact" -Dexilecraft.optimize.punchySnapshots="$snapshots" \
            -Dexilecraft.optimize.poseKeys="$keys" CheckPunchySnapshots "${params[@]}"
    done
done
