#!/usr/bin/env bash
# Java 21, matching cached ModDev artifacts and the installed .7 client. No game or Gradle process.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/{moonlight-1.21.1-3.8.5-neoforge,NeoTinkers-1.21.1-3.12.1-v1.33-dev}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" <<'PYTHON'
import json, sys
from pathlib import Path
for file, kind, name in [('folders', '.compat', 'moonlight.GeneratedFoldersMixin'),
                         ('variants', '', 'perf.ExactVariantMixin'),
                         ('materials', '.compat', 'tconstruct.MaterialModelsMixin')]:
    config = json.loads(Path(f'mods/exile-core/src/main/resources/exile_core{kind}.mixins.json').read_text())
    assert config['client'].count(name) == 1 and name not in config['mixins']
    data = dict(required=True, minVersion=config['minVersion'], package=config['package'],
                compatibilityLevel=config['compatibilityLevel'], mixins=[name])
    Path(sys.argv[1], file + '.json').write_text(json.dumps(data))
PYTHON
cat > "$out/Moonlight.java" <<'JAVA'
package net.mehvahdjukaar.moonlight.core;
import org.apache.logging.log4j.*;
public final class Moonlight {
    public static final Logger LOGGER = LogManager.getLogger("moonlight");
}
JAVA
javac -J-Xmx384m -J-XX:ActiveProcessorCount=2 -proc:none -sourcepath '' --release 21 -cp "$cp" -d "$out" \
    "$out/Moonlight.java" "$core"/client/perf/{ModelFile,ExactVariant,RecentValues}.java \
    "$core"/client/optional/GeneratedFolders.java "$core"/mixin/perf/ExactVariantMixin.java \
    "$core"/mixin/compat/{moonlight/GeneratedFoldersMixin,tconstruct/MaterialModelsMixin}.java \
    tools/perf/frames/OfflineMixin.java tools/perf/{CheckGeneratedFolders,CheckFolderOmissions,CheckExactVariants,CheckMaterialModels}.java
cd "$out"
jvm=(java -Xmx640m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -ea -cp "$out:$cp")
"${jvm[@]}" CheckExactVariants
"${jvm[@]}" CheckMaterialModels "$game"
"${jvm[@]}" CheckGeneratedFolders "$game"
# Each name representation gets its own process and a warm index before measuring.
for packed in false true true false; do
    "${jvm[@]}" -Xms512m -Xmx512m -XX:TieredStopAtLevel=1 CheckGeneratedFolders "$game" "$packed"
done
for mode in all handcrafted macaw all; do
    java -Xms384m -Xmx384m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -ea \
        -cp "$out:$cp" CheckFolderOmissions "$game" "$mode"
done
