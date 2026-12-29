#!/usr/bin/env bash
# Java 21. No client. --gl opens a hidden GL context. --mac also samples physical bytes.
set -euo pipefail
cd "$(dirname "$0")/../.."
case "${2:-}" in ""|--gl|--mac) ;; *) exit 2;; esac
game=$(cd "${1:?Pass a .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
ld="$game/mods/lodestone-1.21.1-1.8.2.jar"
python3 -B - "$root" "$ld" "$out" <<'PY'
import hashlib,json,sys,tomllib
from pathlib import Path
root,ld,out=map(Path,sys.argv[1:])
pin=tomllib.loads((root/'pack/mods/lodestonelib.pw.toml').read_text())
assert pin['filename']==ld.name and hashlib.sha512(ld.read_bytes()).hexdigest()==pin['download']['hash']
config=json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
hook='lodestone.SceneDepthMixin'
assert config['client'].count(hook)==1 and hook not in config['mixins']
subset={k:config[k] for k in ['package','plugin','minVersion','compatibilityLevel','required']}
(out/'scene.json').write_text(json.dumps(dict(subset,mixins=[hook])))
PY
cp="$ld:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar "$root/mods/exile-core/dist/exile_core.jar" \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar;do
    [[ -f "$jar" ]] || { echo "Missing $jar" >&2;exit 1; }
    cp="$jar:$cp"
done
javac -J-XX:TieredStopAtLevel=1 -J-Xmx224m -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,lodestone/SceneDepthMixin}.java \
    "$root"/tools/perf/{frames/OfflineMixin,options/CheckOptimizationOptions,options/LoadingModList,options/ModFileInfo}.java \
    "$root/$core"/client/perf/TargetBindings.java "$core"/client/perf/SceneDepthTarget.java \
    "$root"/tools/perf/caves/{Window,Minecraft}.java tools/perf/lodestone/*.java
perf="$PWD/tools/perf"
cd "$out"
jvm=(java -ea -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1)
for mode in off version platform auto;do
    "${jvm[@]}" -cp "$out:$cp" WeaveSceneDepth "$mode"
done
if [[ ${2:-} == --mac ]];then
    [[ $(uname -s) == Darwin ]] || exit 2
    PYTHONPATH="$root/tools/perf" python3 -B "$perf/lodestone/measure_depth.py" "$out:$cp"
elif [[ ${2:-} == --gl ]];then
    if [[ $(uname -s) == Darwin ]];then jvm+=(-XstartOnFirstThread);fi
    for mode in off auto;do
        "${jvm[@]}" -Djava.awt.headless=true -cp "$mode:$out:$cp" CheckSceneDepth "$mode"
    done
fi
