#!/usr/bin/env bash
# Offline Java 21. Run the installed Sable light membership expression without a world or GL context.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out" mods/exile-core/src/main/resources/exile_core.compat.mixins.json "$game/mods" <<'PY'
import hashlib,json,pathlib,sys,tomllib,zipfile
out,core,mods=map(pathlib.Path,sys.argv[1:])
for name in ('sable','create'):
    pin=tomllib.loads(pathlib.Path('pack/mods/'+name+'.pw.toml').read_text())
    jar=mods / pin['filename']
    assert hashlib.sha512(jar.read_bytes()).hexdigest()==pin['download']['hash']
    if name=='create':
        with zipfile.ZipFile(jar) as z:
            (out/'flywheel.jar').write_bytes(z.read('META-INF/jarjar/flywheel-neoforge-1.21.1-1.0.6.jar'))
config=json.loads(core.read_text())
part={k:config[k] for k in ('package','minVersion','compatibilityLevel','plugin')}
part['required']=True
hook='sable.LightSectionsMixin'
assert config['client'].count(hook)==1 and hook not in config['mixins']
part['mixins']=[hook]
(out/'light.json').write_text(json.dumps(part))
PY
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$out/flywheel.jar" \
    "$game/mods/sable-neoforge-1.21.1-2.0.6.jar"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
javac -J-Xmx160m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none -sourcepath '' --release 21 \
    -cp "$cp" -d "$out" "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews,MixinAudit,MixinAuditExtension}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,sable/LightSectionsMixin}.java tools/perf/options/*.java \
    tools/perf/frames/OfflineMixin.java tools/perf/lighting/*.java
cd "$out"
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx128m)
for mode in original compact standard; do
    "${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "$out:$cp" WeaveLightSections "$mode"
    echo "Tier 1"
    "${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "$out/$mode:$out:$cp" CheckLightSections "$mode"
    if [[ ${2:-} == --jit ]]; then
        echo "Optimizing JIT"
        "${jvm[@]}" -Xbatch -cp "$out/$mode:$out:$cp" CheckLightSections "$mode"
    fi
done
