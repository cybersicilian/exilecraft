#!/usr/bin/env bash
# No client. Load only the JSON scanner with the actual Flerovium reader in both arms.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$game"/mods/flerovium-neoforge-1.21.1-1.2.0-all.jar "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
cat > "$out/reader.json" <<'JSON'
{"required":true,"package":"com.moepus.flerovium.mixins","minVersion":"0.8","compatibilityLevel":"JAVA_21","mixins":["Misc.SimpleJsonResourceReloadListenerRetainedReaderMixin"]}
JSON
cat > "$out/text.json" <<'JSON'
{"required":true,"package":"com.cybersicilian.exile_core.mixin.compat","minVersion":"0.8","compatibilityLevel":"JAVA_21","mixins":["neoforge.RecipeTextMixin"]}
JSON
javac -J-Xmx150m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/budget/RecipeText.java "$core"/mixin/compat/neoforge/RecipeTextMixin.java \
    "$root"/tools/perf/{frames/OfflineMixin,InstalledAssets}.java tools/perf/CheckDataText.java
cd "$out"
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 -Xmx192m)
if [[ ${2:-} == --all ]]; then
    "${jvm[@]}" -cp "$out:$cp" CheckDataText all "$game/mods"
    exit
fi
for mode in control shared; do
    "${jvm[@]}" -cp "$out:$cp" CheckDataText "$mode" weave
    "${jvm[@]}" -Dexilecraft.experiment.recipeScalars=true -cp "$out/$mode:$out:$cp" CheckDataText "$mode" checks
    for compact in false true; do
        "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "$out/$mode:$out:$cp" CheckDataText "$mode" "$game/mods"
    done
done
