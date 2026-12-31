# Spellcraft: sentences, cards and wands

## Current Play and Verification

Start with [Spellbuilding](../../tools/wiki/player/guide-spellbuilding.md), [Glyph Recipes](../../tools/wiki/player/guide-glyph-recipes.md) and [Wands, Staves and Decks](../../tools/wiki/player/guide-wand-decks.md). The rendered player wiki adds the ingredient lists, cutting patterns and focus table. [Spellbuilding Checks](spellbuilding-checks.md) maps the live path to its rules, adapters, tests and combined-pack acceptance steps.

See [Spell Schools](school-skills.md) for the ten current trees, Jev appraisals, commands and cross-school links.

The sections below preserve the design history. Some ideas, including sanctums and surges, remain proposals.

## Design Brief

Ian, 2026-11-29: "I want magic to have a spellcrafting vibe to it. Skyrim, Terraria, and DnD are all source material
for magic." On the first pass: "OK, I want to go *deep* on spells though." Then: "ooh, and bring Noita into the
system." And on 2026-12-05: "PSI and chromaticraft are further inspirations for the magic system." Psi's spells
programmed on a grid and ChromatiCraft's colour energies on pylon networks are sources like the rest: Psi's calls are
§ 2b, ChromatiCraft's are in magic-roots.md § Borrowed from ChromatiCraft (#2393).

This is a layer on [The Resonant Art](magic-roots.md) and the Magic tab
([archive](../handoff/design-doc/07-magic.txt)): Resonance, the one mana bar, the stations, the act ladder, foci as
Tinkers gear and "each new item brings a verb, not a number" all stand. Tracked in #528; the Ars 'n Spells check is
#529. Every section ends with what it costs to build, so pieces can be cut one at a time. The mechanics are borrowed;
every name, item and look is the pack's own.

## The idea

Spellcraft has two levels of writing.

- **A sentence** is one spell: a shape, the words that happen, and the inflections that bend them (a bolt of frost,
  widened). You compose it in Ars Nouveau's spell book and write it onto a **card**.
- **A deck** is the cards laid along a wand, in order, Noita-style: cards that cast two at once, cards that go off
  where the last one hit, cards that wait. The wand's parts decide how many cards it holds, how many it draws per cast
  and how fast it recovers.

Every sentence and every deck has a **circle**, 1 to 9, like a D&D spell level. Casting trains your **school
mastery**, Skyrim-style. Out in the world, spells and liquids leave **stains** (wet, oiled, chilled, burning) that
react with each other and the weather.

| Layer | From | Built on |
| --- | --- | --- |
| Sentences | Oblivion's spellmaking, D&D metamagic | Ars Nouveau's glyphs: forms, effects, augments |
| Named spells | Skyrim's spell tomes, D&D's spell list | Iron's Spells, whole and unchanged |
| Cards and decks | Noita's wands | New deck cards in Exile Core; Ars' spell parchment as the sentence card |
| Circles | D&D spell levels | An Exile Core rule over both mods |
| Wands, staves and other vessels | Noita's wand stats, Terraria's magic weapons, the Magic tab's foci | Exile Tinkers tool types; Apotheosis loot for found wands |
| Learning and charges | Skyrim's tomes and disenchanting, D&D's spellbook copying, Noita's limited spells | Ars' known-glyph list, Iron's scrolls, loot, the scribe |
| Mastery | Skyrim's schools and perks, D&D's arcane traditions | Exile Core; Channeling stays the one casting skill |
| Casting feel | Skyrim's hands and charging, D&D concentration, Terraria mana stars | Exile Core rules |
| Stains and liquids | Noita's stains and liquids, Terraria's debuffs, D&D conditions | A shared Exile Core layer, with Create fluids and Core alchemy |
| Sanctums (optional) | Noita's mountain shrines | A structure in the deep mine |

## How it weaves: one owner for every verb

The Resonant Art's rule holds: each verb has one owner, and anything that repeats it is cut or folded in.

| Verb | The one owner | What it replaces or folds in |
| --- | --- | --- |
| Compose a sentence | Ars' spell book, at Ars' screen | Nothing else composes. The book casts only within reach of a scribe's table, to try a sentence out: in the field you cast from a vessel |
| Gate which words exist | The act: Ars' book tier and the school's reagent | Unchanged from the Ars family |
| Gate how much you can say | Circles, from Channeling (cast) and Arcana (write) | Iron's ink rarity stays as a named spell's level, and sets its circle |
| Hold a spell to cast | Vessels: wand, staff, tome, scroll, sentry, construct core | The Magic tab's "spell cut into its focus" becomes the wand's deck |
| Cast in order, combine casts | The deck runtime, on wands, staves and sentries | The Codex's "pages cast in sequence" (every wand does it now) |
| Prepare a list and choose | Tomes (Iron's spellbooks, as the Field tome, Grimoire and Codex) | Iron's spell wheel is how you turn pages |
| Standing effects | Neo Vitae's sigils, under concentration | Unchanged; concentration is the one limit on stacking |
| Pay for a cast | The one bar (#383, or Ars 'n Spells' mana mode) | Wands have no mana of their own |
| Refill the bar | Rest, Resonant Soul, fallen stars, the mana flask | The mana flask is a Core alchemy flask with the Resonance property; three fallen stars or Resonium salts brew it. Its charges and finishes are alchemy's |
| Refill a found card's charges | Dip the card in any vessel of Liquid Resonance (a Create tank, a Source jar, a mana pool, the altar: every Resonance face); it drinks `Casting.refillCost` (`spellcraft/deck/CardRefill`, #737) | Ties charges to the tech side's Resonance |
| Know a word | Ars' known-glyph list per player; Iron's learned-spell list per player | Unravelling and copying add to these two lists, nothing new |
| Train | Channeling (casting), Arcana (writing, unravelling, copying), Summoning (summon cards); school marks are a count beside Channeling, not a skill | magic-by-act fix 6 stands |
| Map a glyph to a school | One table, generated from `ars_data.py` into `exile_core/spellcraft/glyph_schools.json` | Used by marks, stains, scaling, crystals and dual-cast alike |
| Preview a spell's path | The Focus lens (Act 2 accessory) | No material trait repeats it |
| Burn, freeze | Vanilla fire ticks and freeze ticks (powder snow's) | Burning and Chilled are those, not new effects |
| Wet, oiled, shocked, bloody, hallowed, cursed | Exile Core's stain effects | Rain and water only start Wet; the stain stays after you leave |
| Throw a liquid | The Flask card, spending one charge of a Core alchemy flask | Coatings still go on blades and arrows, never on a focus (Magic tab) |

## 1. Sentences: words, shapes and inflections

Ars Nouveau already resolves a sentence: one **form** (shape), then **effects** (words), each followed by its
**augments** (inflections), up to ten glyphs. Spellcraft keeps that engine and its spell book screen, and widens it.

- **Shapes**: Projectile (a bolt), Touch, Self, Underfoot, Orbit, Rune (a trap: D&D's glyph of warding), and the zone
  shapes Linger and Wall. Ars Elemental's Arc and Homing join them if it's adopted (Breadth, below).
- **Words**: every utility effect the Ars family kept, plus the ten damage glyphs back (Harm, Flare, Explosion, Cold
  Snap, Lightning, Crush, Wind Shear, Fangs, Wither, Hex). Each damage glyph opens with its Iron's school and costs
  its reagent; Harm is a starter glyph again (the cantrip). Hex moves from blood to eldritch.
- **Inflections** take D&D metamagic names in the lang (#385): Amplify is Empowered, Extend Time Extended, Split
  Twinned, AOE Widened, Accelerate Hastened, Pierce Piercing, Dampen Muted, Sensitive Careful. Mechanics unchanged.
- **Filters** (Ars Elemental, if adopted) make a word pick its target: only undead, only foes, never players.

**Named spells** are Iron's Spells, unchanged: Fireball, Blizzard, Black Hole, the summons, about a hundred set pieces
no grammar makes. You find, buy or forge them; you don't compose them.

*Cost:* data only for the glyphs (`tools/progression/generators/ars/ars_data.py`: clear `CUT_DMG`); the names ride on
#385; Ars Elemental is a roster add.

## 2. Cards and decks (Noita)

A **card** is one slot's worth of magic. There are three kinds:

- **Sentence cards**: Ars' spell parchment, written from your spell book at the scribe's table (Ars does this now).
  Any item can carry an Ars sentence (`SpellCasterRegistry.register`), so a card is a plain Exile item with Ars' caster.
- **Named cards**: an Iron's scroll laid on a wand; it carries Iron's spell container with one slot. No separate card
  or crystal chip (Ian, 2026-12-11, #3041: "a scroll of a spell you know stops using up charges (no new items)"): a
  scroll of a spell you have learned is your written card.
- **Deck cards**: new Exile Core items that change how the cards after them are cast.

| Deck card | What it does | Opens |
| --- | --- | --- |
| Twin cast, Triple cast | The next two (three) cards go off together | Twin 3, Triple 5 |
| Trigger | The next card goes off from where this card's spell hits, aimed along its path | 3 |
| Timer | The next card goes off from where this card's spell is after a beat | 3 |
| Expiry | The next card goes off where this card's spell ends: a bolt that bursts at the end of its range | 5 |
| Fan | The next cards spread in a fan instead of a line | 5 |
| Flask | Throws or sprays the liquid in your belt flask (Stains and liquids, below) | 4 |
| Echo | Casts a copy of the deck's first card (or, the Last Echo, its last) | 8 |
| Divide | Casts the next card three times at a third of the strength each | 9 |

**How a deck plays.** Each cast draws as many cards as the wand's **draw**, in order; deck cards pull in the cards
they need. When the last card is played the wand **recharges** before it starts again from the top. A Twin cast at the
end of a deck wraps round to the top, as in Noita. Named cards can be twinned and fanned; Trigger, Timer and Expiry on
a named spell wait until Iron's projectiles can be followed (a check on the jar).

**Why both levels.** A sentence is what one spell does. A deck is how spells are thrown: a frost zone that only opens
where a fast bolt lands, three different bolts at once, a trap laid at the end of a beam. Most players will write
short sentences and play with decks; the deep end is both.

*Cost:* the deck runtime is the heart of Spellcraft. Exile Core reads the wand's slots, splits them into casts, and
hands each sentence to Ars' resolver with the right origin: the caster, or a hit point through
`SpellResolver.onResolveEffect` after Ars' `SpellResolveEvent.Post` reports where the last card landed. Named cards go
through Iron's `AbstractSpell.attemptInitiateCast`. Checked in the jars on 2026-11-29: all of these are public API. Rules (draw, recharge, wrap, circles)
live in `libs/exile-rules` with tests.

## 2a. Logic cards: decks that decide

Ian, 2026-12-01, after looking at Hex Casting: keep its one new verb, spells that branch, repeat and sense the world,
as deck cards here, and leave the mod out (DESIGN-CALLS § "Logic cards, not Hex Casting"; #1477). Ars stays the one
composer and Resonance the one bar; a logic card makes no spell of its own, like every other deck card.

Three physical cards share 24 tests. Branch has a second mode, **When**, for a single conditional unit. Each test
reads one subject and returns yes or no. A unit includes its operands, so a Branch can choose between a single
parchment and a When with its own parchment. See [Wands, Staves and Decks](../../tools/wiki/player/guide-wand-decks.md#set-a-logic-card).

| Card or Mode | Takes | Result | Act |
| --- | --- | --- | --- |
| Branch | 2 units | Play the first on a match or the second on a miss. | 6 |
| When | 1 unit | Play on a match. Otherwise consume the unit in the draw and spend nothing on it. | 6 |
| Seek | 1 unit | Move the next unit’s origin to the nearest matching target within 16 blocks. An empty search skips it. | 6 |
| Repeat | 1 unit | Play once, then check every 10 ticks. Stop at a miss, failed play, lost mark or the selected total of 2–5 plays. | 7 |

### Reading a Target

| Group | Tests | Source |
| --- | --- | --- |
| Creature | Foe, Ally, Player, Undead, Arthropod, Wounded, Stained, Animal | Living entities. Allies include owned creatures. Wounded means strictly below half health. Animal uses the game’s Animal class. |
| Stain | Wet, Oiled, Chilled, Burning, Shocked, Bloody, Hallowed, Cursed | A single member of the set returned by `Stains.on`. Burning and Chilled use fire and frozen ticks. |
| Block | Ore, Log, Ripe Crop, Liquid, Growing Crop, Water, Lava, Powered | The shared ore and vanilla log tags, a CropBlock’s age, fluid state and tags, and the block’s own POWERED or POWER value. |

- A direct test reads the first selectable target out to 32 blocks. The outline includes young crops, fluid and switches.
  A test under another card reads the recorded hit if present. An empty point fails both polarities. Projectiles retain
  their collision shapes. A spell cast from the hand still follows its own range and targeting rules.
- A shaft applies its spread to each card through `CardSource.usesSpread`. A Touch parchment opts out so a valid
  target does not drift to a different block. The Ars adapter respects a nearer selectable block when its separate
  entity trace sees a creature behind it. Fan still chooses an intentional heading for each shot.
- Inversion needs the right subject. Block tests consider recognized blocks. An inverted Powered test specifically
  needs a switch or analog power property with an off or zero value. No adjacent power sources are queried.
- Seek measures from its origin. It compares loaded block centers or live entity positions by squared distance and
  skips the caster. A When nested under Seek can reject the first match but cannot ask for a second match.
- Use When before Repeat to test the first play too. A Repeat from the hand reads the current aim each beat.
  One following a creature tracks the same creature. Repeated casts pay Resonance each time and use at most one
  charge per found card in the draw. Both arms contribute to the circle calculation. Each control adds one circle,
  with an additional circle for each Repeat play above two.

### Writing and Compatibility

Hold a logic card and use it in the air within four blocks of an Arcana Bench. Select settings, then a test.
Escape cancels. Using a free area on the bench cycles tests. Sneak-use turns the setting. On a vessel the card
still joins the deck. Branch and Seek enter the boss pool at Act 6 and Repeat at Act 7. A sentry can use a laid deck.

- `Check`, `LogicCard`, `Subject`, `Deck` and `Shot` are pure rules. When reuses `Shot.Branch` with no fallback.
  Core’s `Logic` reads world facts. `LogicCardScreen` previews the held stack, and the server applies one
  `LogicChoice` only for the same hand slot, count, card value and family near the bench. The client sends no
  inventory, coordinates or skill awards. Both gestures use `LogicCardWriting`.
- The first Arcana credit uses the physical family and test, including for When. A branch or repeat decision
  can train Programming once per Minecraft day per caster. The deck never stores variables or executes arbitrary code.
- Preserve original names and ordinal order. Saves store names in `exile_core:logic_card`. The wire and generated face
  models use enum order. Append new IDs, add both help strings and the face art, then run
  `tools/art/gen_logic_card_faces.py`. A new screen group must fit the supported GUI sizes. Pair matching Core
  versions on client and server. Older builds do not understand new settings.

## 2b. What Psi lends (#2393)

Psi (Vazkii) programs a spell on a grid of pieces: selectors read the world, operators do maths, tricks act. The
program is compiled onto a bullet and fired from a CAD whose parts set its limits. Its one deep verb, a spell that
reads the world before it acts, is already here as logic cards (§ 2a), so the pack takes the rest by merging it into
owners it has.

| Psi mechanic | Call | Where it lands |
| --- | --- | --- |
| The grid of pieces, a second composer | Merge | Ars' spell book stays the one composer. Tricks are its glyphs; selectors are the logic cards' tests and Seek |
| Operators: maths, vectors, stored values | Cut | No numbers or variables in a deck (DESIGN-CALLS § "Logic cards, not Hex Casting"); that depth is CC: Tweaked's |
| Compiling onto a bullet | Merge | The sentence card (§ 2) |
| The CAD, whose assembly, core, socket and battery set its limits | Merge | Tinkers wands and staves: their parts set draw, capacity and recharge (§ 4). No battery: wands hold no mana of their own |
| Psi energy, its own bar, overspending into your health | Merge | The one bar. Spending past it is overreach (§ 7), not a second pool |
| Loopcasting, a spell that repeats while held | Merge | The Repeat logic card (Act 7) and staff charge |
| Levels that unlock groups of pieces | Merge | Circles, from Channeling and Arcana (§ 3) |
| Colorizers | Merge | A spell's colour is its crystal's dope (chemistry-early.md) |
| Exosuit sensors that cast when something happens to you | Cut | Ars' reactive enchantment is cut for the same reason; sentries and Rune traps cast without a hand (DESIGN-CALLS § "Psi and ChromatiCraft") |
| Programs that tell a construct what to do | Merge | The construct core holds one card (§ 4) |
| The programmer block, Psimetal, ebony and ivory | Cut | The Arcana bench writes cards; metals are Tinkers materials |

**Psi itself is not adopted.** It has a NeoForge 1.21.1 release (`1.21.1-110`, 2026-09-01 on Modrinth; Psi License;
needs Patchouli), so a port is not needed, but it would bring a second composer and a second bar. Adopting it later is a
new call for Ian.

## 3. Circles (D&D spell levels, worked out)

Every sentence, named card and deck has a circle from 1 to 9.

- **A sentence's circle** is its highest glyph tier, doubled, minus one (tier I is circle 1, II is 3, III is 5), plus
  one for every two inflections, up to 9. Empowered is the upcast: each one is half a circle.
- **A named card's circle** comes from its Iron's rarity at the level it's written: common 1 and 2, uncommon 3 and 4,
  rare 5 and 6, epic 7 and 8, legendary 9.
- **A deck's circle** is its highest card's circle, plus one for each Twin, Triple, Trigger, Timer,
  Expiry, Branch, Seek or Repeat (and one per repetition past a Repeat's second), up to 9.
- **Channeling sets the highest circle you can cast**: circle *n* at Channeling 12*n* − 11 (1, 13, 25, 37, 49, 61, 73,
  85, 97). **Arcana sets the highest circle you can write** onto a card, on the same steps.
- **The act sets which words exist** (book tier and school, as the Ars family does now: tier I at Act 3, II at 5,
  III at 8). The act gates what you can say; the skills gate how much at once.
- Iron's ink rarities take Skyrim's tier names in the lang: Novice, Apprentice, Adept, Expert and Master.

*Cost:* one pure function in `libs/exile-rules` with tests, and checks in Core on casting and on writing.

## 4. Vessels: wands, staves and the rest

**Wands and staves are Tinkers tools**, as the Magic tab says: a focus crystal (head), a shaft and a binding. A school's
wand or staff (the "holy wand", the Grave lantern) is any of them whose crystal takes that school, and its pages are
its spell cards: no item per school (Ian, 2026-12-11, #1831). Their parts carry Noita's wand stats as Tinkers material
stats:

| Part | Stats | |
| --- | --- | --- |
| Crystal | **Capacity** (slots), **draw** (cards per cast), **school** (its reagent) | A crystal may have one card **fused** in when it's grown: that card is added to every cast (Noita's always-cast) |
| Shaft | **Cast delay** (time between casts), **spread** (how far off true a bolt flies) | |
| Binding | **Recharge** (time after the deck runs out), **burn** (the Resonance its cards cost, as a fraction) | |

A wand holds a short deck in one hand and casts quickly. A staff holds a long one in two hands, and can be held to
charge: each second is a free Empowered on the next card, up to the staff's charge cap (Skyrim's charged spells, the
Magic tab's charged casts at Channeling 45). The cap comes from Channeling (`Vessel.chargeCap`, #2399): none before 45, one second
there, two at 65, three at 85 and up. A staff is drawn on use like a bow and casts when let go; a tap casts plain, and
sneak-use still cuts the deck. The Empowered levels are free: an Iron's card goes off that many levels higher (to the
spell's highest) at its own level's cost, and an Ars card gets that many Amplifies after its first effect, their mana
taken back off (#2460). A staff needs both hands: with anything in the other hand it neither draws nor casts. There is no wand mana: every card draws on the one bar.

Each material also keeps one **trait**, a verb ([material-roles.md](material-roles.md)). Examples: a copper shaft is
*Conductive* (lightning chains once more), a silver binding *Hallowed* (holy words burn the undead), an obsidian shaft
*Heatsink* (your fire never burns you), a starglass crystal *Bright* (bolts light the blocks they pass for a moment),
and unstable materials like raw Resonium are *Unstable*: the deck plays in a random order (Noita's shuffle), in return for
strong stats. The trait list goes to the gear family with the other Tinkers modifiers.

Built (#2401, `vessel/VesselTraits`): each trait is a data modifier on one part, from its material's traits file. Copper shaft Conductive (a lightning spell's hit leaps once to the nearest other creature within 6 blocks), silver binding Hallowed (holy spells set the undead alight for 5 s), scorched stone shaft Heatsink (fire you made never hurts you; there is no obsidian material, so the Foundry's scorched stone stands in), starglass crystal Bright (a deck card's bolts leave light 12 in the air they pass, for 1.5 s) and shardglass crystal Unstable (the deck shuffles each time round).

**Editing a deck** happens at the Arcana bench: lay the wand on it and set cards along it in order, on a worktop with
no menu (the Exile Tinkers fletching table's way). In the field the deck is fixed. An Expert-rank verb or a Sanctum
lets you edit anywhere (Noita's shrine perk).

Built (#1518, `spellcraft/deck/DeckWorktop`): lay the wand or staff on a cell of the Arcana bench like any item, then use a card on that cell to set it along the vessel at the end of its deck (a logic card is laid there, not written); sneak-use the cell with an empty hand to take the last card back into the hand, and a plain empty hand takes the vessel up, deck and all. A card past the vessel's slots or of the wrong school is refused with the grid's knock and stays in hand. The bench draws the cards small along the vessel, in order. Right-clicking a card onto a vessel in the inventory near the bench (`DeckLaying`) still works too.

**Found wands** (Noita, Terraria): wands drop as Apotheosis loot, like every Tinkers tool now (random materials,
rarity, affixes), with a deck already in them rolled from the act's cards. A found wand is a gamble and a lesson:
play it, or unravel it to learn what's on it.

Built (#2403): `exile_tinkers_wand` and `_staff` affix loot entries (all five world tiers, Haven included) carry `exile_tinkers:found_deck`; its first tick in a player's inventory deals it one card up to its crystal's capacity (`Vessels.rollDeck`), each an Iron's scroll no rarer than the act allows (`Vessel.foundRarity`: common in acts 0-1, uncommon 2-3, rare 4-5, epic 6-8, then legendary) and only what the crystal would take laid. Ars glyphs aren't rolled yet. For affixes the bridge counts a vessel a melee weapon, as the quarterstaff, until a vessel category exists.

**The other vessels:**

| Vessel | Holds | How it casts |
| --- | --- | --- |
| Tome | Pages: the Field tome 3, the Grimoire 6, the Codex 9. Each page is one card | Turn pages with the scroll wheel: D&D's prepared spells, a choice rather than a deck. Grimoire pages can be set as wards |
| Scroll | One card, one cast | Anyone can read it, whatever their circle: how a mage hands a spell to a friend |
| Sentry | A short deck | Ars' spell turret, reskinned: plays its deck on its own (the Magic tab's sentries) |
| Construct core | One card | The construct casts it (the Magic tab: "the core decides what the construct does") |

Built (#3398, not compiled): **sentries play a deck** (`spellcraft/deck/Sentries`, `compat/ars/ArsSentries`,
`mixin/compat/ars/SentryDeckMixin`). Ars' basic, timer and enchanted spell turrets are the sentry; the rotating turret
keeps Ars' own cast. Use a card on a turret to lay it at the end of its deck (four slots, one card a cast), sneak-use
it with an empty hand to take the last card back; breaking it drops the cards. Each redstone pulse (or timer beat)
plays the deck's next cast through the deck runtime, from the turret's mouth along its facing, so deck cards, logic
cards, Iron's scrolls and Ars parchments all work, and a school's sentry is any sentry holding that school's cards. It
waits a second between casts and two after the deck runs out. What a cast costs is taken in Source from jars within 10
blocks, 1 Source a Resonance, after the cast; a sentry that could not pay stays silent (the dispenser's empty click)
until the jars can. Its circle is the Channeling of whoever laid its last card. A turret with no cards casts as Ars
has it.

Built (#735, not compiled): **tomes hold cards as pages.** An Iron's spellbook is the tome; Iron's spells are its
pages as before, and a card Iron's cannot hold (an Ars sentence card) takes a page too. Lay the tome on a cell of the
Arcana bench, use the parchment on it to set it on the next free page, sneak-use with an empty hand to take the last
card page back (`spellcraft/deck/Tomes`). In Iron's own page list the page is a stand-in spell, `exile_core:page_1`
to `page_9` (`compat/irons/PageSpell`, `IronsTomes`), so the spell wheel turns to it and the cast key casts it; the
card on it goes off through `DeckRuntime.page` and its own mod charges the one bar. The circle gate reads the card,
not the stand-in. The tome's tooltip lists its card pages. The stand-ins' wheel icons are placeholder pages with
pips (`tools/art/` has no generator for them yet; art owed).

*Cost:* the largest build. Two tool types and five material stats in Exile Tinkers, the bench worktop, and Apotheosis
loot entries (`tools/gen_apotheosis_loot.py` plus a loot function that rolls a deck). Check against the jars first:
Ars' parchment and caster component, Iron's spell-container component, and whether a Tinkers tool can carry both.

## 5. Learning and charges

Tier I words are made at the scribe's table, as in Ars now. Everything above that, and every named spell, is
**learned**:

- **Found tomes**: glyphs and Iron's scrolls in ruin loot, echo worlds and Iron's own structures.
- **The town scribe** sells words, scrolls and blank cards of the schools the town's act has opened.
- **Boss loot**: every boss drops one word, scroll or deck card of the school its act opens, as the Lich does now.
- **Unravelling** (Skyrim's disenchanting): break a found wand, card, sentry or scroll at the Arcana bench to learn
  the words and cards in it. The item is gone; the knowledge is yours.
  Built for Iron's scrolls (#1028, `compat/irons/ScrollUnravel`): use one on the bench and its spell goes on Iron's
  learned list (Arcana's circle gate, a first's Arcana). Wands and staves too (#3042, `spellcraft/deck/WandUnravel`):
  sneak-use one on the bench and it breaks; each card holding words you don't know yet, within your Arcana circle,
  is unravelled (Iron's spells to the learned list, Ars glyphs to the known-glyph list, through each mod's
  `CardSource.teach`), and every other card (deck and logic cards, known words, cards beyond the circle) comes back.
  A vessel with nothing new to teach stays whole, so your own wand can't be broken by mistake. A sentry is a block, not
  a vessel item (#3398): break it and its cards drop, and each unravels as a loose card does; a loose Ars parchment
  does not unravel on its own.
- **Copying** (D&D's wizard): copy a found scroll into a tome page with charged ink. An Arcana roll decides it; a
  failed copy spends the ink and keeps the scroll.
- **Friends**: write any card you know onto a scroll and hand it over. In a pack for friends, spells are something
  you trade.

**Charges** (Noita's limited spells): a card you **found** but haven't learned has charges, shown on it. A spent card
is refilled at the scribe or a Sanctum's font with Liquid Resonance, from a jar or a pipe. A card of words you **know** has no charges: an Iron's scroll of a spell on your learned list spends no charge on a
wand and isn't used up when read by hand (#3041, `IronsCards.knows`, `KnownScrollKeptMixin`). So
finding a Black Hole card is a few big moments; learning it makes it yours.

*Cost:* loot tables and the scribe's stock are data. Unravelling, copying and charges are small Core handlers.

## 6. Mastery (Skyrim's schools, D&D's traditions)

Channeling stays the one casting skill. On top of it, every cast banks **marks** in its school, shown in the Ledger.
At four thresholds you become an **Apprentice, Adept, Expert and Master** of that school, and each rank gives the
school one new verb. A deck with cards from two schools banks marks in both.

| School | Apprentice | Adept | Expert | Master |
| --- | --- | --- | --- | --- |
| Fire | Fire words dry what's wet | Kills by fire leave burning ground | Burning foes panic and flee | Your fire burns what can't burn (soul fire) |
| Ice | Chilled foes' struck limb slows (First Aid) | Water you walk on freezes under you | Frozen foes shatter on a heavy hit | Your frost lingers on the ground and slows |
| Lightning | Lightning chains to wet foes | And along metal: armour, rails, pipes | Casting charges Create batteries and Stormwire coils nearby | In a storm, call a strike anywhere you can see |
| Holy | Light words light a dark room for a day | Heals splash onto allies near the target | Undead you hit can't heal | Raise a downed ally (First Aid) |
| Nature | Growth words also water | Snares root a foe's legs | Poison spreads from a foe that dies of it | Call a thicket: a wall of thorns |
| Evocation | Force words knock arrows aside | Gusts carry you: a second jump | Sculpt: your area spells skip allies | Overchannel: once a fight, a top-circle cast costs nothing |
| Blood | With the bar empty, pay in health | A kill's blood fills the nearest altar | Bleeding foes leave a trail you can see | Bind a slain foe as a thrall for a fight |
| Eldritch | Always sense magic nearby | Spells pass through one wall | Foes you hit lose track of you | Once a fight, rewind yourself five seconds |
| Ender | Blinking leaves a point you can blink back to | Swap places with what you hit | Edit a wand's deck anywhere | Fold space: open your ender chest anywhere |

**Tradition** (D&D's arcane tradition): at Channeling 50 you may swear to one school. Its ranks come at half the marks
and its Master verb works twice a fight. Swearing again costs a ritual at the brazier and the marks above Adept in
the old school.

**Master spells** (Skyrim's master-level rituals): each school has one capstone, learned by a trial at the place the
school opens with (the Nether for fire, the Warden's deep for eldritch, the End for ender). It's a named card of circle
9, cast as a ritual: a long cast, standing still, and a component used up.

*Cost:* marks and ranks are one Core store with rules tests; the 36 verbs are each small, built in waves (Apprentice
first); traditions are one rule; master spells are nine small trials at places that exist.

## 7. Casting feel

- **Hands** (Skyrim): a wand in each hand, each playing its own deck. Keys are decided by situation through Exile
  Core's `exile_keys` rules (HANDOFF Decisions, 2026-11-29).
- **Dual-cast** (Skyrim): both hands holding the same school and cast together, and the cards go out one circle higher
  (an Iron's level or an Empowered) for twice the Resonance.
- **Concentration** (D&D): one sustained spell at a time, whichever kind: a switched-on Neo Vitae sigil, a Linger or
  Wall, an Iron's self-buff tagged `exile_core:concentration`. A second ends the first. A hit for more than a quarter
  of your health breaks it unless a Channeling roll holds; the Spellguard charm (Act 5) makes it hold.
- **Components** (D&D): the school reagents are the components for writing. Circle 7 and up also use one up each
  cast: a gem, a Resonium shard or a rare herb, named on the card.
- **Overreach** (D&D's wild magic): you may cast one circle above your Channeling cap, and it may surge: a roll on the
  surge table (it fizzles, it picks the wrong target, it turns you into a sheep for ten seconds, it goes off twice).
  The table is data.
- **Fallen stars** (Terraria): on a clear night, Resonium motes fall in the open and fade at dawn. One refills the bar
  by a fixed amount. Three brew a **mana flask** (Core alchemy: a flask with the Resonance property, as the Magic tab
  names it) that refills faster and brings **mana sickness**: spells do less for a short while, so flasks can't be
  chained. From Act 3, Resonium salts brew it too. A **Mana Crystal**, found whole on open ground in the world (glowing at
  night; stars never make one), raises the bar for good when used (+10 mana, +5 Resonance capacity, at most 20 taken
  in; Ian, 2026-12-09: pools grow from items, never from levels, and the crystals come only from the world). Otherwise the pool grows from gear (Iron's max mana, the Attuned affix), implants and Resonant Soul.

*Cost:* each rule is small, in Core with rules tests. Overreach is optional.

## 8. Stains and liquids (Noita)

A shared stain layer in Exile Core, used by spells, liquids, Tinkers weapons, alchemy coatings, weather and mobs. It
is the general mechanism the Magic tab's "lightning that jumps along wet or metal foes" already assumes.

**Stains** come from spells and from the world: stand in it, get hit by it, get rained on.

| Stain | From | Reacts with |
| --- | --- | --- |
| Wet | Rain and snow outdoors (Weather 2), water, Bubble, the Rainleaf staff | Lightning chains to you and stuns; fire does half and leaves you steaming (blinded a moment); cold freezes you twice as fast. Washes off fire and oil |
| Oiled | Standing in crude or plant oil (`#exile_core:oily`), a hit from a blade with a Core alchemy oil on it | Fire bursts instead of burning; you slip on stone |
| Chilled | Ice words, a cold room or biome (room climate, #436). It is vanilla's freeze ticks, the powder-snow meter | Full ticks freeze: stopped until hit or thawed |
| Frozen | A full freeze meter | A heavy hit shatters it for a burst; fire thaws it |
| Burning | Fire words, lava, burning ground. It is vanilla's fire ticks | Wind words spread it; water douses it |
| Shocked | Lightning words | Metal armour and wet ground pass it on |
| Bloody | Wounds: a melee or projectile hit of 2 or more (not `#exile_core:bloodless` creatures, not `#exile_core:not_a_wound` damage), blood words | Blood words cost less against you; the altar draws from the puddle you leave |
| Hallowed | Holy words, holy water | Undead take double from everything until it ends |
| Cursed | Eldritch and blood words | Holy words can't heal you |

**Liquids are ammunition.** The Flask card throws or sprays what's in your belt flask: water to wet a crowd before a
lightning card, oil before fire, lava, a Core alchemy brew to splash its effect, Liquid Resonance to refill an ally.
Words that make liquid (Conjure Water, and new ones for oil and acid if the breadth pass finds them) leave real fluid
in the world, which the pack's finite fluids keep.

Two reactions act before the hit (`spellcraft/StainReaders`): a blood spell aimed at a Bloody creature costs half its
Resonance, and a holy heal on a Cursed creature heals nothing (Iron's `SpellHealEvent`, then the heal is cancelled).
Both ask the same table, so a reactions file moves them too.

Reactions are one data table (`data/<ns>/exile/spellcraft/reactions/*.json`, Core ships `exile_core:stains`; an addon adds rows with its own file): a pair of stains, or a stain and a school, and what
happens. Iron's damage carries its school; Ars' damage is mapped through the one glyph-school table. Storms make lightning mages
strong and fire mages careful; a cold cellar is an ice mage's armoury; a flask of oil is a fire mage's best friend.

*Cost:* medium. Six stains are new mob effects, and Chilled and Burning are vanilla's own meters; reactions a rules table with tests; weather and room climate already exist
and only need to apply Wet and Chilled. The Flask card reads Core's flask item.

## 9. Sanctums (optional; Noita's mountain shrines)

A Sanctum is a small structure set into the deep mine (#321) every few hundred blocks down: a place to rest on the way
down. It has an editing altar (edit decks without the bench), a scribe's shelf of cards to buy, a font that refills
spent charges, and an offering stone that shows three random boons and lets you take one. Boons are verbs from a data
table, drawn by act: your bolts bounce once, kills drop a fallen star, you can't be stained wet, your Twin casts cost
nothing on a full bar. Taking one makes the stone go dark for you.

*Cost:* one structure, one boon table, four block interactions. It depends on the deep mine and can wait.

## 10. Breadth: addons

*Being checked: which Ars Nouveau and Iron's Spells addons have NeoForge 1.21.1 builds for Ars 5.13.5 and Iron's
3.16.4, and what they add.*

## The ladder

| Act | Spellcraft |
| --- | --- |
| 1 | Fallen stars; the first wands, each with one named card in a Starglass crystal; circles 1 and 2; marks start |
| 2 | The Field tome (3 pages); dual-cast; concentration; scrolls between friends; ice, nature and holy marks |
| 3 | Ars' novice book: sentences open with tier I shapes, inflections and Harm; the Arcana bench edits decks; Twin cast, Trigger and Timer; staves with charge; unravelling and copying; found wands in loot; sentries |
| 4 | Fire; the Flask card, and stains start to matter with the Nether's burning |
| 5 | Ars' apprentice book: tier II words (Flare, Explosion, Cold Snap, Crush, Wind Shear); Triple cast, Expiry and Fan; the Grimoire; traditions from Channeling 50 |
| 6 | Eldritch; the first master trials (the Warden's deep); Branch and Seek logic cards |
| 7 | Circle 7 components; Master ranks start to land; the Repeat logic card |
| 8 | Ars' archmage book: tier III words (Lightning, Fangs, Wither, Hex); Echo; the Codex; ender |
| 9 to 10 | Divide; implants grow the bar; Reach foci; the last master spells |

## What this changes elsewhere

- **magic-roots, Cast**: Ars' damage glyphs come back. Fighting has two authors, named spells and your own.
- **Magic tab**: "Spells live in foci, not in a spellbook menu" holds: Ars' spell book is where you compose a
  sentence; wands are what you fight with. "A wand casts the spell cut into its focus crystal" becomes "a wand plays
  the deck laid along it, plus any card fused into its crystal". The Codex's "bound pages cast in sequence" is now
  what every wand does, so the Codex is simply the largest tome.
- **magic-by-act, fix 1** (crystals at Acts 1 and 2) is how Act 1 wands get made.

## Building order

Each slice is checked by itself and can be cut without breaking the others. The slices are listed on #528.

1. Damage glyphs back, school-gated (data), and the glyph-school table. Ars 'n Spells check (#529). The jar check is
   done (2026-11-29): Ars' caster registry, resolver and events, Iron's cast, pre-cast, damage and level events and
   learned-spell list, and Tinkers' material stat registry are all public. Iron's projectiles post NeoForge's impact
   event, so any mod's projectile can carry a Trigger (checked 2026-11-29, #552).
2. Circles (rules, then Core checks). Built (#552).
3. Cards and the deck runtime, on a plain test wand. Built (#552); tomes holding cards as pages are written (#735).
4. Wands and staves in Exile Tinkers, the bench worktop, found wands in loot (#736). Wands and staves are built
   (2026-12-05): see Status. Staff charge landed (#2399; Ars cards take no Empowered yet). Left: material traits (#2401), found wands (#2403), cast metal
   parts (#2395). The bench worktop is built (#1518).
5. Stains and reactions, then the Flask card.
6. Casting feel: concentration, dual-cast, fallen stars.
7. Mastery: marks and ranks, then the Apprentice verbs; the rest in waves; traditions.
8. Learning and charges: loot and the scribe, then unravelling, copying and charges (#737; found cards already carry
   charges).
9. Master spells, overreach and Sanctums.

## Built so far (2026-11-29, #528)

Exile Core's `spellcraft/` package carries the rules out in the world; each mod's adapter is a thin file behind
`ModList.isLoaded` (`compat/irons/IronsSpellcraft`, `compat/ars/ArsSpellcraft`, `compat/vitae/SigilConcentration`).
`SpellBody` is the one seam: Iron's installs the bar, school power and focus schools, and nothing else names Iron's.

- **Damage glyphs** back under their schools (slice 1, `9b0163a4`), and the glyph-school table in the progression
  datapack, read by `GlyphSchools`.
- **One book, one scaling**, Core's way (Ars 'n Spells was weighed on #529 and not taken: its affinity, progression,
  "Resonance" bonus and cooldowns each duplicate a verb Spellcraft already owns). Ars' pool mirrors Iron's bar every
  tick (Ars' own regeneration off, its maximum the bar's), and Ars damage is multiplied by Iron's spell power times the
  school's. Ars sentences in Iron's spellbook slots are #735 (cards as tome pages).
- **Concentration**: `Concentrating` holds one sustained spell per player. Self-buffs are `#exile_core:concentration`
  (Iron's Oakskin, Evasion, Charged and the like), Neo Vitae's switched-on sigils and Ars' Linger and Wall entities
  report through their adapters. A hit for a quarter of max health breaks it unless Channeling holds; a worn Spellguard
  charm (`#exile_core:spellguard`: Iron's Amulet of Concentration renamed, Act 5, silver and epic ink at the Arcana
  bench) always holds, read by the Curios adapter (#550; GameTest `spellguardholdsconcentration`).
- **Dual-cast**: an Iron's spellbook cast, or an Ars spell book cast, whose words are one school, with a focus of that
  school in the off hand, goes out one level higher (Iron's) or with a free Empowered on each word (Ars), at twice the
  Resonance (both Ars' checked and charged costs).
- **Stains**: Wet from rain and water on every creature; spell hits from either mod react through `Reactions.DEFAULT`
  (the `reactions.json` data file is still to come, #551). The Flask card and liquids are still to build on the deck
  runtime.

- **Stains**: Wet from rain and water on every creature; spell hits from either mod react through the data table
  (`StainReactions`, from `exile/spellcraft/reactions/*.json`; Core's file is `Reactions.DEFAULT`, #551). Flask card and liquids wait for the deck runtime.
- **Fallen stars**: `exile_core:fallen_star` falls near players on clear nights in the open and fades at dawn; using
  one refills 40 Resonance; three make a mana flask in Core alchemy (the `fallen_star` ingredient). A mana flask's
  Resonance (`AlchemyData.takeMana`) now reaches the bar, with Mana Sickness (spells at 75% for 10 s).
- **Marks**: every cast banks a mark in its school (the `spell_mastery` attachment); ranks and verbs are Mastery's slice.
- **Words**: the inflections read Empowered, Extended, Twinned, Widened, Hastened, Piercing, Muted and Careful (Core's
  `assets/ars_nouveau/lang` override); a school's reagent says "Component: writes Fire words". Every kept boss drops one
  word of its act (`tools/progression/generators/magic/spellcraft_words.py`: an Iron's scroll of an open school, or an
  Ars glyph whose act has come, the newly opened school weighted three to one), and Iron's library and bookshelf chests
  hold a tier I glyph one time in four. The town Scribe sells eight a day of the scrolls, glyphs and deck cards its town's act has opened (#549:
  `exile_commons` `profession_wares/scribe.json`, `world/ProfessionWares`; the town's act is the furthest-along player near it).
- **Circles** (#552): `CircleGate` asks Channeling for casting and Arcana for writing, one circle over allowed
  (overreach, surges not yet), further refused with a cue. Iron's spellbook and imbued casts are
  checked at Iron's pre-cast (scrolls are exempt: anyone can read one); Ars sentences at Ars' cast event; inscribing an
  Iron's spell and copying a sentence at the scribe's table check Arcana. A named spell's circle comes from its Iron's
  rarity at its level (`IronsCards.circle`), a sentence's from its glyph tiers and inflections (`ArsCards.circle`).
- **The deck runtime** (#552, `spellcraft/deck/`): `DeckRuntime.play` reads the cards on a vessel, lets the rules'
  `Deck` draw one cast, refuses it when its circle is beyond Channeling, and walks the shot. `CastCards` spends a found scroll's charge only after its first successful play in a draw. A failed carrier cannot start a follow-up (#3843). Cards come through `CardSource` adapters: Ars written parchment is a sentence card (`compat/ars/ArsCards`,
  no charges), an Iron's scroll a named card (`compat/irons/IronsCards`: found, with charges, unless its holder has learned the spell), and Core's
  `exile_core:deck_card` carries the deck card's kind. Twin and Triple go off together; Fan spreads 30 degrees; Divide
  goes off three times at a third of the damage (the damage adapters read `DeckRuntime.strength`); Echo copies.
  Projectiles a card spawns are caught as they join the level, moved to the card's origin and followed by `Follows`:
  Trigger goes off where the carrier hits (NeoForge's impact event, Ars' own hit event), Timer a beat (10 ticks) on,
  Expiry where it ends; a spell with no projectile reaches what the line of sight strikes within 32 blocks.  A
  card whose mod casts from the caster's eyes (Iron's) goes off at another point with the caster stood in there for the
  cast and put back after (`deck/StandIn`, #2398), so a cone or a burst set off by a Trigger goes off where it hit. The vessels are Exile
  Tinkers' **wand** and **staff** (`vessel/Vessels`, #736): a knapped focus crystal, a carved wand shaft and a trimmed string binding,
  fitted on a crafting stump. The three material stats (`vessel/VesselStats`) come from
  `mods/exile-tinkers/tools/vessel_stats.py`. A shaft controls cast delay and spread. A binding controls recharge
  and Resonance cost. A focus controls capacity, draw and schools. Untuned Starglass holds three cards and accepts
  Lightning and Evocation. Untuned Shardglass holds four and accepts Ice, Nature and Holy. A staff holds twice the
  cards and casts half again as slowly. Shots fly off true by the shaft's spread; burn scales each card's cost (Ars
  through its cost event, Iron's by refunding the difference after the cast). Lay cards directly on the Arcana Bench or in the inventory within four blocks of it. `exile_core:test_wand` (six slots, draw one, 8-tick
  delay, 20-tick recharge) stays for the GameTests: no recipe, no creative tab, hidden. Find deck cards at a town Scribe, in libraries and in boss loot (#737). GameTests: `aCircleFiveCastIsRefusedAtChannelingOne`, `aTwinWandCastsBothCards`,
  `aTimerCardGoesOffABeatLater`, `aHalfBurnHalvesACardsResonance` (Iron's), Exile Tinkers'
  `aWandCastsWithItsPartsStats`, and with `-PwithMagic` `arsCirclesAndATwinWand`.
