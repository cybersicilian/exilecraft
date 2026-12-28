#!/usr/bin/env bash
# Java 21, pinned client and ModDev caches. Run only in an offline test process.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$deps"/org.jetbrains.kotlin/kotlin-stdlib/2.0.21/*/kotlin-stdlib-2.0.21.jar \
    "$game"/mods/{exile_core,superbwarfare-0.8.9.2-*}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json > "$out/language.json" <<'PYTHON'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
names = ["superbwarfare.ClientLanguageAccess", "superbwarfare.FallbackTextMixin"]
for name in names:
    if config["client"].count(name) != 1 or name in config["mixins"]:
        raise SystemExit("Expected client mixin " + name)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=names), sys.stdout)
PYTHON
javac -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/mixin/compat/superbwarfare/{ClientLanguageAccess,FallbackTextMixin}.java \
    "$core/client/perf/SharedText.java" "$core/chemistry/MakeupData.java" \
    tools/perf/frames/OfflineMixin.java tools/perf/{CheckSharedText,CheckFallbackText,CheckMakeupRows}.java
cd "$out"
jvm=(java -ea -Xmx512m -XX:ActiveProcessorCount=1 -XX:+UseG1GC -XX:+UseStringDeduplication)
"${jvm[@]}" -cp "$out:$cp" CheckSharedText
for compact in false true; do
    "${jvm[@]}" -Dexilecraft.compact="$compact" -Dexilecraft.experiment.denseFallback=true \
        -cp "$out:$cp" CheckSharedText
done
"${jvm[@]}" -cp "$out:$cp" CheckFallbackText transform
"${jvm[@]}" -cp "$out:$cp" CheckFallbackText false
"${jvm[@]}" -cp "transformed:$out:$cp" CheckFallbackText true
"${jvm[@]}" -Dexilecraft.compact=true -Dexilecraft.experiment.denseFallback=true \
    -cp "transformed:$out:$cp" CheckFallbackText true
"${jvm[@]}" -cp "$out:$cp" com.cybersicilian.exile_core.chemistry.CheckMakeupRows true
"${jvm[@]}" -Dexilecraft.compact=true -Dexilecraft.experiment.makeupSymbols=true \
    -cp "$out:$cp" com.cybersicilian.exile_core.chemistry.CheckMakeupRows true
if [[ ${2:-} == --measure ]]; then
    for lang in en_us es_es; do
        for share in false true true false false true; do
            "${jvm[@]}" --add-opens java.base/java.lang=ALL-UNNAMED -cp "$out:$cp" \
                CheckSharedText "$game/mods" "$lang" "$share"
        done
    done
fi
if [[ ${2:-} == --retained ]]; then
    for enabled in false true true false; do
        printf 'denseFallback=%s\n' "$enabled"
        "${jvm[@]}" -Dexilecraft.compact=true -Dexilecraft.experiment.denseFallback="$enabled" \
            --add-opens java.base/java.lang=ALL-UNNAMED -cp "$out:$cp" \
            CheckSharedText "$game/mods" en_us true
        printf 'makeupSymbols=%s\n' "$enabled"
        "${jvm[@]}" -Dexilecraft.compact=true -Dexilecraft.experiment.makeupSymbols="$enabled" \
            -cp "$out:$cp" com.cybersicilian.exile_core.chemistry.CheckMakeupRows true
    done
fi
