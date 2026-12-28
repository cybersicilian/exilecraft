#!/usr/bin/env bash
# Offline Every Compat registration test. Java 21, Python 3.11+ and installed NeoForge dependencies.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the .minecraft directory or a matching fixture}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
ec="$game/mods/everycomp-1.21-2.11.62-neoforge.jar"
moon="$game/mods/moonlight-1.21.1-3.8.5-neoforge.jar"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$out:$ec:$moon:$dev/artifacts/neoforge-21.1.267-merged.jar:$dev/artifacts/neoforge-21.1.267.jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for entry in "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar;do
  [[ -f "$entry" ]]
  cp="$cp:$entry"
done
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out" "$ec" pack/config/everycomp-hazardous.toml <<'PY'
from pathlib import Path
import hashlib,json,sys,tomllib
dest,jar,spec=map(Path,sys.argv[1:])
expected=tomllib.loads(Path('pack/mods/every-compat.pw.toml').read_text())
with jar.open("rb") as f:
    assert jar.name == expected["filename"] and hashlib.file_digest(f,"sha512").hexdigest() == expected["download"]["hash"]
data=tomllib.loads(spec.read_text())
for key in ('woodtype','leavestype','block','entryset'):
    rules=data[key]['blacklist']
    assert all(type(x) is str and len(x.splitlines())==1 for x in rules)
    (dest/key).write_text(''.join(x+'\n' for x in rules))
    print(key,len(rules))
cfg=json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
hooks=['everycomp.RegistrationRulesMixin','everycomp.PendingRulesMixin']
for hook in hooks:
    assert cfg["client"].count(hook)==1 and hook not in cfg["mixins"]
header={k:cfg[k] for k in ('package','minVersion','required','compatibilityLevel')}
(dest/'entry.json').write_text(json.dumps(dict(header,mixins=hooks)))
PY
javac -J-Xmx240m -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/LiteralRules.java "$core"/mixin/compat/everycomp/{RegistrationRules,PendingRules}Mixin.java \
    tools/perf/CheckEntryRules.java tools/perf/frames/OfflineMixin.java
cd "$out"
java -ea -Xms72m -Xmx192m -XX:ActiveProcessorCount=1 -Djava.awt.headless=true -cp "$cp" CheckEntryRules "$out" "2500"
