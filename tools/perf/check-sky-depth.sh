#!/usr/bin/env bash
# Java 21. --gl and --mac use a hidden, unfocused GLFW window. No game.
set -euo pipefail
cd "$(dirname "$0")/../.."
case "${2:-}" in ""|--gl|--mac) ;; *) exit 2;; esac
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
compat=mods/exile-compat/src/main/java/com/cybersicilian/exile/compat
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
jar="$game/mods/ars_nouveau-1.21.1-5.13.5.jar"
python3 -B - "$root" "$jar" "$out" <<'PY'
import hashlib,json,sys,tomllib,zipfile
from pathlib import Path
root,jar,out=map(Path,sys.argv[1:])
pin=tomllib.loads((root/'pack/mods/ars-nouveau.pw.toml').read_text())
assert pin['filename']==jar.name and hashlib.sha512(jar.read_bytes()).hexdigest()==pin['download']['hash']
with zipfile.ZipFile(jar) as z:
    assert {s.split('/')[-1] for s in z.namelist() if s.endswith('.class') and b'skyRenderTarget' in z.read(s)} == {
        'ClientInfo.class','SkyTextureHandler.class','ShaderRegistry.class'}
config=json.loads((root/'mods/exile-compat/src/main/resources/exile_compat.mixins.json').read_text())
for hook in ('ars.SkyPassGateMixin','ars.SkyWeaveDrawnMixin'):
    assert config['client'].count(hook)==1 and hook not in config['mixins']
subset={k:config[k] for k in ['package','minVersion','compatibilityLevel','required']}
(out/'sky.json').write_text(json.dumps(dict(subset,mixins=['ars.SkyPassGateMixin'])))
PY
# Retain the actual Ars setup method and replace its static holder to isolate unrelated client startup.
cat >"$out/ClientInfo.java" <<'JAVA'
package com.hollingsworth.arsnouveau.client;
public final class ClientInfo {
    public static com.mojang.blaze3d.pipeline.TextureTarget skyRenderTarget;
}
JAVA
cp="$jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for item in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar "$root/mods/exile-core/dist/exile_core.jar" \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar; do
    [[ -f "$item" ]] || { echo "Missing $item" >&2; exit 1; }
    cp="$item:$cp"
done
javac -J-XX:TieredStopAtLevel=1 -J-Xmx224m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out" \
    "$compat"/ars/SkyDepth.java "$compat"/mixin/ars/SkyPassGateMixin.java "$root/$compat/ars/SkyWeaveSky.java" \
    "$root"/tools/perf/{frames/OfflineMixin,options/CheckOptimizationOptions,options/LoadingModList,options/ModFileInfo}.java \
    "$root"/tools/perf/caves/{Window,Minecraft}.java "$out/ClientInfo.java" tools/perf/skydepth/*.java
cd "$out"
jvm=(java -ea -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1)
"${jvm[@]}" -cp "$out:$cp" WeaveSkyDepth
cp="$out/woven:$out:$cp"
if [[ ${2:-} == --mac ]]; then
    [[ $(uname -s) == Darwin ]] || exit 2
    PYTHONPATH="$root/tools/perf" python3 -B - "$cp" <<'PY'
from playbench.target_probe import compare
compare("CheckSkyDepth", "sky", ("start","active","idle","wake","released"), ("sleepNs","wakeNs"))
PY
elif [[ ${2:-} == --gl ]]; then
    if [[ $(uname -s) == Darwin ]]; then jvm+=(-XstartOnFirstThread); fi
    for compact in false true; do
        "${jvm[@]}" -Dexilecraft.compact="$compact" -Djava.awt.headless=true -cp "$cp" CheckSkyDepth
    done
fi
