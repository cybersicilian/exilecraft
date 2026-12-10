#!/bin/sh
# Checks the plain-Java client against the real daemon: starts annald on a scratch folder, runs AnnalClient's own
# check through its socket, then reads the folder the daemon wrote with the Python reference reader.
#   cargo build --release -p annald && libs/annal/jvm/client.sh
set -eu
here=$(cd "$(dirname "$0")" && pwd)
bin="$here/../target/release/annald"
[ -x "$bin" ] || { echo "build first: cargo build --release -p annald"; exit 2; }
work=$(mktemp -d)
pid=
trap '[ -n "$pid" ] && kill "$pid" 2>/dev/null; rm -rf "$work"' EXIT
"$bin" "$work/log" "$work/s" &
pid=$!
i=0
while [ ! -S "$work/s" ] && [ "$i" -lt 100 ]; do sleep 0.1; i=$((i + 1)); done
java "$here/AnnalClient.java" "$work/s" "$work/log.key"
wait "$pid"
pid=
python3 -I "$here/../tools/annal_decode.py" "$work/log"
