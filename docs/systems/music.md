# Music and sound

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in
[music.md](../music.md) (the 100-track list, Suno prompts, consistency rules, wiring) and
[score-and-scenes.md](../score-and-scenes.md) (the music director, moments, scenes). The roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Music and sound").

## What the system is

The pack's own score and its player. Exile Core's music director (`music/ExileMusic`, `music/client/MusicDirector`)
plays one track per player from a stack of layers (Scene, Boss, Event, Place, Ground, Bed), with hand-overs, a breath
after fights and events, held silence and ducking under tells and voices. Server code pushes tracks: the Foundry suite
by level (`exile_frontier/foundry/FoundryMusic`), bosses through `FrontierBoss`, Starfall nights
(`exile_legends/calendar/StarfallNight`), and the ground by place (`music/GroundMusic`, rules in
`data/exile_core/exile/ground_music/`). Biome music discs (`music/BiomeDiscs`) record a biome's track. The tracks are
made in Suno v6 from `docs/music.md`'s prompts and cut by `tools/music/cut.py`; a track with no sound file yet plays
nothing and leaves vanilla's music alone, so the wiring can name every track before it exists. Ambient world sound is
AmbientSounds, the pack's one ambient engine (Ian kept it 2026-12-11; the Euphonium port is dropped, #612).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | The director is built: layers, hand-overs, breath, silence, ducking; then gaps between ground pieces, beds under the music, sections from cue sheets | Layers, hand-overs, breath, silence and ducking in code; gaps, beds and sections open on #1256 (Antigravity lane) |
| 2 | Every place pushes its track: ground by dimension, depth, biome and ring; places (Foundry, towns, structures); events; bosses; scene cues | Foundry, Starfall and bosses in code; ground done 2026-12-11 (`GroundMusic`, 26 rules over O, U and D), uncompiled; towns, structures (T01, S01, S02, S04, A11) and events (T04-T07) open on #3354; scene cues #3254 (Antigravity lane) |
| 3 | The five anchors (F01, O01, U02, B01, T03) are made and approved by Ian | Ian ruled 2026-12-11 (#1245): the PixelLab drafts are references only, and he makes the anchors himself in Suno. Agent drafts from PixelLab exist (2026-11-30, two takes each, list below) but the score's model is Suno v6 (rule 6), which agents can't drive (DESIGN-CALLS "Score and scenes" 10): Ian's Suno session |
| 4 | Priority-1 tracks (Acts 0-2, the frame, the first four bosses) cut in as OGG with cue sheets | 8 of the Foundry suite in (F02, S03, S05-S09, B06); the rest wait on the anchors (#1245, Ian's Suno session, then `cut.py`) |
| 5 | Biome discs play their tracks, and music sits at vanilla loudness in game | Disc songs for all 13 of our biomes in data; loudness check waits on Ian's build (#1245) |
| 6 | Act 10's broken world detunes the music | #2379 (Antigravity lane) |
| 7 | One ambient-sound engine | Done: AmbientSounds stays (Ian, 2026-12-11: "Keep AmbientSounds instead"); the Euphonium port is dropped, #612 closed |
| 8 | Docs current: music.md "Wiring", score-and-scenes.md, this page | Current 2026-12-11 |
| 9 | Compiled and heard in game | Waits on Ian's build |

## Anchor drafts (PixelLab, 2026-11-30)

Two takes each in Ian's PixelLab music library: F01 Eleven Pods, O01 Landfall, U02 The Dissonance, B01 The Tolling
Ring, T03 Hymn of the Hollowed. They were made before the score moved to Suno v6 for the Foundry suite. Ian ruled
2026-12-11 (#1245): they are references only; he makes the anchors in Suno himself.

## Ground rules (GroundMusic)

Highest priority wins: a dimension's track (D01-D12, the Reaches by their dimensions), then the Dissonance (U02), the
Starwake (U05), the Deep Dark (U04), deep caves below Y 0 (U03), caves (U01), the biome's own disc track (O02-O18),
and last the ring's general track (O01 Wake, O05 Settling, O09 Frontier, O14 Hardlands, O17 Outlands). Starfall
nights moved to the Event layer so a ground change can't cover O19.
