# Exile Genomics

Ian, 30 Nov 2026: "Can we extend genetics to crops so I can be monsanto?", then "Let's start implementing it. We can
call this 'Exile Genomics'." The one genome from the design document's "Bees and genetics" (#54), crops first.

## Where it lives

- **The rules** (pure Java, tested): `libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/genome/`.
  `Allele`, `Gene`, `AllelePair`, `Genome`, `GeneSet` (stats, traits, hybrid vigor, true-bred), `Breeding` (Punnett
  odds, offspring), `BreedingSheet` (a cross's numbers for the Breeding page: per-gene odds, the chance each allele
  shows, expected vigor, the chance of a true-bred child), `Landrace` (alleles by place), `Mutation` and `MutationLuck` (species
  crosses and their bad-luck floor). Tests: `GenomeTest`, `BreedingSheetTest`. They ship in Exile Core's jar like every rule.
- **The mod**: `mods/exile-genomics` (`exile_genomics`, needs Exile Core).
  - `GenomeKind`: a datapack registry, synced to clients, one file per bred kind:
    `data/exile_genomics/exile_genomics/kind/crop.json` holds the crop genes, vigor, landrace weights and the
    namespaces that carry no genes, and the `mutations` table (#1013).
  - `CropGenetics`: what counts as a bred crop, the seed item, clonal crops, landraces, planting.
  - `PlantedGenes`: a chunk attachment, so a planted crop (a block with no block entity) keeps its genome.
  - `CropEvents`: planting records the seed's genome, growth follows the growth stat, and the hardiness traits are
    installed into Exile Core's `ExileServices.cropTraits()` (Core's `FieldWater` asks them for frost and dry fields).
  - `CropHarvest`: a global loot modifier, so breaking a crop, RightClickHarvest and Create's harvesters all agree.
  - `CropMutations`: species crosses (#1013): the conditions met where a crop grows, the tries per field (a chunk
    attachment), and the mutant seed. `gametest/CropMutationGameTest` checks the floor and an unmet condition.
  - `BreedersLoupe`, `client/LoupeTooltip` and `BeeGenes` (Complicated Bees, by name): reading genes.
  - `client/BreedingPage`: the Ledger's Breeding page (#1012), added to Nature through Exile Core's `LedgerPages`
    (the hook any mod uses to add a Ledger page).
  - Seed packets and bee boxes are holders (docs/holders.md): the items in `ExileGenomics`, their data in
    `data/exile_genomics/exile_core/holder/`, `SeedLines` (the loupe's note on each packet line) and
    `BeeGenes.species` (the bee box's kind). `PinnedPackets` and `client/PinRenderer`: packets pinned on fence posts.
  - `gametest/CropGenomicsGameTest`: the hooks in a real level; `gametest/SeedPacketGameTest`: packets keep seeds whole.
- **Art**: `tools/textures/item_drafts.py` draws the loupe.

## How it plays

| Gene | Alleles (dominant first) | Effect when it shows |
| --- | --- | --- |
| Yield | bountiful > fair (wild) > meagre | x1.5 / x1 / x0.75 of a ripe crop's produce |
| Growth | brisk > steady (wild) > sluggish | grows x1.5 / x1 / x0.7 as fast |
| Hardiness | frost-hardy = drought-hardy > tender (wild) | grows through frost / grows unwatered in a dry place |
| Flavor | savoury > bland (wild) | its produce is savoury: a dish at least half savoury grades one higher (#1014) |

- **Where alleles come from.** Seed with no genes is a *landrace* of the place it's planted: mostly wild, a few
  bountiful or brisk, and frost hardiness in cold places, drought hardiness in dry ones. Your first varieties come
  from travelling and planting.
- **Crossing.** Each seed of a ripe seed crop is a child of the crop and one of the same-species crops beside it
  (north, south, east, west), or of itself when it stands alone. Plant two lines in a checkerboard and every seed is
  their cross. Keep a line pure by planting it on its own.
- **Mutations (#1013).** A ripe seed crop beside a crop of another species may give one seed of a third species,
  when the crop kind's `mutations` table lists the pair and every condition holds: `warmth:<band>` and
  `wetness:<band>` (the climate where the crop grows, its glass room's when it stands in one), `soil:<block id>`, and
  `resonance:<level>`: at least 1,000 R per level stored within 8 blocks (lanterns, coils, mana pools, Source jars;
  Exile Core's `compat/resonance/ResonanceNearby`, #3033).
  Each miss in a field raises the next try's chance there by the base chance, so a 10% mutation comes by the tenth
  harvest. The mutant seed carries the parents' offspring genes. One cross per climate band (#3033), each child a
  crop whose wild garden lies in that band, so a glass room set to the band grows it far from home:

  | Parents | Child | Conditions | Chance |
  | --- | --- | --- | --- |
  | rye, beetroot | rutabaga | freezing | 10% |
  | wheat, rye | quinoa | cold | 10% |
  | wheat, peas | lentil | cool, dry | 10% |
  | millet, kale | taro | warm, damp | 10% |
  | wheat, millet | sorghum | hot, dry | 10% |
  | okra, tomatillo | arrowroot | hot, damp | 10% |
  | wheat, candleberry | magebloom (Ars) | Resonance 1 | 5% |

  Magebloom by Resonance is a second road to it beside the mana-pool infusion. All the Pam's crops here are
  `BlockPamCrop`, a `CropBlock` in `#minecraft:crops`, kept in the food ledger; magebloom is Ars' `MageBloomCrop`.
- **The Breeding page** (Ledger, Nature, #1012). Pick two seed lines you carry, loose or in a packet, and it shows
  per gene the chance each allele shows in a child, before you plant. Farming 30 adds the parents' pairs (on hover)
  and the children's hybrid vigor, Farming 60 the chance of a true-bred child. Two different crops don't cross; for
  them it lists what the pair may mutate into, and with no pair picked, every cross whose parents you carry seed of
  (`Mutation.visible`), with its conditions and chance. A child you carry no seed of reads "a new crop".
- **True-bred lines** (both alleles the same in every gene) come up the same from their own seed.
- **Hybrid vigor.** Every gene whose two alleles differ adds a share of +40% yield and +25% growth. A cross of two
  true lines that differ in every gene is fully vigorous, and it shows the dominant traits of both. Its saved seed
  loses about half the vigor each generation and starts splitting its traits. That's the Monsanto loop: keep your
  two parent lines, sell the hybrid seed, and your buyers come back each season. Breeding their own true line
  (or reaching Farming 99, once its seed-saving unlock is wired) is the way out.
- **Clones.** Potatoes, carrots and onions (`#exile_genomics:clonal`) are planted from the crop itself, so they come
  up as exact copies and can't be crossed.
- **Named lines.** A seed named at the anvil names its line; the name passes on while the line is bred only with
  itself, and is dropped from a cross.
- **Reading genes.** With a Breeder's Loupe anywhere in your inventory, a seed's tooltip shows what it shows. Use the
  loupe on a planted crop, or with seed in your other hand, for a full reading: carried alleles and vigor at Farming
  30, and whether it breeds true at Farming 60.
- **Bees too (#804).** The loupe reads Complicated Bees' genome the same way (`BeeGenes`, reached by name): species
  first, then each gene in the mod's own words, carried genes at Farming 30, true-bred at 60. The analyzer and
  autolyzer are cut. Bees keep their own genome until #810 joins them to this one.
- **Flavor (#1014).** A ripe crop showing savoury stamps its produce `exile_core:savoury` (clonal crops: the
  tubers themselves); the tooltip says so. At the Cook's Table and in handwork, a dish whose ingredients are at least
  half savoury grades one higher (`Cooking.withFlavor`, `Cuisine.flavorGrades`); furnaces, the crafting grid and
  Create's mixer don't read it yet. Savoury and bland produce don't stack together. Landraces are 8% savoury.
- **Farming XP.** The first harvest of each new true-bred line that isn't wild.
- **Not for resource crops.** Mystical Agriculture's and Agradditions' crops carry no genes (`exclude_namespaces`),
  so genes never multiply ore essence. Torchflowers carry none (`#exile_genomics:no_genes`).

## Seed packets

Ian, 2026-12-07: "once you have multiple seeds of the same type, they auto-consolidate into a 'seed packet' which
acts as a storage just for that type of seed", "seed packets, of course, should be conscientious of preserving
genetics and other properties", and "then we can have better seed-specific storage later on". Bred seeds rarely
stack, so a few harvests used to fill the inventory with one kind of seed.

- **Forms by itself.** When one kind in `#exile_genomics:packetable` (`#c:seeds`, `#minecraft:saplings`,
  `#dynamictrees:seeds`) stands in two or more stacks in your inventory, they fold into one packet in the first
  stack's slot (every half second, server side, never while something is on the cursor). One stack alone stays loose.
  Seeds you pick up go straight into a packet of their kind. Nothing crafts a packet; an emptied packet is gone.
- **Keeps every seed whole.** A packet holds lines: each line is every seed with the same item and the same
  components (genome, the anvil's line name, anything another mod put there). A seed taken out or planted is exactly
  the seed that went in.
- **Plants.** Use it on the ground and it plants one seed of the selected line. The real seed sits in your hand for
  that moment and does the planting, so the genome hook, Dynamic Trees seeds and saplings all work as they would
  loose. Sneak-use in the air steps to the next line; the name above the hotbar says "Packet of Wheat Seeds (2 of 5)".
- **In screens**, like a bundle: click a seed of its kind onto the packet (or the packet onto the seed) to put it
  in; right-click the packet with an empty hand to take a stack of the selected line out.
- **Reads at a glance.** The packet shows its selected seed in its window and how many it holds; the tooltip lists the
  lines with counts and, with a Breeder's Loupe carried, what each line's genes show ("Bountiful, Brisk", "Wild
  type", "Unbred" for a landrace not yet planted). The loupe reads a packet in the other hand as its selected seed.
- **Holds four stacks** of its kind (1,024 seeds at the pack's x4 stacks); past that the next stacks wait loose and
  fold into a second packet.
- **Pinned on a fence post** (sneak-use the packet on the post's top), it replants every ripe crop of its kind within
  4 blocks from its selected line: a replanting harvester's crop takes the pinned genes, a broken crop is planted
  again from the packet. A pinned line returns the first seed set aside by the harvester, including a carrot or
  potato and its traits. Planting by hand before the packet acts leaves that planting in place.
- **Field gantries** plant the line on the seed they take from the bin. At harvest a nearby matching packet
  replants first. Otherwise the gantry uses the first matching seed in the harvest, then tries the bin.
  Farmhands and gardeners also use the pinned line before spending a loose seed.
- **Right-click harvesting** spends one matching seed from the harvest. If a ripe crop drops none, the plot
  stays empty unless a pinned packet supplies the seed. Holding another line does not change the standing crop.

- **In a greenhouse's chests** (#2751), a packet's lines are offered on the breeding hub's Recipe band like loose
  seed, and the courier takes one seed of a picked line out of the packet (loose seed first), leaving the packet in
  its slot. What the hub sets back in a chest (a parent it could not plant, the harvest) goes back onto its line in a
  packet that already holds that line, as far as the packet has room (#2795); a seed of a line no packet holds goes in
  loose, and the hub never opens a new line in a packet for it. Before it carries the harvest away, the hub counts that
  packet room as well as loose room (#2799, `HubStores.roomForFolding`), so chests with every slot taken still take a
  harvest whose line a packet holds; it waits with "chests full" only when packet and loose room together fall short.

The seed packet is the first holder: the same core gives the bee box (one bee species, read with the loupe), the
creel, brew bandolier, critter jar, specimen tray and letter bundle, and hangs carried holders at the belt
(docs/holders.md). Known limits: a recipe or a composter doesn't reach into a packet (take the seeds out first);
only your own rows are folded, not a worn backpack's; the sprite is vanilla paper until its own is drawn. Issues under
Next.

## Livestock

Farm animals (`#exile_core:livestock`) carry genes of the `exile_genomics:livestock` kind
(`data/exile_genomics/exile_genomics/kind/livestock.json`, `LivestockGenetics`, #316). An animal with none is a
landrace of where it first stands: cold places breed frost-hardy stock, dry places drought-hardy. A calf takes one
allele of each gene from each parent; a crocus draught on a parent adds a random allele. The Breeder's Loupe used on
the animal reads it as it reads a crop.

- **Yield** (fair, bountiful, meagre): scales everything the grown animal drops at death.
- **Fertility** (average, fecund): a fecund mother has twins one birth in four.
- **Temper** (calm, docile, skittish): a skittish animal shies from anyone standing within 6 blocks (crouch to come
  near); a docile one never bolts when struck.
- **Hardiness** (tender, frost-hardy, drought-hardy): an animal that dies in a cold place without frost hardiness,
  or a dry place without drought hardiness, yields three quarters of its drops for each.
- **Coat** (plain, dappled, dark): read only; its look waits on skins.

**Shelter, water and space** (`LivestockTraits`, #316): keeping spares what the genes don't. An animal with a roof over
it is not exposed to the cold, and one with water within 6 blocks is not exposed to the dry, so tender stock kept in a
byre by a pond yields in full. A pen holds eight grown livestock: with more within its reach, a pair that breeds by
itself does not. Manure is Core's night soil from fed livestock (`LivestockNightSoil`).

**Breeding pens** (Husbandry 20, `LivestockTraits`): livestock that breed by themselves (fed at a trough, or by a
machine) breed only in a pen, meaning a feeding trough within 8 blocks and a herder of Husbandry 20 within 48. A
breeding a player makes by hand is never refused. The loupe reads an animal by the reader's Husbandry: the carried
allele at 30, true-bred at 60.

## Biotic Weapons and Armor

[#3878](https://github.com/cybersicilian/exilecraft/issues/3878) · First greenhouse trial. Requires Exile Tinkers and a Breeder’s Loupe. One house grows one piece at a time alongside its ordinary crop crosses.

1. **Breed wheat.** Plant two wheat lines side by side. Read the seed from the ripe crop with a loupe. Spring dominates Stiff. Cross two Spring/Stiff plants for a 75% chance of Spring and a 25% chance of a true Spring/Spring pair. Keep a second seed for repair. Take loose seed out of its packet for the form.
2. **Breed sheep.** Breed two sheep with wheat. Clasp dominates Slip. When the lamb matures, shear it with a loupe in your inventory. Its wool carries the sheep’s genome. Read the wool with the loupe or hold it in the other hand while reading a second sheep to see the Clasp odds for that cross. Keep a second sample or shear the same sheep after its wool regrows.
3. **Grow a form.** Keep a free bed of moist farmland inside a running, formed greenhouse. With the loupe in your inventory, use a loose bred wheat seed in your main hand and sampled wool in your other hand on the greenhouse. Reverse the two hands for a Rib Coat. The job takes one of each. The Jobs panel shows the reserved bed and progress. Growth takes 1,200 ticks at a growth multiplier of one. Dry soil, an occupied bed or a paused greenhouse stops the clock.
4. **Harvest.** Use the loupe on the greenhouse to check progress or collect the ready piece. Leave an inventory slot free. The piece shows both lines, their expressed traits and its action.
5. **Use.** Crouch on the ground and land a melee hit with a Spring/Clasp Hook Spear to draw a light foe closer. Spring/Slip makes a Reed Spear that steps you back. A Stiff Spear checks an approaching foe. Crouch in the Rib Coat and face a shove. Clasp catches it at a cost of wear. Slip softens it.
6. **Repair.** Hold the worn piece and use it on the greenhouse with the loupe and matching loose seed and fleece in your inventory. Each sample must match its source name and tissue pair. A mismatch spends nothing. Collect the repaired original with the loupe. Its name, modifiers, material and lineage travel with it.

**Implementation.** Species-scoped genes in the genome rules keep other species’ rolls and vigor calculations intact. Old lines without a tissue gene read as its wild pair. The greenhouse saves the actual Tinkers stack and paid inputs in its controller. Unforming returns the unfinished stock and any original piece, or the completed gear. The first forms use wood and string for the spear and wooden plating with leather maille for the coat. The greenhouse expresses the dominant traits directly. The proposed Act 7 Gene Lab and chemical treatments are separate follow-up work.

**Verification.** Run the shared genome tests and the combined-pack `greenhouse_breeding` GameTest batch with Exile Tinkers installed. The biotic case covers both forms with a stand-in controller, a copied save, dry soil, full inventory, duplicate pickup and repair. Check live combat, original-world reload, and the named piece’s grade and modifiers in the combined build.

## Next

- #2712 holders: the in-game check (uncompiled when they landed)
- #2684 a seed library: storage made for seeds, past the packet
- #2685 the holders' own sprites (seed packet, bee box, pin among them)
- #2686 holders with composting, feeding, recipes and the worn backpack
- #2713 farmhands replant from pinned packets
- #2715 bees in a bee box are still discovered
- #1015 the Farming skill's breeding perks and the Farming 99 seed-saving unlock
- #1016 the in-world check at the next boot
- #54 bees, trees and livestock on the same genome
