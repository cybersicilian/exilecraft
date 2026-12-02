#!/bin/bash
# Builds the module and runs it on a fresh local SpacetimeDB that never touches your login or Maincloud, then runs the
# command given with EXILE_SIM_URL and EXILE_SIM_DB set (none: waits for Ctrl-C). The server and its data go when it ends.
#   ./local.sh python3 check.py
set -euo pipefail
cd "$(dirname "$0")"
export PATH=/opt/homebrew/opt/rustup/bin:$HOME/.local/bin:$PATH   # Homebrew's own Rust has no Wasm target
port=${EXILE_SIM_PORT:-3198}
cargo build --release --target wasm32-unknown-unknown
dir=$(mktemp -d)
server=
trap '[ -n "$server" ] && kill "$server" 2>/dev/null; wait 2>/dev/null; rm -rf "$dir"' EXIT
openssl ecparam -name prime256v1 -genkey -noout | openssl pkcs8 -topk8 -nocrypt -out "$dir/k.priv"
openssl ec -in "$dir/k.priv" -pubout -out "$dir/k.pub" 2>/dev/null
: > "$dir/cli.toml"
standalone=$(command -v spacetimedb-standalone || ls "$HOME"/.local/share/spacetime/bin/*/spacetimedb-standalone | tail -1)
"$standalone" start --listen-addr "127.0.0.1:$port" --data-dir "$dir/data" --jwt-priv-key-path "$dir/k.priv" \
  --jwt-pub-key-path "$dir/k.pub" --non-interactive > "$dir/server.log" 2>&1 &
server=$!
export EXILE_SIM_URL=http://127.0.0.1:$port EXILE_SIM_DB=exile-sim
for _ in $(seq 100); do curl -sf "$EXILE_SIM_URL/v1/ping" > /dev/null && break; sleep 0.3; done
spacetime --config-path "$dir/cli.toml" publish --anonymous --server "$EXILE_SIM_URL" --yes=all \
  --bin-path target/wasm32-unknown-unknown/release/exile_sim_module.wasm "$EXILE_SIM_DB" > "$dir/publish.log" 2>&1 \
  || { cat "$dir/publish.log"; exit 1; }
if [ $# -gt 0 ]; then "$@"; else echo "$EXILE_SIM_URL $EXILE_SIM_DB"; wait "$server"; fi
