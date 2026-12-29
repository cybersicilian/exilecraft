# Material locality: structures build with what is to hand

Ian, 2026-12-19: "Structures should generate with materials that are reasonably accessible to where the structure is,
unless it is a particularly wealthy structure and can bring in more 'exotic' materials." Issues: #3630 (this),
#3632 (structures built in code that do not use it yet).

## How it works

Every structure piece passes Exile Core's `PieceStages`. `world/locality/Locality` is a stage there (order 890,
before the structure rewrites, so a station built "of the building's wood" reads the local wood). For a template the
tables judge, it:

1. Reads the **region** from the generator's biome at the piece's middle (snapped to a 64-block cell so the pieces of
   one village agree, at the piece's foot so a cavern piece reads the cave). Regions are matched in file order by biome
   tag or id: nether, end, deep (caves), badlands, desert, savanna, jungle, wetland, cherry, dark forest, frozen,
   alpine, boreal, coast, and temperate as the default.
2. Fits the tier's furniture, then counts the remaining blocks by **family**: a wood (`minecraft:spruce`, every cut named from the stem: planks, log,
   stripped, stairs, slab, fence, gate, door, trapdoor...) or a stone (its cuts listed by shape key: block, stairs,
   slab, wall, polished, bricks, tiles, cut, smooth, chiseled...). Blocks no family names (glass, terracotta, wool,
   other furniture, soil) stay as they are.
3. Keeps families local to the region, or found anywhere (cobblestone, fired brick).
4. Keeps a non-local family as an **accent** while the piece's **wealth** allows: smallest import first, together at
   most the tier's share of the judged blocks; luxury (quartz, purpur, prismarine, gold, emerald, diamond, lapis,
   amethyst) only for a tier that allows it. The bulk is always local.
5. Replaces every other import with the region's own material of the same kind, cut for cut (stairs stay stairs; a
   missing cut takes the nearest of its shape). The largest import takes the region's first material the piece does not
   already use, the next the second, so a building of two materials stays two materials. Copper cladding and roofs
   become timber (`"becomes": "wood"`). Shared block properties (facing, half, axis) carry over.

| Tier | Accent share | Luxury | Used for |
|---|---|---|---|
| humble | 0 | no | steadings, hamlets, camps, wayside landmarks |
| modest | 4% | no | inns, towers, dungeons, commissioned buildings, market halls |
| prosperous | 10% | no | hubs, keeps |
| wealthy | 18% | yes | (free for cities, temples) |
| palatial | 28% | yes | (free for capitals, palaces) |
| wonder | all | yes | designed places whose palette is the place (Fortress of Solitude) |

**Household furnishings.** Humble steadings, hamlets and camps hang wattle doors and sleep on straw.
Hubs retain local wooden doors and colored beds. A tier's optional `furnishings` maps each replacement
block to the exact blocks it can replace. Both halves keep their orientation. If the replacement is missing,
the ordinary regional rules apply. Iron doors, trapdoors and special beds keep their own designs.
A recovered piece can be used elsewhere. Landfall still asks you to craft and place your own.

**Styles follow the region too.** A Wayworks town's tradition is still one per 512-block cell from the seed, but drawn
among the traditions at home in the region there (`traditions` in the table): a sun-grove riad in the desert, a reed
lodge in the fen, tidepool halls only on the coast. `WayworksTowns.tradition(gen, height, noise, seed, x, z)` is the
one a start and the prefetch both ask, so they agree. A region with no tradition listed draws from all of them.

**Structures built in code** call `Locality.swapper(level, key, x, y, z)` for a per-block swap (no piece to weigh, so
every import is replaced unless the tier is a wonder or the block is luxury the tier allows) and `Locality.wood(...)`
for a decor palette's `{wood}`. Landmarks do it through `Placer.localise`, keyed `exile_wilderness:landmark/<kind>`;
the wayside kinds that stand anywhere (camps, shrines, wells, stands, apiaries, folds, survey posts, workshop ruins,
tuning towers) have rules. Biome-specific landmarks are already built of their biome and have none.

## Data

`data/<ns>/exile/material_locality/*.json`, merged in file order (Exile Core ships `base.json`):

```json
{ "default_region": "temperate", "default_wealth": "modest",
  "wealth":   { "humble": { "accent_share": 0.0, "luxury": false } },
  "templates": [ { "prefix": "exile_command:wayworks_town/hub/", "wealth": "prosperous" } ],
  "traditions": { "sun": ["desert", "savanna", "badlands"] },
  "regions":  { "desert": { "biomes": ["#c:is_desert"], "woods": ["minecraft:acacia"], "stones": ["sandstone", "mud"] } },
  "woods":    { "minecraft:acacia": {} },
  "stones":   { "sandstone": { "cuts": { "block": "minecraft:sandstone", "stairs": "minecraft:sandstone_stairs" } } } }
```

Only templates a rule names are judged (the longest prefix wins). A family may carry `anywhere`, `luxury`, `becomes`,
and for stones `prefixes` (copper's weathering states). The optional `rock_at` sets the highest priority the local geological family can take
in the stone list (#3632). Zero puts it first, one preserves the biome's signature material, and
minus one disables geology. The builder reads the seeded rock plan above the same rolling floor
as terrain generation, without loading chunks. Missing blocks and old-save edge blending do not
change the plan. A cut the preferred family lacks falls back to the next local family of that shape.

A region's `also` lists families local there that are not its
building stone or wood (copper in the mountains, gold and quartz in the Nether).

## Checking it

```
python3 -I tools/structures/structure_checks.py locality [--regions desert,coast,...] [PREFIX...]
```

prints, for each template, what it becomes in each region, with the Java rules compiled by javac (no Gradle, no game).
`mods/exile-core/src/test/.../locality/LocalMaterialsTest` runs the pack's own table. In game, debug logging prints
`Material locality: <template> in <region> (<wealth>): {...}` for each piece.

## Left alone, on purpose

- Vanilla's and other mods' structures: their biome variants are already local, and an ocean monument's prismarine is
  its point. Add a prefix to judge one.
- Natural Wayworks sites (rocks, geodes, ponds, arches, deadfalls, meadows, mineshafts): not built by anyone.
- The Fortress of Solitude (`wonder`): "the palette is the place" (docs/places/fortress-of-solitude.md).
- Designed wonders built in code (Kaplan's Keep, the Stellar Cannon, the Sunken Foundry, Thanok, Olsyippius, delves)
  and the capitals: see #3632 for which of the code-built ones should follow.
