[← Test and review guide: the next build (2026-12-08) (index)](../test-guide-2026-12-08.md)

## Character, Ledger and UI (25)

| ✓ | Issue | What to check | GameTests |
|---|---|---|---|
| ☐ | [#2011](https://github.com/cybersicilian/exilecraft/issues/2011) | Superskills: verify Recovered superskill build and GameTests: Run Core's GameTests with -PwithMagic (SuperPerksGameTest, SuperskillsGameTest) | `SuperPerksGameTest`, `SuperskillsGameTest` |
| ☐ | [#2574](https://github.com/cybersicilian/exilecraft/issues/2574) | check: run PartBuilderByHandGameTest. Cut a bowstring and fletching with a knife, and carve a pick head from crimson planks (it should read crimson). A Part Builder won't open its menu. | `PartBuilderByHandGameTest` |
| ☐ | [#740](https://github.com/cybersicilian/exilecraft/issues/740) | Perk and feat icons: draw 335 16x16 sprites to replace the stand-in items |  |
| ☐ | [#1259](https://github.com/cybersicilian/exilecraft/issues/1259) | Pack: Enhanced Celestials and First Aid open notice screens on every world join |  |
| ☐ | [#1503](https://github.com/cybersicilian/exilecraft/issues/1503) | Ledger: full-screen menu with a grouped sidebar instead of the book |  |
| ☐ | [#1724](https://github.com/cybersicilian/exilecraft/issues/1724) | History and Linguistics skills: a timeline of what happened, and tongues to translate |  |
| ☐ | [#340](https://github.com/cybersicilian/exilecraft/issues/340) | Iron's Spells HUD: cast bar, recast, spell bar and wheel into the kit (no words or numbers) |  |
| ☐ | [#1299](https://github.com/cybersicilian/exilecraft/issues/1299) | The Deep: a tank of air and a sounding chart (two designed roads) |  |
| ☐ | [#1319](https://github.com/cybersicilian/exilecraft/issues/1319) | Seamless Loading Screen crashes the client on leaving a world (null screenshot path) |  |
| ☐ | [#1417](https://github.com/cybersicilian/exilecraft/issues/1417) | Settings in the back of the Ledger: in-game check and the pages left out |  |
| ☐ | [#1896](https://github.com/cybersicilian/exilecraft/issues/1896) | Act 1 crushing: crushing wheels need electron tubes the ledger puts in Acts 2-4 |  |
| ☐ | [#1251](https://github.com/cybersicilian/exilecraft/issues/1251) | Progression on advancements: in-game check at a boot: Pack boot: advancement counts in the log with no parse errors, Better Advancements tabs, toasts and sounds, act title cards, old Leads saves load |  |
| ☐ | [#1330](https://github.com/cybersicilian/exilecraft/issues/1330) | In-game check: the atlas screen and the cut typewriter slot: Atlas screen draws, pans, zooms and labels right; no typewriter accessory slot and an old world loads clean |  |
| ☐ | [#1629](https://github.com/cybersicilian/exilecraft/issues/1629) | Latitude, longitude, altitude: client look at F3, BetterF3, Ledger and obituary (one game slot): Latitude, longitude and altitude in BetterF3, Ledger found lines, obituary, and on a dedicated server |  |
| ☐ | [#1737](https://github.com/cybersicilian/exilecraft/issues/1737) | Card rack and tally board in the world: first client look: Card rack and tally board stand in the world, pick, scroll, fold and read in the dark and under shaders |  |
| ☐ | [#1789](https://github.com/cybersicilian/exilecraft/issues/1789) | F3 as an instrument roll; compass bar and map by technology level: Client: F3 opens the instrument roll in survival, the compass bar comes and goes with the compass, the atlas fills in, the dusk location banner animates |  |
| ☐ | [#1804](https://github.com/cybersicilian/exilecraft/issues/1804) | See homes and rented inn rooms in a game (9e5646bf): In game: old tavern homes are gone, renting an inn room works, and the home lapses after 8 days |  |
| ☐ | [#1814](https://github.com/cybersicilian/exilecraft/issues/1814) | Atlas: a Landmarks section; hovering a landmark highlights it on the map: Client: the atlas Landmarks column, the hover ring, the edge pointer and the search keys |  |
| ☐ | [#2008](https://github.com/cybersicilian/exilecraft/issues/2008) | Superskills: verify Skills page client acceptance: Client: the Ledger Skills page at GUI scales 2-4 (superskills, search, Back) |  |
| ☐ | [#2009](https://github.com/cybersicilian/exilecraft/issues/2009) | Superskills: verify Pre-superskills save migration: Load a pre-superskills save: superskills start at a third of their skills' XP with no level-up notice |  |
| ☐ | [#2275](https://github.com/cybersicilian/exilecraft/issues/2275) | Emporium: see it in a client (door, room, intro, prices): Client: the Emporium door, room, Rhev's intro and prices via /legends emporium open |  |
| ☐ | [#2389](https://github.com/cybersicilian/exilecraft/issues/2389) | Bonus skill levels: see affixes and Rhev's knacks in a client: Client: skill-level affixes ('Prospector's +N Mining') raise the skill; Rhev's knacks apply while held |  |
| ☐ | [#2427](https://github.com/cybersicilian/exilecraft/issues/2427), [#1751](https://github.com/cybersicilian/exilecraft/issues/1751) | Rooms (#1751): client checks: a Jev picture verdict at 512×288, the multi-floor plan and cutaway, the Realtor's paid showing: Client: room checks: Jev verdict at 512x288, multi-floor plan and cutaway, the Realtor's paid showing |  |
| ☐ | [#2540](https://github.com/cybersicilian/exilecraft/issues/2540) | Diegetic tells 1: why-marks on every refusal (Cue.no carries a reason): Compile Core, then in game: why-marks on refusals (size, caption, reason picks) and the Ledger Marks page |  |
| ☐ | [#2610](https://github.com/cybersicilian/exilecraft/issues/2610) | Room doors: a closed stone room with one iron door and a roof trapdoor reads 2 doors on the /exile room readout, and a clean-room inscriber inside is sealed. |  |

## Compile, boot and pack (8)

| ✓ | Issue | What to check | GameTests |
|---|---|---|---|
| ☐ | [#1223](https://github.com/cybersicilian/exilecraft/issues/1223) | Flaky GameTest: aBedTakesASleeperInADaytimeThunderstorm (failed in the -PwithChemLib run) | `GameTest` |
| ☐ | [#1897](https://github.com/cybersicilian/exilecraft/issues/1897) | Grove of Einhar: walk it on a new world and run its GameTest: Walk the Grove of Einhar on a new world and run EinharsGroveGameTest | `EinharsGroveGameTest`, `GameTest` |
| ☐ | [#2159](https://github.com/cybersicilian/exilecraft/issues/2159) | Passives rework: see the data-read passives work in a client: Boot log shows passives read with no 'Bad passive' lines; PassiveVerbsGameTest passes; replant, lick and wear in play | `PassiveVerbsGameTest` |
| ☐ | [#108](https://github.com/cybersicilian/exilecraft/issues/108) | Pack boot-test leftovers: Broken Bad duplicate, Advanced Electricity download, data errors |  |
| ☐ | [#1760](https://github.com/cybersicilian/exilecraft/issues/1760) | Act 0 without a crafting grid: run the stump GameTests and look at it in a client: Client: knap a knife, cut a log into a stump, breaking it drops the stump, Joinery and Fine Work grow the grid, Landfall tab order |  |
| ☐ | [#1775](https://github.com/cybersicilian/exilecraft/issues/1775) | Country rock: each region stands on its own stone: Run the country-rock Lens tour (five or more rock regions), look at the seam with old land, pack boot, ores generate in each rock |  |
| ☐ | [#2137](https://github.com/cybersicilian/exilecraft/issues/2137) | Grove of Einhar lore and Urun: see it in a client: Compile exile-frontier, then in a client: the Grove name stone, cant posts, Urun runes and lodge boards |  |
| ☐ | [#2505](https://github.com/cybersicilian/exilecraft/issues/2505) | boot shows the two Ars tablets; cast Breaching the Edge and Highway to Hell at a brazier, take the pillar into the Demon Realm, and leave by the inner pillar |  |

## Other (20)

| ✓ | Issue | What to check | GameTests |
|---|---|---|---|
| ☐ | [#1787](https://github.com/cybersicilian/exilecraft/issues/1787) | Heirlooms: RealmHistoryTest's per-seed 20-80 kept check is fragile like the ruins one was: Run :exile-rules:test and see RealmHistoryTest's heirloom mean-over-seeds check pass | `RealmHistoryTest` |
| ☐ | [#1658](https://github.com/cybersicilian/exilecraft/issues/1658) | Exile AI 3: fleshing out the world: figures' inner lives, site stories, minor figures |  |
| ☐ | [#1734](https://github.com/cybersicilian/exilecraft/issues/1734) | Exploration pace: one Wake region is worth about 18 levels |  |
| ☐ | [#2127](https://github.com/cybersicilian/exilecraft/issues/2127) | Economy web view: read a live world from SpacetimeDB |  |
| ☐ | [#2199](https://github.com/cybersicilian/exilecraft/issues/2199) | conlang: every grammar switch stated or inferred from the seed; seed.py builds the .conlang (WSP) |  |
| ☐ | [#90](https://github.com/cybersicilian/exilecraft/issues/90) | Logical completion: family manifest, pack test and gap fill |  |
| ☐ | [#1101](https://github.com/cybersicilian/exilecraft/issues/1101) | Exile Lantern: Iris doesn't see SHADOWS or GENERATED_DEPTH, so Candle can't turn shadows off |  |
| ☐ | [#1126](https://github.com/cybersicilian/exilecraft/issues/1126) | Salt line: a sprinkled ward undead and spirits won't cross; rain dissolves it |  |
| ☐ | [#1152](https://github.com/cybersicilian/exilecraft/issues/1152) | Night Lines (Angler 70): set lines overnight, check at dawn |  |
| ☐ | [#1598](https://github.com/cybersicilian/exilecraft/issues/1598) | The overworld is a sphere of radius 3,189: the wrap crosses the south pole |  |
| ☐ | [#1726](https://github.com/cybersicilian/exilecraft/issues/1726) | History: the realms' own history on the timeline |  |
| ☐ | [#2483](https://github.com/cybersicilian/exilecraft/issues/2483) | Rescued residents lodge at the Wake Hall until you place them; their trade then turns up elsewhere |  |
| ☐ | [#1055](https://github.com/cybersicilian/exilecraft/issues/1055) | Ship and rail mods (30 Nov): in-world checks for Transcontinental, ParCool×Sable, Player Tilt: ParCool x Sable and Aeronautics Player Tilt work on ships in a client (Transcontinental was cut) |  |
| ☐ | [#1778](https://github.com/cybersicilian/exilecraft/issues/1778) | Singing insects: cricket, cicada, grasshopper, mantis; the cricket is a thermometer: In game: catch each singing insect and keep it in a terrarium; the chorus plays on warm local nights |  |
| ☐ | [#1843](https://github.com/cybersicilian/exilecraft/issues/1843) | Wake Hall foundation follows the land instead of standing on a rubble pillar: New world on a knoll: the Wake Hall stands on a grassy mound sloping to the land, with no rubble face |  |
| ☐ | [#2157](https://github.com/cybersicilian/exilecraft/issues/2157) | See the Archivist's closed cell and his first-sight scene (S7) in a client: Build exile-frontier, then in a client: the Archivist's barred cell and his first-sight scene S7 |  |
| ☐ | [#2557](https://github.com/cybersicilian/exilecraft/issues/2557) | walk `docs/process-checklist.md` with the kits from `/function diegetics:help`; at textile step 3, check whether the pack's cauldron can become a dye vat (Amendments' dye cauldron) |  |
| ☐ | [#2603](https://github.com/cybersicilian/exilecraft/issues/2603) | Brood Lash spiders and Drone Horn bees attack only your foes, drop nothing, and are gone after a reload past their time. |  |
| ☐ | [#2479](https://github.com/cybersicilian/exilecraft/issues/2479) | After /exile sim setup (republish), make a new world: it reaches 'ready' with its history made; the 'Land survey' log line totals well under 171 s. |  |
| ☐ | — | Looking into it you see the inner walls and floor (no see-through sides). Copper dropped in lies in it; the piece melting shrinks; the melt rises and glows over the fire, dull when the fire is out. |  |
