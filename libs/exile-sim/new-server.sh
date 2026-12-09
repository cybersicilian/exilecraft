#!/bin/bash
# libs/exile-sim/new-server.sh GAME_DIR: gives one game server its own world database (docs/spacetime.md).
#
# GAME_DIR is a dedicated server's folder or a launcher instance's game directory (singleplayer is a server too). The
# database is exile-<uuid>, holding the server's worlds' history and their economy (the module crate, econ included).
# It is published under the CLI's login, which must be the owner's (Ian's tpd-ian account by default), and its gate
# is set straight away with a fresh key, so only this server may make worlds in it (#1773). Then:
#   GAME_DIR/exile-sim.key                 the key, owner-only, never printed; outside config/ and the pack
#   GAME_DIR/config/exile_core-sim.toml    url and database (the pack does not ship this file, so reinstalls keep it)
# Run it again on the same GAME_DIR to update the module in place: the same database and the same key.
# In game, /exile sim setup does the same with the module carried in Exile Core's jar (SimCommand).
#
#   EXILE_SIM_OWNER   identity the CLI must be logged in as (default tpd-ian's)
#   EXILE_SIM_SERVER  spacetime server nickname (default maincloud); EXILE_SIM_URL its address for the game
set -euo pipefail
export PATH=/opt/homebrew/opt/rustup/bin:$HOME/.local/bin:$PATH   # Homebrew's own Rust has no Wasm target
GAME="${1:?usage: new-server.sh GAME_DIR}"
OWNER="${EXILE_SIM_OWNER:-c200297534cc8f33041f54b670a34da926a231690ceacab5d462850fe19ce381}"   # tpd-ian
SERVER="${EXILE_SIM_SERVER:-maincloud}"
URL="${EXILE_SIM_URL:-https://maincloud.spacetimedb.com}"

[ -d "$GAME" ] || { echo "No game directory at $GAME" >&2; exit 1; }
GAME="$(cd "$GAME" && pwd)"
spacetime login show 2>/dev/null | grep -q "$OWNER" \
  || { echo "The CLI is not logged in as $OWNER: run spacetime login first." >&2; exit 1; }

CONF="$GAME/config/exile_core-sim.toml"
KEYF="$GAME/exile-sim.key"
db=$(sed -n 's/^database *= *"\(exile-[0-9a-f-]\{36\}\)".*/\1/p' "$CONF" 2>/dev/null | head -1)
[ -n "$db" ] || db="exile-$(uuidgen | tr 'A-Z' 'a-z')"

cd "$(dirname "$0")/module"
cargo build --release --target wasm32-unknown-unknown
spacetime publish --server "$SERVER" --yes --bin-path target/wasm32-unknown-unknown/release/exile_sim_module.wasm "$db"

# The key: kept if there is one, made if not. The first caller keeps the gate, so it is set before anyone else can.
[ -s "$KEYF" ] || (umask 077; openssl rand -hex 24 > "$KEYF")
chmod 600 "$KEYF"
spacetime call --server "$SERVER" "$db" set_gate "\"$(head -1 "$KEYF")\"" > /dev/null

mkdir -p "$GAME/config"
touch "$CONF"
for kv in "url=$URL" "database=$db"; do
  k=${kv%%=*} v=${kv#*=}
  if grep -q "^$k *=" "$CONF"; then perl -pi -e "s|^$k *=.*|$k = \"$v\"|" "$CONF"; else echo "$k = \"$v\"" >> "$CONF"; fi
done
echo "$GAME -> $db on $SERVER (key in $(basename "$KEYF"), config in config/$(basename "$CONF"))"
