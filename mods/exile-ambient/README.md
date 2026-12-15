# exile/ambient

Optional music and Foley for Exilecraft on NeoForge 1.21.1. Put one copy of
`exile_ambient.jar` in the stopped client's `mods/` folder. Remove it with
the client closed to restore the base recordings. No server install, launcher
manifest change or resource pack toggle is required. Keep AmbientSounds installed.

This is a resource-only `lowcodefml` mod. It stays outside the mandatory Gradle
module list and pack export. Do not publish the private takes or generated jar.
From this directory, with Python 3.10+ and the local mastering workspace:

```sh
python3 package.py /path/to/audio-workspace
python3 verify.py
python3 verify.py --client /path/to/test-instance
```

The inputs are the listening edition and the additional encounters rendered by
`tools/music/encounters.py` in that workspace. The installer only needs the file
in `dist/`. The package includes the Ogg files and runtime cue sheets. It excludes
the raw captures, source links, listening reels and lossless masters.

## Playback

The client uses the existing `exile_core:music.*` events. F02, S03 and B06 keep
their shipped performances. Their other cuts are under `music.f02.edition`,
`music.s03.edition` and `music.b06.edition`. Frontier's pod, falling star, Ring
and Dissonance aliases keep the existing event names and subtitles.

Earlier builds can play only cues they already request. The updated Core handles
title, gaps, beds and scene cues. Updated Frontier, Wilderness and Legends provide
boss phases, pod returns, landmarks, towns, festivals, raids and the Cannon.
F10 scores the Archive's ledger scene (S1) and each act vista takes its
`music.o<04 + act>.vista` cut when one exists. T06 awaits the Sour Moon event
(#1172). The five anchor performances are listening drafts (#1245).

## Checks on the next game build

- Listen on the title screen, then wake. The Wake keeps its shipped F02. A pod
  return gets F03 once. Bed respawns stay quiet.
- Walk across a surface biome boundary. The current piece finishes, then a
  quieter bed plays. The first night holds silence. Check rain and the Nether.
- Check a town by day, its festival, a raid and a return to the town.
- At the Ring, listen for the opening, a phase change, a hard stop and F04 two
  seconds later. At Kaplan, check the reveal stamp at 7.5 s and all four phases.
- In the Archon reveal, check the choir at 5 s and room for dialogue at 9 s.
  The shortened replay skips the full cue. Skip the scene and check for overlap.
- Test without the jar. Missing tracks must yield to available ones, the Foundry
  keeps its shipped recordings and vanilla is free to play between them.
