# The Fortress of Solitude

Ian, 2026-12-17: "add somewhere (probably in ring 3) called the "Fortress of Solitude", which is a dark, ominous
floating fortress where the Lich Lord and his vampire lieutenants reign", "(which the malignance spreads out to
neighboring island)".

Status: the island, the fortress, its garrison and the malignance are built 2026-12-17 and compile; a GameTest
(`FortressGameTest`) checks the structure, the Malign Isle biome and its two biome modifiers are registered, that the
set places the one fortress over the Hardlands and that an island carrying the fortress starts there. **Nobody has
seen it in a world yet.** Its lord is the **Dread Lich** ([bosses/28-dread-lich.md](../bosses/28-dread-lich.md)), the
lich the pack already had, moved here from the Dread Land's Sepulchre on 2026-12-17 (Ian: "Can't you move the lich
boss we already have designed?"). A second lich invented for the fortress earlier that day was removed. The
lieutenants' moves are on stand-in effects and not yet played.

![plan](img/fortress-of-solitude-plan.png)

*A diagram drawn from the builder's numbers (ground plan, sanctum level, south face), not a picture from the game.*

### Offline pictures (2026-12-17)

Ian asked to see it without a boot. These are renders of the blocks the code lays, made outside the game: the real
`FortressOfSolitude`, `IslandShape` and `Taint` classes were compiled against small stand-ins for the game's classes and
run for one island seed, and the blocks were drawn with their own textures from the Vampirism and vanilla jars.

| Picture | What it shows |
|---|---|
| ![exterior](img/fortress-of-solitude-exterior.png) | The whole fortress on its island from the south-east, two islets, the Pale Court behind the spire |
| ![approach](img/fortress-of-solitude-approach.png) | From the causeway toward the gatehouse, between the two soul campfires |
| ![halls](img/fortress-of-solitude-halls.png) | Cut at four blocks over the floor: bailey, great hall and the three lieutenants' halls |
| ![sanctum](img/fortress-of-solitude-sanctum.png) | The keep cut at the sanctum: the dais, the throne and the two treasury chests |
| ![pale court](img/fortress-of-solitude-pale-court.png) | The Pale Court as laid out for the Dread Lich: nine grave lids, eight headstones, the rib bridge to the belfry |
| ![blight](img/fortress-of-solitude-blight.png) | Six plain meadow islands set 138 to 545 blocks out, after the malignance: wholly taken, 99%, half, 8%, clean, clean |

What is not as in game: the light is one plain sun with hard shadows, the background is a flat gradient chosen so
dark stone reads (Malign Isle's own sky and fog are near black), and there are no particles, mobs, falling ash or
biome tint. Thin blocks are drawn as simple boxes (bars, chains, fences, skulls, lanterns, plants, fire, chests,
stairs as half blocks); ladders are left out; Vampirism's three tombstones are a placeholder slab in cobbled dark
stone. The island columns, the Pale Court's layout and the blight's take are short transcriptions of
`SkyIslandPiece.column`, `PaleCourt.raise` and `MalignancePiece.take`, and the neighbouring islands are meadow
islands placed by hand at those distances, not a generated world. The seed is one of many; the fortress faces any of
four ways in a real world.

## Where it is

One per world, on a floating island in the Welkin over the **Hardlands** (ring 3, 5,400 to 7,800 blocks out; Acts 5
and 6). `/locate structure exile_wilderness:fortress_of_solitude` finds it. The Welkin lies over the overworld one to
one and its mobs take the level of the ring under them, so the island is ring 3 in every way that counts. The ring is
the right one: Vampirism's vampire forest and the Mother (Act 5) and the Dread Lich (Act 6) are all Hardlands, so the
vampires' lord sits above his own country. The fortress is level 470 to 540.

It needs Vampirism (the pack has it): every file that names a Vampirism block or mob carries a `mod_loaded`
condition, so without the mod there is no fortress rather than a broken one.

## The island

A `sky_island` like the others (`worldgen/structure/fortress_of_solitude.json`): radius 58 to 64, deep-keeled, five to
eight islets, no bridges. Its ground is Vampirism's cursed grass and cursed earth on dark stone, with vampire orchids
and cursed roots. It paints its own biome, **Malign Isle** (`exile_wilderness:malign_isle`): a dark violet sky and fog,
blood-dark water, falling ash, dead trees and tors from the vampire forest's set, blinding bats and ghosts, and
Vampirism's own vampires (the biome is in `#vampirism:has_faction/vampire` and `#c:is_spooky`).

The placement is a landmark ring (`worldgen/structure_set/fortress_of_solitude.json`), as Kaplan's keep is. The
fortress is certain: if the first island drawn has no level ground for it, the island is drawn again (up to 32
times; in 3,000 simulated worlds the worst case was 3 and none came out bare).

## The fortress

`world/island/FortressOfSolitude.java`, building kind `fortress_of_solitude`. Forty-one blocks square, 54 tall, of
Vampirism's dark stone bricks and tiles.

| Part | What it is |
|---|---|
| Approach | A causeway from the south edge between two soul campfires to the gatehouse; the portcullis hangs half-lowered |
| Outer works | A curtain wall with a parapet and wall-walk, four corner towers under witch-hat spires (ladders inside), a bailey of cursed earth with tombstones and skulls on stakes |
| The Confessor's chapel | West hall: pews, an altar, the Confessor and his guard |
| The Cupbearer's cellar | East hall: blood vats and casks, the Cupbearer and his guard |
| The Castellan's gaol | North hall: barred cells, the Castellan and his guard |
| The keep | Great hall at ground level with two elder vampires; a stair in the south-east corner to the sanctum |
| The sanctum | The throne on its dais and the two treasury chests |
| The belfry | Above the sanctum, open arches on four sides: the phylactery (crying obsidian) between four soul fires, under the great spire |

Each hall has its own chest (`chests/fortress_hall`); the treasury is `chests/fortress_treasury`. Both hold vampire
goods (pure blood, hearts, fangs, a vampire book) and coins, and no finished gear.

## Who holds it

- **The Dread Lich, Withered Conjurer**, who is the Lich Lord here (Act 6 side boss, levels 450 to 550, fought at
  500; all as he was). Verb: close the lid on him. He is called by pressing a lieutenant's Signet, or his own Sexton's
  Register from a Dread Land mausoleum, into the arm of the throne in the sanctum, which raises the Pale Court out
  past the belfry: climb the keep's ladder to the belfry and cross the rib bridge from its arch. The Register lets a
  party pass the halls by, so the lieutenants are a road and not a lock.
- **Three vampire lieutenants**, one per hall: **the Confessor**, **the Cupbearer** and **the Castellan**. Today each
  is a Vampirism vampire baron carrying his title, with one elder vampire and two vampires round him, and one move
  of his own. The Confessor kneels to mend his court, and a blow while he kneels breaks it. The Cupbearer's cup fills
  each time a player with nobody near is hurt; at three he drinks, unless a blow spills it. The Castellan rings the
  largest knot of players and holds whoever is still in it. Each always drops his Signet. They keep to their halls
  and take no part in the Lich's fight.

## The Pale Court

`boss/lichlord/PaleCourt` (Exile Frontier). The court was reshaped for the Dread Lich's fight, not his fight for the
court: a disc of pale tile 22 blocks out and 3 deep, 39 blocks north of the throne and 8 above it, with his nine
lidded graves three by three round the middle (8 apart, pits 2 deep, his own `GraveLidBlock`s), eight headstones two
high for cover, and a rib bridge three wide to the belfry's north arch. It is laid only in air, never takes a block
of the fortress, and stays once raised; a later call mends it. He stands up beside the central grave and his fight
runs as it does in the Sepulchre (leash 22, the lids, the dissolves). One difference from the Sepulchre: the court
has no walls, so a player can fall from it.

## The malignance

The island's blight reaches the islands round it (`world/island/Taint`, `Malignance`, `MalignancePiece`; the
`malignance` block in the island's JSON).

- **Reach:** every sky island whose centre is within **160** blocks of the fortress is wholly taken; from there the
  blight thins to nothing at **448** blocks. Past that no island is touched. Both figures are data.
- **What it does:** a tainted island's grass, soil and stone turn to cursed grass, cursed earth and dark stone in
  blots, deeper the nearer the fortress (1 to 6 blocks down), and its wild plants die off the blots. An island at
  half strength or more is also painted Malign Isle, so it gets the dark sky, the dead growth and the vampires.
- **How it is bounded:** it is decided once, when an island generates, from the world seed and the island's distance
  to the fortress, and is saved with the island. Nothing ticks and nothing spreads in play, so it costs nothing and
  cannot run away. It changes only the island's own ground, never a building, a chest or a player's block.
- **Also below:** the overworld's minor sky islands use the same structure type, so one that floats within reach
  under the fortress is tainted too. That reads well (the shadow falls on the land below) but was not asked for; it
  is a one-line change to stop.

## Owed

No GitHub issues were filed for these yet (the repository is public; they wait on Ian's word):

1. **Look at it in a world.** Fly to the fortress (`/locate structure exile_wilderness:fortress_of_solitude` in the
   Welkin), check it stands whole on its island, the garrison does not burn at dawn (they are all indoors as a
   hedge), a neighbouring island shows the blight, and the rib bridge meets the belfry's north arch.
2. **Play the fight on the Pale Court:** the Dread Lich has not been fought there (or booted since the move). Check
   he reads the court's nine lids, and decide whether the open rim wants a parapet.
3. **Art:** the throne, pale tile, court rib and the three Signets use vanilla textures; the lieutenants' moves use
   vanilla particles and sounds.
4. **A GameTest** that the throne raises the court and he adopts its nine graves.

## Choices Ian may want to change

Recorded in [DESIGN-CALLS.md](../progression/DESIGN-CALLS.md) (2026-12-17). In short: in the Welkin over ring 3
rather than low over the overworld; one per world; three lieutenants with those titles; the blight fixed at
generation rather than creeping in play; it does not lift when the Lich dies. From the move (2026-12-17): the
Sepulchre no longer generates; the Sexton's Register also works at the throne; the lieutenants do not join his fight;
the prisoners' gibbets went with the invented Lich Lord, since they only served his lever.
