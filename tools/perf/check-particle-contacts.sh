#!/usr/bin/env bash
# Offline Java 21. Use Sable's actual particle mixin and MixinSquared.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
compat=mods/exile-compat/src/main/java/com/cybersicilian/exile/compat
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
sable="$game/mods/sable-neoforge-1.21.1-2.0.6.jar"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$sable"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
unzip -p "$sable" META-INF/jarjar/sable-companion-common-1.21.1-1.6.0.jar > "$out/companion.jar"
unzip -p "$game/mods/exile_compat.jar" META-INF/jarjar/mixinsquared-neoforge-0.3.9.jar > "$out/platform.jar"
unzip -p "$out/platform.jar" META-INF/jars/MixinSquared-0.3.9.jar > "$out/squared.jar"
cp="$out:$out/companion.jar:$out/squared.jar:$cp"
python3 - "$sable" "$out" mods/exile-compat/src/main/resources/exile_compat.mixins.json <<'PYTHON'
import json, pathlib, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as jar:
    sable = json.loads(jar.read("sable.mixins.json"))
compat = json.loads(pathlib.Path(sys.argv[3]).read_text())
for name, config, hook in [("base", sable, "particle.ParticleMixin"), ("share", compat, "sable.ParticleContactsMixin")]:
    if config["client"].count(hook) != 1 or hook in config["mixins"]:
        raise SystemExit("Missing or misplaced hook " + hook)
    subset = {k: config[k] for k in ("required", "package", "minVersion", "compatibilityLevel")}
    subset["mixins"] = [hook]
    (pathlib.Path(sys.argv[2]) / (name + ".json")).write_text(json.dumps(subset))
PYTHON
javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp:$game/mods/exile_compat.jar" -d "$out" \
    "$compat"/{CompatPatch,CompatMixinPlugin,ParticleContacts,mixin/sable/ParticleContactsMixin}.java \
    tools/perf/options/{LoadingModList,ModFileInfo}.java tools/perf/frames/OfflineMixin.java tools/perf/CheckParticleContacts.java
cd "$out"
# Tier 1 exposes constructor costs. Recheck with the optimizing compiler for escape analysis.
for tier in -XX:TieredStopAtLevel=1 -Xbatch; do
    echo "JVM $tier"
    for mode in stock shared; do
        java "$tier" -Xmx192m -XX:ActiveProcessorCount=1 -ea -cp "$cp" CheckParticleContacts "$mode"
    done
done
