# Extinguishing generator

`gen_snuffed.py` finds every burning block in the pack (torches, candles, lanterns, braziers, sconces, jack o'lanterns)
and writes Exile Compat's flame-out data: see `mods/exile-compat/README.md`, "Extinguishing".

```bash
python3 tools/extinguish/gen_snuffed.py --sheet /tmp/snuffed-sheets
```

It reads the jars in `pack-run/client/mods` (install them with `pack/tools/boot-test.sh`, or point it at another
folder as the first argument) and Minecraft's client jar, and writes into `mods/exile-compat/src/main/resources` and the
`snuffed sources` block of `mods/exile-compat/src/main/templates/META-INF/neoforge.mods.toml`.

- `assets.py`: reads blockstates, models (through their parents) and textures across jars. Nothing extinguishing-specific.
- `char.py`: finds flame pixels by colour and chars them (a torch tip, a lantern's fire) or, for paper and lamp shades,
  darkens the whole surface. Only textures used by nothing but burning blocks are touched.
- `overrides.json`: what the rules get wrong. `not_burning` name patterns (glowstone, crystal, electric, shroomlight...),
  whole blocks to include or exclude, swaps, and per-texture modes (regex keys): `skip`, `char`, `glow`, `clear`.

**Review.** `--sheet DIR` writes before/after contact sheets of every changed texture (`snuffed-NN.png`, 36 to a sheet,
six across, read in rows) with `snuffed-index.txt` naming each. Fix a bad one with a `textures` override and rerun.
