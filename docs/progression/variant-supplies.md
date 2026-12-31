# Regional Supplies

When a local plant, animal, monster or rock takes the place of an everyday supply, a player in that region
should still be able to do the work. Follow the harvested item all the way to the finished product and the
Ledger step. Include the first hand tool and any powered version.

## Choosing the Route

- Preserve the common drop alongside local loot when the variant represents the same source. Copy the
  distribution, Looting behaviour and requirements from a sibling. Check the complete original table on pin changes.
- For interchangeable materials, extend the existing tag. If only some uses transfer, name the
  [ingredient role](design-calls-ingredient-roles.md) and the specific recipes that accept it.
- For an exact item or a progression check, make the real item in a small batch. A single wildflower can
  still make dye. Mixing species of one colour is fine. Check different quantities and layouts against every
  station that sees them, including the Mechanical Crafter.
- Keep specialist crops, breeding and collection items, named species, alloy ingredients, component costs
  and progression gates distinct. Check whether a plant drops itself before giving it extra drops on every break.

## What Works

| Supply | Regional Route | Constraint to Check |
| --- | --- | --- |
| Mystical Petals | 81 wildflowers in 13 dye colours. Two of a colour give two petals on the stump. Three yellow flowers give three. | A pair of sunflowers makes seeds. A short Mystical Flower gives two petals and a tall one gives four. |
| Blue and Cyan | Two blue blooms give two blue petals. Two pitcher plants or a blue bloom with green dye give two cyan. | Nine blue sources include cornflowers and bluebells. With the apothecary built and filled, three blue blooms, green dye and a seed suffice for Hydroangeas. |
| Shimmering Mushrooms | Dye red, brown or white mushrooms, chanterelles, oysters, puffballs or ink caps for any of 16 petal colours. The same edible caps work in meals. | Keep Death Caps and truffles out of ordinary batches. A mushroom fills the matching apothecary slot. The flower still needs its reagent. |
| Fibre and Straw | The established hand and blade rolls cover 42 grasses and ferns. The 23 additional field grasses have the knife straw roll. Lay three of eleven self-dropping cuttings in a corner for one fibre. | Two cattails make sticks, three reeds in a row can make paper, and four in a square make thatch. Keep the cuttings out of bonus rolls. Slime plants supply fibre alone. |
| Paper and Timber | Use rushes with cane, reed or cattail for paper and baskets. Pine logs count for charcoal. Skyroot boards fit common workshop parts. | Keep Skyroot sticks, shelves and beehives distinct. Follow the sawn planks as well as the log. |
| Stone and Aggregate | All ten Overworld country rocks and their mined forms serve early stonework. Seven sands and two gravels serve all 16 concrete colours. | The quern, vise, lever and millstone take rough stone. Andesite alloy still needs its own inputs. Black sand remains separate from the glass batch. |
| Flour and Grain | Wheat, barley, oats, rye, millet, sorghum, amaranth and quinoa work with flint, a mortar, a quern or a millstone. The same cereals work in bread and baking. | Maintain a single guaranteed first milling result per grain. Preserve wheat seeds on wheat alone. Corn, rice and sticky rice keep their oil routes. Count planting, harvesting, carrying and silo storage. |
| Eggs and Milk | Four poultry eggs work in shared meals. Six full milk pails work in dairy recipes. | Emu eggs already boil. Keep their recipe separate from frying. Expanded Delight goat milk fills its own bottles. Check bottle quantities and pail returns. |
| Meat and Fish | Eight game meats and 98 ordinary catches join common food groups. | Keep the five legendary catches that overlap Tide’s cookable list out of the added table fish, along with pufferfish. Preserve named fish dishes. |
| Hide and Hooves | Regional cattle, sheep and large game supply rawhide strips as adults. Six cattle types share the fed milking and hoof routes. | Keep the baby exclusion, food cost and the animal’s own drops. |
| Powder and Pearls | Bamboo, ocean, savannah and snowy creepers roll for gunpowder. Crimson and warped forest endermen roll for ordinary pearls alongside fungus. | Check every active variant in the replacement families. A special pearl counts only with a working one-for-one route to a normal pearl. |

## Reviewing a New Provider

1. Compare repeated recipe inputs and local drops. Include plants in the flora taxonomy, animal and monster
   loot, wood and stone families, and the actual geological palette. Look for high-use inputs and bottlenecks
   such as mandatory steps, fuel, tools and repeated construction. Recipe counts alone miss a single
   recipe used for every machine.
2. Check the item that reaches the inventory. Include mining without Silk Touch, growth stages, merged
   items and one-way conversions. Compare the same station, batch size, by-products and unlock. Use the
   existing clay, wool, feather, leather, binder, cordage, writing and metal groups where they already work.
3. Add a focused case to `check_variant_supplies.py`. Its provider checks discover new single-flower dye
   recipes, forest caps, country rocks, family members, cereal and fish suppliers, and regional monsters.
   For an entirely new provider family, register the corresponding evidence and add a failing example to
   `test_variant_supplies.py`. Being tagged as a flower, seed or egg alone is insufficient.
4. For a new flower colour, add its ordinary sources in
   `datapacks/exile-progression/data/exile_core/tags/item/petal_sources/` and run
   `python3 tools/progression/petals.py`. The colour roster is [dyes.json](dyes.json).
   For compounds or nested assembly steps, inspect the actual slot. A top-level role may never see it.

## Verification

Add `--supply-survey supplies.csv` to `check_variant_supplies.py` or `check_manufacturing.py`
to rank possible drops by the number of distinct enabled recipes that use each one. Sort by Source Species to compare
relatives. A blank drop means the table lists no visible item. A zero means that no enabled item
recipe was found. Check conversions, special stations, harvest events and global loot modifiers
separately. The survey covers entity tables, plants in the taxonomy and likely gathering blocks
identified by name. It includes conditional drops such as Silk Touch.

Use a complete provider index and the [manufacturing replay](manufacturing.md) on a machine with the
NeoForge development classpath. The progression and manufacturing checks exercise the source recipes
and the final station layouts respectively.

```sh
python3 -B tools/progression/petals.py --check
python3 -B -m unittest discover -s tools/progression -p test_variant_supplies.py
python3 -B tools/progression/check_variant_supplies.py --index "$CONTENT_INDEX"
python3 -B tools/progression/check_roles.py --index "$CONTENT_INDEX" --check
python3 -B tools/progression/test_kitchen_lines.py --index "$CONTENT_INDEX"
python3 -B tools/progression/check_manufacturing.py
python3 -B tools/advancements/gen.py --check
```

The pinned source survey covered 3,355 loot tables and 2,833 distinct visible drops. Of these,
2,305 appeared in enabled recipes. Some other drops have uses such as planting or feeding.
The fitted recipe comparison with the original pack found 336 items gaining 5,137 uses across
414 existing recipes and 16 new ones. No existing input disappeared. These counts exclude
hidden and merged items, fluid-only matches and 13 recipes with unresolved conditions.
Frequency of use, actual spawn density, random yields and discovery need a loaded world.

At the next [combined survival check](https://github.com/cybersicilian/exilecraft/issues/3838), make
Hydroangeas with bluebells, green dye and a seed, then repeat with dyed caps. Check a self-dropping
grass and a blade harvest, a regional stone quern, a full crop-to-flour Ledger step, a wooden milk
pail return, and local creeper and enderman loot. Include the old recipes in the same world.
