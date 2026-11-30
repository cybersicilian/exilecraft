#!/usr/bin/env bash
# game-slot.sh [label]
# Waits until this machine has a free "game slot": fewer than EXILE_GAME_SLOTS (default 1) modded Minecraft JVMs
# running, counted across every checkout, worktree and scratchpad clone. Exits 0 when the caller may launch, 1 when
# the wait timed out. Every launcher calls it: NeoForge run tasks through game-slot.init.gradle (runClient, runServer,
# runGameTestServer, runData) and pack/tools/boot-test.sh. Why: parallel agents each starting a client or server
# swamped the machine (load average past 200 on 29 Nov 2026).
#
# Two pools (Ian, #902): GameTest servers (label containing "GameTest", or EXILE_GAME_SLOT_KIND=gametest) have their
# own slot, so a short test run never queues behind a pack server or client; everything else shares the game slot.
#
#   EXILE_GAME_SLOTS      how many game JVMs (clients, servers, boots, runData) may run at once (default 1)
#   EXILE_GAMETEST_SLOTS  how many GameTest servers may run at once, beside those (default 1)
#   EXILE_GAME_SLOT_WAIT  seconds to wait for a slot before giving up (default 1800)
# no set -u: bash 3.2 treats an empty "${a[@]}" as unbound
label="${1:-game}"
kind="${EXILE_GAME_SLOT_KIND:-}"
case "$label" in *GameTest*|*gameTest*) kind="${kind:-gametest}" ;; esac
kind="${kind:-game}"
if [ "$kind" = gametest ]; then slots="${EXILE_GAMETEST_SLOTS:-1}"; else slots="${EXILE_GAME_SLOTS:-1}"; fi
wait_s="${EXILE_GAME_SLOT_WAIT:-1800}"
# Hold switch (Ian, 30 Nov 2026: "ditch everything queued from a testing perspective"; he runs tests himself).
# While this file exists no agent launch gets a slot; delete it to let launches through again.
hold="${XDG_CACHE_HOME:-$HOME/.cache}/exile-game-slot.hold"
if [ -e "$hold" ]; then
  echo "game-slot: launches are on hold ($hold): Ian runs the tests himself. $label not started." >&2
  exit 1
fi
# Dev runs carry -Dfml.modFolders; pack servers and clients start from NeoForge's unix_args.txt or the bootstrap launcher.
pattern='fml\.modFolders=|neoforge/[^ ]+/unix_args\.txt|cpw\.mods\.bootstraplauncher'
# A short launch lock closes the gap between "slot is free" and the new JVM showing up, so queued waiters that wake
# together do not all start at once. It expires on its own after LOCK_TTL seconds.
lock="${XDG_CACHE_HOME:-$HOME/.cache}/exile-$kind-slot.lock"
LOCK_TTL=90
mkdir -p "$(dirname "$lock")"

# A GameTest server's JVM carries -Dneoforge.gameTestServer=true; each pool counts only its own kind.
gametests() { pgrep -f 'neoforge\.gameTestServer=true' 2>/dev/null; }
holders() {
  local all gt pid
  all="$(pgrep -f "$pattern" 2>/dev/null)"; gt=" $(gametests | tr '\n' ' ') "
  for pid in $all; do
    case "$gt" in *" $pid "*) [ "$kind" = gametest ] && echo "$pid" ;; *) [ "$kind" = game ] && echo "$pid" ;; esac
  done
}

# Exit rather than treating a failed process listing as an empty machine.
holders >/dev/null
status=$?
if [ "$status" -gt 1 ]; then
  echo "game-slot: cannot inspect running processes; refusing to start $label." >&2
  exit 1
fi

describe() {
  local pid dir
  for pid in "$@"; do
    dir="$(lsof -a -p "$pid" -d cwd -Fn 2>/dev/null | sed -n 's/^n//p')"
    echo "  pid $pid, up $(ps -o etime= -p "$pid" | tr -d ' '), in ${dir:-?}"
  done
}

lock_age() { echo $(( $(date +%s) - $(stat -f %m "$lock" 2>/dev/null || stat -c %Y "$lock" 2>/dev/null || date +%s) )); }

deadline=$(( $(date +%s) + wait_s ))
said=""
while :; do
  if [ -d "$lock" ] && [ "$(lock_age)" -ge "$LOCK_TTL" ]; then rmdir "$lock" 2>/dev/null; fi
  if mkdir "$lock" 2>/dev/null; then
    running=($(holders))
    if [ "${#running[@]}" -lt "$slots" ]; then
      echo "game-slot: $label may start (${#running[@]}/$slots running)."
      exit 0   # the lock stays until it expires, covering the JVM's start-up
    fi
    rmdir "$lock" 2>/dev/null
  else
    running=($(holders))
  fi
  if [ "$(date +%s)" -ge "$deadline" ]; then
    echo "game-slot: gave up on $label after ${wait_s}s; still running:"
    describe "${running[@]}"
    echo "Stop the game you started (or ask whoever owns it), or raise EXILE_GAME_SLOTS for this run."
    exit 1
  fi
  if [ "$said" != "${running[*]}" ]; then
    echo "game-slot: $label is waiting; ${#running[@]} modded Minecraft running (limit $slots):"
    describe "${running[@]}"
    said="${running[*]}"
  fi
  sleep $(( 10 + RANDOM % 6 ))
done
