# System: alchemy (cauldron brewing)

What it is: brews are steered across a map in a cauldron, Potion Craft's way. An ingredient's path moves the brew, the
paddle stirs it along, salts turn it, and the bellows heat it until it settles on an effect's node. The depth axis
carries the reagents. Bottled, a brew becomes a draught, a flask or a coating: 200 effects on seven base maps
(water, oil, brine, milk, gravewater, resonant and tincture), each with one verb. Around the pot are the alchemy
bench, which finishes and seals brews and steps up a tier ladder to the formed great cauldron, and the apothecary room,
with its shelves, courier and fan. You can also steep an item in water or a finished brew (steeping). The alchemist's
scheme shows the map while you brew, the Ledger keeps brew pages and remembers every brew, and recipe cards and
bookmarks let you repeat one.

Docs: [alchemy-scheme.md](../alchemy-scheme.md), [crafting-stations.md](../crafting-stations.md) (apothecary),
[multiblocks.md](../multiblocks.md) (great cauldron), DESIGN-CALLS sections on alchemy.

Code: Exile Core `alchemy/` (72 classes) and `alchemy/client/`. Rules: `libs/exile-rules` `alchemy/` (`AlchemyCauldron`,
`AlchemyBrew`). Data: `data/exile_core/exile/alchemy_{maps,effects,ingredients,finishes}`, `exile_core/steeping/`, and
side files in Exile Wilderness. Tools: `mods/exile-core/tools/gen_alchemy.py` and its `alchemy_*.py` waves,
`alchemy_map/build.py`, `tools/pack-audit/alchemy_{lang,walks}.py`, and `tools/gui/alchemy_scheme/` for the art.

Status 2026-12-11: about 76%. The roster, maps, verbs, scheme, Ledger pages, steeping and the great cauldron are all
written and landed. Nothing since the 12-09 batches has been compiled or seen in game. The last 20% is Ian's build
and play check; the rest waits on Antigravity, art, or one call by Ian.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every roster effect has a verb with a reader in code (no `custom: true` effect without a consumer) | All but gilt oil (#86 left it open). Ian's call, #2928 |
| 2 | Every ingredient is its own item or a real species (no vanilla stand-ins), with a sprite | Items landed (#3030, 0197750b). Final sprites wait on art after Dec 15 (plan-100 Art row) |
| 3 | Maps and roads are consistent: `alchemy_map/build.py --check` and `alchemy_lang.py` pass; `alchemy_walks.py` passes on each new ingredient file | Pass 2026-12-11. The map check had 46 ungrouped ingredients; they were grouped in 0c471a7c. Run over every table, `alchemy_walks.py` lists 1419 one-use shortcuts from the first roster (the audit is written for new files) and four far-element reagents crossing a curdle, noted on #3225 |
| 4 | The apothecary ladder is whole: bench tiers, the great cauldron formed tier 4, and steeping | Code landed (9fb55bdf, e8a48fdd). GameTests written: `GreatCauldronGameTest`, and `SteepingGameTest` (added 2026-12-11). Formed model: art, #3210 |
| 5 | Wired into progression: the Alchemy tab reaches the great cauldron (Act 6) | Done in 0c471a7c: a `great_cauldron` node (Alchemy 65, formed); gen and walk pass. Its stage function (`tools/stages` build) is for the parent session to regenerate |
| 6 | Perks: the Alchemy perk verbs | Antigravity, #1819 |
| 7 | Far-element reagents on each Reach's own dusts (Act 10) | Antigravity, #3225 (waits on the Reaches making their dusts) |
| 8 | Afflictions' hunter prefabs that brews feed | Antigravity, #3310 |
| 9 | Compiled and tested: the alchemy GameTests pass (the heated-basin brew under `-PwithMagic` included), and a full brew-to-bench session is played, with the scheme UI and the Ledger brew pages | Ian's build: #2489, #3091 (alchemy lines #1029, #1127, #1184, #1219, #1220, #1310, #1486, #1496, #686). The heated-basin failure is Antigravity's, #2922 |

## Checks (run these after changing alchemy data)

```
python3 mods/exile-core/tools/alchemy_map/build.py --check
python3 tools/pack-audit/alchemy_lang.py
python3 tools/pack-audit/alchemy_walks.py FILE...   # the new ingredient files
python3 tools/advancements/gen.py && python3 tools/advancements/walk.py --quiet
```

## Waiting on

- **Ian's call:** #2928, gilt oil's verb. Either gilt-coated kills drop extra coin, which DESIGN-CALLS (#86) says goes
  against the spirit of "coins can't be made", or the oil is recast with another verb. If recast, the lane's
  suggestion is that a gilt-coated kill drops one more of the creature's own loot: more from kills, but no coin minted.
- **Ian's build:** #2489 and #3091 (compile; run `GreatCauldronGameTest`, `SteepingGameTest` and the alchemy GameTests;
  play a brew from pot to bench).
- **Antigravity:** #1819, #2922, #3225, #3310.
- **Art (after Dec 15):** the nine new ingredient sprites, and the great cauldron's formed model (#3210).
