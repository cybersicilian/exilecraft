#!/bin/sh
# Checks the tier-4 law "each pack passes its vectors natively and as WebAssembly": the module run inside the JVM
# prints the same vectors digests as the native build. Needs rustup's cargo for the wasm build and run.sh's jars.
#   libs/annal/jvm/packs.sh
set -eu
here=$(cd "$(dirname "$0")" && pwd)
cd "$here/.."
PATH="$HOME/.rustup/toolchains/stable-aarch64-apple-darwin/bin:$PATH" cargo build -q --release --target wasm32-unknown-unknown -p annal-std-wasm
wasm="$here/../target/wasm32-unknown-unknown/release/annal_std_wasm.wasm"
[ -f "$here/lib/runtime-1.7.5.jar" ] || { echo "run jvm/run.sh once to fetch the jars"; exit 2; }
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cargo run -q --release -p annal-std-wasm --example digests > "$work/native.txt"
java -Xss8m -Xmx2g -cp "$here/lib/*" "$here/Packs.java" "$wasm" > "$work/wasm.txt"
cat "$work/wasm.txt"
cmp "$work/native.txt" "$work/wasm.txt"
echo "packs ok: $(wc -l < "$work/wasm.txt" | tr -d ' ') packs, the same vectors natively and as WebAssembly"
