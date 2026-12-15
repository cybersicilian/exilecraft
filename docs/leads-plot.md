# The progression plot: every tab, Act 0 to Afterlight (draft, 2026-11-29)

**2026-11-30:** the Leads are gone; each chapter below is now an advancement tab and each lead a node (Ian: "ditch
the quest book and all advancements"). The system is [progression/advancements.md](progression/advancements.md); the
sources are `tools/advancements/tabs/`. What was built from this plot, and what was skipped or approximated, is in
DESIGN-CALLS § "Progression on advancements". Read "lead" as "node" and "chapter" as "tab" below.

The plan for the quest line. It answers
[#260](https://github.com/cybersicilian/exilecraft/issues/260): a chapter for every act, each ending on the lead
that opens the next. Sources: the 43 leads in the game today, the act table in
[progression/README.md](progression/README.md), the boss ladder in [bosses/README.md](bosses/README.md), the story in
[inspiration/2026-11-29-story-acts-0-10.md](inspiration/2026-11-29-story-acts-0-10.md) and the subsystems by act in
`docs/progression/matrix/*.json`.

## Ian's calls (2026-11-29)

1. **Fuller book, about 180 leads.** A lead for every new verb, and for most single-craft subsystems too (backpacks,
   the keg, guns, the glider, the horse crank, schematics). Decor, palettes and stat tiers still get none. The plot
   below comes to 191.
2. **Trades get their own chapters.** Cooking, fields, bees, critters, fishing, alchemy, each magic school, enchanting
   and the Commons each run across acts in a chapter of their own, beside the act chapters.
3. **A quest party.** Players who form a party share one book (below). This replaces the town-shared leads idea in
   #262.
4. **Build #13 first.** The Dissonance, the Splinter Matriarch and the Mossback Engine come before the rest of the
   Leads work, so the Act 2 and 3 chapters ship with their boss lines.

## Shape

- **Act chapters** hold the story. Each has a **spine** (find the act's opener, reach the boss, beat it, hold its
  material) and the act's own verbs that belong to no trade: places, power, storage, travel, fights, gear and the
  act's resident. The spine's last lead is the `after` of the next act's first. It is the one path a player must
  follow.
- **Trade chapters** follow one craft from its first tier to its last. A trade chapter is written in when its first
  lead opens (by `after` or `early`). Each later lead names its act and waits on that act's first spine lead as well
  as on the trade lead before it, so a trade never runs ahead of the materials it needs.
- **Branches never lead into the spine.** Skipping any branch or trade never blocks the story.
- **Lean leads.** One to three steps each. `have` for things made, `trigger: place` for stations, `kill` for beasts,
  `dimension` or `biome` for places. Several bosses of one place share a lead, one step each. The how-to goes in a
  Note, never in the lead.
- **One resident per act** from Act 4 on, in the act chapter: find them, bring them home.
- **The Pod Log** needs no leads: its entries read the boss flags the spine already sets.
- **Size.** 191 leads in 25 chapters: the 43 that exist (3 of them move to a trade chapter) and 148 new. 38 of the
  new leads wait on content that isn't built yet.

Status in the tables: **have** = in the game now; **new** = to write; **waits** = needs content not built yet (issue
named); **moves** = exists, changes chapter. `early:` means the lead is written in when its subject is first found.

## The quest party

A party is two to eight players who share one Leads book. It is ours, built on the Ledger, with no menu.

- **Forming.** Sneak-use your Ledger on another player to offer; they do the same back to accept. Any member can
  bring in more. The Leads spread's first page shows the party as signatures.
- **Leaving.** Click your own signature on that page to strike it out. You keep a copy of the book as it stands, and
  leads you close after that are yours alone. Rejoining merges the books again.
- **Progress is the party's.** Every step and every close counts for all members, online or not. A `have` step counts
  when any member carries the items. Joining merges both books: whatever either side had closed is closed for all.
- **Rewards go to everyone.** Notes and learned flags are written for every member. A `give` item goes to each member
  (offline members get it on their next login).
- **Outside the party** nothing changes: kills are still shared with anyone within 48 blocks.

Code: a party store (SavedData keyed by party id) beside `LeadsSaved`; `LeadProgress` reads the party's record when
the player is in one. Tracked in [#262](https://github.com/cybersicilian/exilecraft/issues/262).

**Town-shared nodes (#262, 2026-12-09):** `"shared": "town"` on a node (or a tab) in `tools/advancements/tabs/` makes the
town close it for everyone: `ProgressGroups` (exile-core, a SavedData) keeps each group's members and earned nodes;
Exile Commons names the `town` kind: a player in the settlement they stand in, if they are a citizen there (the charter holder or a housemate, `Town.member`, or anyone with an account at the town). Strangers passing through share nothing.
Earning one awards it to online members at once and to the others on login; joining merges both sides. The page
marks it "(Shared: the whole town closes this together.)". Only `commons/founding` is marked so far; party-shared
boss chapters would register another kind. Not compiled or booted yet.

---

# Act chapters

## Act 0: Landfall (`exile_core:landfall`, 13 have, 7 new)

**2026-11-30:** superseded by the node map in [progression/acts/act-0-landfall.md](progression/acts/act-0-landfall.md):
the closer is now the capstone `copper_sings` (the Cracked Tuning Fork), not Copper.

Opener: waking in the pod. Closer: Copper (casting), which opens the Tolling Ring.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| awake | — | wake; hold flint | the chapter | have |
| hands, stump, twist, edge, bound | awake | logs, fibre, loose rock; stump; cordage; knapped head, dagger; hand axe, bark strip | stump | have |
| fire | twist | bow drill; light a campfire | fire | have |
| first_night | awake | live through a night | — | have |
| keep | twist | rope a stockpile; a basket or crock | stockpile | have |
| hunt | edge | kill a grazer; rawhide strip; hide sack | — | have |
| clay, table | fire | clay, unfired ware, pit kiln, a crock; eat, cooking pot | pottery | have |
| copper | clay | native copper, crucible, a mould, a cast pickaxe | casting | have |
| **dry** | hunt | place a drying rack; hold leather | tanning | new |
| **turning** | copper | andesite alloy; place a water wheel; place a millstone | rotation | new |
| **roof** | keep | a room the home score counts | — | new |
| **bandage** | first_night | treat a hurt limb | — | new |
| **grave** | early: respawn | recover your grave | — | new |
| **ride** | early: mount a horse | ride a horse; hold a Copper Horn | — | new |
| **blood_moon** | first_night | live through a lunar event | — | new |

`dry` is step 13 of [act0-first-hour.md](act0-first-hour.md), which has no lead yet. `turning` puts Create's rotation
in the act the README gives it.

## Act 1: The Tolling Ring (`exile_frontier:tolling_ring`, 3 have, 11 new)

Opener: the cracked tuning fork at night. Closer: bellbronze, which opens the Dissonance.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| night_bells | copper | andesite alloy, amethyst shard, cracked tuning fork | — | have |
| ring_falls | night_bells | kill the Tolling Ring | — | have |
| bellbronze | ring_falls | bellbronze ingot, tuned core | — | have |
| **smeltery** | copper | place a smeltery controller; cast an iron ingot | iron | new |
| **press** | turning | place a press and a mixer; hold brass | processing | new |
| **coke** | smeltery | coke; cast iron | Hot heat | new |
| **pipes** | press | place a pump; fill a fluid tank | fluids | new |
| **schematic** | press | place a schematicannon | — | new |
| **horse_crank** | turning, ride | place a horse crank with a horse on it | — | new |
| **socket** | early: pick up a gem | socket a gem in a Tinkers tool | affixes | new |
| **first_gun** | smeltery | hold a gun and bullets | — | new |
| **backpack** | keep | wear a backpack | — | new |
| **glider** | press | hold the ornithopter glider | — | new |
| **meteor** | early: enter a Starfall crater | hold sky stone; find an inscriber press | — | new |

## Act 2: Shards and Steam (`exile_frontier:shards_and_steam`, 3 have, 7 new)

Opener: the Dissonance and its three Discord Hearts. Closer: Shardglass, which opens the overgrown shrine.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| **sour_ground** | bellbronze | enter the Dissonance | — | waits #13 |
| **three_hearts** | sour_ground | hold three Discord Hearts | — | waits #13 |
| **matriarch_falls** | three_hearts | kill the Splinter Matriarch | — | waits #13 |
| **shardglass** | matriarch_falls | hold Shardglass | — | waits #13 |
| **harmonizer** | sour_ground | place the Harmonizer; tune sour ground back | — | waits #13 |
| steam | bellbronze | fluid tank; steam engine | steam | have |
| grey_metals | bellbronze | lead ingot; silver ingot | — | have |
| heart_of_the_sea | bellbronze | heart of the sea; place a conduit | — | have |
| **cave_biomes** | early: enter an Alex's Caves biome | hold one cave's signature material | — | new |
| **raid** | bellbronze | live through a Hollowed raid | — | new |

## Act 3: First Spark (`exile_frontier:first_spark`, 3 have, 9 new, 1 moves out)

Opener: the shrine heart repaired. Closer: Resonium, which opens the Sunken Foundry's sealed door.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| **shrine** | shardglass | repair the shrine heart | — | waits #13 |
| **mossback_falls** | shrine | kill the Mossback Engine | — | waits #13 |
| **resonium** | mossback_falls | refined Resonium; amethyst bronze | — | waits #13 |
| spark | steam | alternator; place a connector; electric motor | electricity | have |
| drawers | steam | full drawer; place a controller | — | have |
| monument | heart_of_the_sea | kill an elder guardian | — | have (check its act) |
| **wiring** | spark | run wires of two colours | wiring | new |
| **diesel** | spark | place a liquid-fuel burner on plant oil | — | new |
| **bronze** | spark | bronze; steel from the alloyer | — | new |
| **computer** | spark | place a computer and a monitor | computing | new |
| **wheels** | spark | place a physics assembler; drive a vehicle | vehicles | new |
| **cannon** | bronze | place a cannon mount; fire a shot | artillery | new |

`mana_pool` moves to Botany. The matrix puts ocean monuments at Act 5; check `monument`'s gate before moving it.

## Act 4: The Foundry Keeper (`exile_frontier:foundry_keeper`, 3 have, 8 new)

Opener: the Foundry's sealed door. Closer: Scorchsteel, which opens Heat and Storm.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| sealed_door | early: descent, cast lock or keeper seal | — | — | have |
| keeper | sealed_door | kill the Foundry Keeper; Keeper's crucible | — | have |
| scorchsteel | keeper | Scorchsteel ingot | — | have |
| **archivist** | keeper | free the Archivist; bring them to a town | resident | new |
| **nether** | keeper | enter the Nether | — | new |
| **foundry** | nether | place a Tinkers foundry; alloy a Nether metal | Blazing heat | new |
| **fortress** | nether | find a Nether fortress | — | new |
| **frogport** | keeper | place a packager and a frogport; post a package | packages | new |
| **pylons** | spark | place a steel pylon and a transformer | high voltage | new |
| **balloon** | keeper | lift a hot-air envelope | flight | new |
| **twilight** | early: enter the Twilight Forest | kill the Naga | — | new |

## Act 5: Heat and Storm (`exile_frontier:slag_regent`, 2 have, 6 new)

Opener: the Regent's and the Orrery's structures, in either order. Closer: both fallen, which opens the Sculk Tuning
Bell.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| regent | scorchsteel | kindled crucible; kill the Slag Regent; Cinderite | — | have |
| orrery | keeper | storm lens; kill the Gale Orrery; orrery gimbal | — | have |
| **stoker** | regent | find the Stoker; bring them to a town | resident | new |
| **storm_night** | orrery | live through a storm night | — | waits #422 |
| **aether** | orrery | enter the Aether | — | new |
| **aether_dungeons** | aether | kill the Slider; the Valkyrie Queen; the Sun Spirit | — | new |
| **rails** | regent | place two train stations; run a train between them | trains | new |
| **dead_king** | early: find the Dead King's crypt | kill the Dead King | — | new |

## Act 6: The Warden (`exile_frontier:warden`, 2 have, 5 new, 1 moves out)

Opener: the Sculk Tuning Bell. Closer: the Warden falls, which opens the fortress altar.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| **tuning_bell** | regent, orrery | hold the Sculk Tuning Bell | — | new |
| deep_dark | tuning_bell (was regent) | enter the deep dark; echo shard | — | have |
| warden_falls | deep_dark | kill the Warden | — | have |
| **delver** | deep_dark | free the Delver; bring them to a town | resident | new |
| **ear_cups** | deep_dark | hold tuned ear-cups | — | waits (muffling) |
| **sculk_radar** | deep_dark | place a sculk radar | sensing | new |
| **otherside** | warden_falls | enter the Otherside | — | new |

`terrasteel` moves to Botany. The echo-key vault joins as a lead when biome keys are built.

## Act 7: The Wither (`exile_frontier:wither`, 4 have, 6 new)

Opener: the fortress altar. Closer: the Nether Star, which opens the eyes of ender.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| three_skulls | warden_falls | wither skeleton skull; soul sand | — | have |
| wither_falls | three_skulls | kill the Wither; Nether Star | — | have |
| beacon | wither_falls | place a beacon | — | have |
| network | wither_falls | certus, fluix; place a controller and a drive | me_network | have |
| **turncoat** | wither_falls | a Hollowed who changed sides moves into a town | resident | waits #423 |
| **current** | wither_falls | place an Oritech generator; run a machine on FE | FE | new |
| **refinery** | current | crude oil; place the refinery | oil | new |
| **catenary** | rails, current | power a train from a catenary wire | — | new |
| **respirator** | current | Tinkers respirator modifier | — | waits (smog) |
| **lost_castle** | early: find the Lost Castle | open its keep | — | new |

## Act 8: The Ender Dragon (`exile_frontier:ender_dragon`, 3 have, 6 new, 1 moves out)

Opener: the eyes of ender. Closer: the Dragon falls (Hardmode), which starts the Second Starfall.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| eyes | wither_falls | eye of ender; follow one | — | have |
| dragon_falls | eyes | enter the End; kill the Dragon | hardmode | have |
| outer_end | dragon_falls | shulker shell; dragon's breath | — | have |
| **crater** | dragon_falls | stand in a Second Starfall crater; hold a Resonant mote | — | waits (Starwake) |
| **eclipse** | dragon_falls | live through the Eclipse | — | waits #422 |
| **void_worm** | outer_end | kill the Void Worm | — | new |
| **shipyard** | dragon_falls | place the rocket shipyard; fly an asteroid mission | — | new |
| **reactor** | current, dragon_falls | place the uranium reactor | fission | new |
| **airship** | balloon, dragon_falls | lift a levitite airship | — | new |

`gaia` moves to Botany.

## Act 9: Above the Sky (`exile_frontier:above_the_sky`, 4 have, 9 new)

Opener: the Second Starfall. Closer: the Stellar Cannon reached and its chargers woken, which opens the Reaches. The
Cannon stands at the south pole with the Vigil round it ([stellar-cannon.md](stellar-cannon.md)); it is found, not
built. CelesTech's placeable one is the Portable Stellar Cannon.

| Lead | After | Steps | Opens | Status |
| --- | --- | --- | --- | --- |
| **hangar_key** | crater | cast a hangar key from Resonant motes | — | waits (war engines) |
| **leviathan_falls** | hangar_key | kill the Sapper Leviathan | — | waits |
| **foreman_falls** | hangar_key | kill the Crane Foreman | — | waits |
| **harrier_falls** | hangar_key | kill the Iron Harrier | — | waits |
| **stellar_cannon** | leviathan_falls, foreman_falls, harrier_falls | reach the Stellar Cannon at the south pole; wake its four chargers | — | waits |
| **pilot** | moon | find the Pilot at the Moon observatory; bring them home | resident | new |
| **rocket** | shipyard | build a crewed rocket | — | new |
| orbit | dragon_falls | reach space | — | have |
| moon | orbit | land on the Moon | — | have |
| star_radar | orbit | place a star radar | — | have |
| spatial | network, orbit | spatial cell; place a spatial IO port | — | have |
| **space_suit** | rocket | wear the space helmet and anchor boots | — | new |
| **implant** | orbit | have an implant fitted | — | new |

## Act 10: The Four Reaches (new chapter, 9 new)

Opener: the Stellar Cannon. Closer: four keys, which open the Dark Realm. The four Reaches open together and run in
any order.

| Lead | After | Steps | Status |
| --- | --- | --- | --- |
| **gearward** | stellar_cannon | build the Great Flywheel; enter the Gearward | waits #434 |
| **kiln** | stellar_cannon | build the Mega Foundry; enter the Kiln | waits |
| **stormwire** | stellar_cannon | build the Discharge Tower; enter the Stormwire | waits |
| **prism** | stellar_cannon | build the Prism Array; enter the Prism | waits |
| **escapement** | gearward | kill the Escapement; hold its key | waits |
| **crucible_wyrm** | kiln | kill the Crucible Wyrm; hold its key | waits |
| **arc_tyrant** | stormwire | kill the Arc Tyrant; hold its key | waits |
| **prism_choir** | prism | kill the Prism Choir; hold its key | waits |
| **stranded** | any one Reach | bring a stranded earlier Iteration home | waits |

## Act 10, the end: The Hollow Star (new chapter, 3 new)

| Lead | After | Steps | Status |
| --- | --- | --- | --- |
| **four_keys** | the four Reach bosses | load the four keys into the Stellar Cannon; fire it | waits |
| **dark_realm** | four_keys | enter the Dark Realm | waits |
| **hollow_star** | dark_realm | kill the Hollow Star | waits |

The closing line is the ending's one image: the sky fills with stars.

## Afterlight (new chapter, 4 new)

| Lead | After | Steps | Status |
| --- | --- | --- | --- |
| **twelfth_pod** | hollow_star | stand at the opened twelfth pod | folded into `archon` ("The Twelfth Pod"): the hatch has no trigger of its own |
| **echoes** | hollow_star | kill the three Echoes | written: `hollow_star/echoes`, optional, loads with the Hollow Star |
| **archon** | hollow_star | kill the Archon (the Echoes are optional) | written: `hollow_star/archon`, optional |
| **recurrence** | archon | finish the Recurrence (the boss rush) and learn Recall | written: `hollow_star/recurrence`, optional; the Starseed has its own node |

---

# Trade chapters

Each lead names its act. "After" lists the trade lead before it; the data adds the act's first spine lead on top.

## The Kitchen (`exile_core:kitchen`, 7 new)

Opens when `table` closes.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **stove** | 0 | table | place a stove; cook in a skillet | new |
| **salt** | 0 | stove | hold rock salt; salt a cut of meat | new |
| **keg** | 1 | stove | place a keg; ferment one thing | new |
| **wine** | 1 | keg | place a fermentation barrel; hold aged wine | new |
| **feast** | 2 | stove | place a feast | new |
| **chocolate** | 3 | feast | hold chocolate | new |
| **far_cuisine** | 4 | feast | eat a Nether or End dish | new |

## The Fields (`exile_core:fields`, 7 new)

Opens when the first seed goes in.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **sow** | 0 | early: plant a seed | till farmland; plant a wild crop | new |
| **harvest** | 0 | sow | harvest and replant a crop by hand | new |
| **vineyard** | 0 | sow | grow grapes; stomp them in the pot | new |
| **season** | 0 | harvest | bring in a crop in its season | new |
| **cistern** | 1 | harvest | water a dry field from a cistern | waits #475 |
| **sprinkler** | 1 | harvest | place a sprinkler | new |
| **seed_crop** | 7 | sprinkler | grow a resource crop | new |

## The Apiary (`exile_core:apiary`, 4 new)

Opens when a wild bee is caught.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **wild_bee** | 0 | early: catch a bee | hold a bee in a jar or net | new |
| **hive** | 2 | wild_bee | place an apiary; hold comb from it | new |
| **thrummother** | 2 | hive | kill the Thrummother | waits (side boss, #53) |
| **mellarium** | 3 | hive | place the mellarium | new |

The gene lab (Act 7, designed) joins when it is built.

## Critters (`exile_core:critters`, 6 new)

Collecting and husbandry. Opens on the first critter caught or tamed.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **net** | 0 | early: hold a bug net | net a butterfly | new |
| **jar** | 0 | net | keep a critter in a jar or cage | new |
| **terrarium** | 0 | jar | keep a critter in a terrarium room | new |
| **companion** | 0 | early: tame a small animal | tame a companion; breed two animals at a trough | new |
| **dig_site** | 1 | early: find a dig site | dig up an ancient egg; hatch it | new |
| **moa** | 5 | companion | hatch a moa in the Incubator | new |

## Fishing (`exile_core:fishing`, 3 new)

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **rod** | 0 | early: hold a rod | land a fish | new |
| **bait** | 0 | rod | land a fish on bait | new |
| **angler** | 5 | bait | bring a resident the fish they asked for | waits (resident asks) |

## Alchemy (`exile_core:alchemy`, 5 new)

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **cauldron** | 1 | fire | place the alchemy cauldron; brew a draught | new |
| **flask** | 1 | cauldron | fill a flask | new |
| **cure** | 1 | cauldron | cure a sickness with a draught | new |
| **elixir** | 2 | flask | hold one of Iron's elixirs | new |
| **many_brews** | 3 | flask | brew five different draughts | new |

Alchemy grows with the brew list: add a lead per new brewing verb, never per brew.

## Spellcraft (`exile_core:spellcraft`, 3 new)

Iron's Spells.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **scroll** | 1 | early: find an inscription table | inscribe a scroll | new |
| **tome** | 1 | scroll | hold a spell book; learn a spell | new |
| **ward_ring** | 2 | tome | wear a ward ring | new |

## Glyphcraft (`exile_core:glyphcraft`, 5 new)

Ars Nouveau.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **source** | 3 | early: hold a Source gem | place a Source jar | new |
| **glyphs** | 3 | source | place a scribe's table; hold a spell book | new |
| **chimera** | 3 | glyphs | kill the Wilden Chimera | new |
| **apparatus** | 4 | glyphs | place the enchanting apparatus | new |
| **ritual** | 5 | apparatus | light a ritual brazier | new |

## Botany (`exile_core:botany`, 4 new, 3 move in)

Botania.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **petals** | 0 | early: pick a mystical flower | hold petals | new |
| **apothecary** | 3 | petals | place the petal apothecary; grow a functional flower | new |
| mana_pool | 3 | apothecary (was steam) | mana spreader; place a mana pool | moves |
| **infusion** | 3 | mana_pool | infuse an item in the pool | new |
| **runes** | 4 | infusion | hold manasteel and a rune | new |
| terrasteel | 4 | runes (was mana_pool) | terrasteel ingot | moves |
| gaia | 8 | terrasteel, dragon_falls | place a Gaia pylon; kill the Gaia Guardian | moves |

## The Dark Arts (`exile_core:dark_arts`, 5 new)

Goety and the Ara Vitae.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **dark_altar** | 5 | early: find a Goety crypt | place the dark altar | new |
| **servant** | 5 | dark_altar | cast a focus from the Dark Wand; bind a servant | new |
| **blood_altar** | 5 | early: find a blood altar | place the blood altar; fill a blood orb | new |
| **sigil** | 5 | blood_altar | hold a sigil | new |
| **demon_realm** | 7 | blood_altar | enter the Demon Realm | new |

## The Library (`exile_core:library`, 3 new)

Enchanting.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **library** | 3 | early: hold a bookshelf | place an enchanting table with shelves around it | new |
| **liquid_resonance** | 3 | library | hold liquid Resonance from the mechanical grindstone | new |
| **blaze_enchanter** | 4 | liquid_resonance | place a Blaze Enchanter | new |

## The Commons (`exile_commons:commons`, 6 new)

Towns, trade and the Chronicle.

| Lead | Act | After | Steps | Status |
| --- | --- | --- | --- | --- |
| **founding** | 0 | roof | write the Founding Record | new |
| **town** | 1 | early: enter a settlement | trade a copper coin with a townsperson | new |
| **calling** | 1 | town | finish one of the reeve's asks | new |
| **shop** | 1 | town | place a Salepoint and sell one thing | new |
| **deed** | 2 | calling | hold an Outpost Deed; keep a chunk | new |
| **rail_town** | 5 | shop | link two towns by train | new |

---

## Triggers and step kinds this needs ([#907](https://github.com/cybersicilian/exilecraft/issues/907))

Most steps use kinds that exist. New triggers:

| Trigger | Fired by | Used by |
| --- | --- | --- |
| `exile_commons:resident_joined` (the resident's id as match) | Commons, a found resident takes a house | archivist, stoker, delver, turncoat, pilot, stranded |
| `exile_core:room` (with the room kind) | Core `home`, when a room first scores | roof, terrarium |
| `exile_commons:trade`, `exile_commons:sell`, `exile_legends:ask_done` | Commons and Legends | town, shop, calling |
| `exile_core:socket` | the Apotheosis bridge, a gem set in a Tinkers tool | socket |
| `exile_core:limb_treated` | First Aid compat | bandage |
| `exile_core:grave_recovered` | Gravestone compat | grave |
| `exile_core:event_survived` (the event's kind) | invasions (#422), lunar events | blood_moon, raid, storm_night, eclipse |
| `exile_core:brew` (the brew's id), counting distinct brews | Core alchemy | cauldron, cure, many_brews |
| `exile_core:in_season` | Core seasons, a crop harvested in its season | season |
| `exile_core:catch` (the critter's id) | jars, nets, cages | net, jar, wild_bee |
| `exile_frontier:harmonized` | the Harmonizer | harmonizer |
| `exile_frontier:cannon_fired` | the Stellar Cannon | four_keys |

Third-party verbs with no event of their own (a vehicle driven, a train run between stations, a package posted, a
focus cast) use an `advancement` step where the mod has one, or a small hook in Exile Compat.

## Code the trade chapters need ([#906](https://github.com/cybersicilian/exilecraft/issues/906))

- Chapter JSON gets `"kind": "trade"` and no `act`. Act chapters keep `act`.
- The Leads spread lists the act chapters first, then the trade chapters written in so far, in the order they were
  found. The arrows by the heading turn through both.
- A trade lead's `act` field adds that act's first spine lead to its `after` when the book is built, so the data
  stays short.

## Fixes to the leads that exist

1. Move `mana_pool`, `terrasteel` and `gaia` to Botany (a lead may name another file's chapter).
2. `deep_dark` follows `tuning_bell`, not `regent`.
3. Check `monument`: the matrix puts ocean monuments at Act 5, but the lead sits in Act 3.

## Order of work

1. **#13**: the Dissonance, the Harmonizer, Discord Hearts, the Splinter Matriarch and the Mossback Engine (Ian's call).
2. **Trade chapters in code** (#906) and **the quest party** (#262), so the data has somewhere to go.
3. **The data whose content is in the pack today**: the act branches for Acts 0 to 9 and the twelve trade chapters,
   about 110 leads, data and lang only, with `tools/leads/check_leads.py` passing.
4. **The new triggers** (#907), residents first (six leads), then events and rooms.
5. **The spines that wait on bosses**, chapter by chapter as each lands (the war engines, #434, #182).
