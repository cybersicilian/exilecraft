# Music: the track list and Suno prompts

Draft, 2026-11-30. This is every piece of music the pack needs, where each one plays, and a prompt to make it in Suno.
Nothing in the pack plays custom music yet; how it gets wired in is at the end ("Wiring").

The design follows the story (`docs/inspiration/2026-11-29-story-acts-0-10.md`): the order **rang the stars down with
bells**, and the Hollow Star **drew back**. So the score has one sound for each:

- **The Toll** (the order, Resonance, the player): a slow four-note falling bell figure, D5, A4, G4, D4. It is the
  title theme's first notes and comes back in every act, played on that act's instrument.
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
- For the Toll to carry across the score, make **F01 Title** first, then use Suno's cover on it to seed the tracks that
  quote the motif (marked **Toll** in the tables). That keeps the melody where a text prompt alone will drift.
- Default Shape for an ambient track: `[Intro] [Theme] [Breakdown] [Theme] [Outro]`. For a boss:
  `[Intro: tell] [Phase 1] [Build] [Phase 2] [Break] [Phase 3] [End: hard stop]`.

## The track list

75 tracks in seven groups. **Pri** is when it is needed: **1** for the first sessions (Acts 0 to 2), **2** for Acts 3 to
6, **3** for Acts 7 to 10. Length is the target for one take. *Disc* means it is also a biome music disc (#1181): the
recorder takes it in its biome.

### F: Frame

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| F01 | Eleven Pods | Title screen | 1 | 3:00 | Toll, first statement |
| F02 | The Wake Hall | First wake; inside the Wake Hall | 1 | 2:30 | Toll |
| F03 | Iteration | Sting on respawn at the pod | 1 | 0:15 | Toll, one bar |
| F04 | A Rung Falls | Sting when a boss falls, under the Pod Log entry | 1 | 0:25 | Toll, major |
| F05 | The Sky Fills With Stars | Ending, when the Hollow Star falls; credits | 3 | 3:30 | *Sung*. Toll |
| F06 | Afterlight | The emptied Realm before the Echoes | 3 | 3:00 | Toll, Draw |

### O: Overworld, by ring and biome

One general track per ring for vanilla and Terralith biomes in it, and one for each of our thirteen biomes.

| ID | Title | Plays | Pri | Length | Notes |
|---|---|---|---|---|---|
| O01 | Landfall | The Wake ring (Act 0), general | 1 | 3:00 | Toll |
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
| U01 | Copper Sings | Caves above Y 0 | 1 | 2:30 | Toll |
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
| S03 | The Sunken Foundry | The Sunken Foundry and the Archive | 2 | 3:00 | |
| S04 | Starwatch | Starwatch observatories (End and Moon) | 3 | 3:00 | Toll |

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
| D08 | The Gearward | The motion Reach | 3 | 3:00 | Toll |
| D09 | The Kiln | The heat Reach | 3 | 3:00 | Toll |
| D10 | The Stormwire | The current Reach | 3 | 3:00 | Toll |
| D11 | The Prism | The light Reach | 3 | 3:00 | Toll |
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
| B13 | The Siege Loom | 9 | 3 | 3:00 | A punched-card rhythm |
| B14 | The Cannon Walker | 9 | 3 | 3:00 | Volleys and the gap between them |
| B15 | The Drill Abbot | 9 | 3 | 3:00 | Plainchant over a drill |
| B16 | The Escapement | Reach | 3 | 3:30 | Ticking; time stops |
| B17 | The Crucible Wyrm | Reach | 3 | 3:30 | A long ride, rising and diving |
| B18 | The Arc Tyrant | Reach | 3 | 3:30 | Charge building to a stroke |
| B19 | The Prism Choir | Reach | 3 | 3:30 | The Ring's toll, turned over, in glass and voices |
| B20 | The Hollow Star | Finale | 3 | 5:00 | Toll against Draw; four phases |
| B21 | The Echoes | Afterlight | 3 | 3:30 | The Toll remembered, out of order |
| B22 | The Archon | Afterlight | 3 | 4:00 | The title theme as a march, sung |

## The prompts

### F: Frame

**F01 Eleven Pods** (title)
- Style: `instrumental, cinematic folk ambient, 70 bpm, D minor, felt piano and hammered dulcimer, a slow four-note falling bell motif (D, A, G, D) on a distant tower bell, warm cello drone, sparse and patient, wonder and loss, long reverb, starlit night, strings swell once then fall back to a lone bell`
- Exclude: `vocals, drums, EDM, trap, rock`
- Shape: `[Intro: one distant bell, four notes] [Theme: dulcimer takes the motif] [Swell: strings] [Bridge: a bell swell played backwards, cut short] [Outro: lone bell]`

**F02 The Wake Hall**
- Style: `instrumental, ambient, 60 bpm, D minor, cold glass pads, soft hum of old machinery, felt piano playing a four-note falling bell motif slowly, low whistle answers, sense of waking alone in a sealed hall, hopeful at the end`
- Exclude: `vocals, drums, EDM`

**F03 Iteration** (sting)
- Style: `instrumental, short sting, 15 seconds, a cryopod hiss, then a single handbell plays a four-note falling motif, felt piano chord, D minor resolving to D major, quiet`
- Exclude: `vocals, drums, long intro`
- Shape: `[Intro] [End]`

**F04 A Rung Falls** (sting)
- Style: `instrumental, triumphant short sting, 25 seconds, tower bells peal a four-note falling motif in D major, horns answer, timpani roll, warm and earned, ends on a held chord`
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

### O: Overworld

**O01 Landfall** (the Wake ring)
- Style: `instrumental, pastoral folk ambient, 72 bpm, G major, solo hammered dulcimer, nylon guitar, low whistle, light frame drum, birdsong room, a four-note falling motif on a small handbell now and then, open sky, the first morning, making do`
- Exclude: `vocals, electric guitar, synth, EDM`

**O02 Rushlight** (Sedgemere)
- Style: `instrumental, gentle folk ambient, 66 bpm, F major, nylon guitar and soft low whistle, water lapping, slow river, reeds in wind, frogs at dusk, calm and green`
- Exclude: `vocals, drums, synth`

**O03 White Downs** (Chalk Downs)
- Style: `instrumental, pastoral, 80 bpm, D mixolydian, hammered dulcimer, fiddle drone, sheep bells far off, wide rolling hills, short grass and white chalk, bright and dry, a knapper's tapping as percussion`
- Exclude: `vocals, synth, EDM`

**O04 Withies** (Hazel Coppice)
- Style: `instrumental, woodland folk, 74 bpm, A minor, plucked harp and recorder, soft woodblock like cutting hazel rods, dappled light, bluebells, quiet craft, a little playful`
- Exclude: `vocals, synth, drums`

**O05 Settling** (the Settling ring)
- Style: `instrumental, folk orchestral, 76 bpm, Bb major, dulcimer and nylon guitar joined by soft horns and euphonium, a church tower bell plays a four-note falling motif across the fields, people nearby, cool weather, homely`
- Exclude: `vocals, synth, EDM, rock`

**O06 Peat Smoke** (Blackmoss Fen)
- Style: `instrumental, dark folk ambient, 60 bpm, E minor, bowed psaltery and low whistle, drone of bog water, slow smoke, distant crows, black pools and white bog cotton, melancholy but safe`
- Exclude: `vocals, drums, synth`

**O07 Heather Honey** (Heathmoor)
- Style: `instrumental, upland folk, 84 bpm, G mixolydian, fiddle and euphonium, humming bees, wind over moor, purple heather, granite tors, a hiker's steady pace, warm`
- Exclude: `vocals, synth, EDM`

**O08 Fogwood** (Fogwood)
- Style: `instrumental, misty ambient folk, 58 bpm, D dorian, felt piano and nylon guitar heavily reverbed, soft foghorn far away, dripping moss, ferns, close grey air, mysterious and gentle`
- Exclude: `vocals, drums, EDM`

**O09 The Frontier** (the Frontier ring)
- Style: `instrumental, frontier folk with subtle electronics, 84 bpm, E minor, nylon guitar and dulcimer over a warm analogue synth pad, light clockwork ticking percussion, horns hold long notes, a four-note bell motif on a vibraphone, big country, new machines`
- Exclude: `vocals, EDM drops, rock`

**O10 Strata** (Banded Scarps)
- Style: `instrumental, desert canyon ambient, 70 bpm, D phrygian, slide guitar and dulcimer, tapped stone percussion, layered drones stacked like rock bands, dry heat, ancient time`
- Exclude: `vocals, EDM`

**O11 Saltcrust** (Saltcrust Flats)
- Style: `instrumental, minimal ambient, 62 bpm, A lydian, glass harmonica and soft synth pad, shimmer over white glare, crunching footsteps as rhythm, empty and bright, heat haze`
- Exclude: `vocals, drums, EDM`

**O12 Sinkwater** (Sinkwater Karst)
- Style: `instrumental, jungle ambient, 78 bpm, F lydian, marimba and kalimba, water drips into deep pools, light hand percussion, turquoise water, birdcalls, curious and lush`
- Exclude: `vocals, EDM, trap`

**O13 Stormglass** (Stormglass Erg)
- Style: `instrumental, desert storm ambient, 88 bpm, C# minor, oud-like plucked strings over an analogue synth drone, rumbling thunder, sudden electric crackles, wind over dunes, tense and grand`
- Exclude: `vocals, EDM drops`

**O14 The Hardlands** (the Hardlands ring)
- Style: `instrumental, cold orchestral folk, 70 bpm, C minor, low strings and horn, fiddle melody, anvil ring far off, frost and wind, hard winters, endurance, a four-note bell motif on low brass`
- Exclude: `vocals, EDM, synth leads`

**O15 Steam Over Snow** (Smokewater Hollows)
- Style: `instrumental, winter ambient, 60 bpm, E major, celesta and felt piano, warm pad like steam rising, bubbling springs, snow falling, a warm place in deep cold, comforting`
- Exclude: `vocals, drums`

**O16 Tusk Steppe** (Tusk Steppe)
- Style: `instrumental, steppe folk, 92 bpm, D dorian, bowed horsehair fiddle, frame drums like distant hooves, low throat drone without words, big sky, herds of mammoths, endless pale grass`
- Exclude: `vocals with words, EDM`

**O17 The Outlands** (the Outlands ring)
- Style: `instrumental, sci-fi western ambient, 76 bpm, B minor, slide guitar and pulse synth arpeggio, pipe organ swells, occasional bell swells played backwards, smog on the horizon, the sky getting heavier, lonely`
- Exclude: `vocals, EDM drops`

**O18 Stonewood** (Stonewood Barrens)
- Style: `instrumental, sparse desert ambient, 64 bpm, F# minor, kalimba and glass chimes, low synth drone, dry wind through petrified trees, opal glints, a forest turned to stone, still and eerie`
- Exclude: `vocals, drums`

**O19 Starfall Night**
- Style: `instrumental, nocturne, 64 bpm, D minor to D major, celesta and felt piano, tiny chimes like falling shards, soft strings, a four-note falling bell motif high and slow, wonder at the night sky`
- Exclude: `vocals, drums, EDM`

### U: Underground

**U01 Copper Sings** (caves)
- Style: `instrumental, cave ambient, 58 bpm, A minor, struck copper pipes and metal bowls, water drips, deep reverb, a four-note falling motif on a ringing copper pipe, curiosity in the dark`
- Exclude: `vocals, EDM`

**U02 The Dissonance**
- Style: `instrumental, eerie ambient, 54 bpm, atonal, detuned crystal bowls and glass harmonica slightly out of tune, bell swells played backwards that cut off, low sour drone, chiming spires, beautiful things going wrong`
- Exclude: `vocals, drums, EDM`

**U03 The Deep**
- Style: `instrumental, deep underground ambient, 50 bpm, C minor, sub bass pressure, slow breaths, a canary chirp far away, slow metallic groans, darkness and weight, a heartbeat at the end`
- Exclude: `vocals, EDM`

**U04 Hushwood** (and the Deep Dark)
- Style: `instrumental, near-silent ambient, 40 bpm, very sparse, long silences, one soft sub drone, a single bell far away every thirty seconds, faint clicks, the sense that something is listening`
- Exclude: `vocals, drums, melody, EDM`

**U05 Starwake**
- Style: `instrumental, luminous ambient, 70 bpm, E major, shimmering glass pads, celesta, wordless female voice, a four-note falling bell motif bright and clear, starlit grass and pale glass, healing`
- Exclude: `drums, EDM`

### T: Towns, events and nights

**T01 The Commons** (town by day)
- Style: `instrumental, cozy village folk, 96 bpm, G major, accordion and fiddle, nylon guitar, hand claps, a town bell, market chatter feel, friends and neighbours, warm and busy`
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
- Style: `instrumental, pirate folk action, 128 bpm, E minor, fiddle and accordion, heavy stomps, ratchets and chains, lanterns on a stormy coast, raiders after the cargo`
- Exclude: `vocals, EDM`

### S: Structures

**S01 Tuning Tower**
- Style: `instrumental, ruin ambient, 60 bpm, D minor, tuning forks struck and ringing, bronze bells half muffled by earth, the four-note falling motif tried and not finished, old and sacred`
- Exclude: `vocals, drums`

**S02 Stopped Mid-Sentence** (seized workshops)
- Style: `instrumental, eerie mechanical ambient, 66 bpm, F minor, clockwork ticking that slows and stops, analogue synth pad, music box that winds down, abandoned workshop, tools left on the bench`
- Exclude: `vocals, EDM`

**S03 The Sunken Foundry**
- Style: `instrumental, industrial orchestral, 78 bpm, C minor, low male choir humming, anvils, distant furnace roar, low brass, cold iron halls flooded with heat below, secrets in an archive`
- Exclude: `vocals with words, EDM`

**S04 Starwatch** (observatories)
- Style: `instrumental, astronomical ambient, 64 bpm, E lydian, celesta and harp arpeggios, slow strings, a brass gear turning, the four-note bell motif on glass chimes, mapping the sky`
- Exclude: `vocals, drums`

### D: Dimensions and the Reaches

**D01 Forges Kept Hot** (the Nether)
- Style: `instrumental, dark industrial orchestral, 84 bpm, C phrygian, anvils and forge hammers in rhythm, low brass, male choir humming, lava rumble, forges kept hot for masters who never came back, oppressive heat`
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
- Style: `instrumental, space ambient, 70 bpm, D major, analogue space synths, slow arpeggio, soft brass chord, breathing in a suit, vacuum silence between phrases, Earth hanging in the sky, lonely and huge`
- Exclude: `vocals, EDM drops`

**D08 The Gearward** (motion)
- Style: `instrumental, clockwork orchestral, 108 bpm, B minor, ticking escapements, pizzicato strings, tubular bells play a four-note falling motif out of time, gears turning in vast halls, a world that fell too fast`
- Exclude: `vocals, EDM`

**D09 The Kiln** (heat)
- Style: `instrumental, molten orchestral, 76 bpm, C minor, glass harmonica over roaring low brass, singing hot glass, choir humming, a sea of melted glass, a four-note falling bell motif on glass bells`
- Exclude: `vocals with words, EDM`

**D10 The Stormwire** (current)
- Style: `instrumental, electric orchestral, 116 bpm, F# minor, crackling synth arpeggios, plucked strings, hum of power lines, thunder, a four-note falling bell motif on an electric organ, restless current`
- Exclude: `vocals, EDM drops`

**D11 The Prism** (light)
- Style: `instrumental, crystalline ambient, 72 bpm, E major, glass bells, celesta, shimmering choir without words, light split into colours, a four-note falling motif inverted and rising, beautiful and cold`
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
- Style: `instrumental, industrial boss battle, 140 bpm, C minor, anvil percussion, low brass, male choir chanting without words, rising heat in the strings, sudden hiss of steam, a cast-iron furnace walking on legs`
- Exclude: `vocals with words, EDM`

**B07 The Slag Regent**
- Style: `instrumental, heavy boss battle, 136 bpm, Bb minor, bellows breathing as rhythm, roaring low brass, pounding forge drums, choir, the music chokes and gasps as the dampers shut, a walking blast furnace`
- Exclude: `vocals with words, dubstep`

**B08 The Gale Orrery**
- Style: `instrumental, sweeping boss battle, 3/4 waltz at 150 bpm, G minor, howling wind, whirling strings, brass armillary chimes, harp runs, timpani, gusts that push the whole orchestra, then a sheltered quiet moment`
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

**B13 The Siege Loom**
- Style: `instrumental, mechanical boss battle, 142 bpm, F# minor, a punched-card rhythm in clicks and gaps, weaving string ostinato, brass marching, space synth bass, a war engine reading its pattern`
- Exclude: `vocals, EDM`

**B14 The Cannon Walker**
- Style: `instrumental, war boss battle, 130 bpm, D minor, volleys of brass and snare fire, then tense gaps, marching snare, heavy timpani, space synth pads, a tall heron-legged gun deck firing`
- Exclude: `vocals, EDM`

**B15 The Drill Abbot**
- Style: `instrumental, dark boss battle, 128 bpm, A phrygian, monks' plainchant hum, a grinding drill drone, pipe organ, war drums, a hooded machine monk tunnelling under you`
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

## Wiring

Nothing plays custom music yet, and no music mod is in the pack. The plan, tracked in the issue linked from
`HANDOFF.md`:

- **Files.** Each track as stereo OGG Vorbis, under the owning mod's `assets/<mod>/sounds/music/`, with
  `"stream": true` in `sounds.json`. Normalise to the loudness of vanilla's music (measure one vanilla track and match
  it) so ours doesn't jump out.
- **Biomes (O, U).** Our biomes are data from `tools/gen_wake.py` and its siblings; 1.21.1's biome `effects.music`
  takes one sound event with a delay range. Vanilla and Terralith biomes get their ring's general track through a
  small client hook in Exile Wilderness that reads the ring layout.
- **Dimensions (D).** By the dimension's biomes the same way; for other mods' dimensions, the same client hook.
- **Towns, events, structures (T, S).** Exile Core's AREA trigger (#1169) and the event code pick the situational
  music; the client hook plays it.
- **Bosses (B).** A `music` field on the FrontierBoss primitive (`docs/bosses/README.md`), played to everyone in the
  arena and replacing the current track; the vanilla reworks (Warden, Wither, Dragon) get it through the same mixins.
- **Stings (F03, F04).** The pod respawn and `Resonance.bossFell`.
- **Discs (#1181).** Each *Disc* track becomes a biome music disc: the recorder takes it in its biome.
