#!/bin/bash
set -eu
cd "$(dirname "$0")"
for java in "$HOME/Library/Application Support/minecraft/runtime/java-runtime-delta/"*/*/jre.bundle/Contents/Home/bin/java \
  "$HOME/.minecraft/runtime/java-runtime-delta/"*/*/bin/java java; do
  if "$java" -version 2>&1 | grep -Eq 'version "(2[1-9]|[3-9][0-9])([."]|$)'; then
    exec "$java" -jar Exilecraft.jar "$@"
  fi
done
echo "Run Minecraft Java 1.21.1 once or install Java 21, then open Exilecraft again." >&2
exit 1
