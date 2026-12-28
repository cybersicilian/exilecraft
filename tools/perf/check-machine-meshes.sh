#!/usr/bin/env bash
# Java 21, offline replay. Pass --compare to also transform the previous whole-model hook.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
cel=("$game"/mods/celestech-*.jar)
[[ ${#cel[@]} == 1 ]]
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/exile_core.jar "${cel[0]}"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp/META-INF/services"
echo OfflineMixin > "$tmp/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$tmp/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json "${cel[0]}" > "$tmp/machines.json" <<'PY'
import json, sys, re, zipfile
with zipfile.ZipFile(sys.argv[2]) as jar:
    assert re.search(rb'(?m)^version\s*=\s*"0\.601\.2"', jar.read("META-INF/neoforge.mods.toml"))
with open(sys.argv[1]) as source:
    config = json.load(source)
name = "celestech.CompactMeshMixin"
assert config["client"].count(name) == 1
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=[name]), sys.stdout)
PY
javac=(javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp")
"${javac[@]}" -d "$tmp" "$core"/client/perf/{ExactFloats,PackedMeshes,MachineMeshTicks,CompactPacing}.java \
    "$core"/mixin/compat/celestech/CompactMeshMixin.java \
    tools/perf/{frames/OfflineMixin,WeaveMachine,CheckCompactMeshes,CheckMachineUsage}.java
modes=(new)
if [[ ${2:-} == --compare ]]; then
    mkdir -p "$tmp/old"
    git show "73eeb46de:$core/client/perf/PackedMeshes.java" > "$tmp/old/PackedMeshes.java"
    git show "73eeb46de:$core/mixin/compat/celestech/CompactMeshMixin.java" > "$tmp/old/CompactMeshMixin.java"
    "${javac[@]}" -d "$tmp/old" "$tmp"/old/*.java
    modes=(old new)
fi
cd "$tmp"
jvm=(java -ea -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:MarkSweepAlwaysCompactCount=1)
"${jvm[@]}" -cp "$tmp:$cp" CheckCompactMeshes
"${jvm[@]}" -cp "$tmp:$cp" WeaveMachine
if [[ -d old ]]; then
    (cd old && "${jvm[@]}" -cp "$tmp/old:$tmp:$cp" WeaveMachine old)
fi
for compact in false true; do
    for mode in "${modes[@]}"; do
        root=$tmp
        if [[ $mode == old ]]; then root="$tmp/old"; fi
        echo "Compact=$compact implementation=$mode"
        "${jvm[@]}" -cp "$root/woven:$root:$tmp:$cp" -Dexilecraft.compact="$compact" \
            -Dexilecraft.optimize.meshes=true com.crist.celestech.cliente.comun.CheckMachineUsage "${cel[0]}" "$mode"
    done
done
