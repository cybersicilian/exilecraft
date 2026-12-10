#!/bin/sh
# U0's in-JVM half: runs the tier 1 fixture as WebAssembly inside the JVM (Chicory) and prints the same lines as
# `cargo run --release -p annal-store --example bench`. Fetches the pinned jars from Maven Central on first use.
#   libs/annal/jvm/run.sh [interp|compiled] [seed] [events] [seal_every] [digest-only]
set -eu
here=$(cd "$(dirname "$0")" && pwd)
wasm="$here/../target/wasm32-unknown-unknown/release/annal_wasm.wasm"
[ -f "$wasm" ] || { echo "build first: cargo build --release --target wasm32-unknown-unknown -p annal-wasm (rustup's cargo)"; exit 2; }
mkdir -p "$here/lib"
m=https://repo1.maven.org/maven2
for jar in com/dylibso/chicory/runtime/1.7.5/runtime-1.7.5.jar com/dylibso/chicory/wasm/1.7.5/wasm-1.7.5.jar \
  com/dylibso/chicory/compiler/1.7.5/compiler-1.7.5.jar org/ow2/asm/asm/9.9.1/asm-9.9.1.jar \
  org/ow2/asm/asm-commons/9.9.1/asm-commons-9.9.1.jar org/ow2/asm/asm-util/9.9.1/asm-util-9.9.1.jar \
  org/ow2/asm/asm-tree/9.9.1/asm-tree-9.9.1.jar org/ow2/asm/asm-analysis/9.9.1/asm-analysis-9.9.1.jar; do
  [ -f "$here/lib/$(basename "$jar")" ] || curl -fsSL -o "$here/lib/$(basename "$jar")" "$m/$jar"
done
exec java -Xmx1g -cp "$here/lib/*" "$here/Bench.java" "$wasm" "$@"
