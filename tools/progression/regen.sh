#!/usr/bin/env bash
# Regenerate the progression ledger's outputs from the installed pack, or check that the committed ones are current.
#
#   tools/progression/regen.sh [--check] [PACK_RUN]
#
# Indexes the whole pack (index_pack.sh: pack-run's jars, Minecraft, NeoForge, Tide and our mods) into
# PACK_RUN/content-index (or REGEN_INDEX), applies the pacing overlay (pacing.py, docs/progression/pacing.json), then
# runs build.py on it. Without --check it rewrites the generated files (the
# hidden-from-the-Catalogue tag, exile_core/exile/progression/<family>.json, cuts.md, coverage.md, and Artifacts' loot held to
# the acts by tools/accessories/gen_artifact_loot.py), rebuilds cut vanilla gear in loot as Tinkers gear
# (scrub_gear_loot.py), drops loot the purpose audit finds no job for (scrub_purposeless_loot.py), runs fixup_datapack.py, folds removal files into recipe rules
# (recipe_rules.py), regenerates the shared-tag gap-fill pack (tools/tags/audit_tags.py), writes Every Compat's
# blacklist of out-of-progression woods and entry sets and lists jars outside progression (unload.py, #1105), and
# confirms a second pass would change
# nothing. With --check it writes nothing and exits 1 when any generated file differs from a
# regeneration, which is how a hand merge of those files gets caught. PACK_RUN defaults to pack-run at the repository
# root (pack/tools/boot-test.sh installs it). Never regenerate from a partial index: index_pack.sh warns about every
# pack/mods jar that isn't installed (client-only ones excepted: they can't add items), and this script stops on that
# warning unless REGEN_ALLOW_MISSING=1.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CHECK=0
if [ "${1:-}" = "--check" ]; then CHECK=1; shift; fi
RUN="${1:-$ROOT/pack-run}"
case "$RUN" in /*) ;; *) RUN="$PWD/$RUN" ;; esac
IDX="${REGEN_INDEX:-$RUN/content-index}"
case "$IDX" in /*) ;; *) IDX="$PWD/$IDX" ;; esac

if [ "$CHECK" = 1 ]; then
  python3 "$ROOT/tools/lang/power_words.py" --check-owned
fi

log=$(mktemp)
"$ROOT/tools/progression/index_pack.sh" "$IDX" "$RUN" 2>"$log" || { cat "$log" >&2; rm -f "$log"; exit 1; }
cat "$log" >&2
if grep -q "^warning: not installed" "$log" && [ "${REGEN_ALLOW_MISSING:-0}" != 1 ]; then
  echo "stopping: the index is missing pack jars (see above): install them, or set REGEN_ALLOW_MISSING=1 if none adds content" >&2
  rm -f "$log"; exit 1
fi
rm -f "$log"

cd "$ROOT"
if [ "$CHECK" = 1 ]; then
  status=0
  PACK_RUN="$RUN" python3 tools/lang/power_words.py --check-pack || status=1
  python3 tools/progression/test_wiring_routes.py --index "$IDX" || status=1
  python3 tools/progression/pacing.py check --index "$IDX" || status=1
  python3 tools/progression/build.py --index "$IDX" --check --verify || status=1
  tools/progression/generators/check_folded.sh --index "$IDX" || status=1   # #1292, #1293
  python3 tools/accessories/gen_artifact_loot.py --index "$IDX" --check || status=1
  python3 tools/progression/workshop_stock.py --check || status=1
  python3 tools/progression/recipe_rules.py check || status=1
  python3 tools/progression/check_ore_processing.py --index "$IDX" || status=1
  python3 tools/progression/test_ore_processing.py || status=1
  python3 -I tools/progression/generators/vitae/vitae_guide.py --jars "$RUN/client/mods" --check || status=1   # Scriptura Vitae drops cut content (#1366)
  python3 tools/progression/check_drawer_gates.py || status=1   # #76: catch overwritten Resonium gates
  python3 tools/progression/site_loot.py --index "$IDX" --check || status=1   # our own places' loot (tools/progression/site_loot/)
  python3 -I tools/decor/check_decor_palettes.py || status=1   # no palette places a cut block (#1748)
  python3 tools/progression/coin_worth.py --check || status=1   # finds pay by worth, no mob table holds money, bosses name beads (#3487)
  python3 tools/progression/apothic_hosts.py --check || status=1   # every bestiary monster may be an Apotheosis elite
  python3 tools/progression/mob_spans.py --index "$IDX" --check > /dev/null || status=1   # each monster's acts from its places (#2487)
  python3 tools/progression/check_mob_habitats.py --index "$IDX" || status=1   # every Frontier mob has a biome that generates, a cave one if it keeps underground (#3574)
  python3 tools/progression/scrub_gear_loot.py --run "$RUN" --index "$IDX" --check || status=1
  python3 tools/progression/scrub_purposeless_loot.py --run "$RUN" --index "$IDX" --check || status=1
  python3 tools/pack-audit/no_vanilla_gear.py --index "$IDX" --run "$RUN" || status=1
  python3 tools/tags/audit_tags.py --index "$IDX" --check || status=1
  python3 tools/progression/unload.py --index "$IDX" --mods "$RUN/server/mods" --mods "$RUN/client/mods" --check || status=1
  python3 tools/progression/packwiz_hash.py --check || status=1   # unload.py rewrites a pack file (#1403)
  python3 tools/progression/check_holes.py --index "$IDX" --check || status=1   # no recipe hole (#1403)
  python3 tools/progression/check_bench.py --index "$IDX" --quiet || status=1   # one Chipped bench recipe per input (#1591)
  python3 -I tools/progression/check_weathering.py --mods "$RUN/server/mods" || status=1
  python3 -I tools/progression/check_duplicate_recipes.py --index "$IDX" --check || status=1   # no two grid recipes take the same items
  python3 tools/progression/petals.py --check || status=1
  python3 tools/progression/quarry.py --check || status=1
  python3 -B -m unittest discover -s tools/progression -p test_regional_routes.py || status=1
  python3 tools/progression/check_variant_supplies.py --index "$IDX" || status=1
  python3 tools/progression/check_roles.py --index "$IDX" --check > /dev/null || status=1   # ingredient roles still match their recipes
  python3 tools/progression/check_foods.py --index "$IDX" --species > /dev/null || { echo "check_foods.py --species fails: a food row or a flora species under two systems" >&2; status=1; }
  exit $status
fi
python3 tools/progression/pacing.py apply --index "$IDX"   # the pacing overlay: generators may have written rows back
python3 tools/progression/build.py --index "$IDX" --check --write
python3 tools/accessories/gen_artifact_loot.py --index "$IDX"
python3 tools/progression/site_loot.py --index "$IDX"
python3 tools/progression/apothic_hosts.py   # Apotheosis elite hosts from the mob roles
python3 tools/progression/mob_spans.py --index "$IDX" > /dev/null   # each monster's acts from its places (#2487)
python3 tools/progression/scrub_gear_loot.py --run "$RUN" --index "$IDX"
python3 tools/progression/scrub_purposeless_loot.py --run "$RUN" --index "$IDX"   # loot with no purpose goes (purpose_flags.json)
python3 tools/progression/fixup_datapack.py
python3 tools/progression/workshop_stock.py
python3 tools/progression/ore_processing.py
python3 tools/progression/recipe_rules.py fold --index "$IDX"
python3 -I tools/progression/generators/vitae/vitae_guide.py --jars "$RUN/client/mods"   # after the cuts and rules it reads (#1366)
python3 tools/progression/check_drawer_gates.py   # #76: fail if a later pass overwrote a gate
python3 tools/tags/audit_tags.py --index "$IDX" --write
python3 tools/progression/unload.py --index "$IDX" --mods "$RUN/server/mods" --mods "$RUN/client/mods" --write  # #1105
python3 tools/progression/packwiz_hash.py --write   # unload.py rewrote a pack file: keep packwiz's hashes in step
python3 tools/progression/build.py --index "$IDX" --check --verify
python3 tools/pack-audit/no_vanilla_gear.py --index "$IDX" --run "$RUN"
python3 tools/progression/check_ore_processing.py --index "$IDX"
echo "regenerated; review with git diff, then run python3 datapacks/tools/check_datapacks.py"
