#!/usr/bin/env bash
# Offline Java 21 only. First argument is the pinned .minecraft directory.
set -euo pipefail
cd "$(dirname "$0")/../../.."
repo=${REPO:-$PWD}
game=${1:?pass .minecraft}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$repo/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$game"/mods/{ferritecore-7.0.3-neoforge,exile_core,iris-neoforge-*}.jar; do
    test -f "$jar" || { echo "Missing $jar"; exit 1; }
    cp="$jar:$cp"
done
unzip -p "$game"/mods/sodium-neoforge-0.8.13+mc1.21.1.jar 'META-INF/jarjar/*-mod.jar' > "$out/sodium.jar"
cp="$out:$out/sodium.jar:$cp"
python3 - "$out" <<'PY'
import sys,json,pathlib
out=pathlib.Path(sys.argv[1])
hooks=[]
for suffix,names in [('.compat',['ferritecore.StateDefinitionMixin','ferritecore.StateMatrixMixin','sodium.StripTickerMixin','neoforge.StandaloneBc7Mixin'])]:
 cfg=json.load(open('mods/exile-core/src/main/resources/exile_core'+suffix+'.mixins.json'))
 for n in names:
  assert cfg["client"].count(n)==1 and n not in cfg["mixins"]
  hooks.append(n)
out.joinpath('compression.json').write_text(json.dumps(dict(required=True,minVersion=cfg["minVersion"],package=cfg["package"],compatibilityLevel=cfg["compatibilityLevel"],mixins=hooks)))
PY
javac -J-Xmx384m -J-XX:TieredStopAtLevel=1 -J-XX:ActiveProcessorCount=2 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out" \
    "$repo"/libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    "$repo/$core"/client/perf/{StaticSprite,PerfProfiles,PerfApplier,PerfSettings}.java \
    "$core"/client/perf/{CompactSprites,StatePermutation,StripFrames,StripTicker,StandaloneBc7}.java \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,ferritecore/StateMatrixMixin,ferritecore/StateDefinitionMixin,sodium/StripTickerMixin}.java \
    "$core"/mixin/compat/neoforge/StandaloneBc7Mixin.java "$repo"/tools/perf/{frames/OfflineMixin,InstalledAssets,CheckKeys}.java \
    tools/perf/compression/*.java
profiles="$repo/mods/exile-core/src/main/resources/assets/exile_core/perf/profiles.json"
cd "$out"
run=(java -ea -Xmx384m -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$cp")
probe=CheckStrips
if [[ ${2:-} == --gl ]]; then
    probe=CheckCompressionGL
    if [[ $(uname -s) == Darwin ]]; then run+=(-XstartOnFirstThread); fi
else
    "${run[@]}" WeaveCompression
fi
"${run[@]}" -Dexilecraft.compact=true -Dexilecraft.experiment.ichor=true \
    com.cybersicilian.exile_core.client.perf."$probe" "$profiles" "$game"/mods/*the-sift-2.0.6*.jar "$game"/mods/exile_frontier.jar
