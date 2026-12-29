# System: body, wounds, sickness and body temperature

What it is: the player's body as Exile Core keeps it. Part health comes from First Aid (head, torso, arms, legs); Core
places its own hurts (`HitLocator`), tracks wounds that infect when left untreated, treats them from the hand (bandage,
splint, the flasks), and holds seven sicknesses, each with a source in one system and a cure from another. Around them:
grime and hygiene, continence, metal load, radiation dose (Geiger counter), area exposure (depth, thin air), Resonance
visions, and body temperature from the room climate (#3304). The corner figure and the Ledger's Body page show it all.
Docs: [body-temperature.md](../body-temperature.md), DESIGN-CALLS § "Body follow-ups, #80", § "Core umbrellas, wave 3
core-a2", § "Radiation sickness: the iodine draught". Code: `libs/exile-rules` `rules/body/` (pure rules, unit-tested in
`BodyTest`), Exile Core `body/` (`ExileBody` is the one API), `alchemy/AlchemyInstants` (draught cures),
`food/CookingPerks` (the remedy dish), `ledger/client/BodyPage`.

Status 2026-12-11: about 70% (all rules and callers written and landed; nothing of the last batches compiled or seen in
a client). The last 20% is Ian's build and play check; the rest is listed below.

## Sicknesses and their cures

| Sickness | Source | Cure | Where the cure is applied |
| --- | --- | --- | --- |
| Food poisoning | spoiled meals | purging draught (Alchemy) | `AlchemyInstants` "purge" |
| Lung sickness | pollution | a bed in a good home | `BodyEvents` on waking |
| Infection | wounds left untreated | Fever tonic or any dish a Remedy Cook made | `AlchemyInstants` and `CookingPerks.mend` |
| Resonance sickness | Arcana machines unshielded | a town healer (the Mender) | `ExileBody` healer cure |
| Radiation sickness | fission, Alex's Caves | iodine draught (Alchemy) | `AlchemyInstants` "purge_radiation" |
| Pressure sickness | the Deep, the Welkin's thin air | sleeping in a sealed room | `BodyEvents` on waking |
| Metal poisoning | mercury and arsenic in food | charcoal draught (Alchemy) | `MetalLoad` |

## Field medicine

Hold Use for two seconds to treat yourself, or use the matching herb on a friend. The Body page shows the herb beside each illness and marks a dose already taken. Hover over the herb for its source. Each dose halves the time left once per bout. Interrupting treatment, repeating a dose or picking the wrong herb costs nothing. Successful care trains Warding.

| Gather | From | Treats | Relief until recovery |
| --- | --- | --- | --- |
| Yarrow | Oxeye daisy | Infection | Halves the penalties to speed and healing |
| Meadowsweet | Lily of the valley | Food poisoning | Halves the healing penalty and stops fresh bouts of nausea from this illness |
| Chime lily | Allium | Lung sickness | Halves the loss of maximum stamina |

**Fever tonic** cures infection. Fill a clay cauldron with water over a lit campfire. Leave one yarrow unground. Grind one meadowsweet and one chime lily fully in the mortar. Stir all three in, work the bellows and bottle the tonic. It pauses infection buildup from untreated wounds for five minutes at base strength. Dress each wound before time runs out. A hit can spoil a bandage.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every sickness has a source and a cure that is applied in code (no cure only on paper) | Done 2026-12-11 (be3d9dea): infection's medicinal dish was the last; a Remedy Cook's dish now cures it (`RemedyDishGameTest`) |
| 2 | Wounds: hit location, bandage and splint from the hand at Act 0, infection from untreated wounds, First Aid's screen unbound | Done in code (#80, closed); bandage and splint are on the Landfall advancement tab |
| 3 | First Aid's medicines are Core brews (painkilling draught, stimulant flask) | Done in code (#1796) |
| 4 | Hazard doses: radiation (Geiger counter, Alex's Caves), area exposure, metal poisoning, grime and hygiene, continence | Done in code (#875, #1037, #1169, #2953, #981, #773) |
| 5 | Body temperature: one chill/heat need from the room climate, diegetic tells | Code landed (f70657e0); drink tags and clothing pips are Antigravity's; compile and the frost/sweat check are Ian's build, #3304 (the temperature lane owns it) |
| 6 | Shown, not told: the corner figure, sickness tint and the Ledger's Body page with each cure | Built; seen in a client only before the 12-09 batches |
| 7 | Compiled and tested: exile-rules `BodyTest`, `BodyHeatTest`; GameTests `BodyCallersGameTest`, `RadiationGameTest`, `GrimeGameTest`, `AreaExposureGameTest`, `GeigerCounterGameTest`, `DeepGameTest`, `RemedyDishGameTest` | Ian's build (plan-100 row "Run BodyHeatTest plus body GameTests") |
| 8 | Play check in a client: take a wound, use a draught, catch food poisoning and cure it | Ian, #2489 |

## Waiting on

- Ian's build: outcome 7, and #3304's compile.
- Ian in a client: outcome 8 (#2489), outcome 6.
- Antigravity: #3304's drink tags and clothing pips.
