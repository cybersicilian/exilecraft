#!/usr/bin/env bash
# Links game-slot.init.gradle into ~/.gradle/init.d, so every Gradle build on this machine queues for a build slot
# (exilecraft builds) and every ModDevGradle run task waits for the game slot. Run once per machine from the main
# checkout (the link follows that checkout's copy); re-running is harmless. `build-slot.sh status` shows the queue.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
dest="${GRADLE_USER_HOME:-$HOME/.gradle}/init.d"
mkdir -p "$dest"
ln -sfn "$here/game-slot.init.gradle" "$dest/exile-game-slot.gradle"
echo "Linked $dest/exile-game-slot.gradle -> $here/game-slot.init.gradle"
