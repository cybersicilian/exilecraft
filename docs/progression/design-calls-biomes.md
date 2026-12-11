# Design calls: biome expansion

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its file budget. The design is
[docs/biome-expansion.md](../biome-expansion.md), epic #1648.

## Ian's calls (2026-12-01, question cards)

He opened with "Only 24 biomes ain't a lot" and "I want to maximize the amount of content we'll see in the game while
still preserving expansiveness and immersiveness".

1. **Variety: share slots by ecoregion** (the recommended option). Each climate slot is shared among the ring's
   biomes that fit it, one per patch of about a kilometre, so a named region reads as one kind of country. Not
   chosen: per 320-block cell (more variety per walk, weaker regional identity), and leaving the climate map alone.
2. **Source: our own, big catalogue** (the recommended option). Build the ten drafted biomes plus about 30 more,
   each with one verb and at most one block family, joined through slot sharing rather than TerraBlender slots. Not
   chosen: adding a biome mod (Regions Unexplored, Nature's Spirit), and only the ten drafted.
3. **Seas: both** (not the recommended "keep the sea, fill it"): somewhat less sea, and fill what is left with sea
   and coast biomes of our own.
4. **Density: all four levers.** More microbiomes, sub-biomes inside biomes, cave biomes by depth, and altitude bands.

## Defaults applied (rule 10)

1. **Measured, not counted.** Variety is the effective number of land biomes per ring, exp(Shannon), read from a
   world-map export by `tools/worldgen/biome_audit.py`. The targets (`tools/worldgen/biome_targets.json`):
   - effective: Wake 18, Settling 30, Frontier 40, Hardlands 45, Outlands 45;
   - commonest biome at most 15% of the Wake's land and 10 to 12% of the others';
   - no ghosts (a listed biome under 0.25% of its ring's land);
   - patch width at least 300 blocks (the expansiveness guard, 320 today);
   - sea and coast 55 to 62% of the ball (68% today).
2. **Sharing settings:** ecoregions of 640 blocks (two ring cells). The reach is 0.45, the swap fit already in use,
   so a sharer never reads more wrong than a swap does. Up to 6 biomes share a slot. All three are data
   (`slot_sharing`), tuned by the audit after a boot.
3. **Own slots:** sub-biomes that are small by nature keep their slot and take no other's: Blooming Nature's forest
   edge, flower and golden glades and oasis; Terralith's two oases and two clearings. So do showpieces with one site
   per patch, the Scintillant Sands (one ziggurat each) and the Verdigris Wilds.
4. **Like:** our crowded-out biomes read their reference's sampled ground: Sedgemere like swamp, Chalk Downs like
   plains, Hazel Coppice like forest, the redwood grove like old growth spruce taiga. Every new biome gets a row.
5. **Swaps by ecoregion:** a later ring's biome is now replaced per ecoregion rather than per cell, for the same
   coherence.
6. **Sea:** the sea is lowered through the continents' offset in the sphere work (#1614), not by a new mechanism;
   the Boundary Seas are unchanged. Sea and coast biomes share slots across all rings, since nothing at sea is gated
   by act.
7. **New biomes are palette-only.** They are registered at an unreachable point in Exile Wilderness's TerraBlender
   region, so they are possible biomes but placed only by sharing.
8. **Catalogue size:** 17 new land biomes, 9 sea and coast, 3 altitude bands, 4 cave biomes (plus Terralith's
   eleven placed by surface climate), 6 sub-biomes and 18 more microbiomes (30 in all), with the ten drafted first.
9. **Trees:** a Dynamic Trees species counts as a biome's one block family (the Cork Dehesa's cork oak). Otherwise
   the catalogue reuses the pack's trees.
10. **The ten's ground (#1659):** each shares the ground its design reads as, among the grounds its ring's land
    actually has (call 17): Blackmoss Fen swamp, Heathmoor windswept hills, Fogwood taiga, Banded Scarps and the
    Stormglass Erg savanna plateau, Saltcrust Flats and Tusk Steppe Terralith's steppe (cold and dry, so the Steppe
    gets frozen ground without snow at its own temperature), Sinkwater Karst jungle, Smokewater Hollows taiga,
    Stonewood Barrens wooded badlands (the high plateau). All are land, not mountain.
11. **Heather is Prismheath.** The built dye plant is a heather tuft homed in Heathmoor, so a second heather block
    would repeat it (rule 1). Heathmoor's purple comes from allium and lilac; heather honey, if wanted, is a bee
    variety keyed to Prismheath (genomics), not a new plant.
12. **Sphagnum is cut.** Its one verb was the First Aid bandage's dressing, and First Aid's bandage is cut (the pack's
    bandage is Exile Core's, paper and string). The fen's mats are moss blocks.
13. **Salt:** the flats' "rock salt" is Expanded Delight's salt ore (already the pack's first salt, #169), under a
    crust; the crust is new (its own block, waiting on art), and calcite stands in for it, grinding to Exile Core's
    rock salt as a salt lick's does. One salt still: every salt item ends in ChemLib's sodium chloride.
14. **Fulgurite is Immersive Weathering's**, which forms where lightning strikes sand (one mod per job). The Erg's
    part is more lightning, not a block.
15. **No coal seam.** The Scarps' dark band is deepslate and tuff: ore placement stays exile-ores' (its coal row).
    Limestone is Create's (Quark's limestone is off); jasper and shale are Quark's.
16. **Material guarantees.** Saltcrust Flats joins the Frontier ring's `guaranteed` list with its salt crust (#1710),
    and Blackmoss Fen the Settling ring's with its peat (#1708): only then does each gate a material found nowhere else.

17. **Reach before the label (#1659, 2026-12-02).** The 2 Dec globe export of the Frontier and Hardlands rings has
    almost no desert, badlands or snowy taiga land, so the first `like` rows (desert, badlands, snowy taiga) left
    Saltcrust, the Erg and Smokewater at 0.1 to 0.15% of their rings, under the 0.25% ghost line.
    `tools/worldgen/slot_sharing.py --sweep` ranked every ground the ring has; the rows above are the best that still
    read right. Three biome climates moved toward their ground: Saltcrust Flats 1.8 to 0.8 (a cool high salt pan, now
    `c:is_temperate`, still rainless), the Erg 2.0 to 1.2 (still hot and rainless), Smokewater Hollows 0.0 to 0.2 (the
    hollows are where the snow melts back; the land around stays snowy). Estimated shares: Saltcrust 2.7%, Smokewater
    1.4%, the Erg 0.45%, the Scarps 0.32%. The export after a boot decides; if the Scarps or the Erg still read as
    ghosts, the next lever is more arid land in the Frontier ring, not another `like` row.

18. **Peat's follow-ups (#1806, 2026-12-09).** Cold-smoking is peat as a smoking material in Let's Do Smoker's own
    modifier table (`exile_wilderness:smoking/peat`, the table its woods are in, so no second fuel table): the longest
    smoke (2400 ticks) and the most saturation and nutrition of any material, its one verb at the smoker. Jet is a
    rockhounding specimen, `exile_core:rough_jet`, found by digging the fen's peat by hand with a shovel (1%, 40
    Mining XP the first time); the specimen table gained a `dig` field for it (default the pick). Placed peat rolls
    again, as placed stone does for every specimen. Cut as too much (lean): the drying-rack step and the brushed
    Settler relic in a peat face.

19. **Altitude bands (#1668, 2026-12-09).** A band goes by the column's own biome's base temperature (no second
    climate sample per quart): treeline y 130 at 0.0 or colder, y 170 at 0.8 or warmer. Bands are not ring-gated: any
    ring's mountains reach them. They are palette-only and `own_slot`, so only height places them. Krummholz's juniper
    is the frost wild garden (where Pam's juniper berries are foraged), thicker there, rather than a new block; the
    alpine herbs are Alpine Whispers' snow gentian and Christmas rose. Left for later: the scree run, snowmelt water and
    the herbs as alchemy reagents.

20. **The Wake and Settling's eight (#1661, 2026-12-11).** Each reuses the pack before adding a block (rule 1):
    - **Loess is Immersive Weathering's silt** (as fulgurite is its own, call 14); no new block. Its silty farmland
      is the rich soil.
    - **Hay needs no new verb.** The meads give tall grass, and Farmer's Delight's knife and Tinkers' scythe already
      cut grass to straw.
    - **Hedgerows are Quark's hedges** in a new landform shape, `hedge` (a field's four sides along the ground, a
      gateway in each, neighbours joined after placing, since worldgen makes no shape updates). The haws are Fruits
      Delight's hawberry trees standing in the hedges; there are no sloes, so the dark oak hedge stands for blackthorn.
    - **Orchard fruit** is Dynamic Trees' apple oak, pear and plum, so no static trees.
    - **Gorse Common shares Terralith's steppe**, not cold shrubland: cold shrubland snows (temperature 0.14), so a
      gorse common that rains never matched it (ClimateMatch's snow break). On steppe at 0.4 it estimates 5.2% of the
      Settling.
    - **Three blocks are their own issues**, with stand-ins until they land: gorse (#3266; azalea and dandelion for now),
      the resin tap (#3267; first check whether the rubber tapper can take pines) and oak galls (#3268, an item).

21. **The far rings' nine (#1663, 2026-12-11).** The same rule: the pack before a new block (rule 1).
    - **Grounds by reach.** `slot_sharing.py --sweep` on the 2 Dec globe export put the design's grounds at or
      under the 0.25% ghost line: desert (0.04%), snowy plains, snowy taiga and wintry lowlands (0.10 to 0.16%), and
      savanna and ashen savanna are not in the Frontier and Outlands rings at all. The Termite Savanna takes Blooming
      Nature's baobab savanna (0.42%), the Cactus Forest savanna plateau (0.34%), Titan's Rest arid highlands (2.3%).
      As with Smokewater Hollows (call 17), the three Hardlands biomes move to 0.2, cold and rainy rather than snowy:
      Polygon Tundra on steppe (0.72%, frozen ground without snow, like the Tusk Steppe), Lichen Woodland and the
      Outwash Plain on taiga (0.68% and 1.4%). They keep the cold tags, not `c:is_snowy`.
    - **The pack's blocks are the new blocks.** The termite mound is Wilder Nature's (its termites work it), crowning
      terracotta cathedrals; the saguaro is Dynamic Trees Plus'; prickly pear is Blooming Nature's, so cochineal
      (#1533) has its place; permafrost is Immersive Weathering's, and Fossils Legacy's permafrost ore (frozen remains)
      now generates in the Polygon Tundra as well as the Tusk Steppe; Titan's bones are vanilla bone block.
    - **Landforms, no new shapes.** Tepuis are `column` stands of sandstone capped with moss (a real tepui is a
      mountain; a palette-only biome cannot raise one, so its tops are the stands); lava skylights are `shaft`s with
      lava at the foot; femurs are `log`s of bone block. Three new named sites: tepui, lava skylight, titan's bones.
    - **Gem pebbles now only for topaz.** Alexandrite, kunzite and black opal are not gems yet (#1509), so a row for
      them would point at nothing; the Outwash Plain gives Imperial Topaz (Apotheosis royalty) pebbles to a shovel,
      and the rest wait (#3272), with the open question of placed bone blocks rolling for black opal.
    - **Still to come**, each its own issue: cork oak (#3269), reindeer lichen (#3270), rock flour (#3271), the tar pits
      (#3273), termite clay as the best kiln lining (#3274), tepui endemics (#3275).

## The natural world, eleven additions (Ian, 2026-12-02)

Ian asked what flora, fauna and minerals could still "beautify and expand the natural world nicely", was shown eleven
gaps counted from the Systema, Herbarium and Lapidary, and said "Write up all 11". Each is an issue, not started:
country rock by region (#1775), woodland mushrooms (#1776), songbirds and waders (#1777), singing insects (#1778),
salamanders and tree frogs (#1779), seasonal migrants (#1780), seasonal bloom (#1781), Barrier Reef (#1782), rock
landforms (#1783), dawn mist and rainbows (#1784), moss on the shaded side (#1785).

Defaults applied (rule 10): country rock starts with a spike (generation cost, the seam with old land) and adds no
stone; migrants are spawn weights and drawn flocks, never pathfinding; seasonal bloom, mist and rainbows are client
only; flowers, butterflies, gems and big mammals are full and get no more.

**Seasons differ by hemisphere** (Ian, 2026-12-02: "It is intended that seasons do differ by hemisphere"). Only the sun
does so today; #1786 brings the temperature, snow, crops and wildfire along, and whatever reads a season (#1776, #1780,
#1781) reads the local one. He also said to fan the eleven out.
