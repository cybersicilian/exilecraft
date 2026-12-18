# The Fortress of Solitude

Ian, 2026-12-17: "add somewhere (probably in ring 3) called the "Fortress of Solitude", which is a dark, ominous
floating fortress where the Lich Lord and his vampire lieutenants reign", "(which the malignance spreads out to
neighboring island)".

Status: the island, the fortress, its garrison and the malignance are built 2026-12-17 and compile; a GameTest
(`FortressGameTest`) checks the structure, the Malign Isle biome and its two biome modifiers are registered, that the
set places the one fortress over the Hardlands and that an island carrying the fortress starts there. **Nobody has
seen it in a world yet.** The Lich Lord's fight and his lieutenants' moves are built on stand-in art and not yet
played ([bosses/33-lich-lord.md](../bosses/33-lich-lord.md) § What is built).

![plan](img/fortress-of-solitude-plan.png)

*A diagram drawn from the builder's numbers (ground plan, sanctum level, south face), not a picture from the game.*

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

- **The Lich Lord, Unmourned King** (Act 6 side boss, level 520). Verb: never stand alone. He is called by pressing a
  lieutenant's Signet into the arm of the throne in the sanctum, which raises the Pale Court out past the belfry: climb
  the keep's ladder to the belfry and cross the rib bridge from its arch.
- **Three vampire lieutenants**, one per hall: **the Confessor**, **the Cupbearer** and **the Castellan**. Today each
  is a Vampirism vampire baron carrying his title, with one elder vampire and two vampires round him, and one move
  of his own. The Confessor kneels to mend his court, and a blow while he kneels breaks it. The Cupbearer's cup fills
  each time a player with nobody near is hurt; at three he drinks, unless a blow spills it. The Castellan rings the
  largest knot of players and holds whoever is still in it. Each always drops his Signet. A lieutenant left alive
  joins the Lich Lord's second phase, so clearing the halls first is a choice and not a lock (soft gate), though one
  Signet is needed to call him.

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
2. **Play the fight** and tune it: nothing in it has been fought ([33-lich-lord.md](../bosses/33-lich-lord.md)).
3. **Art and sound:** the list in his plan (§ What is built). Nothing here has art of its own yet.
4. **Exile Tinkers:** Kithbone as a plating material with Kinship, and the Forsaken modifier for Dissonant.
5. **GameTests for the fight** (Kept and Alone by every lens, the Lance's one re-aim, Unanswered, the Solitude).

## Choices Ian may want to change

Recorded in [DESIGN-CALLS.md](../progression/DESIGN-CALLS.md) (2026-12-17). In short: in the Welkin over ring 3
rather than low over the overworld; one per world; three lieutenants with those titles; the blight fixed at
generation rather than creeping in play; it does not lift when the Lich Lord dies (open question in his plan).
