#!/usr/bin/env bash
# Offline Java 21. Pass --variants after the game directory for the optional stack comparison.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
jars=("$game"/mods/{modernfix-neoforge-5.28.0+mc1.21.1,accessories-neoforge-1.1.0-beta.54+1.21.1,lithium-neoforge-0.15.4+mc1.21.1,ferritecore-7.0.3-neoforge,owo-lib-neoforge-0.12.15.6-beta.1+1.21}.jar)
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "${jars[@]}"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" mods/exile-core/src/main/resources/exile_core.compat.mixins.json "${jars[@]}" <<'PYTHON'
import json, pathlib, sys, zipfile
out, core, *mods = sys.argv[1:]
def emit(name, config, hooks, side="mixins"):
    for hook in hooks:
        assert config[side].count(hook) == 1 and (side != "client" or hook not in config["mixins"]), hook
    part = dict(required=True, package=config["package"], compatibilityLevel="JAVA_21", minVersion="0.8", mixins=hooks)
    (pathlib.Path(out)/(name+".json")).write_text(json.dumps(part))
settings = [
    ("modern", "modernfix-modernfix.mixins.json", ["perf.ingredient_item_deduplication.PatchedDataComponentMapAccessor"]),
    ("accessories", "accessories-common.mixins.json", ["PatchedDataComponentMapMixin"]),
    ("lithium", "lithium.mixins.json", ["util.item_component_and_count_tracking.PatchedDataComponentMapMixin"]),
    ("ferrite", "ferritecore.datacomponents.mixin.json", ["PatchedDataComponentMapMixin"]),
    ("owo", "owo.mixins.json", ["ext.ComponentMapImplAccessor","ext.ComponentMapImplMixin","ext.ItemStackMixin"]),
]
for jar, (key, filename, hooks) in zip(mods, settings, strict=True):
    with zipfile.ZipFile(jar) as z:
        emit(key, json.loads(z.read(filename)), hooks)
config=json.loads(pathlib.Path(core).read_text())
base=["ferritecore.CompactEmptyPatchMixin"]
emit("baseline",config,base,"client")
emit("lazy",config,base+["owo.DerivedComponentsMixin"],"client")
PYTHON
compile=(javac -J-Xmx160m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none -sourcepath '' --release 21 -cp "$cp")
"${compile[@]}" -d "$out" "$core"/mixin/compat/{ferritecore/CompactEmptyPatchMixin,owo/DerivedComponentsMixin}.java
"${compile[@]}" -d "$out" tools/perf/frames/OfflineMixin.java tools/perf/components/*.java
"${compile[@]}" -d "$out/options" "$core"/compat/{DeferredScreens,MeasuredLabels,MonitorCaptions,RegistrySuppliers,StateTraitLayout,StateViews,MixinAudit,MixinAuditExtension}.java \
    "$core"/mixin/compat/CompatMixinPlugin.java tools/perf/options/{ModFileInfo,LoadingModList,CheckOptimizationOptions}.java
cd "$out"
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx164m)
"${jvm[@]}" -cp "$out/options:$cp" CheckOptimizationOptions
"${jvm[@]}" -cp "$cp:$out" WeaveComponents sites
for mode in baseline lazy; do
    "${jvm[@]}" -cp "$out:$cp" WeaveComponents "$mode"
done
for pair in "false baseline" "false lazy" "true lazy" "true baseline"; do
    read -r compact mode <<< "$pair"
    "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "$out/$mode:$out:$cp" CheckComponents "$mode"
done

if [[ ${2:-} == --variants ]]; then
    # Separate VMs for each treatment. Keep the same patched component implementation in each pair.
    vm=(java -ea -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseG1GC -XX:-UseTLAB
        -Xms384m -Xmx384m -cp "$out/lazy:$out:$cp")
    for compact in false true; do
        for trial in '4000 8 false' '4000 8 true' '16384 64 false'; do
            read -r count width extra <<< "$trial"
            for patch in false true; do
                "${vm[@]}" "-Dexilecraft.compact=$compact" "-Dvariants=$count" "-Dwidth=$width" \
                    CheckVariantStacks "$patch" "$extra"
            done
        done
    done
fi
