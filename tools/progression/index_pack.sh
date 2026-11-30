#!/usr/bin/env bash
# Build the whole pack's content index for tools/progression/build.py --index and the checkers.
#
#   tools/progression/index_pack.sh OUT_DIR [PACK_RUN]
#
# PACK_RUN (default: pack-run at the repository root) is what pack/tools/boot-test.sh installs: every client jar in
# PACK_RUN/client/mods, plus the server-only ones in PACK_RUN/server/mods, and NeoForge from the server's libraries.
# Minecraft's own client jar comes from the vanilla launcher (MC_JAR overrides it); the forks we build from source
# (Tide) and our own mods are indexed from their resource roots. Check PACK_RUN/client/mods against pack/mods first:
# an index that misses a mod empties that mod's rows in every generated file.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="${1:?usage: index_pack.sh OUT_DIR [PACK_RUN]}"
RUN="${2:-$ROOT/pack-run}"
MC_JAR="${MC_JAR:-$HOME/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar}"

[ -d "$RUN/client/mods" ] || { echo "no $RUN/client/mods: run pack/tools/boot-test.sh first" >&2; exit 1; }
[ -f "$MC_JAR" ] || { echo "no Minecraft 1.21.1 client jar at $MC_JAR (set MC_JAR)" >&2; exit 1; }
NEO=$(ls "$RUN"/server/libraries/net/neoforged/neoforge/*/neoforge-*-universal.jar 2>/dev/null | tail -1)
[ -n "$NEO" ] || { echo "no NeoForge universal jar under $RUN/server/libraries" >&2; exit 1; }

# every manifest jar must be installed (packwiz names the file in each .pw.toml). A client-only mod can't register
# items or blocks (the server would not know them), so a missing one is only noted.
missing="" clientonly=""
for t in "$ROOT"/pack/mods/*.pw.toml; do
  f=$(sed -n 's/^filename = "\(.*\)"$/\1/p' "$t")
  [ -f "$RUN/client/mods/$f" ] || [ -f "$RUN/server/mods/$f" ] && continue
  if grep -q '^side = "client"' "$t"; then clientonly+=$'\n'"  $f"; else missing+=$'\n'"  $f"; fi
done
[ -z "$clientonly" ] || echo "note: client-only jars not installed (no content to index):$clientonly" >&2
[ -z "$missing" ] || echo "warning: not installed (their mods drop out of the index):$missing" >&2

args=("$RUN/client/mods")
for j in "$RUN"/server/mods/*.jar; do [ -f "$RUN/client/mods/$(basename "$j")" ] || args+=("$j"); done
args+=("$MC_JAR" "$NEO")
for r in "$ROOT"/mods/tide/src/main/resources "$ROOT"/mods/tide/src/main/resources-1.21.1 \
         "$ROOT"/mods/tide/src/generated-1.21.1/resources "$ROOT"/mods/tide/src/generated-1.21.1/neoforge-resources \
         "$ROOT"/mods/exile-*/src/main/resources \
         "$ROOT"/mods/resource-nodes/src/main/resources "$ROOT"/mods/resource-nodes/src/generated/resources; do
  case "$r" in *exile-lens*) continue ;; esac   # dev-only, not in the pack
  [ -d "$r" ] && args+=("$r")
done
rm -rf "$OUT"
python3 "$ROOT/tools/progression/index_jars.py" "$OUT" "${args[@]}"
echo "indexed $(($(wc -l < "$OUT/index.tsv") - 1)) jars and resource roots into $OUT"
