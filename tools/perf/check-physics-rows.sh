#!/usr/bin/env bash
# Offline Java 21. Use Sable's actual BlockState mixin and installed rule data.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
sable="$game/mods/sable-neoforge-1.21.1-2.0.6.jar"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$sable"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$sable" "$out" mods/exile-core/src/main/resources/exile_core.compat.mixins.json <<'PYTHON'
import json, pathlib, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as jar:
    sable = json.loads(jar.read("sable.mixins.json"))
core = json.loads(pathlib.Path(sys.argv[3]).read_text())
def emit(name, config, side, hooks):
    for hook in hooks:
        if config[side].count(hook) != 1 or side == "client" and hook in config["mixins"]:
            raise SystemExit("Missing or misplaced hook " + hook)
    subset = {k: config[k] for k in ("required", "package", "minVersion", "compatibilityLevel")}
    subset["mixins"] = hooks
    (pathlib.Path(sys.argv[2]) / (name + ".json")).write_text(json.dumps(subset))
emit("base", sable, "mixins", ["block_properties.BlockStateMixin"])
emit("stock", core, "client", ["neoforge.StateIdMixin"])
emit("share", core, "client", ["neoforge.StateIdMixin", "sable.SharedPhysicsMixin"])
PYTHON
javac -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/mixin/compat/{neoforge/StateIdMixin,sable/SharedPhysicsMixin}.java \
    "$core"/client/perf/{PhysicsRows,ClientStateId}.java \
    tools/perf/frames/OfflineMixin.java tools/perf/CheckPhysicsRows.java
cd "$out"
for mode in stock shared; do
    # Fix the compilation tier so differing warm-up times do not dominate the allocation sample.
    java -XX:TieredStopAtLevel=1 -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -ea -cp "$out:$cp" CheckPhysicsRows "$mode" "$game/mods"
done
