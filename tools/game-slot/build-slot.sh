#!/usr/bin/env bash
# build-slot.sh acquire <label> <owner-pid> | release <owner-pid> | status
# A queue for this project's Gradle builds: at most EXILE_BUILD_SLOTS (default 2) run at once on this machine, counted
# across every checkout, worktree and clone; the rest wait their turn in arrival order. Why (Ian, 2026-12-01): parallel
# agents each running a full Gradle build drove the load average past 200 and rebooted the Mac. game-slot.init.gradle
# calls it: a build takes a slot before it configures and gives it back when it ends, or when a run task starts (the
# game slot governs the game). The owner is the build's Gradle daemon, which runs one build at a time; a slot whose
# daemon has died (a crash, a reboot) is free again. `status` lists who builds and who waits.
#
#   EXILE_BUILD_SLOTS          how many builds may run at once (default 2)
#   EXILE_BUILD_SLOT_WAIT      seconds to wait for a slot before giving up (default 3600)
#   EXILE_BUILD_SLOT_MAX_HOLD  seconds after which a held slot counts as abandoned (default 10800, three hours)
# no set -u: bash 3.2 treats an empty "${a[@]}" as unbound
dir="${XDG_CACHE_HOME:-$HOME/.cache}/exile-build-slots"
slots="${EXILE_BUILD_SLOTS:-2}"
wait_s="${EXILE_BUILD_SLOT_WAIT:-3600}"
max_hold="${EXILE_BUILD_SLOT_MAX_HOLD:-10800}"
mkdir -p "$dir/held" "$dir/queue"

# An entry is a file: pid, the pid's start time (so a reused pid isn't taken for it), label, directory, epoch seconds.
started() { ps -o lstart= -p "$1" 2>/dev/null | tr -s ' '; }
write() { printf '%s\n%s\n%s\n%s\n%s\n' "$2" "$(started "$2")" "$3" "$4" "$(date +%s)" > "$1"; }
field() { sed -n "${2}p" "$1" 2>/dev/null; }
alive() { local pid; pid="$(field "$1" 1)"; [ -n "$pid" ] && [ "$(started "$pid")" = "$(field "$1" 2)" ]; }
age() { echo $(( $(date +%s) - $(field "$1" 5) )); }
prune() {
  local f
  for f in "$dir"/held/* "$dir"/queue/*; do
    [ -e "$f" ] || continue
    if ! alive "$f"; then rm -f "$f"
    elif [ "${f#"$dir"/held/}" != "$f" ] && [ "$(age "$f")" -ge "$max_hold" ]; then
      echo "build-slot: $(field "$f" 3) held a slot for $(( $(age "$f") / 60 )) min; counting it as abandoned." >&2
      rm -f "$f"
    fi
  done
}
count() { ls "$1" 2>/dev/null | wc -l | tr -d ' '; }
show() {
  local f
  for f in "$1"/*; do
    [ -e "$f" ] || continue
    echo "  $(field "$f" 3), $(( $(age "$f") / 60 )) min, in $(field "$f" 4)"
  done
}

# A short lock around each look-and-take, so two builds can't take the last slot together; stale after 30 s.
lock="$dir/lock"
take_lock() {
  local n=0
  until mkdir "$lock" 2>/dev/null; do
    if [ $(( $(date +%s) - $(stat -f %m "$lock" 2>/dev/null || stat -c %Y "$lock" 2>/dev/null || date +%s) )) -ge 30 ]; then
      rmdir "$lock" 2>/dev/null
    fi
    n=$((n + 1)); [ "$n" -gt 300 ] && return 1
    sleep 0.1
  done
}
drop_lock() { rmdir "$lock" 2>/dev/null; }

case "${1:-status}" in
  status)
    take_lock && { prune; drop_lock; }
    echo "build-slot: $(count "$dir/held") of $slots building, $(count "$dir/queue") waiting."
    show "$dir/held"
    [ "$(count "$dir/queue")" -gt 0 ] && { echo "waiting, first first:"; show "$dir/queue"; }
    exit 0 ;;
  release)
    rm -f "$dir/held/${2:?owner pid}"
    exit 0 ;;
  acquire) ;;
  *) echo "usage: build-slot.sh acquire <label> <owner-pid> | release <owner-pid> | status" >&2; exit 2 ;;
esac

label="${2:?label}"; owner="${3:?owner pid}"
held="$dir/held/$owner"
if [ -e "$held" ] && alive "$held"; then exit 0; fi   # this daemon's build already holds one
# The ticket stands for this waiting script; it goes when the script does (a cancelled build kills it).
ticket="$dir/queue/$(printf '%010d' "$(date +%s)")-$$"
write "$ticket" "$$" "$label" "$PWD"
trap 'rm -f "$ticket"' EXIT
trap 'exit 1' INT TERM HUP

deadline=$(( $(date +%s) + wait_s ))
said=""
while :; do
  if take_lock; then
    prune
    # Another build of the same tree (an included build) took the daemon's slot while this one waited.
    if [ -e "$held" ] && alive "$held"; then drop_lock; exit 0; fi
    free=$(( slots - $(count "$dir/held") ))
    ahead=0
    for f in "$dir"/queue/*; do
      [ -e "$f" ] || continue
      [[ "$f" < "$ticket" ]] && ahead=$((ahead + 1))
    done
    if [ "$ahead" -lt "$free" ]; then
      write "$held" "$owner" "$label" "$PWD"
      rm -f "$ticket"
      drop_lock
      echo "build-slot: $label may build ($(count "$dir/held")/$slots building)."
      exit 0
    fi
    drop_lock
  fi
  if [ "$(date +%s)" -ge "$deadline" ]; then
    echo "build-slot: gave up on $label after ${wait_s}s; building:"
    show "$dir/held"
    echo "Wait for those, or raise EXILE_BUILD_SLOTS for this run."
    exit 1
  fi
  now="$(ls "$dir/held" 2>/dev/null | tr '\n' ' ')|$ahead"
  if [ "$said" != "$now" ]; then
    echo "build-slot: $label is waiting, $ahead ahead in the queue; building (limit $slots):"
    show "$dir/held"
    said="$now"
  fi
  sleep $(( 3 + RANDOM % 3 ))
done
