#!/usr/bin/env bash
# Java 21. No game. Default checks routing and launcher settings. --gl runs hidden
# desktop OpenGL instead of the launcher checks. --mac measures reloads, --mac-start the first load,
# and --mac-lights the cost of unregistered lighting during world passes.
set -euo pipefail
cd "$(dirname "$0")/../.."
case "${2:-}" in
    ""|--gl|--mac|--mac-start|--mac-lights) ;;
    *) exit 2 ;;
esac
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out" "$root" "$game/mods" <<'PY'
import hashlib,json,sys,tomllib,zipfile
from pathlib import Path
out,root,mods=map(Path,sys.argv[1:])
pin=tomllib.loads((root/'pack/mods/sable.pw.toml').read_text())
jar=mods/pin['filename']
with jar.open('rb') as f:
    assert hashlib.file_digest(f,'sha512').hexdigest()==pin['download']['hash']
with zipfile.ZipFile(jar) as z:
    (out/'veil.jar').write_bytes(z.read('META-INF/jarjar/veil-neoforge-1.21.1-4.3.2.jar'))
with zipfile.ZipFile(out/'veil.jar') as z:
    for name in ['glsl-processor-0.2.3','molang-compiler-3.1.1.19']:
        (out/(name+'.jar')).write_bytes(z.read('META-INF/jarjar/'+name+'.jar'))
aero=tomllib.loads((root/'pack/mods/create-aeronautics.pw.toml').read_text())
jar=mods/aero['filename']
with jar.open('rb') as f:
    assert hashlib.file_digest(f,'sha512').hexdigest()==aero['download']['hash']
with zipfile.ZipFile(jar) as z:
    inner="dev.simulated_team.simulated.simulated-neoforge-1.21.1-1.3.3.jar"
    (out/'simulated.jar').write_bytes(z.read('META-INF/jarjar/'+inner))
config=json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
hooks=['veil.VeilBufferAccess','veil.VeilBuffersMixin','veil.VeilOwnershipMixin','veil.VeilLightsMixin','veil.VeilDepthMixin']
assert all(config['client'].count(h)==1 and h not in config['mixins'] for h in hooks)
subset={k:config[k] for k in ['package','plugin','minVersion','compatibilityLevel','required']}
(out/'buffers.json').write_text(json.dumps(dict(subset,mixins=hooks)))
PY
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar "$root/mods/exile-core/dist/exile_core.jar" \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$out"/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
compile=(javac -J-XX:TieredStopAtLevel=1 -J-Xmx224m -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '')
"${compile[@]}" -cp "$cp" -d "$out" "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,veil/VeilBufferAccess,veil/VeilBuffersMixin,veil/VeilOwnershipMixin,veil/VeilLightsMixin,veil/VeilDepthMixin}.java \
    "$root"/tools/perf/{frames/OfflineMixin,options/CheckOptimizationOptions,options/LoadingModList,options/ModFileInfo}.java \
    "$core"/client/perf/{TargetBindings,VeilLights,VeilLightDepth}.java "$root"/tools/perf/InstalledAssets.java \
    "$root"/tools/perf/caves/{Window,Minecraft}.java tools/perf/veil/*.java
jvm=(java -ea -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1)
if [[ -z ${2:-} ]]; then
    launcher=()
    for file in "$root"/launcher/src/*.java; do
        if [[ ${file##*/} != Optimization.java ]]; then launcher+=("$file"); fi
    done
    "${compile[@]}" -cp "$cp" -d "$out/controls" "${launcher[@]}" launcher/src/Optimization.java \
        tools/perf/pressure/CheckControls.java "$root/$core/ui/client/dusk/Dusk.java" "$root/$core/client/perf/PlayRequest.java" \
        "$root/mods/exile-earlywindow/src/main/java/com/cybersicilian/exile_earlywindow/GameStart.java"
    "${jvm[@]}" -cp "$out/controls:$cp" exile.CheckControls
fi
perf="$PWD/tools/perf"
cd "$out"
for mode in off sable veil auto; do
    "${jvm[@]}" -cp "$out:$cp" WeaveVeil "$mode"
done
if [[ ${2:-} == --mac || ${2:-} == --mac-start || ${2:-} == --mac-lights ]]; then
    [[ $(uname -s) == Darwin ]] || exit 2
    PYTHONPATH="$root/tools/perf" python3 -B "$perf/veil/measure_veil.py" "$out:$cp" "$2"
elif [[ ${2:-} == --gl ]]; then
    if [[ $(uname -s) == Darwin ]]; then jvm+=(-XstartOnFirstThread); fi
    for mode in off auto; do
        deferred=false
        if [[ $mode == auto ]]; then deferred=true; fi
        "${jvm[@]}" -Djava.awt.headless=true -Dfixture.deferred="$deferred" -cp "$out/$mode:$out:$cp" CheckVeilGL
    done
fi
