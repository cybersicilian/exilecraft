# Exile Genomics

Ian, 30 Nov 2026: "Can we extend genetics to crops so I can be monsanto?", then "Let's start implementing it. We can
call this 'Exile Genomics'." The one genome from the design document's "Bees and genetics" (#54), crops first.

## Where it lives

- **The rules** (pure Java, tested): `libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/genome/`.
  `Allele`, `Gene`, `AllelePair`, `Genome`, `GeneSet` (stats, traits, hybrid vigor, true-bred), `Breeding` (Punnett
  odds, offspring), `Landrace` (alleles by place), `MutationLuck` (the bad-luck floor, for the mutations to come).
  Tests: `GenomeTest`. They ship in Exile Core's jar like every rule.
- **The mod**: `mods/exile-genomics` (`exile_genomics`, needs Exile Core).
  - `GenomeKind`: a datapack registry, synced to clients, one file per bred kind:
    `data/exile_genomics/exile_genomics/kind/crop.json` holds the crop genes, vigor, landrace weights and the
    namespaces that carry no genes.
  - `CropGenetics`: what counts as a bred crop, the seed item, clonal crops, landraces, planting.
  - `PlantedGenes`: a chunk attachment, so a planted crop (a block with no block entity) keeps its genome.
  - `CropEvents`: planting records the seed's genome, growth follows the growth stat, and the hardiness traits are
    installed into Exile Core's `ExileServices.cropTraits()` (Core's `FieldWater` asks them for frost and dry fields).
  - `CropHarvest`: a global loot modifier, so breaking a crop, RightClickHarvest and Create's harvesters all agree.
  - `BreedersLoupe`, `client/LoupeTooltip` and `BeeGenes` (Complicated Bees, by name): reading genes.
  - `gametest/CropGenomicsGameTest`: the hooks in a real level.
- **Art**: `tools/textures/genomics_items.py` draws the loupe.

## How it plays

| Gene | Alleles (dominant first) | Effect when it shows |
| --- | --- | --- |
| Yield | bountiful > fair (wild) > meagre | x1.5 / x1 / x0.75 of a ripe crop's produce |
| Growth | brisk > steady (wild) > sluggish | grows x1.5 / x1 / x0.7 as fast |
| Hardiness | frost-hardy = drought-hardy > tender (wild) | grows through frost / grows unwatered in a dry place |

- **Where alleles come from.** Seed with no genes is a *landrace* of the place it's planted: mostly wild, a few
  bountiful or brisk, and frost hardiness in cold places, drought hardiness in dry ones. Your first varieties come
  from travelling and planting.
- **Crossing.** Each seed of a ripe seed crop is a child of the crop and one of the same-species crops beside it
  (north, south, east, west), or of itself when it stands alone. Plant two lines in a checkerboard and every seed is
  their cross. Keep a line pure by planting it on its own.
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
- **Farming XP.** The first harvest of each new true-bred line that isn't wild.
- **Not for resource crops.** Mystical Agriculture's and Agradditions' crops carry no genes (`exclude_namespaces`),
  so genes never multiply ore essence. Torchflowers carry none (`#exile_genomics:no_genes`).

## Next

- #1012 the Ledger's Breeding page (odds before you plant)
- #1013 crop mutations (new crops from crosses, with the bad-luck floor)
- #1014 a flavor gene that feeds dish quality
- #1015 the Farming skill's breeding perks and the Farming 99 seed-saving unlock
- #1016 the in-world check at the next boot
- #54 bees, trees and livestock on the same genome
