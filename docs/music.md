# Music: the track list and Suno prompts

Draft, 2026-11-30. This is every piece of music the pack needs, where each one plays, and a prompt to make it in Suno.
Nothing in the pack plays custom music yet; how it gets wired in is at the end ("Wiring"). When each track plays,
how they hand over to each other, and the cutscenes they score are in [score-and-scenes.md](score-and-scenes.md).

The design follows the story (`docs/inspiration/2026-11-29-story-acts-0-10.md`): the order **rang the stars down with
bells**, and the Hollow Star **drew back**. So the score has one sound for each:

- **The Toll** (the order, Resonance, the player): a slow four-note falling bell figure, D5, A4, G4, D4. It is the
  title theme's first notes and comes back in every act, played on that act's instrument. **In Act 0 it is only three
  notes**: the fourth never comes until the first boss falls (F04). In Act 10 each Reach carries one of the four notes.
- **The Draw** (the Hollow Star, the Dissonance): a bell played backwards, a swell that inhales and stops dead. It is
  the only sound the Hollow Star makes in the music, and it gets more frequent act by act.

**The instruments climb the tech ladder**, as the gear does. Each age adds its section and keeps the ones before, so
Act 0 is a lone dulcimer and Act 10 is everything at once:

| Act | Age | Adds | Feels like |
|---|---|---|---|
| 0 | Copper | hammered dulcimer, nylon guitar, low whistle, frame drum, a handbell | alone, early morning, making do |
| 1 | Brass | horns, euphonium, tubular and tower bells | a town, a church tower heard across fields |
| 2 | Silver | glass harmonica, celesta, crystal bowls (tuned and detuned) | something beautiful going sour |
| 3 | Electric | analogue synth pads, clockwork and ratchet percussion | machines stopped mid-task |
| 4 | Steel | anvils, low brass, industrial percussion, male choir | heat, weight, the forge |
| 5 | Alloy | full orchestra, timpani, storm | the war plan, scale |
| 6 | Echo | almost nothing: sub drones, breath, one bell far off | listening, holding still |
| 7 | Silicon | pulse synths, arpeggiators, pipe organ | the Nether star unbound, endless supply |
| 8 | Void | granular ambient, reversed textures, wordless female voice | the sky opening |
| 9 | Orbital | space synths, brass fanfare, marching snare | war engines waking |
| 10 | Starfire | orchestra, choir and synth together; each Reach its element | the last push |

**Two rules for every prompt.** No artist or game names (Suno refuses them, and the pack takes no one's music). Biome
and dimension tracks stay sparse and quiet, since they play for hours across a server's life; boss and event tracks
carry the energy.

## How to use the prompts

- **Instrumental** is on for every track except the three marked *sung*.
- Paste **Style** into Style of Music, and **Exclude** into Exclude Styles.
- In the lyrics box of an instrumental, paste the track's **Shape** (or the default below). Suno reads bracketed tags as
  structure even with no words.
- Make two or more takes, keep the best, and extend it if it ends early. Pick takes that **end cleanly**, without a
  fade, so loops can be cut.
- **Append the group's house tail** (next section) to every Style, word for word.
- **On Suno v6** (the score's model, rule 6): use Advanced mode. It has no Instrumental switch, so every Style starts
  `instrumental` and Lyrics holds only the bracketed Shape; Exclude Styles is under More Options. Download WAV;
  when its WAV won't prepare, the M4A (Opus, about 140 kbps) will do, noted as the cue sheet's `source`, until a WAV
  replaces it.
- Default Shape for an ambient track: `[Intro] [Theme] [Breakdown] [Theme] [Outro]`. For a boss:
  `[Intro: tell] [Phase 1] [Build] [Phase 2] [Break] [Phase 3] [End: hard stop]`. For an ambient bed:
  `[Intro] [Drift] [Drift] [Outro]`.

## Keeping it consistent

A hundred tracks made over weeks, maybe by more than one person, have to sound like one score. These rules are how.

**1. This file is the source of truth.** Change a prompt here first, then regenerate. A prompt tweaked only in Suno is
lost the next time someone regenerates, and the score drifts.

**2. The house tails.** Every Style ends with its group's tail, so every track shares a recording sound:

| Tail | Groups | Append to Style |
|---|---|---|
| **Score** | F, O, U, S, D, and T01-T03 | `, cohesive game soundtrack, warm natural recording, close-miked acoustic instruments, soft room reverb, wide gentle dynamics, no modern pop production, no sound effects` |
| **Fight** | B, and T04-T07 | `, cohesive game soundtrack, live orchestral recording, punchy but natural, no modern pop production, no risers, no sound effects` |
| **Bed** | A | `, cohesive game soundtrack, ambient bed, no melody, no percussion, very slow evolution, very quiet, seamless, no sound effects` |

And every Exclude ends with `, EDM, dubstep, trap, pop vocals, lo-fi hip hop, sound effects`.

**3. No sound effects in the music.** The world makes its own (Ambient Sounds, the pack's one ambient engine, which
Ian kept over a Euphonium port on 2026-12-11, #612; the pack's cues; each boss's sound events). A bird or a thunderclap baked into a track doubles the real one and gives away the loop. Suggest a sound with
an instrument instead: a flute trill for birdsong, timpani for thunder, a harp for running water.

**4. Anchors first.** Five tracks set the sound for the rest. Make them first, in this order, and have Ian approve each
before its group goes on. Ian makes the anchors himself in Suno (2026-12-11, #1245); the PixelLab drafts of 2026-11-30
are references only:

| Anchor | Sets | Judge against it |
|---|---|---|
| F01 Eleven Pods | the Toll's melody and the score's recording sound | everything |
| O01 Landfall | the overworld's sound and pace | O, U, S, A |
| U02 The Dissonance | the Draw | every track marked Draw |
| B01 The Tolling Ring | the fight sound | B, T04-T07 |
| T03 Hymn of the Hollowed | the sung voice | F05, B22 |

Judge every new take by playing it straight after its anchor and its neighbours (the other tracks of its ring or act).
If it doesn't sit beside them, it is the wrong take, however good it is alone.

**5. The Toll.** Make every track marked Toll with Suno's cover from the approved F01, with the track's own Style, so
the melody carries; a text prompt alone drifts. The Toll is always stated in D. Act 0's tracks keep it to three notes.

**6. One model.** Make the whole score on one Suno model version and write it in the log. If the model changes
partway, finish the current group on the old one, or remake that group's anchor on the new one first and judge
everything after against it.

**7. Voices.** When a sung take is approved, save it as a Persona (where the plan has them) and make the other tracks
with that singer from it.

**8. Reject a take when** any of these is true:
- a voice sings where none should, or a choir garbles into fake words;
- a ground track or bed has drums, or a bed has a melody;
- it has a sound effect (rule 3);
- it has modern pop sheen, risers, drops, sidechain pumping;
- Suno's artefacts are audible: warbling sustained notes, smeared attacks, a metallic shimmer on cymbals, a sudden
  change of mix halfway;
- a looping track fades out instead of ending, or its tempo drifts;
- it sounds like a melody someone would recognise;
- it fails rule 4.

**9. Log every kept take.** The cue sheet beside the file (`assets/<mod>/exile_music/<id>.json`) records where it
came from as well as how to cut it:

```json
{"id": "o02", "title": "Rushlight", "suno": "<song link>", "model": "<version>", "take": 2,
 "date": "2026-12-03", "style_sha": "<first 8 of sha1 of the Style line as written here>",
 "bpm": 66, "beats_per_bar": 4, "sections": [{"name": "loop", "start": 0.0, "end": 148.4}]}
```

`tools/music/cut.py` warns when a Style here no longer matches its `style_sha`: that track is stale and wants a new
take.

**10. Mastering, the same for all.** Download the lossless file where the plan allows. `tools/music/cut.py` does the
rest identically for every track:
- integrated loudness matched to vanilla's music (-18 LUFS, the median of its 1.21.1 tracks, measured once and written
  in the script); beds 10 LU below it; stings
  at music level; true peak at most -1 dBTP;
- 48 kHz stereo OGG Vorbis, quality 5;
- loops closed with a two-beat crossfade at the loop point, ends cut on the beat with no fade.

**11. Names.** Files are `<id>_<slug>.ogg` in lower case (`o02_rushlight.ogg`; sections add `_phase2`); the sound
event is `exile_core:music.<id>`.

**12. Adding a track.** Give it a group and the next ID, its act's instruments (the table above), its motif (Toll,
Draw or none), its house tail, and a line in the track list. If it marks a moment, add it to the moment map in
[score-and-scenes.md](score-and-scenes.md).

**13. Rights.** Make the tracks on a paid Suno plan, so the group owns what it makes under Suno's terms (check the
terms current when you start). The pack is private, but the tracks are still the group's.

## The track list

100 tracks in eight groups. **Pri** is when it is needed: **1** for the first sessions (Acts 0 to 2), **2** for Acts 3 to
6, **3** for Acts 7 to 10. Length is the target for one take. *Disc* means it is also a biome music disc (#1181): the
recorder takes it in its biome.

### F: Frame

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| F01 | Eleven Pods | Title screen | 1 | 3:00 | Toll, three notes |
| F02 | The Wake Hall | Scene W1 (first wake); inside the Wake Hall | 1 | 2:30 | Toll, three notes |
| F03 | Iteration | Sting on respawn at the pod | 1 | 0:15 | Toll, three notes, unresolved |
| F04 | A Rung Falls | Sting when a boss falls, under the Pod Log entry | 1 | 0:25 | Toll completed, major |
| F05 | The Sky Fills With Stars | Ending, when the Hollow Star falls; credits | 3 | 3:30 | *Sung*. Toll |
| F06 | Afterlight | The emptied Realm before the Echoes | 3 | 3:00 | Toll, Draw |
| F07 | The Seal Breaks | Scene S2: the Dragon falls, the End's sky splits | 3 | 0:45 | Draw, huge |
| F08 | The Cannon | Scene S4: the four keys, the beam, into the Dark Realm | 3 | 1:00 | Toll, all four notes |
| F09 | The Twelfth Pod | Scene S6: the Archon wakes | 3 | 0:40 | Toll as a march, slow |
| F10 | Eleven Names | Scene S1: the Archive's ledger | 2 | 0:40 | Toll |

### O: Overworld, by ring and biome

One general track per ring for vanilla and Terralith biomes in it, and one for each of our thirteen biomes.

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| O01 | Landfall | The Wake ring (Act 0), general | 1 | 3:00 | Toll, three notes |
| O02 | Rushlight | Sedgemere | 1 | 2:30 | Disc |
| O03 | White Downs | Chalk Downs | 1 | 2:30 | Disc |
| O04 | Withies | Hazel Coppice | 1 | 2:30 | Disc |
| O05 | Settling | The Settling (Acts 1 to 2), general | 1 | 3:00 | Toll |
| O06 | Peat Smoke | Blackmoss Fen | 1 | 2:30 | Disc |
| O07 | Heather Honey | Heathmoor | 1 | 2:30 | Disc |
| O08 | Fogwood | Fogwood | 1 | 2:30 | Disc |
| O09 | The Frontier | The Frontier (Acts 3 to 4), general | 2 | 3:00 | |
| O10 | Strata | Banded Scarps | 2 | 2:30 | Disc |
| O11 | Saltcrust | Saltcrust Flats | 2 | 2:30 | Disc |
| O12 | Sinkwater | Sinkwater Karst | 2 | 2:30 | Disc |
| O13 | Stormglass | Stormglass Erg | 2 | 2:30 | Disc |
| O14 | The Hardlands | The Hardlands (Acts 5 to 6), general | 2 | 3:00 | |
| O15 | Steam Over Snow | Smokewater Hollows | 2 | 2:30 | Disc |
| O16 | Tusk Steppe | Tusk Steppe | 2 | 2:30 | Disc |
| O17 | The Outlands | The Outlands (Acts 7 to 9), general | 3 | 3:00 | Draw |
| O18 | Stonewood | Stonewood Barrens | 3 | 2:30 | Disc |
| O19 | Starfall Night | Starfall nights, Act 1 on | 1 | 3:00 | Toll |

### U: Underground and spreading biomes

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| U01 | Copper Sings | Caves above Y 0 | 1 | 2:30 | Toll, three notes |
| U02 | The Dissonance | Dissonance biomes and chiming spires | 1 | 3:00 | Draw |
| U03 | The Deep | Below Y 0 (The Deep, #1170) | 2 | 3:00 | |
| U04 | Hushwood | The Hushwood, the Deep Dark, Ancient Cities | 2 | 3:00 | Near silence |
| U05 | Starwake | The Starwake counter-biome (Act 8) | 3 | 3:00 | Toll, bright |

### T: Towns, events and nights

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| T01 | The Commons | Inside a town, by day | 1 | 3:00 | |
| T02 | Harvest Moon Jig | Festivals | 2 | 2:00 | |
| T03 | Hymn of the Hollowed | Hollowed Watch camps; the creed tablets | 2 | 2:30 | *Sung* |
| T04 | Raid | Hollowed raids and invasions | 1 | 2:30 | Hymn melody, fast |
| T05 | The Long Toll | The Long Toll challenge night | 2 | 3:00 | Toll, relentless |
| T06 | The Sour Moon | The Sour Moon night | 2 | 3:00 | Draw |
| T07 | Wreckers | The Wreckers event | 2 | 2:30 | |

### S: Structures

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| S01 | Tuning Tower | The order's half-buried tuning towers | 1 | 2:30 | Toll |
| S02 | Stopped Mid-Sentence | The order's seized workshops (Act 3) | 2 | 2:30 | |
| S03 | The Sunken Foundry | The Foundry's stair and the Archive | 1 | 3:00 | Toll; the Foundry's note |
| S04 | Starwatch | Starwatch observatories (End and Moon) | 3 | 3:00 | Toll |
| S05 | The Keeper's Floor | The Keeper's Hall while the Keeper sleeps | 1 | 2:30 | the Foundry's note |
| S06 | The Warders' Cells | The labyrinth's top layer, the prison (Act 4) | 2 | 2:30 | the Foundry's note |
| S07 | The Pouring Floors | The labyrinth's two forge layers (Act 4) | 2 | 3:00 | the Foundry's note |
| S08 | Where the Note Was Kept | The labyrinth's deep layer (Act 5) | 2 | 3:00 | Draw; the Foundry's note |
| S09 | The Descent | The Descent's room and the drop to the Nether | 2 | 1:30 | Toll, all four notes; the Foundry's note |

**The Foundry suite** (F02, S03, S05 to S09, B06; Ian, 2026-12-02: "a specific soundtrack" for the Sunken Foundry). The order tuned every bell to the Foundry's note, so every track in the Foundry holds it: a low D under the music, like the hum a great bell keeps after it is struck. Each level has its own piece, and the instruments climb as you go down, from Act 0's dulcimer in the Wake Hall to Act 4's anvils and choir on the pouring floors and Act 5's orchestra in the deep. The note wavers in the deep, where the Resonance was let in, and at the Descent it sinks a step to C, the Nether's key (D01). Each level's piece loops while you are on it (a Place layer, "Wiring" below); the Keeper's fight is B06. The suite is
made ahead of the anchors (rule 4), because Ian asked for it first: S03 is its anchor until F01 is approved, and then
its Toll tracks (F02, S03, S09) are remade by cover from F01 (rule 5) and the rest judged against it.

### D: Dimensions and the Reaches

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| D01 | Forges Kept Hot | The Nether | 2 | 3:00 | |
| D02 | Undergarden | The Undergarden | 2 | 3:00 | |
| D03 | Twilight | The Twilight Forest | 2 | 3:00 | |
| D04 | The Aether | The Aether | 2 | 3:00 | |
| D05 | The Otherside | The Otherside | 2 | 3:00 | Near silence |
| D06 | The Lock | The End | 3 | 3:00 | Draw |
| D07 | Mare and Highlands | Orbit and the Moon | 3 | 3:30 | |
| D08 | The Gearward | The motion Reach | 3 | 3:00 | Toll, its one note |
| D09 | The Kiln | The heat Reach | 3 | 3:00 | Toll, its one note |
| D10 | The Stormwire | The current Reach | 3 | 3:00 | Toll, its one note |
| D11 | The Prism | The light Reach | 3 | 3:00 | Toll, its one note |
| D12 | The Dark Realm | The Dark Realm | 3 | 3:00 | Draw only |

### B: Bosses

Each boss has its own theme, as Terraria's do (`docs/progression/terraria/bosses.md`). Each takes its act's
instruments and plays its signature verb. **The Recurrence** (the boss rush) reuses each boss's theme in turn, so it
needs nothing new.

| ID | Boss | Rung | Pri | Length | Its verb, in music |
|---|---|---|---|---|---|
| B01 | The Tolling Ring | 1 | 1 | 3:00 | Toll; drops out for the Hush |
| B02 | The Ooze Regent | 1b | 1 | 2:30 | Wet, sliding bass; a heartbeat inside |
| B03 | The Splinter Matriarch | 2 | 1 | 3:00 | Plucked strings snapping |
| B04 | The Thrummother | 2 side | 1 | 2:30 | A dance in counted beats |
| B05 | The Mossback Engine | 3 | 2 | 3:00 | A rolling 6/8 that gathers speed |
| B06 | The Foundry Keeper | 4 | 2 | 3:00 | Heat rising, then quenched |
| B07 | The Slag Regent | 5 | 2 | 3:00 | A draught that chokes |
| B08 | The Gale Orrery | 5 | 2 | 3:00 | Wind in gusts; a waltz of orbits |
| B09 | The Warden | 6 | 2 | 3:00 | Silence as a weapon |
| B10 | The Wither | 7 | 3 | 3:00 | A tithe counted down |
| B11 | The Ender Dragon | 8 | 3 | 3:30 | A heave, a sea shanty in the sky |
| B12 | The Gleam Consort | 9 side | 3 | 2:30 | Muffled, swallowed |
| B13 | The Sapper Leviathan | 9 | 3 | 3:00 | Chains and stretching bronze |
| B14 | The Crane Foreman | 9 | 3 | 3:00 | Tool-arms in turn |
| B15 | The Iron Harrier | 9 | 3 | 3:00 | Wings and a stoop |
| B16 | The Escapement | Reach | 3 | 3:30 | Ticking; time stops |
| B17 | The Crucible Wyrm | Reach | 3 | 3:30 | A long ride, rising and diving |
| B18 | The Arc Tyrant | Reach | 3 | 3:30 | Charge building to a stroke |
| B19 | The Prism Choir | Reach | 3 | 3:30 | The Ring's toll, turned over, in glass and voices |
| B20 | The Hollow Star | Finale | 3 | 5:00 | Toll against Draw; four phases |
| B21 | The Echoes | Afterlight | 3 | 3:30 | The Toll remembered, out of order |
| B22 | The Archon | Afterlight | 3 | 4:00 | The title theme as a march, sung |
| B23 | Vohr Ym Terat | 9 side | 3 | 3:00 | A danse macabre on a music box that winds down |
| B24 | Kaplan | Core (Act 10) | 3 | 3:30 | A giant's march at 80 bpm: timber groaning, chains, a forge breathing |

### A: Ambient beds

A bed is a quiet, melody-free texture that fills the long gaps between pieces, so the world is never quite empty and
never busy. It sits under the music (the director's lowest layer): it fades out over 8 s when a piece starts and back
in after it. Beds are in the key of their ring's general track, have no percussion and no tune, and sit 10 LU below
the music. The story's silences (the first night, the night after the Warden, the Dark Realm) silence the beds too.

| ID | Title | Plays | Pri | Length |
|---|---|---|---|---|
| A01 | First Light | The Wake ring, day | 1 | 4:00+ |
| A02 | Cold Camp | The Wake ring, night | 1 | 4:00+ |
| A03 | Fields Over | The Settling, day | 1 | 4:00+ |
| A04 | Lamplit | The Settling, night | 1 | 4:00+ |
| A05 | Wide Country | The Frontier, day | 2 | 4:00+ |
| A06 | Wire and Stars | The Frontier, night | 2 | 4:00+ |
| A07 | Frost Light | The Hardlands, day | 2 | 4:00+ |
| A08 | Long Winter | The Hardlands, night | 2 | 4:00+ |
| A09 | Smog Horizon | The Outlands, day | 3 | 4:00+ |
| A10 | Heavy Sky | The Outlands, night | 3 | 4:00+ |
| A11 | Hearth | Inside a home the room scanner counts | 1 | 4:00+ |
| A12 | Grey Day | Any ring while it rains (replaces the ring's bed) | 1 | 4:00+ |
| A13 | Under | Caves and mines above the Deep | 1 | 4:00+ |
| A14 | Ember Bed | The Nether | 2 | 4:00+ |
| A15 | Void Bed | The End | 3 | 4:00+ |
| A16 | Stillness | Orbit and the Moon | 3 | 4:00+ |

## The prompts

### F: Frame

**F01 Eleven Pods** (title)
- Style: `instrumental, cinematic folk ambient, 70 bpm, D minor, felt piano and hammered dulcimer, a slow falling bell motif of three notes (D, A, G) on a distant tower bell that never resolves, the cello reaching for the missing fourth note, sparse and patient, wonder and loss, long reverb, starlit night, strings swell once then fall back to a lone bell`
- Exclude: `vocals, drums, EDM, trap, rock`
- Shape: `[Intro: one distant bell, three notes] [Theme: dulcimer takes the motif] [Swell: strings] [Bridge: a bell swell played backwards, cut short] [Outro: lone bell]`

**F02 The Wake Hall**
- Style: `instrumental, ambient, 60 bpm, D minor, cold glass pads, a low D held under it like the hum of a great bell, felt piano playing a three-note falling bell motif slowly that never resolves, low whistle answers, sense of waking alone in a sealed hall, hopeful at the end`
- Exclude: `vocals, drums, EDM`

**F03 Iteration** (sting)
- Style: `instrumental, short sting, 15 seconds, a soft noise swell, then a single handbell plays three falling notes and stops short, felt piano chord left unresolved, D minor, quiet`
- Exclude: `vocals, drums, long intro`
- Shape: `[Intro] [End]`

**F04 A Rung Falls** (sting)
- Style: `instrumental, triumphant short sting, 25 seconds, tower bells peal a four-note falling motif in D major, the last note finally arriving, horns answer, timpani roll, warm and earned, ends on a held chord`
- Exclude: `vocals, EDM, fade out`
- Shape: `[Intro] [Fanfare] [End]`

**F05 The Sky Fills With Stars** (ending; *sung*)
- Style: `cinematic folk ballad, 76 bpm, D major, warm unpolished voice, fingerpicked nylon guitar and hammered dulcimer, tower bells, full strings and choir enter at the last chorus, bittersweet, a long road home, ends on a lone bell`
- Exclude: `EDM, trap, autotune, rock drums`
- Lyrics:
  ```
  [Intro: a lone bell, four notes]

  [Verse 1]
  I woke eleven times in the cold,
  a number on the glass and a name I wasn't told.
  I followed the wire where the pylons lean,
  and I rang the copper till it sang for me.

  [Chorus]
  And the sky fills with stars,
  every one we let fall,
  every bell that we struck
  coming home to the call.

  [Verse 2]
  We tuned the hearts of the four that fell,
  we built the cannon and we rang the bell.
  If this is the old crime done again,
  let the stars decide when the ringing ends.

  [Bridge: hummed, the four-note motif]

  [Final Chorus: choir and strings]
  And the sky fills with stars,
  every one we let fall,
  every bell that we struck
  coming home to the call.

  [Outro: a lone bell]
  ```

**F06 Afterlight**
- Style: `instrumental, ambient orchestral, 56 bpm, D major, high sustained strings, wordless choir far away, a four-note falling bell motif played softly then answered by the same bell played backwards, an empty place after a battle, uncertain peace`
- Exclude: `drums, EDM, vocals with words`

**F07 The Seal Breaks** (scene S2)
- Style: `instrumental, cinematic orchestral, 60 bpm building to 120, E minor, a sharp glass-bell strike, low brass and wordless female voice rising, bell swells played backwards growing enormous, the sky splitting open, awe and fear, ends on one meteor-like impact`
- Exclude: `EDM, dubstep, words`
- Shape: `[Intro: a glass-bell strike] [Rise] [Climax: the sky splits] [End: impact, hard stop]`

**F08 The Cannon** (scene S4)
- Style: `instrumental, cinematic orchestral with choir and synths, 90 bpm, D minor to D major, four bells each struck once in turn, a vast machine charging, rising strings and choir, a beam fired into the sky, triumphant then swallowed by silence`
- Exclude: `EDM drops, dubstep, words`
- Shape: `[Intro: four bells, one by one] [Charge] [Fire] [Ascent] [End: white silence]`

**F09 The Twelfth Pod** (scene S6)
- Style: `instrumental, cinematic, 66 bpm, D minor, a cold shimmer, a slow processional march on low brass and timpani built from a four-note falling bell motif, a single choir chord as he stands, grand and unsettling`
- Exclude: `EDM, words`

**F10 Eleven Names** (scene S1)
- Style: `instrumental, intimate cinematic, 60 bpm, D minor, felt piano and solo cello, eleven soft bell strikes, the four-note falling motif played once very quietly, recognition and grief`
- Exclude: `drums, EDM, words`

### O: Overworld

**O01 Landfall** (the Wake ring)
- Style: `instrumental, pastoral folk ambient, 72 bpm, G major, solo hammered dulcimer, nylon guitar, low whistle, light frame drum, high flute trills like birdsong, three falling notes on a small handbell now and then with the fourth left unplayed, open sky, the first morning, making do`
- Exclude: `vocals, electric guitar, synth, EDM`

**O02 Rushlight** (Sedgemere)
- Style: `instrumental, gentle folk ambient, 66 bpm, F major, nylon guitar and soft low whistle, rippling harp like a slow river, calm and green at dusk`
- Exclude: `vocals, drums, synth`

**O03 White Downs** (Chalk Downs)
- Style: `instrumental, pastoral, 80 bpm, D mixolydian, hammered dulcimer, fiddle drone, small pastoral bells far off, wide rolling hills, short grass and white chalk, bright and dry, a knapper's tapping as percussion`
- Exclude: `vocals, synth, EDM`

**O04 Withies** (Hazel Coppice)
- Style: `instrumental, woodland folk, 74 bpm, A minor, plucked harp and recorder, soft woodblock like cutting hazel rods, dappled light, bluebells, quiet craft, a little playful`
- Exclude: `vocals, synth, drums`

**O05 Settling** (the Settling ring)
- Style: `instrumental, folk orchestral, 76 bpm, Bb major, dulcimer and nylon guitar joined by soft horns and euphonium, a church tower bell plays a four-note falling motif across the fields, people nearby, cool weather, homely`
- Exclude: `vocals, synth, EDM, rock`

**O06 Peat Smoke** (Blackmoss Fen)
- Style: `instrumental, dark folk ambient, 60 bpm, E minor, bowed psaltery and low whistle, low reed drone, slow smoke, black pools and white bog cotton, melancholy but safe`
- Exclude: `vocals, drums, synth`

**O07 Heather Honey** (Heathmoor)
- Style: `instrumental, upland folk, 84 bpm, G mixolydian, fiddle and euphonium, low strings humming like bees, breathy flute, purple heather, granite tors, a hiker's steady pace, warm`
- Exclude: `vocals, synth, EDM`

**O08 Fogwood** (Fogwood)
- Style: `instrumental, misty ambient folk, 58 bpm, D dorian, felt piano and nylon guitar heavily reverbed, a low horn far away, soft plucked harp drips, ferns, close grey air, mysterious and gentle`
- Exclude: `vocals, drums, EDM`

**O09 The Frontier** (the Frontier ring)
- Style: `instrumental, frontier folk with subtle electronics, 84 bpm, E minor, nylon guitar and dulcimer over a warm analogue synth pad, light clockwork ticking percussion, horns hold long notes, a four-note bell motif on a vibraphone, big country, new machines`
- Exclude: `vocals, EDM drops, rock`

**O10 Strata** (Banded Scarps)
- Style: `instrumental, desert canyon ambient, 70 bpm, D phrygian, slide guitar and dulcimer, tapped stone percussion, layered drones stacked like rock bands, dry heat, ancient time`
- Exclude: `vocals, EDM`

**O11 Saltcrust** (Saltcrust Flats)
- Style: `instrumental, minimal ambient, 62 bpm, A lydian, glass harmonica and soft synth pad, shimmer over white glare, a soft brushed rhythm, empty and bright, heat haze`
- Exclude: `vocals, drums, EDM`

**O12 Sinkwater** (Sinkwater Karst)
- Style: `instrumental, jungle ambient, 78 bpm, F lydian, marimba and kalimba, plucked drips into deep pools, light hand percussion, turquoise water, flute calls, curious and lush`
- Exclude: `vocals, EDM, trap`

**O13 Stormglass** (Stormglass Erg)
- Style: `instrumental, desert storm ambient, 88 bpm, C# minor, oud-like plucked strings over an analogue synth drone, timpani rolls like thunder, sudden synth crackles, breathy synth wind over dunes, tense and grand`
- Exclude: `vocals, EDM drops`

**O14 The Hardlands** (the Hardlands ring)
- Style: `instrumental, cold orchestral folk, 70 bpm, C minor, low strings and horn, fiddle melody, anvil ring far off, frost and wind, hard winters, endurance, a four-note bell motif on low brass`
- Exclude: `vocals, EDM, synth leads`

**O15 Steam Over Snow** (Smokewater Hollows)
- Style: `instrumental, winter ambient, 60 bpm, E major, celesta and felt piano, warm pad like steam rising, bubbling celesta, slow descending chimes like snow, a warm place in deep cold, comforting`
- Exclude: `vocals, drums`

**O16 Tusk Steppe** (Tusk Steppe)
- Style: `instrumental, steppe folk, 92 bpm, D dorian, bowed horsehair fiddle, frame drums like distant hooves, low throat drone without words, big sky, herds of mammoths, endless pale grass`
- Exclude: `vocals with words, EDM`

**O17 The Outlands** (the Outlands ring)
- Style: `instrumental, sci-fi western ambient, 76 bpm, B minor, slide guitar and pulse synth arpeggio, pipe organ swells, occasional bell swells played backwards, smog on the horizon, the sky getting heavier, lonely`
- Exclude: `vocals, EDM drops`

**O18 Stonewood** (Stonewood Barrens)
- Style: `instrumental, sparse desert ambient, 64 bpm, F# minor, kalimba and glass chimes, low synth drone, breathy flute through hollow stone, opal glints, a forest turned to stone, still and eerie`
- Exclude: `vocals, drums`

**O19 Starfall Night**
- Style: `instrumental, nocturne, 64 bpm, D minor to D major, celesta and felt piano, tiny chimes like falling shards, soft strings, a four-note falling bell motif high and slow, wonder at the night sky`
- Exclude: `vocals, drums, EDM`

### U: Underground

**U01 Copper Sings** (caves)
- Style: `instrumental, cave ambient, 58 bpm, A minor, struck copper pipes and metal bowls, plucked drips on metal, deep reverb, three falling notes on a ringing copper pipe that stop short, curiosity in the dark`
- Exclude: `vocals, EDM`

**U02 The Dissonance**
- Style: `instrumental, eerie ambient, 54 bpm, atonal, detuned crystal bowls and glass harmonica slightly out of tune, bell swells played backwards that cut off, low sour drone, chiming spires, beautiful things going wrong`
- Exclude: `vocals, drums, EDM`

**U03 The Deep**
- Style: `instrumental, deep underground ambient, 50 bpm, C minor, sub bass pressure, slow breath-like swells, a high piccolo note far away, slow metallic groans, darkness and weight, a heartbeat at the end`
- Exclude: `vocals, EDM`

**U04 Hushwood** (and the Deep Dark)
- Style: `instrumental, near-silent ambient, 40 bpm, very sparse, long silences, one soft sub drone, a single bell far away every thirty seconds, faint woodblock clicks, the sense that something is listening`
- Exclude: `vocals, drums, melody, EDM`

**U05 Starwake**
- Style: `instrumental, luminous ambient, 70 bpm, E major, shimmering glass pads, celesta, wordless female voice, a four-note falling bell motif bright and clear, starlit grass and pale glass, healing`
- Exclude: `drums, EDM`

### T: Towns, events and nights

**T01 The Commons** (town by day)
- Style: `instrumental, cozy village folk, 96 bpm, G major, accordion and fiddle, nylon guitar, hand claps, a town bell, bustling, friends and neighbours, warm and busy`
- Exclude: `vocals, EDM, rock`

**T02 Harvest Moon Jig** (festivals)
- Style: `instrumental, lively folk jig, 132 bpm, D major, 6/8, fiddle, tin whistle, bodhran, accordion, stamping feet, a harvest dance, joyful`
- Exclude: `vocals, EDM, synth`

**T03 Hymn of the Hollowed** (*sung*)
- Style: `dark folk hymn, 68 bpm, A minor, low unison chant of many voices, no instruments but a drone and a struck stone, solemn and bitter, a creed sung in a field`
- Exclude: `EDM, pop, drums kit, guitar`
- Lyrics:
  ```
  [Intro: low drone]

  [Verse]
  They rang the sky and the sky came down,
  gold in the furrow, fire in the town.
  We drank the dust when the rains forgot;
  what was rung was never bought.

  [Chorus]
  Hollow, hollow, take them home,
  every star they made their own.
  Bell and wheel and iron hand,
  give the sky back, give the land.

  [Verse]
  Break the wheel and still the bell,
  what they hoarded, we will tell.
  One star turned and would not fall;
  it remembers, it keeps them all.

  [Chorus]

  [Outro: struck stone, silence]
  ```

**T04 Raid**
- Style: `instrumental, war folk, 140 bpm, A minor, the hymn melody played fast on war horns, pounding frame drums, war cries without words, an attack on the town, urgent`
- Exclude: `vocals with words, EDM, synth`

**T05 The Long Toll** (challenge night)
- Style: `instrumental, dread, 100 bpm, D minor, a tower bell tolling the same four-note falling motif again and again, low strings ostinato, timpani on every toll, it will not stop, endurance until dawn`
- Exclude: `vocals, EDM`

**T06 The Sour Moon**
- Style: `instrumental, horror ambient, 76 bpm, Bb minor, detuned glass harmonica, bell swells played backwards, slow throbbing bass, a sickly moon, creatures restless`
- Exclude: `vocals, EDM drops`

**T07 Wreckers**
- Style: `instrumental, pirate folk action, 128 bpm, E minor, fiddle and accordion, heavy stomps, ratchets and anvil, lanterns on a stormy coast, raiders after the cargo`
- Exclude: `vocals, EDM`

### S: Structures

**S01 Tuning Tower**
- Style: `instrumental, ruin ambient, 60 bpm, D minor, tuning forks struck and ringing, bronze bells half muffled by earth, the four-note falling motif tried and not finished, old and sacred`
- Exclude: `vocals, drums`

**S02 Stopped Mid-Sentence** (seized workshops)
- Style: `instrumental, eerie mechanical ambient, 66 bpm, F minor, clockwork ticking that slows and stops, analogue synth pad, music box that winds down, abandoned workshop, tools left on the bench`
- Exclude: `vocals, EDM`

**S03 The Sunken Foundry** (the stair and the Archive; remade ambient, Ian 2026-12-02: "I want more ambient music")
- Style: `instrumental, dark ambient, 60 bpm, D minor, a low D drone held throughout like the hum of a great bell, slow swelling string pads, tubular bells ringing out far below and fading, sparse hammered dulcimer notes with long silences between them, soft euphonium breaths, candlelit stillness, an archive kept in perfect order, the four-note falling bell motif once on a distant tower bell`
- Exclude: `vocals, drums, drum kit, percussion, upbeat`
- Shape: `[Intro: the low hum alone] [Drift: strings and far bells] [Bell: four falling notes, far away] [Drift: a few dulcimer notes] [Outro: the hum alone]`

**S04 Starwatch** (observatories)
- Style: `instrumental, astronomical ambient, 64 bpm, E lydian, celesta and harp arpeggios, slow strings, a brass gear turning, the four-note bell motif on glass chimes, mapping the sky`
- Exclude: `vocals, drums`

**S05 The Keeper's Floor** (the Keeper's Hall, before the fight)
- Style: `instrumental, industrial chamber orchestral, 80 bpm, D minor, a low D pedal like a great bell's hum, anvils struck slow and even like a sleeping heart, warm low brass and euphonium chords, shimmering high strings for the heat in the floor channels, a march held back, a great working hall waiting for its master`
- Exclude: `vocals, risers`
- Shape: `[Intro: one anvil, the hum] [Theme: low brass] [Build: the march almost starts] [Break: anvil alone] [Theme] [Outro]`

**S06 The Warders' Cells** (the labyrinth's prison layer)
- Style: `instrumental, dark chamber ambient, 66 bpm, D minor, a low D drone, low male choir humming without words, plucked cello and a soft frame drum, a cracked handbell rung out of tune now and then, iron and patience, lantern light down long corridors, uneasy but alive`
- Exclude: `vocals with words, drum kit`

**S07 The Pouring Floors** (the labyrinth's forge layers)
- Style: `instrumental, industrial orchestral, 96 bpm, D minor, anvils and hammers in interlocking rhythm, driving low brass riffs, tremolo strings glowing like molten metal, male choir humming, tubular bells on the downbeats, the low D pedal always under it, the pride and danger of a great pour, vivid and hot`
- Exclude: `vocals with words, dubstep`
- Shape: `[Intro: hammers find the rhythm] [Theme: low brass riff] [Pour: choir and tubular bells] [Break: hammers alone] [Theme] [Outro: one bell, the hum]`

**S08 Where the Note Was Kept** (the labyrinth's deep layer)
- Style: `instrumental, eerie orchestral ambient, 60 bpm, D minor, glass harmonica and tuned crystal bowls slowly drifting out of tune, the low D hum wavering as if something pulls at it, a bell played backwards that swells and stops dead, twice, hushed strings, a full orchestra held to a whisper, cold blue light, beautiful and wrong`
- Exclude: `vocals, drums`
- Shape: `[Intro: crystal bowls] [Drift] [Draw: a reversed bell, cut short] [Drift] [Draw] [Outro: the hum, steadied]`

**S09 The Descent** (the Descent's room and the drop)
- Style: `instrumental, cinematic orchestral, 84 bpm, D minor, a long falling figure in low strings and brass, timpani rolls, the four-note falling bell motif (D, A, G, D) on low brass, heat rising, the low D pedal sinks a step to C at the end, into the furnace below`
- Exclude: `vocals, EDM, risers`
- Shape: `[Intro: the hum] [Fall: strings and brass descend] [Toll: low brass, four notes] [End: the pedal sinks to C, hard stop]`

### D: Dimensions and the Reaches

**D01 Forges Kept Hot** (the Nether)
- Style: `instrumental, dark industrial orchestral, 84 bpm, C phrygian, anvils and forge hammers in rhythm, low brass, male choir humming, low rumbling timpani, forges kept hot for masters who never came back, oppressive heat`
- Exclude: `vocals with words, EDM drops`

**D02 Undergarden**
- Style: `instrumental, strange underground ambient, 70 bpm, G# minor, kalimba and wet bubbling synth, glowing fungus, alien plants, slow wobble, curious and unsettling`
- Exclude: `vocals, EDM`

**D03 Twilight** (the Twilight Forest)
- Style: `instrumental, enchanted forest, 72 bpm, E dorian, harp, celesta, wooden flute, low strings, permanent dusk, fireflies, fairy-tale danger, old trees`
- Exclude: `vocals, EDM`

**D04 The Aether**
- Style: `instrumental, airy orchestral, 80 bpm, A major, harp glissandi, high strings, flute, wind chimes, floating islands above clouds, light and bright, sense of falling upward`
- Exclude: `vocals, drums kit, EDM`

**D05 The Otherside**
- Style: `instrumental, near-silent dark ambient, 42 bpm, very sparse, deep sculk pulses, faint whispers without words, a deaf city, wrong reverb, dread`
- Exclude: `vocals with words, melody, EDM`

**D06 The Lock** (the End)
- Style: `instrumental, void ambient, 56 bpm, E minor, granular pads, reversed textures, wordless female voice, deep drone, bell swells played backwards growing louder, a sealed sky straining`
- Exclude: `drums, EDM`

**D07 Mare and Highlands** (orbit and the Moon)
- Style: `instrumental, space ambient, 70 bpm, D major, analogue space synths, slow arpeggio, soft brass chord, slow breath-like synth swells, vacuum silence between phrases, Earth hanging in the sky, lonely and huge`
- Exclude: `vocals, EDM drops`

**D08 The Gearward** (motion)
- Style: `instrumental, clockwork orchestral, 108 bpm, B minor, ticking escapements, pizzicato strings, one deep tubular bell note held and returning out of time, gears turning in vast halls, a world that fell too fast`
- Exclude: `vocals, EDM`

**D09 The Kiln** (heat)
- Style: `instrumental, molten orchestral, 76 bpm, C minor, glass harmonica over roaring low brass, singing hot glass, choir humming, a sea of melted glass, one glass bell note held and returning`
- Exclude: `vocals with words, EDM`

**D10 The Stormwire** (current)
- Style: `instrumental, electric orchestral, 116 bpm, F# minor, crackling synth arpeggios, plucked strings, a buzzing synth hum, timpani like thunder, one electric organ note held and returning, restless current`
- Exclude: `vocals, EDM drops`

**D11 The Prism** (light)
- Style: `instrumental, crystalline ambient, 72 bpm, E major, glass bells, celesta, shimmering choir without words, light split into colours, one high glass bell note held and returning, beautiful and cold`
- Exclude: `drums, EDM`

**D12 The Dark Realm**
- Style: `instrumental, void dark ambient, 40 bpm, no key, total near-silence, bell swells played backwards and cut off, a vast low hum, no melody at all, a starless void`
- Exclude: `vocals, drums, melody, EDM`

### B: Bosses

**B01 The Tolling Ring**
- Style: `instrumental, epic orchestral boss battle, 138 bpm, D minor, tower bells hammer a four-note falling motif, horns and euphonium, driving strings, timpani on the toll, sudden total silences between bars, then the bells crash back, a giant bronze bell chandelier attacking`
- Exclude: `vocals, EDM, dubstep`
- Shape: `[Intro: one toll] [Phase 1] [Silence] [Phase 2: faster tolls] [Silence] [Phase 3: twelve strokes] [End: hard stop]`

**B02 The Ooze Regent**
- Style: `instrumental, quirky boss battle, 120 bpm, F minor, wobbling tuba and bass clarinet, squelching percussion, brass hits, a muffled heartbeat that gets louder, a giant gel mound, playful but dangerous`
- Exclude: `vocals, EDM, dubstep`

**B03 The Splinter Matriarch**
- Style: `instrumental, tense boss battle, 144 bpm, C# minor, aggressive pizzicato and snapping harp strings, glass harmonica shrieks, crystal percussion, tremolo strings, a crystal spider stalking her web`
- Exclude: `vocals, EDM, rock`

**B04 The Thrummother**
- Style: `instrumental, buzzing boss battle, 152 bpm, A minor, swarming tremolo strings like bees, waggle-dance rhythm in clear counts of three and four, honeycomb marimba, low horns, a queen bee commanding her swarm`
- Exclude: `vocals, EDM`

**B05 The Mossback Engine**
- Style: `instrumental, mechanical boss battle, 132 bpm, 6/8, E minor, rolling timpani and ratchets, clanking clockwork percussion, analogue synth bass, brass stabs, a brass pill-bug machine curling into a wheel and rolling, gathering speed`
- Exclude: `vocals, EDM drops`

**B06 The Foundry Keeper**
- Style: `instrumental, industrial boss battle, 140 bpm, C minor, anvil percussion, low brass, male choir chanting without words, rising heat in the strings, sudden muted brass blasts like venting steam, a cast-iron furnace walking on legs`
- Exclude: `vocals with words, EDM`

**B07 The Slag Regent**
- Style: `instrumental, heavy boss battle, 136 bpm, Bb minor, bellows breathing as rhythm, roaring low brass, pounding forge drums, choir, the music chokes and gasps as the dampers shut, a walking blast furnace`
- Exclude: `vocals with words, dubstep`

**B08 The Gale Orrery**
- Style: `instrumental, sweeping boss battle, 3/4 waltz at 150 bpm, G minor, howling strings like wind, whirling strings, brass armillary chimes, harp runs, timpani, gusts that push the whole orchestra, then a sheltered quiet moment`
- Exclude: `vocals, EDM`

**B09 The Warden**
- Style: `instrumental, horror boss battle, 90 bpm, D minor, mostly silence, then massive sub hits and percussion, deep sculk pulse, a single bell far off, music that drops to nothing when you hold still and erupts when you make noise`
- Exclude: `vocals, EDM, melody-heavy`
- Shape: `[Intro: silence] [Stalk: pulse only] [Hunt: full hits] [Silence] [Hunt] [End: one heartbeat]`

**B10 The Wither**
- Style: `instrumental, dark boss battle, 148 bpm, E phrygian, pipe organ, three-voice choir, pulse synth arpeggio, a countdown clock motif, black skulls and a caged star, a tithe that must be paid`
- Exclude: `vocals with words, EDM drops`

**B11 The Ender Dragon**
- Style: `instrumental, epic orchestral boss battle, 128 bpm, E minor, a heaving sea-shanty rhythm in low strings and male choir humming, war horns, wordless female voice soaring, granular void textures, hauling a dragon out of the sky with winches, the sky cracking open`
- Exclude: `vocals with words, EDM`

**B12 The Gleam Consort**
- Style: `instrumental, eerie boss battle, 126 bpm, B minor, music sounds swallowed and muffled then bursts clear, glass harmonica, slow heavy bass, a violet gel cube under a veil, rescue a friend`
- Exclude: `vocals, EDM`

**B13 The Sapper Leviathan**
- Style: `instrumental, mechanical boss battle, 142 bpm, F# minor, a dragging chain rhythm, grinding bronze rings, low brass swells that stretch and snap, space synth bass, a giant armoured worm lunging`
- Exclude: `vocals, EDM`

**B14 The Crane Foreman**
- Style: `instrumental, war boss battle, 130 bpm, D minor, clanking tool-arm percussion, hydraulic hisses, brass stabs in turn, heavy timpani, space synth pads, a crane with five tool-arms working`
- Exclude: `vocals, EDM`

**B15 The Iron Harrier**
- Style: `instrumental, dark boss battle, 128 bpm, A phrygian, wing-beat pulses, a rising wind drone, brass dives, taut strings, war drums, an iron ornithopter circling then stooping`
- Exclude: `vocals with words, EDM`

**B16 The Escapement**
- Style: `instrumental, epic clockwork boss battle, 120 bpm, B minor, ticking clock rhythm, pizzicato and brass, full orchestra and choir, the music freezes in a held chord when time stops then lurches forward, a walking longcase clock`
- Exclude: `vocals with words, EDM drops`

**B17 The Crucible Wyrm**
- Style: `instrumental, epic boss battle, 136 bpm, C minor, a long galloping ride, glass bells, roaring brass, choir, the music rises and dives like a serpent through molten glass`
- Exclude: `vocals with words, EDM`

**B18 The Arc Tyrant**
- Style: `instrumental, electric orchestral boss battle, 150 bpm, F# minor, crackling synth arpeggios charging up, strings building, choir, a lightning stroke hit on every phrase end, a crowned coil-chested tyrant`
- Exclude: `vocals with words, dubstep`

**B19 The Prism Choir**
- Style: `epic choral boss battle, 138 bpm, E major to E minor, wordless choir of many voices, glass bells play a four-note motif turned upside down and rising, crystal percussion, harp, orchestra, light beams and mirrors`
- Exclude: `EDM, rock, words`

**B20 The Hollow Star**
- Style: `instrumental, final boss, epic orchestral with choir and synths, 140 bpm, D minor, the four-note falling bell motif fights against bell swells played backwards, four sections for motion, heat, current and light, the void tries to swallow the music, ends on the motif in D major`
- Exclude: `vocals with words, EDM drops, dubstep`
- Shape: `[Intro: the Draw] [Phase 1: clockwork] [Phase 2: molten glass] [Phase 3: electric] [Phase 4: choir and light] [Final: the Toll in major] [End]`

**B21 The Echoes**
- Style: `instrumental, ethereal boss battle, 132 bpm, D minor, fragments of the four-note falling motif out of order and delayed, wordless choir, glass and bells, echoes three seconds behind, beautiful and sad`
- Exclude: `vocals with words, EDM`

**B22 The Archon** (*sung*, wordless or Latin-like syllables are fine)
- Style: `epic final boss, 132 bpm, D minor, the title melody as a grand march, full orchestra and choir, tower bells, pulse synths, a scholar who wants to ring every star down, majestic and terrifying, ends on a single bell`
- Exclude: `EDM, rock, pop`
- Lyrics: `[Intro: bell] [March: choir "ah"] [Build] [Choir: "oh"] [Climax: full] [Outro: single bell]`

**B23 Vohr Ym Terat**
- Style: `instrumental, gothic boss battle, 90 bpm, B minor, a danse macabre waltz led by a music box and harpsichord, pizzicato strings, theatre organ, low brass swells, a lone wordless soprano, the music holds its breath before every strike, stretched and uncanny, a masked white dancer of death with a scythe`
- Exclude: `vocals with words, EDM, rock`
- Shape: `[Intro: music box, four bars] [Act 1: waltz] [Lights out: silence, one clap] [Act 2: full waltz, faster] [Outro: the music box winds down and stops]`

**B24 Kaplan** (#2200; keeps his reveal's clock: 80 bpm, the scene's 17 beats are the intro)
- Style: `instrumental, epic boss battle, 80 bpm, C minor, a slow giant's march, low brass and timpani, a forge's bellows breathing in the rhythm, iron chains rattled as percussion, groaning timber, a deep male choir humming, heavy and inevitable, the Lieutenant of Einhar rising in his burning keep`
- Exclude: `vocals with words, EDM, rock`
- Shape: `[Intro: bellows and chains, ten beats, a hit on beat 10] [Rise: two beats, timber groaning] [March: full] [Break: the chains alone] [March: higher, choir] [Outro: one forge breath]`
- The cut: the intro's first ten beats under the reveal's close shots, its hit on beat 10 (the card's stamp), the march from beat 12 (he rises); the theme starts with the reveal's first frame.

### A: Ambient beds

Every bed takes the **Bed** tail, Exclude `vocals, drums, melody, percussion` plus the common Exclude, and the bed
Shape. Extend a take until it passes four minutes; the cutter closes the loop.

**A01 First Light** (Wake, day)
- Style: `instrumental, G major, slow evolving pad of bowed dulcimer harmonics and soft whistle breath tones, warm, open, early morning`

**A02 Cold Camp** (Wake, night)
- Style: `instrumental, D minor, low cello drone with faint handbell harmonics far off, sparse, cold, starry`

**A03 Fields Over** (Settling, day)
- Style: `instrumental, Bb major, soft horn chord swells, the hum of a distant tower bell left ringing, warm, homely`

**A04 Lamplit** (Settling, night)
- Style: `instrumental, F major, warm reed-organ pad and a euphonium pedal tone, quiet houses, safe`

**A05 Wide Country** (Frontier, day)
- Style: `instrumental, E minor, warm analogue synth pad and bowed vibraphone, big open air`

**A06 Wire and Stars** (Frontier, night)
- Style: `instrumental, B minor, glassy synth pad over a very low electrical hum, cool and wide`

**A07 Frost Light** (Hardlands, day)
- Style: `instrumental, C minor, low string drone and cold glass harmonics, bright, hard, still`

**A08 Long Winter** (Hardlands, night)
- Style: `instrumental, C minor, sub drone and slow distant low brass swells, endurance`

**A09 Smog Horizon** (Outlands, day)
- Style: `instrumental, B minor, slightly detuned organ pad, slow hazy swells, heavy air`

**A10 Heavy Sky** (Outlands, night)
- Style: `instrumental, F# minor, granular pad, now and then a bell swell played backwards that stops dead, unease`

**A11 Hearth** (a home)
- Style: `instrumental, D major, warm felt piano chord tones left to ring and a soft low pad, tape warmth, comfort, shelter`

**A12 Grey Day** (rain)
- Style: `instrumental, A minor, soft muted piano chord tones and cello harmonics, grey, gentle, patient`

**A13 Under** (caves)
- Style: `instrumental, A minor, deep sub drone with slow metallic resonances like struck copper ringing out, dark, close`

**A14 Ember Bed** (Nether)
- Style: `instrumental, C phrygian, low male choir hum held as a pad, heat-shimmer synth, oppressive`

**A15 Void Bed** (End)
- Style: `instrumental, E minor, granular void pad, breath-like synth swells, vast and empty`

**A16 Stillness** (orbit and the Moon)
- Style: `instrumental, D major, slow analogue space pad, very still, Earth far away`

## Wiring

No music mod is in the pack. Exile Core's music director plays all of it ([score-and-scenes.md](score-and-scenes.md)
"The music director"); the issues are linked from `HANDOFF.md`. Its first slice is in (#1256): server code pushes a
track onto a player's layer and pops it (`ExileMusic.push`/`pop`), and the client plays the top layer's track, looped,
with the layers' hand-overs and the breath after (`music/client/MusicDirector`). A track with no sound file yet plays
nothing and leaves vanilla's music alone. Gaps, beds, sections from cue sheets and ducking are still to come.

- **Files.** Each track as cut by `tools/music/cut.py` (rules 9 to 11 above), under the owning mod's
  `assets/<mod>/sounds/music/`, with `"stream": true` in `sounds.json`, and its cue sheet in
  `assets/<mod>/exile_music/`.
- **Ground (O, U, D).** Built (2026-12-11, uncompiled): Exile Core's `music/GroundMusic` reads each player's place
  every two seconds and pushes the Ground layer's track when it changes, by rules in
  `data/<ns>/exile/ground_music/*.json` (highest priority wins: dimension, Dissonance, Starwake, Deep Dark, caves below
  and above Y 0, the biome's own disc track, then the ring's general track, the ring from `ExileServices.ring`). Our
  biomes' tracks are their disc songs (`data/exile_core/jukebox_song/biome/`), so one file names a biome's track for
  both. A new place's track is a new rule. Beds (A) follow the ring and the time of day once the director plays a bed
  under the music (#1256).
- **Towns, events, structures (T, S, A11).** Wired (#3354, 2026-12-11): Exile Legends' `calendar/WorldScore` reads each
  player's place and the running events once a second and pushes through a `MusicSource` per layer, popping when it
  ends. Place: A11 inside a home the room scanner counts (`Houses.inHome`), S04 inside a Starwatch observatory
  (structure bounds), T02 in a town at its festival (`HarvestHome.festive`), else T01 in a town by day. Event: T04
  near a raid or an invasion, T05 for the Long Toll, T07 for the Wreckers. Exile Wilderness's
  `world/places/PlaceDiscovery` pushes S01 at a Tuning Tower, S02 at a workshop ruin and T03 at a hollowed watch, by
  the landmark the player stands in. T06 plays over the whole overworld on a Sour Moon night (`WorldScore.event` asks
  Frontier's `SourMoon.over`, #1172), under a raid's or an invasion's own track. Starfall nights push O19 on the Event layer.
- **Scene cues (F, the vistas' O sections).** With the score installed, the client's `scene/client/AmbientScenes` adds
  each scene's cue to its timeline when the sound exists: F04 at every fall (a Reach's own cut in its Reach), F05 on
  S5, F07 on S2, F09 on S6, F10 on S1, and `music.o<04 + act>.vista` on the act vistas; F08 is stung by `WorldScore`
  when the Cannon fires (S4). Arrival vistas take the dimension's ground track, which is already playing (#3254).
- **The Foundry suite.** Exile Frontier knows the Foundry's levels (`FoundryData`: the Wake Hall, the stair and Archive,
  the Keeper's Hall, each labyrinth layer by its theme, the Descent's room) and pushes a Place layer by the level you
  stand on: F02, S03, S05, S06, S07 (both forge layers), S08, S09. The Keeper's fight pushes B06 over it. Once the
  Keeper has fallen its hall holds silence (`ExileMusic.SILENCE`, a Place track that plays nothing and keeps vanilla's
  music off) instead of S05, so the hall's cooling is heard alone (#2832).
- **Bosses (B).** The FrontierBoss primitive's `music` field; its synced PHASE picks the section. The vanilla reworks
  (Warden, Wither, Dragon) push it through their mixins.
- **Stings and scene cues (F).** The pod respawn, `Resonance.bossFell`, and each scene's timeline.
- **Discs (#1181).** Each *Disc* track becomes a biome music disc: a wax disc held up ten seconds in its biome records it (Core `music/BiomeDiscs`). Its song is `data/exile_core/jukebox_song/biome/<ns>/<biome>.json`, naming `exile_core:music.<id>` inline, so a new Disc row needs only that file; the disc plays once `tools/music/cut.py` has cut the track. Set `length_in_seconds` to the cut length then (180 stands in).
