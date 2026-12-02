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
