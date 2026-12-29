#!/usr/bin/env bash
# Uses local effect files. OpenAL loopback only. No hardware output or game instance.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a .minecraft directory with the pinned mods}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
resources=mods/exile-core/src/main/resources
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services" "$out/exile_core"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
cp "$resources/exile_core/sound-sizes.tsv" "$out/exile_core/"
python3 -B - "$out" "$resources" <<'PY'
from pathlib import Path
import json,sys
out,resources=map(Path,sys.argv[1:])
source=json.loads((resources/'exile_core.compat.mixins.json').read_text())
hooks=["neoforge."+name+"Mixin" for name in ("SizeAudio","AudioCache","AudioExit","AudioBuffer","AudioTeardown")]
assert all(source["client"].count(h)==1 and h not in source["mixins"] for h in hooks)
config={k:source[k] for k in ['package','minVersion','compatibilityLevel','required','plugin']}
(out/'audio.json').write_text(json.dumps(dict(config,mixins=hooks)))
PY
cp="$out:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/neoforge-21.1.267{,-merged}.jar \
    "$deps"/org.jcraft/jorbis/0.0.17/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$cp:$jar"
done
javac -J-Xmx256m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/{SizedAudio,SessionSounds}.java "$core"/mixin/compat/CompatMixinPlugin.java \
    "$core"/mixin/compat/neoforge/{SizeAudio,AudioCache,AudioExit,AudioBuffer,AudioTeardown}Mixin.java \
    "$root/$core"/compat/{DeferredScreens,MixinAudit,MixinAuditExtension,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$root"/tools/perf/{InstalledAssets,frames/OfflineMixin,options/LoadingModList,options/ModFileInfo}.java \
    tools/perf/options/CheckOptimizationOptions.java tools/perf/sound/*.java
perf="$PWD/tools/perf"
cd "$out"
args=(-ea -Xmx256m -XX:MaxDirectMemorySize=256m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -Djava.awt.headless=true)
java "${args[@]}" -XX:TieredStopAtLevel=1 -cp "$cp" CheckOptimizationOptions
for mode in auto off version absent sizesOnly cacheOnly; do
    java "${args[@]}" -XX:TieredStopAtLevel=1 -cp "$cp" WeaveAudio "$mode"
done
if [[ ${2:-} == --mac || ${2:-} == --mac-session ]]; then
    ALSOFT_DRIVERS=null PYTHONPATH="$root/tools/perf" python3 -B "$perf/sound/measure_audio.py" "$cp" "$game" "$2"
    exit
fi
for compact in false true; do
    modes=(off auto)
    if [[ $compact == true ]]; then modes=(auto off); fi
    for mode in "${modes[@]}"; do
        java "${args[@]}" --add-opens java.base/java.lang.invoke=ALL-UNNAMED -Dexilecraft.compact="$compact" -cp "$mode:$cp" \
            com.cybersicilian.exile_core.client.perf.CheckAudio "$game" "$mode"
        ALSOFT_DRIVERS=null java "${args[@]}" --add-opens java.base/java.lang.invoke=ALL-UNNAMED \
            -Dexilecraft.compact="$compact" -cp "$mode:$cp" \
            com.cybersicilian.exile_core.client.perf.CheckSession "$game" "$mode"
    done
    cmp off.checks auto.checks
    echo "PASS identical effect samples and audio formats compact=$compact"
done
