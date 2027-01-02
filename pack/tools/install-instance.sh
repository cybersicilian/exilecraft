#!/usr/bin/env bash
# pack/tools/install-instance.sh GAME_DIR: bring a player's launcher instance up to the checkout's pack.
#
# What export.sh puts in a .mrpack, installed in place instead: packwiz-installer syncs the pinned mods, configs and
# shader zip from pack/pack.toml (and removes what the pack dropped since the last sync), then our own jars
# (mods/*/dist, minus Exile Lens; ones we cut are removed), the Tide and Oritech forks and our data packs are copied over. options.txt, saves and keybinds are left alone.
# Used for the "Exilecraft · everything (test)" profile (fg27-build/instances/fg27-test-all).
#
#   EVERYCOMP_CLIENT_SNAPSHOT seeds a matching offline Every Compat cache.
#   SKIP_BUILD=1   reuse the jars already in mods/*/dist and both private forks (no Gradle)
#   EXILE_HOST=1   this instance hosts the world (e4mc): add the host-only jars too: Exile Writer, which turns the
#                  writer on (#3465). Without it they are left out, and removed if an earlier install put them in.
#
# Refuses while a Minecraft client runs: never swap a running player's mods.
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
GAME="${1:?usage: install-instance.sh GAME_DIR}"
BOOTSTRAP="$ROOT/pack-run/packwiz-installer-bootstrap.jar"

[ -d "$GAME" ] || { echo "No instance at $GAME" >&2; exit 1; }
GAME="$(cd "$GAME" && pwd)"
pgrep -f -- "--gameDir $GAME( |\$)" >/dev/null && { echo "This instance's Minecraft is running; close it first." >&2; exit 2; }
[ -f "$GAME/packwiz-installer-bootstrap.jar" ] || cp "$BOOTSTRAP" "$GAME/"

if [ -z "${SKIP_BUILD:-}" ]; then
  python3 "$ROOT/pack/tools/pack-artifacts.py" build
fi

# Archive and verify before modifying the instance. Rotate only after success.
python3 "$ROOT/pack/tools/instance_backup.py" "$GAME" "$ROOT" <<'INSTALL'
GAME=$1
ROOT=$2
STAMP=$3
(cd "$ROOT/pack" && "$ROOT/pack/tools/packwiz-lock.sh" packwiz refresh)  # one packwiz at a time (#3156)
(cd "$GAME" && java -jar packwiz-installer-bootstrap.jar -g -s client "file://$ROOT/pack/pack.toml" | tee "install-$STAMP.log" | tail -3)

JARS=shared; [ "${EXILE_HOST:-}" = 1 ] && JARS=all
python3 "$ROOT/pack/tools/pack-artifacts.py" stage "$GAME/mods" --track --jars "$JARS" \
  --datapacks "$GAME/moonlight-global-datapacks"

if [ -n "${EVERYCOMP_CLIENT_SNAPSHOT:-}" ]; then
  python3 "$ROOT/pack/tools/everycompat-cache.py" seed "$EVERYCOMP_CLIENT_SNAPSHOT" "$GAME" --side client
fi

python3 "$ROOT/launcher/delivery/pack_version.py" "$ROOT/pack/pack.toml" "$GAME"
REV=$(git -C "$ROOT" rev-parse --short HEAD)
echo "Installed from $REV on $STAMP" > "$GAME/VERSION.txt"
cat "$GAME/VERSION.txt"
echo "$(ls "$GAME/mods" | wc -l | tr -d ' ') jars in $GAME/mods; backup in backups/mods-config-$STAMP.tgz"
INSTALL
