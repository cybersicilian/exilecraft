# Names (#1540)

Ian (2026-12-01): "Names should use a combination of racial, syllabic, phonetic, and other generators to ensure a
massive diversity of names."

People and places in the pack are named by one engine, the same for townsfolk, merchants, raid chiefs, the Founding
Record, and the land and its landmarks. Every name mixes four layers, so no two towns read alike and a town of fifty
rarely repeats a name.

## The layers

- **Racial (cultures).** Each people names in its own tongue (docs/worldgen.md "Cultures"):
  - *Settler*, the survivors: plain names and compound family names (Mara Coldwater, Tobin Ashwell).
  - *Starwatch*, the astronomers: long open vowels, star-houses and "ap" lineages (Aelith Vael, Serion ap Lumor).
  - *Artificer*, the old order: clipped, brassy, Latinate (Fausta Corvinus, Torvus Aurex Ferrant).
  - *Hollowed*, the raiders: hard stops, bynames and titles (Grokvrag Gutbrand, Pell the Unrung).
  - *Adherent*, the faith of the returning Light (#2266): liturgical and Greek-sounding, saints' names and
    devotional houses, pilgrims named for the town they walked from (Photine Lampadas, Kyril of Phanaria, Thekla the
    Shriven). Grand Aester's people and the faith's clergy draw it (population `adherents`); a few townsfolk of the
    Settling and Frontier rings keep it.

  A **population** weighs the cultures: townsfolk are mostly Settlers with old-order names kept in some families,
  merchants travel and mix more, the Founding Record's order is Artificer with some Starwatch, raiders are Hollowed.
  With the population's `mixed` chance a person's family name comes from a second culture (Ysael Coldwater, Aurex
  Tamsin): heritage crosses.
- **Syllabic.** Syllables or morphemes in slots, each slot with a chance: Settler family names are a word and a
  landform or trade (Brack + wood, Salt + wright), Starwatch names a stem, a joining vowel and an ending.
- **Phonetic.** Sound by sound: each culture's onsets, nuclei and codas, syllable counts and endings for women and
  men, so a coined Hollowed name is all stops and a Starwatch one all liquids and open vowels.
- **Other.**
  - *Markov chains* trained on each culture's hand-written names make new ones in the same manner and never hand
    back one already on the list.
  - *Curated lists* keep the hand-written names in the mix.
  - *Derived words*: patronyms (Tobinson, ap Serion), surnames from a place (Ashford), a given name as a surname.
  - *Forms*: middle names, "of {place}", double-barrelled family names, "the {epithet}".

Within a culture each part (`given_female`, `given_male`, `family`, `land`, `place`, `byname`, `epithet`) is a weighted
mix of these generators. The shipped data gives well over a million distinct townsfolk names: 10,000 draws repeat
fewer than 3%, with thousands of distinct given and family names (`PeoplesTest`).

Every word passes the spelling rules before use: letters only (an inner hyphen or apostrophe allowed), no letter three
times running, no more than four consonant sounds or three vowels together, a coined word 2 to 14 letters, and no
word holding a denied piece (a list of slurs and crude words, so a chain never coins one). A word that fails is drawn
again.

## Place names

Ian (2026-12-01): "improve the namer to do more fantasy and unique names that also still feel grounded and practical."

- **`land`** is the word a river, wood, range or sea is named on. Settler land is country English, with the old words
  that read as fantasy because they are real (Witchridge, Wyrmcote, Drakeford, Barrowthorn); Starwatch liquid
  (Thirluin, Ysolde); Artificer clipped Latin (Severane, Octavant); Hollowed hard stops (Blightgorr, Drearmire).
- **`place`** is a settlement or landmark: the Settlers' by landform and trade (Kestrelhythe, Widowthorpe), the
  others' a land word. Always one word, so it reads as a word in town and on the map.
- Most draws are compounds of hand-picked beginnings and endings (thousands of them); a fifth or so are order-3 Markov
  words, a few come off the hand-written list. Nothing is coined sound by sound: sampled, those read as junk
  (Yyvythcara). Beginnings end in consonants so no vowels pile up.
- The deny list also keeps out metal names used as whole words (cuprum, ferrum) and names from well-known fiction.
- A glued form longer than 12 letters is set apart in two words ("Witchridge Bourne"); one longer than 10 whose ending
  has fewer than four letters leaves it off ("Silverhallow", not Silverhallowton). Both in `Voice.apply`.
- Exile Wilderness asks the engine through `world/places/PeopleWords` ("stem" to `land`, "place" to `place`, by the
  voice's id). `voices.json` keeps its own small tables only for tests and tools that run without Core, and the forms
  ("%s Fen", "Mount %s") that turn a word into a feature's name. One register (`geo/NameBook`) keeps names unique.
- A world saved with the register keeps the names it holds when this data changes. A held name then matches no draw, so
  its stem is the new first draw's: a village on that river may take a word that isn't the river's. New worlds are
  unaffected.

## Where it lives

- Engine: `libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/names/` (pure Java, compiled into Exile
  Core's jar). `Peoples` is the entry point: `person(population, sex, rng)`, `heritage`, `word`, `compose`, `namer`.
- Data: `mods/exile-core/src/main/resources/data/exile_core/exile/naming/`: `peoples.json` (populations, deny list,
  length limits) and `cultures/<id>.json` (corpora, parts, forms). Loaded by `exile_core.naming.PeopleNames`; until the
  first reload the jar's copy answers, so any thread can draw a name.
- Users: `FolkTraits` (townsfolk: a town's newcomers draw `townsfolk_<ring>` for the globe ring the town stands in, from
  Settler-heavy `townsfolk_wake` to Starwatch and Artificer `townsfolk_outlands`, following the land's `ring_voices`;
  `Peoples.local` falls back to `townsfolk` where there is no ring, #1542), `MerchantCircuits` (`merchants`), `RaidManager` (raid
  chiefs, `raiders`), `FoundingRecord` (`order` and `survivors`; the order's posts and towers take Artificer place
  names, villages Settler ones). A child keeps their parent's family name (`FamilyRules`), read from the custom,
  not the name's shape (#2516): `Peoples.named` says which words the form's `{family}` tokens drew (empty for "of
  {place}" or two given names), a townsperson keeps it (`Folk.family`), and the child's name is drawn with it fixed. Exile Wilderness's
  `LandmarkNames` names a landmark's founder and keeper in the landmark's culture (`compose(culture, "person")`, drawn
  from the landmark's seed), and Exile Commons' `TownNames` falls back to the Settler `place` part for a town the
  world's geography doesn't name (#1541). One naming table serves the whole pack; Wilderness's `voices.json` holds
  the forms its features are named in and fallback word tables.

## Data format

A part is a generator: a list of words, an object of word weights, or an object with a `kind`:

| kind | fields | makes |
|---|---|---|
| `list` | `names` (list or weights) or `corpus` (a corpus name or list of names) | a curated word |
| `syllabic` | `slots`: `[{"parts": [...], "chance": 0.3}]` | joined syllables or morphemes |
| `phonetic` | `onsets`, `nuclei`, `codas`, `endings`, `syllables` (`{"2": 5, "3": 2}`), `onset_chance`, `coda_chance`, `final_coda_chance` | a word sound by sound |
| `markov` | `corpus`, `order` (2), `min` (3), `max` (10), `novel` (true) | a new word in the corpus's manner |
| `derived` | `from` (another part), `forms` (`"%sson"`, `"ap %s"`) | a word made from another part |
| `mix` | `of`: generators, each with a `weight` | one of several, by weight |

A culture's `forms` are weighted patterns of `{part}` tokens; `person` is the whole name. A form always starts with
`{given}`, so the first word of anyone's name is what they're called and `FamilyRules` can take the last word as the
family name. A sexed part (`given_female`) serves that sex first, then the shared one (`given`).

A data pack adds a culture by dropping `data/<ns>/exile/naming/cultures/<id>.json` and naming it in a population in
its own `peoples.json` (a population by the same id replaces ours).
