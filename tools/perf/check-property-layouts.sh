#!/usr/bin/env bash
# Run from a client with the Every Compat cache populated. Synthetic properties, real FastMap.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game/mods/ferritecore-7.0.3-neoforge.jar"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" <<'PY'
import json, pathlib, sys
config=json.loads(pathlib.Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
hook="ferritecore.PropertyLayoutMixin"
if config["client"].count(hook)!=1 or hook in config["mixins"]: raise SystemExit("Missing or misplaced "+hook)
subset={k:config[k] for k in ("package","minVersion","required","compatibilityLevel")}
pathlib.Path(sys.argv[1],"keys.json").write_text(json.dumps(dict(subset,mixins=[hook])))
PY
javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' \
    -cp "$cp" -d "$out" "$core/mixin/compat/ferritecore/PropertyLayoutMixin.java" \
    tools/perf/frames/OfflineMixin.java tools/perf/{CheckKeys,WeaveKeys}.java
extract="$PWD/tools/perf/property_layouts.py"
cd "$out"
python3 -B "$extract" "$game"
for kind in guards same unique; do
    for mode in stock shared; do
        java -ea -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 \
            -cp "$out:$cp" WeaveKeys "$mode" "$kind"
    done
done
