#!/usr/bin/env bash
# Compare retained ID storage without launching the client or modifying its files.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp=$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")
for jar in "$dev"/artifacts/*-merged.jar "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/punchy-3.2c-*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
python3 - "$game" "$out" <<'PY'
import hashlib, json, os, re, sys, zipfile
from pathlib import Path

game, out = map(Path, sys.argv[1:])
states = set()
pattern = re.compile(r'assets/([a-z0-9_.-]+)/(blockstates/[a-z0-9_/.-]+\.json)')

def add(name):
    match = pattern.fullmatch(name)
    if match:
        states.add(':'.join(match.groups()))

for jar in (game / 'mods').glob('*.jar'):
    with zipfile.ZipFile(jar) as z:
        for name in z.namelist():
            if '/blockstates/' in name:
                add(name)
print('archives', len(states))
for assets in (game / 'dynamic-resource-pack-cache').glob('*/assets'):
    for directory in assets.glob('*/blockstates'):
        for root, _, files in os.walk(directory):
            for filename in files:
                add((Path(root) / filename).relative_to(assets.parent).as_posix())

with zipfile.ZipFile(game / 'mods/exile_core.jar') as z:
    items = json.loads(z.read('assets/exile_core/makeup.json'))['items']
for name, ids in [('states', states), ('items', items)]:
    data = ('\n'.join(sorted(ids)) + '\n').encode('ascii')
    (out / (name + '.txt')).write_bytes(data)
    print(name, len(ids), hashlib.sha256(data).hexdigest())
PY
javac -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/{optional/PunchyExportSnapshot,perf/{PackedMap,ModelFile,ModelFiles,VariantNames}}.java \
    "$core"/mixin/compat/{modernfix/ResourceAccess,punchy/CompactTuningMixin}.java tools/perf/CheckPathHeap.java
cd "$out"
java -ea -Xmx512m -XX:ActiveProcessorCount=1 -XX:+UseG1GC -XX:+UseStringDeduplication -cp "$out:$cp" CheckPathHeap
