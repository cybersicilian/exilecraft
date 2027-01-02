# Chemvault, Atomizer and Fabricator

Nightly .11 · [#3883](https://github.com/cybersicilian/exilecraft/issues/3883). Use the Material Discovery switch `-Dexile.materials11=true` on both sides of a disposable .11 world. Build the controllers and Atom Conduits at the Engineering Bench in Act 7. Anyone in the listed Act can feed the Atomizer and study templates at the Fabricator. Completing a new study teaches Chemistry.

## Building the Line

Use the Ledger's multiblock preview. Each controller sits one block above the base in the front wall. The two powered machines take FE or a laser at the controller. They each process one item per second when supplied.

| Structure | Exterior | Cut Steel | Lead Glass | Steel Machine Frames | Runeglass | Centre | Atom Conduits |
| --- | --- | ---: | ---: | ---: | ---: | --- | ---: |
| Chemvault | 7 × 7 × 7 | 118 | 97 | 0 | 0 | 125 air | 2 |
| Atomizer | 5 × 5 × 5 | 44 | 34 | 18 | 6 | 3 Resonance Coils | 1 |
| Fabricator | 5 × 5 × 7 | 52 | 46 | 30 | 6 | 3 Thaumatic Lenses | 1 |

The Chemvault's floor, roof and four vertical corners are Cut Steel. Keep its interior empty. From the front, count three blocks from the left edge to the controller. Put one conduit two blocks to the left and one two blocks to the right of the controller. The left port receives atoms. The right port supplies Fabricators.

Run face-connected Atom Conduits from the left port to the conduit above the Atomizer controller. Use the right port for the Fabricators. A line can branch to serve several machines. Keep each line separate and within 512 conduit blocks. The entire route and both structures must be loaded.

Expand the right wall, back or roof up to 17 blocks on each axis. Leave the front datum and the left corner in place. The controller counts the enclosed air cells, each worth 65,536 atom units. The minimum holds 8,192,000. An incomplete shell pauses transfers. If a smaller vault holds more than its new capacity, draw stock until deposits fit again.

## First Glass

1. Use sand on the Atomizer. One sand contributes 1,024 Si and 2,048 O for 256 FE. Use the Chemvault to see the separate totals. Hold a supported material to see just the elements in it.
2. Use eight ordinary glass blocks on the Fabricator. It takes only the outstanding samples and keeps the study on this controller. Each Fabricator learns separately.
3. Sneak-use a glass block to order one glass. A stack orders its count. The reference stays in your hand. One glass costs 1,024 Si, 2,048 O and 448 FE.
4. Use the controller empty-handed to collect the output. A hopper can take it directly. Sneak-use empty-handed to start or stop continuous production of the selected template.
5. Feed the Atomizer with a hopper after commissioning it with a material. Sneak-use a material to restrict input to that material. Sneak-use empty-handed to clear the filter.

Use the panel to hold work, choose a redstone condition or close the hopper valve. The Fabricator's Output Stock setting keeps 1, 8, 16, 32 or 64 items in its output slot. Removing stock lets continuous production resume. Unlimited fills the slot to the item's normal stack limit.

The controller shows the bill and shortages when you use a material. The machine panel shows power, stock or product. A blocked output, missing atoms or inadequate power leaves the entire bill in the vault. Each complete operation spends its bill in one server tick. When Fabricators compete, the next machine gets first choice on the next cycle.

## Template Grades

| Grade | Act | Samples | Materials |
| --- | ---: | ---: | --- |
| 1 | 7 | 4 | Stone, dirt, gravel, clay balls |
| 2 | 7 | 8 | Sand, glass, quartz, silicon, coal, coal blocks, charcoal, amethyst shards |
| 3 | 7 | 16 | Copper, iron, lead, tin, silver and zinc ingots and blocks, obsidian |
| 4 | 8 | 32 | Gold, nickel and steel ingots and blocks, cobalt ingots |
| 5 | 9 | 64 | Diamonds, diamond blocks, aluminum, platinum and osmium ingots and blocks |
| 6 | 10 | 128 | Titanium and tungsten ingots and blocks |

The Chemist's Chart supplies the element identities. The atom bills set the quantity per material. A block of iron accounts for nine ingots. A diamond takes 65,536 C, the carbon in 64 coal. A study costs its own samples once. The controller refuses altered stacks and recipes whose composition disagrees with the current chemistry table.

## Item Chemistry

The Chemistry tab marks inferred profiles with ≈. Compounds lists rough parts where a mixture is known. With materials enabled, Crafting shows atoms per item only for stock the machines accept. An unassayed mineral stays unidentified. A cut gem uses its cut and a fully resolved Tinkers tool uses its current parts.

Coal retains 1,024 C and also carries 16 S. A coal block has nine times both amounts. A clay ball carries 256 Al, 256 Si, 1,152 O and 256 H, including its water. These quantities are game units. A changed bill requires a new study.

The wiki authoring pass uses `tools/wiki/item_materials.json` for fixed corrections and estimated profiles. Add an explicit material when an ID is ambiguous. ChemLib components, mineral labels, formulas and required assembly parts are checked against the same table. The playable chart and machine allowlist retain their own unlock rules.

Run `python3 -B tools/wiki/test_item_chemistry.py` and `python3 -B tools/materials/test_catalog.py` after a data change. Run `MakeupGameTest.everyItemHasChemistry` on the combined pack to catch items with no model, language entry or recipe.
