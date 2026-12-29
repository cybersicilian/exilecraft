#!/usr/bin/env bash
# Java 21, matching cached ModDev artifacts and the installed .7 client. No game or Gradle process.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/{geckolib-neoforge-1.21.1-4.9.5,punchy-3.2c-*}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
# Avoid live registration in GeckoLib's entry point. Only its logger is used by the parser.
cat > "$tmp/GeckoLibConstants.java" <<'JAVA'
package software.bernie.geckolib;
import org.apache.logging.log4j.*;
public final class GeckoLibConstants {
    public static final Logger LOGGER = LogManager.getLogger("geckolib");
}
JAVA
mkdir -p "$tmp/META-INF/services"
echo OfflineMixin > "$tmp/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$tmp/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json "$tmp" > "$tmp/bones.json" <<'PYTHON'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
def write_mixin(hook, stream):
    assert config["client"].count(hook) == 1
    json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
                   compatibilityLevel=config["compatibilityLevel"], mixins=[hook]), stream)
write_mixin("geckolib.DeferredBoneMixin", sys.stdout)
with open(sys.argv[2] + "/play.json", "w") as stream:
    write_mixin("geckolib.IndexedPlaybackMixin", stream)
PYTHON
javac -J-Xmx170m -J-XX:TieredStopAtLevel=1 -J-XX:ActiveProcessorCount=1 -proc:none -sourcepath '' --release 21 -cp "$cp" -d "$tmp" \
    "$tmp/GeckoLibConstants.java" "$core"/client/optional/{CompactAnimationKeys,ColdClips,PackedKeyframes,PunchyGeometry}.java \
    "$core"/mixin/compat/{geckolib/CompactAnimationMixin,geckolib/DeferredBoneMixin,geckolib/IndexedPlaybackMixin,geckolib/StreamGeometryMixin,punchy/MappedModelBonesMixin}.java \
    tools/perf/{frames/OfflineMixin,CheckBoneMatrices,InstalledAssets,MeshParity,CheckAnimationLoad,CheckMeshCache,CheckPlayback,CheckPlaybackPair,CheckPunchyGeometry,CheckCompactAnimationKeys,CheckColdClips}.java
paired=false
if [[ ${2:-} == --paired || ${2:-} == --queues ]]; then paired=true; fi
tracks=false
if [[ ${2:-} == --tracks || $paired == true || ${2:-} == --linear ]]; then tracks=true; fi
if [[ ${2:-} == --attachments || ${2:-} == --skeletons || $tracks == true ]]; then
    ref=11699e298
    if [[ $2 == --queues ]]; then
        ref=5d82a83de
    elif [[ $2 == --linear || $2 == --paired ]]; then
        ref=f2d2abd37
    elif [[ $2 == --tracks ]]; then
        ref=ac9118f05
    elif [[ $2 == --attachments ]]; then
        ref=4d9025811
        superb="$game/mods/superbwarfare-0.8.9.2-hotfix-mc1.21.1-e0c2b27f.jar"
        test -f "$superb"
        cp="$superb:$cp"
    fi
    mkdir -p "$tmp/previous"
    sources=(client/optional/CompactAnimationKeys mixin/compat/geckolib/{CompactAnimationMixin,DeferredBoneMixin})
    if [[ $tracks == true ]]; then sources+=(client/optional/PackedKeyframes); fi
    if [[ $paired == true ]]; then sources+=(mixin/compat/geckolib/IndexedPlaybackMixin); fi
    for src in "${sources[@]}"; do
        git show "$ref:$core/$src.java" > "$tmp/previous/${src##*/}.java"
    done
    javac -J-Xmx170m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 \
        -sourcepath '' -cp "$tmp:$cp" -d "$tmp/previous" "$tmp"/previous/*.java
fi
cd "$tmp"
if [[ ${2:-} == --playback || $tracks == true ]]; then
    front="$game/mods/exile_frontier.jar"
    play=(java -ea -Xbatch -Xmx224m -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:MarkSweepAlwaysCompactCount=1)
    "${play[@]}" -cp "$tmp:$cp" CheckColdClips
    "${play[@]}" -cp "$tmp:$cp" CheckCompactAnimationKeys
    "${play[@]}" -cp "$tmp:$cp" CheckPlayback weave samples
    if [[ $tracks == true ]]; then
        if [[ $paired == true ]]; then
            cp play.json previous/
            (cd previous && "${play[@]}" -cp "$tmp/previous:$tmp:$cp" CheckPlayback weave)
            for input in "$front" "$game"; do
                for compact in false true; do
                    "${play[@]}" -Dexilecraft.compact="$compact" -cp "$tmp" CheckPlaybackPair "$input" \
                        "$tmp/previous/woven:$tmp/previous:$tmp:$cp" "$tmp/woven:$tmp:$cp" "$2"
                done
            done
            exit 0
        fi
        "${play[@]}" -cp "$tmp:$cp" CheckAnimationLoad "$game" candidate
        for input in "$game" "$front"; do
            "${play[@]}" -cp "$tmp/woven:$tmp:$cp" CheckPlayback verify "$input"
            for pair in "false previous" "false index" "true index" "true previous"; do
                read -r compact mode <<< "$pair"
                path="$tmp:$cp"
                if [[ $mode == previous ]]; then
                    path="$tmp/previous:$path"
                    if [[ $2 == --linear ]]; then mode=warm; fi
                fi
                echo "compact=$compact mode=$mode"
                "${play[@]}" -Dexilecraft.compact="$compact" -cp "$tmp/woven:$path" CheckPlayback "$mode" "$input" "$2"
            done
        done
        exit 0
    fi
    "${play[@]}" -cp "$tmp/woven:$tmp:$cp" CheckPlayback verify "$front"
    for pair in "false base" "false index" "true index" "true base" "false fallback"; do
        read -r compact mode <<< "$pair"
        path="$tmp:$cp"
        if [[ $mode != base ]]; then path="$tmp/woven:$path"; fi
        echo "compact=$compact mode=$mode"
        "${play[@]}" -Dexilecraft.compact="$compact" -cp "$path" CheckPlayback "$mode" "$front"
    done
    exit 0
fi
heap=384m
if [[ ${2:-} == --meshes || ${2:-} == --skeletons || ${2:-} == --attachments ]]; then heap=220m; fi
jvm=(java -ea "-Xmx$heap" -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:MarkSweepAlwaysCompactCount=1 -cp "$tmp/woven:$tmp:$cp")
"${jvm[@]}" CheckBoneMatrices weave
"${jvm[@]}" CheckBoneMatrices
if [[ ${2:-} == --skeletons || ${2:-} == --attachments ]]; then
    previous=(java -ea "-Xmx$heap" -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:MarkSweepAlwaysCompactCount=1
        -cp "$tmp/previous/woven:$tmp/previous:$tmp:$cp")
    (cd previous && "${previous[@]}" CheckBoneMatrices weave)
    "${jvm[@]}" CheckMeshCache "$game" verify
    for compact in false true; do
        echo "compact=$compact"
        if [[ $2 == --attachments ]]; then
            "${previous[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" attachment-previous
            "${jvm[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" attachment-current
            continue
        fi
        "${previous[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" direct-previous
        "${jvm[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" direct-current
        "${previous[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" lookup-previous
        "${jvm[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" lookup-current
    done
    exit 0
fi
if [[ ${2:-} == --meshes ]]; then
    "${jvm[@]}" CheckMeshCache "$game" verify
    for compact in false true; do
        echo "compact=$compact"
        "${jvm[@]}" -Dexilecraft.compact="$compact" CheckMeshCache "$game" candidate
    done
    exit 0
fi
"${jvm[@]}" CheckCompactAnimationKeys
"${jvm[@]}" CheckColdClips
"${jvm[@]}" CheckAnimationLoad "$game" candidate
for mode in verify baseline candidate; do
    "${jvm[@]}" CheckPunchyGeometry "$game" "$mode"
    "${jvm[@]}" CheckMeshCache "$game" "$mode"
done
"${jvm[@]}" CheckMeshCache "$game" owners
"${jvm[@]}" CheckMeshCache "$game" counts
