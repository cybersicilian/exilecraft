# Quantitative Chemistry

Release hold [#3889](https://github.com/cybersicilian/exilecraft/issues/3889) applies to 0.10.2 and the follow-up .11 checks. Existing symbol and compound profiles do not prove quantitative closure.

- Run `python3 -B tools/chemistry/stock.py` to compare the shipped rows to the Atomizer stock and unit conversions. Use `--write` to regenerate after reviewing conversions. An amount is an exact rational in Atomizer units per item, or per mB for a fluid. A bucket includes its shell. This data does not grant machine eligibility.
- Run `python3 -B tools/chemistry/test_balance.py` for offline regression checks. `archive.py PACK --instance INSTANCE` inventories raw recipe resources and checks SHA-512 for external providers. It always exits nonzero. Duplicates, disabled recipes, unresolved tags and unmodeled remainders prevent signoff from this evidence.
- On a separately authorized combined build run `MakeupGameTest.quantifiedRegistry` on the complete server. It writes `exile-chemistry.json` in the working directory before asserting coverage. Preserve it with the tested archive identity. Run `python3 -B tools/chemistry/check.py exile-chemistry.json --propose proposals.json > failures.jsonl`. Proposals assume zero loss and are only upper or lower bounds on lossy routes. Review against every alternative and component. They are never silently applied. Report each positive surplus independently. Any residual input may be discarded implicitly. Include actual recoverable waste in outputs once. External sources require explicit evidence.
- Hold signoff for any failure, unsupported type or unmeasured quantity. Separately reconcile providers outside RecipeManager and component-specific behaviors against actual execution. Exercise generated and nested stacks and both Chemistry tooltip modes in the client. The snapshot covers default stacks and RecipeManager only. An offline pass does not establish those broader requirements.

The initial inventory is partial. Extend the conversions only with concrete evidence. Keep unknown materials unresolved rather than assigning one unit per symbol. Add recipe handlers with positive and negative tests for count, catalyst, remainder, fluid, byproduct and alternative semantics. Never offset an element surplus with loss of another element.

## Publication Hold

No archive is approved. After a full pass, retain the evidence with SHA-256 of the report, archive and client manifest. Review the exact candidate and all seven requirements before pinning that record in launcher/delivery/pack_version.py and the corresponding content hashes in the standalone server receiver and delivery worker. Any change to archive or manifest needs new evidence. Run the publication tests before separately authorized rollout. A private build, label or pack-supplied report cannot clear the hold.

The launcher replays the reviewed snapshot before accepting a pin. Retain the runtime export including `resolved`, plus `version`, `archive`, `manifest`, `counts` (SHA-256 of the shipped element_counts.json), and verified `generated`, `components`, `tooltips`, `providers` booleans in tools/chemistry/evidence/<SHA-256>.json. Pin the independent itemCount and recipeCount, candidate hashes, evidence digest and checks. Absent verifiers, incomplete coverage, wrong identities, unmeasured items or positive surpluses fail closed. Pinning or deploying does not follow automatically from creating evidence.

## Timber

A board is modeled as 64 cellulose repeats. A stripped log pays six boards plus one eighth-board of sawdust. An intact log adds one eighth-board of bark. These are game units, calibrated to the Lumber and CutPlan yields. Composite or mineralized wood needs its own bill. A stick and a slab each cost half a board.

Run `python3 -B tools/chemistry/capture_timber.py INSTANCE/dynamic-data-pack-cache/everycomp-dynamic_resources/data/everycomp/recipe` against a clean matching instance, review the diff to timber_inputs.json, then regenerate stock. This snapshot retains only fully resolved shaped inputs and counts. Replay all live recipes separately. Recipe replacements, fitted parts, other materials, aliases and alternative routes can invalidate a captured bill. The local cache alone cannot approve a release.

## Chemical Forms

Run `python3 -B tools/chemistry/capture_substances.py PACK` against the private archive. The check compares the embedded provider with substances.json and replays its recipes with plain glass. Resolve other tag members in the live inventory. Use `--write` on a reviewed provider update and regenerate stock. The compiler expands nested formula counts exactly. A sample or compound powder is one formula unit, a fluid one per mB. A smeltable metal powder pays for one ingot. Without an existing Atomizer anchor the in-game reference ingot carries 1,024 units. Plates use 90 mB, wires and rods 45. These are game conventions. Buckets include their shells. The chemistry table does not change machine eligibility.

## Reversible Finishes

Run `python3 -B tools/chemistry/capture_finishes.py PACK MODS` to verify the source digest and extracted Chipped groups. Add `--write` to refresh reviewed groups. Regenerate stock after changes. Workbenches allow either direction inside each matching ingredient. Checking every member against a pivot in both directions tests every equivalence without combining separate ingredients. The registry audit uses live tags. Raw groups without quantified stock remain unresolved.

One ice block represents one bucket of water. Packing uses nine blocks per step. Dye is discarded during finishing and stained glass, terracotta and glazed terracotta retain the substrate counts. These conventions still require verification against the complete loaded provider set.

## Stonecutting and Material Units

Run `python3 -B tools/chemistry/capture_masonry.py SERVER-UNPACKED.jar` against the unpacked 1.21.1 server. Use `--write` to refresh the graph after review. Regenerate stock and run the chemistry tests. The graph checks the yield of each path including cuts from intermediate products. Runtime recipes can override these defaults and still need independent validation.

Quantities are game units. Weathering preserves the copper substrate, wax splits with each cut, wool retains four strings, and carpet retains two thirds of a wool block. Concrete retains sand and gravel. Pigment and other unretained inputs can be lost. Bone meal models mineral and collagen together. Regional rock inclusions and fantasy minerals are modeled feedstocks.

## Independent Recipe Choices

For more than 256 combinations the audit checks the greatest possible surplus separately for each element. The cost of an ingredient is its full bill minus the container returned by that choice. Each slot can independently minimize this cost. Taking every possible drop gives the largest output since quantities are positive. This covers elements found only in returns. The reported indices identify distinct worst cases, not positions in the exhaustive list.

Only use this reduction for independent choices with fixed results. Correlated inputs or mutually exclusive rolls need provider-specific handling. Every choice needs a nonempty bill, even if it never minimizes cost. Proposal generation still requires exhaustive branches and retains its size limit.

## Mixed Fibre Stock

Each vanilla plank retains the same cellulose budget. Cherry and bamboo retain four units of nitrogen per board. Crimson and warped tissue retain eight nitrogen and two sulfur. These are modeled game quantities. Species-specific products keep these additions in proportion to their wood content. Generic sticks, tools and workstations retain only the common fibre from the plank input. Other components contribute separately.

Two bamboo stalks can supply one stick. Nine stalks form a block, which can supply two planks after stripping and trimming. The full registry still needs to verify modded cuts, recycling and plank alternatives.

## Pigments and Milling

Check `python3 -B tools/chemistry/capture_pigments.py SERVER-UNPACKED.jar CREATE.jar` against Minecraft 1.21.1 and Create 6.0.10. Use `--write` to refresh reviewed recipes. The fixture covers vanilla dyes and Create dye milling from vanilla items. Live tag, override and other provider routes still require audit.

Game pigments model carbon black, calcite, mineral blue and organic colors. Flowers yielding mineral tints carry the corresponding minerals. Mixtures retain the amounts shared by every route. Recoloring can discard spent pigment. One bone holds seven meal equivalents to cover six meal and white pigment together. Vanilla crafting recovers three meal and loses the rest.

## Equipment and Smithing

Stone tools retain the shared cobblestone substrate. Chainmail uses one iron bar per armor position and horse armor uses seven units of its material. Each upgrade retains the diamond base and the netherite ingot. Template duplication pays seven diamonds and a backing per additional copy. The upgrade consumes its template. The template need not survive in the item.

Only fixed single-result smithing transformations with ordinary item or tag inputs are modeled here. Unchanged components on the base cancel. Result component patches, multi-output transformations and trim recipes still require separate validation. Dynamic stack coverage remains mandatory.

## Armor Trim Evidence

The runtime snapshot records `trims[recipe][template][base][addition]` with per-element totals from the actual smithing output. Each compatible registered material is applied to a fresh trimmable base. Successive materials are also applied over a hidden previous trim and compared with the fresh output. The hidden version must have identical quantities.

The audit requires all ingredient choices to have quantities and every observed output to equal the untrimmed base plus one new material. Spent templates and replaced coatings are discarded. Missing registry matches, omitted samples, unknown remainders and component mismatches block signoff. Re-run the registry capture after code, tag or recipe changes. Synthetic samples are only for testing the checker.

## Decorated Pots

The default shell contains four bricks. A decorated stack replaces the default shell with its four ordered faces, using a brick for each blank position. Container contents are added separately. Vanilla pottery sherds each retain one brick of fired clay. Additional ingredients require their own quantities.

The registry probe crafts each loaded pot ingredient in each of the four positions with three other bricks. Every sample must equal those inputs with no crafting returns. The test suite includes a sherd with a different composition to catch double counting. Live evidence is still required.

## Crops and Containers

The wheat mill can recover three flour and a seed together. Dough and bread retain flour solids because splashing supplies no measured water debit. Carving leaves half the pumpkin in its shell and four one-eighth seed portions. Milk models water, lactose, protein and calcium phosphate. Each milk bucket includes one shell. Each honey bottle carries 250 mB and a glass bottle. Cane and one honey portion can each supply three sugar portions.

The registry exports fluid tags under `fluid/<namespace>:<path>` separately from item tags. Audit every member at the consumed mB amount. A Create drain recipe must explicitly guarantee any known returned shell. Grid crafting accounts for the registered remainder instead. Spent tint is discarded from dough-based slime so it cannot introduce a new element into assemblies.

## Ordinary Recipes and Ore Processing

Run `python3 -B tools/chemistry/capture_ordinary.py SERVER-UNPACKED.jar CREATE.jar` with the 1.21.1 server and Create 6.0.10. It checks the 107 reviewed recipes in `ordinary.json` against provider data, then audits 1,290 vanilla recipes, the optional bundle recipe and 27 Create ore routes. Raw replay intentionally exits nonzero for missing live samples and unhandled recipes. Vanilla bucket and bottle returns are explicit. The ore tag checks use only vanilla members. Runtime overrides and expanded tags require separate registry evidence.

A fixed product retains at most the least amount of each element supplied across every slot substitution and alternate route. Only reviewed recipes with no returns, catalysts or secondary outputs belong in this graph. Additions need an updated provider comparison and stock regeneration. The default rocket is the one-charge recipe. Other charges and stars still need stack-specific validation.

Ore quantities include rock and the maximum mineral yield. The modeled raw concentrates retain inclusions needed to pay washing byproducts. Crushing separates experience before washing. One experience nugget carries one Rs. Weathering preserves copper. These are game quantities and the vanilla checks do not certify modded recovery paths.

## Storage and Stump Cuts

Run `python3 -B tools/chemistry/capture_storage.py SERVER-UNPACKED.jar` with the 1.21.1 server to check source patterns and block tags. Use `--write` only after reviewing changed families. The 82 wood families share four storage patterns. An oak specimen case has no species prefix. Retained quantities include copper fittings, the common cordage contribution or glass and wool. Reference tags cover the Create Addition copper rod, vanilla strings and wool, and three-fibre cordage. The registry audit must check all actual substitutions.

A log can supply one stump and a bark strip. Source calculations reserve a strip on unstripped logs and use the least net contribution across each tag. Stripped Archwood blocks without catalog items count as block inputs only. Echo and End woods carry eight units per board of Rs and Nl respectively. Nutrient-bearing boards use the cherry stock. Confirm actual stripping behavior and tag overrides at runtime.

## Alloy and Hardware Stock

Alloy inputs follow the progression brass and bronze mixes, cast iron with a consumed coal or charcoal, and the Oritech foundry for adamant and duratium. Check alternate provider routes and live recipe removals before approval. A wire or spring costs half an ingot, a foil one quarter and a screw one eighth. A gear retains four ingots. Smaller hand yields discard the excess.

The 167 source recipes in the metal family and frame stock test exercise conditional routes with reference tags and a synthetic tool. The live audit requires actual tool membership and quantities. A worn tool can return intact in material terms and cannot supply metal to the product. Breakage may discard the tool. Recheck component-specific tools and all live tag alternatives in the candidate.

## Create Mechanisms

Run `python3 -B tools/chemistry/capture_mechanisms.py CREATE.jar` against the server provider. Review changes before adding `--write`. The source check overlays progression recipes, exercises 49 routes with reference tags and takes the common retained quantities across alternatives. The saw cuts six shafts from one alloy. Copper, iron and zinc are alternatives in the alloy and no single metal is guaranteed. Live tags and final recipes remain mandatory.

The standard line starts with gold in Act 2 and the screwed line with brass in Act 3. The screwed route yields two mechanisms from one sheet and one cog plus a variable screw. Standard assembly retains its five loops and 120 of 150 success weight. Salvage is one exclusive outcome, including a large cog or up to five iron nuggets. The interrupted workpiece retains the first installed cog common to both routes. Each finished mechanism retains half a cog. Only unit workpieces with ordinary deployment and pressing steps are supported.

## Parts and Mounted Assemblies

The compiler reads branch-specific core recipes, capacitor and workshop overrides, and four Create Addition spool recipes from 1.7.2. Reference tags are for derivation and offline regression tests. The runtime audit still needs actual membership and all alternate providers. Missing routes stay unpriced. A one-for-one timer or logic conversion must return exactly the paid starting stock.

Fixed parts retain the common quantities across all modeled sources. The powered wooden frame uses two sticks per frame. A spool retains one twenty-fourth of two iron sheets and a rod. A wired spool also carries four wires. The 0.10.2 sources include 762 mounted recipes and six optical power receivers absent from main.

Natural stock conventions model a withy as a stick plus nitrogen and resin as an abietic acid unit. A red petal carries red dye stock plus nitrogen. Its flower, tall flower and block pay two, four and nine petals. A corundum cluster contains 512 aluminum oxide units with two aluminum sites replaced by chromium for ruby or iron and titanium for sapphire. These game units need checks against every loaded provider, including alternative natural material conversions.

## Motors and Circuits

The compiler resolves Create Addition motor and servo recipes, both magnetic coil routes and all three magnet recipes against reference ingredients. The assembly audit checks reusable inscriber dies as catalysts. The output retains only components supplied by consumed ingredients. The 32 provider examples in `motor_routes.json` come from AE2 19.2.20, Alex's Caves 1.1.3, The Undergarden 0.9.6 and Pantographs and Wires beta 0.2.3. Loaded recipe and tag evidence still governs release.

A fuel bulb supplies half a coal of carbon. Account for two coke per upgraded hearth charge and two dusts per graphite in the creosote mixer. The reference calculation credits no carbon from creosote. Fluid accounting is still required. Natural magnetic ore uses three raw pieces per Nd ingot and five per node, with one iron ingot per dropped heart. Crop units carry 768 Nd or 512 C plus eight Rs. Certus uses quartz with 16 Rs and fluix retains half of the two-crystal transformation batch. These are game stock conventions, subject to alternate route checks.
