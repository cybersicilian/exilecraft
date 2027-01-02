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

## Herbalism

Pick up a plant or sketch it where it grows. Hover over the bandage on its Herbarium page to read the effect after one study and the preparation after two. Making a new preparation also counts as a study. The harvested item shows the controls and any toxicity warning immediately.

Crouch and use the plant in your main hand on the station. A lit campfire dries a plant when your off hand is empty. Keep ginger, sunwort and rainleaf fresh. Dried herbs retain their species and can be carried or traded.

| Preparation | Station | Off hand | Skill |
| --- | --- | --- | --- |
| Fresh dose | Crafting stump | Empty | Foraging |
| Dried herb | Lit campfire | Empty | Foraging |
| Poultice | Crafting stump | Bandage | Warding |
| Tea | Lit campfire | Water bottle | Cooking |
| Salve | Lit campfire | Honeycomb | Cooking |
| Tincture | Alchemy bench, dried herb | Honey bottle | Alchemy |
| Draught | Alchemy bench, dried herb | Plain Fever tonic, consumed as the base | Alchemy |

Hold Use for two seconds or use on a crouching ally. Flickerroot can reach a downed ally directly. Bottled doses return the glass. First preparations train the skill shown above. A prepared tea and its matching field herb share the same once-per-bout relief.

Hover over the bottle on the Body page to see active preparations and medicine load. Each dose adds one point, concentrates add two, and toxic draughts add four. One point clears every 30 seconds online. At five points you suffer weakness. Doses above six, repeat doses and conflicting preparations are refused without consuming anything. Keep warming and cooling remedies apart. Use only one stimulant or sedative at a time. You can prepare foxglove, henbane and deadly nightshade at any Alchemy level. Check your medicine load before taking a dose.

| Plant | Preparation | Effect in play |
| --- | --- | --- |
| Aloe | Salve | Extinguishes flames and cools you. |
| Chime lily | Tea | Eases lung sickness once per bout. |
| Cinderbloom | Tea | Warms you from within. |
| Deadly nightshade | Draught | Suppresses poison and Wither. Weakens you for 45s. |
| Elderberry | Tea | Slows infection and lung exposure. |
| Flickerroot | Tincture | Revives a downed ally before the countdown ends. |
| Foxglove | Draught | Triggers adrenaline and refills stamina. |
| Frostspine | Salve | Numbs pain and cools you. |
| Garlic | Salve | Protects wounds from infection and wards off vampire bites. |
| Ghost fern | Tincture | Quiets Resonance visions. |
| Ginger | Fresh | Settles nausea from sickness. |
| Goldenrod | Poultice | Dresses a wound and improves healing at rest. |
| Gravebell | Tincture | Suppresses Wither. |
| Henbane | Draught | Numbs severe pain and stills visions. Briefly slows you. |
| Hibiscus | Tea | Cools you and restores some stamina. |
| Hyssop | Tea | Clears lung exposure before sickness sets in. |
| Juniper | Tincture | Washes away grime and clears poison. |
| Lavender | Tea | Dulls pain. Sleep soon for extra recovery. |
| Lemongrass | Salve | Repels insects and spiders. Halves bite damage. |
| Mandrake | Tincture | Numbs severe pain. Weakens and slows you for 30s. |
| Meadowsweet | Tea | Eases food poisoning once per bout. |
| Mint | Tea | Cools you and settles nausea from sickness. |
| Nettle | Tea | Restores stamina within 30s of injury. |
| Nightlace | Tincture | Dulls pain. Briefly slows movement. |
| Rainleaf | Fresh | Cools you and restores stamina in the heat. |
| Ribwort | Poultice | Dresses one wound and slows infection in others. |
| Rooibos | Tea | Steadily restores stamina. |
| Snow gentian | Tea | Warms you. Restores stamina at Y 120 and higher. |
| Spirit bloom | Tea | Restores a quarter of your maximum mana. |
| Starwort | Draught | Eases Resonance sickness and slows new exposure. |
| Stormbloom | Tincture | Eases pressure sickness and thin air above Y 600. |
| Sunwort | Fresh | Mends injuries under open sunlight. |
| Weepwort | Poultice | Dresses a wound and knits bandaged injuries. |
| Wolfsbane | Tincture | Suppresses beast traits without lifting the curse. |
| Yarrow | Tea | Halves the remaining infection once per bout. |

Heat strain and stamina represent thirst and exhaustion. Wolfsbane affects Core beast traits. An external transformation keeps its own shape. First Aid handles pain, withdrawal and the downed countdown.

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
