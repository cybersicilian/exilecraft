# Fossils and Archaeology: the intake plan (#2493)

**Ian, 2026-12-07:** "bring it in. coherency, cohesion, and update things (bestiary, systema names, etc.)"

**Revised the same day, on Ian's answer:** Anu becomes a pack boss under the boss rules (§ 6,
[27-anu.md](../bosses/27-anu.md)). The Legacy recommendation stands.

Fossils and Archaeology is the mod where fossils are mined and brushed, analysed into DNA, cultured into eggs and
embryos, and hatched or born into living prehistoric animals. This plan picks the source, names every creature in the
Systema, places it in the bestiary, hangs it on the pack's existing systems, and settles the overlaps. The yardstick is
[README § Rules every family follows](../progression/README.md#rules-every-family-follows) and the many-roads principle.

## 1. The sources, compared

Read on 2026-12-06 from GitHub and Modrinth.

| | **Fossils and Archaeology: Legacy** (willatendo) | **Fossils and Archaeology Revival 9.3.4** (TeamFossilsArcheology) |
| --- | --- | --- |
| Builds for us | NeoForge 1.21.1: `fossilslegacy` 1.4.9, 2025-02-27 (Modrinth `9xKH7jxP`); source branch `1.4.9` (NeoForge 21.1.73). `main` has moved on to 1.21.4 | Forge and Fabric 1.19.3 to 1.20.1 only (9.3.4, 2026-06-08). The repository's branches end at `1.20.1`; **there is no NeoForge 1.21.1 branch**. A port is ours to do |
| Age | about 21 months since the 1.21.1 build | active (last push 2026-11-24) |
| Code licence | MIT (`license=MIT` in its build; Modrinth says MIT). The repository has no LICENSE file | MIT |
| Asset licence | MIT with the code (no separate asset terms) | **All Rights Reserved**, "not in effect if you are redistributing the project as a whole, i.e. including it in modpacks" |
| Needs | NeoForge, Simple Library (bundled inside its jar); JEI optional | Architectury API, GeckoLib, More Hitboxes, TerraBlender |
| Creatures | 23 prehistoric animals, the failed revival, Anu and his piglin; 38 "pregnant" vanilla animals for surrogacy | 66 prehistoric animals, Anu, his anubites and sentry piglins, the tar slime, the failed revival |
| Models | blocky, vanilla-like entity models | GeckoLib, animated |

The other repositories found are not usable: BluSpring's 1.21 port is of the 1.12.2 mod, has no licence and calls
itself "very buggy"; willatendo's Classic (MIT) targets Minecraft 26.1; a "revival builds" repository is private.

**Recommendation: Legacy, now.** It is a NeoForge 1.21.1 jar the pack can take today, and MIT covers its code and its
art, so the pack may trim it, change it and fork it like any MIT mod, with no permission to ask.

Revival is richer (three times the animals, GeckoLib animation), but it fails twice for this pack. There is no 1.21.1
build, so taking it means porting an Architectury codebase from 1.20.1 to NeoForge 1.21.1. And its art is All Rights
Reserved except when the whole project is redistributed. A port that this plan trims, renames and wires into the
pack's systems is not "the project as a whole", so shipping its textures and models needs the authors' written
permission. Revival's MIT *code* stays open to us: single animals can be lifted from it later with art of our own.

**How Legacy comes in:** first as the unmodified jar through packwiz (`pack/mods/`), trimmed and wired by datapacks
and Exile Core data, like any other mod. It is forked into `mods/fossils-legacy/` (with `FORK.md`, as Oritech is) only
when a change needs code. Slice 2 below is the first such change.

## 2. Every creature

Names follow `tools/bestiary/` (Systema): a real animal keeps its real binomial; an invented one gets invented Latin in
the same shape (genus for its body plan, epithet for its trait), as Alex's Caves' dinosaurs did (*Tremorsaurus rex*).
Rows go in `species.csv` (entity, taxon) and every new genus in `genera.csv` (kingdom, class, order, family), then
`gen_systema.py` writes the JSON. Each creature gets a bestiary page in `data/fossilslegacy/exile/bestiary/`
([bestiary.md](../bestiary.md)), kind `creature`, written in the scholarly voice.

**Where they live.** Revived animals get no wild spawns (any Legacy gives is turned off). A page's habitat is where the animal's fossil is found, which
is also where the page shows:

- **Fossil beds:** Banded Scarps (Frontier, Acts 3-4; "rock strata in cross-section, fossil beds", [biomes.md](../biomes.md)),
  badlands, and Species' paleontology dig sites (`species:paleontology_dig_site`, badlands).
- **Marine strata:** the same beds' lower layers and deep deepslate, for the sea reptiles and nautilus.
- **Permafrost:** frozen remains in the Tusk Steppe (Hardlands, Acts 5-6), for the Ice Age mammals.

**Acts.** Finding and brushing fossils: Act 2 (the brush is Act 0 copper; Species' dig sites are already Act 1). The
revival chain (analyser, culture vat, incubation): **Act 3**, Frontier, where the fossil beds are. Small and mid-sized
animals revive at Act 3; large predators at Act 4; giants and sea reptiles at Act 5, soft-gated by skill (rule 12),
not locked.

**Systems** (the column below):
- **Rockhound**: fossil ore and Legacy's display fossils (shell, trilobite, anomalocaris, raptor leg, T. rex skull)
  become specimens by depth in `data/*/exile/specimens/` (Exile Core `rockhound/`, #315).
- **Archaeology**: brushing; Legacy's relics and stone tablets join vanilla's suspicious sand and gravel.
- **Dig sites (Species)**: Species' badlands dig sites also yield F&A bio-fossils among their finds.
- **Husbandry**: a revived animal is raised and kept: fed at a trough (#2357), penned, bred, and, for herd animals,
  carried on the livestock genome when #316 lands.

| Entity (`fossilslegacy:`) | Systema name | New genus row (class, order, family) | Fossil found | Act | Carried by | Call |
| --- | --- | --- | --- | --- | --- | --- |
| `ankylosaurus` | *Ankylosaurus magniventris* | Reptilia, Ornithischia, Ankylosauridae | fossil beds | 4 | rockhound, husbandry | keep: armoured grazer that shrugs off blows |
| `brachiosaurus` | *Brachiosaurus altithorax* | Reptilia, Saurischia, Brachiosauridae | fossil beds | 5 | rockhound, husbandry | keep: the tallest grazer, browses treetops |
| `carnotaurus` | *Carnotaurus sastrei* | Reptilia, Saurischia, Abelisauridae | fossil beds | 4 | rockhound, husbandry | keep: horned sprinting predator |
| `compsognathus` | *Compsognathus longipes* | Reptilia, Saurischia, Compsognathidae | fossil beds | 3 | rockhound, husbandry | keep: small pack scavenger |
| `cryolophosaurus` | *Cryolophosaurus ellioti* | Reptilia, Saurischia, Dilophosauridae (shared with Dilophosaurus) | permafrost | 4 | rockhound, husbandry | keep: the cold-country predator |
| `dilophosaurus` | *Dilophosaurus wetherilli* | Reptilia, Saurischia, Dilophosauridae | fossil beds | 3 | rockhound, husbandry | keep: spits blinding venom |
| `dimetrodon` | *Dimetrodon limbatus* | Synapsida, Pelycosauria, Sphenacodontidae | marine strata | 3 | rockhound, husbandry | keep: sail-backed, the oldest of them |
| `dodo` | *Raphus cucullatus* | (exists: Columbidae) | | | | **merge** into `spawn:dodo` |
| `futabasaurus` | *Futabasaurus suzukii* | Reptilia, Plesiosauria, Elasmosauridae | marine strata | 5 | rockhound, husbandry | keep: long-necked sea reptile, ridden in water |
| `gallimimus` | *Gallimimus bullatus* | Reptilia, Saurischia, Ornithomimidae | fossil beds | 3 | rockhound, husbandry | keep: the fastest land mount |
| `mammoth` | *Mammuthus primigenius* | (exists) | permafrost | | | **merge** into `naturalist:mammoth` |
| `moa` | *Dinornis robustus* | (exists: Dinornithidae) | | | | **cut**: the Aether's moa owns the egg-hatched giant bird |
| `mosasaurus` | *Mosasaurus hoffmannii* | Reptilia, Squamata, Mosasauridae | marine strata | 5 | rockhound, husbandry | keep: the sea's apex predator, kept in a sea pen |
| `nautilus` | *Nautilus pompilius* | (exists: Nautilidae) | marine strata | 3 | rockhound, husbandry | keep: the first revival, a living shell |
| `pachycephalosaurus` | *Pachycephalosaurus wyomingensis* | Reptilia, Ornithischia, Pachycephalosauridae | fossil beds | 3 | rockhound, husbandry | keep: head-butts, breaks soft blocks |
| `pteranodon` | *Pteranodon longiceps* | (Pteranodontidae exists: genus row Pteranodon) | marine strata | 4 | rockhound, husbandry | keep: the revived flyer |
| `smilodon` | *Smilodon populator* | Mammalia, Carnivora, Felidae | permafrost | 5 | rockhound, husbandry | keep: ambush cat of the steppe |
| `spinosaurus` | *Spinosaurus aegyptiacus* | Reptilia, Saurischia, Spinosauridae | marine strata | 5 | rockhound, husbandry | keep: river predator, hunts in water |
| `stegosaurus` | *Stegosaurus stenops* | Reptilia, Ornithischia, Stegosauridae | fossil beds | 4 | rockhound, husbandry | keep: tail spikes |
| `therizinosaurus` | *Therizinosaurus cheloniformis* | Reptilia, Saurischia, Therizinosauridae | fossil beds | 4 | rockhound, husbandry | keep: scythe-clawed, harvests leaves and crops |
| `triceratops` | *Triceratops horridus* | Reptilia, Ornithischia, Ceratopsidae (exists) | fossil beds | 4 | rockhound, husbandry | keep: charging mount |
| `tyrannosaurus` | *Tyrannosaurus rex* | Reptilia, Saurischia, Tyrannosauridae (exists) | fossil beds | 5 | rockhound, husbandry | keep: the revived apex, tamed only once knocked out |
| `velociraptor` | *Velociraptor mongoliensis* | Reptilia, Saurischia, Dromaeosauridae | fossil beds | 4 | rockhound, husbandry | keep: leaping pack hunter |
| `failuresaurus` | *Errosaurus informis* (invented) | Reptilia, Saurischia, Errosauridae | (a failed culture) | 3 | husbandry | keep: what a bad culture makes |
| `anu` | *Porcinus divus* (Porcinus exists: piglins) | | the Nether (the Weighing Hall) | 5 | boss | **keep, as a pack boss**: Legacy's fight replaced whole, § 6 and [27-anu.md](../bosses/27-anu.md) |
| `tamed_zombified_piglin` | *Necrosus porcinus* (a form of the zombified piglin) | | the Nether | 5 | boss | **keep** as Anu's adds only (the embalmed piglins); no spawns, not tamable |
| `pregnant_*` (38) | each its parent's taxon (`pregnant_cow` is *Bos taurus*) | | | 3 | husbandry | keep: the surrogacy step; pages fold under the parent |

Every animal above that is kept gets its verb on its bestiary page and its ledger row in
`docs/progression/ledger/fauna.csv`. Genera that already exist in `genera.csv` (Tyrannosauridae and Ceratopsidae
families via Alex's Caves; Mammuthus, Raphus, Dinornis, Nautilus) are reused, not duplicated.

**Prehistoric plants** go in `flora.csv` (the herbarium): calamites (*Calamites suckowii*, Equisetopsida,
Equisetales, Calamitaceae), lepidodendron (*Lepidodendron aculeatum*, Lycopodiopsida, Lepidodendrales,
Lepidodendraceae), sigillaria (*Sigillaria elegans*, Lycopodiopsida, Lepidodendrales, Sigillariaceae) and the Jurassic
fern (*Osmunda claytoniites*, Polypodiopsida, Osmundales, Osmundaceae). The three are woods, so each gets the whole
wood family (Every Compat pieces, Chipped variants, fuel, congruency) or is cut whole; a partial set is not allowed.
Default: keep all three, whole. `plant_names.py` must then report them named.

## 3. Overlaps, settled

| Theirs | Ours | Call | Why |
| --- | --- | --- | --- |
| Mammoth | `naturalist:mammoth` (wild herds in the Tusk Steppe; tamed, carries chests, #1715) | **merge** | Same species. F&A's mammoth is cut; frozen mammoth remains revive into the Naturalist mammoth (slice 2), so the revival road leads to the one mammoth |
| Dodo | `spawn:dodo` (*Raphus cucullatus*, wild) | **merge** | Same species, already alive in the world. F&A's dodo and its DNA are cut (rule 9: the replacement exists) |
| Moa | `aether:moa` (*Dinornis caelestis*, hatched from eggs and ridden, Act 5) | **cut** | Same job: a giant bird raised from an egg. Rule 1 |
| T. rex, velociraptor, triceratops, brachiosaurus, pteranodon | Alex's Caves' *Tremorsaurus*, *Vallumraptor*, *Grottoceratops*, *Atlatitan*, *Subterranodon* (wild in the Primordial Caves, Act 2) | **keep both** | Different species, different road (rule 13): Alex's Caves' are wild cave fauna tamed where they live; F&A's are brought back from bone in a lab and raised. The bestiary shows them as relatives in one family |
| Ice Age mammals | Alex's Mobs (no mammoth, sabre-tooth or dodo) | none | no overlap |
| Ice and Fire | dragons, hippogryphs, sea serpents | **keep both** | no species overlap; dragon eggs and F&A eggs are different crafts |
| Species' dig sites and ancient eggs (cruncher, goober, springling, Act 1) | | **keep, merge finds** | Two roads: brush an egg out and hatch it (Species, Act 1) versus extract DNA and culture it (F&A, Act 3). Species' dig sites add F&A bio-fossils to their finds |
| Species' `fossilized_*` decor blocks; F&A display fossil ores | | **keep both** | Species' are decor; F&A's are ores whose drops become rockhound specimens |
| F&A fossil ore | the pack's ore table and the globe | **keep**, placed by our worldgen | Generated in the Banded Scarps and badlands strata, not everywhere F&A puts it |
| Ancient sword, helmet, leggings, scarab-gem gear, javelins | Tinkers (rule 6) | **cut** as gear | The gear family is asked whether an "ancient" prefab set should carry the look |
| Scarab gem | the 79-gem roster | **cut** | the gem roster owns gems |
| Relic scrap, stone tablets | vanilla archaeology loot | **merge** | they join the brushing loot as finds and decor |
| Analyser, culture vat, palaeontology table, archaeology workbench | | **keep** for slice 1 | menus with a reason (rule 4: work that is a recipe sheet). A diegetic pass is filed as follow-up work |

## 4. Dependencies

| Dependency | Needed by | In the pack (`pack/mods`)? |
| --- | --- | --- |
| Architectury API | Revival | **yes** (`architectury-api.pw.toml`) |
| GeckoLib | Revival | **yes** (`geckolib.pw.toml`) |
| More Hitboxes | Revival | **no**. MIT; it has NeoForge 1.21.1 builds (1.9.4-alpha, 2026-03-31). In a Revival port, Monster Expansion's parts, already the pack's base for boss parts, would replace it |
| TerraBlender | Revival | **yes** (`terrablender.pw.toml`) |
| Simple Library | Legacy | bundled inside Legacy's jar |
| JEI | Legacy, optional | in the pack, reading plugins only |

The recommended source, Legacy, needs none of the four.

## 5. Order of work

1. **Slice 1, data only** ([#2531](https://github.com/cybersicilian/exilecraft/issues/2531)): add the Legacy jar through packwiz; ledger rows; datapack cuts (dodo, moa, mammoth entity,
   gear, scarab gem, Legacy's own Anu summoning and fight) and loot merges; Systema rows (`species.csv`, `genera.csv`, `flora.csv`, then
   `gen_systema.py --check`); bestiary pages; rockhound specimen rows; Species dig-site loot; fossil ore placed in the
   Banded Scarps and badlands; frozen remains in the Tusk Steppe permafrost. Done when `gen_systema.py --coverage`
   and `plant_names.py` report no unnamed `fossilslegacy` creature or plant.
2. **Slice 2, the fork (`mods/fossils-legacy/`)** ([#2532](https://github.com/cybersicilian/exilecraft/issues/2532)): frozen mammoth remains revive a `naturalist:mammoth`; revived
   animals eat at the pack's troughs (#2357); herd animals join the livestock genome (#316).
3. **Anu, the boss** ([#2533](https://github.com/cybersicilian/exilecraft/issues/2533)): the Weighing Hall, the Canopic Heart
   chain, his rig and fight in `mods/exile-frontier/.../boss/`, Feathergold, epithet and bestiary rows (§ 6).
4. **Later:** GeckoLib remodels in the pack's look (the 3D-models work, #1838) and, if Ian
   wants more animals, single Revival animals lifted from its MIT code with art of our own.

## 6. Anu, the pack boss

Full plan: [docs/bosses/27-anu.md](../bosses/27-anu.md), in the house format. In short:

| | |
| --- | --- |
| Act | 5, a side boss beside the Slag Regent and the Gale Orrery; levels 36 to 45, fought at 42 |
| Arena | **The Weighing Hall**, a sunken pyramid in a Soul Sand Valley among vanilla Nether fossils: 44 by 44, six fossil-rib pillars for cover, the forty-two Assessors along the walls |
| Summon | **The Canopic Heart**: a mummified heart fragment from the hall's outer tomb, analysed and cultured at the culture vat (this plan's chain), then set in the left pan of the altar's scales |
| Silhouette | A gaunt piglin god seven blocks tall in tar-black linen under a beaten-gold tusked mask with a sun disc, floating, a balance beam across his shoulders with his glowing heart in one pan and a feather in the other |
| Material | **Feathergold**, role *Weighing*: five hits on the same side of a foe stagger it and strike half again as hard; a hit on the other side clears the stack |
| Body verb | **Tip his scales**: the beam leans toward the side of him that took more damage; ground the heart pan and the heart spills, his one real wound (×2.5). Revived animals' bites count, so the fossil chain pays off in the fight |
| Breakable parts | Mask (cracks off in phase 2), both tusks (each ends Gore on its side), the left arm (a stump in phase 3, ending the Ankh Sweep there), the pans' chains; the beam is a clang part |
| Epithet | **Exhumed Pharaoh** (a named person takes a title) |

His rows go in [epithets.md](../bosses/epithets.md) and the side rungs of [the ladder](../bosses/README.md). He stays
off the Reckoning Board, as side bosses do.

## Ian's calls

1. **Ask Revival's authors** for permission to ship a trimmed 1.21.1 port of their art. A yes would let Revival
   replace Legacy later, with its 66 animated animals. Default: no ask; Legacy stays.
2. **Anu's epithet:** *Exhumed Pharaoh* is the default. Epithets are often Ian's pick.

### The Prehistory dimension and Legacy's structures (Ian, 2026-12-13, #2531)

Found while reading the 1.4.9 source, not in this plan: Legacy has a **Prehistory dimension**
(`fossilslegacy:prehistory`, reached by a Time Machine fed a Prehistoric Coin) and overworld structures. Ian: **keep
the seven structures as ruins and cut the dimension.** Built 2026-12-13, not compiled and not booted.

- **The dimension is closed** by Exile Core's dimension lock (`exile/dimension_locks/fossils_prehistory.json`,
  `closed`), so nothing carries a survival player there. The Time Machine and the Prehistoric Coin are cut in the
  ledger (`fauna.csv`), in `ledger_cuts.json` and in the hidden tag. The revived animals live in the overworld.
- **The structures stand as ruins.** Legacy registers eight ids for the seven places: `academy`, `lab`,
  `weapon_shop`, `machu_picchu`, `mayan_city` and `small_mayan_temple` (the Mayan temple), `moai`, `totem_pole`.
  All are in `#exile_wilderness:stands_as_ruin`: Exile Wilderness weathers a tagged structure as each chunk of it
  is laid (`world/ruin/StandingRuins`, by `StandingRuinMixin` on `StructureStart.placeInChunk`): doors, glass, beds,
  cloth and lights mostly gone, worked timber rotted through in places, masonry cracked, mossed and vined. Chests,
  machines and anything else that holds something are left as set, so the lab's analyser and culture vat are
  salvage. The tag works for any mod's structure.
- **From the Frontier out** (`rings/structures.json`, all eight at `frontier`): the revival chain is Act 3, and the
  lab holds its machines.
- **Left for the Mac (needs the jar):** `tools/worldgen/structure_spread.py` to thin the eight sets on the ball; the
  structures' chest loot through `structure_loot.py` (the weapon shop's holds the cut ancient gear); names for them
  in `landmarks/adopted.json`.

