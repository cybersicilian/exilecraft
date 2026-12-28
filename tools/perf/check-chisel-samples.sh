#!/usr/bin/env bash
# Offline Java 21. No client, world or game classpath modifications.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
mods="$game/mods/chisels-and-bits-neoforge-21.1.40.jar"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out"/{classes/META-INF/services,on,off}
echo OfflineMixin > "$out/classes/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/classes/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
for file in neoforge-21.1.27 chisels-and-bits-api-21.1.40 chisels-and-bits-core-21.1.40; do
    unzip -p "$mods" "META-INF/jarjar/$file.jar" > "$out/$file.jar"
done
unzip -p "$out/neoforge-21.1.27.jar" META-INF/jarjar/scena-core-21.1.27.jar > "$out/scena.jar"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for f in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar "$out"/*.jar \
    "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -s "$f" ]] || { echo "Missing $f" >&2; exit 1; }
    cp="$f:$cp"
done
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json > "$out/classes/samples.json" <<'PY'
import json,sys
c=json.load(open(sys.argv[1]))
hooks=['chiselsandbits.samples.'+x for x in ['DelegateAccess','FrozenAccess','SampleValuesMixin','DefaultItemMixin']]
assert all(c['client'].count(x)==1 and x not in c['mixins'] for x in hooks)
print(json.dumps(dict(required=True,minVersion=c['minVersion'],package=c['package'],
                      compatibilityLevel=c['compatibilityLevel'],mixins=hooks)))
PY
javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' \
    -d "$out/classes" -cp "$cp" "$core/client/perf/ChiselSamples.java" "$core"/mixin/compat/chiselsandbits/samples/*.java \
    tools/perf/frames/OfflineMixin.java tools/perf/chisel/*.java
cd "$out"
jvm=(java -ea -Xmx192m -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -Xbatch)
for mode in off on; do
    "${jvm[@]}" -cp "$out/classes:$cp" WeaveSamples "$mode"
    "${jvm[@]}" -Dexilecraft.traceChiselSamples=true -cp "$out/$mode:$out/classes:$cp" CheckSamples "$mode" 2>"$mode.log" || { cat "$mode.log"; exit 1; }
done
grep -Fq 'Chiseled default reused 15 of 16 block list reads' on.log || { cat on.log; exit 1; }
grep -Fq 'Chiseled default reused 0 of 16 block list reads' on.log || { cat on.log; exit 1; }
if grep -Fq 'Chiseled default reused' off.log;then exit 1;fi
cmp on.trace off.trace
shasum -a 256 *.trace
echo 'PASS identical draws, order, variants, eligibility callbacks, outputs and cleanup'
