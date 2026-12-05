#!/usr/bin/env bash
# build-slot.sh acquire <label> <owner-pid> [fold] | release <owner-pid> | status
# A queue for this project's Gradle builds: at most EXILE_BUILD_SLOTS (default 2) run at once on this machine, counted
# across every checkout, worktree and clone, and one at a time in any one checkout, whose builds share their build/
# folders (#1706); the rest wait their turn in arrival order. A build waiting only for its checkout keeps nobody else
# out of a free slot. Why (Ian, 2026-12-01): parallel agents each running a full Gradle build drove the load average
# past 200 and rebooted the Mac. game-slot.init.gradle calls it: a build takes a slot before its first task and gives
# it back when it ends, or when a run task starts (the game slot governs the game). The owner is the build's Gradle
# daemon, which runs one build at a time; a slot whose daemon has died (a crash, a reboot) is free again. `status`
# lists who builds, who waits, and why.
# One build runs in a checkout and one waits: `acquire ... fold` refuses when another build already waits there, and
# says to fold into it with build.py (Ian, 2026-12-02: "Let's not stack up so many builds at once").
#
#   EXILE_BUILD_SLOTS          how many builds may run at once (default 2)
#   EXILE_BUILD_SLOT_WAIT      seconds to wait for a slot before giving up (default 3600)
#   EXILE_BUILD_SLOT_MAX_HOLD  seconds after which a held slot counts as abandoned (default 10800, three hours)
#
# Many builds may wait for an hour on a busy machine, so a waiting pass starts two processes: one `ps` for all the
# entries and one `sleep`. The rest of it is shell builtins; keep $(...), pipes and per-entry commands out of it.
# Tests: python3 tools/game-slot/test_build_slot.py
# no set -u: bash 3.2 treats an empty "${a[@]}" as unbound
dir="${XDG_CACHE_HOME:-$HOME/.cache}/exile-build-slots"
slots="${EXILE_BUILD_SLOTS:-2}"
wait_s="${EXILE_BUILD_SLOT_WAIT:-3600}"
max_hold="${EXILE_BUILD_SLOT_MAX_HOLD:-10800}"
here="$PWD"
[ -d "$dir/held" ] && [ -d "$dir/queue" ] || mkdir -p "$dir/held" "$dir/queue"

# bash 3.2 has no clock of its own: one `date`, then the seconds since.
began="$(exec date +%s)"; SECONDS=0
tick() { now=$(( began + SECONDS )); }
tick

# An entry is a file: pid, the pid's start time (so a reused pid isn't taken for it), label, directory, epoch seconds,
# and for a waiting one the owner it waits for.
# It is moved into place whole, because waiting builds read entries without the lock.
started() { ps -o lstart= -p "$1" 2>/dev/null | tr -s ' '; }
write() {
  tick
  printf '%s\n%s\n%s\n%s\n%s\n%s\n' "$2" "$(started "$2")" "$3" "$4" "$now" "$5" > "$dir/.new-$$" && mv -f "$dir/.new-$$" "$1"
}
# The checkout a directory is in, into r: the nearest folder at or above it with pack/pack.toml and mods/, else itself.
root() {
  local d="$1"
  if cd -P "$1" 2>/dev/null; then d="$PWD"; cd "$here" 2>/dev/null; fi
  while [ -n "$d" ]; do
    if [ -f "$d/pack/pack.toml" ] && [ -d "$d/mods" ]; then r="$d"; return; fi
    d="${d%/*}"
  done
  r="$1"
}
# One look at every entry. file, name, where, since and what are lists, the held entries first, then the waiting ones in
# arrival order. what[i] is "building" or "abandoned" (held past the limit) for a held one; for a waiting one, what it
# waits for: "go" (nothing), "checkout" (a build in its checkout, or one waiting ahead of it there) or "slots" (a free
# slot); and "dead" when its owner is gone. Counts building and waiting; lists in spent what prune takes away.
# Fails when `ps` did (it has to list this script too): nothing counts as dead then, so prune and take nothing.
look() {
  local f i n=0 pid born p s r owners pids=$$ procs=$'\n' busy=$'\n' ok=1 free
  file=() name=() where=() since=() what=() roots=() ownedby=() owners=() spent=() building=0 waiting=0
  for f in "$dir"/held/* "$dir"/queue/*; do
    [ -e "$f" ] || continue
    pid="" born=""
    { read -r pid; read -r born; IFS= read -r name[n]; IFS= read -r where[n]; read -r since[n]; read -r ownedby[n]; } 2>/dev/null < "$f"
    case "$pid" in *[!0-9]*) pid="" ;; ?*) pids="$pids,$pid" ;; esac
    # An entry whose owner died before its start was written has a blank one: no running process matches it.
    owners[n]="${pid:-?} ${born:-?}"
    file[n]="$f"
    n=$((n + 1))
  done
  while read -r p s; do procs="$procs$p ${s//  / }"$'\n'; done < <(exec ps -o pid=,lstart= -p "$pids" 2>/dev/null)
  case "$procs" in *$'\n'"$$ "*) ;; *) ok="" ;; esac
  tick
  for (( i = 0; i < n; i++ )); do
    f="${file[i]}"
    case "$procs" in
      *$'\n'"${owners[i]}"$'\n'*) ;;
      *) if [ "$ok" ]; then what[i]=dead; spent[${#spent[@]}]="$f"; continue; fi ;;
    esac
    root "${where[i]}"; roots[i]="$r"
    if [ "$f" != "${f#"$dir/held/"}" ]; then
      if [ $(( now - ${since[i]:-$now} )) -ge "$max_hold" ]; then
        what[i]=abandoned; spent[${#spent[@]}]="$f"; continue
      fi
      what[i]=building; building=$((building + 1)); busy="$busy$r"$'\n'
      continue
    fi
    waiting=$((waiting + 1))
    case "$busy" in *$'\n'"$r"$'\n'*) what[i]=checkout; continue ;; esac
    busy="$busy$r"$'\n'
    free="${free:-$(( slots - building ))}"
    if [ "$free" -gt 0 ]; then free=$((free - 1)); what[i]=go; else what[i]=slots; fi
  done
  [ "$ok" ]
}
# What the last look said of one entry, into is; blank when it was not there.
find_entry() {
  local i
  is=""
  for (( i = 0; i < ${#file[@]}; i++ )); do
    [ "${file[i]}" = "$1" ] && { is="${what[i]}"; return; }
  done
}
# Takes away what the last look, made under the lock, found dead or abandoned.
prune() {
  local i
  for (( i = 0; i < ${#file[@]}; i++ )); do
    [ "${what[i]}" = abandoned ] &&
      echo "build-slot: ${name[i]} held a slot for $(( (now - since[i]) / 60 )) min; counting it as abandoned." >&2
  done
  [ ${#spent[@]} -eq 0 ] || rm -f "${spent[@]}"
}
line() { echo "  ${name[$1]}, $(( (now - ${since[$1]:-$now}) / 60 )) min, in ${where[$1]}$2"; }
show() {
  local i
  for (( i = 0; i < ${#file[@]}; i++ )); do
    [ "${what[i]}" = building ] && line "$i"
  done
}

# A short lock around each look-and-take, so two builds can't take the last slot together; stale after 30 s. Waiting
# builds look without it and take it only to take a slot or to clear away dead entries.
lock="$dir/lock"
take_lock() {
  local n=0
  until [ ! -d "$lock" ] && mkdir "$lock" 2>/dev/null; do
    if [ $(( $(date +%s) - $(stat -f %m "$lock" 2>/dev/null || stat -c %Y "$lock" 2>/dev/null || date +%s) )) -ge 30 ]; then
      rmdir "$lock" 2>/dev/null
    fi
    n=$((n + 1)); [ "$n" -gt 60 ] && return 1
    sleep 0.5
  done
}
drop_lock() { rmdir "$lock" 2>/dev/null; }

case "${1:-status}" in
  status)
    if take_lock; then look && prune; drop_lock; else look; fi
    echo "build-slot: $building of $slots building, $waiting waiting."
    show
    [ "$waiting" -gt 0 ] && echo "waiting, first first:"
    for (( i = 0; i < ${#file[@]}; i++ )); do
      case "${what[i]}" in
        checkout) line "$i" " (waits for its checkout)" ;;
        slots) line "$i" " (waits for a free slot)" ;;
        go) line "$i" " (next)" ;;
      esac
    done
    exit 0 ;;
  release)
    rm -f "$dir/held/${2:?owner pid}"
    exit 0 ;;
  acquire) ;;
  *) echo "usage: build-slot.sh acquire <label> <owner-pid> [fold] | release <owner-pid> | status" >&2; exit 2 ;;
esac

label="${2:?label}"; owner="${3:?owner pid}"; fold="${4:-}"
held="$dir/held/$owner"
# This daemon's build already holds one.
if [ -e "$held" ] && look; then
  find_entry "$held"
  case "$is" in building|abandoned) exit 0 ;; esac
fi
# The ticket stands for this waiting script; it goes when the script does (a cancelled build kills it).
ticket="$dir/queue/$(printf '%010d' "$now")-$$"
trap 'rm -f "$ticket" "$dir/.new-$$"' EXIT
trap 'exit 1' INT TERM HUP
# One waits in a checkout already: fold into it. An included build's own tree (the same owner) doesn't count.
if [ "$fold" = fold ] && look; then
  root "$here"; mine="$r"
  for (( i = 0; i < ${#file[@]}; i++ )); do
    [ "${roots[i]}" = "$mine" ] && [ "${ownedby[i]}" != "$owner" ] || continue
    case "${what[i]}" in go|checkout|slots) ;; *) continue ;; esac
    echo "build-slot: not queued: a build already waits in this checkout (${name[i]}). Don't stack another. Fold yours"
    echo "into the next build: the same tasks (${label#*: }), from the same folder, through"
    echo "  ${0%/*}/build.py"
    echo "which waits for that build and gives you its log and exit code. What you have saved is in it."
    exit 1
  done
fi
write "$ticket" "$$" "$label" "$here" "$owner"

deadline=$(( now + wait_s ))
said=""
tries=0
ahead=0
why=""
# Exits with the slot if this build has it or it is this build's turn; run under the lock.
take() {
  look || return
  prune
  # Another build of the same tree (an included build) took the daemon's slot while this one waited.
  find_entry "$held"
  [ "$is" = building ] && { drop_lock; exit 0; }
  find_entry "$ticket"
  [ "$is" = go ] || return
  write "$held" "$owner" "$label" "$here"
  rm -f "$ticket"
  drop_lock
  echo "build-slot: $label may build ($((building + 1))/$slots building)."
  exit 0
}
while :; do
  if look; then
    find_entry "$held"
    [ "$is" = building ] && exit 0
    find_entry "$ticket"
    if [ "$is" = go ] || [ ${#spent[@]} -gt 0 ]; then
      take_lock && { take; drop_lock; }
    fi
  fi
  # How it stands after that look: the builds, this one's place and what it waits for.
  ahead=0 why="" seen=""
  for (( i = 0; i < ${#file[@]}; i++ )); do
    [ "${file[i]}" = "$ticket" ] && { why="${what[i]}"; break; }
    case "${what[i]}" in
      building) seen="$seen${file[i]##*/} " ;;
      go|checkout|slots) ahead=$((ahead + 1)) ;;
    esac
  done
  tick
  if [ "$now" -ge "$deadline" ]; then
    echo "build-slot: gave up on $label after ${wait_s}s; building:"
    show
    echo "Run it again when those have finished."
    exit 1
  fi
  # The first look again is soon and silent: an included build's ticket waits here only for its own tree's.
  if [ "$tries" -eq 0 ]; then tries=1; sleep 1; continue; fi
  seen="$seen|$ahead|$why"
  if [ "$said" != "$seen" ]; then
    [ "$why" = checkout ] && reason="for another build in its checkout" || reason="for a free slot"
    echo "build-slot: $label is waiting $reason, $ahead ahead in the queue; building (limit $slots):"
    show
    said="$seen"
  fi
  # Two to four seconds, unevenly, so the waiting builds don't all look at once.
  sleep "$(( 2 + RANDOM % 2 )).$(( RANDOM % 10 ))"
done
