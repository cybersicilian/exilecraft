# tools/lens: filming the game

Exile Lens (`mods/exile-lens`, dev only) can film what it tours. A tour step `@record <name> [fps]` pipes the rendered
frames into ffmpeg until `@record stop`. `@mark <name>` notes a moment, `@track <entity type>` turns the view onto it,
`@cam x y z [x2 y2 z2 seconds]` films from a standing camera (`@cam orbit <distance> <lift> <bearing> [degrees a second]`
circles what `@track` follows, `@cam shoulder <distance> <lift> <side>` stands behind the player), and `@useitem` uses what the player holds. The steps are
listed in `LensClient`'s javadoc. Each recording writes three files to `<game>/recordings/`: `<name>.mp4`,
`<name>.frames.tsv` (each frame's game time) and `<name>.marks.tsv`.

## The boss trailer

```bash
python3 tools/game-slot/build.py :exile-commons:jar :exile-core:jar :exile-frontier:jar :exile-wilderness:jar :exile-lens:jar
tools/lens/boss-trailer.sh        # shoot (through the game slot) and cut
tools/lens/boss-trailer.sh cut    # cut again from the last shoot
```

- `make_boss_trailer.py` writes the shoot, `mods/exile-lens/tours/boss-trailer.json`: each built boss summoned in its own arena, pushed through its phases, filmed at a third of game speed (`tick rate 6.6667`).
- `boss-trailer.sh` gathers the bosses pack's mods, plus Iris and Sodium from a pack install (`TRAILER_INSTALL`), and runs the shoot in `pack-run/trailer`.
- `cut.py boss-trailer.json` edits the takes into `pack-run/films/boss-trailer.mp4`: frames back at their game times, three times faster, with title cards, phase labels and each boss's music.
  Beside it, `boss-trailer-review.mp4` (720p, about 60 MB) and `boss-trailer-phone.mp4` (540p, under 30 MB).

## Private Game Effects

The optional effects clock runs only on a development client started with
`-Dexile.lens.effects=/absolute/path/to/new-session`. Without the flag the usual tour,
frame list and encoder continue unchanged. Keep Lens out of release and server jars.

For each private client, create a new directory containing `instance.txt` with the real game
directory and `alsoft.conf` with a Wave backend writing a fresh absolute path ending in
`playback.wav` there. Select stereo, 48000 Hz, signed 16-bit PCM. Set `XDG_CONFIG_HOME`
to this directory and `ALSOFT_DRIVERS=wave` for this client process only. Point
`ALSOFT_CONF` to the same file. A mod can replace this last variable during startup.
Mute Music and Records in private options before launch. Keep Master and Blocks audible.
Do not record the desktop, microphone or a soundtrack. No audio driver or system volume
changes are needed. A session has exactly one claimant and can contain several takes.

Join the approved test world, confirm the log shows `Exile Lens: Wave mixer advancing`,
then use `/lens record test_01`, `/lens mark Hold` and `/lens record stop` or the normal
`@record` and `@mark` steps. Use a fresh take name for every attempt. The manual commands
require no camera tour. A failed take remains in place.

Preserve the raw movie, log, frame times, marks and corresponding `.clock.tsv` in
`recordings/`. Each clock row carries monotonic nanoseconds, observed WAV bytes or a
sentinel, event kind and detail. BEGIN carries the take name, nominal fps and PCM offset.
FRAME numbers match the one-column frame list starting at zero. MIX is an independent
tick anchor. MARK corresponds to the named mark. FX is a game sound callback with the
sound ID, category, volume and pitch. Use its timestamp even when it was drained later.
END closes the observed interval. Only DONE with matching written and captured counts
confirms successful encoding. Reject FAIL, REJECT, stalled devices, missing anchors,
clock drift, unwanted audio and silence. Match effects to the original PCM and confirmed
machine responses by ear and in the picture before sharing a clip.

## Gotchas

- Exile Lens's world data places structures with Exile Wilderness's `globe_spread`, so a mod set without Exile Wilderness won't load the world.
- Exile Core turns shaders on and off but selects no pack. The pack is selected only by the `iris.properties` that Default Options gives a player's install, so the shoot copies it in.
- NeoForge's early window sets the window size, from `config/fml.toml` (`earlyWindowWidth`/`Height`). 960 × 540 gives 1920 × 1080 frames on a Retina screen.
- The recorder takes a frame only when the encoder has room, and stamps each frame's game time. A loaded machine costs smoothness, never timing. Under a load near 300 the takes come out choppy, so shoot when the machine is quiet.
