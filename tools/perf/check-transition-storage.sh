#!/usr/bin/env bash
# Offline checks for the .8 Seamless Loading Screen. --gl and --mac need hidden desktop GL.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a .minecraft directory with the pinned mod}" && pwd)
case "${2:-}" in ""|--gl|--mac) ;; *) exit 2;; esac
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
jar="$game/mods/seamless-loading-screen-2.2.1+1.21-neoforge.jar"
python3 -B - "$out" "$jar" "$root" <<'PY'
from pathlib import Path
import hashlib,json,sys,tomllib
out,jar,root=map(Path,sys.argv[1:])
pin=tomllib.loads((root/'pack/mods/seamless-loading-screen.pw.toml').read_text())
assert jar.name==pin['filename'] and hashlib.sha512(jar.read_bytes()).hexdigest()==pin['download']['hash']
source=json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
hooks=["seamless.BlurInputMixin","seamless.ScreenshotMixin","seamless.LeaveImageMixin"]
for hook in hooks:
    assert source['client'].count(hook)==1 and hook not in source['mixins']
config={k:source[k] for k in ['required','minVersion','package','compatibilityLevel','plugin']}
(out/'transition.json').write_text(json.dumps(dict(config,mixins=hooks)))
config.pop('plugin')
config['package']='com.cybersicilian.exile.compat.mixin'
(out/'leave.json').write_text(json.dumps(dict(config,mixins=['seamless.LeaveScreenshotMixin'])))
PY
cp="$out:$jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for entry in "$dev"/artifacts/neoforge-21.1.267{,-merged,-client-extra-aka-minecraft-resources}.jar \
    "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$entry" ]] || { echo "Missing dependency $entry" >&2; exit 1; }
    cp="$cp:$entry"
done
javac -J-Xmx256m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/{TransitionStorage,TargetBindings}.java "$core"/mixin/compat/CompatMixinPlugin.java \
    "$core"/mixin/compat/seamless/{BlurInputMixin,ScreenshotMixin,LeaveImageMixin}.java \
    "$root"/mods/exile-compat/src/main/java/com/cybersicilian/exile/compat/mixin/seamless/LeaveScreenshotMixin.java \
    "$root/$core"/compat/{DeferredScreens,MixinAudit,MixinAuditExtension,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$root"/tools/perf/{frames/OfflineMixin,options/CheckOptimizationOptions,options/LoadingModList,options/ModFileInfo,caves/Window}.java \
    tools/perf/seamless/*.java
perf="$PWD/tools/perf"
cd "$out"
args=(-ea -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -Djava.awt.headless=true)
for mode in auto off version platform absent;do
    java "${args[@]}" -cp "$cp" WeaveTransition "$mode"
done
if [[ ${2:-} == --mac ]]; then
    python3 -B "$perf/measure_transition.py" "$cp"
elif [[ ${2:-} == --gl ]]; then
    if [[ $(uname -s) == Darwin ]];then args+=(-XstartOnFirstThread);fi
    for compact in false true; do
        for mode in off auto;do
            java "${args[@]}" -Dexilecraft.compact="$compact" -cp "$mode:$cp" CheckTransition "$mode"
        done
        cmp off.rgba auto.rgba
        echo "PASS identical loading blur output compact=$compact"
    done
fi
