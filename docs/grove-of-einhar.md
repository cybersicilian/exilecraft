# Grove of Einhar

Ian, 2026-12-02: "The area around the Sunken Foundry should have some lore and world design to really build it up, and
it should be it's own privileged location - "Grove of Einhar"".

The Grove of Einhar is the wood round the Sunken Foundry, out to 64 blocks from the hall's centre (Ian, 2026-12-03:
"The Grove of Einhar should only really be a 64 block radius"; it was 192). It was the
order's coppice, which fed the bell furnaces their charcoal for as long as the Foundry burned wood, and its last
woodward was Einhar. Every world has it, in the same place and under the same name. Every character wakes in it, so
the first hour is taught here: fibre, rods, logs, food, a sample of charcoal and a first book.

Status: built 2026-12-02, compiled, not yet seen in a client ([#1897](https://github.com/cybersicilian/exilecraft/issues/1897)).
Calls are in `docs/progression/DESIGN-CALLS.md` § "Grove of Einhar".

## The story

The voice rule holds ([history](lore/history.md)): the world shows it, and every detail could be explained by someone
who was there. What Act 4 reveals about the Foundry and the Wake Hall is never said here.

- **The coppice.** Casting a bell eats charcoal. The loam mould is baked dry over a charcoal fire for days, and the
  furnace that melts the bronze burns for a day and a night. So the order kept a coppice round the Foundry, as old as
  the Foundry itself. Hazel and sweet chestnut were cut back to the stool on a fourteen-year round, one cant (panel) a
  year, so the wood always held every age at once. Oaks were left standing among them as standards, grown for the bell
  frames' timber. The woodward cut the cants. The colliers burned the rods in earth-covered pits on hearths in the
  wood, and carts took the charcoal up the road to the furnaces. The Wake Road is that road.
- **Einhar**, the last woodward. He took the wood as a boy from the woodward before him and kept it through the
  Starfall and the Sixty Years. He planted oaks for the frames of bells that would not be cast in his lifetime. A frame
  wants an oak two hundred years old, and someone has to plant it.
- **When the furnaces went down.** In the Sixty Years the order cut the Foundry's furnaces down to a heat that wasn't
  wood's (Act 4 says what and why). The furnaces stopped asking for charcoal, the colliers left and the hearths went
  cold. Einhar kept cutting the round anyway. The hall still wanted rods for its hurdles and baskets, and a coppice
  left uncut is no coppice.
- **His last year.** Einhar died in the autumn of year 59, a year before the order went below. They buried him under
  his first oak, the one he planted the year he took the wood, beside the road. The order named the wood for him, and
  cut the name on a stone by the road. His tally's last page says he left the near cant uncut and the hazel long,
  for whoever comes up out of the hall. That is why the Wake Hall's door opens onto grass and young wood: it was kept so.
- **The grave is empty** (Ian, 2026-12-03, [bosses/23-kaplan.md](bosses/23-kaplan.md)). Einhar went below after his
  colliers, and his under-woodward Kaplan, Lieutenant of Einhar, serves him still in the Core. The order's burial line
  stands as what the order wrote. Nothing in the Grove says otherwise: the grave was never given remains, and only Act
  10 shows it. Where he is now stays open.
- **Left open.** Whether Einhar knew what the hall held stays open. His tally only says the masters told him the hall
  would open one spring. It says nothing about the cold camps by the south door ([#533](https://github.com/cybersicilian/exilecraft/issues/533) call 2).

The Chronicle carries it as a canon line on a world's first start (`record_einhar_buried`, autumn of year 59): "Einhar,
the order's last woodward, was buried under the first oak he planted, beside the Foundry road; the order named the
wood for him: Grove of Einhar."

## A privileged place

A **privileged place** is a fixed, authored place that outranks the generated geography. The seed draws every other
name. A privileged place is the same in every world. The Grove is the first. The mechanism is general, so the Rising
at the south pole or a capital could be listed the same way later.

- **Data.** `data/exile_wilderness/geography/privileged.json` in Exile Wilderness's jar: each place's `id`, `name`,
  `kind`, centre (`x`, `z`), `radius` (true distance on the ball), the `biome` it lays over its land (optional) and
  its `label` (what the location tag says it is). Read from the jar like `voices.json`, so worldgen threads need no
  server (`geo/Privileged`, `world/places/PrivilegedPlaces`).
- **Its name is held.** The name register (`geo/NameBook`) reserves every privileged name under
  `privileged:<id>` before anything is drawn and again whenever the saved register loads, so no generated place takes
  it. A generated place that already drew it in an older world draws again.
- **It stands where the region would.** Inside it, the compass bar's location tag names the privileged place in the
  region's line ("Wake Hall" / "Grove of Einhar"); a landmark or landform inside it nests under it. The generated
  region still exists underneath (realms and the history keep their baronies) but isn't shown or credited there.
- **Found like a region.** Stepping in records `privileged:grove_of_einhar` on the player (kind `privileged/grove`,
  read by the Ledger's Places page like any place), rings the arrival bell and writes the first finder
  down. It pays no Exploration XP: every character wakes in it, as with the spawn region (`Geography.holds`).
- **Lettered on maps** like a region, at its centre, and in place of the region's name on a map drawn inside it
  (`PlaceMaps`).
- **Its own ground.** Every land column within the radius takes the place's biome (`RingBiomeSource`, before the
  ring's anchors and swaps). Oceans, rivers, beaches, caves and mountains keep their own, as the ring layer always
  lets them. The biome is palette-only, so the climate map places it nowhere else.
- **No structures.** The Foundry's clearing already keeps every structure start out to 512 blocks (#42).

## The biome: Grove of Einhar

`exile_wilderness:grove_of_einhar`, written by `mods/exile-wilderness/tools/gen_wake.py` beside the Hazel Coppice it
grew from. It is an old coppice with standards, a shade deeper than the Hazel Coppice:

- coppice stools thick in the cants (`grove_stools`, five patches a chunk; each regrows withies, as in the Hazel
  Coppice), under oak standards with some sweet chestnut and birch and a few apple oaks gone wild from the woodward's
  garden (Dynamic Trees: `exile_core/trees/.../world_gen/default.json`);
- forest grass (plant fibre), cornflower "bluebells" in the clearings, forest flowers;
- sheep and pigs (the first rawhide), foxes and rabbits, and Naturalist's deer and hedgehogs where it is loaded.

Grass `#5E9E46`, foliage `#4F8F36`. It has its own Ledger icon (`tools/biome-icons`, oaks over stools and bluebells),
fishes as temperate fresh water (`tools/fishing/frontier_waters.json`), and plays the ground layer's stand-in music
like every biome until the pack's ground tracks exist.

## What stands in it

Built with the Foundry on a new world's first start (`foundry/EinharsGrove`), beside the Wake Road and inside the
chunks the Foundry's build already loads (x and z from -64 to 79). Every piece lies inside the 64-block radius; the
hearth, the farthest, ends about 63 out. The Wake Road itself runs on past the edge (it ends 72 rows south of the
hall), so its last ruin and the road's end stand in the wild. A piece whose site is open water is left out.

| Piece | Where | What it is | Its one job |
| --- | --- | --- | --- |
| **Einhar's Oak** | West of the road at the arch, 24 blocks out | A great oak: a two-block trunk with a root flare, four limbs and a broad crown of leaves that never fall | Shows where you are from anywhere in the near wood |
| **Einhar's grave** | At the oak's foot, facing the road | A low mossy mound with a headstone, and a sign: "Einhar / woodward of the order / he planted for bells / not yet cast" | Tells who the wood is named for |
| **The woodward's lodge** | East of the road, past the Wake Grove's pad | A one-room timber lodge on a stone footing, one wall and half the roof fallen in, a cold hearth, a bunk, empty tool pegs, a chest | Holds **Einhar's Tally**, the first lore book (Landfall's hidden *Lore* step), three more (§ Lore) and a bundle of sticks |
| **The colliers' hearth** | West of the road, past the ruins | A level ring of black earth where the pits burned, two charcoal piles left from the last burn and a stack of cordwood | Shows what a charcoal pit leaves: two piles of charcoal, finite. Landfall's *Charcoal* step still needs a pit of your own |
| **The name stone** | East verge, at the arch | A mossy standing stone with a sign: "Grove of Einhar" | Names the place in the world |

The Wake Road through it climbs and falls only on cart ramps, four rows to a block, and its spent geode is sunk to its
middle beside the road (Ian, 2026-12-03; `WakeRoad`, `WakeRuins`). The road follows the land as closely as the ramps
allow, and its ruins move along it to where it runs level, so it is not sunk in a cutting below the land (2026-12-04).

**Einhar's Tally** (`exile_core:einhar_tally`, a journal, Act 0) is his own book in the order's voice: the round, the
oaks for frames not yet cast, the colliers leaving, and the last page about the near cant.

## Leaving it

Ian, 2026-12-03: "When a player leaves the Grove of Einhar for the first time, they should get a cutscene as they step
into a new world with some sort of reflection on a beginning". The first time a player walks out past the 64 blocks,
`PlaceDiscovery` plays the place's `leaving` scene (`privileged.json`), `exile_frontier:grove_leaving`, as soon as it is
safe (`Scenes.playWhenSafe`: on the ground, nothing hunting, under the sky). Anchored on the player, looking away from
the Foundry: the camera rises from over their shoulder and draws back until the land ahead opens under it, the order's
bell sounds once, and two lines stand in the letterbox:

- "Every wood begins with one tree." (under it: "Beyond the Grove of Einhar")
- "Somebody has to plant it." (under it: "Einhar's Tally", whose first page ends on it)

Then it comes down behind them and hands back, 12.5 s in all, skippable, never again for that player. It is the one
scene with words beyond a name ([score-and-scenes.md](score-and-scenes.md) § rules), because Ian asked for a
reflection.

## Lore: the plain words and the old speech

Ian, 2026-12-03: "Inside of the Grove of Einhar, I'd like to seed an abundance of emergent lore. Some in readable,
some in a fantasy language ... so players can develop linguistics." The Grove's story is spread over many small
things, some in plain words and some in **Urun**, the order's old speech ([urun.md](urun.md)), so a reader puts it
together and works the language out as they go. No one piece tells it all; each one checks against another.

| Piece | Where | In | What it gives a reader |
| --- | --- | --- | --- |
| **The name stone** | Road's west verge | Plain and Urun: "Grove of Einhar" over *Einharun Hun* | The first pair of words: a name takes `-un` for "of" |
| **The grave's second face** | North face of the headstone | Urun: *Einhar Tamun hunur dunim ve rukimut piraka* | The east face's plain epitaph says nearly the same: woodward, bells, plant |
| **Einhar's Tally** | Lodge chest | Plain | The round, the oaks, the near cant left uncut (as before) |
| **Hodd's boards** | Lodge wall, over the chest | Plain and Urun letters | Two boards, the key to the script ([urun-script.md](urun-script.md)): ten of Urun's letters (a e i o u, k r n t d sh) cut one by one under ours, and *ka ke ki ko ku* cut bound, so the mark each vowel leaves on the consonant before it can be read |
| **Words for the Posts** (Woodward Hodd, to the boy Einhar) | Lodge chest | Plain | A starter word list: *dalo* cant, *kesash* cut, *yen*/*yenul* year/in the year; endings go last; counting in twelves, one to five, *gur* twelve, *gurtai* fourteen, `-ta` for first, second |
| ***Hunurun Eru*** (the woodward's oath) | Lodge chest | Urun | What each woodward swore: keep the round, cut one cant a year, plant for bells, be buried under the first oak. It echoes the tally's phrases |
| ***Einharur*** (the masters' last letter) | Lodge chest | Urun | Why the colliers went and why the near cant was left: the hall will open one spring, and its people will want rods and fibre |
| **The Colliers' Reckoning** (Collier Maddoc) | Barrel at the hearth | Plain | Which cant burned in which year, 40 to 52, in figures, as the furnaces wanted less and less |
| **The Grove Record** (Einhar) | Barrel at the hearth | Plain, written per world | What travellers told him of the world's own places: who raised them, how they fell. The same facts stand in the Chronicle |
| ***Terun Shayim*** (Einhar) | Barrel at the hearth | Urun, written per world | The names of the road: the same places as The Grove Record, a line each, and what became of them (*Bellmere Watch Silkat tor gur yenul kurash eka*, burned twelve years before the Starfall) |
| **The colliers' charm** | Board on the cordwood stack | Urun | *Kumur hunut kuro*: burn the wood to charcoal, carry it up the road to the bells |
| **The fourteen cant posts** | A ring round the wood, about 38 out, clockwise from the door | Urun | Each names its cant and the year it was last cut, in twelves: *Dalo kavta / ringurpelta yenul kesash eka* (the fourth cant was cut in year 46). The near cant, first past the door: *makesash drosash eka*, left uncut, in year 59 |
| **The boundary stone** | Road's verge where the Grove ends, about 62 out | Urun | *Tamun hun ikla uls. Rukimut makeso*: the order's wood ends here; do not cut the oaks |

How it reads: the reckoning's years and cants (in figures) match posts four to ten (in twelves), so the numbers fall
first, then the endings, then the words. The Linguistics skill helps from the other side: a book in Urun teaches the
tongue as any foreign book does, and words the character knows show through in Urun's own order
([languages.md](languages.md)). Signs and posts stay as cut, in Urun's own letters: they are for the player's own notebook.

Emergent here means assembled by the reader from fragments; the Grove's authored pieces are the same in every world,
as a privileged place's are. One piece is the world's own
([#2138](https://github.com/cybersicilian/exilecraft/issues/2138)): **The Grove Record**, in the barrel at the
hearth beside the Colliers' Reckoning, in plain words. Einhar set down what those who passed on the road told him:
up to six places from the Founding Record, each as the ledger holds it (who raised it and when, how it fell, the
Chronicle's last line there), so it differs by seed and agrees with the Chronicle. The Grove is built before the
Record is written, so the barrel holds a copy under a fixed id (`exile_legends:record/0_grove_record`) and Exile
Legends supplies the text once the Record exists (`record/LoreBooks.grove`, registered with Core's world books by
`RecordShelves`). Beside it lies the same tally in Urun, ***Terun Shayim***, the names of the road
([#3462](https://github.com/cybersicilian/exilecraft/issues/3462)): a line a place and what became of it, written when
the Record is, by the Java port of `tools/urun` (`libs/exile-rules` `urun/`, `GroveTally`; `LoreBooks.groveTally`),
under the id `exile_legends:record/0_grove_tally`. A reader sees the words of it they know, as in any Urun book. Urun is cut in its own letters
([urun-script.md](urun-script.md)), a consonant and the vowel after it bound in one rune; Hodd's boards are their key.

Built by `foundry/EinharsGrove` (the books, the grave's face, the charm) and `foundry/GroveLore` (the posts and the
boundary stone, on open natural ground only, so a post with no clear spot near its place is left out). Every Urun line
is written by `tools/urun/urun.py --write` from English (`tools/urun/grove.py` for the stones, each book's `source`
for its pages), into `exile_frontier/grove/inscriptions.json` and the books' `text`.

## Rules it keeps

Checked against `docs/progression/README.md` § "Rules every family follows":

- **One job each**, named in the table above. The biome's job is the first gathering: fibre, rods, logs, rawhide.
- **Finite early:** two charcoal piles and one book; no chest of supplies.
- **No vanilla gear, no XP, no emeralds:** the lodge chest holds books and sticks.
- **Never leave a hole:** the biome takes only land; `WakeGrove` still checks for fibre and trees at the door and
  plants its pad when the centre is river or beach.
- **Skeuomorphic first:** the place is named on a stone and a grave, and the location tag only repeats it.

## Checking it

- `python3 mods/exile-wilderness/tools/gen_wake.py` rewrites the biome's data; `git diff` shows it.
- `./gradlew :exile-wilderness:test` runs `PrivilegedTest` (parsing, the ball distance, the name held).
- In a client, on a new world ([#1897](https://github.com/cybersicilian/exilecraft/issues/1897)): the tag says
  "Grove of Einhar" out of the door and the region's name past 64 blocks; F3 names the biome; the oak, grave, lodge,
  hearth and stone stand by the road; the tally is in the lodge chest; the Chronicle has the burial line; the cant
  posts ring the wood and the Urun books read through the Linguistics skill ([#2137](https://github.com/cybersicilian/exilecraft/issues/2137)).
- `python3 tools/urun/urun.py --check` checks the Urun lines are current; `TongueTest` reads a glossed line.
