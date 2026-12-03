# Scene player #1255: remaining work and acceptance

The player and camera math already exist; `docs/score-and-scenes.md` describes their current JSON format. The issue is
not done: the existing implementation and the requested contract differ, and the runtime acceptance has not been run.

Done means a sample plays for one player and a group, the track JUnit tests pass, a GameTest proves group damage
immunity and skipping, and the existing kill-cam GameTest passes. The Library replay and all safety rules must also
work in the real client.

1. Define the requested data contract (audience self/radius/arena, player/position/entity anchor, shots and cue types)
   while retaining the existing `exile/scenes` data and callers. Test parsing and reject invalid data. Resolve arena
   membership through a caller-provided boundary, not a boss-specific branch in the scene player.
2. Synchronize views and holds with a server-supplied start tick. Account for delayed packets, loading and disconnects;
   make the group hold last through the longest view even when an individual skips or has a shorter seen form. Check
   that callbacks may start another scene and that existing as well as new threats cannot hurt the audience.
3. Add entity event and `Cue.say` timeline dispatch with a typed integration boundary, alongside sound, music and
   fades. Keep letterbox text to names. Add one-click replay of seen scenes in the Ledger Library, playing the whole
   scene at the player through the safe queue without clearing their seen record.
4. Exercise personal safe waiting, including an open client screen, and timeout at 60 seconds; exercise group holds,
   per-view skip, callbacks, seen forms and kill-cam coexistence. Use JUnit for pure track behavior and GameTests for
   server behavior. A client or multiplayer check is still needed to observe actual playback, screen and skip behavior.

On 2026-12-03 the required `tools/game-slot/build.py :exile-rules:test :exile-core:build` stopped before Gradle because
the sandbox denied `~/.cache/exile-build-slots/next/`. `./gradlew -I tools/game-slot/game-slot.init.gradle
:exile-core:runGameTestServer` stopped before launch because the Gradle wrapper lock under `~/.gradle` was denied.
Neither failure is a test result; do not bypass the shared queues or change the game-slot hold.
