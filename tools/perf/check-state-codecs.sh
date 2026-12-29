#!/usr/bin/env bash
# Java 21 and cached ModDev jars. Optional second argument is the published .8 directory. Private codec replay only, no game or registries.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the installed .minecraft directory}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$root" "$game" "$out" "${@:2}" <<'PY'
import hashlib, json, sys, tomllib, zipfile
from pathlib import Path
root, game, out = map(Path, sys.argv[1:4])
pin = tomllib.loads((root / "pack/mods/modernfix.pw.toml").read_text())
jar = game / "mods" / pin["filename"]
assert jar.name == "modernfix-neoforge-5.28.0+mc1.21.1.jar"
assert hashlib.sha512(jar.read_bytes()).hexdigest() == pin["download"]["hash"]
if len(sys.argv) > 4:
    sys.path.insert(0, str(root / "tools/perf/state-memory"))
    from stack import published
    pins = published(Path(sys.argv[4]), out)
    assert pins["mods/" + jar.name] == ("sha512", pin["download"]["hash"])
(out / "dependency").write_text(str(jar))
with zipfile.ZipFile(jar) as z:
    config = json.loads(z.read("modernfix-modernfix.mixins.json"))
hook = "perf.state_definition_construct.StateDefinitionMixin"
assert hook in config["mixins"]
core = json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
trial = "neoforge.StateCodecsMixin"
assert core["client"].count(trial) == 1 and trial not in core["mixins"]
for file, source, key in [("modern", config, hook), ("trial", core, trial)]:
    data = {k:source[k] for k in ("required","minVersion","package","compatibilityLevel") if k in source}
    (out / (file+".json")).write_text(json.dumps(dict(data, mixins=[key])))
PY
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
[[ "$cp" == *"/com.mojang/datafixerupper/8.0.16/"* ]] || { echo "Expected DFU 8.0.16" >&2; exit 1; }
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$(cat "$out/dependency")" "$game/mods/exile_core.jar"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
compiler=(javac -J-Xmx144m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$root/tools/perf/frames/OfflineMixin.java" \
    "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,neoforge/StateCodecsMixin}.java \
    "$core/client/perf/DeferredStateCodec.java" tools/perf/state-codecs/*.java
"${compiler[@]}" -cp "$out:$cp" -d "$out/options" tools/perf/options/CheckOptimizationOptions.java \
    "$root"/tools/perf/options/{LoadingModList,ModFileInfo}.java
cd "$out"
jvm=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -ea -Xmx128m)
"${jvm[@]}" -cp "$out/options:$out:$cp" CheckOptimizationOptions
"${jvm[@]}" -cp "$out:$cp" WeaveCodecs modern.json
modes=(control test)
if [[ -f exile_core.jar ]]; then
    "${jvm[@]}" -Dpublished=true -cp "$out/exile_core.jar:$out:$cp" WeaveCodecs modern.json trial.json
    modes=(control published test)
fi
"${jvm[@]}" -cp "$out:$cp" WeaveCodecs modern.json trial.json
for distinct in false true; do
    for mode in "${modes[@]}"; do
        classes="$out/$mode:$out:$cp"
        if [[ $mode == published ]]; then classes="$out/$mode:$out/exile_core.jar:$out:$cp"; fi
        "${jvm[@]}" -cp "$classes" CheckCodecs "$mode" "$distinct"
        if [[ $mode != control ]]; then cmp control.txt "$mode.txt"; fi
    done
done
"${jvm[@]}" -cp "$out/negative:$out:$cp" CheckCodecs negative
cmp control.txt negative.txt
shasum -a 256 control.txt
echo "PASS identical JSON, compressed JSON, binary NBT, state identity, both defaults, custom properties and first access"
