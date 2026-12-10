# The alchemist's scheme

The chart a player holds up beside a filled cauldron: where the brew stands, the effects found and hidden, and what the
next move would do. It plays like Potion Craft's map, and every surface on it is drawn art.

Ian, 2026-12-03: the plain chart built from code-drawn fills "doesn't look to the same level of quality I would expect
in my UI"; shown the drawn mock-up ([scheme-fine.png](media/gui/alchemy-scheme/scheme-fine.png),
[detail](media/gui/alchemy-scheme/scheme-fine-detail.png)), he said "Yes, build it".

## What it shows

| Piece | Look | Code |
| --- | --- | --- |
| Sheet | parchment cut to the chart's size (9-slice, tiled, never stretched), a double ink rim, ticks every 15°, a compass rose top left | `SchemeSheet` |
| Fog | one bank of chart clouds in mist over a pale wash, one edge, cleared around the brew | `SchemeSheet.fog` |
| Hidden effects | small brass pins | `SchemeOverlay.pins` |
| Found effects | 16 px medallions: brass draught, glass flask, iron coating, light face, coloured symbol, gold pips for tiers | `textures/alchemy/effect/` |
| Curdles | red blots at the nearest drawn size, faint until a line would cross them | `SchemeOverlay.curdles` |
| The brew | a flask (draught) or vial (coating) with a paper halo | `marker_*.png` |
| Name tag | parchment tag naming what the bellows would brew, an ember for each pump | `SchemeOverlay.tab` |
| Depth | glass tube with a brass band at the target's depth and an ember bead for the brew | `SchemeDepth` |
| Tool strip | under the sheet, a slot per thing the pot takes as its own item (fire, an ingredient, a salt, paddle, ladle, bellows, the vessel this brew needs, paper); greyed when it would do nothing, brass frame on what you hold, pulsing ember frame on the next step, one plain line saying what the held thing does or what to pick up | `SchemeTools` |

The Ledger's brew pages draw the same map in the same art (#2108, `recipes/page/AlchemyPages`): a 64 px sheet from
`SchemeSheet` (no compass at that size), clear out past the brew's route and its effect, curdle blots, a pin for each
other effect, the effect's medallion, and the route in ink ending in the cross. The old chart paper, washes, blot and nib
textures are gone.

**Size and place** (Ian, 2026-12-06: "a bit small and needs to be made more usable"): the scheme stands at the right,
centred on the screen's height, about two thirds of it tall. It is zoomed by a whole number of screen pixels per chart
pixel, so the fitted art stays crisp, and the radius (80-140 chart pixels) fills the room left at that zoom.

## Potion Craft's conveniences

From Alchemy 10 (`AlchemySkill.previewsPath`):

- **The queued path**, ending in a cross where the brew would stop.
- **Ghosts of what's in your hand**: an ingredient at its grind, a salt's swing, the ladle's pull, one paddle stroke
  (`SchemeHand`; salts and legs reach the client through `HandTable`).
- **Curdle warnings**: a path or ghost line turns red where it would cross a curdle.

Always:

- **The field ring** of the effect being steered for.
- **Room for the icons near the bottle** (#2109): the whole map stays in view; nearest the bottle (the effect being
  steered for first), each known effect gets its icon unless a nearer one would hide it, and the crowded-out ones
  show as ink dots.
- **Bookmarks**: on a fresh pot, the recipes you've bookmarked for its base hang as tags above the sheet, the rest
  wait in the Ledger.

## Redrawing the art

All art is ChatGPT image generation fitted to the pack's ramps by [docs/sprite-style.md](sprite-style.md); code draws
only small marks (lines, rings, beads). The drafts are committed, since generation isn't repeatable.

1. `tools/gui/alchemy_scheme/glyphs.py` names every symbol (10 sheets of 20, later sheets override earlier ones) and
   maps each effect to one; tiers share a symbol. Run it to write the `effects_NN_prompt.txt` prompts and check every
   roster effect has a symbol.
2. `tools/gui/alchemy_scheme/draft.sh` drafts each `*_prompt.txt` that has no PNG yet through `codex exec`
   (`CODEX_MODEL`, default `gpt-6.1-sol`). It needs network access outside the sandbox.
3. `python3 tools/gui/alchemy_scheme/fit.py` fits the parts, paper and symbols and writes everything the game draws to
   `mods/exile-core/src/main/resources/assets/exile_core/textures/alchemy/`, with a preview at
   [effects-fit.png](media/gui/alchemy-scheme/effects-fit.png).
4. `python3 tools/gui/scheme_fine_mock.py` renders the scheme from those textures, to judge it without a client.

To redraw one symbol, add a sheet to `glyphs.SHEETS` with the new drawing under the old name, draft it, and run `fit.py`.
Symbols redrawn so far: the ward circle (a hexagram read as a religious sign), the rope knots (read as a bone) and the
fear face (too close to a famous painting).

## Open

- Not yet seen in a client; fog density and icon scale want a look by eye.
