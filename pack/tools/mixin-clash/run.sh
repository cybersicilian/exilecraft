#!/usr/bin/env bash
# Static mixin clash scan: one mod (or a comma list) against the rest of a mods folder.
#   pack/tools/mixin-clash/run.sh immersive_portals            # vs everything else in pack-run/client/mods
#   pack/tools/mixin-clash/run.sh immersive_portals sable,cosmonautics,create-aeronautics
# Lines marked CRASH need a patch before both mods can load; LOST means one mod's hook is silently discarded; CHECK
# needs a boot to tell (injector ordering). It cannot see mixin plugins that skip mixins at load, so confirm by booting.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
MODS="${MODS:-$ROOT/pack-run/client/mods}"
ASM="$(find "$HOME/.gradle/caches/modules-2" -name 'asm-9.*.jar' ! -name '*sources*' | sort -V | tail -1)"
[ -n "$ASM" ] || { echo "No ASM jar in the Gradle cache; build mods/exile-compat once first." >&2; exit 1; }
pick() { local out=() p; IFS=, read -ra pats <<< "$1"; for p in "${pats[@]}"; do out+=("$MODS"/"$p"*.jar); done; (IFS=,; echo "${out[*]}"); }
A="$(pick "$1")"
if [ $# -ge 2 ]; then B="$(pick "$2")"
else B="$(ls "$MODS"/*.jar | grep -v -F -e "$(echo "$1" | tr , '\n' | sed "s|^|$MODS/|")" | paste -sd, -)"; fi
exec java -cp "$ASM" "$(dirname "$0")/MixinClash.java" "$A" "$B"
