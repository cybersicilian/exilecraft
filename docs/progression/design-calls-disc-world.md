# Design calls: the disc world

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its file budget. The system is
[docs/worldgen.md](../worldgen.md) § "The world in rings".

## The sphere (Ian, 2026-12-01)

"World wrapping does need to be more cohesive and supportive of it being a sphere with radius 3,189, not a circle
with radius 10,000." 3,189 is half the Earth's radius (a block to 2 km); a great circle is 20,037 blocks. This
supersedes default 1 of the Boundary Seas below (the square torus).

Defaults applied (rule 10):

1. **The map is the sphere's azimuthal-equidistant projection round the Foundry**, the north pole, as `docs/globe.md`
   already read it. Distance from the Foundry is true; the rim at pi x 3,189 = **10,019** is the south pole.
2. **The wrap crosses the south pole.** Past the rim on any bearing you come back in on the opposite bearing, as far
   short of the rim as you went past it, keeping your heading on the map, which now points at the Foundry. No square,
   no corner seas; every bearing crosses at the same distance. A flat world can't be a true sphere near its south
   pole (the pole is a point, the rim a circle), so the crossing is a seam where two ships sailing side by side change
   sides, as ships on neighbouring meridians do at a real pole; it lies in open water, where nothing shows it.
3. **The Boundary Seas keep their 16 chunks, round the pole** (Ian's call, 2026-12-01: "Keep it at 9,763"). The
   land's circle moves in to 9,763 (the pole less 256); the coast falls over the 512 blocks inside that. The rings,
   the pregen and placement still reach `world_border` (10,000), which past 9,763 is sea. He chose this over keeping
   the land to 10,000, which would leave 19 blocks of guaranteed sea before the pole.
4. **The other dimensions scale from the sphere** (2 x 10,019 times their scale): the Undergarden 2,505, the Nether
   1,252, the Core 626 (`GlobeLayers.coreRadius()`, so the turn through the centre meets the Core's rim).
5. **The lower layers still don't wrap** (globe default f): their rims are rock, where a seam would show.
6. **Climate doesn't follow latitude.** The rings set climate by act; a cold south pole and a hot equator ring at
   5,009 would be a separate change.
   **Overridden** by Ian, 2026-12-11 (#3372, "Full latitude climate"), then set by him on 2026-12-13: latitude
   only tints. The rings still set climate by act; latitude leans the temperature by a third of a band at the most
   (weight 0.15, on in `rings/overworld.json`). See docs/globe.md § Climate by latitude.

## The Boundary Seas (Ian, 2026-12-01)

"Add a 16 border radius of ocean around the edge of the world that wraps around to the ocean on the other side so you
can circumnavigate. We'll call this area the Boundary Seas and it doesn't have to be perfectly circular as long as it
allows wrapping and the only region that's not circular is the boundary sea." Width: **16 chunks** (256 blocks at the
narrowest), chosen on a question card. This supersedes defaults 5 and 6 below for the overworld; the other dimensions
keep their discs, wind and all.

Defaults applied under that call (rule 10):

1. **The wrap is a square (a torus).** *(Superseded the same day by the sphere, above: the wrap crosses the south pole.)* The land is still the disc of radius 10,000; the sea fills out to the square of
   half-side 10,256, and crossing an edge brings you in at the opposite edge on the same line, still moving. A circle
   can't wrap onto itself without a mirror flip, so the square is the shape Ian allowed. Its corners are four wide
   seas (about 4,100 blocks across on the diagonals) joined by 256-block straits.
2. **The coast falls over 512 blocks.** Continentalness eases to deep ocean (-0.47) from 9,488 to the circle, so the
   land runs down to a real shore and no Tectonic island rises past it. Wired in code at level load (`SeaWiring`),
   not by overriding Tectonic's files, which could lose the load order.
3. **One biome, one region.** The water past the circle is the Boundary Seas biome (deep ocean's features, darker
   water) and every cell there is one named region, "the Boundary Seas", for discovery and the location line.
4. **Ocean structures may generate there** (shipwrecks, monuments, ruins), as in any deep ocean.
5. **Only players and what they ride wrap.** A boat or mount goes with its riders; dropped items, mobs and empty
   boats drift on into the open sea past the line. Vanilla's border stands 1,024 blocks past the wrap, never seen.
6. **Other dimensions scale from the land** (2 × 10,000), not from vanilla's now larger square.

## Ian's calls (2026-12-01)

Asked after "can we optimize details about the world since we know it is a finite scope? (radius 10,000)", answered
with four lines:

1. **"Ditch strongholds."** No strongholds generate: vanilla's set is switched off (a random spread at frequency 0, so
   the server no longer works out 128 ring positions with biome searches on every start) and YUNG's Better
   Strongholds is cut. The End portal moves to the **Sealed Gate**, the stronghold's planned rebuild.
2. **"Add some better distribution for mods structures."** Sets too sparse to stand reliably inside a finite disc
   get guaranteed, evenly spread placement (below).
3. **"I'd like you to use a disc, but move to a circular world builder."** The world is a disc everywhere: the void,
   the border, the edge's behaviour and the pregen, not a square with void corners.
4. **"Appropriately scale the other dimensions."** Each dimension's border is the overworld's scaled by its portal
   mapping, or by what its content needs; instanced dimensions get none.

## Defaults applied under those calls (rule 10)

1. **Three Sealed Gates, in the Hardlands** (5,400 to 7,800), where the stronghold's rebuild was always planned.
   Options were one (a single point of failure in multiplayer), three, or vanilla's nineteen inside the disc
   (an End portal every few thousand blocks undercuts the trek). Three keeps one within reach of any side.
2. **The gate is built now, its guardian later.** A ruined gatehouse over a newel stair to a vault: twelve frames
   round a lava well (each with an eye one time in ten, as vanilla's), the stronghold's corridor and library chests
   (so every item those tables and their injections carry keeps its source), the order's record, and one wall brick in
   twelve infested (silverfish keep a home). The frames still take eyes only after the Wither (Exile Frontier's hook);
   the guardian that was to replace that flag (Ian, 2026-11-29) is its own issue.
3. **Eyes of ender fly to the nearest Sealed Gate.** The `eye_of_ender_located` tag names it, and `LandmarkLocate`
   (a mixin on vanilla's structure search, which knows only rings and random spread) answers for landmark placement,
   so `/locate`, explorer maps and every landmark become findable as well.
4. **The disc is the circle inscribed in vanilla's border.** *(Overworld superseded: the land's radius is `world_border` and vanilla's square stands past the wrap.)* Vanilla's square stays as the backstop and the wall a
   client draws (in the void); every question vanilla asks the border answers for the circle (`DiscBorder`). So
   `/worldborder` still works, and the disc follows it. Options were a separate radius (two borders to keep in step)
   or a border mod (Chunky Border: another jar, enforcement by teleport, and vanilla's own checks still square).
5. **The edge is a wind, not a wall.** *(Overworld superseded by the Boundary Seas; other dimensions still.)* Past the circle a player is blown back toward the centre, harder the farther
   out, with a gust and its sound; a player who steps off the void edge is caught and set back on land. Diegetic, and
   no wall to draw. Border damage still applies to anyone who lingers.
6. **The edge is a true circle.** *(Superseded by the Boundary Seas: `VoidCut` is gone.)* In a chunk the edge runs through, the columns past it are emptied after the noise
   fill (`VoidCut`), not left as a staircase of whole chunks.
7. **The server's pregen is a circle round the Foundry** (radius 1,728, the same 37,000 chunks as the old square,
   worked from the centre out). The host's own world still has no pregen; that was a proposal Ian didn't take up.

8. **Each dimension's border** (`rings/dimensions.json`, each entry with its reason). Portal-mapped dimensions take
   their portal's mapping: the Nether 1,250, the Undergarden 2,500, the Aether, the Otherside and the biter
   dimension 10,000. Others take what their content needs, round their own origin: the End 4,000 (a 3,000-block band
   past the main island), the Quiet 1,000, public cyberspace 2,000, the Moon 2,500 as a square (its landings map onto
   the border square). Factory plots, Iron's pocket rooms, private cyberspace, Neo Vitae's rift dungeons, deep space
   and AE2's spatial storage put rooms far out, so they get no border; under the old unscaled square, factory plot 20
   and the second cyberspace owner were already past it.
9. **Twilight Forest maps 1:8, as the Nether.** It shipped at coordinate scale 0.125, so the forest was the
   overworld times 8 and every portal past 1,250 out landed on its edge. Now the overworld's disc maps onto 1,250 of
   the forest's 1,500, which holds all its progression. Portals linked in an older world keep their old pairs.
10. **Cosmonautics' "limit the world border?" prompt is pre-answered** in the shipped client config: its Yes resized
    the clicking player's border to 40,000.
11. **Sable's ship plots are left alone.** Sable keeps them some 20 million blocks out in every level and widens the
    border's answer there; the disc only narrows vanilla's own square, so its answer stands.

## Structure distribution

12. **Sparse mod structures get guaranteed, even placement** (`tools/worldgen/structure_spread.py`). A set expecting
    fewer than 8 placement attempts in the area it may stand in becomes landmark placement, its copies spread evenly
    by area and steered toward its biomes. Four today: Iron's citadel, the Nether devil and Nova's Nether structures
    (the Nether's disc is small), and the shrine tower. Most modded spacings give hundreds of attempts in the disc, so
    nothing else needed it; weighting by biome cover and thinning the densest sets is #1549.
13. **Biomes cross rings when something else seeds them** (Ian: "Biomes can cross rings too; it's just that they
    should be seeded according to biome"). The `rings_pass` tag (Alex's Caves' six cave biomes, stony shores, Spawn's
    islands) was in the data but never read; the ring source now passes those biomes as it passes oceans and caves,
    so their own seeding places them. Where Alex's Caves' biomes sit on the act ladder is #1550.
