#!/usr/bin/env bash
# Java 21 offline. Read the managed .7 files and keep all migration and backup tests in a temp directory.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
mod="$game/mods/create_submarine-3.4.8.jar"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$mod"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out" mods/exile-core/src/main/resources/exile_core.compat.mixins.json "$mod" <<'PY'
import hashlib,json,pathlib,sys,tomllib
out,core,jar=map(pathlib.Path,sys.argv[1:])
pin=tomllib.loads(pathlib.Path('pack/mods/create-deep-seas.pw.toml').read_text())
assert pin['filename']==jar.name and hashlib.sha512(jar.read_bytes()).hexdigest()==pin['download']['hash']
config=json.loads(core.read_text())
part={k:config[k] for k in ('package','minVersion','compatibilityLevel','plugin')}
part['required']=True
part['mixins']=['create_submarine.HullConfigMixin','create_submarine.HullSyncMixin']
for hook in part['mixins']:
    assert config['client'].count(hook)==1 and hook not in config['mixins']
(out/'hull.json').write_text(json.dumps(part))
PY
cat > "$out/FMLPaths.java" <<'JAVA'
package net.neoforged.fml.loading;
public enum FMLPaths {
    CONFIGDIR;
    public java.nio.file.Path get() { return java.nio.file.Path.of("hull-test-config"); }
}
JAVA
javac -J-Xmx160m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none -sourcepath '' --release 21 \
    -cp "$cp" -d "$out" "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews,MixinAudit,MixinAuditExtension}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,create_submarine/HullConfigMixin,create_submarine/HullSyncMixin}.java \
    "$core"/budget/HullSettings.java tools/perf/options/*.java tools/perf/frames/OfflineMixin.java \
    "$out/FMLPaths.java" tools/perf/hull/*.java
cd "$out"
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MarkSweepDeadRatio=0 -Xms164m -Xmx164m)
"${jvm[@]}" -cp "$out:$cp" CheckOptimizationOptions
for mode in stock compact standard; do
    flags=(-Dexilecraft.compact=false)
    if [[ $mode = stock ]]; then flags+=(-Dexilecraft.optimize.hullSettings=false); fi
    if [[ $mode = compact ]]; then flags=(-Dexilecraft.compact=true); fi
    "${jvm[@]}" "${flags[@]}" -cp "$out:$cp" WeaveHull "$mode"
    mkdir -p "$mode"
    cp "$game/config/submarine_hull.json" "$mode/input.json"
    (cd "$mode" && "${jvm[@]}" "${flags[@]}" -cp "$PWD:$out:$cp" CheckHull "$mode")
    if [[ $mode != stock ]]; then cmp stock/output "$mode/output"; fi
done
