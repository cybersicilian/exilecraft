#!/usr/bin/env bash
# Java 21, installed .7 jars and cached ModDev dependencies. No game, Gradle or item registry.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
superb="$game/mods/superbwarfare-0.8.9.2-hotfix-mc1.21.1-e0c2b27f.jar"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$deps"/org.jetbrains.kotlin/kotlin-stdlib/2.0.21/*/kotlin-stdlib-2.0.21.jar \
    "$game"/mods/geckolib-neoforge-1.21.1-4.9.5.jar "$superb"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json > "$out/names.json" <<'PY'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
hook = 'superbwarfare.AttachmentNameMixin'
assert config['client'].count(hook) == 1 and hook not in config['mixins']
json.dump(dict(required=True, minVersion=config['minVersion'], package=config['package'],
               compatibilityLevel=config['compatibilityLevel'], mixins=[hook]), sys.stdout)
PY
# Supply just the selected indices. Use the real AttachmentType enum, GeoBone and ItemModelHelper.
cat > "$out/GunData.java" <<'JAVA'
package com.atsuishio.superbwarfare.data.gun;
public final class GunData {
    private static final GunData DATA = new GunData();
    public static int selected;
    public final com.atsuishio.superbwarfare.data.gun.subdata.Attachment attachment =
            new com.atsuishio.superbwarfare.data.gun.subdata.Attachment();
    public final com.atsuishio.superbwarfare.data.gun.value.IntValue selectedAmmoType =
            new com.atsuishio.superbwarfare.data.gun.value.IntValue();
    public static GunData from(net.minecraft.world.item.ItemStack ignored) { return DATA; }
}
JAVA
cat > "$out/Attachment.java" <<'JAVA'
package com.atsuishio.superbwarfare.data.gun.subdata;
public final class Attachment {
    public int get(com.atsuishio.superbwarfare.data.gun.value.AttachmentType type) {
        return com.atsuishio.superbwarfare.data.gun.GunData.selected;
    }
}
JAVA
cat > "$out/IntValue.java" <<'JAVA'
package com.atsuishio.superbwarfare.data.gun.value;
public final class IntValue {
    public int get() { return com.atsuishio.superbwarfare.data.gun.GunData.selected; }
}
JAVA
javac -J-Xmx190m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 \
    -sourcepath '' -cp "$cp" -d "$out" "$out"/*.java \
    "$core/mixin/compat/superbwarfare/AttachmentNameMixin.java" \
    tools/perf/frames/OfflineMixin.java tools/perf/CheckAttachmentNames.java
cd "$out"
jvm=(java -ea -Xbatch -Xmx180m -XX:+UseSerialGC -XX:ActiveProcessorCount=1)
"${jvm[@]}" -cp "$out:$cp" CheckAttachmentNames weave
for compact in false true; do
    echo "compact=$compact"
    order=(original woven)
    if [[ $compact == true ]]; then order=(woven original); fi
    for mode in "${order[@]}"; do
        "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "$out/$mode:$out:$cp" CheckAttachmentNames "$mode" "$superb"
    done
    cmp original.flags woven.flags
    for held in false true; do
        old=$(cat "original-$held.bytes")
        new=$(cat "woven-$held.bytes")
        (( new >= 0 && new * 2 < old )) || { echo "Attachment allocation regression" >&2; exit 1; }
    done
done
