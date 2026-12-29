#!/usr/bin/env bash
# Java 21, Python 3.11+, hidden desktop GL context. No launcher or game.
set -euo pipefail
cd "$(dirname "$0")/../.."
usage() {
    echo "Usage: $0 GAME [--mac-footprint|--mac-idle-control|--mac-swap|--mac-stencil|--mac-screen|--mac-combined|--mac-combined-hd|--mac-warm]" >&2
    exit 2
}
[[ $# -eq 1 || $# -eq 2 ]] || usage
color=false
case "${2:-}" in
    --mac-swap|--mac-stencil|--mac-screen|--mac-combined|--mac-combined-hd|--mac-warm) color=true ;;
    --mac-footprint|--mac-idle-control) ;;
    "") [[ $# -eq 1 ]] || usage ;;
    *) usage ;;
esac
game=$(cd "${1:?Pass the .minecraft directory or a matching mods fixture root}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
jar="$game/mods/alexscaves-1.1.3-neoforge+1.21.1.jar"
cp="$out:$jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
mkdir -p "$out/META-INF/services" "$out/test"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out" "$jar" <<'PY'
import hashlib, json, pathlib, sys, tomllib, zipfile
out, jar = map(pathlib.Path, sys.argv[1:])
pin = tomllib.loads(pathlib.Path("pack/mods/alexs-caves-continued.pw.toml").read_text())
with jar.open("rb") as f:
    assert jar.name == pin["filename"] and hashlib.file_digest(f,"sha512").hexdigest() == pin["download"]["hash"]
with zipfile.ZipFile(jar) as z:
    for name in ("irradiated","hologram","purple_witch"):
        chain = json.loads(z.read("assets/alexscaves/shaders/post/"+name+".json"))
        assert chain["targets"] == ["swap","final"]
        assert [(p["intarget"],p["outtarget"]) for p in chain["passes"]] == [("final","swap"),("swap","final")] * 2
        assert not any("auxtargets" in p for p in chain["passes"])
source = json.loads(pathlib.Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
hooks = ["alexscaves.CavePostChainMixin", "alexscaves.CaveTargetMixin"]
for h in hooks + ["alexscaves.CaveSwapMixin","neoforge.ScreenEffectsMixin"]:
    assert source["client"].count(h)==1 and h not in source["mixins"]
cfg = {k:source[k] for k in ("required", "minVersion", "package", "compatibilityLevel")}
(out/"caves.json").write_text(json.dumps(dict(cfg,mixins=hooks)))
(out/"swap.json").write_text(json.dumps(dict(cfg,mixins=["alexscaves.CaveSwapMixin","neoforge.ScreenEffectsMixin"])))
PY
for entry in "$dev"/artifacts/neoforge-21.1.267{,-merged,-client-extra-aka-minecraft-resources}.jar \
    "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$entry" ]] || { echo "Missing dependency $entry" >&2; exit 1; }
    cp="$cp:$entry"
done
compile=(javac -J-Xmx320m -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '' -cp "$cp")
"${compile[@]}" -d "$out" "$core"/client/perf/{CavePostChain,CaveSwapTarget,TargetBindings,CaveOutput}.java \
    "$core"/mixin/compat/alexscaves/{CavePostChainMixin,CaveTargetMixin,CaveSwapMixin}.java "$core"/mixin/compat/neoforge/ScreenEffectsMixin.java tools/perf/frames/OfflineMixin.java
"${compile[@]}" -d "$out/test" tools/perf/caves/*.java \
    "$core"/mixin/compat/CompatMixinPlugin.java "$core"/compat/{DeferredScreens,MixinAudit,MixinAuditExtension,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    tools/perf/options/{CheckOptimizationOptions,LoadingModList,ModFileInfo}.java
(cd "$out"; java -Xmx164m -XX:ActiveProcessorCount=1 -ea -cp "$out/test:$cp" CheckCaveGates)
(cd "$out"; java -Xmx164m -XX:ActiveProcessorCount=1 -ea -cp "$out/test:$cp" WeaveSwap)
if [[ $# -eq 2 ]]; then
    if [[ "$color" == true ]]; then cp="$out/swap:$cp"; fi
    perf="$PWD/tools/perf"
    cd "$out"
    if [[ $2 == --mac-warm ]]; then
        python3 -B "$perf/measure_warm_caves.py" "$out/test:$cp"
        exit
    fi
    python3 -B "$perf/cave_physical.py" "$out/test:$cp" "$2"
    exit
fi
cd "$out"
cp="$out/count:$cp"
args=(-Xmx320m -XX:ActiveProcessorCount=1 -ea -Djava.awt.headless=true)
if [[ $(uname -s) == Darwin ]]; then args+=(-XstartOnFirstThread); fi
java "${args[@]}" -cp "$out/test:$cp" CheckCaveGL
java "${args[@]}" -Dfixture.swap=true -cp "$out/test:$out/swap:$cp" CheckCaveGL
for compact in false true; do
    java "${args[@]}" -Dexilecraft.compact="$compact" -Dfixture.swap=true -cp "$out/test:$out/swap:$cp" CheckCaveGL check
done
