#!/bin/sh
# Checks the bundled decoder: every sealed segment of a fixture log, decoded by the WebAssembly module inside the
# JVM, reads the same as the native decoder prints it. Needs the wasm built (rustup's cargo) and run.sh's jars.
#   libs/annal/jvm/decode.sh
set -eu
here=$(cd "$(dirname "$0")" && pwd)
wasm="$here/../target/wasm32-unknown-unknown/release/annal_wasm.wasm"
[ -f "$wasm" ] || { echo "build first: cargo build --release --target wasm32-unknown-unknown -p annal-wasm (rustup's cargo)"; exit 2; }
[ -f "$here/lib/runtime-1.7.5.jar" ] || { echo "run jvm/run.sh once to fetch the jars"; exit 2; }
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$here/.."
cargo run -q --release -p annal-store --example decode -- --make "$work/log"
n=0
for seg in "$work"/log/seg-*; do
  cargo run -q --release -p annal-store --example decode -- "$seg" > "$work/native.txt"
  java -Xmx1g -cp "$here/lib/*" "$here/Decode.java" "$wasm" "$seg" > "$work/wasm.txt"
  cmp "$work/native.txt" "$work/wasm.txt"
  n=$((n + 1)); rows=$(($(wc -l < "$work/wasm.txt") - 1))
  echo "segment $n: $rows rows, the same text from the module and the native decoder"
done
[ "$n" -gt 0 ]
echo "bundled decoder ok: $n segments"
