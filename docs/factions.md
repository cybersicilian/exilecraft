# The core factions

Ian, 2026-12-03: "Let's talk who the core factions are in this world, perhaps, and perhaps they can inform questlines
in addition to other content." His calls, by card the same day, are in
[DESIGN-CALLS.md](progression/DESIGN-CALLS.md) § "The core factions". This doc says who the factions are, what each
one owns in the pack, and how their questlines (Exile AI's order lines, [exile-ai.md](exile-ai.md)) are built.

## Three layers, one of them core

The world already had three kinds of faction that didn't meet. They stay as they are; this doc names which of them
carry questlines.

| Layer | Who | What they do | Where |
| --- | --- | --- | --- |
| **Core factions** (this doc) | The Crown, the Starwatch, the Hollowed, and the living Vigil | Fixed in every world. Each has an answer to the Hollow Star, a seat, ranks, and an order line a character can join, climb and lead | Below |
| **Peoples** | Deep Ones, Umvuthana, Kobolds, the Hunters' Lodge, the Blood Courts, the Moon Packs (open); Cinder Host, Gleaning (locked); the Hush (not a people) | Standing with towns, envoys, recruits, bargains, kin races | [mob-uses-and-factions.md](mob-uses-and-factions.md) § 4, [characters.md](characters.md) § The factions' races |
| **The spine's dead** | The order of artificers, the Vigil's dead, Kaplan's colliers, the Archon and his Eleven | Never joined. They are what the order lines uncover | [lore/history.md](lore/history.md) |

**The fifth: the Adherents** (Ian's card, 2026-12-04; [places/grand-aester.md](places/grand-aester.md),
[#2266](https://github.com/cybersicilian/exilecraft/issues/2266)). The faith of the returning Light, seated at Grand
Aester; their answer is **keep faith with it** (the Light will come back for those who kept clean), their verb
*absolve*: confession, a penance and a pardon through the crime system's pardon. Joined freely like the Crown. The
Vigil hides among their clergy, so the Adherents' band-IV beat is finding that one confessor is the Vigil's. Ranks:
Penitent (confession), Almoner (sanctuary), Confessor (absolve another), Keeper of the Lens (lead). Data:
`legends/core_factions/adherents.json`, `legends/orders/adherents.json` (I the pilgrim, II a penance, III the lens,
the Director's crisis, IV the confessor, V the return); names in their own voice (`naming/cultures/adherent.json`).
Wired (uncompiled): confession at any town's cleric (`factions/AdherentConfession`); sanctuary in a chapel, absolving
another for the tithe, and the Lens's realm-wide pardon and Grand Aester sanctuary (`factions/AdherentPowers`, #3335).
The city is a capital style; the Blender Basilica and delta siting stay with #2266.

The procedural layer underneath, realms' houses, baronies and kingdoms ([realms.md](realms.md)), stays procedural.
The Crown is the realm ledger's kingdom in the Settling ring, so its rulers and crisis come from that world's history.

**The Artificers are a dead order** (Ian's card). They have no living guild and no capital: they are ruins, logs, "A
Measure of Bells" and the sealed Foundry. Nobody living owns the tech ladder. The Woken rebuild what the order left,
which makes the players its heirs without anyone saying so.

## The four

What makes a faction core is its answer to the world's one problem: the Hollow Star draws Resonance out of the world
([lore/history.md](lore/history.md)). Each answer is one verb, and each answer is partly right.

| | **The Crown** | **The Starwatch** | **The Hollowed** | **The Vigil** (secret) |
| --- | --- | --- | --- | --- |
| People | Settlers | Starwatch | Hollowed | Anyone: its members pass as townsfolk |
| Seat | Ashford, Seat of the Crown (ring 1, [capitals.md](capitals.md)) | Aelaris of the Great Glass (ring 3); the order's house on the best free peak | Vrakgath, Citadel of the Hollow Star (ring 5) | None. Cells in towns that meet by night, the Vigil at the south pole as their holy place ([stellar-cannon.md](stellar-cannon.md)) |
| Leader | The realm's monarch (realm ledger) | The Provost | The warlord | The Ringer, Maserrinth's living successor |
| Their answer | **Live without it.** Fields, stone, law: what the Star can't drink | **Measure it, and wait for it to fall.** They alone have watched what it does | **Give it back.** The stars were stolen, and the Taking is just | **End it.** The Cannon's shot is the end of the world, and they mean to see it fire |
| Verb | *hold* | *chart* | *take* | *hide* |
| Faith | The Chapel of the Wake | The night watch in the Vigil Chapel | The Shrine of the Hollow Star; the Taking at Hearthwatch | Maserrinth's books. The cult took its name from the Starwatch's night watch, and its cells meet in the Watch's chapels |
| What they make of the Woken | Strangers to count, swear and settle | They suspect what the Wake Hall is, and watch you | Thieves' tools: the pods drink from the pylons | The ones who will fire the gun |
| Kin races | Most of the settler species ([characters.md](characters.md)) | Starborn, Shardborn, Aerieborn, Coilkin | Illager, Drakekin | None of their own |

### What each one owns in the pack

Nothing new is a system. Each faction is the face of content that already exists:

| Faction | Content it fronts |
| --- | --- |
| The Crown | R8 titles and the Charter, laws and petitions (R2), Via Romana roads, husbandry and farming trades, town founding, court days, the war line against the Hollowed (R5) |
| The Starwatch | The sky and calendar ([sky.md](sky.md), [calendar.md](calendar.md)), Resonance and magic research, the Archive and rumours (R6), the Envoy title (it already needs Starwatch standing), observatories and the Moon observatory (Act 9) |
| The Hollowed | Raids, the Hollowed Muster, bargains, the defector ([#557](https://github.com/cybersicilian/exilecraft/issues/557)), the Wither's altar (Act 7) |
| The Vigil | Secrets and crime (R10), letters (Exile AI), Maserrinth's writings ([#1964](https://github.com/cybersicilian/exilecraft/issues/1964)), the Stellar Cannon's charging (Act 9) |

Each faction's **quartermaster** (an envoy-style shop, as the peoples' residents already have) sells its gear and
goods, with more of its stock opening at each rank. Gear is prefabs: real Tinkers items, one look per faction.

### The tensions

Joining is free (below), so the factions don't exclude one another. Their quarrels come from inside the lines:

- **Crown and Hollowed: the land.** A Hollowed raid undertaking costs Crown standing, and a Crown war line puts the
  march baronies against Vrakgath. This is R5's war line.
- **Starwatch and the Vigil: one secret.** The Starwatch's log of Starfall night shows Maserrinth ringing the stars
  down. The Starwatch must decide whether to publish it; the Vigil needs it kept quiet until the Cannon fires.
- **Starwatch and Hollowed: the creed.** Publishing the log proves the Hollowed half right: the stars *were* pulled
  down. Its deed raises the Hollowed's standing and their recruiting.
- **The Vigil and the player.** The player fires the Cannon at Act 10, which is the Vigil's whole hope. Its line feels
  like help until it isn't.

### The afflictions' peoples

Vampirism's and Werewolves' three sides are peoples, not core factions: standing with each town, gifts, a
quartermaster, and prejudice ([#3058](https://github.com/cybersicilian/exilecraft/issues/3058); Exile Legends
`legends/factions/{hunters,blood_courts,moon_packs}.json`).

| People | Members | Start | Wants | Quartermaster (the envoy, at friendly) | Kin |
| --- | --- | --- | --- | --- | --- |
| The Hunters' Lodge | hunters, the Hunter Trainer, the hunter Representative | wary | a vampire's fang or soul, a werewolf's tooth | the Hunter Trainer, who also stands guard: salt, garlic bread, wolfsbane, diffusers | none: players can't join the hunters |
| The Blood Courts | vampires, barons, the vampire Representative | hostile | blood bottles, hearts | the Representative: blood, orchids, hearts, the vampire book, a coffin | vampire characters |
| The Moon Packs | werewolves, the alpha, the Werewolf Representative | hostile | livers, raw meat | the Representative: pelts, wolf berries, cracked bones, a liver | werewolf characters |

- **Quartermasters keep a shop, no tasks.** The mods' task boards are off by config; a Representative or the Hunter
  Trainer moves into a friendly town as the people's envoy and sells its goods, closed while the town is hostile.
  One met in the wild keeps the mod's own behaviour.
- **The afflicted are kin** of their court or pack (`kin_forms`): its members leave one of their own be until struck,
  and their gifts count twice, as for a kin race.
- **Prejudice.** A townsperson within 16 blocks who sees an affliction show (the beast's shape, a vampire burning in
  the sun or drinking) thinks the worse of that character (`SAW_AFFLICTION`, −15, once an in-game day each), says so,
  and the word goes round. A Blood Court or Moon Pack envoy is not shocked by its own kind
  (`factions/AfflictionSightings`).

## Joining and ranks

**Join all freely** (Ian's card): one character may join, climb and lead every core faction. No oath closes another
line. What a line costs is standing elsewhere, by its own undertakings' deeds.

- **Standing per character.** Each character holds a standing with each core faction, keyed by `Characters.id` as
  claims are ([characters.md](characters.md)). Town standing with the peoples (#1239) is unchanged; a core faction
  also keeps a standing per town, which is what the Crown's and Hollowed's war lines move.
- **The Hollowed stay locked to towns.** Their bands raid as now and their standing with towns can't rise
  (`hollowed.json` `locked`). A *character* can still swear to them at the Hollow Spire, three ways: Illager kinship,
  walking in with the defector, or a bargain. A sworn character is left be by their bands, as kin already are.
- **The Vigil is found, not joined.** A rumour chain (R6, the Find objective) ends at a cell member, usually after a
  letter: someone knows you woke. Its members are townsfolk with a hidden mark that only a member, or the law's
  inquiry, can see.

Ranks are R8 titles under each faction's own names, each with a power the pack already has:

| Rank | The Crown | The Starwatch | The Hollowed | The Vigil |
| --- | --- | --- | --- | --- |
| 1 | Friend of the Crown: tolls waived, the monarch sees you | Friend of the Watch: the Great Glass and the Library open | Sworn: Hollowed bands leave you be | Kneeler: cells open their doors to you |
| 2 | Warden of a road | Envoy (R8) | Raider: ride with a band | Keeper of a cell: its members answer your letters |
| 3 | Champion of the Crown | Keeper of the Charts: rumours come to you by letter | Captain: a band answers you (Command squads) | Bell of the Vigil: the Ringer's books |
| 4 (lead) | Hand of the Crown: the council's chancellor | The Provost's voice | Warlord's hand | Ringer |

## The order lines

**One authored beat per act band, the rest from the world** (Ian's card). Today an order line (`story/Orders.wrap`)
is two service undertakings (Friend, Warden) and then a house's crisis the Director chose. A core faction's line
keeps that shape and adds its beats: fixed undertakings written once, with places and people cast from the world's
ledger, so every world tells them on its own ground. The crisis in the middle is still the Director's, from that
world's history (a disputed heir, a plague at the Starwatch's house, a cell betrayed).

Five act bands, one beat each. These are the draft beats (defaults under README rule 10; Ian can overrule any).
Each beat reveals no more than its act already does ([the story](inspiration/2026-11-29-story-acts-0-10.md)).

| Band | The Crown | The Starwatch | The Hollowed | The Vigil |
| --- | --- | --- | --- | --- |
| **I** (Acts 0–2) | **The count.** The Crown's reeves count the Woken; swear a town to the Crown or charter one | **A shard.** Chart a fallen shard on a Starfall night and bring its reading to the Great Glass | **The creed.** Read the Watch's creed tablets; take a Hearthwatch tithe for the Taking | **The letter.** Someone knows you woke. Find who sent it |
| **II** (Acts 3–4) | **The seal.** Ashford's first charter in the royal library bears the Archon's seal, the same as the Wake Hall ledger's (Act 4) | **The missing years.** The Wandering Light's logs skip the winters before the Starfall; find where they went | **The Muster.** Ride with a band on a town (costs that town's and the Crown's standing) | **Hide.** Keep a cell's secret from a reeve's inquiry (R10) |
| **III** (Acts 5–6) | **The levy.** Hold a march barony through a Hollowed siege | **The name.** The Hollow Star is named (Act 5); the Provost admits the order paid the Watch to look | **The heat.** Raid the Nether forges the order kept hot, before the Woken can use them | **The pages.** Take the order's war-plan pages ("four keys") before the Starwatch files them |
| **IV** (Acts 7–8) | **The crisis** (the Director's): the Crown's own succession or court faction, from the realm ledger | **The log.** Starfall night's log shows Maserrinth ringing. Publish it (Deliver it to a ruler) or bury it (Take it from the archive) | **The Wither** (Act 7): the star bound at the oldest shrine. Free it or keep it bound | **The pilgrimage.** Reach the Vigil at the south pole and kneel with the dead |
| **V** (Acts 9–Afterlight) | **The Crown's ask:** the Resonance goes to no one | **The Watch's ask:** the stars hold their places | **What's left:** when the Star falls, the Hollowed end (`hollowed.json`). Lead them home to a town, or into the Dark Realm after it | **The shot.** Help charge the Cannon. When the world doesn't end, the Archon offers the Ringer what the Vigil wanted |

Band V's asks are the factions' sides at Afterlight, where "the last fight decides who keeps the Resonance". They
are what each faction asks of you, never which ending you pick.

**Endings and deeds.** Each beat with a choice has two endings with different verbs (the Director's rule). Their
deeds are typed records the next world turn reads. For example, publishing the log raises the Hollowed's standing and
lowers the Vigil's; burying it does the reverse.

## Build

Text and data are most of it: order-line beats as data, the factions as Legends faction files, and the beats' text in
the story ledger. The issues:

| Piece | Where | Issue |
| --- | --- | --- |
| Order lines carry authored beats: a beat per act band merged around the Director's crisis, cast from the ledger | `libs/exile-rules` `story` (`Orders`, a new `OrderBeats`) | [#2111](https://github.com/cybersicilian/exilecraft/issues/2111) |
| The core factions as data: Crown, Starwatch and Vigil faction files; standing per character; ranks on R8; quartermasters; a character's oath to the locked Hollowed | Exile Legends `factions/`, Commons `realm/` | [#2112](https://github.com/cybersicilian/exilecraft/issues/2112) |
| The Crown's line | story ledger, beats | [#2113](https://github.com/cybersicilian/exilecraft/issues/2113) |
| The Starwatch's line | story ledger, beats | [#2115](https://github.com/cybersicilian/exilecraft/issues/2115) |
| The Hollowed's line | story ledger, beats | [#2117](https://github.com/cybersicilian/exilecraft/issues/2117) |
| The living Vigil: hidden members, the letter and rumour chain, cells, its line | Legends, Exile AI letters, story ledger | [#2119](https://github.com/cybersicilian/exilecraft/issues/2119) |

In the world (#2112, 2026-12-11): `factions/CoreFactions` loads `legends/core_factions/`, `CoreStandingData` saves each
character's standing, rank and oath, and `CoreFactionHooks` swears a character to the Hollowed (kinship, or a bargain:
an evoker takes a totem of undying), spares the sworn through the kin rule, gives an order line's titles their rank and
standing (`title`), and writes each standing in the Ledger's Diary. Defaults in DESIGN-CALLS.md § Core factions in the
world.

The living Vigil (#2119, 2026-12-11): `factions/VigilMarks` keeps which townsfolk of which towns carry the mark (a
town hides a cell by its own id, one in three); `factions/VigilHooks` sends the third-day letter naming a member,
makes the character a Kneeler when they find that member, and shows the mark (a faint soul flame) to whoever sees it.
By night a cell meets at a cleric's work site, a chapel's first (`factions/VigilMeetings`, #3346), and tells a
character of the Vigil who comes one secret; one who charged the Cannon gets the Archon's letter once it fires
(`factions/ArchonOffer`). Defaults in DESIGN-CALLS.md § The living Vigil in a live world.
