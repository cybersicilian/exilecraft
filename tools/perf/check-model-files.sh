#!/usr/bin/env bash
# Offline Java 21. No client or game boot. Use --variants with the output of variants/scan.py.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
if [[ ${2:-} == --variants ]]; then inputs=$(cd "${3:?Pass the scan.py output}" && pwd); fi
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/exile_core.jar "$game"/mods/modernfix-neoforge-5.28.0+mc1.21.1.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" <<'PYTHON'
from pathlib import Path
import json, sys
out = Path(sys.argv[1])
resources = Path('mods/exile-core/src/main/resources')
def config(file, target, names):
    data = json.loads((resources / file).read_text())
    for name in names:
        if data['client'].count(name) != 1 or name in data['mixins']:
            raise SystemExit('Expected client-only mixin ' + name)
    keys = ('required', 'minVersion', 'package', 'compatibilityLevel')
    test = {**{k: data[k] for k in keys}, 'mixins': names}
    if target == 'index.json':
        test['plugin'] = 'CheckModelTransform'
    (out / target).write_text(json.dumps(test))
config('exile_core.compat.mixins.json', 'index.json', ['modernfix.ModelIndexMixin', 'modernfix.ResourceAccess'])
config('exile_core.mixins.json', 'paths.json', ['perf.CompactModelPathsMixin'])
PYTHON
cat > "$out/modern.json" <<'JSON'
{"minVersion":"0.8","required":true,"compatibilityLevel":"JAVA_21",
 "package":"org.embeddedt.modernfix.common.mixin.perf.dynamic_resources","mixins":["ModelManagerMixin"]}
JSON
javac -J-XX:ActiveProcessorCount=1 -J-Xmx256m -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/compat/{DeferredScreens,MeasuredLabels,MonitorCaptions,RegistrySuppliers,StateTraitLayout,StateViews,MixinAudit,MixinAuditExtension}.java \
    "$core/mixin/compat/CompatMixinPlugin.java" "$core"/mixin/compat/modernfix/{ModelIndexMixin,ResourceAccess}.java "$core/mixin/perf/CompactModelPathsMixin.java" \
    "$core"/client/perf/{ModelFile,ModelFiles,VariantNames}.java tools/perf/frames/OfflineMixin.java \
    tools/perf/{CheckModelFiles,CheckModelTransform,CheckModelLookup,CheckVariantNames,state-memory/Sizes}.java
cd "$out"
jvm=(java -ea -Xmx768m -XX:ActiveProcessorCount=1 -XX:+UseG1GC -XX:+UseStringDeduplication)
for dynamic in false true; do
    "${jvm[@]}" -cp "$out:$cp" CheckModelTransform "$dynamic"
done
for enabled in false true; do
    "${jvm[@]}" -Dexilecraft.optimize.modelPaths="$enabled" -cp "transformed:$out:$cp" CheckModelLookup "$enabled"
done
"${jvm[@]}" -Dexilecraft.compact=true -Dexilecraft.experiment.modelPrefixes=true \
    -cp "transformed:$out:$cp" CheckModelLookup true
if [[ ${2:-} == --variants ]]; then
    python3 -B - <<'PY'
import zipfile
with zipfile.ZipFile("probe.jar", "w") as z:
    z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    z.write("Sizes.class")
PY
    "${jvm[@]}" -javaagent:probe.jar --add-opens java.base/java.lang=ALL-UNNAMED \
        -cp "transformed:$out:$cp" com.cybersicilian.exile_core.client.perf.CheckVariantNames \
        "$inputs/release" "$inputs/source" "$inputs/extra"
fi
if [[ ${2:-} == --measure ]]; then
    for index in true false; do
        "${jvm[@]}" --add-opens java.base/java.lang.invoke=ALL-UNNAMED -cp "transformed:$out:$cp" \
            CheckModelFiles "$game" "$index" verify | tee "$index.log"
    done
    diff <(grep '^entries=' true.log) <(grep '^entries=' false.log)
fi
if [[ ${2:-} == --prefixes || ${2:-} == --variants ]]; then
    scope=small
    if [[ $2 == --variants ]]; then
        scope=full
        "${jvm[@]}" --add-opens java.base/java.lang.invoke=ALL-UNNAMED -cp "transformed:$out:$cp" \
            CheckModelFiles "$game" false verify full | tee raw.log
        grep '^entries=' raw.log > baseline.digest
    fi
    for trial in 'false false' 'false true' 'true true' 'true false'; do
        read -r compact enabled <<< "$trial"
        if [[ $2 == --variants ]]; then
            options=("-Dexilecraft.compact=$compact" "-Dexilecraft.optimize.variantPaths=$enabled")
        else
            options=(-Dexilecraft.optimize.variantPaths=false -Dexilecraft.compact=true "-Dexilecraft.experiment.modelPrefixes=$enabled")
        fi
        echo "${options[@]}"
        "${jvm[@]}" "${options[@]}" \
            --add-opens java.base/java.lang.invoke=ALL-UNNAMED -cp "transformed:$out:$cp" \
            CheckModelFiles "$game" true verify "$scope" | tee sample.log
        grep '^entries=' sample.log > current.digest
        if [[ -e baseline.digest ]]; then diff baseline.digest current.digest
        else cp current.digest baseline.digest; fi
    done
fi
