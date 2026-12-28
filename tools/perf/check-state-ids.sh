#!/usr/bin/env bash
# Java 21, offline NeoForge registry replay on the ModDev classpath.
set -euo pipefail
cd "$(dirname "$0")/../.."
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json > "$out/ids.json" <<'PYTHON'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
names = ["neoforge.StateIdMixin", "neoforge.StateRegistryMixin"]
for name in names:
    if config["client"].count(name) != 1 or name in config["mixins"]:
        raise SystemExit("Expected client mixin " + name)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=names), sys.stdout)
PYTHON
javac -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/mixin/compat/neoforge/{StateIdMixin,StateRegistryMixin}.java "$core/client/perf/ClientStateId.java" \
    tools/perf/frames/OfflineMixin.java tools/perf/CheckStateIds.java
cd "$out"
java -Xms256m -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -ea -cp "$out:$cp" CheckStateIds
