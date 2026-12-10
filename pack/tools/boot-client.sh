#!/usr/bin/env bash
# Client boot test (#179): builds a separate instance pack-run/client-test (never the first-look instance) from
# pack-run/client/mods and the shared pack JAR plan, launches through BOOT_CLIENT_CMD, waits for the title
# screen in the log (or a crash report), then quits it. Called by boot-test.sh when BOOT_CLIENT=1.
#
#   BOOT_CLIENT_CMD   command that launches the client with its game dir in $CLIENT_DIR and writes logs/latest.log
#                     there (e.g. a Prism CLI line or a direct NeoForge client launch); required, no default
#   BOOT_CLIENT_TIMEOUT  seconds to wait for the title screen (default 900)
#   PACK_RUN, BOOT_OURS, BOOT_ALLOW_PARTIAL and BOOT_SKIP work as in boot-test.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
RUN="${PACK_RUN:-$ROOT/pack-run}"
CLIENT_DIR="$RUN/client-test"
: "${BOOT_CLIENT_CMD:?set BOOT_CLIENT_CMD to the command that launches the client in \$CLIENT_DIR}"
[ -d "$RUN/client/mods" ] || { echo "no $RUN/client/mods: run boot-test.sh once without BOOT_NO_INSTALL" >&2; exit 1; }
mkdir -p "$CLIENT_DIR/logs" "$CLIENT_DIR/mods"
# The pinned baseline comes from packwiz. Drop the previous disposable instance's
# receipt so it cannot remove a newly pinned dependency after rsync.
rsync -a --delete --exclude='/.exile-ours' "$RUN/client/mods/" "$CLIENT_DIR/mods/"
rm -f "$CLIENT_DIR/mods/.exile-ours"
python3 "$ROOT/pack/tools/pack-artifacts.py" stage "$CLIENT_DIR/mods" --track --profile boot \
  --datapacks "$CLIENT_DIR/moonlight-global-datapacks"
for skip in ${BOOT_SKIP:-}; do
  case "$skip" in *[!a-zA-Z0-9_.+-]*) echo "Invalid BOOT_SKIP prefix: $skip" >&2; exit 1 ;; esac
  for jar in "$CLIENT_DIR"/mods/"$skip"*.jar; do
    if [ -f "$jar" ]; then rm "$jar"; echo "Skipping $jar for this boot"; fi
  done
done
for folder in config defaultconfigs shaderpacks; do
  if [ -d "$RUN/client/$folder" ]; then
    rsync -a --delete "$RUN/client/$folder/" "$CLIENT_DIR/$folder/"
  fi
done
if [ -d "$RUN/for-instance/config" ]; then
  rsync -a "$RUN/for-instance/config/" "$CLIENT_DIR/config/"
fi
"$ROOT/tools/game-slot/game-slot.sh" boot-client || exit 1
export CLIENT_DIR
exec python3 "$ROOT/pack/tools/boot-check.py" client "$CLIENT_DIR" \
  --timeout "${BOOT_CLIENT_TIMEOUT:-900}" --client-command "$BOOT_CLIENT_CMD"
