# The bestiary format

The Artificer's Bestiary (design bible: "Combat skills, the bestiary and the map") is one book, owned by Exile Core
(#19). Every mob and boss from every mod has one page, and the page is one JSON file:

    data/<namespace>/exile/bestiary/<entity path>.json

The file is named after its entity. The record that reads it is `com.cybersicilian.exile.rules.bestiary.BestiaryEntry`
in `libs/exile-rules` (pure Java, tested in `BestiaryEntryTest`). Exile Core's `bestiary.BestiaryBook` loads every
namespace's pages through it on each data reload: a file that does not parse or is invalid is an error in the log and
is skipped, an entity id that does not exist is a warning, and one warning lists the living entity types (anything
but `MobCategory.MISC`) that have no page.

## Fields

| Field | Required | Meaning |
| --- | --- | --- |
| `entity` | yes | The entity type id, `namespace:path` |
| `kind` | no (`monster`) | `monster`, `boss`, `creature`, `critter` (an animal that fits a jar, a cage or a bucket) or `townsfolk`: picks the default stages, the page's look and the filter it answers to |
| `act` | no (0) | The act the creature belongs to, 0 to 12 |
| `level` | no (act x 100, at least 1) | Its usual Exile level, 1 to 999. Once the player has studied one in the flesh (a kill, a sketch), the page shows that one's own level (Core's `exile_core:mob_level` tag) instead |
| `habitat` | yes | One id or a list: dimensions, biomes or structures where it is found, or `#` biome or structure tags. It also decides whether a world shows the page at all (below), so list every place |
| `drops` | no | The loot table the drops page lists (`namespace:entities/<path>`) |
| `weaknesses` | no | Damage kinds it takes more from (`blunt`, `blades`, `piercing`, `ranged`, `fire`, `cold`, `lightning`, ...) |
| `resistances` | no | Damage kinds it takes less from |
| `prey` | no | What it hunts, for a creature whose goals don't say (below): entity ids, `#` entity tags, `minecraft:player` for people |
| `flees` | no | What it runs from, in the same way |
| `lore` | no | Translation key of the lore line; its stage is the one that shows the account |
| `behaviour` | no | Translation key of the behaviour note |
| `stages` | no (by kind) | What each study count reveals, see below |

The name and the sketches come from the entity: its translation key, and its own model, drawn in pencil
(`bestiary/client/BestiaryPlates`). No page needs a picture file.

**Watercolour by study (Ian, 2026-12-07).** The more a creature (or a plant, or a mineral) is studied, the more of its
sketch is painted in watercolour of its own colours, under the pencil. The wash follows `StudyTrack.progress()`: 0 at the
first unlock (a bare pencil sketch), rising with every study, 1 when the page is full. A light wash is a few pale,
grey-leaning blotches; more study spreads them over the body, truer and deeper in colour, with the darker pooled rim and
grain of a dried wash, while the hatching gives way to the paint. Each sketch on a page is washed as far as its own
creature is studied (a predator in the ecology row by its own page, you and the people fully), in tenths
(`PlateInk.wash`), one shader pass per depth. The paint is the `Wash` uniform of `exile_core:sketch` (`SketchFrame`);
other pictures drawn with it (room sketches) stay in pencil.

Three tables hold a page's words, and `python3 tools/bestiary/gen_accounts.py` writes them to
`assets/exile_bestiary/lang/en_us.json`:

- **`tools/bestiary/accounts.csv`** (`of`, `account`): the account, two or three sentences in the voice of a learned,
  dry field naturalist. `of` is a scientific name (every page of that taxon) or an entity id (one page). Say what the
  creature is, what is strange about it and what scholars make of it. Never say what it drops, yields or is used for:
  the page's icons do that. No game words (mob, spawn, block, level), no "you", no real places or people.
- **`tools/bestiary/anatomy.csv`** (`of`, `part`, `term`, `note`): anatomical highlights pointed at the sketch, each with
  a dry comic remark. `term` is the body part's plain name ("Horns", "Forked tongue", "Dorsal fin"), the same on every
  creature that has it; Latin only where it is the working word (elytra, telson) or the joke needs it. `part` is one of
  `head`, `eye`, `mouth`, `neck`, `arm`, `wing`, `back`, `belly`, `leg`, `foot`, `tail`; `of`
  is an entity id, a scientific name or any rank of the lineage (a joke a whole family shares). The closest rank's note
  wins for each part, up to four on a page.

- **`tools/bestiary/traits.csv`** (`id`, `name`, `meaning`): the scholarly name of each shared trait and what it means
  in one plain sentence (below).

`--check` fails when the file is stale, a page has no account or fewer than three notes, an account talks of drops, or
a trait is in only one of `traits.csv` and `BodyTrait`.

## Stages

A study is a kill, a sketch (the sketching kit studies without killing) or a catch. Each stage is
`{"at": <studies>, "reveals": [...]}` with `at` rising; the reveals are `name`, `sketch`, `habitat`, `taxon`, `size`,
`level`, `health`, `poses`, `traits`, `drops`, `weaknesses`, `resistances`, `behaviour`, `ecology`, `lore`, each in one
stage only, and only for data the entry carries. The default order is name and sketch, then habitat, scientific name,
size and level, then drops, poses and traits, then weaknesses, resistances, habits and predators and prey (`ecology`),
then the account (`lore`).

Five reveals come from the creature itself, so a page whose `stages` don't list them still has them: `taxon` (the
lineage) and `size` (the diagram) ride with `habitat` (or the first stage), `poses` and `traits` with `drops` (or, with
no drops, with `habitat`), and `ecology` with `behaviour` (or, with no habits, with `drops`). `health` carries the
attack damage and armour too.

Defaults when `stages` is left out, trimmed to the fields the entry has:

| Kind | Stages at |
| --- | --- |
| monster | 1, 5, 10, 20, 30 |
| boss | 1, 2, 3, 5, 8 |
| creature, critter | 1, 3, 5, 10, 15 |
| townsfolk | 1, 2, 3, 4, 5 |

Exploration speeds the fill: each study counts for `1 + exploration.bestiary` (the skill's flat bonus, +50% at 99),
and the Exploration 99 unlock fills a page in one study. Reaching a stage is a first (`bestiary:<entity>:<stage>`,
`BestiaryEntry.firstKey`) that pays Exploration XP five times the first time, through `ExileXp.awardFirst`.

## The Systema: every creature's scientific name

Every mob in the pack has a scientific name, page or no page, kept in one table so kin across mods share a genus
(`libs/exile-rules` `bestiary/Systema` and `Taxon`, tested in `SystemaTest` and `SystemaDataTest`).

- **Source:** `tools/bestiary/genera.csv` (genus, kingdom, class, order, family) and `tools/bestiary/species.csv`
  (entity, taxon, forms). `forms` lists suffixes of entities that share the taxon: a butterfly's caterpillar,
  chrysalis and egg.
- **Generated:** `python3 tools/bestiary/gen_systema.py` writes Exile Core's
  `data/exile_core/exile/taxonomy/genera.json` and `species/<namespace>.json`. `--check` fails when they are stale,
  and also when a ledger keeps a creature (a `mob:` row of kind mob, boss or miniboss, not cut or hidden) that has no
  name, or no page of its own or of a named kin, or when a page has no name (2026-12-07: Ice and Fire was pinned with
  none). A ledger row that is not a creature of its own (a projectile, a named Bogged) goes in `NOT_MOBS`, a creature
  left without a page on purpose in `PAGELESS`, each with a reason; our own mods' rows count once the entity is
  registered.
  `--coverage <mods dir or jars> --log <a pack boot's latest.log>` checks names and resolvable pages for entities
  with a spawn egg or a bestiary page in the jars, plus every non-MISC entity type the boot logged (Core's "living
  entity types have no page" line), which catches creatures with no spawn egg. Every creature is named, not every
  entity (Ian, 2026-12-01): seats, targets and shed tails go in `NOT_MOBS` with a reason. Run it with `--log`
  whenever a mod with creatures joins the pack; a spawn-egg-only scan missed Goety's eggless summons and the
  multipart segments.
- **Names:** "Genus species", or "Genus species subspecies" for a regional form. Biome variants are subspecies of
  the mob they vary: the zombie is *Necrosus vulgaris*, the Gelid *Necrosus vulgaris glacialis*, the desert creeper
  *Displodia sibilans deserti*. Real animals keep their real names (the grizzly is *Ursus arctos horribilis*).
  Castes, life stages, colour morphs and summoned copies share their species' name (every Umvuthana is
  *Larvatus solaris*), and the book lists them as kin.
- **The tree:** real kingdoms where they apply (Animalia, Plantae, Protozoa), and the pack's own kingdoms for the
  rest: Necrota (the undead), Animae (spirits), Vacua (the End's), Sidera (star-born), Elementa (blazes, breezes,
  ice cores), Inferna (the Nether's), Sculcata (the Deep Dark's), Fae (the fair folk), Machinae (golems, class
  Golemata) and Automata (clockwork and engines that act of themselves; Ian, 2026-12-13: automata are a kingdom of
  their own, and 2026-12-14: the clockwork class Artificia, the old artificer order's engines, moved into it from
  Machinae. Its other class, Elaterata, holds the Artificers' wardens, genus *Vigilator*, which sit cold until a
  cell wakes them). A name sits at one rank only, and each family under one order.
- **What the book shows:** the page reveals the full name at the habitat stage, with the lineage (kingdom to
  species) drawn as a tree whose last branches are the kin studied so far, each of which opens its page. The client
  reads the lineages from `assets/exile_core/systema.json`, which `gen_systema.py` writes too.

## Traits, predators and prey

Nothing here is written page by page: the server makes one body of each creature that has a page, a few a tick once it
has started (and again when data reloads), reads it and drops it (`bestiary/BestiaryNature`). The bodies are never in
the world.

- **Traits** (`BodyTrait`, rarest first): what a body or its habits share with others, under a scholar's name. Daylight
  sets it alight: the *Flamma Reflex*. It hears through the ground: *Seismic Audition*. A trait is a rule over the
  creature (its type tags, its goals, its navigation), and the entity tag `exile_core:trait/<id>` gives it to a
  creature the game can't tell it of (a venomous bite). A habits line doesn't repeat a trait. A new trait is one line
  in `BodyTrait` and one in `traits.csv`.
- **Hunts and flees** are what the creature's target and avoid goals would choose among those bodies, plus its page's
  `prey` and `flees` for creatures that choose another way (frogs, axolotls, piglins, bosses). Something that only
  fights back doesn't hunt you. **Hunted by** is read back from the hunters (`Ecology` in `libs/exile-rules`, tested in
  `EcologyTest`).
- **Packs**: the fewest and most that spawn together anywhere in this world, from its biome and structure spawn lists.

The client gets only the creatures the player has studied by name; the rest of those this world can hold are a count.

## The book in play

- **Studies** are kept per player (attachment `exile_core:bestiary_studies`, kept through death). A player's kill of a
  creature is `studies_per_kill` studies (default 1); the sketching kit (use on a creature in sight, within
  `sketch_reach`) is one study without killing, then `sketch_cooldown_ticks`, and wears out (64 uses).
- **On a lectern** (#242, `bestiary/BestiaryLectern`): the Artificer's Bestiary goes on a lectern like any book
  (`#minecraft:lectern_books`); using the lectern opens the Bestiary, each reader's own pages; sneaking with an empty
  hand takes the book back.
- **Catching** a critter whole is one study too (#414): an item in `#exile_core:critter_catchers` (Supplementaries'
  jar and cage, the water bucket for fish, axolotls and tadpoles, Bok's butterfly nets) used on a creature that is
  then taken, not killed (`bestiary/CritterCatch`). A mod's net or trap joins by the tag.
- **A fish on the line is one study** (#2709, `fishing/FishRecords`): any rod, Night Lines included, not a machine's fake
  player. The fish's creature is read from Tide's fish file (`display_data.entity`, else the fish's own id;
  `fishing/FishBook`) and folds to its species' page as a kill would. Tide's fish are creatures with models of their
  own and spawn in rivers, seas and caves, so a sketch or a kill studies them too; the line is just where most are met.
  The catch's length (`tide:fish_length`) is kept as the angler's best of that species (attachment
  `exile_core:fish_records`, kept through death).
- **The butterfly net catches every critter** (Ian, 2026-12-02; `critters/CritterNet`): an empty net in
  `#exile_core:critter_nets` swung at any creature whose page is `kind: critter` takes it whole. Bok's own
  butterflies still go into Bok's per-species nets (the net's own catch goes first); anything else becomes
  `exile_core:netted_critter`, Bok's full net holding the creature as it was saved. Using it lets the critter go
  ahead of you and gives the empty net back; with a jar, cage or water bucket in the other hand the critter goes
  straight into it (one study, not two). A plain net burns on a creature that doesn't burn (Bok's burnt net); a net
  in `#exile_core:fireproof_critter_nets` holds it. Someone else's tamed critter can't be netted.
- **Foods are found by offering them** (`bestiary/Diet`): a creature's foods are the items it breeds on
  or follows (read with its traits). A player learns one by using it on the creature or when the creature comes to it
  in hand; each new one is a study, so a page can be filled by husbandry. The page shows the known foods and a `?` for
  the rest, and a full page shows them all. Known foods are kept in `exile_core:bestiary_studies`.
- **Reaching a stage** pays `study_xp` (default 30) Exploration XP, five times over the first time, with a page-turn
  sound (no text: the Ledger shows what was learned). The numbers live in `config/exile_core-bestiary.toml`.
- **Reading it**: the Ledger's Bestiary spread lists the creatures you have studied, by name, each over a bar to its
  next unlock, with a species' variants folded under their parent (below), then a locked `???` row for each other creature this world can hold, with studied of total over a bar in the
  header. The Artificer's Bestiary item opens the Ledger on that spread. The server sends only the fields a page's
  stage has revealed (for unstudied creatures, only their count) and what each later stage will reveal.

## The page

`bestiary/client/BestiaryPage` draws the selected creature's page from a `BestiaryView.Page`:

| Part | Field | What it is |
| --- | --- | --- |
| Title | `name`, `taxon`, `level`, `health` | The name and Latin name, the kind, the level as skull pips against yours (grey below your band, white on it, yellow a band above, red two or more; the number on hover, #2475), and icons with figures for health, attack damage and armour |
| Unlock track | | One segment per stage (`StudyTrack` in `libs/exile-rules`), the one being filled part full, with the studies it has and needs; on hover, what each stage reveals |
| Sketch | `sketch`, `weaknesses`, `resistances` | The model in pencil over a watercolour wash that deepens with study, with a harm icon per weakness and per resistance called out from it (`tools/textures/stat_icons.py` draws `ledger/harm/<kind>`) |
| Size | `size` | The creature beside you, on one scale, against a ruler in blocks |
| Lineage | `taxon` | The tree from kingdom to species, with its studied kin |
| Anatomy | `poses` | Up to four notes beside the sketch, each joined by a line to the part it names (`BestiaryAnatomy`), and the creature from the front, side and back |
| Range | `habitat` | An icon per biome, structure or dimension (`BestiaryRange`), its name on hover |
| Drops | `drops` | The items of its loot table (`BestiaryDrops` and `Drops`), each with its count and chance; a click opens what it is used for in the Ledger's recipes |
| Traits | `traits` | Over the habits, each trait's icon and scholarly name; on hover what it means and how many you have studied share it, and a click lists them |
| Habits and uses | `behaviour` | The behaviour line, over a row of icons for what the creature is good for (`BestiaryUses`): the foods you know it likes (above), whether it can be tamed, ridden, shorn, milked or carried in a bucket, its pelt and its trophy. They are read off the creature, so no page lists them |
| See also | | After the uses: your books about it, and the skills you have trained that it feeds; under them, the creatures you know from the same grounds. Each opens what it names |
| Account | `lore` | The account |
| Predators and prey | `ecology` | A row under both columns (`BestiaryEcology`): what it hunts, what hunts it and what it flees, each a small sketch that opens its page (you among them), `+n` for the rest, and how many keep together |

A part that is not learned yet is an empty frame in its place, with its icon or name and a bar of the studies it
needs (`7/20`), so the page shows what is left and how far off it is.

Core ships most other mods' pages (Exile Frontier ships its oceans' and the deep's); each of our own mods ships its
own.

## Finding a page

The search line works before the first study in all three books. When no learned entry matches, the exact common
name of a locked entry gives a study hint. Try Cassowary, then sketch one and search again. The locked index carries
only ids from the server's eligible pages. It contributes no studies, details or extra rows to the totals.

`ledger/client/ListSearch` is the search line and filter icons that every list in the Ledger has: the Bestiary (kind;
more to learn or fully studied), the Library, Places, Fish, History, Brews and Keys. Every word typed must appear
somewhere in an entry (`rules/text/Search`; case and accents don't count): on a bestiary page, anything learned, such
as its name, any rank of its lineage, a place, a drop or a weakness. Icons of one group add up, and groups narrow each
other; an icon that would keep everything or nothing is left out. Ctrl or Cmd+F goes to the line, Escape empties it
first, and the wheel scrolls the list. A new list in the Ledger takes a `ListSearch` too.

## Variants

Creatures of one species (the same binomial in the Systema) nest under one header in the list, folded until its arrow or
the parent itself is clicked; a search shows every variant it finds. The parent is the only one that is no subspecies, or
vanilla's, or the one whose id the others build on (`Variants` in `libs/exile-rules`, tested in `VariantsTest`); while it
isn't studied, or when two mods have the same animal and neither is the parent, the header is the scientific name. To
nest a new variant, give it its parent's species in `species.csv`. `ledger/client/ListFold` draws and remembers the
folding, for any Ledger list.

## Every creature, and its forms

Every creature in the pack has a page: what hunts you, what you tame, what a jar, a cage or a bucket holds, the fish in
the water, what a spell raises. One page a species: a form that shares a page's scientific name and has none of its own
(a caterpillar, a chrysalis, a summoned copy, a size, a colour) counts its studies on that page (`Systema.page`, read by
`BestiaryBook.of`). Where several pages share the name, it is the one whose id the form's builds on, else vanilla's, else
none (one stranger is not another). A form that fights or lives in its own way (a queen, a boss, a caste with a job) gets
a page.

Left out on purpose: what is cut or hidden in the ledger (Ars familiars, Immersive Engineering's gunners), what nothing in
the pack spawns (the zombie horse, Twilight Forest's Adherent, cubes and plateau placeholder, NTGL's example brahmin and
raider, Iron's Artifice's gunslinger, Celestisynth's scrapped Veilguard; Goety's raid-only preacher, ripper and trampler with raids off, its hostile mossy necromancer and skeleton villager servant, Goety Delight's soul lich: DESIGN-CALLS, #1766), Ars Nouveau's Lily and Nook (dogs only its
Patreon supporters can summon), and things with a body that are not creatures (`NOT_MOBS` in `gen_systema.py`). Each
pageless creature the ledger keeps is in `PAGELESS` with its reason.

## Which creatures a world shows

A world's biome layout is fixed when it is made: before any terrain exists, each dimension's generator already says
which biomes and structures it can ever have. Once the server has started, Exile Core reads that
(`bestiary/WorldRange`, read again when tags reload) into a `SpawnRange` (`libs/exile-rules`, tested in
`SpawnRangeTest`): the dimensions, the possible biomes and their tags, the possible structures and their tags (a
structure counts only where one of its own biomes is possible), and every entity that those biomes' spawn lists or
those structures' spawn overrides name, with biome and structure modifiers applied.

A page is left out of the book, and out of its total, when the creature is in none of those spawn lists **and** every
id in its `habitat` is one the game knows but this world lacks. The check errs toward keeping pages:

- an id the game does not know at all (a typo, a mod's spawn rule name) keeps the page;
- a dimension id is present whenever that dimension is, so a mob that comes from an event, a conversion, a summon,
  a spawner or a boss altar keeps its page by naming its dimension (`minecraft:overworld`);
- a creature the player has studied anyway (a spawn egg) always shows.

So a mob that only spawns by code, not by a biome's spawn list, needs a dimension or a structure in its `habitat`.
The server log says how many biomes and structures the world can hold.

## The Herbarium and the Lapidary

Two more pages of the Ledger's nature chapter, in the Bestiary's form (#1416): the Herbarium has a page for each plant,
fungus, seaweed and coral, the Lapidary for each gem, ore, mineral and rock. `Specimen` (`libs/exile-rules`, tested in
`SpecimenTest`) is one page, `bestiary/SpecimenBook` reads `data/<namespace>/exile/cabinet/*.json`, `Specimens` counts
the studies into the Bestiary's own record, and `client/SpecimenPage` draws both books. The frames, progress bars,
lineage and notes are the Bestiary's (`StudyInk`, `PlateNotes`, `PlateInk`), and so are the search and filters.

- **A study** is the first of it picked up in a day (not one another player threw down), or a sketch of it where it grows
  or lies with the sketching kit. A gem cut by Apotheosis counts as its mineral (`GemStacks`).
- **What a study shows**, at 1, 2, 4, 7 and 10: the name and sketch; where it is found, its lineage and a mineral's
  hardness; its parts, its other forms and the notes on its sketch; its habit and uses; its account. `study_xp` pays as
  it does for a creature.
- **The page**: the sketch (`SpecimenScene`: a young tree of its own log and leaves, a crop in full growth, a crystal on
  its rock, an outcrop, else the item), washed in watercolour as far as it is studied (above), with up to four notes; the lineage with its studied kin; the forms strip (a
  crop's stages, its items, the cut gem, the plant in a pot); the Mohs scale, with what it scratches on hover; where it is
  found; its items, which a click opens in the Ledger's recipes; the habit, over icons for what it is good for (eaten, composted, burned,
  what it does set as a gem and how it is grown) and the skill it feeds; what else grows in the same places; the account.
- **Grass and shrubs go unlabelled until studied** (Ian, 2026-12-04): a page of kind `wild` (grass, ferns, vines, moss)
  or `shrub` shows its Latin line on Jade's panel and the item's tooltip only once the player's page has reached its
  lineage stage (`Specimen.Kind.namedByStudy`, `bestiary/PlantLatin`, which sends each player the names they have yet
  to learn on joining, on a reload and when such a study reaches a new stage). Trees, flowers, crops, fungi, water
  plants and minerals wear their names from the start.
- **Tables** (`tools/bestiary/`): `flora.csv` (`ids`, `name`, `kind`, `taxon`, `found`; one page for a taxon),
  `minerals.csv` (a gem's blanks come from `docs/progression/gems.json`), `cabinet.csv` (`id`, `habits`, `account`) and
  `cabinet_notes.csv` (`of`, `part`, `term`, `note`; `of` is a page, or a genus, family, class or kind for a note they
  share; `term` is a plain, shared name, as in `anatomy.csv`). `gen_cabinet.py` writes the book files and `assets/exile_cabinet/lang/en_us.json`, and leaves out an item the
  ledger cuts, hides or merges. `--check` fails on a stale file, a page without words or three notes, or talk of drops.
  The accounts follow the Bestiary's voice rules above.

To add a plant, give it a row in `flora.csv` (and its genus in `genera.csv`), a row in `cabinet.csv` and three notes, then
run `gen_systema.py` and `gen_cabinet.py`; to add a mineral, the same in `minerals.csv` with `gen_cabinet.py` alone.

**Finding what has no page.** An item no page lists teaches nothing when it is picked up or sketched, and says nothing
about it. After adding a mod with plants or ores, run `python3 tools/bestiary/cabinet_gaps.py <instance>/mods` and then
`gen_cabinet.py --check`. On 2026-12-17 Ian met both faults in play: agave and the loose ore samples were never listed,
and 76 plants (nearly all HarvestCraft 2's) stood in `flora.csv` but the book had not been written again since.
The list also takes in blocks drawn as crossed planes, since some plants carry no plant tag, and (third) every block a
worldgen file places by name, since most rocks carry no ore tag: that is how the Sift's ores, the Moon's rock and ice
came to have pages. Soil, masonry, cooked or cut food and crafted gems on it need none, nor does a crop's bare block,
which is sketched as its seed.

**Parts and kin** (Ian, 2026-12-17: "Make sure everything, like agave, grass, etc. has a page", and similar pages related).
A page is named for its species, so Short Grass, Tall Grass and the grass block are all Bluegrass. List a plant's sapling,
seed or log in `flora.csv`, and its other parts teach it by name (`exile-rules` `bestiary/Kinship.parts`): leaves, logs,
bushes, and the block, carpet or fan of a listed item. The **other looks** of a listed block or part teach its page as
well, in both books (`Kinship.looks`): every item tag `chipped:*` or `<mod>:chipped/*` is one block with all it can be
recut as, and when just one page is known among its members, the rest teach that page. Nothing is listed by hand, and no
look takes a place on the page. The tags are bound only after `SpecimenBook` has loaded, so this step waits for
`TagsUpdatedEvent` (`SpecimenBook.onTags`). The lineage box links up to 12 studied pages, nearest first: the
genus, then the family and the order, or the class when nothing stands nearer; hovering a link names the rank they share.

## The fish gallery

The Nature chapter's Fish page (`ledger/FishingPage`, `ledger/client/FishGallery`; #350, #2709) is the line's own
book beside the Bestiary, Herbarium and Lapidary: every species caught out of every fish in Tide's data, with a bar;
search and water filters; each row the fish's icon, its best length and its bar to the next Bestiary stage; a "???" for
each not yet caught. The fish picked stands on the right in the Bestiary's ink (its own creature's model,
`BestiaryPlates`, side on; Stardew Fishing's fish, which have no creature, show their item), with its scientific name once
its Bestiary page shows the taxon, its best length against Tide's record, the Tide Reader's hours, weather and moon, and a
link that opens its Bestiary page. It is not a fourth Specimen book: the fish already have Bestiary pages.

## Held pages

Ian, 2026-12-13 ([#3457](https://github.com/cybersicilian/exilecraft/issues/3457)): a page ships only once its
creature exists. For our own mods, "exists" is read as a registered entity type (its `entity.<namespace>.<path>`
lang line). A page written ahead of its creature is **held**: `tools/bestiary/held.py hold <entity>` moves it to
`tools/bestiary/held/<mod>/<namespace>/<path>.json`, outside the mods' resources, and `release` moves it back.

- A held creature keeps its rows in `species.csv`, `accounts.csv` and `anatomy.csv`. `gen_systema.py` writes no name
  for it and `gen_accounts.py` no account, nor the notes filed under it alone, so nothing of it ships.
- `gen_systema.py --check` fails on a shipped page of ours whose entity is not registered ("hold it"), and on a held
  page whose entity is registered ("release it").
- Every other tool reads only the pages in the mods, so a held creature is in no census, budget or span. After a
  hold or a release, rerun both generators, then the census, budgets, spans and master list.

Nothing is held today: the 25 pages #3457 added are for entities that were already registered.

## Coverage checks

Run `python3 tools/bestiary/gen_systema.py --check`, `python3 tools/bestiary/gen_accounts.py --check` and
`python3 tools/bestiary/gen_cabinet.py --check`. The checks compare named forms and kept creatures against pages,
catch item collisions across the two specimen books, and require entries for ledger seeds, ores, marked plants,
cut gems and their kept roughs. A rough can have its own mineral page. A listed block with no item of its own
can be sketched directly if its page has a registered specimen.

For a pack change also run the jar and boot-log check above, `plant_names.py` and `cabinet_gaps.py` on the
instance's mods. Review the latter's candidates for new wild plants and rocks. The scan also finds food,
manufactured parts and variants of listed plants. Run `python3 -m unittest discover -s tools/bestiary`
for the regression cases.

## Checklist for a new mob

1. Register the entity and its attributes, renderer and loot table.
2. Add `data/<namespace>/exile/bestiary/<path>.json` and its `lore` and `behaviour` lang lines.
3. Name it in `tools/bestiary/species.csv` (adding a genus to `genera.csv` only when no existing genus fits), then
   run `python3 tools/bestiary/gen_systema.py`.
4. Give it (or its taxon) an account in `tools/bestiary/accounts.csv` and three or four notes in `tools/bestiary/anatomy.csv`,
   then run `python3 tools/bestiary/gen_accounts.py`. If it hunts or flees by anything but target and avoid goals, list
   `prey` or `flees` on its page; tag it `exile_core:trait/<id>` for a trait the game can't see.
5. In Exile Frontier, add the type to `BestiaryCheck.LIVING` so a missing page fails loudly.
6. Check the log after a reload: Core warns once, with names, about living entity types that have no page. Exile Frontier also
   keeps a hard error for its own mobs (step 5).
