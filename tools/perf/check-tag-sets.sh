#!/usr/bin/env bash
# Offline Java 21 replay. Optional second argument points at a generated resource pack cache.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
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
mkdir -p "$out/META-INF/services" "$out/woven"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 tools/perf/tag_memberships.py "$game" "${@:2}" > "$out/memberships"
python3 - "$out/tags.json" <<'PYTHON'
import json, pathlib, sys
config = json.loads(pathlib.Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
subset = {k: config[k] for k in ("required", "package", "minVersion", "compatibilityLevel")}
subset["mixins"] = ["neoforge.TagBindingsMixin", "neoforge.TagSnapshotMixin"]
for hook in subset["mixins"]:
    if config["client"].count(hook) != 1 or hook in config["mixins"]:
        raise SystemExit("Missing or misplaced hook " + hook)
pathlib.Path(sys.argv[1]).write_text(json.dumps(subset))
PYTHON
javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/mixin/compat/neoforge/{TagBindingsMixin,TagSnapshotMixin}.java "$core"/client/perf/TagBindings.java \
    tools/perf/frames/OfflineMixin.java tools/perf/{WeaveTagSets,CheckTagSets}.java
cd "$out"
jvm=(java -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 -Xmx224m -ea)
"${jvm[@]}" -cp "$out:$cp" WeaveTagSets "$out/woven"
"${jvm[@]}" -cp "$out:$cp" CheckTagSets stock memberships
# A packaged baseline must expose the same TagBindings API as this checkout.
if [[ -n ${EXILE_TAG_BASELINE:-} ]]; then
    echo "Packaged tag pools"
    "${jvm[@]}" -cp "$out/woven:$EXILE_TAG_BASELINE:$out:$cp" CheckTagSets prior memberships
fi
echo "Checkout tag pools"
"${jvm[@]}" -cp "$out/woven:$out:$cp" CheckTagSets shared memberships
