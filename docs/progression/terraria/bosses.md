# Terraria audit: bosses, minibosses and boss mechanics

**Issues from this slice** (filed 2026-11-30; tracker #1183; summary in [README.md](README.md)): thin spot 1 #1163, 2 #1164, 3 #1165 (7, the Old Grouper, waits), 4 #53, 5 #1166, 6 #1167; finding F2/F3 #1168.

Audit of one slice, 2026-11-30. Read-only: no repo file was changed. Every "covered" or "partial" cites a file that was
read for this audit. Paths are relative to the repository root
(`/Users/iancaltabiano/Documents/Projects/exilecraft`).

**Sources read.** `docs/bosses/README.md` (22 rungs, collisions, primitives), `docs/bosses/BRIEF.md`,
`docs/bosses/aether-side-bosses.md` (verb check, recommendations), the Summon/verb lines of `docs/bosses/01`, `02`, `04`,
`12`, `16`-`19`, `docs/progression/README.md` (rules 1-12 and § Principles, "Many roads, each distinct"), `docs/progression/families/bosses.md`, the boss rows of
`twilight.md`, `goety.md`, `depths.md`, `fauna.md` and `fishing.md`, `docs/progression/DESIGN-CALLS.md` § bosses and
§ museum prestige, `docs/inspiration/2026-11-29-story-acts-0-10.md`, `-acts-5-onward.md`, `-acts-5-9-in-full.md`,
`-late-game-holes.md`, `-games-and-mods.md`, `docs/invasions-and-command.md`, `docs/invasions-and-defense.md`,
`docs/weather.md`, `docs/biomes.md`, `docs/bestiary.md`,
`docs/handoff/design-doc/02-whats-in-the-pack/03-celestech-evaluation.md` (roster, Calamity and Thorium scale),
`docs/handoff/feature-state.md`, `mods/terramity/FORK.md`, `pack/ROSTER.md`,
`mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json`, `docs/progression/problems.json`,
every `docs/progression/ledger/*.csv` row of kind `boss` or `miniboss`, and the file list of
`mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/boss/`.

**Scope.** Bosses, minibosses and boss mechanics only. Terraria's structures (the dungeon, the temple, the pyramid, biome
chests and their keys) belong to another reader; where a boss guards one, only the fight is judged here. "Many roads"
is cited as README § Principles, "Many roads, each distinct": lens counts are aims, not gates, and a road counts only
when the player does something different on it.

## How thick the ladder already is

The pack is not short of fights. Ledger rows of kind `boss` or `miniboss`, plus the drafted rungs and the Alex's Caves
bosses (`depths.md`, which files them as `mob` rows), by act:

| Act | Ladder rung(s) | Side bosses and minibosses already in the pack | Read |
| --- | --- | --- | --- |
| 1 | Tolling Ring; Ooze Regent (1b, drafted) | Apotheosis invaders and elites | **Thin**, as Terraria's first act is |
| 2 | Splinter Matriarch; Thrummother (side, drafted) | Legendary Monsters' Ancient Guardian | **Thinnest early act**; and the Thrummother sits in an Act 3 ring (finding F1) |
| 3 | Mossback Engine | Brood Mother, Cumulonimbus, Elder Guardian, Magnetron, Mowzie's Naga, Dune Sentinel | Full |
| 4 | Foundry Keeper | Twilight Naga and Lich, Maze Mother, Wroughtnaut, Overgrown Colossus, Lava Eater, Warped Fungussus, Luxtructosaurus | Full |
| 5 | Slag Regent, Gale Orrery | About 20: Mowzie's three, Iron's two, Goety five, Twilight three, Cornelia, Slider, Wilden Chimera, Hullbreaker, Gum Worm, Wildfire, Frostbitten Golem, Skeletosaurus, Forgotten Guardian | **Crowded: add nothing** |
| 6 | Warden | Twilight Ur-Ghast, Alpha Yeti, Snow Queen; Goety three; Valkyrie Queen; Keepers of Winds and Tides; Stalker; Forsaken; Hovering Inferno; Withered Abomination | Full |
| 7 | Wither | Apostle, Sun Spirit, Possessed Paladin and its knights, Twilight plateau, Keepers of Suns and the Meridian | Full, but **the Hollowed have no boss of their own** |
| 8 | Ender Dragon | Gaia, Ender Keeper, the Foreman, the Obliterator, Void Worm, Chorusent, Shulker Mimic, Annihilation Pursuer, Tremorzilla; cast mimics (planned) | Full |
| 9 | Sapper Leviathan, Crane Foreman, Iron Harrier (2026-12-03; were the Loom, Walker and Abbot) | Gleam Consort (side, drafted, in the End) | **Thinnest late act**: the Moon has no fight at all |
| 10 | Four Reach bosses, four citadel mid-bosses, Hollow Star; Afterlight (3 Echoes, Archon); Recurrence | none | Lean by design, matching the Primordials/pillars shape |

So the gaps are not in raw count (Terraria 17, Calamity about 27, Thorium about 12, against our 22 rungs plus about 70
side fights). They are in **archetypes no fight teaches** (a people-boss you can talk down, a boss you fish up, a boss
that runs from you), **acts with no fight of their own place** (Act 2's ring, Act 9's Moon), and **events that end
without a boss** (the invasions).

## 1. The table

Status: **covered** (our pack teaches that lesson; cite), **partial** (the shape is there, a piece is missing),
**gap** (nothing teaches it), **skip** (deliberately not taken; reason given). "Thin spot N" points to section 2.

### Terraria 1.4.4: bosses

| Source | Thing | Its verb/lesson | Status | Where in our pack | Proposal: lean change, act, biome/place, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | King Slime | Chase a big hopper that splits and teleports; the first optional boss | covered | `docs/bosses/02-ooze-regent.md`: side rung 1b, "go inside" (the plan names the slime-king beat, BRIEF rule 1) | none | Exile Frontier |
| Terraria | Eye of Cthulhu | Read a telegraphed dash; the first boss, which can arrive uninvited | covered | `docs/bosses/01-tolling-ring.md` (rung 1; "fades at dawn", line 41); lane dashes are a Telegraph+GroundMarks shape (`docs/bosses/README.md` primitives), kept as a plain dodge on the Thrummother (README collisions row 04) | Skip the uninvited spawn: our summons are deliberate and the invasions bring the uninvited pressure (`docs/invasions-and-defense.md`) | Exile Frontier |
| Terraria | Eater of Worlds | A segmented body that splits when cut; focus fire | covered | `docs/bosses/03-splinter-matriarch.md` (shatter fragments; SplitPool in README "keep in their boss"); segments on `17-crucible-wyrm.md` | none | Exile Frontier |
| Terraria | Brain of Cthulhu | Kill the orbiting shields first, then see through illusions | covered (shields) / partial (illusions) | Linked adds that shield the boss (takes 1/5 while they live): README primitives (Ring bells, Orrery planets, Choir bells, Echoes' notes) | No new boss: decoy-reading is close to the Echoes' Voice ("strike the first voice", `21-echoes.md`) | Exile Frontier |
| Terraria | Queen Bee | A bee queen in a hive, called by breaking a larva; charges and swarms | covered, with a placement defect | `docs/bosses/04-thrummother.md` (Act 2 side, "read her dance"; Waxen Hollow "jungle and Verdigris Wilds climates", line 19); `rings/overworld.json` puts every jungle and `verdigris_wilds` in the **frontier** ring (Acts 3-4) | **Thin spot 4**: let Waxen Hollows also place in Settling (1-2) biomes, so the Act 2 boss sits in an Act 2 ring | Exile Frontier (structure set), Exile Wilderness (ring tags) |
| Terraria | Skeletron | A gate boss called through a cursed keeper; hands, then head | covered | `docs/bosses/06-foundry-keeper.md`; roster in `03-celestech-evaluation.md` (called by the bound Archivist; its kill opens the next tier) | none | Exile Frontier |
| Terraria | Deerclops | A stalker in snow and darkness; shadow hands; debris walls | partial | Dark fight: Keeper of the Meridian (`aether-side-bosses.md`); blizzard exposure (`docs/weather.md` line 16) | Skip: Acts 5-6 ice is the most crowded slot (Frostmaw, Frostbitten Golem, Alpha Yeti, Snow Queen in `families/bosses.md`, `twilight.md`) | none |
| Terraria | Wall of Flesh | A wall that advances; prepare a runway; the hardmode switch | partial | Hardmode switch: the Ender Dragon's Seal Shard (`11-ender-dragon.md`; story doc Act 8); Nether gate: the Keeper; a closing room: the Slider's Compactor (`aether-side-bosses.md`) | Skip: Acts 4-5 in the Nether already hold seven fights (ledger), and the world change is the Starwake (`2026-11-29-acts-5-onward.md`) | none |
| Terraria | Queen Slime | A crystal slime of the hallowed biome, with a flight phase | covered | `docs/bosses/12-gleam-consort.md` (Act 9 side, "cut your friend out") | none | Exile Frontier |
| Terraria | The Twins | Two linked bodies, one ranged and one melee; split attention | partial | The four Keepers wake together (`aether-side-bosses.md`; Ian split them Acts 6 and 7); the Echoes' Chord, "stand together or apart on call" (`21-echoes.md`) | None: a duo would be a third "position the group on call" verb (Warden, Chord) | none |
| Terraria | The Destroyer | A mechanical worm with probes | covered | `17-crucible-wyrm.md` ("ride it"); `13-sapper-leviathan.md` (an armoured living worm, "make it overreach", Ian's 2026-12-03 ask); Void Worm (`fauna.md` line 41) | none | Exile Frontier |
| Terraria | Skeletron Prime | Armed limbs; disarm in order | covered | `14-crane-foreman.md`: crane tools on booms (bucket, torch, hook, ball), but its lesson is crossing two of them ("knot its booms"), not disarming in order; per-part multipliers and health in BossParts (README primitives) | none | Exile Frontier |
| Terraria | Three mechanical bosses, any order | A tier whose bosses can be taken in any order | covered | Rung 9: the Sapper Leviathan, the Crane Foreman and the Iron Harrier (`docs/bosses/13` to `15`; the plot's hangars, `2026-11-29-acts-5-onward.md` "Terraria's late game") | none | Exile Frontier |
| Terraria | Plantera | Tethered to walls; a bulb summon; its kill opens the next boss | covered | `03-splinter-matriarch.md` ("snap her strand"); a boss kill opening the next summon is the roster's core chain (`03-celestech-evaluation.md`) | none | Exile Frontier |
| Terraria | Golem | A boss whose summon needs the last boss's drop; detaching head | covered | Rung 9 summons take Resonant motes and their own core part (`acts-5-onward.md` Act 9 Fight row); per-part health in BossParts (README primitives) | none | Exile Frontier |
| Terraria | Duke Fishron | Fished up with a special bait at the ocean's edge; enrages off the ocean | gap (summon) / covered (enrage) | No boss is fished up: Tide has legendary fish and crates, no entity catch (`families/fishing.md`; ROSTER "Tide (our fork)"). The leash (walk home and heal) is BossArena (README primitives) | **Thin spot 3** (fish up the water bosses we have) and **thin spot 7** (one fishing miniboss of our own) | Tide fork, Exile Core fishing rules |
| Terraria | Empress of Light | A bullet-hell light boss that one-shots in daylight | covered (light) / skip (enrage) | `19-prism-choir.md`; BRIEF rule 4 (no random one-shots); `08-gale-orrery.md` line 30: "weather the players can't control must never end a fight" | Skip the daylight one-shot | none |
| Terraria | Lunatic Cultist | Stop the cult's rite to start it; find the real one among clones; the people-boss before the finale | **gap** | The Hollowed are the pack's people-enemy with an arc in every act (story doc "The Hollowed's arc"), but their only boss is the Wither they built; the tithe-priest is an elite (`acts-5-9-in-full.md`) | **Thin spot 1**: the Cairn-Speaker, Act 7, the Hollowmarch, people lens | Exile Frontier, Exile Commons, Exile Legends |
| Terraria | Lunar pillars | Shields drop after enough kills; four elements before the finale | covered | Each Reach's citadel shield drops when its mid-boss falls and enough Reach mobs die (`acts-5-onward.md`; `16`-`19` citadel mid-boss sections) | none | Exile Frontier |
| Terraria | Moon Lord | The finale: break the eyes to bare the core | covered | `20-hollow-star.md` | none | Exile Frontier |

### Terraria 1.4.4: minibosses and events

| Source | Thing | Its verb/lesson | Status | Where in our pack | Proposal: lean change, act, biome/place, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Mothron (Solar Eclipse) | A daytime event of elites, with one rare boss | partial | The Eclipse (Act 8): a daytime hunt of Starborn elites, no capstone (`invasions-and-defense.md` row 10) | **Thin spot 5**: its last elite is a barred miniboss | Exile Legends, Exile Frontier |
| Terraria | Pumpking, Mourning Wood (Pumpkin Moon); Ice Queen, Everscream, Santa-NK1 (Frost Moon) | Score-wave nights that end in bosses | partial | Invasions have waves, a points bar and a leader (`invasions-and-command.md` table); the Harvest Moon is the peaceful Friendsgiving feast (`2026-11-29-games-and-mods.md` line 164) | Thin spot 5 (leaders become minibosses). Skip a moon-wave boss: the Harvest Moon stays a feast, and ice is crowded | Exile Legends |
| Terraria | Flying Dutchman (Pirate Invasion) | A ship boss with cannons | skip | Ghost of Captain Cornelia holds the pirate beat (`depths.md` line 31) | Skip: Cornelia | none |
| Terraria | Martian Saucer (Martian Madness) | A probe that escapes calls the invasion; a saucer boss | **gap** | Act 9's Moon has "no life and no structures" beyond CelesTech drones (`acts-5-9-in-full.md` lines 31, 137-139) | **Thin spot 2**: the Surveyor, Act 9, Moon Highlands | Exile Frontier, Exile Legends |
| Terraria | Betsy, Dark Mage, Ogre (Old One's Army) | Defend a point with sentries; tiered minibosses | covered | Invasions plus turrets and the Command Post (`invasions-and-command.md`); the Starfall Muster's bombards (`invasions-and-defense.md` row 9) | Leaders as minibosses: thin spot 5 | Exile Legends, Exile Command |
| Terraria | Goblin Army, Goblin Summoner | The first invasion after a boss; a resident moves in after | covered | Hollowed Muster and the Wallwright (`invasions-and-defense.md`) | none | Exile Legends |
| Terraria | Mimics and biome mimics | A chest that bites | covered (planned) | Cast mimics, Act 8 (`acts-5-9-in-full.md` line 114); Shulker Mimic (`families/bosses.md` Legendary Monsters). Biome chests and keys: structures reader | none | Exile Frontier |
| Terraria | Sand Elemental | A miniboss born of a sandstorm | partial | Sandstorm exposure (`docs/weather.md`); Storm Night is the weather invasion; the Dune Sentinel and Bomber hold Act 3 deserts (`families/bosses.md`) | Skip: deserts are covered and weather already has its invasion | none |
| Terraria | Wandering Eye Fish, Zombie Merman, Blood Eel, Dreadnautilus (Blood Moon fishing) | Fishing on a bad night hooks minibosses | gap | Enhanced Celestials' blood moon is left as shipped, proposed as a Dissonance surge (`games-and-mods.md` line 164, "What landed") | Thin spot 3: a moon condition on the boss catch; thin spot 7 | Tide fork, Exile Core |
| Terraria | Nymph | A lost girl in the caverns who is a monster | skip | none | Skip: an ambush with no verb, and the story's voice rule forbids "mysterious for its own sake" (story doc) | none |
| Terraria | Tim, Rune Wizard, rare named spawns | A rare caster worth hunting | covered | Apotheosis invaders and elites (`ledger/gear.csv`, Act 1); Legends' named raider who escapes and returns (`invasions-and-command.md` line 15) | none | Exile Legends |
| Terraria | Dungeon Guardian | An unkillable punisher for arriving before the gate boss | skip | Our gates are material and boss flags, not a guardian (`docs/handoff/memory/terraria-track.md`; rule 12) | Skip: an unavoidable one-shot breaks BRIEF rule 4 | none |

### Terraria 1.4.4: boss mechanics

| Source | Thing | Its verb/lesson | Status | Where in our pack | Proposal | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Summon items | A crafted call, tied to a place and time | covered | `boss/CrackedTuningForkItem.java`, `StormLensItem.java`, `KindledCrucibleItem.java`; every plan's Summon section (BRIEF) | none | Exile Frontier |
| Terraria | Summons by place (orbs, bulbs, an altar, the cultists' rite) | Break or work something in the world to call the boss | covered | Three Discord Hearts (roster), the Tithe Court dais (README open questions), the Orrery's Storm Lens on a lightning rod above y 140 (`feature-state.md` line 48); Legendary Monsters' locator eyes (`families/bosses.md`) | none | Exile Frontier |
| Terraria | World-flag gating chain (WoF, mechs, Plantera, Golem, Cultist) | Each boss opens the next | covered | Boss flags (`boss/tolling_ring`, `invasions-and-command.md`); dimension locks (`aether:exile/orrery_slain`, ROSTER Aether row; Twilight's `exile/keeper_slain`, `twilight.md` line 23); cores in the roster (`03-celestech-evaluation.md`) | none | Exile Core, Exile Frontier |
| Terraria | Hardmode world change (stripes, altars seed ores) | Beating the gate boss changes the old world | covered (designed) | Starwake counter-biome and meteor ore seeding (`acts-5-onward.md`) | none | Exile Frontier |
| Terraria | Expert and Master modes | Harder fights, not bigger numbers | covered | Resonance: Standard, Dissonant, Hollow (`03-celestech-evaluation.md`; `boss/Resonance.java`, `ResonancePanelBlock.java`) | none | Exile Frontier |
| Terraria | Expert-only items | A mode pays something only it pays | covered | One Dissonant-only Tinkers modifier per boss (BRIEF rule 6; `DESIGN-CALLS.md` bosses 11) | none | Exile Frontier, Exile Tinkers |
| Terraria | Master relics and pets | The hardest mode pays a cosmetic you can show | **gap** | Hollow adds a seal and a learned counter, and pays nothing of its own (`03-celestech-evaluation.md`) | **Thin spot 6**: Hollow relic | Exile Frontier, Exile Commons (museum) |
| Terraria | Trophies | A rare wall trophy per boss | covered | Tinkers trophy part per boss (BRIEF rule 9; e.g. `06` "Keeper's tong jaws"); Twilight boss trophies as furniture (`twilight.md`); museum exhibits (`DESIGN-CALLS.md` museum prestige) | none | Exile Frontier, Exile Commons |
| Terraria | Treasure bags, one per player | Everyone in the fight gets loot | covered | Exile Core `combat/BossShares.java` (#889): core per player present, `per_player` table; `DESIGN-CALLS.md` bosses 9; Lootr per-player chests | none | Exile Core |
| Terraria | Enrage and despawn rules (daytime, leaving the biome) | The fight has a place and a time | covered | BossArena leash, walk home and heal, reset on wipe (README primitives); the Ring fades at dawn (`01` line 41); Hollow seals the arena | One-shot enrages skipped (BRIEF rule 4) | Exile Frontier |
| Terraria | Boss checklist | What's next and what's beaten | covered | Bestiary boss pages (`docs/bestiary.md`); Boss Checklist left out on purpose (`games-and-mods.md` "Left out") | none | Exile Frontier |
| Terraria | Residents arriving after bosses | Bosses open townsfolk | covered | One rescued resident per act (`acts-5-onward.md` pattern 1); Census (#455, `games-and-mods.md`) | none | Exile Commons |
| Terraria | Multiplayer health scaling | Bigger groups, longer fights | covered | `combat/PartyScaling` and AttackDirector (`DESIGN-CALLS.md` bosses 8) | none | Exile Core |
| Terraria | Boss music | Every boss has its theme | covered | Each plan's Sound section (BRIEF); music discs (`families/bosses.md`) | none | Exile Frontier |

### Calamity

| Source | Thing | Its verb/lesson | Status | Where in our pack | Proposal | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Calamity | Desert Scourge, Aquatic Scourge, Astrum Deus, the Devourer of Gods | Worms: track or outrun a segmented body | covered | `17-crucible-wyrm.md`; Twilight Naga; Gum Worm (`depths.md` line 116); Void Worm | Skip: worms are well covered | none |
| Calamity | Crabulon | A mushroom crab with spores | skip | Mushroom fields carry no boss content (`families/bosses.md` ring review) | Skip: no verb beyond dodging spores | none |
| Calamity | Hive Mind, Perforators | Bosses of the evil biome | covered | The Dissonance's Matriarch and the Shard Brood invasion (`invasions-and-defense.md` row 2) | none | Exile Frontier |
| Calamity | Slime God | A core with two slimes | covered | Ooze Regent and Gleam Consort (`02`, `12`) | none | Exile Frontier |
| Calamity | Cryogen | An ice shell with shields | skip | Ice crowded (above) | Skip | none |
| Calamity | Brimstone Elemental, Calamitas Clone | Fire of the underworld; a rival | covered | `07-slag-regent.md`; Echo of Tyros (`families/bosses.md`) | none | Exile Frontier |
| Calamity | Leviathan and Anahita | An ocean duo | skip | Five ocean fights already (Elder Guardian, Cornelia, Hullbreaker, Maze Mother, Naga; `depths.md` lines 80, 128) | Skip: ocean crowded | none |
| Calamity | Astrum Aureus | A mech walker born of a meteor biome | covered (walker) / partial (meteor-born) | `14-crane-foreman.md`; the Starwake has no boss (`acts-5-9-in-full.md`) | Act 8 is full; the Eclipse's capstone (thin spot 5) gives the Starwake its one fight | Exile Legends |
| Calamity | Plaguebringer Goliath | A plague bee | covered | `04-thrummother.md` | none | Exile Frontier |
| Calamity | Ravager | A golem with breakable limbs, called at night | covered | BossParts with per-part health (README primitives) | none | Exile Frontier |
| Calamity | Profaned Guardians; Ceaseless Void, Storm Weaver, Signus | Minibosses whose drops make the final's summon | covered | Reach mid-bosses drop the summon parts: Governor's Arbor (`16` line 388), Capacitor's Plate (`18` line 406), Occultor's Iris (`19` line 384); the Echoes before the Archon (`21`, `22`) | See finding F2 (a verb collision) | Exile Frontier |
| Calamity | Dragonfolly | A storm bird | skip | Gale Orrery, Cumulonimbus, Storm Night | Skip | none |
| Calamity | Providence | Day and night versions of one fight | partial | Midnight and Dawn in the Keepers' dome (`aether-side-bosses.md`) | Skip | none |
| Calamity | Polterghast | A late ghost boss that returns to an early place | partial | Cast mimics bring a late fight back to the Foundry (`acts-5-9-in-full.md`) | Skip | none |
| Calamity | The Old Duke | Fished up in the Acid Rain | gap | As Duke Fishron | Thin spot 3 | Tide fork |
| Calamity | Yharon | A dragon finale of a tier | covered | `11-ender-dragon.md` | none | Exile Frontier |
| Calamity | Exo Mechs | Choose your opponent | covered | Reaches in any order; rung 9 in any order (README ladder) | none | Exile Frontier |
| Calamity | Supreme Calamitas | The optional last fight, a story antagonist | covered | `22-archon.md` | none | Exile Frontier |
| Calamity | Primordial Wyrm | A hidden superboss in the abyss | skip | Afterlight and the Recurrence are the post-finale | Skip: Ian's lean rule (memory "lean proposals") | none |
| Calamity | Giant Clam | Hit it while it is open | skip | none | Skip: a plain damage window, no verb | none |
| Calamity | Great Sand Shark | A sand-swimmer that must be made to surface | partial | none in sand; deserts are covered | Thin spot 7 takes "make it surface" into water | Exile Frontier |
| Calamity | Cragmaw Mire, Mauler, Nuclear Terror (Acid Rain) | A pollution event with tiered minibosses | partial | Smog Night (`invasions-and-defense.md` row 8), no capstone | Thin spot 5 | Exile Legends |
| Calamity | Boss Rush | Every boss back to back | covered | The Recurrence (`boss/Recurrence.java`; `feature-state.md` line 48) | none | Exile Frontier |
| Calamity | Revengeance, Death, Malice | Modes that change fights | covered | Resonance modes | none | Exile Frontier |
| Calamity | Adrenaline | A meter that fills while unhurt, spent on a burst | covered | Exile Core Adrenaline, Dissonant and Hollow only (`feature-state.md` line 48) | none | Exile Core |
| Calamity | Rage | A second meter that fills near bosses | skip | none | Skip: one meter (rule 1); the Bard's Hype already feeds Adrenaline (`skills-niche-2.md`) | none |
| Calamity | Lore items, one per boss | Story told by kills | covered | The Pod Log, one Archon entry per rung (story doc) | none | Exile Frontier |

### Thorium

| Source | Thing | Its verb/lesson | Status | Where in our pack | Proposal | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Thorium | Grand Thunder Bird | A storm bird in the desert | covered | Gale Orrery, Cumulonimbus (`families/bosses.md`) | none | none |
| Thorium | Queen Jellyfish | A shielded ocean jelly | skip | Ocean crowded; Glow Tide quiet nights bring jellyfish (`games-and-mods.md` #458) | Skip | none |
| Thorium | Viscount | A bat lord of the caves | covered | Forlorn Hollows and the Forsaken (`depths.md` line 117) | none | none |
| Thorium | Granite Energy Storm | An electric storm in a granite cave | covered | Magnetron (`depths.md` line 114) | none | none |
| Thorium | Buried Champion | An arena trial of waves | covered | Terramity's Trial Spire and Trial Guardian, optional side boss (`mods/terramity/FORK.md` "Decisions for the bosses") | none | Terramity |
| Thorium | Star Scouter | An alien ship found through a meteor | gap | Act 9 Moon is empty (above) | Thin spot 2 | Exile Frontier |
| Thorium | Borean Strider | An ice spider | skip | Ice crowded; spider is the Matriarch | Skip | none |
| Thorium | Fallen Beholder | An eye of the underworld | skip | Nether crowded | Skip | none |
| Thorium | Lich | A soul-caster of the night | covered | Twilight's Lich, Goety's casters (`twilight.md`, `goety.md`) | none | none |
| Thorium | Forgotten One | An eldritch thing of the deep ocean | covered | Hullbreaker, Abyssal Chasm (`depths.md` line 115) | none | none |
| Thorium | The Primordials | Three elemental finales in any order | covered | The four Reaches in any order (README) | none | Exile Frontier |
| Thorium | Its minibosses (the Lycon and the event minis) | Optional fights between bosses | covered | Legendary Monsters' sixteen, Goety's minis, Alex's Caves' minis (`families/bosses.md`, `goety.md`, `depths.md`) | none | none |

### Other big mods (briefly)

| Source | Thing | Its verb/lesson | Status | Where in our pack | Proposal | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Spirit | Scarabeus, Vinewrath Bane, Ancient Avian, Starplate Voyager, Infernon, Dusking, Atlas; Moon Jelly Wizard (Jelly Deluge) | Biome guardians; a jelly night | covered | Desert (Dune Sentinel), thorns (Matriarch), sky (Orrery), asteroid worm (Wyrm), Nether (Regent), titan (Abbot); Glow Tide quiet night | Skip | none |
| Starlight River | Auroracle, Ceiros, Glassweaver; bosses that test the movement ability you just earned | Mirrors and crystals; ability exams | covered / partial | Mirrors: `19-prism-choir.md`; glass: `17` (the Annealer); the Orrery opens wings (roster) | Skip | none |
| Exxo Avalon | Desert Beak, Bacterium Prime, Phantasm, Wall of Steel, Armageddon Slime | Reskins of vanilla shapes | skip | Shapes covered above | Skip | none |
| Mod of Redemption | Erhan (a heretic priest), Thorn, the Keeper, Seed of Infection, KS3 and Omega mechs, Akka and Ukko, Nebuleus; Fowl Morning | Story bosses with dialogue; a comic chicken event | partial | A priest-boss supports thin spot 1; mechs and duos covered above | Thin spot 1; skip the chicken event | Exile Frontier |
| Secrets of the Shadows | Pharaoh's Curse, the Advisor, Polaris, Lux, Subspace Serpent | Sand, star and void guardians | skip | Covered by shape above | Skip | none |
| Polarities | Storm Cloudfish, Star Construct, Gigabat, Sun Pixie, Esophage, Convective Wanderer, Eclipxie | Biome and event bosses | skip | Covered by shape above | Skip | none |
| The Stars Above | Vagrant of Space and Time, Nalhaun, Penthesilea, Arbitration, Tsukiyomi | Story duels; time | covered | Time: `16-escapement.md`; a story duel: `22-archon.md` | none | none |
| Infernum | Reworks of the base fights | Old bosses, new fights | covered | Vanilla reworks `09`-`11`; the Aether's seven as option (b) (`aether-side-bosses.md` recommendations) | none | Exile Frontier, Exile Compat |
| Fargo's | Summon shop; Eternity mode; the Souls bosses | Buy summons; one harder mode; superbosses | covered / skip | Shop left out: summons are craftable and the Recurrence is the rush (`games-and-mods.md` "Left out"); Eternity is Hollow | Skip the superbosses (lean) | none |

## 2. Thin spots, ranked

Each verb was checked against the 22 rungs, the four citadel mid-bosses (`16`-`19`) and the seven Aether fights
(`aether-side-bosses.md` verb check). None adds a material (rule 11), none is a gate (Terramity's side-boss rule:
no core, never a gate; drops per BRIEF rule 9).

1. **The Hollowed have no boss of their own.** *Act 7, the Hollowmarch (Outlands, drafted in `acts-5-9-in-full.md`),
   at its tallest cairn. Size M.* **The Cairn-Speaker**, a Hollowed elder who holds the rite of taking back the stars.
   **Verb: win its congregation.** Its ward holds while its followers chant (the linked-adds primitive). A follower
   beaten to its knees, not killed, can be turned: hold use beside it for a short count (paused by damage) and it
   lays down its arms and stops chanting. Each one turned strips a ward; each one killed makes the rest chant faster.
   Killing them all still works, at a higher cost. Under README § Principles, "Many roads, each distinct", these are
   two roads because the player does different things: cutting followers down against a quickening chant (fight), or
   kneeling beside a beaten one under fire to turn it (people). **Hook:** the Wither
   was the Hollowed's answer to the order, and it has just fallen; the Speaker calls the faithful to prove the creed
   still holds. The turned followers are the first defectors, so the Act 7 arc (story doc) starts in a fight the
   players chose to win by talking. **Plugs into:** Hollowed mobs, linked adds and Hold (README primitives), Commons'
   arrival flags for defectors, the tithe token. Terraria shape: the Lunatic Cultist; Redemption's Erhan.
2. **Act 9's Moon has no fight.** *Act 9, the Moon Highlands, at the Starwatch observatory (one design placed on an
   outer End island and on the Moon, `acts-5-9-in-full.md`). Size M.* **The Surveyor**, the Starwatch's survey craft,
   still mapping where stars fall. **Verb: run it down before it reports.** When it sees you it flies for the
   observatory's dish; bring it down, or cut its mast, before it gets there. If it reports, nobody dies: the
   observatory wakes and its drones and a hangar-crew-sized muster come for the group's Moon base. Low gravity makes
   the chase. Roads that differ in what the player does (README § Principles, "Many roads, each distinct"): shoot it down from
   range (fight), outfly it to the mast with wings or jets (move), or jam the dish so a report never lands (tech; the
   condition tested is "a transmitter in range of a live dish", not a key item). **Hook:** the astronomers are long gone; their instruments still report the Second Starfall to no one,
   and the first report in centuries is about you. Terraria shape: the Martian probe and Saucer; Thorium's Star
   Scouter. Near-verb: the Gleaning's "catch the runner" is an invasion's test, not a rung's.
3. **No boss comes up on a line.** *Acts 4-5, the water bosses' own places. Size S.* **The boss catch**: a Tide catch
   entry that spawns an entity instead of an item, behind a lure, a water, a depth and a moon condition. First users:
   the Maze Mother (Act 4, the Ice Maze's deep water), Captain Cornelia (Act 5, maze water, in place of or beside the
   Shell Horn), the Hullbreaker (Act 5, the Abyssal Chasm). **Verb (the player's): fish it up.** It is a fishing
   road to bosses that today are reached only by finding their place and using an item, and it counts as a road under
   README § Principles, "Many roads, each distinct", because the player does something different: reads water, moon and
   depth and plays the line. No new boss. The Enhanced Celestials blood
   moon, once it is the Dissonance surge, is the natural moon condition. Terraria shape: Duke Fishron, the Old Duke,
   the Blood Moon fishing minis.
   **Built (#1165):** Tide fork change 11 (`CreatureCatchData`, `tide:bait`, `tide:fluid_volume`); Core's
   `data/tide/fishing/creatures/`: the Maze Mother (esca, deep maze water), Cornelia (Ship Graveyard Echo, full-moon
   nights), the Hullbreaker (lanternfish, the chasm's big water); defaults in `design-calls-sweep-1130.md`.
4. **The Act 2 side boss sits in an Act 3 ring.** *Act 2, the Settling ring. Size S.* The Thrummother's Waxen
   Hollows place in "jungle and Verdigris Wilds climates" (`04` line 19), and `rings/overworld.json` holds every jungle
   and `verdigris_wilds` in the frontier ring (Acts 3-4). Add Settling sites: Heathmoor (heather honey and bees,
   `biomes.md`) when it is registered, a Settling flower or forest biome until then. **Verb unchanged: read her
   dance.** **Hook:** the comb country is where the first settlers kept bees. This also gives a Settling biome its
   first boss.
5. **Invasions end without a boss.** *Acts 4, 5, 7 and 8. Size S each.* Promote the leader each invasion already has
   to a barred miniboss held to BRIEF's fairness rules (tells, grace, way out) and party scaling, with its invasion's
   verb as its own: the Gleaning's elder (**catch it before it blinks**: it carries the best stack and can't teleport
   while it holds it), the Cinder Host's Wildfire (already a mid-boss, `fauna.md` line 41: give it the bar and
   BossArena's leash), Smog Night's worst-stack wraith (**clean the stack it feeds on**), and the Eclipse's last elite,
   which walks out of the Starwake (**its trick changes with the crater it stands in**). No new invasion and no new
   system; the Eclipse capstone is the Starwake's one fight. Terraria shape: Pumpking, Ice Queen, Betsy, Mothron, the
   Acid Rain minis.
   **Built (#1166):** the invasion file's `leader` (bar, grace, scaling, leash, verb, drop); the Wildfire leads the
   Cinder Host and the Stackfed Smog Night. 2026-12-09: the elder's verb `blink` (a thief of the biggest stack that
   can't blink while it holds it, portal motes as it nears the edge, gone with the stack at the edge) and the Eclipse
   elite's `crater` (one Starborn trick at a time, the trick of the Starfall crater it stands in) are written, not
   compiled.
6. **Hollow pays nothing of its own.** *Every rung, first Hollow kill. Size S.* **The Hollow relic**: a cast bellbronze
   statuette of the boss, one per player present at their first Hollow kill (the BossShares pattern), placeable and
   counted as a museum exhibit (`Settlement.exhibited`, `DESIGN-CALLS.md` museum prestige). **Verb (the player's):
   prove it in Hollow.** No stats, so it adds no power curve. Terraria shape: Master relics.
7. **The fishing lens has no fight of its own, and nor does the karst.** *Acts 3-4, Sinkwater Karst (`biomes.md`;
   until it is registered, the Sinkhole microbiome in Frontier limestone). Size M.* **The Old Grouper**, the fish
   every angler in the karst swears is down there. **Verb: choose where it breathes.** Hooked by a live bait lowered
   into a sinkhole at night, it must surface at an open sinkhole; the group caps the holes it doesn't want (blocks,
   ice, a hatch), waits at the one left open, and strikes when it rises. Bubbles show the hole 30 ticks early.
   **Hook:** it grew huge on Resonance leaking from a drowned artificer pump-house (the Drowned Quarter, `worldgen.md`
   line 154). Near-verbs checked: the Keeper of Tides takes its boss out of water; the Abbot digs; neither manages
   which opening a boss must use. Terraria shape: Duke Fishron's bait, Calamity's Great Sand Shark (make it surface).
8. **The Settling ring's own biomes have no fight.** *Act 2, Blackmoss Fen (drafted; `bloomingnature:fen` is in the
   Settling ring today). Size M.* **The Peatmaw**, a bog pike grown old in the peat. **Verb: lay your footing.** It
   drags anyone standing on bare bog under; the group fights from hurdles, planks and wattle it lays (Act 0 Hazel
   Coppice withies), and it can't reach up through laid ground, so the arena is what you build. Near-verb: the Abbot
   digs into a floor for cover; this builds the floor. **Hook:** the fen keeps bodies, and among them are earlier
   wakers in pod suits with their Iteration tags still legible: the Act 0 reveal ("Others woke before you, and didn't
   last") made literal. Take this only if thin spot 4 leaves Act 2 short. Terraria shape: Thorium's and Calamity's
   early optional bosses.

Considered and left out: a duo boss (Twins; the Warden and the Chord already split the group), a Starwake boss
separate from the Eclipse's capstone (Act 8 is full), anything in Act 5 (about 20 fights), any ice boss, a hidden
superboss (Primordial Wyrm; lean), Rage (one meter).

## Findings outside the gaps

- **F1. The Thrummother is off its act** (thin spot 4): an Act 2 side boss whose only sites are in the Acts 3-4 ring.
  Answered 2026-12-10 (#53): Waxen Hollows also place in the Heathmoor, which is now guaranteed in the Settling ring.
- **F2. The Occultor and the Keeper of the Meridian share a verb.** The Occultor (`19-prism-choir.md`, "Citadel
  mid-boss"): "keep it lit. It is hurt only while a beam is on it, and it drifts." The Meridian
  (`aether-side-bosses.md` verb check): "she can be struck only inside ambrosium light, and she snuffs any light that
  stands still"; that check says "Nothing else on the ladder fights in the dark", which predates or missed the
  Occultor. Both teach "keep light on a moving boss". Call 5.
- **F3. The arena-device count is past README's ceiling.** README ("Checked and left alone", ladder texture) counts
  six bosses that work an arena device and says a seventh is one too many. The citadel mid-bosses add the Governor's
  brakes (`16`, "brake the spin ... pulling brakes together") and the Capacitor's insulation (`18`), and the Occultor
  works the Choir's mirrors. Worth a pass by the bosses lane; the mid-bosses are short fights, so it may stand.
- **F4. The ledger has no boss rows for the drafted rungs** (Matriarch, Mossback, Thrummother, Ooze Regent, the war
  engines, the Reaches); only the four built Frontier bosses have `mob:exile_frontier:*` rows. Expected while they are
  plans, but the act-thickness table above had to add them by hand.

## 3. Calls for Ian

1. **A boss for the Hollowed (thin spot 1).** (a) The Cairn-Speaker, won by turning its congregation (people lens,
   non-lethal); (b) a plain Hollowed war-priest fight (fight lens only); (c) none: the Wither is their boss.
   **Recommend (a)**: it is the only boss on the ladder a group can win by talking, and it starts the defector arc.
2. **Fishing and bosses (thin spots 3 and 7).** (a) The boss catch only, for the three water bosses we have; (b) the
   boss catch plus the Old Grouper; (c) neither. **Recommend (a) now**, the Grouper only if Acts 3-4 fishing needs a
   peak after the boot.
3. **Act 9's Moon fight (thin spot 2).** (a) The Surveyor as a miniboss (no core); (b) promote a hangar quartermaster
   instead (one design, `acts-5-9-in-full.md`); (c) leave the Moon to survival and building. **Recommend (a)**: Act 9
   is the thinnest late act, and a chase is a verb nothing else teaches.
4. **A Hollow reward (thin spot 6).** (a) The Hollow relic, a museum statuette, no stats; (b) nothing: the challenge
   is the reward; (c) a cosmetic Tinkers finish instead. **Recommend (a).**
5. **The Occultor and the Meridian collide (F2).** (a) The Meridian changes (the observatory's false night stays; her
   verb becomes something without held light); (b) the Occultor changes (it teaches the beam rules another way);
   (c) keep both as a deliberate rhyme, an act and a dimension apart. **Recommend (b)**: the Meridian's build issue
   (#734) and Ian's verdict (b) came first, and the Choir teaches beams itself.

Defaults applied without a call: invasion leaders become barred minibosses (thin spot 5), the Thrummother gets
Settling sites (thin spot 4), and the Peatmaw waits unless Act 2 is still short.
