# Regional Supplies

When a local plant, animal, monster or rock takes the place of an everyday supply, a player in that region
should still be able to do the work. Start with the first tool a player can obtain locally. Follow the
harvest through any processing, then check the finished product, the Ledger step and the powered version.
Several local materials can share a job. A separate use for each species is optional.

## Choosing the Route

- Preserve the common drop alongside local loot when the variant represents the same source. Copy the
  distribution, Looting behaviour and requirements from a sibling. Check the complete original table on pin changes.
- For interchangeable materials, extend the existing tag. If only some uses transfer, name the
  [ingredient role](design-calls-ingredient-roles.md) and the specific recipes that accept it.
- A process can supply a staple without making the raw materials interchangeable. Check the cost, guaranteed
  output, byproducts and an accessible first station. A chain that requires its own output cannot get started.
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
| Regional Building Stone | Intact and normally mined stone fit all 35 Storehouse foundation positions, 37 Windmill wall positions and both Sifter feet. Dress one on the side of a Mason Table for one cobblestone. | The table takes local rock. Fire cobblestone into stone, then make the seven stone bricks for the Spring House cistern. Keep its woven panel and clay seal. |
| River Clay | All five Lili’s clay colours count with plain clay for the four-ball goal, hand forming, bank lining, grout, the cistern, flue and tuyere. | Four matching balls pack one block. Fire a block for terracotta, press a brick tray, mill for four plain balls or use with four sand and four gravel for eight grout. Where clay covers gravel or sand, dress local rock into cobblestone, mill it for gravel and crush the gravel for sand. |
| Silt and Black Sand | Sift or mill one silt for one gravel. Wash the silt for a clay ball instead. Sift or wash black sand for clean sand. | Three gravel sift to one flint. Under power mill gravel for flint or crush it for sand. Black sand washing keeps its half chance of iron oxide. Clean sand works in the kiln and Lead Glass. |
| Wool | Brush a fed adult capybara, boar, zebra or gazelle once per day. Capybaras eat reeds, rushes, cattails, sugar cane or melon. Each brushing yields two pieces of the animal’s coat. Felt four mixed tufts, bristles or hairs into brown wool. Bison fur and ordinary Naturalist fur fit too. | The day belongs to the animal. Capybara and gazelle fur also fit fur linings. Beds, the Paraglider and the three-wool goal accept brown wool. Wash for white wool or use four string. |
| Staging and Reeds | Tie six bamboo, rattan, withies or reeds with cordage or canvas. Jungle banks grow reeds and Snowy Plains grow rushes. | Keep the peg on the hand craft. Plant cane, reeds, cattails or rushes for the same three placements. The Rune of Water accepts any of these stalks and keeps its other costs. |
| Binders | Slime, rice balls and congealed blood bind leads, books, super glue and sealant. Retain those choices when a machine copies the job. | Honey and wheat dough make a sweet bun. Keep that pair out of sealant. Elastic slime blocks still need slime. |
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
3. Inspect the source audit before adding an exception. It reads configured deposits, tagged host rock,
   coastal ground cover and biome removals, follows non-Silk-Touch mining drops and expands nested biome tags.
   Ordinary ore and fossil seams have their own purpose. For stone families or newly reviewed deposits,
   update `tools/progression/quarry.py` and rerun it to generate both item and block tags.
4. Add a focused case to `check_variant_supplies.py`. Its provider checks discover new single-flower dye
   recipes, forest caps, country rocks, family members, cereal and fish suppliers, and regional monsters.
   For an entirely new provider family, register the corresponding evidence and add a failing example to
   `test_variant_supplies.py`. Being tagged as a flower, seed or egg alone is insufficient.
5. For a new flower colour, add its ordinary sources in
   `datapacks/exile-progression/data/exile_core/tags/item/petal_sources/` and run
   `python3 tools/progression/petals.py`. The colour roster is [dyes.json](dyes.json).
   For compounds or nested assembly steps, inspect the actual slot. A top-level role may never see it.

## What the Audit Can Prove

The source check follows guaranteed single-input milling, crushing, washing, compacting, stonecutting and
smelting backwards from useful stock. It rejects disabled recipes, chance-only outputs, missing co-inputs
and loops with no path to the staple. Separate checks keep the actual Sifter bills and other known routes
honest. For a new machine or a multi-input process, add a check for the complete bill and its prerequisites.

The fitted check compares ingredient roles on hand and powered jobs. An extra hand fastener is fine. A
powered copy that reintroduces the old narrow ingredient is a gap. The collision check includes both the
standard and optional recipes. Quark’s bent paper stays cane-only because three reeds in a corner make
plant fibre. The ordinary paper recipe and its powered copy accept all paper stalks.

The biome check compares removals with local additions, including placement targets, drops, creature
habitats and blacklists. It cannot establish spawn density, actual survival in a given seed or the outcome
of another mod’s runtime event. Check new providers that use code, custom modifiers or other generation
schemas separately.

## Verification

Add `--supply-survey supplies.csv` to `check_variant_supplies.py` or `check_manufacturing.py`
to rank possible drops by the number of distinct enabled recipes that use each one. Sort by Source Species to compare
relatives. A blank drop means the table lists no visible item. A zero means that no enabled item
recipe was found. Check conversions, special stations, harvest events and global loot modifiers
separately. The survey covers entity tables, plants in the taxonomy and likely gathering blocks
identified by name. It also includes the quarry, clay, pole and paper suppliers. It includes
conditional drops such as Silk Touch. Brushing is a separate husbandry action, so its yields
are checked from the coat data map instead of being listed as animal loot.

Use a complete provider index and the [manufacturing replay](manufacturing.md) on a machine with the
NeoForge development classpath. The progression and manufacturing checks exercise the source recipes
and the final station layouts respectively. Set `GENERATED_CACHE` to an existing capture of the
server’s dynamic data pack. Omit that flag when checking only pinned and source recipes.

```sh
python3 -B tools/progression/petals.py --check
python3 -B tools/progression/quarry.py --check
python3 -B -m unittest discover -s tools/progression -p test_regional_routes.py
python3 -B -m unittest discover -s tools/progression -p test_variant_supplies.py
python3 -B tools/progression/check_variant_supplies.py --index "$CONTENT_INDEX"
python3 -B tools/progression/check_roles.py --index "$CONTENT_INDEX" --check
python3 -B tools/progression/test_kitchen_lines.py --index "$CONTENT_INDEX"
python3 -B tools/progression/check_manufacturing.py --generated "$GENERATED_CACHE"
python3 -B tools/multiblocks/frame_components.py --check
python3 -B tools/multiblocks/frame_stock.py --check
python3 -B tools/multiblocks/check_frame_sources.py
python3 -B tools/advancements/gen.py --check
```

At the next [combined survival check](https://github.com/cybersicilian/exilecraft/issues/3838), make
Hydroangeas with bluebells, green dye and a seed, then repeat with dyed caps. Check a self-dropping
grass and a blade harvest, a regional stone quern, a full crop-to-flour Ledger step, a wooden milk
pail return, and local creeper and enderman loot. Include the old recipes in the same world.

Also try a cold start without plain cobblestone or plain clay. Build the Sifter, recover sand and flint,
fire coloured clay, make a Rain Cistern and form the Spring House. Feed a tamed capybara sugar cane.
Brush it and a fed savanna animal, retry that day, then make a bed with the resulting wool. Test jungle scaffolding
and a partially completed planting tally on snow. Check both hand and machine recipes in the loaded pack.
