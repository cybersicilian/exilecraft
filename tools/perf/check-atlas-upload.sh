#!/usr/bin/env bash
# Java 21, NeoForge 21.1.267 and cached ModDev dependencies. No game or GL context.
set -euo pipefail
cd "$(dirname "$0")/../.."
dev="$PWD/mods/exile-core/build/moddev"
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
for jar in "$deps"/org.lwjgl/lwjgl-opengl/3.3.3/*/lwjgl-opengl-3.3.3.jar "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
  "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$jar" ]] || exit 1
    cp="$jar:$cp"
done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp/META-INF/services"
echo OfflineMixin > "$tmp/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$tmp/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$tmp" <<'PY'
from pathlib import Path
import json,sys
cfg=json.loads(Path('mods/exile-core/src/main/resources/exile_core.mixins.json').read_text())
hook='perf.AtlasUploadMixin'
assert cfg['client'].count(hook)==1 and hook not in cfg['mixins']
subset={k:cfg[k] for k in ('package','required','minVersion','compatibilityLevel')}
(Path(sys.argv[1])/'upload.json').write_text(json.dumps(dict(subset,mixins=[hook])))
PY
javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$tmp" \
    "$core/mixin/perf/AtlasUploadMixin.java" tools/perf/frames/OfflineMixin.java tools/perf/CheckAtlasUpload.java
cd "$tmp"
java -ea -Xmx160m -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -cp "$tmp:$cp" CheckAtlasUpload
