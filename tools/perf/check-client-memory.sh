#!/usr/bin/env bash
# Java 21. Isolated offline checks, never put this output on the game classpath.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
assets=mods/exile-core/src/main/resources/assets/exile_core/perf
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$game"/mods/{azurelib-*,geckolib-*,SereneSeasons-*,GlitchCore-*,punchy-3.2c-*,exile_core}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
# The real AzureLib entry point registers components with a live loader. Only its logging
# fields are needed by the pinned parser. This stand-in exists in the replay JVM alone.
cat > "$tmp/AzureLib.java" <<'JAVA'
package mod.azure.azurelib;
import org.apache.logging.log4j.*;
public final class AzureLib {
    public static final Logger LOGGER = LogManager.getLogger("azurelib");
    public static final Marker MAIN_MARKER = MarkerManager.getMarker("main");
}
JAVA
# GeckoLib also registers game components at initialization. Isolate its logger in the test classpath.
cat > "$tmp/GeckoLibConstants.java" <<'JAVA'
package software.bernie.geckolib;
import org.apache.logging.log4j.*;
public final class GeckoLibConstants {
    public static final Logger LOGGER = LogManager.getLogger("geckolib");
}
JAVA
javac -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$tmp/replay" \
    "$tmp"/{AzureLib,GeckoLibConstants}.java tools/perf/ReplayAzureCache.java
javac -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$tmp/current" \
    "$core"/client/perf/{ExactFloats,PackedMeshes,DeferredHashMap,ModelFile,PackedLocations,SkySample}.java \
    "$core"/mixin/compat/{celestech/CompactVertexMixin,celestech/CompactMeshMixin,species/CompactModelPrefixMixin}.java \
    "$core"/mixin/compat/{fancymenu/CompactPickerMixin,ferritecore/CompactEmptyPatchMixin}.java \
    "$core"/mixin/compat/{iris/CompactSkyMixin,quark/CompactTooltipMixin}.java \
    tools/perf/{CheckCompactClient,CheckCompactMeshes}.java \
    "$core"/client/perf/{CompactSprites,PanoramaCopies,PerfProfiles}.java "$core"/client/optional/{CompactAnimationKeys,ColdClips,PackedKeyframes}.java \
    "$core"/client/{optional/PunchyExportSnapshot,perf/PackedMap}.java \
    "$core"/mixin/compat/{punchy/CompactTuningMixin,sereneseasons/client/SeasonColorHandlersMixin}.java \
    "$core"/mixin/perf/{CompactAtlasMixin,CompactGeometryMixin,CompactModelPathsMixin}.java \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,geckolib/CompactAnimationMixin,geckolib/StreamGeometryMixin}.java \
    "$core"/client/perf/StaticSprite.java tools/perf/CheckSpriteMips.java \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    tools/perf/{InstalledAssets,CheckEffects,CheckAnimationLoad}.java \
    tools/perf/{CheckGeometryBudget,CheckAtlasBudget,CheckSharedReload,CheckCompactAnimationKeys,CheckColdClips}.java
# Keep the minimal loader stubs out of the real replays and all production outputs.
javac -proc:none --release 21 -sourcepath '' -cp "$tmp/current:$cp" -d "$tmp/options" tools/perf/options/*.java
profiles="$PWD/$assets/profiles.json"
cd "$tmp"
jvm=(java -ea -Xmx1500m -XX:ActiveProcessorCount=2)
if [[ ${2:-} != --effects-only ]]; then
    "${jvm[@]}" -cp "options:current:$cp" CheckOptimizationOptions
    "${jvm[@]}" -cp "current:$cp" CheckCompactClient
    "${jvm[@]}" -cp "current:$cp" CheckCompactMeshes
fi
if [[ ${2:-} == --allocations-only ]]; then exit 0; fi
"${jvm[@]}" -cp "current:$cp" CheckCompactAnimationKeys
"${jvm[@]}" -cp "current:$cp" CheckColdClips
if [[ ${2:-} == --atlas-only ]]; then
    "${jvm[@]}" -cp "current:$cp" com.cybersicilian.exile_core.client.perf.CheckAtlasBudget "$profiles" "$game"
    exit 0
fi
"${jvm[@]}" -cp "current:$cp" com.cybersicilian.exile_core.client.perf.CheckEffects "$profiles" "$game"
for mode in stream before candidate; do
    "${jvm[@]}" -cp "current:replay:$cp" CheckAnimationLoad "$game" "$mode"
done
if [[ ${2:-} == --effects-only ]]; then exit 0; fi
"${jvm[@]}" -cp "current:$cp" CheckGeometryBudget "$game"
"${jvm[@]}" -cp "current:$cp" com.cybersicilian.exile_core.client.perf.CheckAtlasBudget "$profiles" "$game"
for compact in false true; do
    "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "current:$cp" CheckSharedReload
    echo "Installed filter, compact=$compact"
    "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "replay:$cp" ReplayAzureCache "$game"
done
echo "Candidate filter, both profiles"
"${jvm[@]}" -cp "current:replay:$cp" ReplayAzureCache "$game"
