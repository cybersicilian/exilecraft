# Exile Core alchemy demo (ac0b075)

Captured 2026-11-28 from the NeoForge dev client (creative superflat, local dev server), window-only.
Transfer branch for the demo media; not meant to be merged.

- `alchemy-demo-walkthrough.mp4`: all steps, about 32 s.
- `01b-cauldron-filled.png`: cauldron on a lit campfire, filled with the water bucket ("Filled with Water").
- `01c-cauldron-map-closeup.png`: the map quad on the liquid, marker at the centre.
- `02c-grind-6.png`: mortar in the main hand, dandelion in the off hand; "Ground 100%".
- `03c-after-blue-orchid.png`: herbs added to the cauldron.
- `04c-stir-6.png`: after six paddle strokes the marker has moved along the path.
- `04d-ladle-2.png`: the ladle pulls the marker back toward the centre (dashed trail).
- `06e-stir-7-on-node.png`: second brew, marker stirred onto Thistledown draught.
- `06f-bellows-3.png`: third bellows pump, "Thistledown draught brews into the liquid".
- `07b-bottled.png`: bottled with a glass bottle.
- `07c-recipe-card.png`: paper on the cauldron, "You write down the recipe".
- `08b-finished-at-bench.png`: draught + gunpowder on the alchemy bench, "Finished: Splash".
- `09a-inventory-tooltip.png`: tooltip "Thistledown draught I / Slow fall / Splash".
- `10c-slow-falling.png`: thrown at the player's feet; Slow Falling applied.

Known issue seen in the demo: the map quad keeps the marker and visible nodes near the centre even when the
brew's data puts the marker at (3.5, 3.0) of a radius-10 map, so nodes can't be found from the picture.

## Scheme chart (6773887)

Captured 2026-11-28 from the dev client against claude/alchemy-map-fixes at 6773887 (creative superflat, local dev
server), window-only, downscaled to 960 px. The brew map is now a parchment chart at the right of the screen while
you look at a filled cauldron.

- `scheme/01a-before-fill.png`: empty cauldron over a lit campfire; no chart.
- `scheme/01b-cauldron-filled.png`: filled with water; chart shows Hush and Fondness nodes near the centre, the bottle marker at the centre and the label "Hush draught".
- `scheme/02-nightlace-ground.png`: blue orchid (nightlace) ground to 100% with the mortar.
- `scheme/03a-nightlace-added.png`, `scheme/03b-sunwort-added.png`: ground nightlace, then an unground dandelion (sunwort) added.
- `scheme/04-stir-1.png` … `04-stir-5.png`: the marker moves east, then turns north. `04-stir-7-path-spent.png`: the path is used up.
- `scheme/05-ladle.png`: one ladle pulls the marker a little back toward the centre.
- `scheme/06a`–`06c`: bellows off a node ("The marker isn't on an effect").
- `scheme/07-extra-sunwort-added.png`: a second unground sunwort, to carry the marker onto Thistledown draught.
- `scheme/08a-bellows-1.png`, `08b-bellows-2-pips.png`, `08c-brewed.png`: heating 1/3 and 2/3 (orange pips under the chart), then "Thistledown draught brews into the liquid".
- `scheme/09-status-brewed.png`, `09b-chart-after-brew.png`: status "effects brewed: 1"; the chart after the brew.

Seen in this run: no seal appears on the chart after the brew, and the Thistledown node is never drawn, even with the
marker on it (only Hush and Fondness, near the centre, are ever shown); the pips sit below the paper rather than on it;
the "N" sits half above the paper's top edge; the effect label overlaps the bottom frame and is not shown once stirring
starts; the chart covers the main-hand item; messages use the vanilla item names ("Blue Orchid goes in").
