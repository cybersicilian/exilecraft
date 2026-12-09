#!/bin/bash
# Runs the world database (the module crate, economy included) on a fresh local SpacetimeDB that never touches your login or Maincloud, pushes the sample
# world and hands it a sample factory line, and waits (Ctrl-C ends it; the server and its data go with it). The page follows it at
#   http://localhost:8774/view/economy.html?host=ws://127.0.0.1:3199
set -euo pipefail
cd "$(dirname "$0")"
export PATH=/opt/homebrew/opt/rustup/bin:$HOME/.local/bin:$PATH   # Homebrew's own Rust has no Wasm target
port=${EXILE_ECON_PORT:-3199}
url=http://127.0.0.1:$port
db=exile-sim
(cd ../module && cargo build --release --target wasm32-unknown-unknown)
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
for _ in $(seq 100); do curl -sf "$url/v1/ping" > /dev/null && break; sleep 0.3; done
spacetime --config-path "$dir/cli.toml" publish --anonymous --server "$url" --yes=all \
  --bin-path ../module/target/wasm32-unknown-unknown/release/exile_sim_module.wasm "$db" > "$dir/publish.log" 2>&1 \
  || { cat "$dir/publish.log"; exit 1; }
token=$(curl -sf -X POST "$url/v1/identity" | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')
python3 -c 'import json,sys; s=open(sys.argv[1]).read(); print(json.dumps([json.loads(s)["world"], s]))' \
  ../view/economy-sample.json > "$dir/push.json"
code=$(curl -s -o "$dir/push.out" -w '%{http_code}' -X POST "$url/v1/database/$db/call/econ_push" \
  -H "Authorization: Bearer $token" -H 'Content-Type: application/json' --data-binary @"$dir/push.json")
[ "$code" = 200 ] || { echo "push: HTTP $code $(cat "$dir/push.out")"; tail -20 "$dir/server.log"; exit 1; }
python3 -c 'import json,sys; print(json.dumps([json.loads(open(sys.argv[1]).read())["world"], 1, open(sys.argv[2]).read()]))' \
  ../view/economy-sample.json ../view/factory-sample.json > "$dir/hand.json"
code=$(curl -s -o "$dir/hand.out" -w '%{http_code}' -X POST "$url/v1/database/$db/call/factory_hand" \
  -H "Authorization: Bearer $token" -H 'Content-Type: application/json' --data-binary @"$dir/hand.json")
[ "$code" = 200 ] || { echo "hand: HTTP $code $(cat "$dir/hand.out")"; exit 1; }
echo "economy on $url ($db), sample pushed; server log $dir/server.log"
wait "$server"
