#!/usr/bin/env bash
# Check that every folded family ledger still equals its generator's output byte for byte (#1292, #1293).
#
#   tools/progression/generators/check_folded.sh [--index DIR]
#
# A folded generator holds every row of its CSV, so edit the row there and regenerate, never the CSV alone. The ones
# that read the content index (twilight: names from TF's lang) run only with --index or $EXILE_INDEX; CI has none.
# The retired generators (generators/README.md) are not checked: their CSVs are kept by hand.
set -uo pipefail
cd "$(dirname "$0")"
IDX="${EXILE_INDEX:-}"
if [ "${1:-}" = "--index" ]; then IDX="$2"; fi
status=0
for g in ars/ars_ledger.py botania/botania_ledger.py frameworks/ledger.py magic/magic_ledger.py quark/ledger.py \
         vitae/vitae_ledger.py; do
  python3 -I "$g" --check || status=1
done
if [ -n "$IDX" ] && [ -d "$IDX" ]; then
  python3 -I twilight/gen_ledger.py --check --index "$IDX" || status=1
else
  echo "no content index: twilight/gen_ledger.py --check skipped (regen.sh --check runs it)"
fi
exit $status
