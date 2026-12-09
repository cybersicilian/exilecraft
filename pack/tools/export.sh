#!/usr/bin/env bash
# pack/tools/export.sh [OUT.mrpack]: the whole pack as one .mrpack that a launcher (Prism, the Modrinth app) imports.
#
# packwiz's own export carries only the pinned third-party mods, configs and shader zip. This adds what the manifest
# can't pin, as overrides/mods/*.jar:
#   - our mods: every mods/<mod>/dist/<modid>.jar from `./gradlew buildMods`, except Exile Lens (dev only);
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
TIDE_JAR="$ROOT/mods/tide/versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-2.1.1.jar"

if [ -z "${SKIP_BUILD:-}" ]; then
  (cd "$ROOT" && ./gradlew buildMods)
  # Stonecutter builds only its active version; switch to NeoForge, build, and always switch back (FORK.md).
  (cd "$ROOT/mods/tide" && ./gradlew "Set active project to 1.21.1-neoforge" \
    && { ./gradlew :1.21.1-neoforge:build -x test; r=$?; ./gradlew "Reset active project"; exit $r; })
fi
[ -z "${SKIP_SHADERS:-}" ] && python3 "$ROOT/shaders/build.py" build

# A NeoForge build left on the wrong Stonecutter version is an empty jar of a few hundred bytes.
[ -f "$TIDE_JAR" ] && [ "$(wc -c < "$TIDE_JAR")" -gt 100000 ] || { echo "no usable Tide jar at $TIDE_JAR" >&2; exit 1; }

STAGE="$(mktemp -d)"; trap 'rm -rf "$STAGE"' EXIT
mkdir -p "$STAGE/overrides/mods"
for jar in "$ROOT"/mods/*/dist/*.jar; do
  case "$(basename "$jar")" in exile_lens*) continue ;; esac
  cp "$jar" "$STAGE/overrides/mods/"
done
cp "$TIDE_JAR" "$STAGE/overrides/mods/"
mkdir -p "$STAGE/overrides/moonlight-global-datapacks"
for dp in "$ROOT"/datapacks/*/pack.mcmeta; do
  rsync -a --delete "$(dirname "$dp")/" "$STAGE/overrides/moonlight-global-datapacks/$(basename "$(dirname "$dp")")/"
done

(cd "$ROOT/pack" && packwiz refresh && packwiz modrinth export -o "$STAGE/pack.mrpack")
LAYERS=(overrides/mods overrides/moonlight-global-datapacks)
for side in client server; do
  if [ "$side" = client ]; then
    snapshot="${EVERYCOMP_CLIENT_SNAPSHOT:-}"
  else
    snapshot="${EVERYCOMP_SERVER_SNAPSHOT:-}"
  fi
  [ -n "$snapshot" ] || continue
  python3 "$ROOT/pack/tools/everycompat-cache.py" seed "$snapshot" "$STAGE/$side-overrides" \
    --side "$side" --mrpack "$STAGE/pack.mrpack" --overrides "$STAGE/overrides" --inputs "$ROOT/pack"
  LAYERS+=("$side-overrides")
done
(cd "$STAGE" && zip -qr pack.mrpack "${LAYERS[@]}")
mkdir -p "$(dirname "$OUT")"
mv "$STAGE/pack.mrpack" "$OUT"
echo "$OUT"
unzip -l "$OUT" | awk '/overrides\/mods\/.*\.jar$/ {print "  bundled", $4}'
