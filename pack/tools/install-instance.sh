#!/usr/bin/env bash
# pack/tools/install-instance.sh GAME_DIR: bring a player's launcher instance up to the checkout's pack.
#
# What export.sh puts in a .mrpack, installed in place instead: packwiz-installer syncs the pinned mods, configs and
# shader zip from pack/pack.toml (and removes what the pack dropped since the last sync), then our own jars
# (mods/*/dist, minus Exile Lens; ones we cut are removed), the Tide fork and our data packs are copied over. options.txt, saves and keybinds are left alone.
# Used for the "Exilecraft · everything (test)" profile (fg27-build/instances/fg27-test-all).
#
#   EVERYCOMP_CLIENT_SNAPSHOT seeds a matching offline Every Compat cache.
#   SKIP_BUILD=1   reuse the jars already in mods/*/dist and mods/tide's build (no Gradle)
#
# Refuses while a Minecraft client runs: never swap a running player's mods.
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
GAME="${1:?usage: install-instance.sh GAME_DIR}"
TIDE_JAR="$ROOT/mods/tide/versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-2.1.1.jar"
BOOTSTRAP="$ROOT/pack-run/packwiz-installer-bootstrap.jar"

[ -d "$GAME" ] || { echo "No instance at $GAME" >&2; exit 1; }
GAME="$(cd "$GAME" && pwd)"
pgrep -f -- "--gameDir $GAME( |\$)" >/dev/null && { echo "This instance's Minecraft is running; close it first." >&2; exit 2; }
[ -f "$GAME/packwiz-installer-bootstrap.jar" ] || cp "$BOOTSTRAP" "$GAME/"

if [ -z "${SKIP_BUILD:-}" ]; then
  (cd "$ROOT" && ./gradlew buildMods)
  (cd "$ROOT/mods/tide" && ./gradlew "Set active project to 1.21.1-neoforge" \
    && { ./gradlew :1.21.1-neoforge:build -x test; r=$?; ./gradlew "Reset active project"; exit $r; })
fi

STAMP="$(date +%Y-%m-%d-%H%M)"
mkdir -p "$GAME/backups"
tar -czf "$GAME/backups/mods-config-$STAMP.tgz" -C "$GAME" mods config $(cd "$GAME" && ls -d moonlight-global-datapacks 2>/dev/null)

(cd "$ROOT/pack" && packwiz refresh)
(cd "$GAME" && java -jar packwiz-installer-bootstrap.jar -g -s client "file://$ROOT/pack/pack.toml" | tee "install-$STAMP.log" | tail -3)

# packwiz leaves jars it did not install alone, so mods/.exile-ours lists the last copy and a mod we cut goes first
# (boot-test.sh and play-server.sh do the same): a server without it refuses a client that still has it.
OURS="$GAME/mods/.exile-ours"
if [ -f "$OURS" ]; then while IFS= read -r f; do rm -f "$GAME/mods/$f"; done < "$OURS"; fi
: > "$OURS"
for jar in "$ROOT"/mods/*/dist/*.jar; do
  case "$(basename "$jar")" in exile_lens*) continue ;; esac
  cp "$jar" "$GAME/mods/" && basename "$jar" >> "$OURS"
done
if [ -f "$TIDE_JAR" ] && [ "$(wc -c < "$TIDE_JAR")" -gt 100000 ]; then
  cp "$TIDE_JAR" "$GAME/mods/" && basename "$TIDE_JAR" >> "$OURS"
fi

# Our data packs, mirrored as boot-client.sh does: Moonlight's global data packs (packwiz does not carry them).
mkdir -p "$GAME/moonlight-global-datapacks"
for dp in "$ROOT"/datapacks/*/pack.mcmeta; do
  rsync -a --delete "$(dirname "$dp")/" "$GAME/moonlight-global-datapacks/$(basename "$(dirname "$dp")")/"
done

if [ -n "${EVERYCOMP_CLIENT_SNAPSHOT:-}" ]; then
  python3 "$ROOT/pack/tools/everycompat-cache.py" seed "$EVERYCOMP_CLIENT_SNAPSHOT" "$GAME" --side client
fi

echo "Installed from $(git -C "$ROOT" rev-parse --short HEAD) on $STAMP" > "$GAME/VERSION.txt"
cat "$GAME/VERSION.txt"
echo "$(ls "$GAME/mods" | wc -l | tr -d ' ') jars in $GAME/mods; backup in backups/mods-config-$STAMP.tgz"
