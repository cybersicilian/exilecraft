#!/usr/bin/env bash
# Compare Quark as shipped, the former Compact wrapper, and both current profiles offline.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
quark="$game/mods/Quark-4.1-489.jar"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$quark"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services" "$out/old"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" mods/exile-core/src/main/resources/exile_core.compat.mixins.json "$quark" <<'PY'
import hashlib,json,pathlib,sys,tomllib,zipfile
out,core,jar=map(pathlib.Path,sys.argv[1:])
pin=tomllib.loads(pathlib.Path('pack/mods/quark.pw.toml').read_text())
assert pin['filename']==jar.name and hashlib.sha512(jar.read_bytes()).hexdigest()==pin['download']['hash']
def emit(name,config,hook,side='mixins',**settings):
    assert config[side].count(hook)==1
    part=dict(required=True, package=config['package'], compatibilityLevel='JAVA_21', minVersion='0.8',
              mixins=[hook],**settings)
    (out/(name+'.json')).write_text(json.dumps(part))
with zipfile.ZipFile(jar) as z:
    emit('quark',json.loads(z.read('quark.mixins.json')), 'ItemStackMixin')
config=json.loads(core.read_text())
emit('previous',config,'quark.CompactTooltipMixin','client')
emit('current',config,'quark.CompactTooltipMixin','client',plugin=config['plugin'])
PY
compile=(javac -J-Xmx160m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none -sourcepath '' --release 21)
for src in client/perf/DeferredHashMap mixin/compat/quark/CompactTooltipMixin; do
    git show "d858eb213e:$core/$src.java" > "$out/old/${src##*/}.java"
done
"${compile[@]}" -cp "$cp" -d "$out/old" "$out"/old/*.java
"${compile[@]}" -cp "$cp" -d "$out" "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews,MixinAudit,MixinAuditExtension}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,quark/CompactTooltipMixin}.java tools/perf/options/*.java \
    tools/perf/frames/OfflineMixin.java tools/perf/tooltips/WeaveTooltips.java
# Stand-ins for registry-dependent parameter types only.
echo 'package org.violetmoon.quark.content.client.resources; public enum AttributeSlot { POTION }' > "$out/AttributeSlot.java"
echo 'package net.minecraft.world.entity.ai.attributes; public record Attribute(String name) {}' > "$out/Attribute.java"
echo 'package net.minecraft.world.entity.ai.attributes; public record AttributeModifier(int id) {}' > "$out/AttributeModifier.java"
"${compile[@]}" -cp "$cp" -d "$out" "$out"/Attribute*.java
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MarkSweepDeadRatio=0 -Xms164m -Xmx164m)
(
    cd "$out"
    "${jvm[@]}" -cp "$out:$cp" CheckOptimizationOptions
    for mode in stock previous compact standard; do
        path="$out:$cp"
        if [[ $mode = previous ]]; then path="$out/old:$path"; fi
        "${jvm[@]}" -cp "$path" WeaveTooltips "$mode"
    done
)
"${compile[@]}" -cp "$out/stock:$out:$cp" -d "$out" tools/perf/tooltips/CheckTooltips.java
cd "$out"
for mode in stock previous compact standard; do
    "${jvm[@]}" -cp "$out/$mode:$out:$out/old:$cp" CheckTooltips "$mode"
done
