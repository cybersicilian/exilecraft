# Pack Materials and Progression

Start with the job a component does. A spring returns a mechanism, a plate holds pressure and a membrane catches air. Check the Ledger for materials with that job, then trace an obtainable source in the intended act. Use a shared tag when several materials work equally well. Require a particular part when its source or properties explain the new ability.

## Connections in Play

| System | How the Pack Connects |
| --- | --- |
| [Production Routes](../machine-routes.md) | Milling Stock turns 12 wheat and two Farm & Charm Yeast into 12 Create Dough. Dry Stores takes three of that dough and two Rock Salt for 12 Crusty Bread. Dairy Provisions uses Sweet Dough and Butter for Croissants. Each batch yields four per dough, matching the Farm & Charm stove. Later work uses supplies such as Botania runes for elemental mantles and AE2 Fluix Dust for processors. |
| [Fittings](../warfare.md) and [Explosives](../explosives.md) | Aqua Round takes Water Essence above gunpowder between bronze plates on a copper foil base. Trigger work uses springs and wire. Casings can take parchment, and specialty charges use ceramics, wax and heat-resistant brick. |
| [Wings, Packs and Hooks](../accessories-catalogue.md) | Seal Waxwing Pinions with pressed Beeswax or Amberwax from the Thrummother. Petrel Wings take either source of Pixie Dust on a Dreamwood frame. Aurora Wings need one End-ship membrane and Stardust. A Kettle Pack takes the first coal, charcoal or Bio-Pellet in inventory. |
| [Crafting Stations](../crafting-stations.md) | Wind Silk Line on a spool at the 4×4 workbench. Fit Petrel Wings, a Reel Winch with Steel Cable, Stride-Air Soles or a Mourner’s Mask on a 5×5 engineering bench. Spread the tips of Aurora Wings across the 6×6 grand assembly table. All six layouts have matching Create recipes. |
| [Worn Gear](../accessories-catalogue.md) | Pitcher’s Mitt takes either Pine Resin or Tree Resin. Fallclimber’s Fins accept a Fin from Ice Maze fish and eels or Water Essence from the mana pool. A Mender’s Cap uses Botania’s Infestation Spores. Cobalt plates line Blast Boots. Set salt at the Ara Vitae to supply a Bloodletter’s Cuff. |
| [Fishing](ledger/fishing.csv) and [Class Accessories](ledger/accessories.csv) | Tie the Cloud Fly with Cloudcloth and Magebloom Fiber. Mount a pair of Tide Fishing Hooks on a Golden Line with steel wire for the Tandem Rig. The reusable Lure takes Ambrosium from the Aether. An iron spring goes into a Fletcher’s Satchel and an electrum buckle holds the Knife Bandolier. |
| [Workshop and Storage](../crafting-stations.md) | Fit a Spinning Wheel with a steel axle and an empty Create Crafts & Additions Spool. The Bound Chest uses a Steel Lock surrounded by iron plates and planks. Both the lock and its nuggets have material directions. |
| [Fortifications](../fortifications.md) | All 13 plans accept pack components alongside existing blocks. Five posts have a prepared supply. A Frost Sac, Congealed Blood or Source Gem supplies eight operations at the corresponding defense. A Charged Certus Quartz Crystal supplies 12 and Prismium Dust supplies 16. Single-use stock still works. The controller remembers unused operations across a reload. |
| [Characters](../characters.md) and Fieldwork | A Stockman carries alfalfa, a Guild Clerk carries parchment and Gentry carry garnet beads. Existing characters keep their loadouts. Writing checks share the paper and parchment role. Actions that spend a sheet require a blank one so a price slip cannot pay for another note. |

The supply chain matters beyond the crafting grid. Candlenut grafts use the declared Dynamic Trees jungle seed in their drop tables. The reserved rubber seed stays out of those drops. Versioned source resources count in the replay, including Tide fishing equipment.

## Which Materials Fit

A modded plank beside a compulsory vanilla stick still limits the build. The [ingredient roles](design-calls-ingredient-roles.md) accept Sticks, Skyroot Sticks, Treated Sticks and Suspicious Sticks for wooden rods. Dry Leather works for bellows, gloves and book covers. Parchment works in the Seed Library, Storehouse Controller and Starwatch charts. The same roles apply to the hand and powered jobs, even when the batch sizes differ.

These three role changes reach 867 enabled recipes plus 105 with unresolved conditions. That includes the frame jig, 16 envelope deployers and 331 enabled pairs of hand and powered woodwork recipes. Another 44 such pairs are conditional. Three more recipes take wooden rods directly. The Spinning Wheel and both peg saws bring the count to 870 enabled recipes. This includes other mods’ outputs and overlaps the grid table.

One wooden rod yields two pegs with a hand saw or four on a mechanical saw. In a fence, the rod slots stay separate from the boards. The saw still cuts a single-species fence from its matching wood. Mixed profiles retain their full bill on the mechanical crafter. The checks preserve the original materials for stick and paper storage, leather drying, papermaking and capacitor insulation.

## Audit Boundary

The baseline is the pre-change Nightly .10 checkout at `8ffea6d13`. The revised source includes the equipment changes through `76e74ba978`. Compare the same enabled IDs across both runs. The counts describe recipes. Player saves require a separate check.

| Same 1,405 Enabled Exile Grids | Before | After |
| --- | ---: | ---: |
| Every slot accepts only vanilla items | 78 | 35 |
| A vanilla bill works and a pack alternative exists | 107 | 84 |
| At least one slot needs pack stock | 1,218 | 1,285 |
| At least one slot lacks a resolved provider | 2 | 1 |

Of the 43 formerly vanilla-only grids that changed, 36 now require a pack part and 7 gained compatible alternatives. Another 30 flexible recipes now require a pack part, and the Candlenut Graft gained a usable jungle seed. Six new powered layouts sit outside this comparison. Adding those four travel and two trinket recipes brings the total to 1,411 recipes, of which 1,291 require pack stock.

A grid counts once, by recipe ID, after the pack applies removals, material roles and other rewrites. The result must be an active `exile_*` item. The supported serializers are shaped and shapeless crafting, Exile shaped and tool-shapeless crafting, and Create mechanical crafting. Tags contribute their live members. A stack predicate such as a water bottle contributes the base item's provider. Unknown conditions, secondary results and other stations are outside this table. The first material act is the latest of each slot's earliest dated options. Station access, skills, quantities, stack data, loot availability and machine setup still matter.

| Other Populations | Before | After |
| --- | ---: | ---: |
| Production routes with two vanilla inputs, out of 213 | 29 | 0 |
| Non-vanilla namespaces supplying production inputs | 13 | 26 |
| Gun fittings requiring pack stock, out of 25 | 3 | 25 |
| Travel recipes with an earlier complete material bill, out of 17 | 9 | 0 |
| Trinkets with a complete set of materials before their listed act, out of 16 | 13 | 0 |
| Class accessories with early materials, out of four | 2 | 0 |
| Cloud Fly, Tandem Rig and Lure with early materials | 3 | 0 |
| Vanilla-only origin keepsakes, out of 15 | 10 | 4 |
| Vanilla-only class kits, out of 42 nonempty kits | 7 | 3 |
| Fuelled defenses accepting prepared supplies, out of five | 0 | 5 |

Seventy-five production routes changed their inputs. Twenty-four still combine raw vanilla material with a pack input. All new starting supplies are available in Act 0. Existing class-specific tools can still be a head start.

### Deliberate Exceptions

- Twenty-two vanilla-only IDs are the eleven wood-specific copper barrels and eleven powered chest variants. They preserve wood species and early copper costs. Handcrafted chests use a rope hinge.
- The other 13 cover Dough Ball, Landfill, the unfired bowl and flower pot, Olla, Raw Hide from rabbit hide, Rock Salt, Salt Pan, Blast Furnace Hearth, Ritual Cairn, powered Gold Chain and two stone memorials. Check the first source before changing a starter station. An advanced part made only at that station would strand players.
- The remaining unresolved grid, `exile_core:cauldron_from_vanilla`, converts recovered vanilla cauldrons. The merged item is unavailable as fresh stock. The normal Forge recipe takes seven iron plates and an iron rod.

## Verification

The pack replay verified 426 mod file digests and indexed Minecraft, NeoForge and local resources. It retained 43,582 recipes after removals. Repeating the check with 12,267 captured dynamic recipes exercised 81,842 wood slots. The two runs produced byte-identical tables of enabled Exile grids and found no material, joinery, recovery or station conflicts. The generated capture is a separate compatibility test. It adds no rows to the matched comparison.

## Repeating the Audit

Use the [manufacturing replay prerequisites](manufacturing.md#reproducing-the-checks). From the repository root, run the following commands. The CSV lists individual recipes, supplied and required acts, slot counts and ingredient names. Filter **Requirement** to review specific recipes before changing a role.

```sh
python3 -B tools/accessories/gadgets.py --check
python3 -B tools/accessories/trinkets.py --check
python3 -B tools/explosives/gen.py --check
python3 -B tools/progression/workshop_stock.py --check
python3 -B tools/progression/progression_map.py --check
(cd tools/progression && python3 -B -m unittest test_pack_materials test_manufacturing test_workshop_stock)
~/.local/bin/agent-check -- ~/.local/bin/exo-python -B tools/progression/check_manufacturing.py \
  --mods pack-run/client/mods --pack-materials /tmp/exile-grid-materials.csv
```

The manufacturing check guards equipment costs, paired travel and trinket recipes, production inputs, starter grants and prepared fuels. It reports the whole grid population without imposing a quota on everyday materials. Edit the owning generator before its outputs. Check the Ledger, catalogue and directions against the effective recipe.

## In-Game Checks

Use the [Nightly .10 release owner’s combined build](https://github.com/cybersicilian/exilecraft/issues/3838) with a fresh character and a migrated .9 character.

| Check | Expected Result |
| --- | --- |
| Spend blank parchment while carrying an annotated slip. | The blank sheet pays for the action. The old slip keeps its price and material. |
| Use Milling Stock, then run Dry Stores once. | Three of the twelve dough and two Rock Salt produce twelve Crusty Bread. Nine dough remain. |
| Try one pair of fins with each supply route. | A Fin or Water Essence works in the same slot. |
| Test travel gear and trinkets in the preceding and intended acts on both stations. | Skill and station rules still apply. Paired layouts consume the same stock and produce a single item. |
| Fuel a defense, spend one use, unload and reload. | The controller charges once and remembers the remaining uses. Invalid and dismantled controllers cannot transfer the balance. |
