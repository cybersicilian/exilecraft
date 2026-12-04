# The bestiary format

The Artificer's Bestiary (design bible: "Combat skills, the bestiary and the map") is one book, owned by Exile Core
(#19). Every mob and boss from every mod has one page, and the page is one JSON file:

    data/<namespace>/exile/bestiary/<entity path>.json

The file is named after its entity. The record that reads it is `com.cybersicilian.exile.rules.bestiary.BestiaryEntry`
in `libs/exile-rules` (pure Java, tested in `BestiaryEntryTest`); Exile Core will load the files through it, and until
then Exile Frontier's `BestiaryCheck` reads and validates them on every data reload, so a bad file is a startup error.

## Fields

| Field | Required | Meaning |
| --- | --- | --- |
| `entity` | yes | The entity type id, `namespace:path` |
| `kind` | no (`monster`) | `monster`, `boss`, `creature` or `townsfolk`: picks the default stages and the page's look |
| `act` | no (0) | The act the creature belongs to, 0 to 12 |
| `level` | no (act x 10, at least 1) | Its usual Exile level, 1 to 100. A monster spawned with Core's `exile_core:level` tag shows that instead |
| `habitat` | yes | One id or a list: dimensions, biomes or structures where it is found |
| `drops` | no | The loot table the drops page lists (`namespace:entities/<path>`) |
| `weaknesses` | no | Damage kinds it takes more from (`blunt`, `blades`, `piercing`, `ranged`, `fire`, `cold`, `lightning`, ...) |
| `resistances` | no | Damage kinds it takes less from |
| `lore` | no | Translation key of the lore line |
| `behaviour` | no | Translation key of the behaviour note |
| `stages` | no (by kind) | What each study count reveals, see below |

The name and the sketch come from the entity: its translation key, and `assets/<namespace>/textures/bestiary/<path>.png`
when the art lands (#14); until then the page draws the entity itself.

## Stages

A study is a kill or a sketch (the sketching kit, Act 1, studies without killing). Each stage is
`{"at": <studies>, "reveals": [...]}` with `at` rising; the reveals are `name`, `sketch`, `habitat`, `taxon`, `level`,
`health`, `drops`, `weaknesses`, `resistances`, `behaviour`, `lore`, each in one stage only, and only for data the
entry carries. The bible's order is name and sketch, then habitat, scientific name and level, then drops, then
weaknesses and resistances, then the lore line. A page whose `stages` don't list `taxon` reveals it with the stage
that reveals `habitat` (or its first stage), so pages written before the Systema stay valid.

Defaults when `stages` is left out, trimmed to the fields the entry has:

| Kind | Stages at |
| --- | --- |
| monster | 1, 5, 10, 20, 30 |
| boss | 1, 2, 3, 5, 8 |
| creature | 1, 3, 5, 10, 15 |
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
  `data/exile_core/exile/taxonomy/genera.json` and `species/<namespace>.json`. `--check` fails when they are stale.
  `--coverage <mods dir or jars>` lists every entity with a spawn egg that has no name.
- **Names:** "Genus species", or "Genus species subspecies" for a regional form. Biome variants are subspecies of
  the mob they vary: the zombie is *Necrosus vulgaris*, the Gelid *Necrosus vulgaris glacialis*, the desert creeper
  *Displodia sibilans deserti*. Real animals keep their real names (the grizzly is *Ursus arctos horribilis*).
  Castes, life stages, colour morphs and summoned copies share their species' name (every Umvuthana is
  *Larvatus solaris*), and the book lists them as kin.
- **The tree:** real kingdoms where they apply (Animalia, Plantae, Protozoa), and the pack's own kingdoms for the
  rest: Necrota (the undead), Animae (spirits), Vacua (the End's), Sidera (star-born), Elementa (blazes, breezes,
  ice cores), Inferna (the Nether's), Sculcata (the Deep Dark's), Fae (the fair folk) and Machinae (golems and the old
  artificer order's engines). A name sits at one rank only, and each family under one order.
- **What the book shows:** the page reveals the full name at the habitat stage, with the lineage (kingdom to
  species) down the margin and a kin line naming the other subspecies and forms studied so far.

## Checklist for a new mob

1. Register the entity and its attributes, renderer and loot table.
2. Add `data/<namespace>/exile/bestiary/<path>.json` and its `lore` and `behaviour` lang lines.
3. Name it in `tools/bestiary/species.csv` (adding a genus to `genera.csv` only when no existing genus fits), then
   run `python3 tools/bestiary/gen_systema.py`.
4. In Exile Frontier, add the type to `BestiaryCheck.LIVING` so a missing page fails loudly.
