# System: Ponder (the pack's way of showing)

What it is: the pack teaches by showing. Holding W over a block opens Create's Ponder with a scene that plays the
thing being done: a process card's steps, a formed frame going up course by course and struck, a Commons room walled
in and furnished, or the stations that train a skill. The Ledger plays the same scenes from its "▶ Watch it done"
mark (Processes, Skills, Home/rooms, Works), and how-to cards play theirs. Ian wants it treated as an essential
system, not an extra.

Code: Exile Core `compat/ponder/ExilePonderPlugin` (reads `assets/exile_core/ponder/{scenes,forms,rooms,skills}.json`)
and `ProcessScene`; Ledger `ledger/client/WatchMark`; `hints/client/HowToKey`. Data and tools: `scenes.json` is
hand-written (one per process or how-to card); `forms.json`, `rooms.json` and `skills.json` are written by
`tools/diegetics/gen_form_ponder.py`, `gen_room_ponder.py` and `gen_skill_ponder.py`; `gen_ponder.py` writes every
scene's `.nbt` and the `exile_core.ponder.*` lang lines. Docs: `tools/diegetics/README.md`.

**A new multiblock, room type, skill or card gets its scene by rerunning the generators, never by hand:**

    python3 tools/diegetics/gen_form_ponder.py; python3 tools/diegetics/gen_room_ponder.py
    python3 tools/diegetics/gen_skill_ponder.py
    python3 tools/diegetics/gen_ponder.py --lang OUT.json   # schematics; land OUT's lines into exile_core en_us.json with land.py --compose

Each has `--check`; `gen_ponder.py --check` also fails when exile_core's en_us.json lacks, differs in or keeps stale
scene lines (Ponder would show raw keys). CI (`.github/workflows/checks.yml`) runs all four checks.

Status 2026-12-11: about 80%. Every scene the data asks for is written (394: 128 cards, 29 frames, 74 rooms, 163
skills) with its schematic and text; the plugin was compiled once (12-10 scenes) but nothing since has been compiled
or seen in game. The last 20% is Ian's build and a look in game (#3230).

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every process card has a scene whose beats are the card's steps (`gen_ponder.py --check`) | Done |
| 2 | Every formed frame has a scene (`gen_form_ponder.py --check`) | Done, 29 frames |
| 3 | Every Commons room type has a scene, none left out | Done 2026-12-11: the bell tower, scriptorium, press house and fisher's hut were left out for want of a block; now 74/74 |
| 4 | Every skill something placeable trains has a scene | Done, 163/163 (Antigravity, #3238, 0026ee24; kept open there for the play check) |
| 5 | The remaining how-to cards (storage, defence, town, frontier) have scenes | Landed by Antigravity (#3239, bd0104e4); purely situational cards (crime, jailed, corpse) left without one on purpose; open there for the play check |
| 6 | The Ledger and how-to cards play the scenes | Done in code: WatchMark on Processes, Skills, Home/rooms, Works; HowToKey for cards |
| 7 | Scenes cannot silently go stale: generators' checks cover scenes, schematics and lang, and run in CI | Done 2026-12-11 |
| 8 | Compiled and seen in game: frames, rooms, skills, process cards play over the Ledger without raw keys or missing blocks | Ian's build, #3230 |

## Waiting on

- **Ian's build and play check:** #3230 (and the play checks Antigravity keeps open on #3238, #3239).
- **Every lane adding content:** rerun the generators above (the CI step fails until they do).
