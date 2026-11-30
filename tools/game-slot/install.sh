#!/usr/bin/env bash
# Links game-slot.init.gradle into ~/.gradle/init.d so every Gradle build on this machine that uses ModDevGradle waits
# for the game slot before a run task. Run once per machine; re-running is harmless.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
dest="${GRADLE_USER_HOME:-$HOME/.gradle}/init.d"
mkdir -p "$dest"
ln -sfn "$here/game-slot.init.gradle" "$dest/exile-game-slot.gradle"
echo "Linked $dest/exile-game-slot.gradle -> $here/game-slot.init.gradle"
