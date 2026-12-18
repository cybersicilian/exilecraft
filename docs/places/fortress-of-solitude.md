# The Fortress of Solitude

Ian, 2026-12-17: "add somewhere (probably in ring 3) called the "Fortress of Solitude", which is a dark, ominous
floating fortress where the Lich Lord and his vampire lieutenants reign", "(which the malignance spreads out to
neighboring island)".

Status: the island, the fortress, its garrison and the malignance were built 2026-12-17. The same day Ian asked for
"some wayworks shit going on, and other good structure aesthetics", and of the retired work: "we do like the
prisoner's gibbets, etc. too - ditch shit and improve shit". Then: "The fortress itself should pretty much occupy the entire island". So the
fortress is now **compiled by Wayworks**, **it is the island** (an outer curtain at the rim, on its own rock), the
Pale Court is rebuilt in the fortress's materials on piers inside the walls, and the gibbets and their prisoners are
back. It compiles and its
unit tests pass; `FortressGameTest` (registration and placement) has not been run since. **Nobody has seen it in a
world yet.** Its lord is the **Dread Lich** ([bosses/28-dread-lich.md](../bosses/28-dread-lich.md)), the lich the
pack already had, moved here from the Dread Land's Sepulchre (Ian: "Can't you move the lich boss we already have
designed?"). The lieutenants' moves are on stand-in effects and not yet played. On 2026-12-18 each lieutenant got
**a castle of his own on an islet, joined by a sky bridge** (Ian: "each vampire lord in the fortress should have a
smaller castle connected by a sky bridge to the main fortress and be a "mini boss area""): see
[The lieutenants' castles](#the-lieutenants-castles-2026-12-18). That work compiles and its unit tests pass; it has
not been booted.

### Offline pictures (2026-12-17)

Ian asked to see it without a boot. These are renders of the blocks the code lays, made outside the game: the real
`FortressOfSolitude`, `IslandShape` and `Taint` classes were compiled against small stand-ins for the game's classes and
run for one island seed, over the same compiled site the mod ships, and the blocks were drawn with their own textures
from the Vampirism, Chipped and vanilla jars.

![before and after](img/fortress-of-solitude-before-after.png)

*Left: the fortress before 2026-12-18, finial at 51. Right: the keep raised to seven storeys, finial at 66, with pinnacled buttresses, taller tower hats and barbed coping on the curtain.*

| Picture | What it shows |
|---|---|
| ![exterior](img/fortress-of-solitude-exterior.png) | The whole island from the south-east: outer curtain at the rim, inner ward, keep, the Pale Court on its piers |
| ![approach](img/fortress-of-solitude-approach.png) | Inside the outer gate, toward the inner gatehouse |
| ![halls](img/fortress-of-solitude-halls.png) | Cut at three blocks over the floor: the whole footprint, both wards, the three ranges, the graveyards, the court's piers |
| ![great hall](img/fortress-of-solitude-great-hall.png) | The keep's great hall, cut open: the long table and its benches, the chequered floor |
| ![chapel](img/fortress-of-solitude-chapel.png) | The Confessor's range: quarters (coffin, desk, shelves) and the chapel (pews, altar, chequered floor) |
| ![cellar](img/fortress-of-solitude-cellar.png) | The Cupbearer's range: the store and the cellar, varnished casks two high, the bar, the table |
| ![gaol](img/fortress-of-solitude-gaol.png) | The Castellan's range: quarters, the walk of barred cells, the guardroom |
| ![library](img/fortress-of-solitude-library.png) | The keep's library |
| ![crypt](img/fortress-of-solitude-crypt.png) | The keep's crypt: coffins, urns, tombs |
| ![sanctum](img/fortress-of-solitude-sanctum.png) | The keep cut at the sanctum: the dais, the throne between two candelabra, the two treasury chests |
| ![pale court](img/fortress-of-solitude-pale-court.png) | The Pale Court from the north-east: nine grave lids, eight headstones, the parapet, four gallows, the bridge to the belfry |
| ![rock](img/fortress-of-solitude-rock.png) | From below: the walls stand on the fortress's own rock, the island's keel under it |
| ![guardroom](img/fortress-of-solitude-keep-guardroom.png) | The keep's new guardroom storey |
| ![study](img/fortress-of-solitude-keep-study.png) | The keep's new study storey |
| ![section](img/fortress-of-solitude-section.png) | A drawn cut along the island's middle: keep, both gates, the three levels of the labyrinth in the rock |
| ![level 1](img/fortress-of-solitude-labyrinth-level-1.png) | Plan of the Undercroft (labyrinth 0 of 4), labelled: the five ways down, chambers, marks |
| ![level 2](img/fortress-of-solitude-labyrinth-level-2.png) | Plan of the Catacombs |
| ![level 3](img/fortress-of-solitude-labyrinth-level-3.png) | Plan of the Reliquary level |
| ![passages](img/fortress-of-solitude-labyrinth-passages.png) | The Undercroft's north passages cut open, round the stair from the bone floor |
| ![deep cells](img/fortress-of-solitude-labyrinth-deep-cells.png) | The deep cells and their two pits |
| ![wine vaults](img/fortress-of-solitude-labyrinth-wine-vaults.png) | The wine vaults under the Cupbearer's cellar |
| ![reliquary](img/fortress-of-solitude-labyrinth-reliquary.png) | The reliquary: two chests, its knights' posts |
| ![defences](img/fortress-of-solitude-defences.png) | Plan of the defences: archers, bat roosts, dart traps, barbed coping, spikes |
| ![isle core](img/fortress-of-solitude-isle-core.png) | A wholly taken island: snags, orchids, roots, a graveyard, bone piles, shrines |
| ![isle half](img/fortress-of-solitude-isle-half.png) | An island at half strength |
| ![isle fringe](img/fortress-of-solitude-isle-fringe.png) | An island at the fringe: dead brush on the few blots |
| ![blight](img/fortress-of-solitude-blight.png) | Six plain meadow islands set 138 to 545 blocks out, after the malignance: wholly taken, 99%, half, 8%, clean, clean |

What is not as in game: the light is one plain sun with hard shadows, the background is a flat gradient chosen so
dark stone reads (Malign Isle's own sky and fog are near black), and there are no particles, mobs, falling ash or
biome tint. Stairs, slabs, panes, bars and doors have their shapes; walls, fences, chains, skulls, lanterns, plants,
fire and chests are simple boxes; Vampirism's three tombstones are a placeholder slab. The throne, the chests
and the gibbets are plain boxes in a stand-in texture. Chipped's blocks wear their own textures. The furniture
(Handcrafted's, Supplementaries', Vampirism's coffins, candelabra and chandeliers, and every other decoration
mod's piece, which wears a near vanilla texture chosen by its name) is drawn as boxes of roughly its
shape in a plain texture, not its models: a table is a top on a leg, a coffin a low black box, a sconce a small
light on the wall. The pack's rewrites of vanilla work blocks and loot holds are
not applied. The island columns, the Pale Court and the blight's take are short transcriptions of
`SkyIslandPiece.column`, `PaleCourt.raise` and `MalignancePiece.take`, and the neighbouring islands are meadow islands
placed by hand at those distances, not a generated world. The seed is one of many; the fortress faces any of four
ways in a real world.

## Where it is

One per world, on a floating island in the Welkin over the **Hardlands** (ring 3, 5,400 to 7,800 blocks out; Acts 5
and 6). `/locate structure exile_wilderness:fortress_of_solitude` finds it. The Welkin lies over the overworld one to
one and its mobs take the level of the ring under them, so the island is ring 3 in every way that counts. The ring is
the right one: Vampirism's vampire forest and the Mother (Act 5) and the Dread Lich (Act 6) are all Hardlands, so the
vampires' lord sits above his own country. The fortress is level 470 to 540.

It needs Vampirism (the pack has it): every file that names a Vampirism block or mob carries a `mod_loaded`
condition, so without the mod there is no fortress rather than a broken one.

## The island

**The fortress is the island** (Ian: "The fortress itself should pretty much occupy the entire island"). A
`sky_island` like the others (`worldgen/structure/fortress_of_solitude.json`), but small: radius 38 to 41, where the
outer curtain's corners are 54 from the middle. The building's siting is `CROWN` (`IslandBuilding.Siting`): it stands
at the island's middle, the whole top is levelled under it, and it always fits, so the placement asks nothing of the
island's shape. Where the island's rock stops short of a wall the fortress lays its own under every floor block, 7
deep at the rim and up to 31 under the middle (`FortressOfSolitude.build`), so every wall rises from rock and the
island's own keel hangs under that. Over 2,000 simulated islands at radius 40, on average 0.05% of the island's ground
lay outside the curtain (worst 3%). No islets: they would have floated inside the walls.

The rock is Vampirism's dark stone; the island paints its own biome, **Malign Isle** (`exile_wilderness:malign_isle`):
a dark violet sky and fog, blood-dark water, falling ash, dead trees and tors from the vampire forest's set, blinding
bats and ghosts, and Vampirism's own vampires (the biome is in `#vampirism:has_faction/vampire` and `#c:is_spooky`).
The malignance is unchanged: it is measured from the island's middle.

The placement is a landmark ring (`worldgen/structure_set/fortress_of_solitude.json`), as Kaplan's keep is.

## The fortress

**Wayworks compiles it** ([wayworks.md](../wayworks.md)): `site_fortress.py` in the Wayworks checkout writes
`structure/wayworks/fortress_of_solitude.nbt` and its marks, `wayworks/fortress_of_solitude.json`
(`python site_fortress.py --exilecraft ../exilecraft`). `world/island/FortressOfSolitude.java`, building kind
`fortress_of_solitude`, lays that template through the island's `Placer` (`world/landmark/SiteTemplate`, which any
hand builder can use for a compiled place) and then puts down what is the pack's own, each at its mark. It is 117
blocks across and 67 tall (it was 51: the keep and spire were raised on 2026-12-18, see below). The inner ward stands 16 blocks south of the island's middle, so the Pale Court has the
north of the island.

**The Court tradition.** The fort and tower compilers run in the `hollow` tradition (old, martial masonry) and are
re-dressed in one palette: Vampirism's dark stone bricks for walls, tuff brick for piers, quoins and buttresses,
purple stone brick for string courses, purple stone tile for every roof, bone for merlon caps and finials, cobbled
deepslate at the foot. Wear is cracked, bloody and cobbled dark stone. No plain glass: the chapel's lights are red
stained panes and every other opening is barred. Nothing grows: moss and vines are stripped.

**Chipped, and the furniture** (Ian, 2026-12-17: "also used chipepd blocks, furniture blocks, etc."). Vampirism's stone
has no Chipped family, so Chipped's cuts go on the vanilla stone the court already wears (`fortress_rooms.cut`):

| Where | Chipped's cut |
|---|---|
| Piers, towers, buttresses (tuff brick) | massive tuff bricks for the two foot courses; cracked and small tuff bricks scattered above |
| The Pale Court's eight piers | tuff pillar shafts between ornate tuff pillar bands |
| Merlon caps, finials, the ossuary (bone) | cracked and fractured bone |
| The ways (gravel) | rough and dusty gravel |
| Great hall, chapel and sanctum floors | chequered deepslate tiles |
| Upper floors (dark oak) | double herringbone dark oak planks |
| Patched masonry in the curtains | weathered deepslate, inlaid deepslate |
| Windows | large-diamond leaded red panes in the chapel; thorned bars elsewhere; sturdy bars on the cells |
| Shelves, webs, lamps, casks | dusty, webbed and ancient bookshelves; dense and hanging cobwebs; iron-bowl soul lanterns; varnished barrels |
| The sanctum | runic carved deepslate plinths under the throne's candelabra |

The roofs and walls stay Vampirism's purple tile and dark stone brick: the palette is the place. Obsidian's and
blackstone's Chipped families would suit it and were left out, so the fortress is not a quarry of either.

Rooms are furnished twice: by Wayworks' room network (tables, chairs, shelves, rugs, altars, tombs, lamps), then by
`fortress_rooms.appoint`, which adds what makes each room read as what it is, through the room's own walkability check:

| Room | Added |
|---|---|
| Great hall | A long table with a dining bench either side and goblets on it, cupboards, soul sconces, a chandelier |
| Library | A desk and chair with a candle holder, candelabra, sconces |
| Crypt | Black coffins, urns, candelabra |
| Sanctum | A candelabrum either side of the throne on a carved plinth, sconces, a chandelier |
| Confessor's chapel | Pews facing the altar either side of the aisle, candelabra, sconces, a chandelier |
| Confessor's and Castellan's quarters | A coffin, a desk and chair, a cupboard, wall shelves, a candelabrum |
| Cupbearer's cellar | Varnished casks two high along the walls, a bar of counters with jars on it, a table and benches, sconces |
| Cellar store | More casks, wide pots, jars |
| Guardroom | A table and benches, a cupboard, a cage, sconces |
| The walk of cells | Sconces |

Every bed is a black coffin. The outer towers are dressed: three keep a purple hat, one has lost its head, and the
rest burn a soul fire on the deck (none wears a hat where the Pale Court's deck comes).

**Mods and fallbacks.** Handcrafted (benches, dining benches, tables, chairs, desks, cupboards, counters, shelves, wide
pots), Supplementaries (soul wall sconces, urns, jars, goblets, a cage, candle holders), Vampirism (coffins,
candelabra, chandeliers) and Chipped (above). The structure already needs Vampirism. For the other three the marks
file carries `fallbacks`, a vanilla stand-in for each block (a bench is a dark oak stair, a sconce a soul wall torch, a
Chipped cut the block it is a cut of), and `SiteTemplate` lays the stand-in where the mod is absent. Not used: Macaw's
furniture, DecoCraft and Design n' Decor (modern or out of period for a court this old), Let's Do furniture, Dusty
Decorations, Create Deco, Quark. Wayworks' own lists of pieces are in `furnishings.py` (`piece` and `stand_ins`).

| Part | Built by | What it is |
|---|---|---|
| Outer curtain | Wayworks' fort compiler, on a twelve-sided outline | Walls seven high with a wall-walk at the island's rim, a tower at each corner, the outer gate to the south with a soul fire either side |
| Outer ward | `site_fortress.ward` | A gravel walk under the wall, a graveyard east and west under Vampirism's tombstones, two dead outbuildings by the gate, scree at every wall's foot |
| The court's ward | `site_fortress.ward` | North of the inner ward: eight piers 17 high in a ring, their heads just under the deck the throne raises, and an ossuary floor of bone and skulls between them |
| Inner curtain and gatehouse | Wayworks' fort compiler | Walls seven high with a wall-walk, machicolations and bone-capped merlons, a twin-towered gatehouse on the south side, a scree of cobble and gravel at the foot |
| Inner corner towers | fort compiler, then `spire` and `fallen` | Three under purple witch's hats on piers; the north-west one has lost its head |
| The keep | Wayworks' tower compiler (`Donjon`) | An octagon seven out with buttresses and a battered foot, five storeys by a stair turret: great hall, guard room, library, crypt, then the sanctum; over it a belfry with an open gallery and a steep octagonal spire with four lucarnes |
| The Confessor's chapel | a written floor plan, the town home compiler | West range against the curtain: a nave, a study and a shrine, furnished |
| The Cupbearer's cellar | the same | East range: a cellar hall and a store of casks |
| The Castellan's gaol | the same, and the dungeon compiler's gaol | North range: a guard hall, a study, and a walk of barred cells |
| The inner yard | `site_fortress.build` | Gravel ways on cursed earth, a well, a dead stable (the abandonment pass), a cart, graves under Vampirism's tombstones, soul campfires by the way in, four gallows |
| The sanctum | `Donjon.sanctum` | A dais of purple brick across the north end, the throne against the wall under a wither skull, the treasury either side |
| The belfry | `Donjon._belfry` | The phylactery (crying obsidian on a chiselled plinth) between four soul fires; its north side is open for the Pale Court's bridge |

**Still placed by hand, and why** (the marks): the throne (Exile Frontier's block, and its facing decides where the
court rises), the two treasury chests and the three range chests (each needs its loot table), the garrison (creatures
are not template blocks here), and the eight gibbets (Exile Frontier's block). The Pale Court is not Wayworks at
all: it is raised in play by the throne, and its measures are the fight's.

Each lieutenant's chest (`chests/fortress_chapel`, `fortress_feast_hall`, `fortress_gaol`, each with its
lieutenant's book over `chests/fortress_hall`) now stands in his castle, and his old range keeps a plain cache; the treasury is `chests/fortress_treasury`. They hold vampire goods
(pure blood, hearts, fangs, a vampire book) and coins, and no finished gear.

## The raised keep (2026-12-18)

The coordinator read Ian's "and yes" as yes to a taller keep; the session that built this did not see the question.
The keep has seven storeys (great hall, stair hall, guardroom, library, study, crypt, sanctum) where it had five,
and its spire is four times its radius high. The finial is at 66 over the yard (was 50); the throne stands at local
height 26 (was 18) and the phylactery at 30. The inner ward's corner towers wear hats of 15 (were 10), so the
silhouette steps up from the outer towers to the inner ones to the keep. Four pinnacled buttresses stand at the
keep's diagonals. The Pale Court's piers rise with the throne's floor, and the rib bridge still meets the belfry.

## The labyrinth (2026-12-18; Ian: "I'd like it to have a labyrinthine basement")

Three levels of maze in the island's own rock, compiled by Wayworks with the fortress (`fortress_labyrinth.py`,
`site_fortress.under`) and laid as a second template under it. A world gets one of **four** labyrinths, chosen from
its seed and the island's (`FortressOfSolitude.labyrinth`), so two worlds seldom share one and a world always has
the same. The island now has rock under the whole fortress to 50 blocks from its middle (`Placer.underpin`, a keel
that tapers outward), so no gallery opens to the sky. Nothing in it ticks.

| Level | Floor | Reach | Size (labyrinth 0) | What is there |
|---|---|---|---|---|
| The Undercroft | 6 under the yard | 41 blocks about the middle | 212 junctions | deep cells (two pits), cistern, wine vaults, ossuary, guardroom |
| The Catacombs | 12 | 33 | 136 | the Sluice, bone chapel, fallen hall, crypt, two oubliettes, a drowned gallery |
| The Reliquary | 18 | 19, under the keep | 45 | the reliquary, the vestry |

- **Layout:** passages on a grid of five, one wide and three high, cut as a spanning maze with a share of loops put
  back, so there are rings as well as dead ends. Chambers are cleared out of the grid and joined to it by doors.
- **Ways down (five):** winding stairs from the Cupbearer's cellar, the Castellan's guardroom, the keep's great
  hall and the bone floor under the Pale Court, and a ladder down the yard's well into the cistern.
- **Between levels:** two or three stairs each, set apart. The deep cells' two pits drop into the oubliettes.
- **The lit way:** soul lamps stand only along the shortest ways between stairs; a passage without one leads off it.
- **Where it leads:** the reliquary (two chests of the court's blood and coin, guarded by two dread knights); the
  vestry (a chest with the *Sexton's Rounds*, a book that says plainly how the place is laid out); the Sluice, a
  ladder in a masonry pipe that comes out under the island, a way out for whoever flies or glides; the oubliettes,
  each with a gibbeted prisoner who can be freed like the yard's.
- **Who is down there:** the pack's dead and the court. Labyrinth 0 posts 15 dread thralls, 8 dread ghouls, 2 dread
  knights, 7 vampires and 7 elders, each at a mark, once (skeleton, zombie and wither skeleton where Ice and Fire
  is out). Dead ends hold a cache, one of the dead, bones, a casket or webs in turn; every other cache is watched by
  a dart trap in the wall behind it.
- **Dressed like the rest:** the fortress's palette and Chipped cuts, going to polished blackstone, bone piers and
  obsidian with depth; each chamber is furnished from the same table as the rooms above.

## The lieutenants' castles (2026-12-18)

Ian: "each vampire lord in the fortress should have a smaller castle connected by a sky bridge to the main fortress and
be a "mini boss area"".

![the complex](img/fortress-of-solitude-castles.png)

![ground plan](img/fortress-of-solitude-castles-plan.png)

Three castles stand on three islets, each 104 blocks from the fortress's middle: the Castellan's north, the
Cupbearer's east, the Confessor's west (as the fortress faces; the whole complex turns with it). The south side is the
causeway and the outer gate, and has none. Each is compiled by Wayworks in the Court tradition with the fortress's
stone, Chipped cuts and the decoration mods' furniture (`fortress_castle_plans.py`, `fortress_castles.py`), on rock it
carries itself: a round islet 39 across with a keel 24 to 27 deep. Each is its own template
(`wayworks/fortress_of_solitude_castle_<chapel|cellar|gaol>`), laid by `FortressOfSolitude` beside the fortress.

| Castle | Lord | Footprint, height | Layout, from the gate | Boss chamber |
|---|---|---|---|---|
| **The Lockhouse** (north) | The Castellan | 39 by 39 on its islet; a square keep 17 by 17 and 31 high to its bell-cote | gatehouse with two guardrooms; the cell walk, twelve barred cells either side of one passage; the lock yard with two gibbets; the keep: drill floor, then armoury, garrison and bell room up a stair | The drill floor, the keep's whole ground storey: 15 by 15 inside, 11 by 11 of it kept clear (121 blocks). His ring is 2.5 round the largest knot of players, so there is room for several rings and to step out of one |
| **The Red Table** (east) | The Cupbearer | 39 by 39; a hipped hall 17 by 23 and 23 high, four round turrets | gatehouse under a hat; kitchen and buttery either side of the passage; the feast hall; a stair from the buttery down to the cellars in the rock (wine vault and vat room) | The feast hall, 15 by 21 inside under tie beams, the long table down the middle and the high table on a dais: 201 clear blocks round the table. His cup fills when a player alone is hurt, so the table is there to split a party |
| **The Shriving House** (west) | The Confessor | 39 by 39; a nave 15 by 20, an apse, and a bell tower 40 high to its spire | gatehouse under a bell-cote; the shriving room and the relic room either side of the passage; the nave; the apse and altar | The nave, 13 by 18 inside and 9 high under a gabled roof with red glass lancets: 162 clear blocks down the middle, pews against the walls. He kneels at the altar end to mend his court (within 10 blocks), so the fight is reaching him down the nave |

Each lord stands in his chamber with one elder vampire and two vampires, and his chest (the hall's old loot table and
its lore book) stands behind him. Each castle also has a walled-up cache, a bat roost, two to five archers on its
towers and a dart trap in each side of its gate passage. He always drops his Signet.

**The bridges.** Each runs 31 blocks from a new postern in the outer curtain (a passage three wide with a raised
portcullis, an archer over it) to the castle's gate: a deck five wide with a parapet, lamp posts, lamps on chains
under it and three piers that hang from the deck into the sky, since there is nothing under them to stand on. Over
four blocks of each bridge (30 to 33 from the castle's middle) two of the deck's five blocks and that side's parapet
have fallen, so the way narrows to three with an open edge, and chevaux de frise before each gate leave a way in one
block wide. The islets touch nothing else: the bridge is the only way that is not flying. The
north bridge passes under the Pale Court's deck.

![a bridge](img/fortress-of-solitude-sky-bridge.png)

| Picture | What it shows |
|---|---|
| [lockhouse](img/fortress-of-solitude-lockhouse.png), [its drill floor](img/fortress-of-solitude-lockhouse-keep.png) | The Castellan's castle from its bridge, and his chamber cut open |
| [red table](img/fortress-of-solitude-red-table.png), [its feast hall](img/fortress-of-solitude-red-table-hall.png) | The Cupbearer's castle, and his chamber |
| [shriving house](img/fortress-of-solitude-shriving-house.png), [its nave](img/fortress-of-solitude-shriving-house-nave.png) | The Confessor's castle, and his chamber |

These pictures were made as the ones above were, except that the island's rock and the fortress's ground are last
pass's blocks with the new compiled fortress and castles laid over them in Python, not run again through the Java
classes.

**The old ranges** in the inner ward are now each lord's office: a steward (one elder vampire) and one vampire keep
it, and where his chest stood there is a plain cache. The labyrinth's stairs still go down from the Cupbearer's
cellar and the Castellan's guardroom.

**Room for them.** A structure is only known to chunks within eight of its start, 128 blocks, so nothing of the
complex stands past 124 of the middle (it reaches 123; `FortressOfSolitude.REACH`, and the structure's box is widened
to it). The fortress's island reaches 78 at most and the islets begin at 84. So that the castles always have room,
the structure's `malignance.clear` (132) stops any other sky island starting with its rim inside 132 blocks of the
middle when it is within 128 blocks of the fortress's level (`Malignance.crowds`). The placement is otherwise as it
was: one per world, `/locate structure exile_wilderness:fortress_of_solitude`.

## The defences (2026-12-18; Ian: "areas like the fortress should have base defenses too")

The kit and what it is made of are in [defences.md](../defences.md). At the fortress (plan above):

| Defence | Where | Count |
|---|---|---|
| Archers (helmed skeletons) | one on each of the outer curtain's 11 standing towers, two on each of the inner ward's 3, two over each gate, one over each postern; on the castles' gates and towers | 24, and 14 on the castles |
| Bat roosts (blinding bats, three to a roost) | four in the belfry, four under outer tower hats, one in each castle | 11 roosts, 33 bats |
| Dart traps | one in each side wall of each gate passage, the castles' gates too; one behind every other cache below | 10 above, 5 to 7 below |
| Barbed coping | the outer curtain's top course between towers | about 237 blocks |
| Spikes and chevaux de frise | either side of the way between the gates | 8 and the frise |
| The alarm | the Castellan holds it, from the bell-cote of the Lockhouse | one |

The fortress and its castles together stay inside one site's caps (40 archers, 12 roosts, 16 traps): 38, 11 and 10.

**The alarm.** Everyone the fortress and its castles post is of one garrison, and each is told where the Castellan's
bell hangs. When one of them first sees a player, and the Castellan has not died, a bell tolls there and up to 12 of
the nearest garrison within 48 blocks who have no target turn on that player. One defender can raise it once a
minute at most. He no longer has to be near: his bell carries to every wall. **Kill the Castellan first and it never
rings again** (the world remembers, `SilencedBells`): each defender then fights only what it sees. So the Lockhouse
is the castle to take first, and it is the one whose own garrison is thickest. Nothing is spawned by it and nothing runs without a
player in sight of a defender.

## Who holds it

- **The Dread Lich, Withered Conjurer**, who is the Lich Lord here (Act 6 side boss, levels 450 to 550, fought at
  500; all as he was). Verb: close the lid on him. He is called by pressing a lieutenant's Signet, or his own Sexton's
  Register from a Dread Land mausoleum, into the arm of the throne in the sanctum, which raises the Pale Court out
  past the belfry: climb the keep's stair to the belfry and cross the bridge from its north side. The Register lets a
  party pass the halls by, so the lieutenants are a road and not a lock.
- **Three vampire lieutenants**, each in his own castle ([above](#the-lieutenants-castles-2026-12-18)): **the Confessor**, **the Cupbearer** and **the Castellan**. Today each
  is a Vampirism vampire baron carrying his title, with one elder vampire and two vampires round him, and one move
  of his own. The Confessor kneels to mend his court, and a blow while he kneels breaks it. The Cupbearer's cup fills
  each time a player with nobody near is hurt; at three he drinks, unless a blow spills it. The Castellan rings the
  largest knot of players and holds whoever is still in it. Each always drops his Signet. They keep to their castles
  and take no part in the Lich's fight.
- **The prisoners.** Eight gibbets (`GibbetBlock`), a prisoner in each: four on gallows along the way in from the gate
  and four on the Pale Court's rim. Three blows on the lock let the prisoner out (`CourtPrisoner`). For 40 seconds
  they stand with whoever is nearest, which is company: the Cupbearer's cup only fills for a player with nobody near
  (`Company`). On the Pale Court they also do the one thing the Dread Lich's fight asks of anybody: they walk to the
  nearest open grave and push its lid shut, one lid every five seconds, as a player's hand would. They never strike
  him, players cannot hurt them, he and his dead can. A court raised again has its four back.

## The Pale Court

`boss/lichlord/PaleCourt` (Exile Frontier). The court is shaped for the Dread Lich's fight, not his fight for the
court: a deck 22 blocks out, level with the belfry floor (2 above the throne) and 43 blocks north of the throne. That
puts it over the court's ward, inside the outer curtain, on the ring of eight piers the fortress builds for it; it
clears the inner curtain's north wall and touches nothing (a Wayworks test holds the template to that). His nine lidded graves lie three by three round the middle (8 apart, pits 2
deep, his own `GraveLidBlock`s), with eight headstones two high for cover. It is built as the fortress is:

- **Floor:** dark flagstone (`court_flag`), with pale tile kept for what the fight needs read: a ring round each
  grave, a ring 17 out, and the rim.
- **Parapet:** a course of flagstone round the rim with a bone merlon on every third block, open only where the
  bridge comes in. A dodge no longer ends in a fall; a jump over it still does.
- **Keel:** six courses of flagstone under the deck, each three narrower, so it reads as a hanging mass and not a
  plate.
- **Bridge:** five wide with bone rails, from the rim to the belfry's north side.
- **Gallows:** four on the diagonals, a gibbet on each.

It is laid only in air, never takes a block of the fortress, and stays once raised; a later call mends it. He stands
up beside the central grave and his fight runs as it does in the Sepulchre (leash 22, the lids, the dissolves).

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
- **What grows and who lives there (2026-12-18; Ian: "flora and fauna ambience on tinted islands and they should be
  the realm of undead and vampires"; "tinted" read as tainted):** on the taken ground only, by the island's strength
  (`world/island/Haunt`, placed by `MalignancePiece.haunt` as the island generates):

  | Strength | Grows | Lives |
  |---|---|---|
  | under 0.25 (the fringe) | dead bushes, cursed roots | bats, crows |
  | 0.25 to 0.5 | also vampire orchids, snags (dead cursed and dark spruce trunks) | also dread thralls, a ghost |
  | 0.5 to 0.8 (painted Malign Isle) | also graveyard patches of tombstones, bone piles with skulls, skull shrines | also dread ghouls, vampires |
  | 0.8 and up | also gibbets | also elder vampires, a dread knight |

  Growth covers 2% to 14% of taken columns. Dwellers are posted once, one post to a 12-block cell on 4% to 20% of
  cells (a wholly taken island of 2,800 columns gets about four posts), so they cannot swamp the mob cap, and the
  Malign Isle biome also spawns dread thralls and ghouls beside its vampires. Vampires stand only on islands the
  biome rules, where Vampirism's own rule keeps the sun off them; under half strength the dwellers are the dead,
  who do not burn. Sound and air: Malign Isle joins the highland sound bed and has falling ash and the soul sand
  valley's loop (`tools/soundbeds.py`, `tools/atmosphere.py`).
- **Also below:** the overworld's minor sky islands use the same structure type, so one that floats within reach
  under the fortress is tainted too. That reads well (the shadow falls on the land below) but was not asked for; it
  is a one-line change to stop.

## Kept and cut from the retired Lich Lord (2026-12-17)

Ian: "we do like the prisoner's gibbets, etc. too - ditch shit and improve shit". The invented Lich Lord's work is in
git at `da4ccacf6e`. Taken back or left:

| Idea | Verdict | Why |
|---|---|---|
| Prisoners' gibbets | **Kept**, and widened | Eight now, in the yard as well as on the court. Freeing one is a choice with a use in two fights |
| The "company" lever | **Kept in part** | Prisoners count as company for the Cupbearer and shut lids for the Dread Lich. The halving of blows on players with company and the healing from players alone were the Lich Lord's own rule and would replace the Dread Lich's (shut the graves), so they stay out |
| Lieutenants joining the lord's fight | Cut | His fight is counted in lids and seconds; a baron loose on an open deck adds noise, not a decision. A Signet already means at least one is dead |
| Rib wall (Sunder) | Cut | It was a Lich Lord attack. The rib is kept as the court's bone: merlons, rails, gallows, headstones |
| Banishment islet | Cut | His leash and dissolves already move the fight; an islet would take a player out of a fight that needs every hand on a lid |
| The Solitude in the dark | Cut | A phase of the other boss. His ghost fire over the graves needs the court lit to be read |
| The court sinking after a wipe | Cut | His own reset (lids open, he re-forms, the Signet stays in the throne) is the reset; the court staying is also what lets a party come back to it |
| Unmourned Crown, Empty Cup, Kithbone, Unmourned Ash dye | Cut | He has his own core, trophy, material and dye |

Cut from the first fortress as filler: the open field round it, the islets, the causeway (the outer gate opens on the sky; you fly in), the ladders in the towers
(the keep has a stair, the towers the compiler's own), the skulls on stakes, the half-lowered portcullis of bars.

## Owed

No GitHub issues were filed for these yet (the repository is public; they wait on Ian's word):

1. **Look at it in a world.** Fly to the fortress (`/locate structure exile_wilderness:fortress_of_solitude` in the
   Welkin), check it stands whole on its island whichever way it faces, the garrison does not burn at dawn, a
   neighbouring island shows the blight, and the bridge meets the belfry's north side.
2. **Play the fight on the Pale Court:** the Dread Lich has not been fought there (or booted since the move). Check
   he reads the court's nine lids, that a freed prisoner reaches and shuts one, and that the parapet is fair.
3. **Art:** the throne, pale tile, court flagstone, court rib, gibbet and the three Signets use vanilla textures;
   the gibbet is a simple cage model; a freed prisoner is a plain humanoid in the default skin until the folk
   renderer dresses them; the lieutenants' moves use vanilla particles and sounds.
4. **A GameTest** that the throne raises the court, he adopts its nine graves and a prisoner shuts a lid.
5. **The furniture in a world.** The pieces' block states were read from the mods' jars, not seen in game: check
   each faces the way it should (benches, desks, coffins, sconces) and that a goblet, jar, urn and cage look right
   empty.

6. **The 2026-12-18 work in a world.** Compiled and unit-tested, never booted. Check: the labyrinth's five ways
   down and its ladders; that the jail doors and gates (placed open) work by hand; the other mods' pieces face
   right; a dart trap in a wall is loaded and fires; the archers do not burn; the bell tolls and stops tolling once
   the Castellan is dead; whether vampires on a painted island keep out of the sun in the Welkin (the pack's
   Vampirism config overrides the dimension; the biome tag should win, unseen); the causeway over the cistern.

7. **The castles in a world.** Compiled and unit-tested, never booted. Check: each castle and bridge is whole
   whichever way the fortress faces and across chunk borders; the bridge meets its postern and the island's own rock
   does not rise through the deck; the broken stretch reads as a hazard (it only narrows the deck; a real gap to jump is a choice below); each lord stands in his chamber and his fight reads there (the Castellan's ring on the drill floor, the
   Confessor's kneel down the nave, the Cupbearer's cup round the table); the bell is heard at the fortress and stops
   for good when the Castellan dies; no other island starts within 132 blocks; the malignant biome covers the
   islets.

## Choices Ian may want to change

Recorded in [DESIGN-CALLS.md](../progression/DESIGN-CALLS.md) (2026-12-17). In short: in the Welkin over ring 3
rather than low over the overworld; one per world; three lieutenants with those titles; the blight fixed at
generation rather than creeping in play; it does not lift when the Lich dies. From the move (2026-12-17): the
Sepulchre no longer generates; the Sexton's Register also works at the throne; the lieutenants do not join his fight.
From the rework (2026-12-17): compiled by Wayworks in the Court tradition; the fortress is the whole island, with
no islets and no ground way in; Chipped cuts and the decoration mods' furniture, with vanilla stand-ins; the Pale Court dark with a parapet, on piers; the gibbets back, eight of them, and what a freed prisoner does (table above).
From 2026-12-18: the keep raised (on the coordinator's reading of "yes"); the labyrinth of three levels in four variants, its ways down and what it leads to; every decoration mod used where a piece suits; tainted isles grow and are peopled by strength, with no milder fringe biome; the defences and the Castellan's alarm.
From the castles (2026-12-18): which lord is on which side; the castles' names (the Lockhouse, the Red Table, the Shriving House); 104 blocks out with bridges of 31, the longest the structure's 128-block limit allows; a broken stretch in every bridge that narrows the deck but leaves no gap to jump; the old ranges kept as offices with a steward rather than emptied or repurposed; the lords' chests moved out with them; the alarm heard everywhere until the Castellan dies, rather than only near him; one set of defence caps for the whole complex; no other island within 132 blocks.
