#!/usr/bin/env bash
# Java 21. Weave the pinned jar in a disposable folder and run both classpaths offline.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$root/mods/exile-core/dist/exile_core.jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for f in "$dev"/artifacts/neoforge-21.1.267{,-merged}.jar "$game"/mods/alexscaves-1.1.3-neoforge+1.21.1.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f $f ]] || { echo "Missing $f" >&2; exit 1; }
    cp="$f:$cp"
done
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out/colors.json" "$game/mods/alexscaves-1.1.3-neoforge+1.21.1.jar" \
    "$dev/artifacts/neoforge-21.1.267-client-extra-aka-minecraft-resources.jar" <<'PY'
import json, pathlib, sys, zipfile
with zipfile.ZipFile(sys.argv[2]) as caves, zipfile.ZipFile(sys.argv[3]) as mc:
    biomes = [json.loads(caves.read(n)) for n in sorted(caves.namelist())
              if n.startswith('data/alexscaves/worldgen/biome/') and n.endswith('.json')]
    assert len(biomes) == 6
    biomes += [json.loads(mc.read(f'data/minecraft/worldgen/biome/{n}.json')) for n in ('plains', 'lush_caves')]
    with pathlib.Path(sys.argv[1]).with_name('colors.txt').open('w') as out:
        for biome in biomes:
            print(*(biome['effects'][k] for k in ('fog_color', 'water_fog_color', 'sky_color')), file=out)
cfg = json.loads(pathlib.Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
hooks = ['alexscaves.BiomeColorAccess', 'alexscaves.BiomeColorMixin', 'alexscaves.BiomeRgbMixin']
for hook in hooks:
    assert cfg['client'].count(hook) == 1 and hook not in cfg['mixins']
subset = {k: cfg[k] for k in ('required', 'package', 'minVersion', 'compatibilityLevel')}
pathlib.Path(sys.argv[1]).write_text(json.dumps(dict(subset, mixins=hooks)))
PY
jc=(javac -J-Xmx160m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${jc[@]}" -cp "$cp" -d "$out" "$root"/tools/perf/frames/OfflineMixin.java \
    "$root/$core"/compat/{DeferredScreens,MixinAudit,MixinAuditExtension,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/CompatMixinPlugin.java \
    "$root/$core"/client/perf/SkySample.java \
    "$core"/client/perf/BiomeColors.java "$core"/mixin/compat/alexscaves/Biome*.java tools/perf/biome/WeaveBiomeColors.java
jvm=(java -Xmx152m -XX:ActiveProcessorCount=1 -ea)
(cd "$out"; "${jvm[@]}" -cp "$out:$cp" WeaveBiomeColors)
"${jc[@]}" -cp "$out:$cp" -d "$out/options" "$root"/tools/perf/options/{LoadingModList,ModFileInfo}.java \
    tools/perf/options/CheckOptimizationOptions.java
(cd "$out"; "${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "$out/options:$out:$cp" CheckOptimizationOptions)
cat > "$out/LevelReader.java" <<'JAVA'
package net.minecraft.world.level;
import net.minecraft.world.level.biome.BiomeManager;
public interface LevelReader { BiomeManager getBiomeManager(); }
JAVA
cat > "$out/Biome.java" <<'JAVA'
package net.minecraft.world.level.biome;
import net.minecraft.world.phys.Vec3;
public class Biome {
    public int fog;
    private final int water, sky;
    public final Vec3 light;
    public Biome(int fog, int water, int sky) {
        this.fog = fog; this.water = water; this.sky = sky; light = Vec3.fromRGB24(sky);
    }
    public int getFogColor() { return fog; }
    public int getWaterFogColor() { return water; }
    public int getSkyColor() { return sky; }
}
JAVA
"${jc[@]}" -cp "$out/original:$out:$cp" -d "$out/test" "$out"/{LevelReader,Biome}.java tools/perf/biome/CheckBiomeColors.java
cd "$out"
for compact in false true; do
    modes=(original blend woven)
    [[ $compact == false ]] || modes=(woven blend original)
    for mode in "${modes[@]}"; do
        entry="$mode"
        if [[ $mode == blend ]];then entry="original:woven"; fi
        echo "start $compact $mode"
        "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "test:$entry:$out:$cp" CheckBiomeColors "$mode.bin" |tee "$mode.log"
        cut -d' ' -f1-5 "$mode.log" > "$mode.result"
    done
    cmp original.bin woven.bin
    cmp original.bin blend.bin
    cmp original.result woven.result
    cmp original.result blend.result
    awk '$1=="sample" && $2==8 && $3==16384 {print $6}' original.log woven.log |
        awk 'NR==1 {baseline=$1} NR==2 {improved=$1} END {exit !(NR==2 && improved < baseline / 2)}'
done
