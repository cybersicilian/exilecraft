#!/usr/bin/env bash
# pack/tools/export.sh [OUT.mrpack]: the whole pack as one .mrpack that a launcher (Prism, the Modrinth app) imports.
#
# packwiz's own export carries only the pinned third-party mods, configs and shader zip. This adds what the manifest
# can't pin, as overrides/mods/*.jar:
#   - our mods: every mods/<mod>/dist/<modid>.jar from `./gradlew buildMods`, except Exile Lens (dev only); the
#     host-only ones (Exile Writer, which turns the writer on, #3465) go in server-overrides/mods, so a launcher's player
#     install skips them and a dedicated server gets them (an e4mc host adds them: install-instance.sh EXILE_HOST=1);
#   - the Tide fork (mods/tide, FORK.md): it is never published, so it has no URL to pin.
# The Oritech fork is not shipped yet: the pack pins upstream Oritech (pack/mods/oritech.pw.toml).
#
#   SKIP_BUILD=1   reuse the jars already in mods/*/dist and mods/tide's build (no Gradle)
#   EVERYCOMP_CLIENT_SNAPSHOT / EVERYCOMP_SERVER_SNAPSHOT seed a matching offline cache for that side.
#   SKIP_SHADERS=1 keep pack/shaderpacks/ExileLantern.zip as committed (else shaders/build.py build rewrites it)
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
VERSION="$(sed -n 's/^version = "\(.*\)"/\1/p' "$ROOT/pack/pack.toml")"
OUT="${1:-$ROOT/dist/Exilecraft-BC27-$VERSION.mrpack}"

if [ -z "${SKIP_BUILD:-}" ]; then
  python3 "$ROOT/pack/tools/pack-artifacts.py" build
fi
[ -z "${SKIP_SHADERS:-}" ] && python3 "$ROOT/shaders/build.py" build

STAGE="$(mktemp -d)"; trap 'rm -rf "$STAGE"' EXIT
python3 "$ROOT/pack/tools/pack-artifacts.py" stage "$STAGE/overrides/mods" --jars shared \
  --datapacks "$STAGE/overrides/moonlight-global-datapacks"
python3 "$ROOT/pack/tools/pack-artifacts.py" stage "$STAGE/server-overrides/mods" --jars host

# One packwiz at a time on the machine; a damaged cache index is rebuilt first (#3156).
(cd "$ROOT/pack" && "$ROOT/pack/tools/packwiz-lock.sh" sh -c 'packwiz refresh && packwiz modrinth export -o "$1"' _ "$STAGE/pack.mrpack")
python3 "$ROOT/launcher/delivery/pack_version.py" "$STAGE/pack.mrpack" "$STAGE/overrides"
LAYERS=(overrides/mods overrides/moonlight-global-datapacks overrides/config/exile_core/pack_version.txt server-overrides)
for side in client server; do
  if [ "$side" = client ]; then
    snapshot="${EVERYCOMP_CLIENT_SNAPSHOT:-}"
  else
    snapshot="${EVERYCOMP_SERVER_SNAPSHOT:-}"
  fi
  [ -n "$snapshot" ] || continue
  python3 "$ROOT/pack/tools/everycompat-cache.py" seed "$snapshot" "$STAGE/$side-overrides" \
    --side "$side" --mrpack "$STAGE/pack.mrpack" --overrides "$STAGE/overrides" --inputs "$ROOT/pack"
  [ "$side" = server ] || LAYERS+=("$side-overrides")  # server-overrides is already a layer (host-only jars)
done
(cd "$STAGE" && zip -qr pack.mrpack "${LAYERS[@]}")
python3 -B "$ROOT/pack/tools/verify_sprites.py" "$STAGE/pack.mrpack"
mkdir -p "$(dirname "$OUT")"
mv "$STAGE/pack.mrpack" "$OUT"
echo "$OUT"
unzip -l "$OUT" | awk '/overrides\/mods\/.*\.jar$/ {print "  bundled", $4}'
