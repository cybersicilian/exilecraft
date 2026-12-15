# Magic progression, act by act

A pass over magic at every act, 2026-11-29. It reads the Magic tab
([archive](../handoff/design-doc/07-magic.txt)), the Design tab's act table, the skills tab (Channeling, Summoning,
Arcana), the materials tab (Starglass, Resonium) and what is built: the Iron's Spells gating in
`datapacks/exile-progression` and the magic ledger ([families/magic.md](families/magic.md),
[ledger/magic.csv](ledger/magic.csv)). Work is tracked in #368; the code hooks are #121 and #99.

**How magic is built today.** Iron's Spells is the engine. The data pack opens its schools by act through the scroll
forge's reagent tags and the loot split. Scrolls, Iron's three kept spellbooks (stand-ins for the Field tome, Grimoire
and Codex) and Iron's rings (stand-ins for the accessories) are what a player can use. None of our wands, staves,
constructs, whips, sentries or accessories exist yet, and nothing pays Channeling, Summoning or Arcana XP.

## The ladder

"Built" is what a player can use in the pack now. **Bold** marks a gap this pass found.

**A focus name is not an item (Ian, 2026-12-11, #1831).** The Foci column names wands and staves (the Starmoss wand,
the Grave lantern); each is any Exile Tinkers wand or staff whose crystal takes that school. A school's pages are its
spell cards (Iron's scrolls of its spells), and its construct any Golem Magicka construct casting them. No new items.
A Starglass crystal (Act 1) takes evocation and lightning and a Shardglass crystal (Act 2) ice, nature and holy; either
is tuned to one school by the shard bath (#1123: the shard soaked with one element's salt before it is cut; iron salt
tunes blood, held to Act 5 by the school's act), and
sentries wait on #3398.

| Act | School opens | Foci (Magic tab) | Tome and ink | Summoning | Accessory | Built today |
| --- | --- | --- | --- | --- | --- | --- |
| 0 Landfall | none | none | none | none | none | Nothing, by design: magic starts with brass. **The Hedge mage background promises a spark wand (see 7)** |
| 1 Tolling Ring | evocation, lightning | Spark wand (lightning), Gale staff (evocation); Starglass, tuned by the shard bath | Common ink | Clockwork finch | Grounding band | Inscription table and scroll forge (brass, Arcana 5); common ink in a mixer; scrolls. **No crystal source for a focus before Act 3 (see 1)** |
| 2 Splinter Matriarch | ice, nature, holy | Frost needle (ice), Rainleaf staff; Shardglass, tuned by the shard bath | Field tome (3 pages); uncommon ink (silver) | Brass hound | Focus lens | Ironbound Tome; uncommon ink; frost, poison and visibility rings; five Iron's structures. **Holy has no focus until Act 7 (see 3)**. Silver has no placed ore yet (see 12) |
| 3 Mossback Engine | none | Stormwire rod (lightning), Quarry staff (nature) | Rare ink (lapis) | Lantern wisps | Siphon locket, Resonance coil | Rare ink; expulsion ring; Liquid Resonance from a stand-in mixer recipe. Resonium is refined from here, so Resonance machines start here |
| 4 Foundry Keeper | fire | Cinder wand, Ember brazier (fire) | none | Ember imp | Conductor's baton | Fire school; fireward ring; Blaze Enchanter; pyromancer tower; Lich scrolls (two are blood, a school early, as intended: see 11) |
| 5 Overworld bosses | blood | Grave lantern (blood) | Grimoire (6 pages); epic ink (cobalt) | Grave moth swarm | Spellguard charm | Enchanted Spell Book; epic ink; the Dead King and Tyros |
| 6 The Warden | eldritch | Lodestone staff (eldritch) | none | Stormwire drones | Mirror pendant | Eldritch school (echo shard, knowledge fragments). Ars Nouveau opens at Act 3, Neo Vitae at 5 (4, applied) |
| 7 The Wither | none | Starmoss wand (holy) | Legendary ink (certus) | Stone warden | Starcharm | Legendary ink; affix augmentor |
| 8 Ender Dragon | ender | Void staff (ender) | Codex (9 pages) | none | none | Ancient Codex; portal frames (paired portals; the pocket dimension is cut for Cyberspace, #2375) |
| 9 Second wave | none | none | none | Starling | none | **Nothing (see 8)** |
| 10 The four Reaches | none | Reach foci, one per Reach | none | none | Hollow seal | **Each Reach's school isn't named (see 10)** |
| 11 Dark Realm | none | none | none | none | none | Nothing, by design: the finale |

## Findings and fixes

Each finding has a recommended fix. **Ruled 2026-11-29 (#368): every recommended fix is applied as the default**
(DESIGN-CALLS, magic 6). The Magic tab (`docs/handoff/design-doc/07-magic.txt`) and the Design tab's act table
(`01-design/02-skeuomorphic-first-surfaces-in-the-world.md`) now say so: 1 shards at Acts 1-2; 2 the nine schools, no
earth, each focus named with its school; 3 Starmoss wand at Act 2 (holy), Rainleaf staff nature; 4 Act 6 is the eldritch
school, Ars Nouveau and Botania on Act 3's row and Neo Vitae on Act 5's; 5 one focus per school at its act; 6 summon
spells train Summoning (a hook note, #121); 7 the Hedge mage's trait reads three lightning scrolls
(`exile/backgrounds/landfall.json`; trait effects are unbuilt for every background); 8 Act 9 is mana implants; 9 the
base pool is a floor (hook note); 10 Reach foci schools. 11 and 12 stand as written. The Google Doc copies of the tabs
follow these text exports.

1. **Focus crystals at Acts 1 and 2.** The Magic tab grows and tunes every focus crystal in Resonance machines, but
   Resonium is refined only from Act 3 (Materials tab, Starglass row). As written, the Act 1 and Act 2 foci can't be made.
   Fix: at Acts 1 and 2 a crystal is a Starglass shard (Act 1) or a purified Shardglass shard (Act 2), cut whole on the
   Arcana bench, with no machine. From Act 3, Resonance machines grow refined Resonium crystals. Nothing new is
   added. This also matches the Scribe's Ink Charging at Arcana 15, which arrives with rare ink at Act 3.
2. **The school list is wrong.** The Magic tab names "fire, ice, lightning, earth, holy, ender, blood and nature". Iron's
   Spells has no earth school, and that list leaves out evocation and eldritch, which the pack opens at Acts 1 and 6.
   Fix: list Iron's nine schools with the acts the data pack already uses: evocation and lightning 1; ice, nature and
   holy 2; fire 4; blood 5; eldritch 6; ender 8. Name each focus's school (the Foci column above). The Quarry staff's
   stone spikes are nature.
3. **Holy waits five acts for a focus, and nature waits one.** Holy opens at Act 2, but its only focus, the Starmoss wand,
   comes at Act 7. Nature opens at Act 2, and its first focus, the Quarry staff, comes at Act 3. Fix: move the Starmoss
   wand to Act 2. Starmoss grows in the Act 1 craters, and it fits the healer's early role. Make the Rainleaf staff
   nature: watering crops is a nature verb, and Iron's ice school stays with the Frost needle. Act 7 then has no new
   focus. Legendary ink, the Starcharm and the Stone warden are its magic, and that is enough.
4. **Ars Nouveau in the Design tab.** The Act 6 row reads "Echo resonators: Apotheosis enchanting tiers, Ars Nouveau".
   The Magic tab and the roster put Ars Nouveau out. **Superseded the same day:** Ian brought in Ars Nouveau, Botania
   and Blood Magic (Neo Vitae), rooted in the one magic ([magic-roots.md](magic-roots.md), #382). Ars Nouveau opens at
   Act 3, so the Act 6 row is still wrong. Fix: change it to "Echo resonators: Apotheosis enchanting tiers, the eldritch
   school", and put Ars Nouveau and Botania on Act 3's row and Neo Vitae on Act 5's.
5. **The completeness rule costs about fifteen items.** The rule says every school has a wand, a staff, a sentry and a
   construct "by the time it is fully open". After fixes 2 and 3, the tab has 12 wands and staves, 4 sentries and 8
   constructs for nine schools. Only fire has both a wand and a staff, and the sentries cover three schools (lightning,
   ice, blood). Meeting the rule would mean about 8 foci, 6 sentries and 1 or 2 constructs more. Fix: every school has
   at least one focus at the act it opens, and every focus has its school. The remaining slots fill only where a
   school's play needs them.
6. **Summoning has nothing to train it.** No construct exists, and #99 has no source for Summoning. Iron's own summon
   spells cover the gap: Summon Vex (evocation, Act 1), Summon Polar Bear (ice, 2) and Raise Dead (blood, 5). Fix:
   casting a summon spell trains Summoning, not Channeling, until constructs exist. Each action still trains one core skill.
   Confirm the spell ids against the id dump that hook 9 needs.
7. **The Hedge mage's spark wand.** The background's trait is "Starts with a spark wand" (`backgrounds/landfall.json`),
   but the wand doesn't exist, it belongs to Act 1, and no code reads the trait. Fix: until wands exist, the Hedge mage
   starts with three common lightning scrolls. Lightning opens at Act 1, so this is a head start, the same as the
   other backgrounds' traits. Once the Spark wand exists, the trait gives the wand.
8. **Act 9 has no magic.** Only the Starling construct sits there. The Magic tab already says the mana pool grows from
   CelesTech implants, and the CelesTech space tier is Act 9. Fix: make implants Act 9's magic, with no new item: a
   mana implant, a regeneration implant and a cast-speed implant, each one an implant slot in Core's existing implant
   rules (#19).
9. **The mana base.** Hook 3 makes Exile Core's stats the only source of the mana pool. Before Act 9 that leaves gear
   traits, and none exist yet (a gear-family request). Fix: Core keeps Iron's base pool as a floor, and gear, implants
   and Resonant Soul add to it. A Resonant Body crystal adds a second pool. The hook must never shrink the pool below
   the base.
10. **Reach foci have no schools.** Each Reach's focus should cast in the school of the Reach's tech: the Gearward
    (motion) evocation, the Kiln (heat) fire, the Stormwire (current) lightning, and the Prism (light) holy. The Hollow
    seal then gives the schools a player hasn't tuned.
11. **The Lich's blood scrolls at Act 4.** Two of the four Lich scrolls (Ray of Siphoning, Raise Dead) are blood
    scrolls, which opens at Act 5. This is intended: a scroll casts once, and hook 4 refuses to inscribe it before
    Act 5. No change.
12. **Silver at Act 2.** Uncommon ink, the Field tome stand-in and three ward rings take silver at Act 2. **Closed
    (#1078, #1125):** TFMG places lead ore, and lead is cupelled into silver nuggets and litharge on a bone-ash cupel
    at the Chemist's lab's cupel hearth (Act 2, by hand). Crushed galena with bone meal in a heated mixer, and washed
    crushed gold, are the faster repeats.

## What a mage does, act by act (after the fixes)

- **Act 1.** Brass buys an inscription table and a scroll forge. Lightning and evocation scrolls come from common ink,
  and a Starglass shard cut on the Arcana bench makes the first focus: the Spark wand or the Gale staff.
- **Act 2.** Ice, nature and holy open in the Dissonance's land. Silver makes uncommon ink, the Field tome and the
  ward rings. The Frost needle, the Rainleaf staff and the Starmoss wand are made from purified Shardglass.
- **Act 3.** Resonium is refined, the Resonance machines start, Liquid Resonance flows and rare ink is charged.
  The Stormwire rod and the Quarry staff are the first grown crystals.
- **Act 4.** Fire, from the Nether, with the blaze enchanter. **Act 5.** Blood, the Grimoire and epic ink, with
  the Dead King and Tyros. **Act 6.** Eldritch, from the Warden's echo. **Act 7.** Legendary ink and the Starcharm.
- **Act 8.** Ender, the Codex and the Void staff. **Act 9.** Mana implants. **Act 10.** One focus per Reach, and
  the Hollow seal.
