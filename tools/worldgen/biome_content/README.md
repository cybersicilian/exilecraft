# Biome content audit tools

Scores every biome in the game on structural, decorative and functional use (docs/biome-audit.md, 2026-12-12).

1. `scan.py` runs where a booted pack's server folder is (default `pack-run/server`; pass another as the first
   argument). It reads every mod jar and data pack for biomes, biome tags, structures, structure sets and NeoForge
   biome modifiers, and writes `scan.json` (about 1 MB; not committed).
2. `analyse.py scan.json` overlays this checkout's own biome files and tags, scores each biome and writes
   `docs/biome-audit-all.md`.

"Own" means what sets a biome apart from the rest of its dimension: a feature, ore or mob found in at most eight of
its biomes (a quarter in a small dimension), a structure that starts in at most twelve. Structures held back by
`structures.json` rings or stage gates still count; ones whose set lists nothing do not.
