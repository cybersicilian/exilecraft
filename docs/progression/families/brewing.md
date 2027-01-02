# Brewing family: Brewin' and Chewin'

Auditor notes, 29 Nov 2026. Ledger: `docs/progression/ledger/brewing.csv` (37 rows; covers 49/49 ids), written by
`tools/progression/generators/brewing/brewing_gen.py <BnC jar>`. Design: `docs/guns-and-brewing.md`, Brewing and
Beverages are fluids.

## What I checked

Brewin' and Chewin' 4.5.0 (jar read directly): 49 items and blocks, 74 recipes (23 fermenting, 24 pouring, 9 cooking
pot, 4 cutting, crafting), 7 block loot tables, 4 slicing loot modifiers, its tags and its keg code (`KegBlockEntity`:
temperature, fermenting, pouring). The keg's loot table copies its contents, so a filled keg is sealed storage.

## Act ladder

| Act | Content | Station and Practice Rating |
| --- | --- | --- |
| 1 | Keg, tankard, ice crate; beer, vodka, rice wine, mead, egg grog, strongroot ale, saccharine rum, pale jane, salty folly, bloody mary; flaxen cheese and its dishes (pizza, quiche, sandwich, pasta, soup, omelet); kimchi, kippers, pickled pickles, cocoa fudge, jams | keg / kitchen, Cooking 5; carpentry bench, Construction 5 |
| 2 | Dread nog (ominous bottle) | keg, Cooking 10 |
| 4 | Heating cask (blaze powder); glittering grenadine (glowstone), red rum, steel-toe stout; scarlet cheese, pierogi, fiery fondue, horror lasagna | keg / kitchen, Cooking 22 |
| 7 | Withering dross (wither rose) | keg, Cooking 46 |

## What the data pack and Core change

- **Pack tags (rule 7):** 19 recipes take `#c:` tags for vanilla wheat, seeds, iron, string, coal block, egg, bread,
  bone, glowstone dust, nether wart and sugar cane (all NeoForge's own tags).
- **Material roles:** the keg's hoops and the tankard's bands are iron (the infrastructure metal), not copper as the
  design first said: copper's role is carrying power.
- **One way each:** BnC jerky merged into Twilight Forest's (`#c:foods/jerky`); its keg recipe removed.
- **Fluid tags fixed:** scarlet cheese (listed flaxen cheese's flowing fluid), glittering grenadine and saccharine rum
  (listed the source twice).
- **Heat:** campfires were already heat sources (`#farmersdelight:tray_heat_sources` holds `#minecraft:campfires`; the
  keg counts a block with `lit` only when lit). Exile Core adds its pit kiln in its own resources
  (`data/farmersdelight/tags/block/heat_sources.json`). Exile Core has no forge block (the forge is Tinkers').
- **Food and Cooking:** every drink, cheese and dish has a row in `exile/foods/brewinandchewin.json`; a finished ferment
  trains Cooking for the player who last loaded the keg (`KegFermentingMixin`).
- **Fluids:** drinks fill and drain through Create and pour from the keg by Exile Core's beverage table
  (`tools/beverages/gen_beverages.py`).

Hidden: kombucha (needs Farmer's Respite), two display-model items.

## Checks

`build.py --check --coverage brewing`: 0 errors, 0 uncovered. `check_holes.py --family brewing` reports only false
positives: NeoForge's `c:` tags and fluid tags are not in the content index, and it reads fluid results as items.

## One kitchen, 1 Dec 2026 (#1384)

Ian's call of 29 Nov (DESIGN-CALLS, food item 4) made Expanded Delight's cask the one cheese and left the keg's cheese
for its own pass. This is that pass.

- **Flaxen cheese merges into the cask's.** The wheel is `expandeddelight:cheese_wheel`, the wedge
  `expandeddelight:cheese_slice`, and the unripe wheel is cut. Its ferment, pour, Create filling, cutting and repacking
  recipes are off. Cheesy pasta and the ham and cheese sandwich take `#c:foods/cheese`; the cask's slice joins
  `#brewinandchewin:foods/cheese_wedge`, so pizza, quiche, the omelet, the onion soup and Cultural Delights' dishes take it.
- **Scarlet cheese stays the keg's**, the Nether ferment, and now starts from a cask wheel in hot milk with crimson
  fungus and nether wart. Only the cask turns milk into cheese.
- **Cheese opens at Act 2**, with the cask, not Act 1: pizza, quiche, the sandwich, cheesy pasta, creamy onion soup and
  the vegetable omelet have Act 2 rows.

Open: the unripe flaxen wheel's entry in `exile/beverages/brewinandchewin.json`. The dead rows in
`exile/foods/brewinandchewin.json` (jerky, kombucha) are dropped (#1590).

Quiche has no twin: `bakery:quiche` is a name left in Bakery's lang file, and the jar registers no such item (#1590).
